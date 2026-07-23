# SC-3.3 CAPTCHA And Anti-Automation Plan

Status: planning
Branch context: feature/security-oauth-roles/SC-3
Last updated: 2026-06-07

## Goal

Add CAPTCHA/anti-automation controls to high-risk public authentication actions without changing the core app session model.

CAPTCHA should protect abuse-sensitive entry points such as:

```text
registration
password login after suspicious failures
forgot password
possibly password reset after suspicious behavior
```

CAPTCHA must not replace:

```text
server-side validation
rate limiting
secure password storage
refresh-token rotation
account-lockout/risk controls
```

## Official References

Use these as constraints:

- OWASP Bot Management and Anti-Automation Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Bot_Management_and_Anti-Automation_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Credential Stuffing Prevention Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Credential_Stuffing_Prevention_Cheat_Sheet.html
- OWASP Forgot Password Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- Google reCAPTCHA verify documentation: https://developers.google.com/recaptcha/docs/verify
- Google reCAPTCHA developer documentation: https://developers.google.com/recaptcha

Important constraints:

```text
CAPTCHA is an anti-automation control, not proof of identity.
CAPTCHA verification must happen on the backend with the provider secret.
CAPTCHA tokens are short-lived and must be verified for the intended action.
CAPTCHA should be combined with rate limiting and monitoring.
```

## Current Implementation To Preserve

Current public auth endpoints:

```text
POST /api/auth/register
POST /api/auth/login
POST /api/auth/refresh
POST /api/auth/logout
POST /api/auth/password/forgot later
POST /api/auth/password/reset later
```

Current frontend public auth pages:

```text
/login
/register
/oauth/callback
planned /forgot-password
planned /reset-password
```

CAPTCHA must not affect:

```text
/api/auth/refresh
/api/auth/logout
/oauth2/authorization/google
/login/oauth2/code/google
```

Refresh/logout use HttpOnly refresh-cookie semantics. Google OAuth is a browser protocol flow handled by Spring Security filters.

## Provider Decision

Initial provider can be Google reCAPTCHA because the project already uses Google OAuth and Google developer setup.

Design with provider abstraction so the backend can later switch to another anti-bot provider:

```text
CaptchaVerifier interface
  verify(token, action, remoteIp) -> CaptchaVerificationResult

GoogleRecaptchaVerifier implementation
  calls Google's siteverify endpoint
```

Do not call Google directly from controllers.

## Backend Design

### Configuration

Add type-safe properties:

```text
app.captcha.enabled
app.captcha.provider
app.captcha.secret
app.captcha.minimum-score if v3 is used
app.captcha.login-threshold-mode
```

Keep frontend site key separate:

```text
VITE_RECAPTCHA_SITE_KEY
```

Never expose the backend secret to React.

### DTO Integration

Add an optional CAPTCHA field to public auth DTOs only where required:

```text
SignUpRequest.captchaToken
LoginRequest.captchaToken optional later
ForgotPasswordRequest.captchaToken
```

For the first implementation, start with:

```text
register: CAPTCHA required
forgot password: CAPTCHA required
login: CAPTCHA only after suspicious failures or initially optional until risk state exists
```

Avoid forcing CAPTCHA on OAuth callback or refresh.

### Service Boundary

Add:

```text
CaptchaService
  verifyRegistration(token, request)
  verifyForgotPassword(token, request)
  verifyLoginIfRequired(identifier, token, request)
```

Responsibilities:

```text
skip verification only when app.captcha.enabled=false for local dev/test
call CaptchaVerifier
validate success and expected action if provider supports actions
validate score threshold if using reCAPTCHA v3
return structured failure without leaking provider internals
record failure metadata without logging the raw token
```

### Controller Placement

The controller should stay lean:

```text
AuthController.register -> AuthService.register
```

Preferred placement:

```text
AuthService.register validates CAPTCHA before creating user
PasswordRecoveryService.requestReset validates CAPTCHA before token creation
```

Reason:

```text
CAPTCHA protects the business action, not only the HTTP route.
```

### Rate Limiting

Add rate-limiting plan alongside CAPTCHA:

```text
per IP for register/forgot/login
per identifier hash for login/forgot
per user id when account is known
```

CAPTCHA is not enough if an attacker can solve or outsource challenges.

### Failure Behavior

For registration:

```text
invalid CAPTCHA -> 400 or 403 ProblemDetail with generic message
```

For forgot password:

```text
invalid CAPTCHA -> generic failure
valid CAPTCHA but missing email -> same generic success as normal forgot flow
```

For login:

```text
invalid CAPTCHA -> generic login failure when CAPTCHA is required
bad credentials -> existing generic bad credentials behavior
```

Do not expose provider error codes to the frontend except in development logs.

## Frontend Design

Add a CAPTCHA adapter instead of spreading provider-specific code through pages:

```text
frontend/src/security/captcha/types.ts
frontend/src/security/captcha/provider.ts
```

Page integration:

```text
RegisterPage obtains captchaToken before calling register()
ForgotPasswordPage obtains captchaToken before calling requestPasswordReset()
LoginPage obtains captchaToken only when backend/frontend policy requires it
```

TypeScript DTO updates:

```text
RegisterRequest.captchaToken?: string
ForgotPasswordRequest.captchaToken?: string
LoginRequest.captchaToken?: string
```

Do not store CAPTCHA tokens in AuthProvider. CAPTCHA tokens are per-action proof-of-work/risk artifacts, not session state.

## API Contract

Potential error shape:

```text
ProblemDetail
  title: CAPTCHA verification failed
  detail: Could not verify this request.
  status: 400 or 403
```

Avoid provider-specific frontend coupling:

```text
bad: detail = google timeout-or-duplicate
better: detail = Could not verify this request.
```

## Environment

Backend local `.env`:

```text
CAPTCHA_ENABLED=false for local development until configured
CAPTCHA_SECRET=local-placeholder
```

Frontend local `.env`:

```text
VITE_RECAPTCHA_SITE_KEY=local-dev-site-key
```

Production:

```text
CAPTCHA_ENABLED=true
CAPTCHA_SECRET from secret manager/environment
site key from frontend environment configuration
```

## Testing Plan

Backend tests:

```text
registration rejects missing captcha when enabled
registration skips captcha when disabled
forgot password validates captcha before token creation
captcha verifier handles provider failure safely
provider secret is not logged
invalid captcha response returns generic ProblemDetail
```

Frontend/manual tests:

```text
register page obtains token before submit
forgot page obtains token before submit
failed captcha does not create account or reset token
OAuth login and refresh callback are unaffected
```

## Implementation Order

1. Add captcha configuration properties.
2. Add `CaptchaVerifier` and `CaptchaService` boundaries.
3. Add Google verifier implementation with backend-only secret.
4. Add DTO fields for registration and forgot-password request.
5. Wire registration CAPTCHA first.
6. Wire forgot-password CAPTCHA after SC-3.2 endpoints exist.
7. Add frontend CAPTCHA adapter and provider-specific component/helper.
8. Add tests with fake verifier implementation.
9. Decide whether login uses adaptive CAPTCHA after failure counters exist.

## Completion Criteria

```text
CAPTCHA verification happens only on the backend
secret never reaches frontend
registration and forgot-password can be protected without changing app sessions
OAuth callback and refresh flow still work
CAPTCHA can be disabled for local tests via configuration
backend tests cover enabled/disabled/provider-failure cases
frontend types and API calls include captcha token only where needed
```