# Testing Run

Date: 2026-06-04

Branch: `feature/security-oauth-roles/SC-3`

Baseline commit before this pass: `be19637`

## Backend Command

```text
cd backend
.\mvnw.cmd test
```

Result: passed.[PASSWORD_RECOVERY.md](../../PASSWORD_RECOVERY.md)

Summary:

- Tests run: 26
- Failures: 0
- Errors: 0
- Skipped: 0

Compilation status: passed. Maven compiled main sources, compiled test sources, reached Surefire, and executed the full backend test suite.

## Backend Test Work Completed

Updated tests:

- `AuthServiceTest`
- `JwtTokenServiceTest`

Coverage corrected:

- `AuthServiceTest` now matches the `PasswordCredential` split and verifies that registration saves encoded password hashes through `PasswordCredentialRepository`.
- `AuthServiceTest` verifies duplicate registration does not save either `User` or `PasswordCredential`.
- `JwtTokenServiceTest` now uses the current `SecurityUser` principal path for login access-token generation.
- `JwtTokenServiceTest` now provides `Authority` on refresh users and asserts the current `Role` claim.
- `JwtTokenServiceTest` now asserts internal user id as JWT subject for both login and refresh access tokens.

## Frontend Build Command

```text
cd frontend
npm run build
```

Result: passed.

Observed output:

- TypeScript build completed.
- Vite production build completed.
- Output generated under `frontend/dist`.

## Frontend Lint Command

```text
cd frontend
npm run lint
```

Result: failed.

Failing files:

- `frontend/src/auth/api.ts`
- `frontend/src/context/AuthProvider.tsx`

Observed lint categories:

- `prefer-const` in `auth/api.ts`.
- Unused caught error variables in `auth/api.ts`.
- Missing preserved error `cause` in thrown replacement errors in `auth/api.ts`.
- `no-explicit-any` in `auth/api.ts`.
- `react-refresh/only-export-components` in `AuthProvider.tsx`.

Root cause category: production frontend code issue.

Next action:

- Fix lint issues when frontend logic/module-structure changes are allowed.

## Manual Browser Checks

Not run in this pass.

## Commit Gate

The backend tests compile and pass. The frontend build passes. The frontend lint failures are documented production-code lint issues outside this testing-only pass.

`TESTING.md` was not modified in this pass.
