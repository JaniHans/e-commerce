# Testing Plan Review

Date: 2026-06-04

Branch: `feature/security-oauth-roles/SC-3`

Reviewed source documents:

- `AGENTS.md`
- `agentic-workflows/testing/TESTING.md`
- `agentic-workflows/testing/TESTING-PLAN.md`
- `FUNCTIONAL-REQUIREMENTS.md`
- Backend implementation under `backend/src/main/java`
- Frontend implementation under `frontend/src`

## Review Outcome

The testing plan is aligned with the current backend-to-frontend auth pipeline and the agentic-mode constraints.

The previous plan still described a backend product-repository contract failure that is no longer current. The refreshed plan now reflects that:

- Registration stores password hashes in `PasswordCredential`, not `User`.
- `AuthService` requires `PasswordCredentialRepository` and saves credentials during registration.
- `JwtTokenService` uses internal user id as JWT subject for login and refresh access tokens.
- Access tokens carry app authorization in the `Role` claim.
- `ProductRepository` currently uses `BigInteger` as its entity ID type, so the repository contract test passes.
- Frontend build currently passes.
- Frontend lint still fails from existing production-code issues.

## Test Changes Reviewed

Current test edits are appropriate because they only touch test code:

- `AuthServiceTest` now injects `PasswordCredentialRepository` and asserts that registration saves the encoded password through `PasswordCredential` linked to the saved `User`.
- `AuthServiceTest` no longer asserts removed `User.getHashedPassword()` behavior.
- `JwtTokenServiceTest` now supplies a `SecurityUser` principal for login-token generation.
- `JwtTokenServiceTest` now builds users with `Authority` for refresh-token access JWT generation.
- `JwtTokenServiceTest` now asserts current JWT `sub` and `Role` claim behavior.

## Remaining Risk

Backend tests compile and pass, but the suite is still mostly unit and slice style. It does not yet validate the full PostgreSQL/Flyway runtime path with Testcontainers.

Frontend lint remains failing because production frontend files have lint violations. Those files were not modified in this testing pass.

## Recommendation

Commit this testing pass because backend test sources compile and the backend suite passes.

Next production-code task should be either:

1. Fix frontend lint failures in `frontend/src/auth/api.ts` and `frontend/src/context/AuthProvider.tsx`.
2. Add `JpaUserDetailsService` unit coverage for password-credential lookup behavior.
