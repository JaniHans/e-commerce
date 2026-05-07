# API Contract

This document is the source of truth for backend HTTP contracts. Controllers,
DTOs, tests, and frontend calls should follow this file instead of inventing
shapes independently.

## API-First Rule

Every endpoint must define:

- method and path
- purpose
- authentication requirement
- request body
- success response
- cookie behavior, if any
- error responses

Traditional code-first workflow:

```text
Write controllers -> add logic -> maybe test -> docs later
```

Contract-first workflow:

```text
Write API contract -> implement DTOs/controllers -> test against contract
```

## Auth Contract V1

### Current Implementation Status

The platform is a Business-to-Consumer e-commerce system. Authentication must
support ordinary customer accounts while leaving room for stronger controls
around account recovery, OAuth login, token theft, and optional 2FA.

This document now separates the current implemented contract from future
security requirements. The backend currently supports:

- quick registration with one flexible identifier field: `userNameOrEmail`
- login with the same flexible identifier field
- access-token issuance on login
- duplicate-identifier rejection before creating a user

The backend does not yet support:

- refresh-token cookie issuance during login
- refresh-token rotation
- logout and refresh-token revocation
- CAPTCHA verification
- email verification
- password recovery
- 2FA
- a stable application-wide JSON error body

### Design Decisions

- Registration endpoint name: `POST /api/auth/register`
- Registration currently accepts either username or email in one field:
  `userNameOrEmail`
- Login accepts either username or email in one field: `userNameOrEmail`
- Initial registration is intentionally quick: email is not mandatory at account
  creation time
- Checkout, order receipts, password recovery, and security notifications require
  email later
- Email should become verified before checkout and password recovery are treated
  as production-ready
- Access token is returned in the JSON response body
- Frontend should store the access token in memory only, not `localStorage`
- Refresh token will be delivered only as an `HttpOnly` cookie once implemented
- Refresh token must not be returned in any JSON response body
- Protected API requests use `Authorization: Bearer <accessToken>`
- Logout will revoke the current refresh token server-side and clear the cookie
  once implemented
- Google sign-in is future scope and is documented separately below

### Account Identity Model

Current registration creates an account using one identifier:

```text
userNameOrEmail
```

If the identifier is email-shaped, the user record stores it as `email`. If it
is not email-shaped, the user record stores it as `username`.

This means the current account invariant is:

```text
registered account -> password + at least one login identifier
```

The ecommerce invariant is stricter:

```text
checkout-capable account -> verified email required
```

Password recovery is also email-based, so a username-only account is not
recoverable until an email is added and verified.

The database should still enforce uniqueness for whichever identifier columns
are used for login. Service-level duplicate checks are not a replacement for
database-level uniqueness.

### Token Transport

Access token:

```text
Location: JSON response body
Client storage: browser memory
Used as: Authorization: Bearer <accessToken>
```

Refresh token:

```text
Location: HttpOnly cookie
Client storage: browser cookie jar
Readable by JavaScript: no
Used by: POST /api/auth/refresh and POST /api/auth/logout
Status: planned, not currently issued by login/register
```

Recommended cookie name:

```text
refresh_token
```

Local development cookie attributes:

```text
HttpOnly
Path=/api/auth
SameSite=Lax
Max-Age=<refresh-token-ttl>
```

Production cookie attributes:

```text
HttpOnly
Secure
Path=/api/auth
SameSite=Lax or Strict, depending on frontend/backend deployment topology
Max-Age=<refresh-token-ttl>
```

Do not set a broad `Domain` attribute unless the deployment explicitly needs
cross-subdomain cookie sharing.

## Endpoints

### Register

```text
POST /api/auth/register
Authentication: public
```

Creates a new user account with one flexible login identifier. Registration does
not currently start an authenticated session. The client should call login after
registration if it wants an access token.

Request body:

```json
{
  "userNameOrEmail": "maria",
  "password": "plain-text-password-from-client"
}
```

Success response:

```text
Status: 201 Created
Location: /api/users/<user-id>
Set-Cookie: none
```

```json
{
  "id": "uuid",
  "userNameOrEmail": "maria",
  "createdAt": "2026-05-07T12:00:00Z",
  "created": true,
  "message": "Account registered"
}
```

Error responses:

```text
400 Bad Request       malformed JSON or validation failure
409 Conflict          identifier already exists
500 Internal Server Error unexpected server failure
```

Security note:

Registration errors should avoid giving attackers more information than needed.
The current duplicate response should stay generic instead of revealing whether
the existing account used username or email.

Future registration hardening:

- CAPTCHA verification should be added server-side.
- Email collection and verification should be required before checkout.
- Registration may later return tokens directly, but the current implementation
  does not.

### Login

```text
POST /api/auth/login
Authentication: public
```

Authenticates a user with either username or email plus password. On success,
the backend currently returns a short-lived access token. Refresh-cookie issuance
is planned but not implemented yet.

Request body:

```json
{
  "userNameOrEmail": "maria@example.com",
  "password": "plain-text-password-from-client"
}
```

Success response:

```text
Status: 200 OK
Set-Cookie: none currently
```

```json
{
  "accessToken": "<jwt-access-token>",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

2FA challenge response:

Planned only. If the user has 2FA enabled in a future implementation, valid
username/email and password should not immediately complete login. The backend
should return a challenge response instead of tokens.

```text
Status: 202 Accepted
```

```json
{
  "challengeId": "opaque-login-challenge-id",
  "type": "totp",
  "expiresInSeconds": 300
}
```

Error responses:

```text
400 Bad Request       malformed JSON or validation failure
401 Unauthorized      invalid username/email or password
500 Internal Server Error unexpected server failure
```

Security note:

Use a generic invalid-credentials message. Do not reveal whether the username,
email, or password was wrong.

The current implementation skips 2FA execution.

### Verify 2FA Login Challenge

```text
POST /api/auth/login/2fa
Authentication: temporary login challenge
```

Planned only. Completes login for users who have optional 2FA enabled.

Request body:

```json
{
  "challengeId": "opaque-login-challenge-id",
  "code": "123456"
}
```

Success response:

```text
Status: 200 OK
Set-Cookie: refresh_token=<opaque-token>; HttpOnly; Path=/api/auth; SameSite=Lax
```

```json
{
  "accessToken": "<jwt-access-token>",
  "tokenType": "Bearer",
  "expiresInSeconds": 900,
  "user": {
    "id": "uuid",
    "username": "maria",
    "email": "maria@example.com"
  }
}
```

Error responses:

```text
400 Bad Request       malformed JSON or validation failure
401 Unauthorized      invalid, expired, or already-used challenge
429 Too Many Requests too many failed 2FA attempts
500 Internal Server Error unexpected server failure
```

### Refresh

```text
POST /api/auth/refresh
Authentication: refresh_token cookie
```

Planned only. Issues a new access token using the refresh token cookie.
Refresh-token rotation is required: a successful refresh invalidates the old
refresh token and sets a new refresh cookie.

Request body:

```text
No JSON body.
```

Request cookie:

```text
Cookie: refresh_token=<opaque-token>
```

Success response:

```text
Status: 200 OK
Set-Cookie: refresh_token=<new-opaque-token>; HttpOnly; Path=/api/auth; SameSite=Lax
```

```json
{
  "accessToken": "<jwt-access-token>",
  "tokenType": "Bearer",
  "expiresInSeconds": 900
}
```

Error responses:

```text
401 Unauthorized      missing, invalid, expired, revoked, or reused refresh token
500 Internal Server Error unexpected server failure
```

Security note:

The stored refresh token should be revocable. A production-grade design should
prefer storing a hash of the refresh token instead of the raw token.

Refresh-token rotation rule:

```text
old refresh token -> accepted once -> revoked/replaced -> new refresh token issued
old refresh token -> used again -> rejected as reuse
```

Reuse detection should be treated as a high-risk event. A later implementation
may revoke the whole token family or all sessions for that user.

Refresh-token state model:

```text
valid          token can be used for refresh
rotated        token was used successfully and replaced by a newer token
revoked        token was explicitly invalidated, usually by logout
expired        token is past its expiry time
reused         token was presented again after rotation
```

For ordinary logout, marking the current refresh token as `revoked` is enough.
For refresh rotation, the old token should not simply disappear. Keeping a
record of the old token lets the backend distinguish:

```text
revoked token used again -> reject
rotated token used again -> reject and treat as possible token theft
unknown token -> reject
```

The first implementation can model this with a validity flag plus timestamps,
but the production direction should preserve enough state to tell why the token
is no longer valid.

### Logout

```text
POST /api/auth/logout
Authentication: refresh_token cookie, access token optional
```

Planned only. Revokes the current refresh token server-side and clears the
refresh cookie. The access token remains valid until its short expiry unless a
future denylist or token-version strategy is added.

Request body:

```text
No JSON body.
```

Success response:

```text
Status: 204 No Content
Set-Cookie: refresh_token=; HttpOnly; Path=/api/auth; Max-Age=0; SameSite=Lax
```

Error responses:

```text
204 No Content        returned even if the refresh cookie is already missing
500 Internal Server Error unexpected server failure
```

Security note:

Logout should be idempotent from the client perspective. A repeated logout
request should not create a confusing client error.

For access-token revocation, the first implementation may rely on a short access
token lifetime. The documented production direction is an access-token denylist
or equivalent token-version strategy when immediate access-token invalidation is
required.

### Current User

```text
GET /api/auth/me
Authentication: access token required
```

Planned only. Returns the authenticated user represented by the access token.

Request header:

```text
Authorization: Bearer <accessToken>
```

Success response:

```text
Status: 200 OK
```

```json
{
  "id": "uuid",
  "username": "maria",
  "email": "maria@example.com"
}
```

Error responses:

```text
401 Unauthorized      missing, invalid, or expired access token
403 Forbidden         authenticated user lacks required authority
500 Internal Server Error unexpected server failure
```

## Protected API Rule

Target rule: all protected endpoints outside `/api/auth/register`,
`/api/auth/login`, and `/api/auth/refresh` must require:

```text
Authorization: Bearer <accessToken>
```

Common protected endpoint failures:

```text
401 Unauthorized      no bearer token, invalid token, or expired token
403 Forbidden         valid token but insufficient permission
```

## Standard Error Shape

Target direction: use one stable JSON error shape for client-visible failures.
The current implementation uses Spring `ProblemDetail` for at least duplicate
registration and authentication failures.

```json
{
  "error": "invalid_credentials",
  "message": "Invalid username/email or password",
  "status": 401,
  "path": "/api/auth/login",
  "timestamp": "2026-05-05T12:00:00Z"
}
```

Validation errors may include field-level details:

```json
{
  "error": "validation_failed",
  "message": "Request validation failed",
  "status": 400,
  "path": "/api/auth/register",
  "timestamp": "2026-05-05T12:00:00Z",
  "fields": {
    "email": "must be a well-formed email address",
    "password": "must not be blank"
  }
}
```

Recommended auth error codes:

```text
validation_failed
invalid_credentials
duplicate_account
captcha_failed
two_factor_required
invalid_two_factor_code
missing_access_token
invalid_access_token
expired_access_token
revoked_access_token
invalid_refresh_token
expired_refresh_token
revoked_refresh_token
reused_refresh_token
insufficient_authority
```

## Password Recovery Contract

Password recovery is required but is not part of the first login/register pass.
It must be designed as an email-based reset flow with single-use, expiring reset
tokens.

### Request Password Reset

```text
POST /api/auth/password/forgot
Authentication: public
```

Request body:

```json
{
  "email": "maria@example.com"
}
```

Success response:

```text
Status: 204 No Content
```

Security rule:

Return the same response whether the email exists or not. Do not leak account
existence through password recovery.

### Reset Password

```text
POST /api/auth/password/reset
Authentication: password-reset token
```

Request body:

```json
{
  "resetToken": "<opaque-reset-token>",
  "newPassword": "new-plain-text-password-from-client"
}
```

Success response:

```text
Status: 204 No Content
```

Error responses:

```text
400 Bad Request       malformed JSON or validation failure
401 Unauthorized      invalid, expired, or already-used reset token
500 Internal Server Error unexpected server failure
```

Security rule:

Reset tokens must be random, short-lived, single-use, and stored server-side in
a protected form.

## JWT Learning Requirement

Students should be able to explain a JWT as three Base64URL-encoded parts:

```text
header.payload.signature
```

Header:

```json
{
  "alg": "HS256",
  "typ": "JWT"
}
```

Payload:

```json
{
  "sub": "user-id",
  "iat": 1777982400,
  "exp": 1777983300,
  "jti": "token-id"
}
```

Signature:

```text
cryptographic proof that header and payload were issued by the trusted backend
and were not modified by the client
```

Do not put passwords, refresh tokens, CAPTCHA tokens, or sensitive profile data
inside JWT payloads.

## Future Google Sign-In Contract

Google sign-in is not part of Auth Contract V1 implementation. Keep it separate
until username/password JWT auth is stable.

Future endpoint shape to evaluate:

```text
POST /api/auth/google
Authentication: public
```

Possible request body:

```json
{
  "idToken": "<google-id-token>"
}
```

Possible success behavior:

```text
Status: 200 OK or 201 Created
Set-Cookie: refresh_token=<opaque-token>; HttpOnly; Path=/api/auth; SameSite=Lax
```

```json
{
  "accessToken": "<jwt-access-token>",
  "tokenType": "Bearer",
  "expiresInSeconds": 900,
  "user": {
    "id": "uuid",
    "username": "maria",
    "email": "maria@example.com"
  }
}
```

Decision still needed:

- whether the backend verifies a Google ID token sent by the frontend
- whether the backend owns the OAuth redirect flow
- how Google users map to existing `app_user` records
- whether accounts can link password login and Google login

Do not mix this into the first username/password implementation pass.

## References

- HTTP status semantics: RFC 9110, section 15
  https://www.rfc-editor.org/rfc/rfc9110
- Spring Security JWT resource server
  https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- OWASP Session Management Cheat Sheet, cookie attributes and session lifecycle
  https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet
  https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Forgot Password Cheat Sheet
  https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- OWASP Multifactor Authentication Cheat Sheet
  https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html
- OWASP JSON Web Token for Java Cheat Sheet
  https://cheatsheetseries.owasp.org/cheatsheets/JSON_Web_Token_for_Java_Cheat_Sheet.html
