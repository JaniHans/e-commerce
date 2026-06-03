# Testing Plan

## Purpose

This plan is the executable testing roadmap for the current `i-love-shopping` codebase. It follows `TESTING.md` while staying inside the current agentic-mode rule: production Java and frontend logic are not modified during testing work.

The first testing priority is backend auth and security behavior because it owns the highest-risk paths: registration, login, JWT access tokens, refresh-token issue and rotation, validation, API error contracts, and repository contracts.

## Current Pipeline Scan

Backend request flow:

- `SecurityConfig` permits `/api/auth/login`, `/api/auth/register`, and `/api/auth/refresh` and protects all other API routes.
- `AuthController` exposes register, login, refresh, logout, and demo endpoints.
- `AuthService` registers users with an encoded password and default `USER` authority, then logs users in through `AuthenticationManager` and a `SecurityUser` principal.
- `JwtTokenService` creates access-token claims for login and refresh flows.
- `RefreshTokenService` hashes transport refresh tokens, persists hashed tokens, rotates refresh tokens, rejects expired tokens, and revokes replayed token families.
- `GlobalExceptionHandler` maps duplicate registration and auth failures to API problem detail responses.
- Repositories model `User`, `Authority`, `RefreshToken`, and `Product` persistence contracts.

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
- Auth service login success and authentication failure using the current `SecurityUser` principal path.
- JWT login access-token claims.
- JWT refresh access-token subject and metadata.
- Refresh-token initial issue hashing and expiry.
- Refresh-token rotation, replay rejection, and expired-token rejection.
- Auth controller register success, duplicate registration, invalid registration payload, login success, login failure, missing refresh cookie, invalid refresh cookie, expired refresh cookie, and valid refresh rotation.
- DTO and product validation annotations that exist today.
- Product repository generic ID contract.

## Current Known Failures

### Backend

`ProductRepositoryContractTest.productRepositoryUsesProductIdType` fails because `ProductRepository` currently extends `JpaRepository<Product, jakarta.persistence.Id>` instead of the product entity ID type `java.math.BigInteger`.

This is a production-code issue. The test is intentionally kept as a contract test because changing production Java is outside this testing task.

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

- Add `JpaUserDetailsService` unit tests for email-vs-username lookup and not-found behavior.
- Add logout controller tests for missing cookie and invalid cookie behavior.
- Add `RefreshTokenGenerator` tests for transport round trip and hashed-token non-equality.
- Add validation tests for password max length and email max length.
- Add repository contract checks for `RefreshTokenRepository` method signatures.

Blocked until production-code changes are allowed:

- Make the full backend suite pass by correcting `ProductRepository` to use `BigInteger` as its ID type.
- Fix frontend lint issues in `api.ts` and `AuthProvider.tsx`.
- Add true PostgreSQL/Flyway integration tests with Testcontainers or another PostgreSQL-compatible strategy.

## Requirement Gap Log

Current gaps that should not receive speculative tests yet:

- OAuth login completion.
- CAPTCHA.
- Access-token revocation.
- Password recovery and reset by email.
- Optional 2FA.
- Product category browsing endpoint.
- Faceted product search.
- Product sorting.
- Product image upload, storage, and serving.
- Product model support for all required image/category/dimension requirements.
- Automated frontend component tests.
- End-to-end browser workflow tests.
