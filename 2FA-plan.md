# Optional User-Enabled 2FA (TOTP) Implementation Plan

Status: planning (no code yet)
Branch context: feature/security-password-recovery/SC-3.1
Last updated: 2026-06-18
Supersedes the high-level notes in `2FA.md` by binding them to the current codebase.

> AGENTS.md requires explicit approval before changing Security configuration or
> the database domain model. This document is that proposal. Nothing here is to be
> implemented until the "Approval gates" section is signed off.

---

## 1. Goal and scope

Add **optional** two-factor authentication that a user enables themselves from
**Account Settings → Security** (`/my-account`, the `security` panel added in the
frontend). 2FA must be:

- Opt-in, never forced. Users without 2FA keep the exact current login behavior.
- Mandatory for ADMIN accounts by policy: an account must have confirmed 2FA
  before it is promoted to ADMIN.
- Layered on top of the existing password login and Google OAuth login.
- Built first as **TOTP** (RFC 6238 authenticator-app codes). WebAuthn/passkeys
  remain a possible later, stronger factor and are explicitly out of scope here.

### Core security invariant

```text
A user with 2FA enabled receives NO app refresh cookie and NO app JWT access token
until the second factor (TOTP code or recovery code) is verified.
```

This invariant applies to both password login and OAuth login.

---

## 2. Official references (implementation constraints)

Per `skills/security/security.md` and AGENTS.md, follow only official sources:

- OWASP Multifactor Authentication Cheat Sheet — https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html
- OWASP Authentication Cheat Sheet — https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html
- OWASP Session Management Cheat Sheet — https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- NIST SP 800-63B (TOTP = "Single-Factor OTP Device") — https://pages.nist.gov/800-63-4/sp800-63b/
- Spring Security reference — https://docs.spring.io/spring-security/reference/
- Spring Boot reference (config properties, mail, validation) — https://docs.spring.io/spring-boot/reference/
- RFC 6238 (TOTP) — https://www.rfc-editor.org/rfc/rfc6238 ; RFC 4226 (HOTP) — https://www.rfc-editor.org/rfc/rfc4226

Non-negotiable rules carried from OWASP/NIST:

```text
- Protect the TOTP shared secret at rest (encrypt; never log; never return after enrollment).
- Store recovery codes hashed (same posture as passwords), show them exactly once.
- The second factor must elevate authentication BEFORE any app session is issued.
- The login challenge must be short-lived, single-use, and rate-limited.
- MFA recovery must be as carefully controlled as MFA enrollment.
```

---

## 3. Current system this plan must preserve

Mapping to the real classes so integration points are unambiguous.

Password login (today):

```text
POST /api/auth/login  (AuthController.login)
  -> AuthService.login
       -> AuthenticationManager.authenticate (DaoAuthenticationProvider + JpaUserDetailsService)
       -> JwtTokenService.generateAccessTokenOnLogin
       -> returns LoginResponse(id, accessToken, "Bearer", expiresIn, msg, true, role)
  -> RefreshTokenService.issueInitialRefreshToken(userId)
  -> AuthCookieService.addCookieForTheBrowser(...)   // HttpOnly refresh cookie
```

OAuth login (today):

```text
Google callback
  -> OAuth2LoginSuccessHandler.onAuthenticationSuccess
       -> OAuthAccountService.resolveInternalUser
       -> RefreshTokenService.issueInitialRefreshToken
       -> AuthCookieService.addCookieForTheBrowser
       -> redirect to OAuthLoginProperties.successRedirectUrl (frontend /oauth/callback)
  -> frontend calls /api/auth/refresh -> AuthProvider stores LoginResponse-shaped session
```

Key existing building blocks to reuse rather than reinvent:

- `SecurityConfig` — stateless JWT resource server, `permitAll` allow-list, role matchers.
- `JwtTokenService` — access-token minting (claim `Role`).
- `RefreshTokenService` — hashed, rotating, family-tracked refresh tokens.
- `SecurityUser` — `UserDetails` exposing `getId()` and `getRole()`.
- Token persistence pattern from `PasswordResetToken` (store **hash**, `createdAt`,
  `expiresAt`, `usedAt`) + a static generator (`PasswordResetTokenGenerator`,
  `RefreshTokenGenerator`) for secure random + hashing.
- Config pattern from `PasswordRecoveryProperties` (`@ConfigurationProperties` +
  `@Validated`, registered in `SecurityConfig` `@EnableConfigurationProperties`).
- Flyway migrations `V1..V10`; next free numbers are **V11, V12, V13**.

---

## 4. Design decisions

| Decision | Choice | Rationale |
| --- | --- | --- |
| First factor | TOTP (RFC 6238) | Implementable on current stack; no WebAuthn ceremony. |
| Storage location | Separate tables, not columns on `User`/`Authority` | Keeps the aggregate clean; matches `PasswordCredential`/`PasswordResetToken` style. |
| ADMIN requirement | Require confirmed 2FA before ADMIN promotion | Avoids a special "setup-only admin session" path and ensures every ADMIN login goes through MFA. |
| Secret protection | Encrypt secret at rest (AES-GCM) with a key from config | OWASP: protect the shared secret. |
| Recovery | Hashed single-use recovery codes, shown once | OWASP/NIST recovery requirement. |
| Login challenge | DB-backed, hashed, short-lived, single-use, rate-limited | Mirrors the project's DB-token approach (`RefreshToken`, `PasswordResetToken`). |
| Login response | Discriminated: normal `LoginResponse` OR `TwoFactorRequiredResponse` | Frontend can branch without breaking existing shape. |
| Scope guard | TOTP only; WebAuthn later | Avoid scope creep in SC-3.1. |

---

## 5. Database design (Flyway)

New tables, written in the existing migration style (explicit `pk_`/`fk_`/`uc_`
constraints, `app_user(id)` FKs). Column casing snake_case, types matching V6/V10.

### V11 — `two_factor_credential`

One row per user (the user's TOTP enrollment).

```sql
CREATE TABLE two_factor_credential
(
    id                 UUID         NOT NULL,
    user_id            UUID         NOT NULL,
    type               VARCHAR(32)  NOT NULL,      -- 'TOTP' for now
    secret_ciphertext  VARCHAR(512) NOT NULL,      -- encrypted TOTP secret, never plaintext
    enabled            BOOLEAN      NOT NULL,       -- false while pending confirmation
    confirmed_at       TIMESTAMP,                  -- set when first valid code confirmed
    created_at         TIMESTAMP    NOT NULL,
    updated_at         TIMESTAMP,
    disabled_at        TIMESTAMP,
    CONSTRAINT pk_two_factor_credential PRIMARY KEY (id)
);

ALTER TABLE two_factor_credential
    ADD CONSTRAINT fk_two_factor_credential_user
    FOREIGN KEY (user_id) REFERENCES app_user (id);

ALTER TABLE two_factor_credential
    ADD CONSTRAINT uc_two_factor_credential_user UNIQUE (user_id);
```

### V12 — `two_factor_recovery_code`

Many rows per user; each is single-use.

```sql
CREATE TABLE two_factor_recovery_code
(
    id          UUID         NOT NULL,
    user_id     UUID         NOT NULL,
    code_hash   VARCHAR(255) NOT NULL,
    used_at     TIMESTAMP,
    created_at  TIMESTAMP    NOT NULL,
    CONSTRAINT pk_two_factor_recovery_code PRIMARY KEY (id)
);

ALTER TABLE two_factor_recovery_code
    ADD CONSTRAINT fk_two_factor_recovery_code_user
    FOREIGN KEY (user_id) REFERENCES app_user (id);

ALTER TABLE two_factor_recovery_code
    ADD CONSTRAINT uc_two_factor_recovery_code_hash UNIQUE (code_hash);
```

### V13 — `two_factor_login_challenge`

Short-lived pending second-factor challenge created after a valid first factor.

```sql
CREATE TABLE two_factor_login_challenge
(
    id              UUID         NOT NULL,
    user_id         UUID         NOT NULL,
    challenge_hash  VARCHAR(255) NOT NULL,   -- hash of the opaque challenge id handed to client
    created_at      TIMESTAMP    NOT NULL,
    expires_at      TIMESTAMP    NOT NULL,
    consumed_at     TIMESTAMP,
    failure_count   INT          NOT NULL,
    CONSTRAINT pk_two_factor_login_challenge PRIMARY KEY (id)
);

ALTER TABLE two_factor_login_challenge
    ADD CONSTRAINT fk_two_factor_login_challenge_user
    FOREIGN KEY (user_id) REFERENCES app_user (id);

ALTER TABLE two_factor_login_challenge
    ADD CONSTRAINT uc_two_factor_login_challenge_hash UNIQUE (challenge_hash);
```

> Migrations are forward-only and must be validated locally with
> `cd backend && ./mvnw spring-boot:run` (per `skills/tasks/commands.md` `migrate`),
> never via Docker, and entities must match — never edit existing migrations.

---

## 6. JPA entities (mirroring existing patterns)

New classes under `backend.entity`, Lombok `@Getter/@Setter`, `@GeneratedValue(UUID)`,
`@Table(name=...)`, `@ManyToOne(LAZY)` / `@OneToOne` to `User` exactly like
`PasswordResetToken` and `PasswordCredential`.

```text
TwoFactorCredential       -> table two_factor_credential   (@OneToOne user)
  id, user, type, secretCiphertext, enabled, confirmedAt, createdAt, updatedAt, disabledAt

TwoFactorRecoveryCode     -> table two_factor_recovery_code (@ManyToOne user)
  id, user, codeHash, usedAt, createdAt

TwoFactorLoginChallenge   -> table two_factor_login_challenge (@ManyToOne user)
  id, user, challengeHash, createdAt, expiresAt, consumedAt, failureCount
```

Optional convenience: a `@OneToOne(mappedBy = "user") TwoFactorCredential twoFactor`
back-reference on `User` (LAZY) to answer "is 2FA enabled?" — only if it does not
disturb existing eager `authority` loading. Prefer a repository lookup
`existsByUserIdAndEnabledTrue(...)` to avoid touching the `User` aggregate.

New `backend.repository` interfaces (Spring Data JPA):

```text
TwoFactorCredentialRepository      findByUserId, existsByUserIdAndEnabledTrue
TwoFactorRecoveryCodeRepository    findByUserIdAndCodeHashAndUsedAtIsNull, deleteByUserId
TwoFactorLoginChallengeRepository  findByChallengeHash, deleteExpired(before)
```

---

## 7. Configuration properties

New `TwoFactorProperties` following `PasswordRecoveryProperties`:

```text
@ConfigurationProperties(prefix = "app.two-factor") @Validated
  issuer            String   (label shown in the authenticator app, e.g. "NaturalMente Amati")
  timeStepSeconds   int      (default 30)
  codeDigits        int      (default 6)
  verificationWindow int     (allowed +/- steps for clock drift, default 1)
  challengeExpiry   Duration (e.g. PT5M)
  maxChallengeFailures int   (e.g. 5)
  recoveryCodeCount int      (e.g. 10)
  secretEncryptionKey String (base64; for AES-GCM at-rest encryption)
```

Register it in `SecurityConfig` `@EnableConfigurationProperties({... , TwoFactorProperties.class})`.
Provide values per profile in `application*.properties`; the encryption key must
come from environment/secret, not committed.

---

## 8. Service layer business logic

Keep services single-responsibility (consistent with `AuthService`,
`RefreshTokenService`, `PasswordRecoveryService`). Proposed services:

### 8.1 `TotpService` (pure crypto boundary)

```text
generateSecret(): raw base32 secret
buildOtpAuthUri(secret, accountLabel): otpauth://totp/{issuer}:{label}?secret=...&issuer=...&digits=...&period=...
verifyCode(secret, code, window): boolean   // RFC 6238, constant-time compare
```

Library decision (see §13). No persistence here; no logging of secret/code.

### 8.2 `TwoFactorSecretCipher` (at-rest protection)

```text
encrypt(rawSecret): secretCiphertext   // AES-GCM with key from TwoFactorProperties
decrypt(secretCiphertext): rawSecret
```

### 8.3 `TwoFactorEnrollmentService` (`@Transactional` for writes)

```text
beginSetup(userId):
  - require no enabled credential already
  - generate secret, encrypt, upsert TwoFactorCredential(enabled=false)
  - return otpauth URI + base32 secret (for manual entry) — ONE TIME, setup only

confirmSetup(userId, code):
  - load pending credential, decrypt secret
  - TotpService.verifyCode; on success enabled=true, confirmedAt=now
  - generate recovery codes (RecoveryCodeService), return them ONCE

disable(userId, currentFactorProof):
  - require a fresh TOTP code or recovery code (re-auth) before disabling
  - mark disabled_at, enabled=false, delete recovery codes, delete pending challenges
```

### 8.4 `RecoveryCodeService` (`@Transactional`)

```text
generate(userId, count): returns raw codes once; stores only hashes (PasswordEncoder/SHA-256+salt)
consume(userId, rawCode): finds unused matching hash, marks used_at; false if none
regenerate(userId): invalidates old unused codes, issues a new set
```

### 8.5 `TwoFactorChallengeService` (`@Transactional`)

```text
createChallenge(userId):
  - generate opaque random id (RefreshTokenGenerator-style), store challenge_hash
  - createdAt, expiresAt = now + challengeExpiry, failureCount=0
  - return raw opaque challengeId to caller (never stored raw)

verifyChallenge(challengeId, code):
  - lookup by hash; reject if missing/consumed/expired
  - if failureCount >= max -> reject (and consume/lock)
  - verify code as TOTP OR recovery code
  - on success: consumedAt=now, return userId (caller issues session)
  - on failure: failureCount++, generic error
```

### 8.6 `AuthService.login` change (the only behavioral fork)

```text
authenticate password as today
if TwoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId):
    challengeId = TwoFactorChallengeService.createChallenge(userId)
    return TwoFactorRequiredResult(challengeId, expiresIn)   // NO token, NO cookie
else if user has ADMIN role:
    reject login as policy violation; ADMIN accounts must enroll 2FA before promotion
else:
    return current LoginResponse (unchanged)
```

`AuthController.login` then only issues the refresh cookie when the result is a
full `LoginResponse`; for the 2FA-required result it returns the challenge body
with **no** `Set-Cookie`.

Admin accounts are not given a temporary setup-only session during login. The
promotion path must enforce that a user has already confirmed 2FA before their
role becomes ADMIN.

---

## 9. Endpoints

### 9.1 Enrollment / management (require app JWT; behind resource server)

```text
POST /api/account/2fa/totp/setup     -> { otpauthUri, secret }     (begins setup)
POST /api/account/2fa/totp/confirm   -> { recoveryCodes[] }        body: { code }
POST /api/account/2fa/disable        -> 204                        body: { code | recoveryCode }
GET  /api/account/2fa/status         -> { enabled, confirmedAt }
POST /api/account/2fa/recovery-codes -> { recoveryCodes[] }        (regenerate)
```

The authenticated principal (`SecurityUser.getId()`) identifies the user; the
client never passes a user id for these.

### 9.2 Second-factor login step (no app JWT yet — uses challengeId)

```text
POST /api/auth/2fa/verify
  body: { challengeId, code }       // code = TOTP or recovery code
  success: sets refresh cookie + returns normal LoginResponse (access token)
  failure: 401 generic error
```

### 9.3 DTOs (in `backend.dto.login.user` to match current layout)

```text
TwoFactorRequiredResponse { kind="two_factor_required", challengeId, expiresIn }
TwoFactorVerifyRequest    { challengeId, code }
TwoFactorSetupResponse    { otpauthUri, secret }
TwoFactorConfirmRequest   { code }
RecoveryCodesResponse     { recoveryCodes[] }
```

The login endpoint becomes a union: HTTP 200 with either `LoginResponse` or
`TwoFactorRequiredResponse`. Document both in the OpenAPI contract
(`skills/openapi`, `docs/api/README.md`).

---

## 10. SecurityConfig changes

Add to the `permitAll` allow-list only the second-factor verify endpoint (it has
no bearer token yet, only a one-time challenge id):

```text
permitAll: "/api/auth/2fa/verify"
```

Protect enrollment/management behind an authenticated app session. Because
matchers currently gate `/api/profile/**` etc. with `hasAuthority("USER")`,
add:

```text
"/api/account/2fa/**"  -> authenticated() (USER or ADMIN)
```

Constraints:

```text
- Stay stateless; no server HTTP session is introduced.
- ADMIN must NOT be able to read another user's TOTP secret or recovery codes.
- ADMIN promotion must require already-confirmed 2FA; do not create a privileged
  2FA setup exception during login.
- /api/auth/2fa/verify must be rate-limited (per challenge failureCount + ideally per IP).
```

This is a Security configuration change and therefore requires approval (§16).

---

## 11. Frontend integration

Entry point already exists: **Account Settings → Security** panel at `/my-account`.

Changes:

```text
Account Security (in /my-account, "security" panel becomes actionable):
  - if status.enabled=false: "Enable 2FA" -> setup flow
  - setup: call /setup, render QR from otpauthUri + manual secret, input code -> /confirm
  - on confirm: show recovery codes once with explicit "save these" acknowledgement
  - if status.enabled=true: show "Disable 2FA" (requires a code) and "Regenerate recovery codes"

auth/types.ts: add TwoFactorRequiredResponse + the request/response types from §9.3
auth/api.ts (AuthApi): add setup/confirm/disable/status/regenerate + verifyTwoFactor(challengeId, code)

LoginPage.handleSubmit:
  - data.kind === "login"               -> context.login(session), redirect (current behavior)
  - data.kind === "two_factor_required" -> navigate to /2fa/verify with challengeId in route state
    (do NOT call context.login; AuthProvider must stay empty during pending 2FA)

New page /2fa/verify:
  - submit { challengeId, code } to /api/auth/2fa/verify
  - on success: context.login(session) then redirect to "/" (or "/admin" for ADMIN)
  - on failure: stay, generic error, respect challenge expiry
```

`AuthProvider` rule: the pending challenge is never stored as `authenticatedSession`.
A QR-rendering dependency (e.g. a small QR component) is a frontend decision to confirm.

---

## 12. OAuth login with 2FA enabled

Decision (production-biased, recommended): app-level 2FA also applies after Google
OAuth, because the second factor is an app control, not a Google control.

```text
OAuth2LoginSuccessHandler.onAuthenticationSuccess:
  resolve internal User (unchanged)
  if 2FA enabled:
      create challenge (TwoFactorChallengeService)
      redirect to frontend /2fa/verify?challenge=...   // opaque id only
      DO NOT issue refresh cookie here
  else:
      current behavior (issue refresh cookie, redirect to successRedirectUrl)
```

Never place app access tokens in a URL; only the opaque challenge id may appear,
and it is single-use and short-lived. This is an additional Security-config-adjacent
change and is part of the approval gate.

---

## 13. Library choice (decision needed)

TOTP options on the JVM:

```text
A) dev.samstevens.totp        - QR + TOTP helpers, popular, MIT
B) com.eatthepath:java-otp    - minimal RFC 6238 TOTP, no QR
C) hand-rolled RFC 6238 over javax crypto HMAC (no extra dep)
```

Recommendation: start with (B) `java-otp` for verification and generate the
`otpauth://` URI ourselves (frontend renders the QR), keeping the dependency
surface small. Confirm before adding any dependency.

---

## 14. Threats and mitigations

```text
Brute force of TOTP/recovery  -> challenge failureCount cap + expiry + generic errors; consider IP throttling
Secret theft from DB          -> AES-GCM encryption at rest; secret never returned post-enrollment; never logged
Recovery code theft           -> stored hashed; single-use; shown once; regenerate invalidates old
Challenge replay              -> single-use (consumed_at) + short expiry + hashed lookup
Session issued too early      -> cookie/token only minted in /2fa/verify success path
Password reset bypassing 2FA  -> password reset revokes refresh sessions but MUST NOT disable 2FA
Clock drift                   -> verificationWindow (+/- steps) configurable, default 1
```

---

## 15. Testing plan (per `skills/testing/testing.md`)

Backend:

```text
- login without 2FA returns LoginResponse + sets refresh cookie (regression)
- login with 2FA returns two_factor_required, NO cookie, NO access token
- ADMIN login without confirmed 2FA is rejected; ADMIN promotion should require
  confirmed 2FA before the role is assigned
- valid TOTP at /2fa/verify returns session + sets cookie
- recovery code works exactly once; second use fails
- invalid code increments failure_count; over cap rejects
- expired challenge rejected; consumed challenge cannot be reused
- setup cannot confirm with wrong code; secret never serialized after enrollment
- disable requires a valid current factor
- password reset revokes refresh tokens but leaves 2FA enabled
- OAuth-resolved user with 2FA gets no cookie until /2fa/verify
```

Frontend/manual:

```text
- LoginPage branches two_factor_required vs login; AuthProvider stays empty during pending 2FA
- /2fa/verify submits challenge + code; success stores session and redirects (/, or /admin)
- security panel: enable -> QR + confirm -> recovery codes shown once; disable; regenerate
```

---

## 16. Approval gates (must sign off before coding)

Per AGENTS.md (security/db domain changes need permission):

```text
1. Add tables V11/V12/V13 and corresponding JPA entities.            [ ] approve
2. SecurityConfig: permitAll /api/auth/2fa/verify; protect /api/account/2fa/**.  [ ] approve
3. Modify AuthService.login + AuthController.login to fork on 2FA.    [ ] approve
4. Extend OAuth2LoginSuccessHandler for app-level 2FA after OAuth.    [ ] approve
5. Enforce confirmed 2FA before ADMIN promotion/login.               [ ] approve
6. Add TOTP library dependency (recommended: java-otp).              [ ] approve
7. At-rest secret encryption key handling (env/secret).             [ ] approve
```

---

## 17. Implementation order (after approval)

```text
1.  Add config: TwoFactorProperties + properties values + encryption key wiring.
2.  Add migrations V11/V12/V13; validate with `cd backend && ./mvnw spring-boot:run`.
3.  Add entities + repositories.
4.  TotpService + TwoFactorSecretCipher (+ unit tests, no persistence).
5.  RecoveryCodeService.
6.  TwoFactorEnrollmentService + /api/account/2fa/** endpoints (behind JWT).
7.  TwoFactorChallengeService.
8.  Fork AuthService.login + AuthController.login (password path).
9.  /api/auth/2fa/verify -> session issuance via RefreshTokenService + AuthCookieService.
10. Frontend types + AuthApi methods + LoginPage branching + /2fa/verify page.
11. Account Settings security panel: enable/confirm/disable/regenerate flows.
12. OAuth2LoginSuccessHandler app-level 2FA branch.
13. Full test pass (lifecycle + recovery + regression) and OpenAPI docs update.
```

---

## 18. Completion criteria

```text
- Users without 2FA keep identical login behavior (password + OAuth).
- ADMIN accounts cannot receive an app session unless 2FA is enabled and
  verified; ADMIN promotion requires confirmed 2FA first.
- Users with 2FA get NO refresh cookie / access token before /2fa/verify success.
- AuthProvider only ever stores fully authenticated sessions.
- TOTP secret encrypted at rest, never returned after enrollment, never logged.
- Recovery codes hashed, single-use, shown once, regenerable.
- Login challenge short-lived, single-use, rate-limited.
- Password reset revokes sessions but does not silently disable 2FA.
- Password and OAuth login converge on the same final app session shape.
```
