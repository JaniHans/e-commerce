# 2FA Implementation Review

Status: review complete
Branch reviewed: `feature/security-captcha/SC-3.2`
Reviewed against: `2FA.md`, `2FA-plan.md`, and the actual backend/frontend code
Date: 2026-07-03

## Build and test verification

| Check | Result |
| --- | --- |
| `./mvnw compile` (backend) | Passed, no errors |
| `./mvnw test` (backend) | 78/78 tests passed, 0 failures, 0 errors |
| `tsc -b && vite build` (frontend) | Passed, no errors |
| Frontend automated tests | None configured (no `npm test` script); the plan scoped frontend verification as manual testing, so this is not a regression |

## What matches the plan well

- **Correlator design (Option A, stateful challenge)** is implemented exactly as agreed in the `2FA.md` "Discussion Summary": `TwoFactorLoginChallenge` stores only a hash (`challengeHash`); the client only ever holds an opaque transport id. This closes both rejected bypass paths (client-asserted `userId`, and issuing a real access token early).
- **`LoginResponse.twoFactorRequired`** boolean is the single backend source of truth for branching (not a free-text `message`), matching "Decision 1". Both `AuthService.login` and `AuthController.login` branch on it.
- **OAuth login** (`OAuth2LoginSuccessHandler`) applies the same app-level 2FA gate after Google resolves the user, redirects to `/2fa/verify?challenge=...`, and never places an app token in a URL — matches plan §12.
- **Secret protection**: TOTP secret is AES-GCM encrypted at rest (`TwoFactorSecretEncryptor`), never logged, never returned after enrollment.
- **Recovery codes**: only SHA-256 hashes are stored, shown once, `regenerate` invalidates old ones.
- **Challenge lifecycle**: single-use (`consumedAt`), expiring (`expiresAt`), failure-capped (`failureCount`) — all covered by `TwoFactorChallengeServiceTest` (expired/consumed/invalid/unknown/recovery-fallback cases).
- **Frontend**: `AuthProvider` is never populated before a full `LoginResponse` is returned; `LoginPage`/`TwoFactorVerifyPage` branch cleanly on the `kind` discriminated union, matching the "Decided" section.

## Findings, ordered by priority

### P0 — Critical (fixed during this review)

1. **Missing `application.properties` keys for 2FA — FIXED in commit `45edf3c`.**
   The committed `application.properties` did not contain any `app.two-factor.*` keys or `app.oauth.two-factor-redirect-url`. `TwoFactorProperties` is `@Validated` with `@NotBlank issuer`, `@NotBlank encryptionKey`, and `@NotNull challengeTtl`. A fresh checkout of this branch would fail Spring Boot startup validation. This was invisible to the test suite because no test in the suite boots a full Spring context (`SpringBootApplicationTests` only asserts the class exists; all other tests are unit/slice tests with mocked collaborators). **Action taken:** committed the missing properties as their own commit.

### P1 — High (security-relevant gaps, should be addressed before this ships)

2. **No controller/integration-level tests for the 2FA HTTP surface.**
   `TwoFactorAuthController`, `TwoFactorAccountController`, and `OAuth2LoginSuccessHandler` have zero MockMvc/integration tests. The testing plan explicitly calls for regression tests such as "login with 2FA returns challenge, NO cookie, NO access token" and "OAuth-resolved user with 2FA gets no cookie until /2fa/verify succeeds". Today only the service layer is tested with mocks; nothing asserts the actual HTTP response (status code, `Set-Cookie` header absence/presence, body shape) end-to-end. This is the biggest gap between the testing plan and reality, and it's exactly the kind of regression (e.g. someone reintroducing an unconditional cookie write) that unit tests alone would not catch.

3. **ADMIN + confirmed-2FA policy is not enforced anywhere.**
   `2FA-plan.md` §16/§18 requires that ADMIN accounts cannot get an app session without confirmed 2FA, and that ADMIN promotion requires 2FA first. There is currently no code path that promotes a user to `Role.ADMIN` at all (grep found none), so there is nothing to hook this into yet — but the policy itself is undocumented-as-deferred and untested. This should either be explicitly re-scoped out with a note, or implemented once a promotion path exists.

### P2 — Medium (spec deviations, worth deciding on deliberately)

4. **`/api/auth/2fa/verify` failures return HTTP 400, not 401.**
   `GlobalExceptionHandler.twoFactorFailed` maps `TwoFactorException` (including `invalidChallenge`/`invalidCode`) to `400 Bad Request`. Plan §9.2 specifies "failure: 401 generic error" for this endpoint. Not a security hole, but a deviation from the documented contract that frontend/OpenAPI consumers may rely on.

5. **Recovery-code regeneration is not implemented.**
   Plan §9.1 specifies `POST /api/account/2fa/recovery-codes` to regenerate codes without fully disabling/re-enabling 2FA. Neither the endpoint nor the frontend UI for it exists. Today a user who has used up or lost their recovery codes has no way to get new ones short of disabling and re-enrolling TOTP.

### P3 — Low (documented trade-offs / polish)

6. **TOTP parameters are hardcoded instead of configurable.**
   `TotpService` hardcodes `TIME_STEP_SECONDS=30`, `DIGITS=6`, `VERIFICATION_WINDOW=1` as constants. Plan §7 described these as configurable fields on `TwoFactorProperties` (`timeStepSeconds`, `codeDigits`, `verificationWindow`). The hardcoded RFC 6238 defaults are reasonable, but this is a simplification versus the documented design.

7. **No cleanup of expired `two_factor_login_challenge` rows.**
   Plan §6 mentions a `deleteExpired(before)` repository method; it was never added. Not a security issue, but the table will grow unbounded over time.

8. **No per-IP (or other) rate limiting on `/api/auth/2fa/verify`.**
   Plan §10 called this out as "ideally" per-IP throttling in addition to the per-challenge `failureCount` cap. The per-challenge cap exists; broader rate limiting does not. The plan itself hedges this as a nice-to-have, but it's worth tracking.

9. **No QR code rendering on the TOTP setup page.**
   `TwoFactorSetupPage` shows the raw `secret` and `otpauthUri` as text only; there is no QR code component. Plan §11 expected the frontend to render a QR from the `otpauthUri` (noted there as a "frontend decision to confirm"). Usable, but worse UX than scanning a QR code.

10. **Inconsistent generic-error wording between challenge and code failures.**
    `TwoFactorException.invalidChallenge()` and `TwoFactorException.invalidCode()` return distinguishable messages ("...verification code" vs "...verification challenge"). OWASP guidance favors a single generic message so failure reasons cannot be distinguished by an attacker probing the endpoint.

## Summary

The core security design (correlator pattern, delayed token/cookie issuance, at-rest secret encryption, hashed single-use recovery codes) matches the carefully reasoned decisions in `2FA.md` and `2FA-plan.md`, and everything currently in the branch compiles and passes its existing tests. The most impactful remaining work is closing the controller/integration test gap (P1-2) and deciding what to do about the ADMIN+2FA policy (P1-3); the rest are smaller, well-contained follow-ups.
