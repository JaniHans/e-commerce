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

### Design Decisions

- Registration endpoint name: `POST /api/auth/register`
- Login accepts either username or email in one field: `usernameOrEmail`
- Access token is returned in the JSON response body
- Frontend stores the access token in memory only, not `localStorage`
- Refresh token is delivered only as an `HttpOnly` cookie
- Refresh token is not returned in any JSON response body
- Protected API requests use `Authorization: Bearer <accessToken>`
- Logout revokes the current refresh token server-side and clears the cookie
- Google sign-in is future scope and is documented separately below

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

Creates a new user account. For this phase, successful registration also starts
an authenticated session by returning an access token and setting a refresh
cookie.

Request body:

```json
{
  "username": "maria",
  "email": "maria@example.com",
  "password": "plain-text-password-from-client"
}
```

Success response:

```text
Status: 201 Created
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
409 Conflict          username or email already exists
500 Internal Server Error unexpected server failure
```

Security note:

Registration errors should avoid giving attackers more information than needed.
If the product chooses to reveal duplicate username/email, that is a conscious
UX tradeoff.

### Login

```text
POST /api/auth/login
Authentication: public
```

Authenticates a user with either username or email plus password. On success,
the backend returns a short-lived access token and sets a rotated refresh cookie.

Request body:

```json
{
  "usernameOrEmail": "maria@example.com",
  "password": "plain-text-password-from-client"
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
401 Unauthorized      invalid username/email or password
500 Internal Server Error unexpected server failure
```

Security note:

Use a generic invalid-credentials message. Do not reveal whether the username,
email, or password was wrong.

### Refresh

```text
POST /api/auth/refresh
Authentication: refresh_token cookie
```

Issues a new access token using the refresh token cookie. Refresh-token rotation
is required: a successful refresh invalidates the old refresh token and sets a
new refresh cookie.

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

### Logout

```text
POST /api/auth/logout
Authentication: refresh_token cookie, access token optional
```

Revokes the current refresh token server-side and clears the refresh cookie.
The access token remains valid until its short expiry unless a future denylist
or token-version strategy is added.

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

### Current User

```text
GET /api/auth/me
Authentication: access token required
```

Returns the authenticated user represented by the access token.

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

All protected endpoints outside `/api/auth/register`, `/api/auth/login`, and
`/api/auth/refresh` must require:

```text
Authorization: Bearer <accessToken>
```

Common protected endpoint failures:

```text
401 Unauthorized      no bearer token, invalid token, or expired token
403 Forbidden         valid token but insufficient permission
```

## Standard Error Shape

Use one stable JSON error shape for client-visible failures:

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
missing_access_token
invalid_access_token
expired_access_token
invalid_refresh_token
expired_refresh_token
revoked_refresh_token
insufficient_authority
```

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
