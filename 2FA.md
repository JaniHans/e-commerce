# SC-3.4 Optional User-Enabled 2FA Plan

Status: planning
Branch context: feature/security-oauth-roles/SC-3
Last updated: 2026-06-07

## Goal

Add optional user-enabled multi-factor authentication without breaking existing password login, Google OAuth login, refresh-token rotation, or frontend auth state.

Initial recommendation:

```text
Plan for TOTP first because it is implementable with the current backend/frontend stack.
Keep WebAuthn/passkeys as a later stronger authenticator option.
```

Target invariant:

```text
A user with 2FA enabled does not receive the app refresh cookie or app JWT access token until the second factor is verified.
```

## Official References

Use these as implementation constraints:

- OWASP Multifactor Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- NIST SP 800-63B Authentication and Lifecycle Management: https://pages.nist.gov/800-63-4/sp800-63b/
- Spring Security reference: https://docs.spring.io/spring-security/reference/
- Spring Security Passkeys/WebAuthn reference for later passkey work: https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/passkeys.html

Important constraints:

```text
MFA recovery must be designed as carefully as MFA enrollment.
Do not treat security questions as an acceptable second factor.
Second-factor success should elevate the authentication before app session issuance.
Resetting MFA should require strong account recovery controls.
```

## Current Implementation To Preserve

Current login path:

```text
POST /api/auth/login
-> AuthService.login
-> AuthenticationManager validates password
-> JwtTokenService creates access token
-> AuthController creates refresh cookie
-> frontend AuthProvider stores LoginResponse
```

Current OAuth path:

```text
Google callback
-> OAuth2LoginSuccessHandler
-> OAuthAccountService resolves internal User
-> RefreshTokenService issues refresh cookie
-> backend redirects to /oauth/callback
-> frontend calls /api/auth/refresh
-> AuthProvider stores normal LoginResponse-shaped session
```

2FA must integrate before app session issuance.

## Factor Choice

### First Implemented Factor: TOTP

TOTP is the pragmatic first choice because:

```text
backend can store a per-user secret
frontend can display QR/setup information
users can use authenticator apps
verification can happen in normal JSON endpoints
```

### Later Stronger Option: WebAuthn/Passkeys

Passkeys/WebAuthn are stronger but require more browser ceremony and persistence design.

Do not mix WebAuthn into the first TOTP implementation unless the branch explicitly changes scope.

## Backend Data Model

Add separate 2FA table rather than storing secret directly on `User`:

```text
two_factor_credential
  id UUID primary key
  user_id UUID not null references app_user(id)
  type varchar not null  -- TOTP first
  secret_ciphertext varchar not null
  enabled boolean not null
  verified_at timestamp null
  created_at timestamp not null
  updated_at timestamp null
  disabled_at timestamp null
```

Recovery codes table:

```text
two_factor_recovery_code
  id UUID primary key
  user_id UUID not null references app_user(id)
  code_hash varchar not null unique
  used_at timestamp null
  created_at timestamp not null
```

Security requirements:

```text
store TOTP secret encrypted or otherwise protected, not as plain text if avoidable
store recovery codes hashed, never raw
show recovery codes once
```

## Backend Flow: Enrollment

Authenticated user starts enrollment:

```text
POST /api/account/2fa/totp/setup
Authorization: Bearer access token
```

Backend:

```text
creates pending TOTP secret
returns otpauth URI or QR data
credential is not enabled yet
```

User confirms first valid code:

```text
POST /api/account/2fa/totp/confirm
Authorization: Bearer access token
body: code
```

Backend:

```text
verifies TOTP code
marks credential enabled
creates recovery codes
returns recovery codes once
```

## Backend Flow: Password Login With 2FA Enabled

Do not issue app JWT/refresh cookie immediately.

New login response shape:

```text
LoginResponse when 2FA disabled:
  current app session response

TwoFactorRequiredResponse when 2FA enabled:
  kind = two_factor_required
  challengeId
  expiresIn
```

Flow:

```text
POST /api/auth/login
-> password valid
-> user has 2FA enabled
-> create short-lived pending login challenge
-> return challengeId
-> do not create refresh cookie
-> do not return access token
```

Second step:

```text
POST /api/auth/2fa/verify
body: challengeId, code
```

On success:

```text
issue refresh token
set refresh cookie
return normal LoginResponse with app access token
```

Pending challenge persistence:

```text
two_factor_login_challenge
  id UUID primary key
  user_id UUID not null
  challenge_hash or random id
  created_at
  expires_at
  consumed_at
  failure_count
```

The challenge must be short-lived, single-use, and rate-limited.

## Backend Flow: OAuth Login With 2FA Enabled

Decision needed before implementation:

```text
Should app-level 2FA also apply after successful Google OAuth?
```

Production-biased recommendation:

```text
If the user enabled app-level 2FA, require it after OAuthAccountService resolves the internal User and before app refresh cookie issuance.
```

OAuth success handler then branches:

```text
OAuth2LoginSuccessHandler
-> resolve internal User
-> if 2FA disabled: current refresh-cookie handoff
-> if 2FA enabled: create pending 2FA challenge and redirect to frontend /2fa/verify?challenge=...
```

The app still must not place app access tokens in URLs.

## Frontend Design

Add pages:

```text
/account/security
/2fa/setup
/2fa/verify
```

Add auth API types:

```text
TwoFactorRequiredResponse
TwoFactorVerifyRequest
TwoFactorVerifyResponse
TwoFactorSetupResponse
TwoFactorConfirmRequest
RecoveryCodesResponse
```

AuthProvider changes:

```text
authenticatedSession remains only for fully authenticated app sessions
pending 2FA challenge should not be stored as authenticatedSession
```

LoginPage behavior:

```text
if login returns kind=login -> auth.login(session), navigate dashboard
if login returns kind=two_factor_required -> navigate /2fa/verify with challenge state
```

OAuthCallbackPage behavior later:

```text
if refresh succeeds -> current behavior
if backend redirects to /2fa/verify -> verify page handles second factor before refresh/session issue
```

## Recovery And Reset

Recovery codes are required before enabling 2FA in production.

Rules:

```text
show recovery codes once
store only hashed codes
using one recovery code marks it used
regenerating recovery codes invalidates old unused codes
MFA reset requires strong recovery path and should not be email-only if avoidable
```

Password reset interaction:

```text
successful password reset should revoke refresh sessions
it should not automatically disable 2FA
```

## SecurityConfig

Permit only second-factor verification endpoint if it uses challengeId rather than bearer token:

```text
/api/auth/2fa/verify
```

Protect enrollment and management endpoints:

```text
/api/account/2fa/** requires USER or ADMIN app JWT
```

Admin should not be able to read user TOTP secrets.

## Testing Plan

Backend tests:

```text
login without 2FA returns normal LoginResponse and refresh cookie
login with 2FA returns challenge and no refresh cookie
valid TOTP challenge returns normal session and sets refresh cookie
invalid TOTP increments failure count
expired challenge fails
consumed challenge cannot be reused
recovery code works once
password reset does not disable 2FA
OAuth resolved user with 2FA does not receive refresh cookie until second factor succeeds
```

Frontend/manual tests:

```text
LoginPage handles two_factor_required separately from login success
AuthProvider is not populated during pending 2FA
2FA verify page submits challenge plus code
successful verify stores normal session
failed verify stays on verify page with generic error
account security page enrolls and confirms TOTP
```

## Implementation Order

1. Finish SC-3.1 startup stability first: `JwtConfig`, datasource, OAuth account resolution.
2. Add 2FA entities and migrations.
3. Add TOTP service boundary and recovery-code service.
4. Add setup/confirm management endpoints behind JWT auth.
5. Add pending login challenge service.
6. Modify password login to branch into normal session or 2FA-required response.
7. Add `/api/auth/2fa/verify` session issuance.
8. Add frontend types and LoginPage branching.
9. Add setup/verify/account security pages.
10. Extend OAuth success handler to respect app-level 2FA.
11. Add tests for all challenge lifecycle and recovery paths.

## Completion Criteria

```text
2FA disabled users keep current login behavior
2FA enabled users do not receive refresh cookie/access token before second factor
AuthProvider stores only fully authenticated sessions
TOTP enrollment requires current authenticated user
recovery codes are hashed and single-use
refresh sessions are not accidentally issued during pending 2FA
OAuth and password login converge on the same final app session shape
```