# API Documentation Plan

## Purpose

This plan applies `API.md` to the current `i-love-shopping` backend. It documents what can be described now, what must still be verified, and how the future OpenAPI files under `docs/api` should be structured.

## Source Review

Reviewed files:

- `API.md`
- `TESTING-PLAN.md`
- `backend/src/main/java/backend/controller/AuthController.java`
- `backend/src/main/java/backend/config/SecurityConfig.java`
- `backend/src/main/java/backend/exception/GlobalExceptionHandler.java`
- Auth DTOs under `backend/src/main/java/backend/dto/login/user`
- Auth services under `backend/src/main/java/backend/service`

Current API documentation state:

- `API.md` now defines the documentation principles and official references.
- `API-PLAN.md` now holds the project-specific execution plan.
- `/docs/api` should become the OpenAPI contract folder.

## Current API Surface

Only these controller endpoints are currently exposed:

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Register a new user account. |
| `POST` | `/api/auth/login` | Public | Authenticate with email or username and password. |
| `POST` | `/api/auth/refresh` | Public with refresh cookie | Rotate refresh token and issue a new access token. |
| `GET` | `/api/demo` | Bearer JWT | Protected demo endpoint used to prove authentication. |

## Endpoint Documentation Draft

### `POST /api/auth/register`

Description:

Registers a new account using email and password.

Functionality:

- Validates request body with `SignUpRequest`.
- Rejects duplicate email through `DuplicateException`.
- Hashes the password before persistence.
- Creates a user record with `createdAt`.
- Returns `201 Created` with a `Location` header pointing to `/api/users/{id}`.

Request body:

| Field | Type | Required | Validation |
| --- | --- | --- | --- |
| `email` | string | Yes | Not blank, size 7 to 35. Current DTO does not enforce email format. |
| `password` | string | Yes | Not empty. |

Returns:

Status `201 Created`.

Response body uses `SignUpResponse`:

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | string UUID | Created user id. |
| `email` | string | Registered email. |
| `createdAt` | string date-time | Account creation timestamp. |
| `created` | boolean | Creation flag. |
| `message` | string | Human-readable result message. |
| `status` | boolean | Operation status flag. |

Error responses:

- `400 Bad Request`: invalid request body or validation failure. Body currently depends on Spring MVC default validation handling unless standardized.
- `409 Conflict`: duplicate email. Body is Spring `ProblemDetail`.
- `500 Internal Server Error`: unexpected persistence or server failure; should not expose implementation details.

OpenAPI notes:

- Add `SignUpRequest` and `SignUpResponse` schemas.
- Add reusable `ConflictProblem` response.
- Add an example duplicate email response.

### `POST /api/auth/login`

Description:

Authenticates an existing user and returns a bearer access token.

Functionality:

- Validates request body with `LoginRequest`.
- Delegates authentication to Spring Security `AuthenticationManager`.
- Generates a JWT access token.
- Issues an initial refresh token.
- Sends refresh token in a `refresh` cookie.

Request body:

| Field | Type | Required | Validation |
| --- | --- | --- | --- |
| `userNameOrEmail` | string | Yes | Not blank, size 3 to 35. Message currently says 3 to 20 and should be corrected in code later. |
| `password` | string | Yes | Not blank. |

Returns:

Status `200 OK`.

Response body uses `LoginResponse`:

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | string UUID | Authenticated user id. |
| `accessToken` | string JWT | Bearer access token. |
| `tokenType` | string | Expected value: `Bearer`. |
| `expiresIn` | integer seconds | Access token lifetime. |
| `message` | string | Human-readable result message. |
| `status` | boolean | Operation status flag. |

Response cookie:

- `refresh`: refresh token transport value.
- Current login cookie flags: `HttpOnly=false`, `Secure=false`.
- Intended production contract should likely be `HttpOnly=true`, `Secure=true` outside local development, and explicit `SameSite`.

Error responses:

- `400 Bad Request`: invalid request body or validation failure.
- `401 Unauthorized`: invalid credentials or authentication failure. Body is Spring `ProblemDetail` for handled authentication exceptions.
- `500 Internal Server Error`: possible current risk if authentication succeeds but user lookup fails.

OpenAPI notes:

- Add `LoginRequest` and `LoginResponse` schemas.
- Document `Set-Cookie` behavior in the operation description.
- Do not include real JWT examples.

### `POST /api/auth/refresh`

Description:

Rotates a refresh token and returns a new bearer access token.

Functionality:

- Reads the `refresh` cookie.
- Looks up the hashed refresh token.
- Rejects revoked, expired, or unknown tokens.
- Revokes the used token.
- Creates a new refresh token in the same token family.
- Returns a new access token.
- Sends the new refresh token in a replacement `refresh` cookie.

Request cookies:

| Cookie | Required | Meaning |
| --- | --- | --- |
| `refresh` | Yes | Raw refresh token transport value. |

Returns:

Status `200 OK`.

Response body uses `AuthResponse`:

| Field | Type | Meaning |
| --- | --- | --- |
| `accessToken` | string JWT | New bearer access token. |
| `tokenType` | string | Expected value: `Bearer`. |
| `expiresIn` | integer seconds | Access token lifetime. |
| `message` | string | Human-readable result message. |

Response cookie:

- `refresh`: rotated refresh token.
- Current refresh cookie flags: `HttpOnly=true`, `Secure=false`.

Error responses:

- `401 Unauthorized`: missing refresh cookie, unknown token, revoked token, expired token, or authentication failure.
- `500 Internal Server Error`: unexpected persistence or server failure.

Current contract:

`SecurityConfig` now permits `/api/auth/refresh` together with `/api/auth/login` and `/api/auth/register`. The implemented contract is Option A: the refresh endpoint is public at the Spring Security route level, but the controller still requires a valid `refresh` cookie.

OpenAPI notes:

- Add cookie-based security scheme or operation-level cookie parameter.
- Add `AuthResponse` schema.
- Add reusable `UnauthorizedProblem` response.

### `GET /api/demo`

Description:

Protected diagnostic endpoint that confirms bearer-token authentication.

Functionality:

- Requires authenticated security context.
- Logs principal and authorities.
- Returns a simple text response.

Request headers:

| Header | Required | Meaning |
| --- | --- | --- |
| `Authorization` | Yes | `Bearer {accessToken}` |

Returns:

- `200 OK` with text body: `You are authenticated`.

Error responses:

- `401 Unauthorized`: missing, malformed, invalid, or expired bearer token.

OpenAPI notes:

- Mark with bearer JWT security.
- Response content type should be documented as `text/plain` unless implementation changes to JSON.

## Error Response Plan

Use RFC 9457 problem details as the documented error model.

Reusable error responses to define:

| Name | Status | Use |
| --- | --- | --- |
| `BadRequestProblem` | `400` | Malformed JSON and validation failures. |
| `UnauthorizedProblem` | `401` | Missing or invalid authentication. |
| `ConflictProblem` | `409` | Duplicate account email. |
| `InternalServerErrorProblem` | `500` | Unexpected server failure. |

Current implementation notes:

- `DuplicateException` maps to `409 Conflict` with `ProblemDetail`.
- `AuthenticationException` maps to `401 Unauthorized` with `ProblemDetail`.
- `BadCredentialsException` maps to `401 Unauthorized` with `ProblemDetail`.
- Validation errors are not explicitly handled in `GlobalExceptionHandler`; document current framework behavior until standardized.

## OpenAPI File Structure

Create the OpenAPI contract under `docs/api`:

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

File responsibilities:

- `openapi.yaml`: entry document with `openapi`, `info`, `servers`, tags, top-level `paths`, and top-level component references.
- `paths/auth.yaml`: auth endpoint operations.
- `components/schemas/auth.yaml`: `SignUpRequest`, `SignUpResponse`, `LoginRequest`, `LoginResponse`, and `AuthResponse`.
- `components/schemas/problem.yaml`: RFC 9457 problem detail schema.
- `components/responses/errors.yaml`: reusable `400`, `401`, `409`, and `500` responses.
- `components/security/schemes.yaml`: bearer JWT and refresh cookie documentation.
- `examples/auth`: safe request and response examples with fake data only.

## Execution Plan

1. Keep `API.md` as the reference standard for writing API documentation.
2. Keep this plan aligned with the codebase as endpoints are added or changed.
3. Add `docs/api/openapi.yaml` after the refresh endpoint contract is decided.
4. Add auth schemas and error schemas before adding endpoint examples.
5. Add one OpenAPI operation at a time, starting with register, then login, then refresh, then demo.
6. Validate the OpenAPI document with an OpenAPI-compatible linter or bundler once tooling is chosen.
7. Update `TESTING-PLAN.md` links from API tests to the documented OpenAPI operations when specs exist.

## Project-Wide Endpoint Roadmap

These endpoints give the eagle-eye API map for the whole e-commerce project. Only the endpoints listed in `Current API Surface` are implemented today. The rest are placeholders and are marked as `planned` in `docs/api/openapi.yaml`.

### Auth And Account Access

| Method | Path | Status | Functionality | Main success response |
| --- | --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Implemented | Create account, hash password, persist user. | `201 Created` with `SignUpResponse`. |
| `POST` | `/api/auth/login` | Implemented | Authenticate credentials, return access token, set refresh cookie. | `200 OK` with `LoginResponse`. |
| `POST` | `/api/auth/refresh` | Implemented | Rotate refresh token and return new access token. | `200 OK` with `AuthResponse`. |
| `POST` | `/api/auth/logout` | Planned | Revoke current refresh token and clear refresh cookie. | `204 No Content`. |
| `POST` | `/api/auth/password-reset/request` | Planned | Accept email and start password reset flow without leaking account existence. | `202 Accepted`. |
| `POST` | `/api/auth/password-reset/confirm` | Planned | Validate reset token and set a new password. | `204 No Content`. |
| `GET` | `/api/oauth2/authorization/google` | Framework/planned | Start Google OAuth login if OAuth is enabled through Spring Security. | Redirect response, not normal JSON. |
| `GET` | `/login/oauth2/code/google` | Framework/planned | OAuth callback handled by Spring Security. | Redirect or token/session behavior to be defined. |

Expected auth error responses:

- `400 Bad Request`: invalid JSON or failed validation.
- `401 Unauthorized`: bad credentials, missing bearer token, invalid bearer token, invalid refresh token, expired token.
- `409 Conflict`: duplicate registration email.
- `500 Internal Server Error`: unexpected persistence, token generation, or server failure.

### Product Catalog

| Method | Path | Status | Functionality | Main success response |
| --- | --- | --- | --- | --- |
| `GET` | `/api/products` | Planned | List products with pagination, search, filters, and sorting by relevance, price, rating, or newest. | `200 OK` with `ProductListResponse`. |
| `POST` | `/api/products` | Planned admin | Create product with required catalog fields, images, inventory, and dimensions. | `201 Created` with `Product`. |
| `GET` | `/api/products/{productId}` | Planned | Return one product detail page. | `200 OK` with `Product`. |
| `PUT` | `/api/products/{productId}` | Planned admin | Replace editable product details. | `200 OK` with `Product`. |
| `DELETE` | `/api/products/{productId}` | Planned admin | Delete or archive a product. | `204 No Content`. |
| `GET` | `/api/categories` | Planned | Return category tree or flat category list. | `200 OK` with category array. |
| `GET` | `/api/categories/{categoryId}/products` | Planned | Return products for one category. | `200 OK` with `ProductListResponse`. |

Expected product/catalog error responses:

- `400 Bad Request`: invalid page, size, price range, sort value, product payload, or image metadata.
- `401 Unauthorized`: admin-only write attempted without authentication.
- `403 Forbidden`: authenticated user is not allowed to create, update, or delete products.
- `404 Not Found`: product or category id does not exist.
- `409 Conflict`: duplicate SKU/name conflict or inventory state conflict.
- `422 Unprocessable Content`: syntactically valid product data fails business rules.

### Cart And Checkout

| Method | Path | Status | Functionality | Main success response |
| --- | --- | --- | --- | --- |
| `GET` | `/api/cart` | Planned | Return current authenticated user's cart. | `200 OK` with `Cart`. |
| `POST` | `/api/cart/items` | Planned | Add a product and quantity to the cart. | `201 Created` with `Cart`. |
| `PATCH` | `/api/cart/items/{cartItemId}` | Planned | Update cart item quantity. | `200 OK` with `Cart`. |
| `DELETE` | `/api/cart/items/{cartItemId}` | Planned | Remove one cart item. | `204 No Content`. |
| `POST` | `/api/checkout` | Planned | Validate cart, stock, address, payment intent, and create an order. | `201 Created` with `Order`. |

Expected cart/checkout error responses:

- `400 Bad Request`: invalid quantity or malformed checkout payload.
- `401 Unauthorized`: cart belongs to an authenticated user and token is missing or invalid.
- `402 Payment Required`: payment is required or payment authorization failed.
- `404 Not Found`: product, cart item, or address not found.
- `409 Conflict`: cart item quantity exceeds available inventory or cart changed during checkout.
- `422 Unprocessable Content`: cart is empty, address cannot be used, product is not purchasable, or checkout violates business rules.

### Orders

| Method | Path | Status | Functionality | Main success response |
| --- | --- | --- | --- | --- |
| `GET` | `/api/orders` | Implemented | List JWT user's orders. Query: `page`, `size`, optional `status` (`pending\|paid\|shipped\|delivered\|cancelled`), optional `sort` (`date_desc` default, `date_asc`, `status_asc`, `status_desc`). | `200 OK` with `OrderListResponse` (`items` / `totalItems` / `totalPages`). |
| `GET` | `/api/orders/{orderId}` | Implemented | Return one order owned by the JWT user. Wrong owner or missing id is 404 (no existence leak). | `200 OK` with `Order` (`statusUpdates`, `cancellable`; no `paymentClientSecret`). |
| `POST` | `/api/orders/{orderId}/cancel` | Implemented | Cancel only while `pending`. Settles Stripe PI cancel + stock restore; no refund. Already paid/shipped/delivered/cancelled or succeeded PI → 409 `ORDER_NOT_CANCELLABLE`. | `200 OK` with `Order` (`status=cancelled`, `cancellable=false`). |

Expected order error responses:

- `400 Bad Request`: invalid `sort` or `status` query value.
- `401 Unauthorized`: missing or invalid bearer token.
- `404 Not Found`: order id does not exist, is a guest order, or belongs to another user.
- `409 Conflict`: order is not cancellable (`code=ORDER_NOT_CANCELLABLE`).

PCI: Stripe PaymentIntent id (`providerReference`) and card data are never returned on `Order`. `paymentClientSecret` remains checkout 201 only. Filters use `customer_order.status` and `created_at` only.

### Profile, Addresses, And Reviews

| Method | Path | Status | Functionality | Main success response |
| --- | --- | --- | --- | --- |
| `GET` | `/api/profile` | Planned | Return current user's profile. | `200 OK` with `Profile`. |
| `PUT` | `/api/profile` | Planned | Update current user's profile fields. | `200 OK` with `Profile`. |
| `GET` | `/api/addresses` | Planned | List current user's saved addresses. | `200 OK` with address array. |
| `POST` | `/api/addresses` | Planned | Create a saved address. | `201 Created` with `Address`. |
| `PUT` | `/api/addresses/{addressId}` | Planned | Replace a saved address. | `200 OK` with `Address`. |
| `DELETE` | `/api/addresses/{addressId}` | Planned | Delete a saved address. | `204 No Content`. |
| `POST` | `/api/reviews` | Planned | Create a review for a product. | `201 Created` with `Review`. |

Expected profile/review error responses:

- `400 Bad Request`: invalid profile, address, or review payload.
- `401 Unauthorized`: missing or invalid bearer token.
- `403 Forbidden`: address or review belongs to another user.
- `404 Not Found`: address or product does not exist.
- `409 Conflict`: duplicate review for the same product by the same user.

## HTTP Error Response Learning Guide

The project should standardize JSON error bodies with Spring `ProblemDetail`, following RFC 9457. The media type should be `application/problem+json` when the response body is a problem detail.

Problem detail fields:

| Field | Meaning |
| --- | --- |
| `type` | URI identifier for the problem kind. `about:blank` is the generic default. |
| `title` | Short human-readable problem title. |
| `status` | HTTP status code repeated in the body. |
| `detail` | Human-readable explanation for this occurrence. Do not leak secrets or internals. |
| `instance` | URI reference identifying this specific request or failing resource. |

Client and server error statuses to understand:

| Status | Meaning | Project usage |
| --- | --- | --- |
| `400 Bad Request` | Request syntax, JSON, query parameter, or validation is invalid. | DTO validation failures, malformed JSON, invalid pagination, invalid quantity. |
| `401 Unauthorized` | Authentication is missing, invalid, or expired. | Bad login, missing bearer JWT, invalid JWT, missing or invalid refresh cookie. |
| `402 Payment Required` | Reserved by HTTP but useful in payment APIs. | Planned checkout payment authorization failure. |
| `403 Forbidden` | User is authenticated but not allowed. | Non-admin product writes, reading another user's address. Order ownership uses 404. |
| `404 Not Found` | Resource does not exist or should not be revealed. | Missing product, category, order, cart item, or address. |
| `405 Method Not Allowed` | Path exists but method is unsupported. | Framework-generated response when route exists for another method. |
| `409 Conflict` | Request conflicts with current state. | Duplicate email, stock conflict, duplicate review, stale cart state. |
| `415 Unsupported Media Type` | Request content type is not accepted. | Sending non-JSON body to JSON endpoints. |
| `422 Unprocessable Content` | Syntax is valid but business rules reject it. | Empty cart checkout, invalid purchasability, unusable address. |
| `429 Too Many Requests` | Client sent too many requests. | Planned rate limiting for login, password reset, or search abuse. |
| `500 Internal Server Error` | Unexpected server failure. | Bugs, persistence failures, unhandled exceptions. |
| `501 Not Implemented` | Server does not support the requested functionality. | Documentation placeholder response for planned endpoints until implemented. |
| `503 Service Unavailable` | Dependency or server is temporarily unavailable. | Database, email provider, payment provider, or storage outage. |

Current exception-handler coverage:

| Exception source | Current response |
| --- | --- |
| `DuplicateException` | `409 Conflict` with `ProblemDetail`. |
| `RefreshTokenExpiredException` | `401 Unauthorized` with `ProblemDetail`. |
| `AuthenticationException` | `401 Unauthorized` with `ProblemDetail`. |
| `BadCredentialsException` | `401 Unauthorized` with `ProblemDetail`. |
| Validation exceptions | Currently left to Spring MVC default handling; should be standardized with `ProblemDetail`. |
| Missing resources | No project-specific handler yet; should become `404 Not Found` with `ProblemDetail`. |
| Business-rule failures | No project-specific handler yet; should become `409 Conflict` or `422 Unprocessable Content` depending on the failure. |
| Rate limiting | Not implemented; should become `429 Too Many Requests` if added. |

Status selection rule:

- Use `400` when the request itself is malformed or violates simple validation.
- Use `401` when the client must authenticate or re-authenticate.
- Use `403` when authentication succeeded but authorization failed.
- Use `404` when the resource is absent or intentionally hidden.
- Use `409` when the operation conflicts with current server state.
- Use `422` when the request shape is valid but domain rules reject it.
- Use `500` only when the server failed unexpectedly.

## Bug Risk Report

Use this section during API planning, OpenAPI updates, and test planning. A risk is resolved only when implementation, API documentation, and tests all agree.

### Resolved Or Partly Resolved Risks

| Risk | Current review result | Evidence | Follow-up |
| --- | --- | --- | --- |
| Rotated refresh token hash was written to the old token instead of the new token. | Partly resolved. `rotateRefreshToken` now calls `newRefreshToken.setHashedToken(...)`. | `RefreshTokenService.rotateRefreshToken`. | Add API/security test proving the old refresh token cannot be reused and the new refresh token can be used once. |
| New rotated refresh token expiry used epoch seconds instead of creation time plus duration. | Resolved for rotated tokens. `newRefreshToken.setExpiredAt(newRefreshToken.getCreatedAt().plusSeconds(...))` is now used. | `RefreshTokenService.rotateRefreshToken`. | Add regression test asserting rotated token `expiredAt` is after `createdAt` by the configured duration. |
| Initial refresh token expiry used epoch seconds instead of creation time plus duration. | Resolved in code. `issueInitialRefreshToken` now sets `expiredAt` from `refreshToken.getCreatedAt().plusSeconds(...)`. | `RefreshTokenService.issueInitialRefreshToken`. | Add regression test asserting initial token `expiredAt` is after `createdAt` by the configured duration. |
| Expired refresh token rotation could still create fresh credentials. | Resolved in response behavior. `rotateRefreshToken` now throws `RefreshTokenExpiredException` before creating a new refresh token or access token, and the global handler maps it to `401 Unauthorized`. | `RefreshTokenService.rotateRefreshToken`; `GlobalExceptionHandler.refreshTokenExpired`. | Add API/security test proving an expired refresh token returns `401` and does not create replacement credentials. Persistence of the expired/revoked marker is still covered by the revocation persistence risk below. |
| Refresh endpoint was blocked before the controller could read the refresh cookie. | Resolved in route configuration. `/api/auth/refresh` is now included in the permitted request matchers. | `SecurityConfig.appSecurityFilterChain`. | Update OpenAPI status from `implemented-controller-security-gap` to `implemented`, then add integration tests for refresh without bearer token but with a valid refresh cookie. |

### Open Risks

| Severity | Area | Risk | API impact | Recommended documentation/test action |
| --- | --- | --- | --- | --- |
| High | Refresh token revocation persistence | `rotateRefreshToken` mutates the old token, and the expired-token branch mutates expired/revoked state, but the service method is not visibly transactional and does not explicitly save the mutated existing token. Those state changes may not persist reliably. | Refresh-token replay protection and expired-token audit state may be weaker than the API contract claims. | Add transactional/service tests proving old-token revocation and expired-token state changes persist after rotation or expiry rejection. |
| Medium | Refresh family revocation | `revokeAllTokensInThatFamily` uses `@Modifying` but no visible transaction boundary around the service method. | Reuse of a revoked token may fail to revoke the whole family reliably. | Add replay attack test and decide where transaction boundaries should live. |
| Medium | Login cookie security | Login refresh cookie is currently `HttpOnly=false`, `Secure=false`, and has no explicit `SameSite`. | API docs should not imply production-safe cookie behavior. | Keep current flags documented. Add future production contract: `HttpOnly=true`, `Secure=true`, explicit `SameSite`. |
| Medium | Login principal lookup | Login accepts `userNameOrEmail`, but after authentication the service looks up only by email and calls `user.get()`. If authentication principal is username or user lookup fails, this can become a `500`. | Login error behavior may violate documented `401` or `400` contract. | Add login tests for username and email paths. Document current response-risk as `500` until fixed. |
| Medium | Validation error shape | Validation exceptions are not explicitly handled in `GlobalExceptionHandler`. | `400` responses may not match the planned RFC 9457 `ProblemDetail` model consistently. | Add validation exception handling plan and API tests for invalid register/login payloads. |
| Medium | Product id contract mismatch | OpenAPI planned product paths use UUID ids, while current `Product.id` is `BigInteger` and `ProductRepository` uses `jakarta.persistence.Id` as the repository id type. | Future product API contract may drift from persistence model. | Decide product id type before implementing product controllers. Update OpenAPI if ids remain numeric. |
| Medium | Product repository type | `ProductRepository extends JpaRepository<Product, Id>` uses the annotation type instead of the entity id type. | Product endpoints may fail when implemented. | Track as implementation risk before product API work starts. |
| Medium | Product requirements mismatch | Requirements call for images and metric/imperial dimensions. Current `Product` has no image model, category relation is indirect through `Category`, and `Dimension` only exposes width and height fields. | OpenAPI planned product schema is aspirational and broader than current entity support. | Keep product endpoints marked `planned`; add implementation tasks before marking product API implemented. |
| Low | DTO validation messages | `LoginRequest` allows max 35 but message says 20; `SignUpRequest.email` message says username and lacks email-format validation. | Client-facing validation messages may confuse API consumers. | Record as API polish risk and add validation tests once messages are standardized. |
| Low | Error handler specificity | Both `AuthenticationException` and `BadCredentialsException` handlers exist. Spring usually selects the most specific handler, but tests should prove the intended body detail. | `401` problem detail text may vary from docs. | Add controller tests for invalid login and invalid refresh token. |

### Risk Reporting Rule

Every future API-plan review should answer:

1. Which risks were resolved by code changes?
2. Which risks are still open but documented correctly?
3. Which risks require OpenAPI changes because the contract and implementation no longer match?
4. Which risks need tests before the endpoint can be called production-ready?

When a risk is resolved, move it to `Resolved Or Partly Resolved Risks` with the exact code evidence and the test that proves it.

## OpenAPI Execution Result

Created `docs/api/openapi.yaml` with:

- Implemented auth operations.
- Protected demo operation.
- Planned auth, product, category, cart, checkout, order, profile, address, and review operations.
- Shared bearer JWT and refresh-cookie security schemes.
- Shared request and response schemas.
- Shared RFC 9457 `ProblemDetail` schema.
- Shared reusable error responses for `400`, `401`, `402`, `403`, `404`, `409`, `422`, `500`, and `501`.

Current result from the May 25, 2026 risk review:

- `/api/auth/refresh` was changed from `x-implementation-status: implemented-controller-security-gap` to `implemented`, because `SecurityConfig` now permits the route and the controller requires the refresh cookie.
- Keep `401 Unauthorized` documented for expired refresh tokens, now backed by `RefreshTokenExpiredException`.

## Review Notes

Reviewed after drafting and again during bug-risk review:

- The implemented endpoint list only includes endpoints found in `AuthController`.
- The plan records `/api/auth/refresh` as public at the Spring Security route level while still requiring a valid refresh cookie at the controller level.
- Every current endpoint has description, functionality, returns, and error responses.
- The OpenAPI folder structure is documented and matched by `docs/api/README.md`.
- Product and ecommerce endpoints remain placeholders because they are represented by entities and repositories but do not yet have controllers.
- The bug-risk report should be reviewed before changing `docs/api/openapi.yaml` from planned or gap status to implemented status.
