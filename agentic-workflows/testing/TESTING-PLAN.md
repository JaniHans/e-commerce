# Testing Plan

## Purpose

This plan is the executable testing roadmap for the current `i-love-shopping` codebase. It follows `TESTING.md` and tracks the password recovery work planned in `PASSWORD_RECOVERY.md` without modifying the base testing standard.

The first testing priority is backend auth and security behavior because it owns the highest-risk paths: registration, login, JWT access tokens, refresh-token issue and rotation, validation, API error contracts, repository contracts, and the upcoming password recovery flow.

## Current Pipeline Scan

Backend request flow:

- `SecurityConfig` permits `/api/auth/login`, `/api/auth/register`, `/api/auth/refresh`, product/cart/checkout public routes, OAuth filter routes, protects private routes by app role, and validates bearer JWTs with the `Role` claim mapped directly to authorities.
- `AuthController` exposes register, login, refresh, logout, and demo endpoints. Password recovery should add `POST /api/auth/password/forgot` and `POST /api/auth/password/reset` here.
- `AuthService` registers users by creating `Authority`, `User`, and `PasswordCredential` records; local password login authenticates through `AuthenticationManager` and expects a `SecurityUser` principal.
- `JpaUserDetailsService` resolves email or username, loads the linked `PasswordCredential`, and rejects Google-only accounts that do not have a local password credential.
- `JwtTokenService` creates access-token claims from `SecurityUser` on login and from `User` on refresh, using internal user id as `sub` and app role in the `Role` claim.
- `RefreshTokenService` hashes transport refresh tokens, persists hashed tokens, rotates refresh tokens, rejects expired tokens, and revokes replayed token families. Password recovery needs user-wide refresh-token revocation after a successful reset.
- `GlobalExceptionHandler` maps duplicate registration and auth failures to API problem detail responses. Password reset failures should return generic failure details that do not leak account existence or token state.
- Repositories model `User`, `Authority`, `PasswordCredential`, `RefreshToken`, and `Product` persistence contracts. Password recovery needs `PasswordResetTokenRepository` coverage once implemented.

Frontend state flow:

- `auth/api.ts` calls backend auth endpoints and includes credentials for login and refresh. Password recovery API calls should not include credentials unless a future authenticated reset flow is added.
- `auth/types.ts` defines login, register, auth, and error result shapes. Password recovery should add explicit request/response/result shapes.
- `AuthProvider` stores only authenticated login sessions in React state and should remain unchanged during password recovery.
- `LoginPage` submits credentials and stores only `kind: "login"` responses in auth context. Its forgot-password link should route to `/forgot-password`.
- `RegisterPage` submits registration data and redirects to login after success.
- `App.tsx` should expose public `/forgot-password` and `/reset-password` routes.
- `PrivateRoute` gates `/dashboard` on auth context state and should not be involved in reset-token handling.

## Testing Rule

Only write automated tests for behavior implemented in code.

For password recovery, add tests in the same chunk that adds the behavior. Do not create speculative failing tests before the production slice exists. Track planned tests here until the corresponding backend/frontend files are available.

## Current Automated Test Scope

Backend tests currently cover:

- Application class smoke check without requiring a full PostgreSQL/Flyway context.
- Auth service registration success and duplicate-email failure.
- Auth service registration saving password hashes through `PasswordCredential`, not `User`.
- Auth service login authentication failure using the current `SecurityUser` principal path.
- JWT login access-token subject, role claim, issued-at, expiration, and token id.
- JWT refresh access-token subject, role claim, issued-at, expiration, and token id.
- Refresh-token initial issue hashing and expiry.
- Refresh-token rotation, replay rejection, and expired-token rejection.
- Auth controller register success, duplicate registration, invalid registration payload, login success, login failure, missing refresh cookie, invalid refresh cookie, expired refresh cookie, and valid refresh rotation.
- DTO and product validation annotations that exist today.
- Product repository generic ID contract.

## Password Recovery Test Matrix

Add these tests as the feature is implemented:

- Controller forgot-password returns the same generic response for existing local account, missing email, and Google-only account.
- Controller reset-password returns generic failure for unknown, malformed, expired, or already used tokens.
- DTO validation rejects blank email, invalid email, blank token, blank password, too-short password, and too-long password.
- Password reset token generator produces URL-safe transport tokens and stores only SHA-256 hashes.
- Forgot-password creates a reset token only when a `User` has an existing `PasswordCredential`.
- Forgot-password does not create a reset token for unknown email or Google-only users.
- Reset with a valid token updates the existing `PasswordCredential.hashedPassword` with `PasswordEncoder`.
- Reset marks the token `usedAt` and rejects reuse.
- Reset rejects expired tokens without changing the password hash.
- Reset revokes all active refresh tokens for the user through `RefreshTokenService.revokeAllForUser`.
- Refresh-token repository user-wide revoke query marks active tokens revoked and sets `revokedAt`.
- Security configuration permits only `/api/auth/password/forgot` and `/api/auth/password/reset`, not broad unreviewed password routes.
- Local `PasswordResetEmailService` boundary receives a configured frontend reset URL and does not persist raw tokens.
- Frontend forgot page always shows generic success messaging and never reveals account existence.
- Frontend reset page handles missing token before calling the API.
- Frontend reset page requires matching confirmation password before calling the API.
- Frontend successful reset navigates to `/login` and does not auto-login.
- `AuthProvider` remains unchanged and never stores reset tokens.

## Current Known Failures

### Backend

No backend test failures in the latest documented run.

Latest command:

```text
cd backend
.\mvnw.cmd test
```

Latest result on 2026-06-08: passed.

Summary:

- Tests run: 26
- Failures: 0
- Errors: 0
- Skipped: 0
- Compilation status: passed

### Frontend

`npm run build` passes in the latest documented run.

`npm run lint` fails from existing production-code lint issues in the latest documented run:

- `frontend/src/auth/api.ts`: `prefer-const`, unused caught errors, missing thrown-error `cause`, and `no-explicit-any`.
- `frontend/src/context/AuthProvider.tsx`: `react-refresh/only-export-components`.

Password recovery frontend work is allowed to improve touched files, but existing unrelated lint debt should not be hidden.

## Execution Order

Run backend first:

```text
cd backend
.\mvnw.cmd test
```

Run frontend checks after backend compile is confirmed:

```text
cd frontend
npm run build
npm run lint
```

Run application startup after implementation compiles:

```text
docker compose down -v
docker compose up --build
```

Use `cd backend; .\mvnw.cmd -DskipTests test` only when the explicit question is whether test sources compile despite known behavioral test failures.

## Next Test Work

Allowed next testing-only work:

- Add `JpaUserDetailsService` unit tests for email-vs-username lookup, missing user, and missing `PasswordCredential` behavior.
- Add logout controller tests for missing cookie, invalid cookie, and cookie clearing behavior.
- Add `RefreshTokenGenerator` tests for transport round trip and hashed-token non-equality.
- Add validation tests for password max length and email max length.
- Add repository contract checks for `RefreshTokenRepository` method signatures.

Password recovery implementation test order:

- Add token generator and DTO validation tests with the backend DTO/service chunk.
- Add service tests for request/reset token lifecycle with the password recovery service chunk.
- Add controller tests for generic response behavior with the endpoint chunk.
- Add refresh-token revoke tests with the `RefreshTokenService.revokeAllForUser` chunk.
- Add frontend build-level validation through `npm run build`; add component tests later when a frontend test runner exists.

Blocked until production-code changes are available:

- Automated password recovery tests listed above.
- True PostgreSQL/Flyway integration tests with Testcontainers or another PostgreSQL-compatible strategy.
- Automated frontend component tests because no frontend test runner is configured yet.

## Requirement Gap Log

Current gaps that should not receive speculative tests yet:

- OAuth login completion.
- CAPTCHA.
- Password recovery and reset by email, pending SC-3.2 implementation.
- Optional 2FA.
- Product category browsing endpoint.
- Faceted product search.
- Product sorting.
- Product image upload, storage, and serving.
- Product model support for all required image/category/dimension requirements.
- Automated frontend component tests.
- End-to-end browser workflow tests.
