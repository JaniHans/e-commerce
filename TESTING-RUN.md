# Testing Run

Date: 2026-05-25

Branch: `feature/full-stack-login-flow/SC-2`

Commit: `c0a9a5f`

## Commands Run

```text
cd backend
.\mvnw.cmd test
```

Result: failed after executing the test suite.

Summary:

- Tests run: 23
- Failures: 1
- Errors: 0
- Skipped: 0

Failing test:

- `backend.repository.ProductRepositoryContractTest.productRepositoryUsesProductIdType`

Observed result:

- Expected repository ID type: `java.math.BigInteger`
- Actual repository ID type: `jakarta.persistence.Id`

Root cause category: code issue.

Next action:

- Change `ProductRepository` to use the product entity ID type when Java source modifications are allowed for this bug.

```text
cd frontend
npm run build
```

Result: failed during TypeScript checking.

Failing file:

- `frontend/src/pages/LoginPage.tsx`

Observed result:

- `AuthResult` can be a register result, but the page assigns it to a login-only result shape requiring `accessToken`, `tokenType`, and `expiresIn`.

Root cause category: code issue.

Next action:

- Narrow the auth result to the login variant before assigning it to login-only state when frontend logic modifications are allowed.

```text
cd frontend
npm run lint
```

Result: failed.

Failing file:

- `frontend/src/auth/api.ts`

Observed result:

- Three unused caught error variables.
- Three `preserve-caught-error` violations where thrown replacement errors do not attach the original error as `cause`.

Root cause category: code issue.

Next action:

- Preserve caught error causes or avoid catching where replacement errors are not adding value, when frontend logic modifications are allowed.

## Notes

- The original backend full-context smoke test attempted to connect to PostgreSQL/Flyway before new tests could run. It was replaced with a non-database smoke check so the first executable testing pass can run without a local database dependency.
- Full Flyway/JPA persistence tests still need a PostgreSQL-compatible test database strategy.
- Manual browser checks were not run in this pass.
