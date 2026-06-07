# SC-3.2 Password Recovery And Reset Plan

Status: planning
Branch context: feature/security-oauth-roles/SC-3
Last updated: 2026-06-07

## Goal

Add password recovery for local password accounts without destabilizing:

```text
password login
Google OAuth login
refresh-token rotation
JWT resource-server authorization
frontend AuthProvider session model
```

Target invariant:

```text
Password reset changes only the local password credential.
It does not create a logged-in session by itself.
It revokes existing refresh sessions after the password is changed.
```

Google-only users should not be forced into password recovery unless a local password credential exists or an explicit password-setup flow is added later.

## Official References

Use these as implementation constraints:

- OWASP Forgot Password Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Password Storage Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html
- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- Spring Security reference: https://docs.spring.io/spring-security/reference/
- Spring Security One-Time Token Login reference, useful for one-time-token concepts but not a direct replacement for reset: https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/onetimetoken.html

Important official guidance to preserve:

```text
return consistent messages for existing and non-existing accounts
use cryptographically random, long, single-use, expiring reset tokens
store reset tokens securely
send reset material over a side channel
make the password change only after a valid token is presented
invalidate server-side sessions after credential change
```

## Current Implementation To Preserve

Backend currently has:

```text
AuthController
  POST /api/auth/register
  POST /api/auth/login
  POST /api/auth/refresh
  POST /api/auth/logout

AuthService
  register local password accounts
  authenticate email/username plus password
  issue app JWT access token through JwtTokenService

PasswordCredential
  stores local password hash

RefreshTokenService
  issues initial refresh token
  rotates refresh token
  revokes refresh token on logout
  revokes family on reuse detection

AuthCookieService
  creates and clears refresh cookie

SecurityConfig
  permits auth endpoints
  protects private routes with app JWT
```

Frontend currently has:

```text
frontend/src/auth/api.ts
frontend/src/auth/types.ts
frontend/src/context/AuthProvider.tsx
frontend/src/app/App.tsx
LoginPage
RegisterPage
OAuthCallbackPage
PrivateRoute
```

Password recovery must integrate into this pipeline, not replace it.

## Backend Design

### New Endpoints

Add endpoints under the existing auth controller namespace:

```text
POST /api/auth/password/forgot
POST /api/auth/password/reset
```

Optional later endpoint:

```text
GET /api/auth/password/reset/validate?token=...
```

Prefer no validation endpoint for the first implementation unless the frontend needs early invalid-token UX. The reset endpoint can validate token and password in one request.

### Request And Response DTOs

Planned DTOs:

```text
ForgotPasswordRequest
  email: string
  captchaToken?: string later when CAPTCHA is integrated

ForgotPasswordResponse
  message: generic string

ResetPasswordRequest
  token: string
  newPassword: string

ResetPasswordResponse
  message: generic string
```

Response wording must not reveal whether an email exists:

```text
If the account can be recovered, a password reset link will be sent.
```

Use the same response for:

```text
existing local password account
unknown email
Google-only account without PasswordCredential
rate-limited request if response disclosure would leak existence
```

### Persistence

Add a new entity/table rather than storing reset state on `User`:

```text
password_reset_token
  id UUID primary key
  user_id UUID not null references app_user(id)
  token_hash varchar not null unique
  created_at timestamp not null
  expires_at timestamp not null
  used_at timestamp null
  requested_ip_hash varchar null
  user_agent_hash varchar null
```

Store only a hash of the reset token, never the raw token.

Token generation should reuse the same cryptographic principle as refresh tokens:

```text
SecureRandom bytes -> URL-safe transport token -> SHA-256 stored hash
```

Do not reuse refresh-token table for password reset tokens. Reset tokens and refresh tokens have different semantics, lifecycle, and risk.

### Service Layer

Add a dedicated service:

```text
PasswordRecoveryService
  requestReset(email, requestMetadata)
  resetPassword(token, newPassword)
```

Responsibilities:

```text
normalize email
lookup user by email without leaking existence
require PasswordCredential for local password reset
create single-use expiring token
send reset email through an email boundary
hash new password with existing PasswordEncoder
mark reset token used
revoke active refresh sessions for the user
never log raw reset token
```

Add a mail boundary now even if implementation is local/stubbed:

```text
PasswordResetEmailService
  sendPasswordResetLink(email, link)
```

Do not put email sending inside the controller.

### Refresh Session Revocation

After successful password reset:

```text
revoke all refresh tokens for that user
clear refresh cookie if the reset is performed in an authenticated browser later
force re-login with the new password
```

Current `RefreshTokenService` can revoke one presented token and revoke a family on reuse. Password reset needs a user-wide revoke method:

```text
revokeAllForUser(UUID userId)
```

This is separate from access-token JWT revocation. Existing access tokens remain valid until their short expiry, unless a token denylist/version claim is added later.

### SecurityConfig

Permit only the recovery endpoints:

```text
/api/auth/password/forgot
/api/auth/password/reset
```

Do not permit broad `/api/auth/password/**` unless every child route is reviewed.

### Rate Limiting And Abuse Controls

Password recovery is an abuse target. Plan rate limits for:

```text
per email hash
per IP address
per user id when known
```

CAPTCHA can be added after rate-limit thresholds or as a requirement on the forgot form, but CAPTCHA is not a replacement for server-side rate limiting.

## Frontend Design

Add routes:

```text
/forgot-password
/reset-password
```

Add pages:

```text
ForgotPasswordPage
ResetPasswordPage
```

Add auth API functions:

```text
requestPasswordReset(request)
resetPassword(request)
```

Add TypeScript types:

```text
ForgotPasswordRequest
ForgotPasswordResponse
ResetPasswordRequest
ResetPasswordResponse
PasswordRecoveryResult
```

Frontend behavior:

```text
Forgot page submits email and always shows generic success message.
Reset page reads token from query string.
Reset page posts token plus new password.
On success, navigate to /login with a generic success state.
Do not auto-login after reset.
```

Do not store reset tokens in AuthProvider. They are one-time form tokens, not authentication session state.

## Integration With Google OAuth

If a Google-created account has no `PasswordCredential`, password reset should not create one silently.

First implementation behavior:

```text
email exists but no PasswordCredential -> send no password reset link and return generic response
```

Later explicit password setup flow can be added from an authenticated account settings page.

## Testing Plan

Backend tests:

```text
forgot password returns same response for existing and missing email
forgot password creates token only for local password account
stored token is hashed, raw token is not stored
reset with valid token changes password hash
reset token is single-use
expired token is rejected
password reset revokes all refresh tokens for the user
unknown or invalid token returns generic failure
Google-only account does not receive local password reset token
```

Frontend tests or manual checks:

```text
forgot password page does not reveal account existence
reset page handles missing token
reset page handles invalid token
successful reset redirects to login
AuthProvider remains unchanged during recovery
```

## Implementation Order

1. Add entity and migration for password reset tokens.
2. Add repository for reset-token lookup by token hash.
3. Add DTOs and controller endpoints.
4. Add `PasswordRecoveryService` with token generation, hashing, and single-use validation.
5. Add email sending boundary with a local development implementation.
6. Add refresh-token user-wide revocation.
7. Wire `SecurityConfig` permits narrowly.
8. Add frontend API types and functions.
9. Add forgot/reset pages and routes.
10. Add tests for backend token lifecycle and frontend form behavior.
11. Add CAPTCHA integration only after the basic flow is correct or as part of SC-3.3.

## Completion Criteria

```text
existing password login still works
Google OAuth login still works
refresh rotation still works
forgot/reset endpoints do not reveal account existence
reset tokens are hashed, single-use, and expiring
successful reset revokes refresh sessions
frontend recovery pages do not touch AuthProvider session state
backend tests cover success and abuse-sensitive failure cases
```