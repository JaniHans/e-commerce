# SC-3.2 Password Recovery And Reset Plan

Status: implementation-ready
Branch context: feature/security-password-recovery/SC-3.1
Last updated: 2026-06-08

## Goal

Add password recovery for local password accounts without destabilizing:

```text
password login
Google OAuth login
refresh-token rotation
JWT resource-server authorization
frontend AuthProvider session model
```

## Must Do in Agentic mode - DO NOT CHANGE THIS LINE
1. `commit` after each sub chunk is done, front end can be one commit, backend entit model, controller, service, token hashing, redirecting all separate commits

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

Pipeline scan result for this branch:

```text
AuthController is the correct place to add the two public recovery endpoints.
AuthService owns local PasswordCredential creation and must not be overloaded with reset-token lifecycle.
JpaUserDetailsService rejects Google-only accounts because they have no PasswordCredential.
RefreshTokenService needs a user-wide revoke method for reset completion.
SecurityConfig currently permits broad /api/auth/login/** but should permit reset endpoints explicitly.
OAuth2LoginSuccessHandler issues refresh cookies independently and must remain unchanged for this slice.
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

Pipeline scan result for this branch:

```text
auth/api.ts should add password recovery functions without storing reset tokens.
auth/types.ts should model request/response DTOs explicitly.
App.tsx should add public /forgot-password and /reset-password routes.
LoginPage should link to /forgot-password instead of a placeholder anchor.
ForgotPasswordPage and ResetPasswordPage should keep local form state only.
AuthProvider should not change for SC-3.2.
```

Password recovery must integrate into this pipeline, not replace it.

## Feasibility Updates For Current Codebase

Implement this slice with existing project dependencies:

```text
No mail provider dependency is currently configured.
PasswordResetEmailService should be an interface with a local logging implementation for development.
The logging implementation may log the reset link only in local development, but must not log raw tokens from persistence or service internals.
The reset link base URL must come from configuration, not Host headers.
```

Add configuration:

```text
app.password-recovery.reset-token-expiry=PT30M
app.password-recovery.frontend-reset-url=http://localhost:5173/reset-password
```

Do not add CAPTCHA in SC-3.2. Keep `captchaToken` out of the first backend DTO unless SC-3.3 is executed in the same branch.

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

Current migration sequence ends at `V9__migration_oauth_identity.sql`, so the password reset table should be added as:

```text
V10__migration_password_reset_token.sql
```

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

Current service split:

```text
PasswordRecoveryService should own request/reset orchestration.
PasswordResetTokenGenerator should own SecureRandom bytes, transport token encoding, and SHA-256 hashing.
PasswordResetEmailService should own reset-link delivery.
PasswordCredentialRepository should be reused to update the existing local credential hash.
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

Repository support should be one modifying query:

```text
update RefreshToken set isRevoked=true, revokedAt=:revokedAt where user.id=:userId and isRevoked=false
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
controller exposes generic forgot response
controller exposes generic reset failure for invalid token
refresh-token user-wide revoke marks active tokens revoked
reset endpoint is permitted by SecurityConfig while unrelated password routes are not broadly exposed
```

Frontend tests or manual checks:

```text
forgot password page does not reveal account existence
reset page handles missing token
reset page handles invalid token
reset page requires matching confirmation password before API call
successful reset redirects to login
AuthProvider remains unchanged during recovery
```

## Implementation Order

1. Add entity, repository, migration, and configuration for password reset tokens.
2. Commit backend persistence chunk.
3. Add reset-token generator, email boundary, `PasswordRecoveryService`, and refresh-token user-wide revocation.
4. Commit backend service/token chunk.
5. Add DTOs, controller endpoints, exception behavior, and narrow `SecurityConfig` permits.
6. Commit backend controller/security chunk.
7. Add backend unit/controller tests for token lifecycle and generic response behavior.
8. Commit backend testing chunk.
9. Add frontend API types/functions, forgot/reset pages, route wiring, and login link.
10. Commit frontend chunk.
11. Run backend tests, frontend build, and application startup checks.
12. Commit any final documentation/testing-run updates.
13. Add CAPTCHA integration only after the basic flow is correct or as part of SC-3.3.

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

---

## Implemented End-To-End (As-Built, SC-3.1)

This section documents what is actually wired in the codebase today, so the
intent is balanced: cryptographically sound and enumeration-safe, but without
unnecessary moving parts.

### Flow overview

```mermaid
sequenceDiagram
    actor User
    participant FE as Frontend
    participant API as PasswordRecoveryController
    participant SVC as PasswordRecoveryService
    participant DB as password_reset_token
    participant MAIL as PasswordResetEmailService

    User->>FE: Submit email on /forgot-password
    FE->>API: POST /api/auth/password/forgot
    API->>SVC: requestReset(email, metadata)
    SVC->>DB: save token (SHA-256 hash only)
    SVC->>MAIL: sendPasswordResetLink(email, frontendResetUrl?token=...)
    API-->>FE: 200 generic message (no enumeration)
    User->>FE: Open link, submit new password on /reset-password
    FE->>API: POST /api/auth/password/reset
    API->>SVC: resetPassword(token, newPassword)
    SVC->>DB: validate hash, check used_at/expires_at, mark used
    SVC->>SVC: update PasswordCredential, revokeAllForUser(userId)
    API-->>FE: 200 generic success (no auto-login)
```

Seven-step summary:

```text
1. Forgot form submits email.
2. POST /api/auth/password/forgot always returns the same generic message.
3. A 256-bit random token is created; only its SHA-256 hash is persisted.
4. Email contains frontendResetUrl + "?token=<raw transport token>".
5. /reset-password reads the token from the query string.
6. POST /api/auth/password/reset validates, updates the credential, marks token used.
7. All refresh sessions for the user are revoked; no session is created.
```

### Layer-by-layer (as-built)

```text
DB            password_reset_token (V10 migration): hash-only, unique token_hash, FK app_user
              backend/src/main/resources/db/migration/V10__migration_password_reset_token.sql
Entity/Repo   PasswordResetToken + PasswordResetTokenRepository.findByTokenHash
Token/Hash    PasswordResetTokenGenerator: 32-byte SecureRandom -> URL-safe token -> SHA-256 hash
Config/Env    app.password-recovery.* bound by PasswordRecoveryProperties (@ConfigurationProperties)
              spring.mail.* bound by Spring Boot MailProperties (JavaMailSender auto-configured)
Service       PasswordRecoveryService.requestReset / resetPassword
Controller    PasswordRecoveryController: POST /api/auth/password/{forgot,reset}
Security      SecurityConfig permits only the two recovery endpoints explicitly
Errors        PasswordResetException -> 400 generic via GlobalExceptionHandler
Frontend      authApi.requestPasswordReset / resetPassword (axios), Forgot/Reset pages,
              route /reset-password in app/App.tsx
```

### Security properties satisfied (OWASP-mapped)

```text
no account enumeration   identical generic response for unknown/known/Google-only accounts
secure tokens            cryptographically random, single-use, time-limited, hash-only at rest
side-channel delivery    reset link sent by email, never returned in the API response
config-based URL         reset link base comes from app.password-recovery.frontend-reset-url, not Host header
session invalidation     revokeAllForUser revokes refresh tokens after a successful reset
no silent credential     Google-only accounts (no PasswordCredential) receive no reset link
```

### Email delivery (implemented, profile-based)

`JavaMailSender` is provided by Spring Boot mail auto-configuration from
`spring.mail.*`; there is no hand-written mail bean. The implementation used by
`PasswordRecoveryService` (which depends on the `PasswordResetEmailService`
interface) is selected by Spring profile:

```text
default / !prod   LoggingPasswordResetEmailService  logs the reset link, no SMTP needed
prod              SmtpPasswordResetEmailService      sends via the auto-configured JavaMailSender
```

Both implementations are registered with `@Service` and guarded by `@Profile`,
so exactly one bean of the interface exists in any profile. `spring.mail.username`
and `spring.mail.password` use empty defaults (`${SPRING_MAIL_USERNAME:}`), so the
application starts in dev without SMTP credentials; real delivery only requires the
`prod` profile plus valid SMTP env values.

```text
Key files
  service/passwordrecovery/PasswordResetEmailService.java          interface (boundary)
  service/passwordrecovery/LoggingPasswordResetEmailService.java   @Service @Profile("!prod")
  service/SmtpPasswordResetEmailService.java                       @Service @Profile("prod")
  resources/application.properties                                 spring.mail.* (host/port/auth/starttls)
```

### Configure Gmail SMTP for real delivery

To make the reset link actually arrive by email after a successful
`POST /api/auth/password/forgot`, configure a Google App Password and run with the
`prod` profile. Gmail rejects plain account passwords for SMTP; you must use an App
Password, which in turn requires 2-Step Verification.

```text
1. Enable 2-Step Verification on the Google account.
   https://support.google.com/accounts/answer/185839
2. Create an App Password (Google Account -> Security -> 2-Step Verification ->
   App passwords). Copy the 16-character value and remove the spaces.
   https://support.google.com/accounts/answer/185833
3. Set the SMTP env values (root .env for docker, backend/.env for local mvn):
     SPRING_MAIL_USERNAME=your-full-address@gmail.com
     SPRING_MAIL_PASSWORD=<16-char app password, no spaces>
   Host/port already default to smtp.gmail.com:587 with STARTTLS + SMTP auth.
   https://support.google.com/mail/answer/7126229
4. Activate the SMTP implementation by selecting the prod profile:
     SPRING_PROFILES_ACTIVE=prod
5. PASSWORD_RESET_EMAIL_FROM is the displayed sender; Gmail rewrites the actual
   From header to the authenticated account.
6. Call POST /api/auth/password/forgot -> the link is emailed instead of logged.
```

Spring Boot mail reference (properties and `JavaMailSender`):
https://docs.spring.io/spring-boot/reference/io/email.html

### Environment variables and Docker

Configuration comes from environment variables via `application.properties`
placeholders. Two `.env` files back the two run modes; keep the same keys in both,
differing only in the datasource host:

```text
local mvn   backend/.env   loaded by spring.config.import=optional:file:.env[.properties]
                           SPRING_DATASOURCE_URL host = localhost
docker      .env (root)    injected by docker-compose.yml (env_file: .env); Compose builds
                           SPRING_DATASOURCE_URL from ${POSTGRES_USER}:${DB_PORT}/${POSTGRES_DB},
                           so the host resolves to the `postgres` service
```

No secret is hardcoded; see `.env.example` for the full list.

```text
Required for startup:   JWT_ACCESS_SECRET, POSTGRES_USER, POSTGRES_PASSWORD, SPRING_DATASOURCE_URL,
                        TWO_FACTOR_ENCRYPTION_KEY (base64, 256-bit)
Required only in prod:  SPRING_MAIL_USERNAME, SPRING_MAIL_PASSWORD (Google App Password),
                        SPRING_PROFILES_ACTIVE=prod, OAUTH_*_REDIRECT_URL, PASSWORD_RESET_FRONTEND_URL
                        (these two have no default in application.properties; only
                        application-dev.properties, active when no profile is set, supplies the
                        localhost fallback)
Have defaults:          PASSWORD_RESET_TOKEN_EXPIRY/EMAIL_FROM/EMAIL_SUBJECT, SPRING_MAIL_HOST/PORT,
                        SPRING_MAIL_USERNAME/PASSWORD (empty -> dev starts without SMTP)
```

### Remaining optional cleanups

```text
- Move PasswordResetRequestMetadata out of the unrelated Dimension embeddable.
- Consider an index on (user_id) and (expires_at), plus a periodic purge of
  expired/used tokens.
- request.getRemoteAddr() is the proxy IP behind a reverse proxy; revisit when a
  proxy is introduced.
```
