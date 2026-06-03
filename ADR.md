# Architecture Decision Records

This file tracks important project decisions, the current status of larger tasks, and the reasoning behind them.

## [SC-1] Database Design And Entity Relationships

- Status: Done
- Estimated effort: 7 days
- Actual effort: 14 days
- Started: 2026-04-13
- Last updated: 2026-06-03

### Summary

This workstream covers the core backend data model for the e-commerce platform. The current entity model defines account identity, guest identity, catalog, cart, order, payment, review, inventory, and refresh-token relationships before larger service logic is built on top.

### Decisions Finalized

#### Account And Identity

- `User` maps to `app_user` and is the registered account root.
- `GuestUser` maps to `guest_user` and is modeled separately from registered `User`.
- `User` to `Profile` is `OneToOne`, with `User` as the owning side through `profile_id`.
- `User` to `Address` is `OneToOne`, with `User` as the owning side through `address_id`.
- `User` to `Authority` is `OneToOne`, with `User` as the owning side through `authority_id`.
- `Authority` is the inverse side of the user-authority relationship through `mappedBy = "authority"`.
- `User` to `RefreshToken` is `OneToMany` / `ManyToOne`, with `RefreshToken` as the owning side through `user_id`.

#### Orders, Cart, And Payment

- `User` to `Order` is `OneToMany` / `ManyToOne`, with `Order` as the owning side through `user_id`.
- `GuestUser` to `Order` is `OneToMany` / `ManyToOne`, with `Order` as the owning side through `guest_user_id`.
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
- `Review` can belong to either a registered `User` through `user_id` or a `GuestUser` through `guest_user_id`.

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

- [ ] Revoke or expire old refresh-token families when a new login creates a new session family.
- [ ] Verify refresh-token rotation from the dashboard/frontend runtime path.
- [ ] Harden logout so the browser refresh cookie is cleared as well as backend token state.
- [ ] Add role/authority correctness and backend route enforcement.
- [ ] Decide final JWT subject and role-claim strategy.
- [ ] Review production cookie settings such as `Secure`, `SameSite`, and environment-specific behavior.
## [SC-3] Security

- Status: In progress
- Current branch: `feature/security-oauth-roles/SC-3`
- Current module task: `SC-3.1` Google OAuth, roles, and authority hardening
- Why this is next: Google OAuth, JWT role claims, refresh token behavior, password reset, CAPTCHA, and optional 2FA all depend on a stable account identity and authorization model.

### SC-3.1 Google OAuth, Roles, And Authority

This workstream is currently building the authority and role foundation that Google OAuth will depend on. The branch is not a finished Google OAuth implementation yet.

#### Current Branch / PR Snapshot

- Registration creates an `Authority` row with `Role.USER`.
- `User` owns the `Authority` relationship through `app_user.authority_id`.
- Flyway migration adds `app_user.authority_id`, the foreign key to `authority.id`, and a uniqueness constraint.
- Login authenticates through `AuthenticationManager` and reads the authenticated `SecurityUser` principal.
- Login response includes an `authority` string from the authenticated user's role.
- Frontend registration response type includes `authority`.
- Spring Security currently permits login, register, and refresh routes; all other routes require authentication.
- Refresh token rotation exists on the backend and still needs frontend/dashboard verification.

#### Immediate Formatting / Alignment Decisions

- [x] Keep authority ownership aligned as `User -> Authority`.
- [x] Create `Role.USER` authority during registration.
- [x] Return role/authority information in backend login DTO for frontend UX.
- [x] Add frontend authority type for registration response.
- [ ] Add `authority` to the frontend login response type so it matches the backend response.
- [ ] Replace the current comma-separated `getAuthorities()` value with one role-derived Spring authority.
- [ ] Decide whether `SecurityConfig` should enforce role-specific routes now or only require authentication until admin/user screens exist.
- [ ] Decide whether JWT `sub` should stay as username/email or move to immutable user id.
- [ ] Add coarse role claim to JWT only after the stale-role tradeoff is accepted.
- [ ] Decide the exact frontend guest-user model before treating unauthenticated visitors as `GUEST_USER`.
- [ ] Add real Google OAuth entry points only after the local role model is consistent.

#### Suggested Build Order

1. `SC-3.1` Google OAuth, roles, and authority hardening - ongoing
2. `SC-3.2` token revocation dashboard verification - not started
3. `SC-3.3` password recovery and reset via email - not started
4. `SC-3.4` CAPTCHA - not started
5. `SC-3.5` optional user-enabled 2FA - not started

### Branch Naming For Security Work

## [SC-4] Endpoints

- Status: Not started
- Planned branch: `feature/catalog-endpoints/SC-4`
- Current dependency: finish or explicitly carry forward the SC-3 security gates that affect endpoint behavior.
- Goal: expose the remaining backend API surface required by the foundation project, starting with product catalog browsing, product detail, category browsing, faceted search, search suggestions, and admin-only product management.

### Requirements Gap Driving SC-4

SC-4 exists because the database/entity model and static frontend pages exist, but the project does not yet expose product/catalog endpoints.

Current implemented API surface:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `PUT /api/auth/logout`
- `GET /api/demo`

Current missing API surface for project 1:

- Product listing endpoint.
- Product detail endpoint.
- Category browsing endpoint.
- Search suggestions endpoint.
- Faceted search filters for price, brand, category, and rating.
- Sorting by relevance, price, rating, and newest.
- Admin product create/update/delete endpoints.
- Standardized error responses for product/category not found, invalid filters, invalid sort, and admin authorization failures.

Current code risks that must shape the endpoint work:

- `ProductRepository` currently uses `JpaRepository<Product, jakarta.persistence.Id>` instead of the product ID type. Fix this before any product endpoint relies on repository lookup by id.
- `Product.id` is `BigInteger`, while the current OpenAPI product placeholder uses UUID. Decide one contract before implementing `GET /api/products/{productId}`.
- `Category` is modeled as rows in `product_category` pointing to `Product`, which makes category browsing awkward because category is not the owning aggregate root.
- `Product` has no image model even though requirements require images.
- `Dimension` currently has only width and height and no metric/imperial split.
- Product average rating is not materialized; sorting by rating will need either an aggregate query over `Review` or a stored summary.
- Product frontend is a static route and has no catalog API client yet.

### Backend Modules

#### Product Catalog API

Target files to create or modify:

- `backend/src/main/java/backend/controller/ProductController.java`
- `backend/src/main/java/backend/service/ProductService.java`
- `backend/src/main/java/backend/repository/ProductRepository.java`
- `backend/src/main/java/backend/dto/product/ProductListResponse.java`
- `backend/src/main/java/backend/dto/product/ProductSearchRequest.java`
- `backend/src/main/java/backend/dto/product/ProductDetailResponse.java`
- `backend/src/main/java/backend/dto/product/ProductCreateRequest.java`
- `backend/src/main/java/backend/dto/product/ProductUpdateRequest.java`

Crude implementation details:

- `GET /api/products`
- Accept query params: `page`, `size`, `q`, `category`, `brand`, `minPrice`, `maxPrice`, `sort`.
- Default `page=0`, `size=20`, `sort=relevance`.
- Validate `size` max, non-negative price range, and known sort values.
- Use Spring Data `Pageable` and `Sort` where simple.
- Use a repository query or Specification-style query for optional filters.
- Return `ProductListResponse` with `items`, `page`, `size`, `totalItems`, `totalPages`, and available filter metadata if feasible.

Crude service logic:

1. Normalize query params.
2. Reject invalid ranges early.
3. Build filter criteria.
4. Query product repository.
5. Map `Product` entities to DTOs.
6. Return page metadata and product cards.

#### Product Detail API

Target endpoint:

- `GET /api/products/{productId}`

Crude implementation details:

- Convert path id to the chosen product id type.
- Fetch product by id.
- Return `404 ProblemDetail` when missing.
- Include category, brand, price, stock status, images, metric/imperial dimensions, and rating summary once those fields exist.
- Keep internal entity relationships out of the response body. Return DTOs only.

#### Category API

Target endpoints:

- `GET /api/categories`
- `GET /api/categories/{categoryId}/products`

Crude implementation details:

- Decide whether category is a separate catalog root or just a product tag.
- If category browsing is required, prefer a category-root model where `Product` points to `Category`, not the current inverse-only category-to-product shape.
- Return categories in a flat list first. Add parent/child hierarchy only if the UI needs it.

#### Search Suggestions API

Target endpoint:

- `GET /api/products/suggestions?q={term}`

Crude implementation details:

- Require a minimum query length such as 2 characters.
- Return a short deterministic list of product names, brands, and category labels.
- Limit results, for example 8 to 10 suggestions.
- Start with case-insensitive matching against product name, brand, and category.
- Later upgrade to PostgreSQL full-text search when the schema is stable.

#### Admin Product Management API

Target endpoints:

- `POST /api/products`
- `PUT /api/products/{productId}`
- `DELETE /api/products/{productId}`

Crude implementation details:

- Require bearer JWT.
- Require `ROLE_ADMIN` after SC-3 authority work is corrected.
- Validate required product fields server-side.
- Treat deletion as soft delete through `deletedAt` unless the business decision is hard delete.
- Product create/update should not accept arbitrary trusted server fields like `createdAt`, `updatedAt`, or `deletedAt` from the client.

### Security Decisions Needed In SC-4

- Public read endpoints: product listing, product detail, categories, suggestions.
- Admin-only write endpoints: product create/update/delete.
- Standard user endpoints remain protected where they affect private user data.
- Add `403 Forbidden` handling for authenticated non-admin users.
- Add JWT role claim only if SC-3 finalizes how roles are represented.
- Ensure `SecurityUser.getAuthorities()` returns a real role authority before using `hasRole` or `hasAuthority`.

### Frontend Modules

Target files to create or modify:

- `frontend/src/product/api.ts`
- `frontend/src/product/types.ts`
- `frontend/src/pages/product/ProductPage.tsx`
- `frontend/src/pages/product/ProductListPage.tsx`
- `frontend/src/pages/product/components/ProductCard.tsx`
- `frontend/src/pages/product/components/ProductFilters.tsx`
- `frontend/src/pages/product/components/ProductSortSelect.tsx`
- `frontend/src/pages/product/components/SearchSuggestions.tsx`
- `frontend/src/app/App.tsx`

Crude implementation details:

- Add route `/products` for catalog listing.
- Change `/product` to `/products/:productId` for product details.
- Keep the existing static product page as a fallback design scaffold until backend data exists.
- Product API client should call `GET /api/products` with query params.
- Store filter and sort state in URL search params, not hidden component-only state, so users can share catalog URLs.
- Product card should render name, price, brand, primary image, category label, rating summary, and stock state when available.
- Search suggestions should debounce user input and call the suggestions endpoint.

### API Documentation Work

Target file:

- `docs/api/openapi.yaml`

Crude implementation details:

- Update product ID schema to match the chosen backend ID type.
- Mark endpoints as `implemented` only after controller routes exist.
- Keep planned cart/checkout/order endpoints as `planned`.
- Add examples for product list, product detail, category list, invalid filter, and not-found product.

### Testing Work For SC-4

Backend tests:

- Product controller list success.
- Product controller invalid filter returns `400`.
- Product detail missing id returns `404`.
- Category list success.
- Search suggestions return capped results.
- Admin product write rejects unauthenticated users with `401`.
- Admin product write rejects non-admin users with `403`.
- Repository contract test for product ID type should pass before product endpoint work is treated as complete.

Frontend checks:

- `npm run build`
- `npm run lint`
- Manual catalog route check with URL filters.
- Manual product detail route check.

### SC-4 Completion Criteria

- Product read endpoints exist and are documented.
- Product frontend routes consume backend data.
- Product filtering, sorting, and suggestions work at a basic level.
- Admin product write endpoints are either implemented with role enforcement or explicitly deferred.
- OpenAPI implementation statuses match actual controller routes.
- Backend tests compile and product endpoint tests pass.

## [SC-5] Storing Into Database And Frontend-Backend Flow

- Status: Not started
- Planned branch: `feature/catalog-persistence-flow/SC-5`
- Current dependency: SC-4 endpoint contract and SC-3 role/authority hardening.
- Goal: make product catalog data real, persistent, reviewable, searchable, and visible through the frontend instead of relying on static page scaffolds.

### Requirements Gap Driving SC-5

SC-5 exists because the entity model is present but the data shape does not yet satisfy all product-catalog requirements, and the frontend does not yet load catalog state from the backend.

Current database/product gaps:

- Product images are required but no `ProductImage` table or field exists.
- Product dimensions require metric and imperial units, but `Dimension` only has width and height.
- Product category browsing is required, but category ownership is currently awkward for browsing.
- Product search must be demonstrable, but there are no search indexes or search repository methods yet.
- Product rating sorting is required, but rating aggregation is not implemented.
- Product repository generic type is wrong.
- Inventory repository is an empty interface.
- No seed data exists for catalog demos.
- No product controller/service writes product records yet.

Current frontend/backend flow gaps:

- `ProductPage` is static.
- `ProductCard` is empty.
- No product API client exists.
- No product TypeScript DTOs exist.
- No provider or route-level state exists for product list filters, pagination, loading, and errors.
- No frontend rendering exists for categories, search suggestions, images, rating, or stock state.

### Database Module

Target files:

- `backend/src/main/resources/db/migration/V4__catalog_product_model.sql`
- `backend/src/main/java/backend/entity/Product.java`
- `backend/src/main/java/backend/entity/Category.java`
- `backend/src/main/java/backend/entity/Dimension.java`
- `backend/src/main/java/backend/entity/ProductImage.java`
- `backend/src/main/java/backend/entity/Inventory.java`
- `backend/src/main/java/backend/repository/ProductRepository.java`
- `backend/src/main/java/backend/repository/CategoryRepository.java`
- `backend/src/main/java/backend/repository/ProductImageRepository.java`
- `backend/src/main/java/backend/repository/InventoryRepository.java`

Crude implementation details:

- Fix `ProductRepository` to use the real product id type.
- Decide product id type before migration changes. Current entity uses `BigInteger`; OpenAPI currently says UUID.
- Add a product image model:
  - `id`
  - `product_id`
  - `url` or storage key
  - `alt_text`
  - `position`
  - `is_primary`
- Add product dimensions that cover both metric and imperial requirements:
  - `weight_grams`
  - `weight_ounces`
  - `width_cm`
  - `height_cm`
  - `depth_cm`
  - `width_inches`
  - `height_inches`
  - `depth_inches`
- Decide whether imperial values are stored or computed. If computed, document the conversion boundary and keep only metric columns in persistence.
- Rework category relation for browsing:
  - preferred shape: `category(id, name, slug, parent_id)` and `product.category_id`.
  - alternative shape: many-to-many product categories if products can belong to multiple categories.
- Add indexes for:
  - `product.name`
  - `product.brand`
  - `product.price`
  - `product.category_id`
  - full-text search vector or lower-case text search fields when ready.
- Add soft-delete filtering strategy for `deletedAt`.
- Add seed data for review/demo:
  - at least 8 to 12 products.
  - multiple brands.
  - multiple categories.
  - mixed prices.
  - images or image URLs.
  - enough reviews to demonstrate rating sorting.

### Backend Persistence Flow

Target service flow:

1. Admin creates or updates product data through DTO.
2. Service validates business rules beyond annotation checks.
3. Service persists category/inventory/image relationships in one transaction.
4. Public read endpoint loads product DTOs with required display fields.
5. Product list queries support filters and sorting.
6. Product detail query returns all fields needed for detail page rendering.

Transaction boundaries:

- Product create should be transactional because product, images, dimensions, category, and inventory must stay consistent.
- Product update should be transactional because stale partial product updates would break catalog display.
- Inventory changes should be transactional when stock quantity is modified.

### Frontend-Backend Flow Module

Target files:

- `frontend/src/product/api.ts`
- `frontend/src/product/types.ts`
- `frontend/src/product/query.ts`
- `frontend/src/pages/product/ProductListPage.tsx`
- `frontend/src/pages/product/ProductPage.tsx`
- `frontend/src/pages/product/components/ProductCard.tsx`
- `frontend/src/pages/product/components/ProductFilters.tsx`
- `frontend/src/pages/product/components/ProductGrid.tsx`
- `frontend/src/pages/product/components/ProductImageGallery.tsx`
- `frontend/src/pages/product/components/ProductSearchBox.tsx`
- `frontend/src/pages/product/components/ProductSortSelect.tsx`

Crude implementation details:

- `product/api.ts` functions:
  - `listProducts(params)`
  - `getProduct(productId)`
  - `listCategories()`
  - `getSearchSuggestions(q)`
- `product/types.ts` types:
  - `ProductSummary`
  - `ProductDetail`
  - `Category`
  - `ProductListResponse`
  - `ProductSearchParams`
  - `ProductImage`
  - `ProductDimensions`
- Use route params for product detail.
- Use URL search params for list filters and sorting.
- Track loading, error, empty, and success states.
- Keep auth credentials only where needed. Public product reads should not require bearer tokens.
- Show backend `ProblemDetail.detail` when product requests fail.

### Module Flow From Browser To Database

Product listing flow:

1. User opens `/products`.
2. React reads URL search params.
3. Product API client calls `GET /api/products`.
4. Product controller validates query params.
5. Product service builds filter criteria.
6. Product repository queries PostgreSQL.
7. Service maps entities to DTOs.
8. Frontend renders cards, pagination, filters, and sort state.

Product detail flow:

1. User opens `/products/{productId}`.
2. React API client calls `GET /api/products/{productId}`.
3. Controller parses id.
4. Service fetches product with category/images/dimensions.
5. Missing product returns `404 ProblemDetail`.
6. Frontend renders image gallery, core details, price, stock, brand, category, dimensions, and add-to-cart scaffold.

Search suggestion flow:

1. User types at least 2 characters.
2. Frontend debounces input.
3. API client calls `/api/products/suggestions?q=...`.
4. Backend returns capped product/category/brand suggestions.
5. Frontend displays suggestions and links to filtered `/products` routes.

### Testing Work For SC-5

Backend tests:

- Flyway migration applies against PostgreSQL-compatible test database.
- Product can be persisted with category, inventory, dimensions, and images.
- Product list query filters by category, brand, and price.
- Product list query sorts by price and rating.
- Product search query returns expected matches.
- Product detail loads required related data.
- Missing product returns `404 ProblemDetail`.
- Admin product creation persists product plus images in one transaction.

Frontend checks:

- `npm run build`
- `npm run lint`
- Product list manually loads real backend data.
- Filtering updates URL and backend query.
- Sorting updates URL and backend query.
- Product detail route loads real backend data.
- Empty state and error state render correctly.

### SC-5 Completion Criteria

- Database model satisfies required product fields or documents a deliberate computed-field decision.
- Seed/demo catalog data exists.
- Product listing and detail pages render backend data.
- Search, filter, sort, and category browsing are demonstrable.
- Product persistence tests pass.
- OpenAPI product schemas match the backend DTOs and ID types.
- Frontend build passes and lint failures are either fixed or documented as unrelated carry-forward issues.
