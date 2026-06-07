# SC-3.5 Security Frontend Interfaces Plan

Status: planning
Branch context: feature/security-oauth-roles/SC-3
Last updated: 2026-06-07

## Goal

Create the frontend interface layer for the remaining SC-3 security features without duplicating backend session logic.

Covered feature plans:

```text
SC-3.2 password recovery and reset
SC-3.3 CAPTCHA and anti-automation
SC-3.4 optional user-enabled 2FA
```

Target invariant:

```text
Only a completed app session is stored in AuthProvider.
Password recovery, CAPTCHA, and pending 2FA are transient flows outside authenticatedSession.
```

## Official References

Use these for frontend/security behavior:

- OWASP Forgot Password Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- OWASP Multifactor Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Bot Management and Anti-Automation Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Bot_Management_and_Anti-Automation_Cheat_Sheet.html
- Google reCAPTCHA frontend and verification docs: https://developers.google.com/recaptcha
- Project TypeScript standards: agentic-workflows/typescript/typescript-code-standards.md

## Current Frontend To Preserve

Current files:

```text
frontend/src/auth/api.ts
frontend/src/auth/types.ts
frontend/src/context/AuthProvider.tsx
frontend/src/app/App.tsx
frontend/src/pages/OAuthCallbackPage.tsx
frontend/src/components/PrivateRoute.tsx
```

Current behavior:

```text
password login stores LoginResponse in AuthProvider
Google OAuth callback calls refresh and stores LoginResponse-shaped session
PrivateRoute depends on authenticatedSession
refresh cookie is HttpOnly and not readable by JavaScript
```

Do not move refresh cookie into frontend state.

## Type Organization

Prefer feature-based security frontend modules:

```text
frontend/src/security/password-recovery/types.ts
frontend/src/security/password-recovery/api.ts
frontend/src/security/captcha/types.ts
frontend/src/security/captcha/provider.ts
frontend/src/security/two-factor/types.ts
frontend/src/security/two-factor/api.ts
```

Keep existing `frontend/src/auth/types.ts` for core session/auth results.

If the auth result union grows, normalize it deliberately:

```text
AuthResult
  | LoginResponse
  | RegisterResponse
  | TwoFactorRequiredResponse
  | ErrorResponse
```

Do not add unrelated password-recovery response types to the login result union unless the same API function can return them.

## Routes

Planned routes:

```text
/forgot-password
/reset-password
/2fa/verify
/account/security
/2fa/setup
```

Route ownership:

```text
/forgot-password public
/reset-password public but token-gated by backend
/2fa/verify public or semi-public challenge route
/account/security protected by PrivateRoute
/2fa/setup protected by PrivateRoute
```

## Password Recovery UI

Pages:

```text
ForgotPasswordPage
ResetPasswordPage
```

Behavior:

```text
ForgotPasswordPage asks for email.
If CAPTCHA is enabled, page obtains captcha token.
Frontend always shows generic success on accepted request.
ResetPasswordPage reads token from URL query string.
ResetPasswordPage submits token plus new password.
Successful reset navigates to login.
```

Security constraints:

```text
do not auto-login after reset
do not store reset token in AuthProvider
do not reveal whether email exists
do not log token to console
```

## CAPTCHA UI

Provider abstraction:

```text
CaptchaProvider
  getToken(action): Promise<string>
```

Usage:

```text
RegisterPage -> captcha token -> register request
ForgotPasswordPage -> captcha token -> forgot request
LoginPage -> captcha token only if adaptive policy requires it
```

Keep provider details outside page business logic so Google reCAPTCHA can be replaced later.

## 2FA UI

Login branching:

```text
login(request)
-> kind=login: AuthProvider.login(session), navigate /dashboard
-> kind=two_factor_required: navigate /2fa/verify with challengeId
-> kind=error: show login error
```

Verify page:

```text
/2fa/verify
-> submit challengeId plus code
-> backend returns normal LoginResponse on success
-> AuthProvider.login(session)
-> navigate /dashboard
```

Account security pages:

```text
/account/security shows 2FA status and actions
/2fa/setup starts TOTP enrollment and confirms first code
```

Security constraints:

```text
pending 2FA challenge is not an authenticated session
recovery codes are shown once and never stored in AuthProvider
frontend route protection is UX only; backend enforces real access
```

## API Client Standards

Use the existing API style but tighten result typing:

```text
return discriminated unions instead of throwing for expected HTTP failures
use credentials: include only when cookies must be sent
send bearer access token only for protected account-security endpoints
use unknown narrowing for error bodies rather than any
```

Expected modules:

```text
requestPasswordReset()
resetPassword()
verifyTwoFactorLogin()
startTotpSetup()
confirmTotpSetup()
disableTwoFactor()
regenerateRecoveryCodes()
getCaptchaToken()
```

## AuthProvider Boundary

AuthProvider should remain small:

```text
authenticatedSession: LoginResponse | null
login(session)
logout()
```

Do not add these to AuthProvider as permanent global state:

```text
captcha token
password reset token
pending 2FA challenge
TOTP setup secret
recovery codes
```

Those belong to route-local state or feature-specific components.

## Testing Plan

Frontend tests or manual checks:

```text
forgot password generic success does not reveal account existence
reset password handles missing token and backend failure
register sends captcha token when provider is enabled
login handles normal success, two_factor_required, and error results
2FA verify stores session only after successful verification
OAuth callback still refreshes and stores session normally
PrivateRoute still blocks unauthenticated dashboard access
```

## Implementation Order

1. Normalize `frontend/src/auth/types.ts` so login/register/refresh/session types are explicit and include authority if backend returns it.
2. Add password-recovery frontend module and routes.
3. Add CAPTCHA adapter and wire registration plus forgot-password pages.
4. Add two-factor result type and LoginPage branching.
5. Add `/2fa/verify` page.
6. Add account security and setup pages after backend management endpoints exist.
7. Add tests/manual scripts for password recovery, CAPTCHA, and 2FA happy/failure paths.

## Completion Criteria

```text
SC-3 security pages compile with strict TypeScript
AuthProvider remains session-only
password recovery and 2FA pending states do not masquerade as authenticated sessions
CAPTCHA provider details stay isolated
OAuth callback and password login still converge on the same app session shape
frontend API clients match backend DTOs
```