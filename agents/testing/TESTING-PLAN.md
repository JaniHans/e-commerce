# Testing Plan

## Purpose

This plan turns `TESTING.md` into an executable testing roadmap for the current `i-love-shopping` codebase.

The goal is not to create many shallow tests. The goal is to protect the highest-risk behavior already present in the project: authentication, JWT access tokens, refresh-token rotation, request validation, API error behavior, persistence, and the product data model.

## Source Documents

- `TESTING.md`
- `REQUIREMENTS.md`
- `API.md`
- Existing backend implementation under `backend/src/main/java`
- Existing frontend implementation under `frontend/src`

## Testing Rule

Only write automated tests for code that already exists.

Do not write tests for unfinished requirements such as CAPTCHA, OAuth login, password reset email flow, optional 2FA, faceted product search, sorting, product image upload, cart checkout, or orders until those features exist in application code.

Those missing requirements should be tracked as test gaps, not forced into speculative tests.

## Current Stack

Backend:

- Java 21
- Spring Boot 4.0.5
- Spring Security
- Spring Web MVC
- Spring Data JPA
- Flyway
- PostgreSQL driver
- Maven
- Spring Boot test starters already present in `backend/pom.xml`

Frontend:

- React 19
- React Router 7
- Vite 8
- TypeScript
- Tailwind CSS 4
- ESLint

Useful official references:

- Spring Boot testing: https://docs.spring.io/spring-boot/reference/testing/
- Spring Security testing: https://docs.spring.io/spring-security/reference/servlet/test/
- JUnit 5 user guide: https://junit.org/junit5/docs/current/user-guide/
- Maven Surefire plugin: https://maven.apache.org/surefire/maven-surefire-plugin/
- Vite testing guide: https://vite.dev/guide/
- React testing overview: https://react.dev/learn

## Test Strategy

Use a small test pyramid:

1. Unit tests for pure service behavior and validation boundaries.
2. Slice tests for controllers, security rules, repositories, and DTO validation.
3. API integration tests for real request and response behavior.
4. Focused security tests for authentication failure, token misuse, malformed input, and refresh-token replay.
5. Manual exploratory checks for UI behavior until frontend test tooling is added.

The backend should receive the first automated testing pass because it contains the highest security and data-integrity risk.

## Priority Order

### Phase 1: Backend Smoke Test Baseline

Objective: confirm the test runner and application context are reliable before adding behavior tests.

Tests:

- Application context loads.
- Security configuration can start in test mode.
- Validation, MVC, JPA, and Flyway test dependencies resolve correctly.

Commands:

```text
cd backend
.\mvnw test
```

Definition of done:

- Existing test suite runs from a clean terminal.
- Failures are understood before new tests are added.
- Any environment-only failure is documented separately from application failures.

### Phase 2: Authentication Unit Tests

Target code:

- `AuthService`
- `JwtTokenService`
- `RefreshTokenService`
- `RefreshTokenGenerator`
- `JpaUserDetailsService`

Test points:

- Register creates a user with encoded password, creation timestamp, and success response.
- Register rejects duplicate email with `DuplicateException`.
- Login delegates authentication to `AuthenticationManager`.
- Login returns user id, bearer token metadata, and success state.
- Login fails when authentication fails.
- JWT access token includes expected subject, issued time, expiration time, and unique token id.
- Refresh token issuance stores a hashed token, not the transport token.
- Refresh token rotation revokes the old token and returns a new refresh token plus access token.
- Reusing a revoked refresh token revokes the token family.
- Expired refresh tokens are rejected and marked expired/revoked.

Risk notes to verify while writing tests:

- [x] Initial refresh-token expiration was corrected to use `createdAt.plusSeconds(refreshExpirySeconds)`. Add a regression test so it cannot return to epoch-second behavior.
- [x] Rotated refresh-token expiration was corrected to use `createdAt.plusSeconds(refreshExpirySeconds)`. Add a regression test for the same duration rule.
- [x] During rotation, the newly created refresh token now receives the new hashed token. Add a regression test that the old token cannot be reused and the new token can be used once.
- [x] Expired refresh tokens now throw `RefreshTokenExpiredException` before replacement credentials are created. Add a regression test for the `401 Unauthorized` response and no replacement token.
- [ ] Existing-token mutation persistence is still open: old-token revocation and expired-token state changes need transactional or persistence tests.
- [ ] Login assumes `userRepository.findUserByEmail(result.getName())` always returns a user.

Definition of done:

- Auth tests prove successful paths and security failure paths.
- Token storage tests prove raw refresh tokens are never persisted.
- Replay behavior is tested directly.

### Phase 3: Request Validation Tests

Target code:

- `LoginRequest`
- `SignUpRequest`
- `Product`
- `GlobalExceptionHandler`

Test points:

- Login rejects blank username/email.
- Login rejects username/email shorter than minimum size.
- Login rejects username/email longer than maximum size.
- Login rejects blank password.
- Register rejects blank email.
- Register rejects too-short and too-long email strings.
- Register rejects empty password.
- Product rejects missing name.
- Product rejects missing price.
- Product rejects missing brand.
- Product rejects missing stock quantity where applicable.

Risk notes to verify while writing tests:

- `SignUpRequest.email` uses `@Email` and size validation.
- `LoginRequest` message says 3 to 20 characters while the annotation allows up to 35. Login request is usernameorEmail you havent checked the business logic properly. Fixed.
- Product image, category, and imperial dimensions are required by `REQUIREMENTS.md` but are not fully represented in the current `Product` entity.
- `Product.stockQuantity` is a primitive `long`, so `@NotNull` cannot detect a missing stock quantity in validation tests.

Definition of done:

- Validation tests match the actual annotations present today.
- Requirement gaps are recorded without pretending the code implements them.

### Phase 4: API Integration Tests

Target code:

- `AuthController`
- `SecurityConfig`
- `GlobalExceptionHandler`
- Auth service/repository wiring

Primary endpoints:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `GET /api/demo`

Test points:

- Register returns `201 Created`.
- Register response includes user id, email, created timestamp, success state, and message.
- Register duplicate email returns `409 Conflict` with a problem detail body.
- Register invalid payload returns client error.
- Login valid credentials returns `200 OK`.
- Login invalid credentials returns `401 Unauthorized`.
- Login sets a refresh cookie.
- Refresh without cookie returns `401 Unauthorized`.
- Refresh with invalid cookie returns `401 Unauthorized`.
- Refresh with expired cookie returns `401 Unauthorized` through `RefreshTokenExpiredException`.
- Refresh with valid cookie returns a new access token and replaces the refresh cookie.
- Refresh works without a bearer access token when a valid refresh cookie is present, because `/api/auth/refresh` is permitted in `SecurityConfig`.
- Protected endpoint `/api/demo` rejects unauthenticated requests.
- Protected endpoint `/api/demo` accepts authenticated requests.

Definition of done:

- API tests assert status codes, response body shape, and cookie behavior.
- Error responses are tested as API contract behavior, not just implementation side effects.

### Phase 5: Repository and Database Tests

Target code:

- `UserRepository`
- `RefreshTokenRepository`
- `ProductRepository`
- Flyway migrations
- JPA mappings for `User`, `RefreshToken`, `Product`, `Inventory`, `Category`, `Dimension`

Test points:

- Flyway migrations apply successfully against a test database.
- User can be persisted and queried by email.
- Duplicate email behavior is either enforced by database constraints or documented as service-only protection.
- Refresh token can be found by hashed token.
- Refresh token family revocation updates every token in that family.
- Product can be persisted with required fields.
- Product dimension embedded fields persist and load correctly.
- Product inventory relationship persists and loads correctly.

Risk notes to verify while writing tests:

- `ProductRepository` extends `JpaRepository<Product, Id>`, where `Id` is an annotation type, not the product id type.
- The product table does not visibly include an images field even though images are required by `REQUIREMENTS.md`.
- Category appears as both an entity and enum, so tests should clarify the currently active model.

Definition of done:

- Database tests catch mapping and migration mismatches before runtime.
- Repository generic types match the entity id types.

### Phase 6: Security Tests

Target areas:

- Authentication
- Authorization
- JWT handling
- Refresh-token rotation
- Input validation
- Cookie behavior

Test points:

- Protected resources require authentication.
- Invalid JWT is rejected.
- Expired JWT is rejected.
- Missing refresh cookie is rejected.
- Invalid refresh cookie is rejected.
- Reused refresh token is rejected.
- Malformed JSON is rejected.
- SQL-like strings in auth fields do not bypass authentication.
- Script-like strings in auth fields are treated as data and do not alter response structure.
- Duplicate registration does not leak sensitive internal details.
- Password hashes are stored, not raw passwords.

Risk notes to verify while writing tests:

- Login refresh cookie is currently configured with `HttpOnly(false)`, while refresh should normally be `HttpOnly(true)`.
- Refresh cookie is configured with `Secure(false)`, which may be acceptable only in local development.
- Access token revocation is listed in `REQUIREMENTS.md`, but no revocation mechanism is visible in current code.

Definition of done:

- Security tests demonstrate failure behavior, not only successful login behavior.
- Cookie flags are asserted so insecure regressions are visible.

### Phase 7: Product Catalog Tests

Current-code scope:

- Product entity validation.
- Product repository persistence.
- Dimension embedded fields.
- Inventory relationship.
- Category model as currently implemented.

Future-code scope:

- Product browsing endpoint.
- Product details endpoint.
- Category browsing.
- Faceted search.
- Price, brand, and category filters.
- Sorting by relevance, price, and rating.
- Product image storage and serving.

Definition of done:

- Existing product model tests pass.
- Missing catalog features are tracked as implementation gaps and not tested as if they exist.

### Phase 8: Frontend Checks

Current automated checks:

- TypeScript build.
- Vite production build.
- ESLint.

Commands:

```text
cd frontend
npm run build
npm run lint
```

Manual checks until frontend test tooling is added:

- Register form sends expected payload.
- Register duplicate email shows the backend error message.
- Login form sends expected payload.
- Login success updates UI state according to current app behavior.
- Login failure does not show a false success state.
- Refresh request includes credentials.
- Product pages render without console errors.

Future recommended frontend tests:

- Unit/component tests with Vitest and React Testing Library.
- API mocking with Mock Service Worker.
- Browser workflow tests with Playwright after stable user flows exist.

Definition of done:

- Frontend build and lint pass before backend API testing is treated as complete.
- Manual UI observations are recorded with exact browser, route, payload, and visible result.

## Test Data Plan

Use deterministic test data:

- Unique emails per test, such as `user-{test-name}@example.test`.
- Strong dummy passwords that meet current validation.
- Fixed product names and prices.
- Fixed timestamps where service design allows injecting time.
- Separate valid, invalid, expired, and revoked refresh tokens.

Do not reuse production `.env` secrets in tests.

## Environment Plan

Preferred backend test database approach:

- Use PostgreSQL-compatible tests for repository and migration behavior.
- Keep unit tests independent from a real database.
- Use isolated test data per test class or per test method.

Possible approaches:

- Testcontainers PostgreSQL for integration tests.
- A dedicated local test database for manual development.
- Mocked repositories only for unit tests where database behavior is not under test.

The database choice should match the behavior being tested. H2 is acceptable only for simple service tests that do not claim to verify PostgreSQL-specific migration or schema behavior.

## Coverage Expectations

Coverage is a signal, not the target.

Minimum meaningful coverage expectations:

- Every auth success path has one test.
- Every auth failure path has one test.
- Every token lifecycle transition has one test.
- Every public API endpoint has success and failure tests.
- Every validation annotation on auth DTOs has at least one test.
- Product persistence has one happy-path test and one invalid-model test.

Avoid tests that only assert getters, setters, generated constructors, or framework behavior.

## Execution Plan

Run in this order:

1. Backend unit tests.
2. Backend validation tests.
3. Backend repository tests.
4. Backend API integration tests.
5. Backend security tests.
6. Frontend build.
7. Frontend lint.
8. Manual browser checks for auth and product pages.

Full local verification:

```text
cd backend
.\mvnw test

cd ..\frontend
npm run build
npm run lint
```

## First Executable Pass Adjustment

Review recorded in `TESTING-PLAN-REVIEW.md`.

The first automated pass should run without requiring the normal PostgreSQL/Flyway application context. It should cover:

- Auth service unit behavior.
- JWT claim creation and decoding.
- Refresh-token hashing, expiry, rotation, replay, and expired-token behavior.
- Request and product validation annotations that exist today.
- Auth controller status codes, response body shape, refresh-cookie behavior, and error handling with mocked services.
- Repository contract checks for known model risks.

Full repository persistence, Flyway migration, and PostgreSQL compatibility tests remain required, but should be added with a deliberate PostgreSQL-compatible test database strategy instead of pretending H2 or mocks validate the production schema.

## Reporting Template

Each test pass should record:

- Date.
- Git commit or branch.
- Command run.
- Pass/fail result.
- Failing test names.
- Root cause category: test issue, code issue, environment issue, or missing requirement.
- Next action.

## Requirement Gap Log

Track these as missing or incomplete until code exists:

- OAuth login.
- CAPTCHA.
- Access token storage strategy from the frontend perspective.
- Access token revocation.
- Password recovery and reset by email.
- Optional 2FA.
- Client-side auth form validation.
- Product category browsing endpoint.
- Faceted product search.
- Product sorting.
- Product image upload, storage, and serving.
- Product model support for all required category, image, and imperial dimension fields.
- Automated frontend component tests.
- End-to-end browser workflow tests.

## Done Criteria For The First Testing Pass

The first testing pass is complete when:

- `.\mvnw test` runs and covers auth, token, validation, repository, API, and security behavior already implemented.
- `npm run build` passes for the frontend.
- `npm run lint` result is recorded.
- Requirement gaps are documented without speculative tests.
- The next implementation task can be chosen from actual failing tests or documented missing requirements.
