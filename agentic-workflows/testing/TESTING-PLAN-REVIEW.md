# Testing Plan Review

Date: 2026-06-03

Branch: `feature/security-oauth-roles/SC-3`

Reviewed source documents:

- `AGENTS.md`
- `agentic-workflows/testing/TESTING.md`
- `agentic-workflows/testing/TESTING-PLAN.md`
- Backend implementation under `backend/src/main/java`
- Frontend implementation under `frontend/src`

## Review Outcome

The testing plan is aligned with the current pipeline and the agentic-mode constraints.

The previous plan had stale details after the auth implementation changed. The rewritten plan now reflects that:

- Login uses a `SecurityUser` principal returned by `AuthenticationManager`.
- `LoginResponse` includes an `authority` field.
- `SignUpResponse` includes an `authority` field and does not expose a `status` property.
- Login and refresh cookies are currently `HttpOnly(true)`.
- Frontend build currently passes.
- Frontend lint still fails from existing production-code issues.

## Test Changes Reviewed

Current test edits are appropriate because they only touch test code:

- `AuthControllerTest` now asserts current register response fields and `HttpOnly(true)` refresh cookies.
- `AuthControllerTest` adds API failure-path coverage for login authentication failure and expired refresh cookies.
- `AuthServiceTest` now mocks the current `SecurityUser` principal path instead of the removed repository lookup path.
- `JwtTokenServiceTest` adds refresh-token access JWT claim coverage.
- `RequestValidationTest` now matches the current 64-character login identifier limit.

## Remaining Risk

The backend test suite compiles and runs, but it intentionally fails on `ProductRepositoryContractTest` because production code declares the repository ID type as `jakarta.persistence.Id` instead of `java.math.BigInteger`.

This failure should remain visible until production Java changes are allowed for that bug.

## Recommendation

Commit this testing pass because test sources compile and the remaining failure is a documented production-code contract issue.

Next production-code task should be either:

1. Fix `ProductRepository` ID type to make backend tests pass.
2. Fix frontend lint failures in `auth/api.ts` and `context/AuthProvider.tsx`.
