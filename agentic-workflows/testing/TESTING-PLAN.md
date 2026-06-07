# Testing Plan

## Purpose

This plan is the executable testing roadmap for the current `i-love-shopping` codebase. It follows `TESTING.md` while staying inside the current agentic-mode rule: production Java and frontend logic are not modified during testing work.

The first testing priority is backend auth and security behavior because it owns the highest-risk paths: registration, login, JWT access tokens, refresh-token issue and rotation, validation, API error contracts, and repository contracts.

## Current Pipeline Scan

Backend request flow:

- `SecurityConfig` permits `/api/auth/login`, `/api/auth/register`, `/api/auth/refresh`, product/cart/checkout public routes, protects admin/profile/order/payment/address routes by app role, and validates bearer JWTs with the `Role` claim mapped directly to authorities.
- `AuthController` exposes register, login, refresh, logout, and demo endpoints.
- `AuthService` registers users by creating `Authority`, `User`, and `PasswordCredential` records; local password login authenticates through `AuthenticationManager` and expects a `SecurityUser` principal.
- `JpaUserDetailsService` resolves email or username, loads the linked `PasswordCredential`, and builds `SecurityUser` with the stored password hash.
- `JwtTokenService` creates access-token claims from `SecurityUser` on login and from `User` on refresh, using internal user id as `sub` and app role in the `Role` claim.
- `RefreshTokenService` hashes transport refresh tokens, persists hashed tokens, rotates refresh tokens, rejects expired tokens, and revokes replayed token families.
- `GlobalExceptionHandler` maps duplicate registration and auth failures to API problem detail responses.
- Repositories model `User`, `Authority`, `PasswordCredential`, `RefreshToken`, and `Product` persistence contracts.

Frontend state flow:

- `auth/api.ts` calls backend auth endpoints and includes credentials for login and refresh.
- `auth/types.ts` defines login, register, auth, and error result shapes.
- `AuthProvider` stores the login session in React state.
- `LoginPage` submits credentials and stores only `kind: "login"` responses in auth context.
- `RegisterPage` submits registration data and redirects to login after success.
- `PrivateRoute` gates `/dashboard` on auth context state.

## Testing Rule

Only write automated tests for behavior already implemented in code.

Do not create speculative tests for missing features such as OAuth login completion, CAPTCHA, password reset email flow, 2FA, checkout, orders, product image upload, faceted search, or sorting. Track those as requirement gaps until implementation exists.

## Current Automated Test Scope

Backend tests currently cover:

- Application class smoke check without requiring a full PostgreSQL/Flyway context.
- Auth service registration success and duplicate-email failure.
- Auth service registration saving password hashes through `PasswordCredential`, not `User`.
- Auth service login success and authentication failure using the current `SecurityUser` principal path.
- JWT login access-token subject, role claim, issued-at, expiration, and token id.
- JWT refresh access-token subject, role claim, issued-at, expiration, and token id.
- Refresh-token initial issue hashing and expiry.
- Refresh-token rotation, replay rejection, and expired-token rejection.
- Auth controller register success, duplicate registration, invalid registration payload, login success, login failure, missing refresh cookie, invalid refresh cookie, expired refresh cookie, and valid refresh rotation.
- DTO and product validation annotations that exist today.
- Product repository generic ID contract.

## Current Known Failures

### Backend

No backend test failures in the current run.

Latest command:

```text
cd backend
.\mvnw.cmd test
```

Result: passed.

Summary:

- Tests run: 26
- Failures: 0
- Errors: 0
- Skipped: 0
- Compilation status: passed

### Frontend

`npm run build` passes.

`npm run lint` fails from existing production-code lint issues:

- `frontend/src/auth/api.ts`: `prefer-const`, unused caught errors, missing thrown-error `cause`, and `no-explicit-any`.
- `frontend/src/context/AuthProvider.tsx`: `react-refresh/only-export-components`.

These are production frontend logic/module-structure issues. They are documented only, not fixed in this testing pass.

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

Use `cd backend; .\mvnw.cmd -DskipTests test` only when the explicit question is whether test sources compile despite known behavioral test failures.

## Next Test Work

Allowed next testing-only work:

- Add `JpaUserDetailsService` unit tests for email-vs-username lookup, missing user, and missing `PasswordCredential` behavior.
- Add logout controller tests for missing cookie, invalid cookie, and cookie clearing behavior.
- Add `RefreshTokenGenerator` tests for transport round trip and hashed-token non-equality.
- Add validation tests for password max length and email max length.
- Add repository contract checks for `RefreshTokenRepository` method signatures.

Blocked until production-code changes are allowed:

- Fix frontend lint issues in `auth/api.ts` and `context/AuthProvider.tsx`.
- Add true PostgreSQL/Flyway integration tests with Testcontainers or another PostgreSQL-compatible strategy.

## Requirement Gap Log

Current gaps that should not receive speculative tests yet:

- OAuth login completion.
- CAPTCHA.
- Password recovery and reset by email.
- Optional 2FA.
- Product category browsing endpoint.
- Faceted product search.
- Product sorting.
- Product image upload, storage, and serving.
- Product model support for all required image/category/dimension requirements.
- Automated frontend component tests.
- End-to-end browser workflow tests.
