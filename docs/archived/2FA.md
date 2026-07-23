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

## Discussion Summary (2026-06-28): Login Branching And The Verify Correlator

This section captures a design discussion about how to integrate the 2FA
ceremony into the existing password login while keeping the current flow intact.

### Starting question

Where in `AuthService.login` (backend/src/main/java/backend/service/AuthService.java)
do we distinguish early that a 2FA-enabled user must NOT receive a JWT access token
or a refresh token?

### Key finding: login is not decoupled from token issuance

The access token is created inside `AuthService.login` (`generateAccessTokenOnLogin`),
but the refresh cookie is issued separately in `AuthController.login`
(backend/src/main/java/backend/controller/AuthController.java) AFTER `login` returns:

```text
login() -> creates access token, returns LoginResponse
controller -> unconditionally calls refreshTokenService.issueInitialRefreshToken(...)
           -> unconditionally calls authCookieService.addCookieForTheBrowser(...)
```

Consequence: branching only inside `login()` is not enough. Because no exception is
thrown, the controller would still issue the refresh cookie. The 2FA branch must be
visible to BOTH the service (skip access token) and the controller (skip refresh cookie).
This is the decoupling problem to solve.

### Decision 1: how the response signals "2FA required"

Rejected: `response.getMessage().contains("2FA")`.
Reason: `message` is free, human-facing text (i18n, rewording, typos) and would
silently break control flow, potentially issuing a refresh token to a 2FA user.

Chosen: an explicit `boolean twoFactorRequired` on `LoginResponse` as the single
backend source of truth. Both `AuthService` and `AuthController` branch on this boolean.
A `kind` literal (`"login" | "two_factor_required"`) may be added purely as a frontend
TypeScript discriminated-union helper; it is compiler-checked (a closed literal union),
unlike a free message string. Backend control flow depends on the boolean, not on `kind`.

### Decision 2: how the verify step identifies the user (the correlator)

This is the security-critical decision. Several options were analysed.

Rejected option: send the user UUID from the frontend to `/api/auth/2fa/verify`.

```text
Risk (MFA bypass):
- userId is an identifier, not proof of passing the first factor.
- It is already returned in LoginResponse and may be enumerable / not secret.
- If verify accepts { userId, code }, an attacker who knows any userId can
  brute-force the 6-digit TOTP (10^6 space) against any account WITHOUT ever
  passing the password step. The first factor is removed from the equation.
```

Rejected option: return the normal full access token from login and only withhold
the refresh token.

```text
Risk (MFA bypass via bearer token):
- generateAccessTokenOnLogin embeds claim Role=USER.
- SecurityConfig (backend/src/main/java/backend/config/SecurityConfig.java) maps the
  Role claim to a USER authority via jwtAuthenticationConverter, and oauth2ResourceServer
  accepts any valid signed JWT.
- A 2FA-enabled user (or anyone holding that token, e.g. stolen/used outside the frontend)
  can call /api/profile/** directly and skip /2fa/verify entirely.
- Even a "harmless" role does not help: anyRequest().authenticated() lets ANY valid JWT
  through every endpoint guarded only by authenticated() (e.g. /api/demo).
- A JWT is a bearer credential: whoever holds it is authenticated.
```

Security principle agreed:

```text
Before the second factor is verified, the client must hold NO credential that the
resource server accepts for real resources. (Matches the target invariant above.)
```

How the backend then identifies the user during the ceremony: it does NOT trust a
client-asserted identity. It derives the user from a server-minted correlator that was
only issued after the password step succeeded.

### Possible safe solutions

Option A (stateful challenge) - recommended, already matches the plan above
(see `two_factor_login_challenge`, the "Backend Flow: Password Login With 2FA Enabled"
section):

```text
login (password OK, 2FA enabled)
  -> create random, single-use, short-lived challengeId
  -> persist challengeId -> userId, expiresAt, consumed, failureCount
  -> return { twoFactorRequired: true, challengeId }, NO access token, NO refresh cookie

POST /api/auth/2fa/verify { challengeId, code }
  -> look up row by challengeId to resolve userId (server-side, not client-asserted)
  -> check not expired, not consumed, rate-limited
  -> verify TOTP / recovery code
  -> consume the row
  -> only now issue access token + refresh cookie (normal LoginResponse)
```

Pros: client holds nothing valuable before 2FA; single-use, expiry, rate-limit and
audit trail are natural. Cons: needs a table/persistence.

Option B (stateless pre-auth token) - viable but easier to get wrong:

```text
login -> short-lived signed pre-auth token (separate audience / scope=PRE_2FA), no refresh cookie
/api/auth/2fa/verify is permitAll and validates the pre-auth token ITSELF
the global oauth2ResourceServer jwt chain must NOT treat this token as full authentication
```

Pros: no new table. Cons: mixes pre-auth and resource-server semantics; must ensure the
same signed token cannot pass anyRequest().authenticated() elsewhere. Higher chance of a
subtle bypass.

### Recommendation

Use Option A. The controller branch stays close to the originally proposed shape
(branch on `twoFactorRequired`), but the login response carries a `challengeId` instead
of any token. This keeps the existing 2FA-disabled flow byte-for-byte identical.

### Official References For Resolving This Conflict

The core conflict is: how to represent a "password passed but second factor pending"
state without handing the client any credential the resource server honors. Use these
official sources as implementation constraints.

Pending / partial authentication and second-factor ordering:

- OWASP Multifactor Authentication Cheat Sheet (second factor must build on a completed
  first factor; do not weaken the flow): https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet (login flow and generic error handling):
  https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Session Management Cheat Sheet (short-lived, single-use, server-side state for the
  pending challenge): https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- NIST SP 800-63B, Authenticator Assurance Levels and reauthentication (AAL2 requires two
  factors; the session must not be elevated before the second factor):
  https://pages.nist.gov/800-63-4/sp800-63b/

Preventing the bearer-token bypass (why a normal access token must not be issued early):

- Spring Security Authorization Architecture (authorities and how authenticated() differs
  from authority checks): https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html
- Spring Security - Authorize HttpServletRequests (anyRequest().authenticated() accepts any
  valid principal; scope/authority rules are what restrict it):
  https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html
- Spring Security - OAuth2 Resource Server JWT (how a signed JWT becomes an authenticated
  principal, and claim-to-authority mapping):
  https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html

TOTP algorithm constraints (for the verify step itself):

- RFC 6238 TOTP: https://datatracker.ietf.org/doc/html/rfc6238
- RFC 4226 HOTP: https://datatracker.ietf.org/doc/html/rfc4226

How these resolve the conflict:

```text
- OWASP MFA + NIST 800-63B: the second factor must gate session issuance, so no access
  token / refresh cookie before verify (the target invariant).
- OWASP Session Management: model the pending state as a short-lived, single-use,
  rate-limited server-side challenge (Option A) rather than a client-asserted identity.
- Spring Security authorization + resource-server docs: confirm that any valid signed JWT
  satisfies anyRequest().authenticated(), which is exactly why returning the normal access
  token early is unsafe; if Option B (pre-auth token) is ever chosen, it must be scoped and
  excluded from the resource-server chain.
- RFC 6238/4226: constrain the actual code verification at /api/auth/2fa/verify.
```

## Decided

```text
1. Correlator: confirm Option A (stateful challenge)
2. LoginResponse shape: confirm fields. add boolean twoFactorRequired (+ optional
   challengeId; accessToken null/empty when 2FA required). Decide whether to keep one DTO or
   introduce a separate TwoFactorRequiredResponse / sealed LoginOutcome type.
3. Where the "2FA enabled" flag is read: confirm how SecurityUser / JpaUserDetailsService
   loads the enabled state from two_factor_credential without bloating the User entity.
4. Transaction boundary: lives in a dedicated TwoFactorChallengeService with its own boundary
5. Challenge lifetime 60 seconds, max failure count - 5, and rate-limit thresholds (concrete numbers).
6. OAuth path: whether app-level 2FA also applies after Google OAuth (see "Backend Flow:
   OAuth Login With 2FA Enabled"); Yes it does
7. SecurityConfig: exact rule for /api/auth/2fa/verify (permitAll + challengeId) and ensuring
   no pre-2FA credential can reach anyRequest().authenticated() endpoints.
8. Frontend: confirm kind discriminated-union usage and that AuthProvider is not populated
   during the pending 2FA state. Authprovider wont populate during pending 2FA state. There must be a discrimanted union field that is received from AuthToken that decides 2fa is required
```

## Status update (2026-07-03): ADMIN + confirmed-2FA policy explicitly deferred

`2FA-review.md` (P1-2) flagged that `2FA-plan.md` §16/§18 require ADMIN accounts to have
confirmed 2FA before promotion, but no code enforces this today.

Investigation: there is currently no code path anywhere in the backend that promotes a user to
`Role.ADMIN` (no admin-promotion endpoint/service exists yet). `Role.ADMIN` is only ever assigned
by direct database seeding today. Consequently there is no promotion call site to hook a
"require confirmed 2FA first" check into, and adding one now would mean guessing at an interface
that does not exist.

Decision: explicitly deferred, not implemented in this pass. This must be picked up as part of
whichever change first introduces an ADMIN-promotion path, at which point that change should:

```text
- reject promotion to ADMIN unless TwoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)
- (optionally) reject login for an existing ADMIN whose 2FA was later disabled, per §16/§18
```

This status line should be removed once that enforcement lands alongside the promotion path.