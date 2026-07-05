# CAPTCHA And Anti-Automation Plan (SC-3.3)

Status: planning (proposal — touches `SecurityConfig` property registration + auth DTOs)
Branch context: `feature/security-password-recovery/SC-3.1`
Source plan reviewed: `CAPTCHA.md` (SC-3.3, dated 2026-06-07)
Last updated: 2026-06-19

> This plan supersedes `CAPTCHA.md`. It keeps the original design intent but is
> re-grounded against the current backend and frontend, several parts of which
> are now implemented (logout, password forgot/reset, the auth API client, and
> all auth pages). Differences from `CAPTCHA.md` are called out inline.

## Goal

Add CAPTCHA / anti-automation to high-risk public authentication actions without changing the app session model.

Protect abuse-sensitive entry points:

```text
registration            (POST /api/auth/register)        -> CAPTCHA required
forgot password         (POST /api/auth/password/forgot) -> CAPTCHA required  (endpoint now EXISTS)
login                   (POST /api/auth/login)           -> adaptive/optional, only after risk signals
```

CAPTCHA must NOT replace server-side validation, rate limiting, secure password storage, refresh-token rotation, or account-risk controls.

## Official References

- OWASP Bot Management and Anti-Automation Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Bot_Management_and_Anti-Automation_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Credential Stuffing Prevention Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Credential_Stuffing_Prevention_Cheat_Sheet.html
- OWASP Forgot Password Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- Google reCAPTCHA verify (siteverify) docs: https://developers.google.com/recaptcha/docs/verify
- Repo skills to follow: `skills/security/security.md`, `skills/java/java.md`, `skills/java/java-spring-boot.md`, `skills/testing/testing.md`, `skills/openapi/API-PLAN.md`

Constraints:

```text
CAPTCHA is an anti-automation control, not proof of identity.
Verification happens on the backend with the provider secret only.
Tokens are short-lived and verified for the intended action.
Combine with rate limiting and monitoring.
```

## Current Implementation Scan (backend -> frontend)

Reviewed source on 2026-06-19:

### Backend — already implemented

| Area | File | State relevant to CAPTCHA |
| --- | --- | --- |
| Register endpoint | `controller/AuthController.java` `signup()` | `@Valid SignUpRequest` -> `AuthService.register`. Seam for CAPTCHA = `AuthService.register`. |
| Login endpoint | `AuthController.login()` | `@Valid LoginRequest` -> `AuthService.login`. |
| Refresh / logout | `AuthController.refresh()/logout()` | Cookie-based. MUST stay CAPTCHA-free. (`CAPTCHA.md` listed logout as "later"; it now exists.) |
| Forgot password | `controller/PasswordRecoveryController.java` `forgotPassword()` | `@Valid ForgotPasswordRequest` -> `PasswordRecoveryService.requestReset`. Endpoint EXISTS now — CAPTCHA can be wired here without waiting for SC-3.2. |
| Reset password | `PasswordRecoveryController.resetPassword()` | Token-based; CAPTCHA optional/low priority. |
| Register business logic | `service/AuthService.register()` | `@Transactional`, dup-email check, creates Authority+User+PasswordCredential. CAPTCHA must run BEFORE any persistence. |
| Error model | `exception/GlobalExceptionHandler.java` | Uses RFC 9457 `ProblemDetail`. NOTE: `AuthorizationDeniedException` currently maps to `401`, not `403`. |
| Config pattern | `config/PasswordRecoveryProperties.java` + `SecurityConfig` `@EnableConfigurationProperties({...})` | New `CaptchaProperties` must follow this exact `@ConfigurationProperties` + `@Validated` pattern and be registered in `SecurityConfig`. |
| Public routes | `config/SecurityConfig.java` | `/api/auth/login`, `/register`, `/refresh`, `/api/auth/password/forgot`, `/api/auth/password/reset` are `permitAll`. CAPTCHA is enforced in services, not by route changes. |

### Backend — DTOs (no captcha field yet)

```text
dto/login/user/SignUpRequest      -> email, password           (add captchaToken)
dto/login/user/ForgotPasswordRequest -> email                  (add captchaToken)
dto/login/user/LoginRequest       -> userNameOrEmail, password (add optional captchaToken later)
```

### Frontend — already implemented

| Area | File | State |
| --- | --- | --- |
| Auth API client | `frontend/src/auth/api.ts` (`AuthApi`) | Has `register`, `login`, `requestPasswordReset`, `resetPassword`. CAPTCHA token must be added to request payloads here. |
| Auth DTO types | `frontend/src/auth/types.ts` | `RegisterRequest{email,password}`, `LoginRequest`, `ForgotPasswordRequest{email}` — no `captchaToken`. |
| Pages | `pages/RegisterPage.tsx`, `LoginPage.tsx`, `ForgotPasswordPage.tsx`, `ResetPasswordPage.tsx` | All exist. `RegisterPage` has a naive client-only `maxRequests` counter (not a real control) — CAPTCHA replaces this as the real anti-bot gate. |
| HTTP client | `frontend/src/axios/httpClient.ts` | Shared axios instance; no change needed for CAPTCHA. |
| Build tool | `frontend/package.json` (Vite + React 19) | No reCAPTCHA dependency yet. Env vars use the `VITE_` prefix. |

### What does NOT exist yet (all CAPTCHA work is greenfield)

```text
no CaptchaProperties / CaptchaVerifier / CaptchaService
no GoogleRecaptchaVerifier
no captchaToken on any DTO (backend or frontend)
no frontend captcha adapter/widget
no CAPTCHA env vars in .env.example
no rate limiting anywhere
```

## Provider Decision

Start with **Google reCAPTCHA** (project already uses Google OAuth/dev setup). Keep a provider abstraction:

```text
CaptchaVerifier (interface)
  CaptchaVerificationResult verify(String token, String action, String remoteIp)

GoogleRecaptchaVerifier (impl)
  calls Google siteverify with the backend-only secret
```

Controllers must never call Google directly.

## Backend Design

### Configuration (`config/CaptchaProperties.java`)

Mirror `PasswordRecoveryProperties` (`@ConfigurationProperties` + `@Validated`, registered in `SecurityConfig`):

```text
app.captcha.enabled            (boolean; false locally so tests/dev don't need a secret)
app.captcha.provider           (e.g. "google-recaptcha-v3")
app.captcha.secret             (backend-only; never sent to frontend)
app.captcha.minimum-score      (if reCAPTCHA v3)
app.captcha.login-required-mode (off | adaptive)
```

Frontend site key stays separate: `VITE_RECAPTCHA_SITE_KEY`. Never expose `app.captcha.secret` to React.

### Service boundary

```text
CaptchaService
  verifyRegistration(token, remoteIp)
  verifyForgotPassword(token, remoteIp)
  verifyLoginIfRequired(identifier, token, remoteIp)
```

Responsibilities: skip when `enabled=false`; delegate to `CaptchaVerifier`; validate success + expected action + score threshold; return structured failure without leaking provider internals; record failure metadata WITHOUT logging the raw token or secret (per `skills/security/security.md`).

### Placement (verify the business action, not just the route)

```text
AuthService.register             -> CaptchaService.verifyRegistration BEFORE dup-check/persistence
PasswordRecoveryService.requestReset -> CaptchaService.verifyForgotPassword BEFORE token creation
AuthService.login                -> CaptchaService.verifyLoginIfRequired (adaptive, phase 2)
```

### Failure behaviour / error contract

Add a `CaptchaVerificationException` handled by `GlobalExceptionHandler` returning a generic `ProblemDetail`:

```text
title:  CAPTCHA verification failed
detail: Could not verify this request.
status: 400  (recommended; see Decision D2)
```

```text
register:        invalid captcha -> generic ProblemDetail; no user created.
forgot password: invalid captcha -> generic failure; valid captcha + unknown email -> same generic
                 success as the normal forgot flow (no account enumeration).
login:           invalid captcha (when required) -> generic login failure; bad credentials keep
                 the existing 401 "Invalid credentials" behaviour.
```

Never surface provider error codes to the frontend (dev logs only).

### Rate limiting (planned alongside, separate task)

```text
per IP for register/forgot/login
per identifier-hash for login/forgot
per user id when the account is known
```

CAPTCHA alone is insufficient if challenges can be outsourced. Rate limiting is its own SC item; this plan only notes the dependency.

## Frontend Design

Add an adapter so pages stay provider-agnostic:

```text
frontend/src/security/captcha/types.ts      (CaptchaToken, CaptchaProvider interface)
frontend/src/security/captcha/provider.ts   (Google reCAPTCHA implementation)
```

Type updates in `frontend/src/auth/types.ts`:

```text
RegisterRequest.captchaToken?: string
ForgotPasswordRequest.captchaToken?: string
LoginRequest.captchaToken?: string
```

API client (`frontend/src/auth/api.ts`): pass `captchaToken` through `register`, `requestPasswordReset`, and (phase 2) `login` payloads.

Page integration:

```text
RegisterPage       obtains captchaToken before authApi.register()  (and drop the fake maxRequests gate)
ForgotPasswordPage obtains captchaToken before authApi.requestPasswordReset()
LoginPage          obtains captchaToken only when policy requires it
```

Do not store CAPTCHA tokens in `AuthProvider` — they are per-action artifacts, not session state.

Optional frontend cooldowns (for example disabling the submit button for 5 seconds
after a login/register attempt) can be added later for UX/backpressure, but they
are not security controls. The backend CAPTCHA verification and backend rate
limits remain authoritative.

## Environment

Add to `.env.example` (currently only has Google OAuth + JWT + mail vars):

```text
# CAPTCHA
CAPTCHA_ENABLED=false            # local/dev/test
CAPTCHA_PROVIDER=google-recaptcha-v3
CAPTCHA_SECRET=local-placeholder # backend only, from secret manager in prod
CAPTCHA_MINIMUM_SCORE=0.5
VITE_RECAPTCHA_SITE_KEY=local-dev-site-key
```

Production: `CAPTCHA_ENABLED=true`, secret from environment/secret manager, site key from frontend env.

## Testing Plan (follows `skills/testing/testing.md`)

Backend (integration-first, then unit; use a fake `CaptchaVerifier`):

```text
register rejects missing/invalid captcha when enabled (no user persisted)
register skips captcha when disabled
forgot password verifies captcha before token creation
verifier handles provider failure safely (no 500 leak)
provider secret/raw token never logged
invalid captcha returns generic ProblemDetail (assert no provider codes)
```

Frontend / manual:

```text
register page obtains token before submit
forgot page obtains token before submit
failed captcha creates neither account nor reset token
OAuth login, refresh, and logout flows are unaffected
```

## Implementation Order

```text
1. Add CaptchaProperties + register in SecurityConfig @EnableConfigurationProperties.
2. Add CaptchaVerifier interface + CaptchaVerificationResult + CaptchaService.
3. Add GoogleRecaptchaVerifier (backend-only secret, calls siteverify).
4. Add CaptchaVerificationException + GlobalExceptionHandler mapping.
5. Add captchaToken to SignUpRequest + ForgotPasswordRequest.
6. Wire CAPTCHA in AuthService.register (first), then PasswordRecoveryService.requestReset.
7. Add backend tests with a fake verifier (enabled/disabled/provider-failure).
8. Frontend: add captcha adapter, extend types + AuthApi, integrate Register + ForgotPassword pages.
9. Add CAPTCHA env vars to .env.example.
10. Phase 2: adaptive login CAPTCHA once failure counters / rate limiting exist.
```

## Decisions Needed

```text
D1 DECIDED: use reCAPTCHA v3 (score-based, invisible) for registration and
   forgot-password CAPTCHA. Login CAPTCHA remains off until D3 conditions exist.
D2 DECIDED: invalid captcha returns 400 Bad Request with a dedicated exception
   handler and security log metadata for abuse correlation, without logging the
   raw token, provider secret, or sensitive PII.
   Note: GlobalExceptionHandler currently maps AuthorizationDeniedException to 401,
   so reusing 403 semantics needs an explicit new handler.
D3 DECIDED: keep login CAPTCHA off until rate limiting / failure counters exist;
   do not add always-on login CAPTCHA now.
D4 DECIDED: use in-memory rate limiting first. Redis can replace it later if the
   app moves to multiple backend instances or shared Redis infrastructure is
   introduced for product/image caching.
```

## Permission Request (per AGENTS.md)

```text
P1 Approve registering CaptchaProperties in SecurityConfig (@EnableConfigurationProperties)
   and adding the CaptchaVerificationException handler to GlobalExceptionHandler.
   (No route/authorization rule changes and no DB schema changes are required for CAPTCHA.)
```

## Completion Criteria

```text
CAPTCHA verification happens only on the backend; secret never reaches the frontend.
Registration and forgot-password are protected without changing app sessions.
OAuth callback, refresh, and logout flows still work.
CAPTCHA can be disabled via configuration for local tests.
Backend tests cover enabled/disabled/provider-failure cases.
Frontend types and API calls include the captcha token only where needed.
```

### IMPORTANT
- Always run backend clean install through the backend Maven Wrapper (`cd backend && ./mvnw clean install`) and never commit anything before everything runs and builds.
