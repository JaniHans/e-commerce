# API Documentation Principles

## Purpose

This document is the reference standard for writing API documentation in this project. Use it before creating or updating `API-PLAN.md` and before writing OpenAPI files under `docs/api`.

The documentation must describe the API contract that clients can rely on, not only the current controller implementation. When the implementation and the intended contract differ, document the current behavior as a gap in `API-PLAN.md`.

## Official References

- OpenAPI Specification latest version, currently 3.2.0 as of the reviewed official spec: https://spec.openapis.org/oas/latest
- OpenAPI Specification version list and schemas: https://spec.openapis.org/oas/
- OpenAPI paths and operations guide: https://learn.openapis.org/specification/paths.html
- HTTP semantics and status codes, RFC 9110: https://www.rfc-editor.org/rfc/rfc9110
- Problem Details for HTTP APIs, RFC 9457: https://www.rfc-editor.org/rfc/rfc9457
- Spring Framework REST error responses and `ProblemDetail`: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
- Spring Framework controller validation: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html
- Spring Security OAuth2 Resource Server JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- Jakarta Bean Validation specification: https://jakarta.ee/specifications/bean-validation/

## Core Principles

1. Write for API consumers first.
   Every endpoint must explain what problem it solves, what request it expects, what successful response it returns, what side effects happen, and which error responses clients must handle.

2. Treat status codes as part of the contract.
   Use RFC 9110 semantics. Do not document vague "success" or "failure" states without exact HTTP status codes.

3. Use one error model.
   Error responses should be documented as RFC 9457 problem details. For this Spring backend, that means documenting `ProblemDetail` fields such as `type`, `title`, `status`, `detail`, and `instance` when they are present.

4. Separate current behavior from intended behavior.
   If the implementation currently returns a framework default error or has a security mismatch, record it as a project gap. Do not make the API docs pretend the implementation is already complete.

5. Document authentication explicitly.
   Each endpoint must state whether it is public, requires a bearer access token, requires a refresh cookie, or has mixed behavior that still needs correction.

6. Document request and response schemas using DTO names.
   Use the Java DTOs as the source of truth until OpenAPI schemas are generated or manually maintained. Include field names, types, required fields, validation constraints, and meaning.

7. Document side effects.
   Authentication endpoints must mention cookie writes, token rotation, token revocation, database writes, and `Location` headers where applicable.

8. Keep examples small and realistic.
   Examples should show the shape of payloads without leaking real secrets, real JWTs, production emails, or environment-specific values.

9. Keep OpenAPI machine-readable and Markdown human-readable.
   Markdown can explain workflows and design notes. OpenAPI files under `docs/api` must remain valid OpenAPI descriptions that tools can parse.

10. Verify documentation against code and tests.
   Endpoint docs should be checked against controller mappings, DTOs, validation annotations, security configuration, exception handlers, and API integration tests.

## Endpoint Documentation Template

Each endpoint section should contain:

- Method and path.
- Short description.
- Functionality.
- Authentication requirements.
- Request headers, cookies, path parameters, query parameters, and body.
- Validation rules.
- Successful response status, headers, cookies, and body schema.
- Error responses with status codes and error body shape.
- Side effects.
- Current implementation notes or gaps.
- Related tests once they exist.

## OpenAPI Documentation Rules

Use OpenAPI for the machine-readable contract and Markdown for project reasoning.

Required OpenAPI coverage:

- `openapi`, `info`, and `servers`.
- `paths` for every public endpoint.
- `operationId` for every operation.
- `tags` grouped by domain, such as `Auth`.
- `requestBody` schemas for JSON inputs.
- `responses` for success and known error cases.
- `components.schemas` for request, response, and problem detail models.
- `components.responses` for reusable errors such as `BadRequest`, `Unauthorized`, `Conflict`, and `ValidationError`.
- `components.securitySchemes` for bearer JWT and refresh-cookie behavior.

Preferred file structure:

```text
docs/api/
  README.md
  openapi.yaml
  paths/
    auth.yaml
  components/
    schemas/
      auth.yaml
      problem.yaml
    responses/
      errors.yaml
    security/
      schemes.yaml
  examples/
    auth/
      register-request.json
      register-response.json
      login-request.json
      login-response.json
      refresh-response.json
      problem-conflict.json
```

`docs/api/openapi.yaml` should be the entry document. Split files may be referenced with relative `$ref` values only when the selected OpenAPI tooling supports bundled multi-file specs.

The project OpenAPI file currently uses OpenAPI `3.1.0` for broad tooling compatibility, while this reference document links to the latest official OpenAPI version.

## Project-Specific API Baseline

Current backend stack:

- Java 21
- Spring Boot 4.0.5
- Spring Web MVC
- Spring Security
- OAuth2 Resource Server JWT validation
- Jakarta Bean Validation
- Spring `ProblemDetail`
- PostgreSQL and Flyway

Current controller surface:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `GET /api/demo`

Current security baseline:

- `/api/auth/register` and `/api/auth/login` are public.
- Other endpoints are configured as authenticated in `SecurityConfig`.
- Access tokens are bearer JWTs.
- Refresh tokens are transported in a `refresh` cookie.

Important documentation caution:

`POST /api/auth/refresh` currently has controller logic based on the `refresh` cookie, but `SecurityConfig` protects every endpoint except login and register. The intended contract must be confirmed by tests and implementation before final OpenAPI documentation treats refresh as public-cookie-only behavior.
