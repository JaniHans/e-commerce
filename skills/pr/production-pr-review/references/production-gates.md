# Production PR Review Gates

## Source Of Truth

Use these local files before judging the branch:

- `AGENTS.md` for repository-specific agent rules.
- `PROJECT.md` when the branch affects architecture, roadmap alignment, or cross-project behavior.
- `skills/java/java.md` for Java quality rules.
- `skills/java/java-spring-boot.md` for Spring Boot, security, validation, transactions, and generated-code rules.
- `skills/typescript/typescript-code-standards.md` for frontend TypeScript and React standards.
- `skills/testing/testing.md` for test strategy and coverage expectations.
- `skills/security/security.md` for security review.
- `docs/api/README.md`, `skills/openapi/API.md`, and `skills/openapi/API-PLAN.md` for API contract review.

When external references are needed, use official documentation only, such as:

- Spring Security: https://spring.io/projects/spring-security
- Spring Security reference: https://docs.spring.io/spring-security/reference/
- Spring Boot reference: https://docs.spring.io/spring-boot/
- Spring Framework reference: https://docs.spring.io/spring-framework/reference/
- OWASP Cheat Sheet Series: https://cheatsheetseries.owasp.org/index.html
- OWASP Developer Guide security principles: https://devguide.owasp.org/en/02-foundations/03-security-principles/
- OpenAPI Specification: https://spec.openapis.org/oas/latest
- HTTP semantics RFC 9110: https://www.rfc-editor.org/rfc/rfc9110
- Problem Details RFC 9457: https://www.rfc-editor.org/rfc/rfc9457
- TypeScript documentation: https://www.typescriptlang.org/docs/
- React documentation: https://react.dev/reference/react
- JUnit 5 User Guide: https://junit.org/junit5/docs/current/user-guide/
- Testcontainers documentation: https://java.testcontainers.org/
- PostgreSQL documentation: https://www.postgresql.org/docs/

## Blocker Gates

Fail the pre-PR review if any of these apply:

- Correctness: The branch introduces a reproducible runtime error, broken flow, invalid state transition, data loss, stale state, race condition, or endpoint/UI behavior that contradicts requirements.
- Security: Authentication, authorization, token handling, CORS, CSRF, cookie flags, input validation, output encoding, file handling, secrets, logging, or dependency behavior violates `skills/security/security.md` or the official security references.
- API contract: Implemented backend behavior, OpenAPI, generated clients, frontend calls, and tests do not agree on methods, paths, schemas, status codes, error shapes, authentication, cookies, or side effects.
- Database and domain model: Entity changes, migrations, constraints, indexes, repositories, or transaction boundaries can corrupt data, break startup, weaken consistency, or lack rollback/migration consideration.
- Testing: Meaningful changed behavior has no unit, integration, API, security, or regression test coverage, or existing tests fail.
- Build and generated code: The branch modifies generated files directly, skips required generation, introduces compiler/linter/type errors, or leaves generated clients/contracts stale.
- Production configuration: The branch hardcodes environment-specific values, exposes debug behavior, weakens production defaults, leaks secrets, or changes deploy/runtime assumptions without documentation.
- Observability and failure handling: The branch loses important audit/security logs, logs secrets/PII, hides operational failures, or introduces errors without safe fallback behavior.

## Project Permission Gate

Security configuration and database domain-model changes require extra scrutiny. During review, report risks and required fixes, but do not silently patch these areas. If the user asks for fixes that change security configuration or database domain modeling, ask permission first and propose the plan.

## Backend Review

Check Spring and Java changes for:

- Constructor injection only; no field injection.
- Service-method transaction boundaries with `@Transactional`, including read-only query methods.
- Validation annotations on DTO fields and `@Valid` on request bodies.
- Centralized error handling through `@ControllerAdvice` and production-safe `ProblemDetail` responses.
- Explicit authorization at route and service layers for private data and admin behavior.
- Parameterized database access through ORM/query APIs; no unsafe string-built queries.
- No direct edits under generated source directories.
- Java 21 idioms only where they improve clarity; no cleverness that hides domain behavior.

## Frontend Review

Check TypeScript and React changes for:

- Strict types, no `any` unless justified and isolated, and safe `unknown` narrowing.
- API calls aligned with generated types or documented API contracts.
- Server state handled with clear loading, error, retry, invalidation, and stale-data behavior.
- Auth/session behavior that avoids token leakage into unsafe browser storage.
- Accessible UI states for forms, errors, disabled controls, navigation, and keyboard use.
- No client-only authorization assumptions for protected data or actions.

## API Review

For endpoint or client changes, verify:

- OpenAPI uses the implemented method, path, request schema, response schema, status codes, auth model, cookies, headers, and error model.
- New or changed endpoints document side effects and current implementation gaps.
- API examples contain fake deterministic data only; no real tokens, secrets, emails, or production data.
- Frontend code handles the documented success and error responses, not just the happy path.

## Testing Review

Expect tests that prove the changed behavior at the right level:

- API integration tests first for endpoint behavior and security-sensitive flows.
- Focused unit tests for domain logic, validators, token handling, calculations, or edge cases.
- Repository or integration tests for persistence behavior, constraints, migrations, and transactions.
- Frontend tests for user-visible behavior, forms, API error states, routing, and state transitions.
- Regression tests for every bug fix.

Run only relevant commands, but prefer complete project verification before declaring readiness. Record every command and result.

## Severity

- Critical: Must not open or approve the PR. Data loss, exploitable security issue, broken auth, broken build, or production outage risk.
- High: Must fix before PR approval. Broken core behavior, API contract drift, missing security enforcement, or missing tests for risky behavior.
- Medium: Should fix before merge. Maintains correctness but leaves meaningful maintainability, edge-case, UX, or observability risk.
- Low: Non-blocking polish, cleanup, naming, or small documentation improvement.

Do not inflate severity for style-only preferences. Do not downplay missing tests when the behavior is business-critical, security-sensitive, or historically fragile.
