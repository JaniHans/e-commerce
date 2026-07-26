# Architecture Decision Records

This file tracks important project decisions, the current status of larger tasks, and the reasoning behind them.

## [SC-1] Database Design And Entity Relationships

- Status: Done
- Estimated effort: 7 days
- Actual effort: 14 days
- Started: 2026-04-13
- Last updated: 2026-06-04

### Summary

This workstream covers the core backend data model for the e-commerce platform. The current entity model defines account identity, guest identity, catalog, cart, order, payment, review, inventory, and refresh-token relationships before larger service logic is built on top.

### Decisions Finalized

#### Account And Identity

- `User` maps to `app_user` and is the registered account root.
- `GuestUser` maps to `guest_user` and is modeled separately from registered `User`.
- `User` to `Profile` is `OneToOne`, with `User` as the owning side through `profile_id`.
- `User` to `Address` is `OneToOne`, with `User` as the owning side through `address_id`.
- `Address` deliberately stays `OneToOne` for this project stage. A larger marketplace could need a multi-address book, but the candle-shop scope keeps one address per account/checkout identity to avoid extra address-management complexity.
- `User` to `Authority` is `OneToOne`, with `User` as the owning side through `authority_id`.
- `GuestUser` to `Authority` is `OneToOne`, with `GuestUser` as the owning side through `authority_id`.
- `Authority` is the inverse side of both registered-user and guest-user authority relationships through `mappedBy = "authority"`.
- `User` to `RefreshToken` is `OneToMany` / `ManyToOne`, with `RefreshToken` as the owning side through `user_id`.
- `Profile` remains a separate registered-user profile concept instead of moving first name and last name into `User` or `Address`. This keeps the account table smaller and preserves a clean place for profile fields while guest checkout can still collect checkout identity fields separately.

#### Orders, Cart, And Payment

- `User` to `Order` is `OneToMany` / `ManyToOne`, with `Order` as the owning side through `user_id`.
- `GuestUser` to `Order` is `OneToMany` / `ManyToOne`, with `Order` as the owning side through `guest_user_id`.
- `GuestUser` keeps a one-to-many order relationship so later business logic can fetch more than one order for the same guest identity instead of forcing a new guest row for every checkout.
- `Order` to `OrderItem` is `OneToMany` / `ManyToOne`, with `OrderItem` as the owning side through `order_id`.
- `Order` to `Payment` is `OneToOne`, with `Order` as the owning side through `payment_id`.
- `Cart` to `CartItem` is `OneToMany` / `ManyToOne`, with `CartItem` as the owning side through `cart_id`.

#### Catalog, Inventory, And Reviews

- `Inventory` to `Product` is `OneToMany` / `ManyToOne`, with `Product` as the owning side through `inventory_id`.
- `Product` to `OrderItem` is `OneToMany` / `ManyToOne`, with `OrderItem` as the owning side through `product_id`.
- `Product` to `CartItem` is `OneToMany` / `ManyToOne`, with `CartItem` as the owning side through `product_id`.
- `Product` to `Review` is `OneToMany` / `ManyToOne`, with `Review` as the owning side through `product_id`.
- `Product` to `Category` is modeled from `Category` as `ManyToOne` through `product_id`.
- `Product` embeds `Dimension`; `Dimension` is value data, not a separate entity relationship.
- Guest checkout is not allowed to submit product reviews. This keeps review legitimacy higher, reduces bot/random-review risk, and avoids mixing guest checkout flow with protected review routes. Review creation should be treated as registered-user behavior.

#### Cleanup Decisions

- Duplicate controller methods were removed.
- DTO constructor annotations were removed from DTOs without fields.

### Progress

#### Completed

- [x] Finalize `Order` associations with `OrderItem`
- [x] Review associations with `Product` and `User`
- [x] `Cart` holds `CartItem`
- [x] Map `Payment` to `Order` with `Order` as the owning side
- [x] Rework several relationships toward clearer `OneToMany` / `ManyToOne` mappings
- [x] Finalize `Review` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [x] Complete all required entity fields
- [x] Complete `User` fields
- [x] Complete `Profile` fields
- [x] Complete `Profile` missing fields
- [x] Complete `User` missing fields
- [x] Complete `RefreshToken` missing fields

### Notes

## [SC-2] Full-Stack Login Flow

- Status: Done
- Branch reviewed: `feature/full-stack-login-flow/SC-2`
- Estimated effort: 4 days
- Started: 2026-04-22
- Last updated: 2026-06-03

### Summary

This workstream built the first complete email/password authentication path across backend and frontend. The finished PR-2 flow covers registration, login, JWT access token issuing and validation, refresh-token cookie rotation, frontend API contracts, auth state, protected routing, and the first supporting tests/docs.

### Modules Completed

#### Backend Security Foundation

- Removed default `formLogin` direction and moved toward a custom frontend login flow.
- Added `SecurityConfig` with Spring Security filter chain, CORS, CSRF disabled for API flow, JWT resource server validation, and protected default routes.
- Added `AuthenticationManager` using `DaoAuthenticationProvider`, `UserDetailsService`, and BCrypt password hashing.
- Added `JwtProperties` for externalized access-token secret, access expiry, and refresh expiry configuration.
- Added `JwtEncoder` and `JwtDecoder` beans using Nimbus JWT infrastructure.

#### User Authentication Pipeline

- Added `LoginRequest`, `LoginResponse`, `SignUpRequest`, `SignUpResponse`, `AuthResponse`, and refresh-token DTOs.
- Added `JpaUserDetailsService` lookup by email or username.
- Added `SecurityUser` as the adapter between the persisted `User` entity and Spring Security `UserDetails`.
- Added `AuthService.register()` with duplicate-email handling, password hashing, user creation, and signup response.
- Added `AuthService.login()` using `AuthenticationManager.authenticate(...)` and returning a bearer access token.
- Added `AuthController` endpoints for register, login, refresh, logout, and authenticated demo verification.
- Added `GlobalExceptionHandler` handling duplicate registration failures with structured API errors.

#### JWT Access Token Flow

- Added `JwtTokenService` for access-token generation on login and refresh.
- Access tokens include core claims: subject, issued-at, expiry, and token id.
- Backend validates bearer access tokens through the configured JWT resource server.
- Frontend sends bearer access tokens when fetching authenticated user data.

#### Refresh Token Flow

- Added `RefreshToken` entity, repository, service, generator, and Flyway migration support.
- Refresh tokens are generated from 32 secure random bytes.
- Raw refresh tokens are URL-safe Base64 encoded for transport.
- Stored refresh tokens are SHA-256 hashed instead of storing the raw browser token.
- Login issues an initial refresh token in an HTTP-only cookie.
- Refresh endpoint reads the cookie, validates the stored token hash, rotates the refresh token, and returns a new access token.
- Refresh-token family id was added so replay/reuse handling can revoke a whole token family.
- Expired refresh tokens are marked expired and revoked before replacement credentials are issued.
- Logout revokes the presented refresh token on the backend.

#### Database And Migration Support

- Reworked Flyway setup for the base authentication-related entities and relationships.
- Added refresh-token persistence fields including token hash, expiry/revocation timestamps, user relationship, and family id.
- Adjusted user, guest user, order, and review fields needed by the authentication and identity model.

#### Frontend Foundation

- Added Vite, React, TypeScript, Tailwind setup, routing, and auth-related frontend structure.
- Added login, registration, home, dashboard, cart, market, and product route foundations.
- Added `frontend/src/auth/types.ts` request/response contracts for login, register, refresh, problem details, and auth result unions.
- Added `frontend/src/auth/api.ts` API client functions for login, register, refresh, and authenticated user data fetches.
- Added discriminated `kind` fields to simplify frontend success/error narrowing after HTTP responses.
- Added frontend handling for failed HTTP responses, network errors, loading states, success messages, and error messages.
- Added login and register page validation for basic input length and password confirmation behavior.
- Added successful login redirect to `/dashboard` and registration redirect back to `/login`.

#### Frontend Auth State And Routing

- Added `AuthProvider` as the in-memory authenticated session owner.
- Added auth context methods for login and logout state transitions.
- Added `PrivateRoute` to guard dashboard access based on the authenticated session.
- Kept the access-token session in React state instead of browser local storage for this stage.

#### Documentation And Verification

- Added and reorganized security, API, testing, and frontend workflow documentation.
- Added OpenAPI and testing planning documents for later agentic workflows.
- Added basic backend tests around auth, JWT, refresh token, and request validation behavior.
- Updated ADR documentation at the end of PR-2 to prepare the SC-3 security hardening branch.

### Completed Checklist

- [x] Backend login endpoint authenticates email/username plus password.
- [x] Backend registration endpoint creates accounts and hashes passwords.
- [x] Spring Security authenticates through `UserDetailsService` and `AuthenticationManager`.
- [x] JWT signing and validation infrastructure is wired.
- [x] Access token is returned on login.
- [x] Refresh token is issued as an HTTP-only cookie on login.
- [x] Refresh endpoint rotates refresh token and returns a new access token.
- [x] Refresh-token family id exists for replay/reuse revocation behavior.
- [x] Frontend auth API client, types, and result unions are defined.
- [x] Login and registration pages call backend endpoints.
- [x] Auth provider stores authenticated session in memory.
- [x] Private dashboard route redirects unauthenticated users to login.
- [x] Login redirects authenticated users to dashboard.
- [x] Basic validation, loading, success, and error states exist in login/register UI.
- [x] Foundational tests and security/API docs were added.

### Carried Forward To SC-3

- [x] Revoke or expire old refresh-token families when a new login creates a new session family.
- [ ] Verify refresh-token rotation from the dashboard/frontend runtime path.
- [x] Harden logout so the browser refresh cookie is cleared as well as backend token state.
- [x] Add role/authority correctness and backend route enforcement.
- [x] Decide final JWT subject and role-claim strategy.
- [x] Review production cookie settings such as `Secure`, `SameSite`, and environment-specific behavior.
## [SC-3] Security

- Status: In progress
- Current branch: `feature/security-oauth-roles/SC-3`
- Current module task: `SC-3.1` Google OAuth, roles, and authority hardening
- Last updated: 2026-06-07
- Why this is next: Google OAuth, JWT role claims, refresh token behavior, password reset, CAPTCHA, and optional 2FA all depend on a stable account identity and authorization model.

### SC-3 Google OAuth, Roles, And Authority

This workstream is currently building the authority and role foundation that Google OAuth will depend on. The branch is not a finished Google OAuth implementation yet.

#### Current Branch / PR Snapshot

- Registration creates an `Authority` row with `Role.USER`.
- `User` owns the `Authority` relationship through `app_user.authority_id`.
- Flyway migration adds `app_user.authority_id`, the foreign key to `authority.id`, and a uniqueness constraint.
- Flyway migration adds `guest_user.authority_id`, the foreign key to `authority.id`, and a uniqueness constraint.
- Flyway migration adds `address.phone_number` and removes the obsolete `authority.user_id` column from the older inverse authority mapping.
- Login authenticates through `AuthenticationManager` and reads the authenticated `SecurityUser` principal.
- Login response includes an `authority` string from the authenticated user's role.
- Frontend registration response type includes `authority`.
- `SecurityUser.getAuthorities()` emits exactly one enum-name authority, for example `ADMIN` or `USER`, using `SimpleGrantedAuthority`.
- `SecurityConfig` uses `hasAuthority(...)`, so route checks compare exact enum-name authority strings instead of the `ROLE_` prefix convention.
- Spring Security permits auth entry points and public shop/checkout route groups, reserves admin route groups for `ADMIN`, reserves profile/order/payment/address route groups for `USER`, and requires authentication for anything not matched earlier.
- Refresh token rotation exists on the backend and still needs frontend/dashboard verification.
- Google OAuth backend wiring was added for the Spring Security OAuth2 login flow: OAuth properties, OAuth identity repository, account-resolution service, success handler, failure handler, and security filter-chain OAuth handler registration.
- Google OAuth frontend handoff was added through an `/oauth/callback` route that calls the existing refresh endpoint with credentials included and then stores the normal app session shape.
- Refresh cookie creation/clearing was centralized into `AuthCookieService` so password login, refresh, logout, and OAuth success can share one cookie boundary.
- `OAuthAccountService` uses `provider + subject` as the external identity key, treats email as metadata, rejects unverified email, and rejects email-only auto-linking when a local account already exists.
- A circular-reference report was added in `CIRCLAR-REFERENCE.md` after diagnosing the Spring bean cycle between `SecurityConfig`, OAuth success handling, refresh-token service, JWT token service, and JWT infrastructure beans.
- The initial `JwtConfig` extraction was started to separate JWT infrastructure from web security configuration, but this must be completed before the backend compile/startup path is considered clean.

#### Immediate Formatting / Alignment Decisions

- [x] Keep authority ownership aligned as `User -> Authority`.
- [x] Create `Role.USER` authority during registration.
- [x] Return role/authority information in backend login DTO for frontend UX.
- [x] Add frontend authority type for registration response.
- [x] Replace the comma-separated `getAuthorities()` value with one role-derived Spring authority.
- [x] Use `hasAuthority(...)` with enum-name strings for the current route enforcement model.
- [x] Keep `Address` as a one-to-one relationship for small-shop scope.
- [x] Keep guest checkout orders as one-to-many from `GuestUser`.
- [x] Keep guest review submission out of the business flow.
- [x] Add `GuestUser -> Authority` as a one-to-one owned relationship.
- [x] Add `authority` to the frontend login response type so it matches the backend response.
- [x] Decide whether JWT `sub` should stay as username/email or move to immutable user id.
- [x] Add coarse role claim to JWT only after the stale-role tradeoff is accepted.
- [x] Decide the exact frontend guest-user model before treating unauthenticated visitors as `GUEST_USER`.
- [x] Add real Google OAuth entry points after the local role model became consistent enough for SC-3 integration.
- [x] Use the backend callback as the Google Cloud redirect URI: `http://localhost:8080/login/oauth2/code/google`.
- [x] Keep the frontend callback as backend-to-React handoff only: `http://localhost:5173/oauth/callback`.
- [ ] Finish moving `JwtEncoder` and `JwtDecoder` out of `SecurityConfig` into a real `JwtConfig` with the needed Spring configuration annotations.
- [ ] Remove the duplicate JWT bean methods and unused JWT imports from `SecurityConfig`.
- [ ] Re-run `cd backend && ./mvnw spring-boot:run` after fixing local datasource environment precedence and the JWT configuration split.
- [ ] Replace OAuth account-linking email checks that load a full `User` entity with existence-oriented repository queries.
- [ ] Review bidirectional `@OneToOne` mappings around `User`, `Authority`, `Address`, `Profile`, `PasswordCredential`, and `GuestUser` before SC-3 is treated as production-ready.

#### 2026-06-07 Work Log

What was completed today:

- Added the backend-owned Google OAuth flow shape: browser starts at `/oauth2/authorization/google`, Google returns to `/login/oauth2/code/google`, and Spring Security calls custom success/failure handlers.
- Added OAuth account resolution through `OAuthAccountService`, with stable identity lookup by provider plus OIDC subject.
- Added OAuth identity repository support for provider-subject lookup.
- Added OAuth success handling that creates the app refresh token, sets the HttpOnly refresh cookie, and redirects the browser to the React callback page.
- Added OAuth failure handling that clears partial security context and redirects to a generic frontend failure route.
- Added frontend OAuth callback recovery so React calls `/api/auth/refresh` and converges on the same app session model as password login.
- Documented the circular-reference failure and root cause in `CIRCLAR-REFERENCE.md`.
- Confirmed that Google Cloud Console should use `http://localhost:8080/login/oauth2/code/google` as the redirect URI, not the frontend origin.
- Identified that the massive Hibernate SQL during OAuth came from full `User` entity loading plus default-eager and bidirectional one-to-one mappings.
- Captured the Authority/User relationship nuance: `app_user.authority_id` is not inherently wrong, but unnecessary reverse Java mappings and eager one-to-one loading are risky.

Current technical blockers:

- Backend startup from the local `backend` directory can be blocked first by datasource environment precedence when `SPRING_DATASOURCE_URL` points to Docker host `postgres`.
- After bypassing the datasource/Flyway startup blocker for diagnostics, Spring exposes the circular bean dependency:

```text
securityConfig
-> OAuth2LoginSuccessHandler
-> refreshTokenService
-> jwtTokenService
-> securityConfig
```

- `JwtConfig` must be completed as a real Spring configuration class and the old JWT bean methods must be removed from `SecurityConfig`.
- The OAuth account-linking check should avoid loading a full `User` graph when only an email-existence decision is needed.

Next steps:

1. Complete the `JwtConfig` split: annotate it as configuration, register `JwtProperties`, move `JwtEncoder`/`JwtDecoder` there, and remove those beans from `SecurityConfig`.
2. Re-run backend compile and startup from `backend`; document whether the remaining blocker is only datasource configuration or an application-context issue.
3. Change the OAuth email collision check to an existence query so Hibernate does not load the full account graph.
4. Audit one-to-one mappings and remove reverse mappings that do not have a real service-layer navigation use case.
5. Decide whether `Authority` should remain a separate one-to-one table for learning/extension or whether a simpler `app_user.role` model would be more appropriate later.
6. Add focused tests for OAuth account resolution: existing identity, new verified Google account, unverified email rejection, missing subject rejection, and local-email linking-required rejection.
7. Verify the full browser OAuth flow manually with the Google Cloud redirect URI set to the backend callback.

#### Suggested Build Order

1. `SC-3` Google OAuth, roles, and authority hardening - DONE
2. `SC-3.1` password recovery and reset via email - not started. Reference [PASSWORD_RECOVERY.md](../PASSWORD_RECOVERY.md) - NOT SENDING EMAIL LINK TO RESET PASSWORD, ALSO FRONTEND IS NOT LOADING A NEW PAGE WHERE AFTER THE RESET LINK is clicked opens a new page
3. `SC-3.3` CAPTCHA - Reference [CAPTCHA.md](../CAPTCHA.md)
4. `SC-3.4` optional user-enabled 2FA - Reference [2FA.md](../2FA.md)
5. `SC-3.5` serve frontend interfaces for all the above - reference [SECURITY_FRONTEND_INTERFACES.md](../SECURITY_FRONTEND_INTERFACES.md) and [typescript-code-standards.md](../../../skills/typescript/typescript-code-standards.md)
### Branch Naming For Security Work

## [SC-4] Product

- Status: Not started
- Planned branch family: `feature/product/SC-4`
- Current dependency: finish or explicitly carry forward the SC-3 authority gates that affect admin-only product writes.
- Goal: finish the product/catalog foundation end to end, from database design through public browsing, admin management, frontend views, and documented API behavior.
- Scope decision: the old `Endpoints` chapter is renamed to `Product` because the remaining work is not only controller routes. Product work includes database shape, indexes, image storage, backend service rules, OpenAPI contracts, frontend route state, guest/user/admin rendering, and tests.

### Current Product Pipeline Snapshot

Backend and persistence state:

- `Product.id` is currently `BigInteger` with identity generation and maps to `NUMERIC(38, 0)` in the base migration.
- `ProductRepository` should use `JpaRepository<Product, BigInteger>` before any product lookup by id is implemented.
- `Product` has name, description, price, stock quantity, brand, weight, embedded dimensions, size, timestamps, reviews, order items, cart items, and an inventory link.
- `Category` currently maps to `product_category` and points back to `Product`, which makes category browsing weaker than a category-root catalog model.
- `Dimension` only stores width and height, so it does not yet support complete metric and imperial display requirements.
- Product images are required by the product UI and OpenAPI placeholder, but no `ProductImage` entity/table exists.
- `Inventory` exists but has no repository behavior or stock-change service boundary yet.
- Product DTO files exist but are empty.
- No product controller or product service exists yet.
- `SecurityConfig` now has initial public, admin, and registered-user route groups. Product read endpoints should stay public when they are implemented.
- `SecurityUser.getAuthorities()` now emits one enum-name authority, and admin route enforcement uses `hasAuthority("ADMIN")`.

Frontend state:

- `App.tsx` currently routes `/product` to a static `ProductPage`.
- `ProductPage` is static Tailwind markup and does not read route params or call an API.
- `ProductCard` is empty.
- `ProductPreview` links to `/product`.
- No product API client, product TypeScript DTOs, catalog provider/query state, filter state, search suggestions, image gallery, or admin product screens exist yet.

API/documentation state:

- `docs/api/openapi.yaml` already contains planned product/category routes, but product and category IDs are currently documented as UUID while the backend product id is numeric.
- OpenAPI product routes must not be marked implemented until matching controllers exist.

### Product Architecture Decisions To Finalize First

- Product ID contract: keep numeric `BigInteger`/`NUMERIC(38, 0)` for this project stage unless the database/entity model is deliberately migrated to UUID. The OpenAPI document must match the chosen backend ID type before endpoint work starts.
- Category model: prefer `category(id, name, slug, parent_id)` as a catalog root with `product.category_id` for the first production-grade browsing model. Use many-to-many only if a product truly belongs to multiple categories.
- Image storage: store image metadata in the database, not image bytes. Persist stable image URL or object-storage key, alt text, display position, primary-image flag, content type, width, height, and timestamps. Serve images from static storage, CDN, S3-compatible storage, or a controlled backend file endpoint; product list/detail DTOs should only expose safe public URLs or signed URLs when needed.
- Initial image loading: load only the primary image in product listing DTOs, then load the full ordered image gallery in product detail DTOs. Add width/height metadata so the frontend can reserve layout space and avoid cumulative layout shift.
- Dimensions: store canonical metric values in persistence, then compute imperial values in DTO mapping unless exact merchant-entered imperial values become a business requirement.
- Price: keep `BigDecimal` in backend and decimal/numeric in PostgreSQL. Never use floating point for price. Frontend should treat prices as display strings or minor-unit-safe values from the API.
- Soft delete: use `deletedAt` for product archive behavior. Public reads must filter archived products. Admin reads may include archived products behind explicit filters.
- Rating summary: do not sort by rating from raw lazy review collections. Add either aggregate query support or materialized summary fields when rating sort becomes required.
- Search: begin with indexed case-insensitive matching for name, brand, and category slug/name. Move to PostgreSQL full-text search with GIN indexes after the schema is stable.
- Authorization: public catalog reads are anonymous. Product create/update/archive is admin-only. Admin enforcement should use real `ROLE_ADMIN` authorities, not client-supplied role values.
- DTO boundary: controllers return DTOs only. Do not expose entity graphs or accept server-controlled fields like `createdAt`, `updatedAt`, `deletedAt`, rating summary, or inventory audit state from product write requests.

### PR-4 Product Model And Persistence Design Finish

- Status: Not started
- Planned branch: `feature/product-model/PR-4`
- Purpose: make the product database model safe, queryable, and aligned with the API contract before endpoint implementation.

Backend/database work:

- Fix or verify `ProductRepository` uses `JpaRepository<Product, BigInteger>` if numeric product IDs remain.
- Decide the final product ID type and update OpenAPI references before implementation continues.
- Create a Flyway migration for the product model adjustment instead of modifying old migrations after they are shared.
- Replace the current category-to-product browsing shape with a category-root model, or document why a many-to-many model is required.
- Add `ProductImage` persistence with `product_id`, storage key or public URL, alt text, position, primary flag, content type, width, height, created timestamp, and updated timestamp.
- Extend dimensions to canonical metric fields: `weight_grams`, `width_cm`, `height_cm`, and `depth_cm`. Compute ounces/inches in response DTOs unless exact stored imperial values are deliberately required.
- Add product-level `slug` if product detail URLs should be human-readable later; otherwise keep numeric ID route for this stage.
- Add `deleted_at` filtering strategy for public product queries.
- Add indexes for common read paths: category, brand, price, created date, deleted date, and lower-case search fields or generated search vector.
- Add database constraints for required product fields, non-negative price, non-negative stock, image position, one primary image per product when supported by the database, and unique category slug.
- Add seed/demo data only after the schema supports images, categories, stock, and prices.

Security and optimization requirements:

- Keep image uploads and image metadata changes behind admin-only service methods.
- Do not store raw uploaded file names as trusted paths. Generate storage keys server-side.
- Validate image content type and size at upload/storage boundary when upload work is added.
- Avoid N+1 product listing queries by designing list DTO queries around explicit joins, projections, entity graphs, or repository methods that fetch only card fields.
- Keep product detail loading separate from product list loading so list pages do not fetch full descriptions, all reviews, or full image galleries.

Completion criteria:

- Product/category/image/dimension persistence shape is documented and migrated.
- Product ID type is consistent across entity, repository, migration, and OpenAPI planning.
- Query indexes and constraints support catalog browsing without relying on application-only validation.
- Repository contract tests cover the product ID type and basic persistence shape.

### PR-5 Product API Contract And Public Endpoints

- Status: Not started
- Planned branch: `feature/product-public-api/PR-5`
- Purpose: expose stable public product reads after the model is correct.

Backend endpoint work:

- `GET /api/products` for paginated product listing.
- `GET /api/products/{productId}` for product detail.
- `GET /api/categories` for category navigation.
- `GET /api/categories/{categoryId}/products` only if it adds value beyond `GET /api/products?category=...`.
- `GET /api/products/suggestions?q={term}` for capped search suggestions.

Request rules:

- Support query params: `page`, `size`, `q`, `category`, `brand`, `minPrice`, `maxPrice`, and `sort`.
- Default to `page=0`, bounded `size`, and deterministic sort.
- Validate non-negative page and size, size maximum, valid price ranges, known sort values, and minimum search length.
- Prefer category slugs for public filters if slugs exist. Use numeric category IDs only where route identity is clearer.

Response rules:

- Product list returns card DTOs with id, name, brand, price, category label, primary image, stock state, rating summary when available, and pagination metadata.
- Product detail returns full description, ordered image gallery, dimensions, stock state, category, brand, price, and review summary when available.
- Suggestions return capped deterministic strings or typed suggestions for product, brand, and category.
- Errors use structured `ProblemDetail` for invalid filters, invalid sort, missing product, and missing category.

Security rules:

- Public product listing, detail, categories, and suggestions must be explicitly permitted in `SecurityConfig`.
- Public product reads must not require cookies, bearer tokens, or frontend auth state.
- Product read DTOs must never expose internal storage keys if the image access model requires public URLs or signed URLs.

OpenAPI work:

- Update product ID schema to the chosen backend ID type.
- Mark endpoints as planned until controllers exist, then mark implemented only when route behavior is verified.
- Add examples for list success, detail success, category list, suggestions, invalid filter, invalid sort, and product not found.

Completion criteria:

- Public product endpoints exist, validate inputs, return DTOs, and match OpenAPI.
- Backend tests cover success, invalid filters, not-found detail, category list, suggestions cap, and anonymous access.
- Public product reads are accessible without login while private user routes remain protected.

### PR-6 Product Admin Handling And Catalog Change Rules

- Status: Not started
- Planned branch: `feature/product-admin-handling/PR-6`
- Purpose: add product mutation behavior after public reads and security roles are stable.

Backend endpoint work:

- `POST /api/admin/products` for product creation.
- `PUT /api/admin/products/{productId}` or `PATCH /api/admin/products/{productId}` for product changes. Prefer `PATCH` if partial update semantics are intended.
- `DELETE /api/admin/products/{productId}` for archive/soft delete.
- Optional `POST /api/admin/products/{productId}/images` only when image upload is implemented directly through the backend.

Service rules:

- Product create/update runs in a transaction because product, category, inventory, dimensions, and images must stay consistent.
- Product archive sets `deletedAt` instead of hard-deleting rows that may be referenced by cart, order item, or review history.
- Product write requests cannot set server-controlled fields.
- Inventory changes should use a dedicated service boundary so stock changes can later support audit, checkout locking, and concurrency control.
- Image metadata updates should preserve one primary image and deterministic ordering.

Security rules:

- Require authenticated admin role for every admin product mutation.
- Fix `SecurityUser.getAuthorities()` to emit one real role-derived authority before using `hasRole` or `hasAuthority` on admin routes.
- Return `401` for unauthenticated mutation attempts and `403` for authenticated non-admin users.
- Never trust frontend authority fields for admin decisions.

Testing work:

- Admin create persists product, category relation, dimensions, inventory link, and images in one transaction.
- Admin update rejects invalid price, stock, category, and image metadata.
- Archive hides product from public reads while preserving historical references.
- Unauthorized and non-admin mutation requests return correct status codes.

Completion criteria:

- Admin product writes are transactional, role-protected, validated, and tested.
- Public read endpoints reflect created/updated/archived products correctly.
- OpenAPI admin routes match implementation and security scheme.

### PR-7 Product Frontend Data Layer And Guest Catalog Views

- Status: Not started
- Planned branch: `feature/product-guest-frontend/PR-7`
- Purpose: replace static product scaffolds with real public catalog browsing for anonymous visitors.

Frontend data work:

- Add `frontend/src/product/types.ts` for `ProductSummary`, `ProductDetail`, `ProductImage`, `ProductDimensions`, `Category`, `ProductListResponse`, `ProductSearchParams`, and product error unions.
- Add `frontend/src/product/api.ts` for `listProducts`, `getProduct`, `listCategories`, and `getSearchSuggestions`.
- Add route `/products` for listing and `/products/:productId` for detail.
- Keep filter, search, sort, page, and category state in URL search params so catalog links are shareable.
- Add loading, error, empty, and success states for list and detail pages.
- Use backend `ProblemDetail.detail` when request failures occur.

Guest views:

- Product list page renders product cards with primary image, name, brand, price, category, rating summary if available, and stock state.
- Product detail page renders image gallery, details, price, dimensions, brand, category, stock state, and add-to-cart scaffold.
- Search box debounces input and calls suggestions only after minimum length.
- Category navigation links to filtered product URLs.
- Product images use explicit dimensions, meaningful alt text, lazy loading for list cards, and eager loading only for the primary detail image.

Completion criteria:

- Anonymous users can browse products, filter, sort, search suggestions, and open product detail pages.
- Frontend build passes.
- Route behavior is manually verified against backend product endpoints.

### PR-8 Product Frontend For Registered Users

- Status: Not started
- Planned branch: `feature/product-user-frontend/PR-8`
- Purpose: add registered-user behavior on top of the same public catalog without duplicating the catalog data layer.

Frontend work:

- Reuse public product API calls for product reads.
- Show authenticated UI affordances only when auth context has a session.
- Connect add-to-cart behavior only after cart endpoint contracts are stable.
- Preserve guest browsing behavior when the user is not logged in.
- Avoid storing product data in auth state. Product state belongs to product route/data modules.

Security and UX rules:

- Public product reads stay anonymous even for logged-in users.
- User-only actions such as cart mutation or review creation must call protected endpoints with bearer access token only where required.
- Do not block product detail rendering while waiting for private user/cart state.

Completion criteria:

- Registered users see the same catalog plus authenticated-only actions where implemented.
- Guest users are not forced through login for product reads.
- Product route state remains separate from auth state.

### PR-9 Product Admin Frontend

- Status: Not started
- Planned branch: `feature/product-admin-frontend/PR-9`
- Purpose: provide admin product management screens after admin backend routes are complete.

Frontend work:

- Add admin product list with filters for active/archived products.
- Add product create/edit form with server-side validation error display.
- Add image metadata management and upload UI only if backend image upload exists; otherwise manage image URLs/storage keys through controlled admin fields.
- Add archive action instead of hard delete language in the UI.
- Protect admin routes using auth state and backend authorization. Frontend checks improve UX but are not security boundaries.

Security and UX rules:

- Admin screens should fail closed when user authority is absent or not admin.
- Backend `403` must be handled as an authorization failure, not as a generic network error.
- Do not expose admin forms to anonymous users through navigation.

Completion criteria:

- Admin can create, update, archive, and manage product image metadata through tested backend routes.
- Non-admin users cannot use admin product screens or backend admin product routes.
- Frontend build and lint pass or document unrelated carry-forward lint issues.

### PR-10 Product Search, Rating, And Performance Hardening

- Status: Not started
- Planned branch: `feature/product-performance/PR-10`
- Purpose: harden product browsing after the basic product flow works.

Backend work:

- Add full-text search support if simple matching is no longer enough.
- Add rating summary query or materialized rating fields for rating sort.
- Add repository tests for filter combinations and sort ordering.
- Review query plans for product listing and category filtering.
- Confirm public list queries avoid N+1 behavior for category, primary image, and rating summary.
- Add caching only after correctness and invalidation rules are clear.

Frontend work:

- Add pagination controls or load-more behavior.
- Keep image loading optimized with lazy list images and reserved layout dimensions.
- Avoid fetching product detail data for every card.
- Add empty states for no search/filter results.

Completion criteria:

- Product list remains stable under combined filters and larger seed data.
- Search and rating sort behavior are tested and documented.
- Performance-sensitive queries are reviewed before the project is considered complete.

### Product Workstream Completion Criteria

- Product database model supports categories, images, dimensions, inventory linkage, soft delete, and searchable fields.
- Product ID type is consistent across database, backend entities, repositories, DTOs, OpenAPI, and frontend types.
- Public product endpoints are anonymous, validated, documented, and tested.
- Admin product writes are role-protected, transactional, validated, documented, and tested.
- Guest users can browse list/detail pages without login.
- Registered users reuse the public catalog while gaining protected user actions only where endpoints exist.
- Admins can manage products without relying on frontend-only security.
- Image storage uses metadata in the database and bytes in external/static storage, with safe public URL exposure.
- Product list loading uses primary image summaries; product detail loading uses the full gallery.
- Frontend routes, API clients, types, and state flow match backend DTO contracts.
- OpenAPI statuses match real implementation state.
- Backend tests and frontend build checks pass or document unrelated carry-forward failures.
