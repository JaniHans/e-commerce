# Testing Plan Review

Date: 2026-05-25

## Scope Reviewed

- `TESTING.md`
- `TESTING-PLAN.md`
- Backend Maven/Spring Boot test setup
- Current backend auth, JWT, refresh-token, validation, controller, and repository code

## Findings

- The plan correctly prioritizes auth, JWT, refresh-token rotation, request validation, API behavior, and product persistence risks.
- The existing backend test command was not executable as a clean baseline because the default `@SpringBootTest` attempted to connect to PostgreSQL/Flyway through the normal application properties.
- Full repository and migration verification should use PostgreSQL-compatible integration tests later. For this first pass, repository work should stay to contract tests unless a dedicated test database or Testcontainers setup is added.
- `ProductRepository` currently declares `JpaRepository<Product, Id>` where `Id` is `jakarta.persistence.Id`, not the entity ID type. This should be exposed by a focused test.
- `SignUpRequest.email` now has `@Email`, so the plan note saying email format validation is missing is stale.
- Product stock quantity is primitive `long`, so `@NotNull` cannot catch a missing value. This is a current model validation gap.

## Adjustments Applied

- Keep the first executable pass focused on unit, validation, controller API, security-adjacent cookie/error behavior, and repository contract checks.
- Do not add Testcontainers or another database dependency until the project owner chooses a PostgreSQL test database strategy.
- Treat full Flyway/JPA persistence checks as the next testing layer, not as a blocker for the first executable pass.
