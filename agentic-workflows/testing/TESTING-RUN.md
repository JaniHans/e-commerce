# Testing Run

Date: 2026-06-03

Branch: `feature/security-oauth-roles/SC-3`

Baseline commit before this pass: `a6531ce`

## Backend Command

```text
cd backend
.\mvnw.cmd test
```

Result: failed after compiling and executing the test suite.

Summary:

- Tests run: 26
- Failures: 1
- Errors: 0
- Skipped: 0

Compilation status: passed. Maven reached Surefire and executed the test suite.

Failing test:

- `backend.repository.ProductRepositoryContractTest.productRepositoryUsesProductIdType`

Observed result:

- Expected repository ID type: `java.math.BigInteger`
- Actual repository ID type: `jakarta.persistence.Id`

Root cause category: production code issue.

Next action:

- Change `ProductRepository` from `JpaRepository<Product, Id>` to the product entity ID type when production Java changes are allowed.

## Backend Test Work Completed

Updated tests:

- `AuthControllerTest`
- `AuthServiceTest`
- `JwtTokenServiceTest`
- `RequestValidationTest`

Coverage added or corrected:

- Register response assertions now match current `SignUpResponse` fields.
- Login response assertions now match current `LoginResponse.authority` field.
- Login refresh cookie now asserts `HttpOnly(true)`.
- Login authentication failure returns `401 Unauthorized` problem detail.
- Expired refresh cookie returns `401 Unauthorized` problem detail.
- Auth service login test uses the current `SecurityUser` principal path.
- JWT refresh-token access token uses the user email as subject.
- Login identifier max-length validation now matches the current 64-character annotation.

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

The backend tests compile. The remaining backend failure is a documented production-code contract failure, not a test compilation problem.

`TESTING.md` was not modified in this pass.
