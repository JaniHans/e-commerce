# Testing Run

Date: 2026-06-08

Branch: `feature/security-password-recovery/SC-3.1`

Baseline commit before this pass: `d783d7d`

## Purpose

Document the compile gate after adding password recovery testing points to the non-base testing docs.

`TESTING.md` was not modified.

## Backend Command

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

Compilation status: passed. Maven compiled main sources, compiled test sources, reached Surefire, and executed the full backend test suite.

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

Expected risk from previous run:

- `frontend/src/auth/api.ts` has existing lint failures.
- `frontend/src/context/AuthProvider.tsx` has an existing React-refresh lint failure.

Current failing files:

- `frontend/src/auth/api.ts`
- `frontend/src/context/AuthProvider.tsx`

Current observed lint categories:

- Unused caught errors in `auth/api.ts`.
- Missing preserved error `cause` in thrown replacement errors in `auth/api.ts`.
- `no-explicit-any` in `auth/api.ts`.
- `prefer-const` in `auth/api.ts`.
- `react-refresh/only-export-components` in `AuthProvider.tsx`.

## Testing Plan Work Completed

Updated docs:

- `agentic-workflows/testing/TESTING-PLAN.md`
- `agentic-workflows/testing/TESTING-PLAN-REVIEW.md`
- `agentic-workflows/testing/TESTING-RUN.md`

Coverage planned for password recovery:

- Generic forgot-password responses.
- Hashed, single-use, expiring reset-token lifecycle.
- Local-account-only reset behavior.
- Refresh-session revocation after reset.
- Narrow public security permits.
- Frontend missing-token, password-confirmation, redirect, and AuthProvider isolation checks.

## Manual Browser Checks

Not run in this testing-plan pass.

## Commit Gate

The backend tests compile and pass. The frontend build passes. The frontend lint failures are documented existing production-code issues that should be fixed during touched frontend password-recovery work where practical.
