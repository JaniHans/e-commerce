# i-love-shopping (3/3) — Design and branch plan

Design deliverable of `feature/design/SC-13.0`. Turns every testing point in
[i-love-shopping-3-plan.md](i-love-shopping-3-plan.md) into ticket-style branches with implementation
steps, not just restated requirements. Structural reference: [i-love-shopping-2-plan.md](i-love-shopping-2-plan.md).

### IMPORTANT

- Load the skills for [skills/java/java-spring-boot.md](skills/java/java-spring-boot.md), [skills/java/java.md](skills/java/java.md) and [skills/typescript/typescript-code-standards.md](skills/typescript/typescript-code-standards.md).
- Adhere to security principles found in [skills/security/security.md](skills/security/security.md).
- Each feature is developed on the branch named in its chapter title.
- No hardcoded property values. New properties go to `.env.example` plus a `@ConfigurationProperties` class.
- Commit and push to the target branch only after tests pass and the whole project builds.
- Update `.env.example`, `frontend/.env.local.example`, and the README explanation for every new value.
- Update `docker-compose.yml` and the Dockerfiles so a clean `docker compose up --build` still works.
- Payments and card details stay PCI DSS compliant. No PAN, CVC, or expiry ever reaches this codebase.
- Update [docs/api/openapi.yaml](docs/api/openapi.yaml) whenever an endpoint is added or changed.
- Ask permission before changing `SecurityConfig` or the database domain model. Tickets that need it
carry a **PERMISSION GATE** block.
- **BUILD GATE (every branch):** A branch is not done if the application does not compile or start.
Green WHAT checkboxes do not override this.
  1. Backend: from `backend/`, run `./mvnw -DskipTests compile test-compile` (Windows: `.\mvnw.cmd`).
    Fix every compiler error, including unresolved imports (for example Spring Security matchers
     removed in a new major) and types that no longer exist on the classpath. Then start the Spring
     context from **this** tree (`./mvnw spring-boot:run` or `docker compose up --build`) and confirm
     it reaches Started / healthy. A compile that succeeds while a bean is missing at runtime
     (`No qualifying bean of type ...`) is not done.
  2. Frontend: from `frontend/`, run `npm run lint` and `npm run build`. Fix every lint error and
    TypeScript error. Do not ship a branch that the linter or `tsc` rejects.
- **Each time a branch is done:** mark its WHAT items `[x]` done, `[?]` needs verification, `[]` not done.



### Ticket template

Every branch below uses the same blocks so it can be picked up directly:


| Block                    | Purpose                                                                                               |
| ------------------------ | ----------------------------------------------------------------------------------------------------- |
| WHAT                     | Checklist items, each traceable to a testing point                                                    |
| HOW                      | Numbered implementation steps split by backend / frontend / config                                    |
| TECHNICAL CONSIDERATIONS | Data model, migration number, API shape, performance, PII boundaries                                  |
| TESTING                  | Test classes to add and what each asserts, per [skills/testing/testing.md](skills/testing/testing.md) |
| PERMISSION GATE          | Only on branches touching `SecurityConfig` or the domain model                                        |
| BUILD GATE               | Backend compile + Spring context start; frontend lint + build. Mandatory on every branch.             |
| REGRESSION GUARD         | Already-working flows that must stay green                                                            |
| DONE WHEN                | Exit criteria for the branch                                                                          |


---



## Baseline at SC-13.0

Measured against the current `feature/design/SC-13.0` tree, not against older documentation.

### Backend


| Area                  | State                   | Evidence                                                                                                                                                                    |
| --------------------- | ----------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Reviews               | PARTIAL — create only   | [Review.java](backend/src/main/java/backend/entity/Review.java), [ReviewService.java](backend/src/main/java/backend/service/review/ReviewService.java), `POST /api/reviews` |
| Rating aggregate      | DONE                    | `Product.ratingAvg` / `ratingCount`, updated by `ReviewService.updateProductRatingAggregate()`                                                                              |
| Helpful votes         | MISSING                 | No column, no endpoint                                                                                                                                                      |
| Review moderation     | MISSING                 | No admin review controller                                                                                                                                                  |
| Admin products        | DONE — CRUD + bulk JSON | [AdminProductController.java](backend/src/main/java/backend/controller/AdminProductController.java)                                                                         |
| Admin categories      | PARTIAL — create only   | [AdminCategoryController.java](backend/src/main/java/backend/controller/AdminCategoryController.java)                                                                       |
| Admin orders + refund | DONE                    | [AdminOrderController.java](backend/src/main/java/backend/controller/AdminOrderController.java)                                                                             |
| Admin users / roles   | MISSING                 | [UserService.java](backend/src/main/java/backend/service/UserService.java) is an empty stub                                                                                 |
| Delivery options      | MISSING as data         | Hardcoded in `CheckoutService.shippingMethods()` + [CheckoutProperties.java](backend/src/main/java/backend/config/CheckoutProperties.java)                                  |
| 2FA                   | OPTIONAL per user       | [AuthService](backend/src/main/java/backend/service/AuthService.java) login gate; no admin enforcement                                                                      |
| Rate limiting         | PARTIAL                 | `TwoFactorVerifyRateLimiter` only; no platform token bucket                                                                                                                 |
| TLS                   | MISSING                 | Nginx listens on 5173 HTTP only ([frontend/nginx.conf](frontend/nginx.conf)); backend is plaintext `server.port=8080`. No edge HTTPS listener, no cert mount.               |
| Encryption at rest    | PARTIAL                 | `Address`, `Profile`, `GuestUser`, `OrderCustomerDetails`, `OrderShippingAddress`, `Payment.providerReference`, 2FA secret                                                  |
| Roles                 | DONE                    | `Role.ADMIN / USER / GUEST_USER`, [Authority.java](backend/src/main/java/backend/entity/Authority.java)                                                                     |


Passwords stay BCrypt, refresh and reset tokens stay SHA-256. `app_user.email` uses AES-GCM and a
keyed HMAC blind-index for normalized equality lookup.

### Frontend


| Page / feature           | State                           | Evidence                                                                                                                   |
| ------------------------ | ------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| Home                     | PARTIAL — static                | [HomePage.tsx](frontend/src/pages/home/HomePage.tsx), static `ProductPreview`                                              |
| PLP                      | PARTIAL — no grid/list toggle   | [ProductCatalogPage.tsx](frontend/src/pages/product/ProductCatalogPage.tsx) with facets, sort, pagination                  |
| PDP                      | PARTIAL — aggregate rating only | [ProductDetailPage.tsx](frontend/src/pages/product/ProductDetailPage.tsx), no review list, no related products             |
| Cart                     | DONE                            | [CartPage.tsx](frontend/src/pages/cart/CartPage.tsx) with recommendations                                                  |
| Checkout                 | DONE                            | [CheckoutPage.tsx](frontend/src/pages/checkout/CheckoutPage.tsx)                                                           |
| Order confirmation       | PARTIAL — no estimated delivery | [CheckoutConfirmationPage.tsx](frontend/src/pages/checkout/CheckoutConfirmationPage.tsx)                                   |
| Account                  | PARTIAL — single address        | [ProfilePage.tsx](frontend/src/pages/account/ProfilePage.tsx), [OrdersPage.tsx](frontend/src/pages/account/OrdersPage.tsx) |
| Search results           | PARTIAL — reuses `/product?q=`  | [NavBar.tsx](frontend/src/components/NavBar.tsx)                                                                           |
| Admin console            | PARTIAL — products + orders     | [AdminPage.tsx](frontend/src/pages/admin/AdminPage.tsx), users and moderation are "Soon" placeholders                      |
| Contact / About / 404    | MISSING                         | [About.tsx](frontend/src/components/About.tsx) is an empty stub, not routed                                                |
| Quick cart preview       | MISSING                         | NavBar has a badge and link only                                                                                           |
| Quick search suggestions | MISSING                         | NavBar form navigates, no typeahead                                                                                        |
| SEO                      | MISSING                         | `index.html` still has `<title>frontend</title>`                                                                           |
| Frontend tests           | MISSING                         | No Vitest, no Playwright                                                                                                   |
| Load tests               | MISSING                         | No k6, Gatling, or JMeter                                                                                                  |




### Infrastructure

`docker-compose.yml` runs postgres, rabbitmq, mailpit, backend on 8080, and an nginx frontend on 5173
([frontend/nginx.conf](frontend/nginx.conf)). No HTTPS listener yet. SC-18.0 adds TLS at this nginx
edge and leaves Spring HTTP on the Compose network; a later real host reuses that topology with a
public certificate.

---



## Branch map

One major number per theme. A sub-number is used only when a theme is too large for one reviewable PR.


| Branch                               | Theme                                                                             | Depends on       |
| ------------------------------------ | --------------------------------------------------------------------------------- | ---------------- |
| `feature/design/SC-13.0`             | This design document                                                              | —                |
| `feature/reviews-ratings/SC-14.0`    | Review read API, purchase check, helpful votes, sorting                           | SC-13.0          |
| `feature/admin-core/SC-15.0`         | Admin users and roles, moderation API, delivery options, category CRUD, admin 2FA | SC-14.0          |
| `feature/admin-console/SC-15.1`      | Admin UI for the SC-15.0 endpoints                                                | SC-15.0          |
| `feature/storefront-pages/SC-16.0`   | Home, PLP view toggle, PDP reviews and related, search results, delivery estimate | SC-14.0          |
| `feature/global-ui/SC-16.1`          | Cart preview, quick search, contact, about, 404                                   | SC-16.0          |
| `feature/media-responsive/SC-17.0`   | Multi-size product images, 320/768/1024/1440 viewports                            | SC-16.1          |
| `feature/security-hardening/SC-18.0` | Nginx-edge TLS (self-signed demo), token bucket, encryption audit                 | SC-15.0          |
| `feature/seo-accessibility/SC-19.0`  | Titles, meta, heading hierarchy, alt text, 200% zoom                              | SC-17.0          |
| `feature/test-suite/SC-20.0`         | Unit, API, user flow, and security automation                                     | SC-18.0, SC-19.0 |
| `feature/load-performance/SC-21.0`   | Load scenarios and bottleneck report                                              | SC-20.0          |
| `feature/docs-release/SC-22.0`       | README, ERD, Docker verification, final quality pass                              | SC-21.0          |


```mermaid
flowchart LR
    SC13[SC-13.0 design] --> SC14[SC-14.0 reviews]
    SC14 --> SC15[SC-15.0 admin core]
    SC15 --> SC151[SC-15.1 admin console]
    SC14 --> SC16[SC-16.0 storefront]
    SC16 --> SC161[SC-16.1 global UI]
    SC161 --> SC17[SC-17.0 media]
    SC15 --> SC18[SC-18.0 security]
    SC17 --> SC19[SC-19.0 seo a11y]
    SC18 --> SC20[SC-20.0 tests]
    SC19 --> SC20
    SC20 --> SC21[SC-21.0 load]
    SC21 --> SC22[SC-22.0 docs]
```





## Migration reservations

Latest applied migration is `V26__profile_address_id_sequence.sql`. Numbers are reserved up front so
parallel branches do not collide. A branch that needs an extra migration takes the next free number
and updates this table in the same PR.


| Version | File                                       | Branch  |
| ------- | ------------------------------------------ | ------- |
| V27     | `V27__review_helpful_votes.sql`            | SC-14.0 |
| V28     | `V28__review_moderation_status.sql`        | SC-15.0 |
| V29     | `V29__delivery_option.sql`                 | SC-15.0 |
| V30     | `V30__product_image_variant.sql`           | SC-17.0 |
| V31     | `V31__category_deleted_at.sql`             | SC-15.0 |
| V32     | `V32__order_estimated_delivery_window.sql` | SC-15.1 |




## Tooling decisions

Assumptions made while drafting this design. Change them here before the affected branch starts.


| Concern             | Choice                                   | Reason                                                            |
| ------------------- | ---------------------------------------- | ----------------------------------------------------------------- |
| Backend tests       | JUnit 5 + Testcontainers (unchanged)     | Already the project standard                                      |
| Frontend unit tests | Vitest + Testing Library                 | Project already builds on Vite, no second toolchain               |
| User flow tests     | Playwright                               | Registration and Stripe checkout cannot be driven through MockMvc |
| Load tests          | k6                                       | Containerised, scripts in JavaScript, no JVM warm-up skew         |
| Image processing    | Thumbnailator or imgscalr in the backend | Avoids adding a native dependency to the container                |




## Cross-branch invariants

Every branch must leave these true. They are the standing definition of "does not break what already works".

1. Guest and signed-in cart flows both survive: add, update, remove, merge on login.
2. Checkout places a pending order, holds stock, and confirms through Stripe with card-only
  `payment_method_types` on both sides.
3. Stripe webhooks stay signature-verified and idempotent.
4. Order status transitions and refunds keep publishing to RabbitMQ.
5. Encrypted columns stay readable: no migration rewrites a `v1:` ciphertext column in place.
6. `docker compose up --build` from a clean clone still reaches a healthy backend and a served frontend.
7. Access tokens stay in memory only; refresh rotation stays single-use.
8. Every branch is walked through as a real user against the running stack before it counts as done.
  A green test suite is necessary but not sufficient: tests assert what the author expected, while
   the manual pass is what catches a flow that is technically correct and still unusable.
9. The backend compiles and the Spring context starts; the frontend lints and builds. Missing beans,
  unresolved imports, compiler errors, and lint errors mean the branch is not done, even if the
   WHAT items look complete. Verify against the code on that branch, not an older Docker image.



### Manual verification requires `CAPTCHA_ENABLED=false`

Local `.env` sets `CAPTCHA_ENABLED=false`. With the default `true`, `POST /api/auth/register` and
`/api/auth/login` demand a Google reCAPTCHA token that no script or manual local run can produce, so
registration is unreachable and every authenticated flow is untestable end to end. Turning it off
locally is what makes the user-level pass in invariant 8 possible.

This is a local-only setting. `CAPTCHA_ENABLED=true` stays the deployed default, and
[SC-18.0](#featuresecurity-hardeningsc-180) still owns hardening the real thing.

---



## feature/design/SC-13.0

Planning branch. Produces this document and nothing else.

### WHAT

- [x] Design a plan document driven by the testing points in [i-love-shopping-3-plan.md](i-love-shopping-3-plan.md)
- [x] Derive a branch structure incrementing from SC-13.0, one theme per major number
- [x] Use [i-love-shopping-2-plan.md](i-love-shopping-2-plan.md) as the structural reference, with explicit steps rather than restated requirements
- [x] Record how each branch avoids breaking previously working functionality



### HOW

1. Inventory the current backend and frontend against the project 3 testing points, recording
  DONE / PARTIAL / MISSING with file paths.
2. Group the testing points into themes that map to reviewable PRs.
3. Reserve Flyway version numbers so branches do not collide.
4. Write the cross-branch invariants that every later branch must preserve.
5. Mark permission gates for the branches that touch `SecurityConfig` or the domain model.



### TECHNICAL CONSIDERATIONS

- Numbering continues from the real branch history, which ends at SC-12.0. The SC-13.0 / SC-14.0
entries in the project 2 plan were a typo and were never cut as branches.
- Themes are ordered so that data-producing branches land before the UI that consumes them:
reviews before PDP review display, admin endpoints before the admin console.



### DONE WHEN

- [i-love-shopping-3-design.md](i-love-shopping-3-design.md) exists and covers every testing point exactly once.
- **BUILD GATE:** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are green. Fix every failure before calling the branch done.

---



## feature/reviews-ratings/SC-14.0

Turns review creation into a full review system: reading, purchase verification, and helpfulness ranking.

### WHAT

- [x] Star rating system with the average calculated from all reviews
- [x] Review system allows users to submit text reviews for purchased products
- [x] Review sorting orders reviews by helpfulness votes



### HOW

Backend:

1. Add `helpful_count` to `review` and create a `review_helpful_vote` table in `V27__review_helpful_votes.sql`
  with a unique constraint on `(review_id, voter_user_id)` so one account votes once.
2. Add `ReviewHelpfulVote` entity and repository next to [Review.java](backend/src/main/java/backend/entity/Review.java).
3. Extend [ReviewService.java](backend/src/main/java/backend/service/review/ReviewService.java) with a purchase
  check: the reviewer must own a `customer_order` in a paid or delivered status containing that product.
   Reject otherwise with a `ProblemDetail` carrying `code=REVIEW_NOT_PURCHASED`.
4. Add `GET /api/products/{productId}/reviews` to [ReviewController.java](backend/src/main/java/backend/controller/ReviewController.java)
  with `sort=helpful|newest|rating` and page parameters. Default sort is `helpful`.
5. Add `POST /api/reviews/{reviewId}/helpful` and `DELETE /api/reviews/{reviewId}/helpful` for authenticated users.
  Update `helpful_count` in the same transaction as the vote row.
6. Keep the existing rating aggregate write path. Do not recompute `ratingAvg` on read.

Frontend:

1. Extend [review/api.ts](frontend/src/review/api.ts) with `listReviews`, `voteHelpful`, and `removeHelpfulVote`.
2. Add review types to `frontend/src/review/types.ts` mirroring the response DTOs.

Config:

1. Document the review page size in `.env.example` and a `ReviewProperties` class rather than a literal.



### TECHNICAL CONSIDERATIONS

- Migration V27. Backfill `helpful_count` to `0`, not null, so sorting never sees nulls.
- `helpful_count` is a denormalised counter. It is authoritative for sorting; `review_helpful_vote`
is authoritative for "did I already vote". Rebuilding the counter from the vote table must stay possible.
- Guest reviews stay out of scope. `Review.guestUser` remains unused until a purchase can be tied to a guest identity.
- Index `review(product_id, helpful_count DESC)` so the default sort does not table-scan a hot path.
- Review text is user content, not PII. It stays unencrypted, but it is escaped on render and length-capped on input.



### TESTING


| Class                      | Asserts                                                                                                                   |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------------- |
| `ReviewServiceTest`        | Purchase check passes for a paid order, rejects a non-buyer, rejects a duplicate review, aggregate recalculated on create |
| `ReviewHelpfulServiceTest` | One vote per user, second vote is idempotent, unvote decrements, counter never goes negative                              |
| `ReviewControllerTest`     | `GET` sort orders, page bounds, `POST` requires JWT, 403 for non-buyer, validation 400                                    |
| `ReviewRepositoryTest`     | `@DataJpaTest` with Testcontainers: helpful-sort ordering and the unique vote constraint                                  |




### PERMISSION GATE

New tables and a new column on `review`. Confirm the domain change before writing V27.

### REGRESSION GUARD

`POST /api/reviews` keeps its request and response shape. Authorization deliberately tightens: the
purchase check adds a `403 REVIEW_NOT_PURCHASED` path that did not exist before. To keep the PLP
usable rather than merely failing, `GET /api/reviews/eligibility` was added so
[ProductCard.tsx](frontend/src/pages/product/components/ProductCard.tsx) disables the star control
with a reason instead of surfacing the rejection after the click.

`Product.ratingAvg` and `ratingCount` keep feeding the card and the PLP sort by rating.
`SecurityConfig` is unchanged: reads live under the already-public `GET /api/products/**` prefix and
writes fall under `anyRequest().authenticated()`.

### DONE WHEN

Backend tests pass, `openapi.yaml` documents the new endpoints, the frontend builds, and
`docker compose up --build` still starts clean.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

Then, per cross-branch invariant 8, the flow is walked as a real user against the running stack with
`CAPTCHA_ENABLED=false`:

1. Register and sign in; the catalog stars are disabled with "Only verified buyers can rate this
  product" because eligibility returns `NOT_PURCHASED`.
2. Submitting a rating anyway is rejected with `403` and `code=REVIEW_NOT_PURCHASED`.
3. After an order for that product reaches `paid`, eligibility flips to `ELIGIBLE`, the stars unlock,
  and the rating is accepted.
4. Rating the same product again is refused as a duplicate and eligibility reports
  `ALREADY_REVIEWED`.
5. The public review list shows the review with the author display name and no email, votes on it
  are idempotent, unvoting decrements, and `sort=helpful|newest|rating` each reorder as documented.

---



## feature/admin-core/SC-15.0

Completes the admin API surface and makes 2FA mandatory for admins. Backend only; the console
that consumes it is SC-15.1.

### WHAT

- [x] The system enforces 2FA for all admin accounts
- [x] The product management system allows CRUD operations for products with all required fields

- [?] Admins can add, edit, delete, update and manage products, categories, orders and refunds

- [x] Admins can manage delivery options and order status updates
- [x] Admins can view all users and assign roles

- [] 2FA UI ceremony set up in the frontend under security routing account/security

- [x] Platform supports bulk upload of products via JSON/CSV files



### HOW

Admin 2FA enforcement:

1. Add `app.security.admin-2fa-required` to `SecurityProperties` and `.env.example`, defaulting to `true`.
2. In [AuthService.java](backend/src/main/java/backend/service/AuthService.java), when the authenticated
  principal holds `ADMIN` and has no enabled `TwoFactorCredential`, issue an enrolment-scoped result
   instead of a full token pair.
3. Mirror the same branch in `OAuth2LoginSuccessHandler` so Google sign-in cannot bypass it.
4. Add a filter or method-level check so `/api/admin/**` rejects a token whose `ADMIN` holder has not
  completed enrolment, returning `code=ADMIN_2FA_REQUIRED`.
5. Keep `/api/account/2fa/**` reachable during that state so the admin can actually enrol.

Users and roles:

1. Replace the [UserService.java](backend/src/main/java/backend/service/UserService.java) stub with
  `AdminUserQueryService` and `AdminUserCommandService`.
2. Add `AdminUserController` with `GET /api/admin/users` (paged, filter by role and status),
  `GET /api/admin/users/{userId}`, and `PATCH /api/admin/users/{userId}` for role assignment.
3. Role changes write through [Authority.java](backend/src/main/java/backend/entity/Authority.java) and
  revoke the target's refresh tokens so the old role cannot survive in a live session.
4. Guard against privilege lockout: refuse to remove the last remaining `ADMIN`.
5. Never return decrypted PII in the list response. Detail responses return what the admin needs to
  support the account, and the reason is logged.

Review moderation:

1. Add `moderation_status` to `review` in `V28__review_moderation_status.sql` with values
  `pending`, `approved`, `rejected`, defaulting to `approved` so existing rows stay visible.
2. Add `AdminReviewController` with `GET /api/admin/reviews` and `PATCH /api/admin/reviews/{reviewId}`.
3. Filter the public read path from SC-14.0 to `approved` only, and exclude non-approved reviews
  from the rating aggregate.

Delivery options:

1. Create `delivery_option` in `V29__delivery_option.sql`: code, label, amount, estimated days min/max, active flag.
2. Seed it from the current `standard` and `express` values in [CheckoutProperties.java](backend/src/main/java/backend/config/CheckoutProperties.java).
3. Change `CheckoutService.shippingMethods()` to read active rows from the table, keeping the response DTO unchanged.
4. Add `AdminDeliveryOptionController` with list, create, update, and deactivate. Deactivate rather than
  delete, so historical orders keep resolving their shipping method.

Categories and bulk upload:

1. Extend [AdminCategoryController.java](backend/src/main/java/backend/controller/AdminCategoryController.java)
  with `PATCH` and `DELETE`. Delete is a soft delete and is refused while products still reference the category.
2. Confirm the required product fields are all writable through
  [AdminProductController.java](backend/src/main/java/backend/controller/AdminProductController.java):
    name, description, price, stock, category, brand, image, and metric plus imperial weight and dimensions.
3. Keep CSV parsing on the client ([csvProductParser.ts](frontend/src/product/csvProductParser.ts)) and
  JSON on the wire. Harden `POST /api/admin/products/bulk` with a row cap, per-row validation, and a
    partial-success response that names the failing row index.



### TECHNICAL CONSIDERATIONS

- Migrations V28 and V29 land in this branch in that order.
- Making delivery options a table changes where checkout reads shipping from. The DTO stays identical
so [CheckoutPage.tsx](frontend/src/pages/checkout/CheckoutPage.tsx) needs no change in this branch.
- Order status transitions already exist in [AdminOrderCommandService.java](backend/src/main/java/backend/service/order/AdminOrderCommandService.java).
This branch does not rewrite them; it only exposes delivery options alongside them.
- Role assignment is a privilege escalation path. Every change is logged with actor, target, old role,
and new role, following [skills/security/security.md](skills/security/security.md).
- Bulk upload is an amplification vector: cap rows, cap payload size, and keep it behind `ADMIN`.



### TESTING


| Class                            | Asserts                                                                                                      |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| `AdminTwoFactorEnforcementTest`  | Admin without 2FA gets no token pair, admin with 2FA logs in normally, `USER` unaffected, OAuth path matches |
| `AdminUserQueryServiceTest`      | Paging, role filter, no PII leakage in list projections                                                      |
| `AdminUserCommandServiceTest`    | Role change writes authority and revokes refresh tokens, last-admin removal refused                          |
| `AdminUserControllerTest`        | `ADMIN` only, 403 for `USER`, 401 anonymous, validation 400                                                  |
| `AdminReviewControllerTest`      | Moderation transitions, non-approved reviews hidden from the public read path                                |
| `AdminDeliveryOptionServiceTest` | Create, update, deactivate, and that deactivation keeps historical orders resolvable                         |
| `CheckoutServiceTest`            | Extended: shipping methods now sourced from the table, same response shape                                   |
| `AdminProductBulkTest`           | Row cap enforced, partial success reports the failing index                                                  |




### PERMISSION GATE

Two changes need sign-off before implementation:

1. `SecurityConfig` and the login flow change for admin 2FA enforcement.
2. Domain model changes: `review.moderation_status` and the new `delivery_option` table.



### REGRESSION GUARD

Existing admin product and order endpoints keep their contracts and their current tests
(`AdminOrderControllerTest`, `AdminOrderCommandServiceTest`, `AdminOrderQueryServiceTest`).
Checkout keeps returning `standard` and `express` with the same codes and amounts after the seed.
Non-admin login is untouched.

### DONE WHEN

All new endpoints are in `openapi.yaml`, admin 2FA is documented in the README with the enrolment
walkthrough, `.env.example` carries the new flag, and the full backend suite is green.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/admin-console/SC-15.1

The admin UI for everything SC-15.0 exposed. Split out because SC-15.0 is already a large PR.

### WHAT

- [] Admin page provides CRUD functionality for products, order management, user management, review moderation, and bulk uploads



### HOW

1. Replace the "Soon" placeholders in [AdminPage.tsx](frontend/src/pages/admin/AdminPage.tsx) with real
  navigation to the sections below.
2. Add `frontend/src/admin/users/api.ts` and `types.ts`, then `AdminUsersPage` with a paged table,
  role filter, and a role-change control that asks for confirmation before escalating to `ADMIN`.
3. Add `frontend/src/admin/reviews/api.ts` and `AdminReviewModerationPage` with a pending queue and
  approve / reject actions.
4. Add `AdminDeliveryOptionsPage` for the delivery option CRUD.
5. Move bulk upload out of [AdminProductListPage.tsx](frontend/src/pages/admin/products/AdminProductListPage.tsx)
  into a dedicated panel that shows a per-row result table after upload, including failed row indexes.
6. Register the new routes in [App.tsx](frontend/src/app/App.tsx) behind the existing `ADMIN` route guard.
7. Add an admin 2FA enrolment banner that appears when the backend answers `ADMIN_2FA_REQUIRED`, linking
  to [TwoFactorSetupPage.tsx](frontend/src/pages/TwoFactorSetupPage.tsx).



### TECHNICAL CONSIDERATIONS

- Reuse the error and loading conventions already in [AdminOrdersPage.tsx](frontend/src/pages/admin/orders/AdminOrdersPage.tsx)
so the console stays visually consistent.
- Role changes and review rejections are destructive. Both need an explicit confirmation step.
- Tables must stay usable at 768px, which is the narrowest realistic admin viewport. This is checked
again in SC-17.0.



### TESTING


| Class                                | Asserts                                                                              |
| ------------------------------------ | ------------------------------------------------------------------------------------ |
| `AdminUsersPage.test.tsx`            | Renders the paged table, role filter calls the API, escalation confirmation required |
| `AdminReviewModerationPage.test.tsx` | Pending queue renders, approve and reject call the right endpoints                   |
| `adminUsersApi.test.ts`              | Request shape and error mapping                                                      |


Vitest arrives in SC-20.0. If this branch lands first, these tests move to SC-20.0 and the WHAT item
is marked `[?]` until they exist.

### REGRESSION GUARD

Existing admin product and order pages keep working, including CSV upload and the ship / deliver /
refund actions on [AdminOrderDetailPage.tsx](frontend/src/pages/admin/orders/AdminOrderDetailPage.tsx).

### DONE WHEN

Every SC-15.0 endpoint has a UI, the frontend builds, and an admin can complete a full moderation and
role-assignment pass without touching a REST client.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/storefront-pages/SC-16.0

Finishes the customer-facing pages that already exist in some form.

### WHAT

- [x] Home page showcases featured products and collections
- [x] Product listing page includes product details, ratings, filters, grid/list views, search, and sorting options
- [x] Product detail page shows complete product information, images, reviews, CTA and related/recommended products
- [x] Shopping cart page lists items with thumbnails, prices, quantities, allows updates/removals, displays total excluding shipping, and provides clear CTA
- [x] Checkout page contains guest/signed-in user order summary, address input, shipping, and payment selection
- [x] Order confirmation page displays order summary, estimated delivery and reference number
- [x] Search results page includes filtering, sorting, result count and pagination

Frontend Vitest coverage for PDP reviews and search stays `[?]` until SC-20.0.

### HOW

Home:

1. Add `GET /api/products/featured` returning a small curated set, ordered by rating then sales, with a
  configurable size property.
2. Replace the static `ProductPreview` block in [HomePage.tsx](frontend/src/pages/home/HomePage.tsx) with
  a live featured grid plus a collections strip built from the existing category endpoint.
3. Keep the hero and the existing calls to action; this is a content swap, not a redesign.

PLP:

1. Add a grid / list view toggle to [ProductCatalogPage.tsx](frontend/src/pages/product/ProductCatalogPage.tsx).
  Persist the choice in `localStorage` so it survives navigation.
2. Give [ProductCard.tsx](frontend/src/pages/product/components/ProductCard.tsx) a list variant that shows
  the description excerpt alongside the image instead of beneath it.

PDP:

1. Render the review list from the SC-14.0 endpoint on [ProductDetailPage.tsx](frontend/src/pages/product/ProductDetailPage.tsx),
  defaulting to helpfulness order with a sort control and a helpful-vote button per review.
2. Move the review submission form from the PLP card onto the PDP, where the buyer actually reads the product.
3. Add a related products strip. Reuse the recommendation logic already built for the cart in
  [CartRecommendationService.java](backend/src/main/java/backend/service/cart/CartRecommendationService.java),
   exposed as `GET /api/products/{productId}/related`.
4. Confirm the PDP shows every required field including brand and both metric and imperial weight and dimensions.

Order confirmation:

1. Return an estimated delivery window on the order response, derived from the `delivery_option`
  rows added in SC-15.0 rather than a hardcoded number of days.
2. Render the window and a clearly labelled order reference on
  [CheckoutConfirmationPage.tsx](frontend/src/pages/checkout/CheckoutConfirmationPage.tsx).
3. Fix the refresh path so the page rehydrates from `orderId` in the query string when navigation
  state is absent.

Search:

1. Add a dedicated `/search` route that reuses the catalog components with search-first defaults:
  the query visible, a result count above the grid, and relevance as the initial sort.
2. Point the [NavBar.tsx](frontend/src/components/NavBar.tsx) desktop and mobile forms at `/search`.
  The mobile form currently has no submit handler; wire it.



### TECHNICAL CONSIDERATIONS

- No new migration. The estimated delivery window is derived from `delivery_option`, which is why this
branch depends on SC-15.0 landing first for the data, and on SC-14.0 for the review read API.
- Featured and related products are read-hot endpoints. Both are cacheable and are candidates for the
first optimisation pass if SC-21.0 flags them.
- The related-products query must not N+1. Fetch in one query with a join fetch, as
[OrderRepositoryImpl.java](backend/src/main/java/backend/repository/OrderRepositoryImpl.java) already does for admin lists.
- Reusing catalog components for `/search` avoids two divergent filter implementations.



### TESTING


| Class                        | Asserts                                                                          |
| ---------------------------- | -------------------------------------------------------------------------------- |
| `FeaturedProductServiceTest` | Ordering, size cap, excludes soft-deleted and out-of-stock products              |
| `RelatedProductServiceTest`  | Same-category preference, excludes the product itself, deterministic ordering    |
| `ProductControllerTest`      | Extended: featured and related endpoints, paging bounds, 404 for unknown product |
| `CheckoutOrderMapperTest`    | Estimated delivery window derived from the delivery option, not hardcoded        |
| `ProductDetailPage.test.tsx` | Review list renders, sort control switches order, helpful vote calls the API     |
| `SearchResultsPage.test.tsx` | Result count, filter and sort interaction, empty-result state                    |

Frontend component tests wait for Vitest in SC-20.0 (`[?]` until then). Backend tests in this branch are required.




### REGRESSION GUARD

Cart and checkout keep their current behaviour end to end, including guest cookies, stock holds, and
card-only Stripe confirmation. PLP filters, facets, sorting, and pagination keep working in grid view.
The existing `/product?q=` links keep resolving after the `/search` route is added.

### DONE WHEN

Every page in the WHAT list satisfies its wording, `openapi.yaml` covers the new read endpoints, and
the frontend builds with no new lint errors.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/global-ui/SC-16.1

The always-available UI and the pages that do not exist yet at all.

### WHAT

- [x] Contact/Support page includes a functioning contact form, next to the cart on the left
- [x] About page includes company information, mission, team and links to social media, next to the product, goes down of the bottom of the page to footer
- [x] Error page (404) includes a catch-all error message
- ++[] Quick cart preview (pop-up/drop-down or similar) is implemented++
- [x] Quick search with dynamic suggestions is implemented
- [x] Trending products limit to 5
- [x] Add a carousel with two different photos that i add into the chat



### HOW

Contact:

1. Add `POST /api/contact` accepting name, email, subject, and message, all validated server side.
2. Send through the existing SMTP path used by
  [SmtpOrderConfirmationEmailService.java](backend/src/main/java/backend/service/orderemail/SmtpOrderConfirmationEmailService.java),
   with the destination address as a configured property, not a literal.
3. Protect the endpoint with reCAPTCHA, reusing the registration integration, and mark it for a strict
  token bucket in SC-18.0.
4. Add `ContactPage` with the form, inline field errors, and a success state that does not clear the
  page so the sender can see what was sent.

About and 404:

1. Replace the empty [About.tsx](frontend/src/components/About.tsx) stub with a real page: company
  information, mission, team, and social links, and route it at `/about`.
2. Add `NotFoundPage` and register `path="*"` in [App.tsx](frontend/src/app/App.tsx), which currently has
  no catch-all. Include a search box and links back to the catalog rather than a dead end.
3. Replace the placeholder contact text in [Footer.tsx](frontend/src/components/Footer.tsx) with links to
  the new pages.

Quick cart preview:

1. Turn the NavBar cart badge into a dropdown showing the current lines, thumbnails, subtotal, and two
  calls to action: view cart and checkout.
2. Feed it from the existing cart state and the [cartEvents.ts](frontend/src/cart/cartEvents.ts) refresh
  signal so it stays in sync after an add-to-cart from the PLP.
3. Open on click, not hover, so it is reachable by keyboard and usable on touch.

Quick search:

1. Add `GET /api/products/suggestions?q=` returning a short list of product name matches plus matching
  category names, capped and case-insensitive.
2. Add a debounced typeahead to the NavBar search, with arrow-key navigation, `Enter` to go to the
  highlighted suggestion, and `Escape` to dismiss.
3. Submitting without a selection falls through to the `/search` page from SC-16.0.

Home carousel:

1. Bundle the two lifestyle photographs as hashed Vite assets and list them in
  [homeCarouselSlides.ts](frontend/src/pages/home/homeCarouselSlides.ts).
2. Render [HomeCarousel.tsx](frontend/src/pages/home/HomeCarousel.tsx) in place of the home copy
  (`Naturalmente amati`, heading, and body). Keep Shop candles and Market schedule under the slides.
3. Follow the WAI-ARIA carousel pattern: previous/next, indicators, pause, keyboard arrows, and no
  autoplay when `prefers-reduced-motion` is set. Keep one `sr-only` `<h1>` on the page.



### TECHNICAL CONSIDERATIONS

- The contact endpoint is an unauthenticated email trigger, which makes it the most abusable surface
added in project 3. CAPTCHA plus rate limiting is mandatory, not optional.
- Suggestions run on every keystroke. Debounce at the client, cap the result size, and back the query
with an index. This endpoint is a named target in the SC-21.0 load scenarios.
- The dropdown and typeahead are both ARIA-sensitive. Use `aria-expanded` and `role="listbox"` from the
start rather than retrofitting in SC-19.0.
- Never render user-submitted contact content back into HTML without escaping.



### TESTING


| Class                          | Asserts                                                                 |
| ------------------------------ | ----------------------------------------------------------------------- |
| `ContactServiceTest`           | Validation, email dispatched once, CAPTCHA failure rejected             |
| `ContactControllerTest`        | 400 for malformed input, 202 on success, no email on validation failure |
| `ProductSuggestionServiceTest` | Case-insensitive match, result cap, empty query returns empty           |
| `QuickCartPreview.test.tsx`    | Opens on click, reflects cart events, keyboard dismissible              |
| `QuickSearch.test.tsx`         | Debounce, arrow navigation, Enter selects, Escape closes                |




### PERMISSION GATE

None. No `SecurityConfig` rule beyond a public route entry, and no schema change. Flag the public
route entry in the PR description.

### REGRESSION GUARD

The NavBar keeps its existing cart badge count and search navigation. Adding `path="*"` must not
shadow any of the existing 24 routes; verify each still resolves.

### DONE WHEN

All five items render and function, the contact form delivers to Mailpit in the Docker stack, and no
existing route regressed.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/media-responsive/SC-17.0

Multi-size images and a verified responsive pass across the four required viewports.

### WHAT

- [] Product images are stored and served in multiple sizes to support different views (thumbnails, full-size)
- [] Platform maintains functionality across 320px, 768px, 1024px, and 1440px viewports



### HOW

Image variants:

1. Create `product_image_variant` in `V30__product_image_variant.sql`: product id, variant name, object
  key, width, height, and a unique constraint on `(product_id, variant)`.
2. Define three variants as configuration, not literals: `thumb` for cart and preview, `card` for the
  PLP grid, `full` for the PDP.
3. On admin product write, derive variants from the uploaded original with Thumbnailator, preserving
  aspect ratio, and store each under its own object key.
4. Backfill existing rows: register the current single image
  ([V16__product_single_image.sql](backend/src/main/resources/db/migration/V16__product_single_image.sql))
   as the `full` variant and generate the smaller two.
5. Extend the product read DTOs so `imageUrl` keeps its current meaning and a new `imageVariants` map
  is added alongside it. Do not repurpose the existing field.
6. Render `srcset` and `sizes` in [ProductImage.tsx](frontend/src/pages/product/components/ProductImage.tsx)
  so the browser picks the variant. Keep the existing placeholder path for products without an image.

Responsive pass:

1. Walk every route at 320, 768, 1024, and 1440 and fix what breaks. Known risks: the admin tables from
  SC-15.1, the checkout two-column grid, and the new quick-search dropdown.
2. Give admin tables a horizontal scroll container with a visible affordance rather than letting them
  overflow the viewport.
3. Verify the quick cart dropdown does not exceed the viewport at 320px.



### TECHNICAL CONSIDERATIONS

- Migration V30.
- Variant generation happens on write, not on read. A read-time resize would put image processing on
the hot catalog path and would show up immediately in SC-21.0.
- Store variants as separate objects rather than resizing in the browser, so the 320px client actually
downloads less data. That is the point of the requirement.
- Generation must not block the admin request beyond an acceptable timeout. If it does, move it behind
the existing RabbitMQ infrastructure rather than growing the request.
- Keep the existing placeholder behaviour so a product without an image never renders a broken element.



### TESTING


| Class                               | Asserts                                                                                         |
| ----------------------------------- | ----------------------------------------------------------------------------------------------- |
| `ProductImageVariantServiceTest`    | Three variants generated, aspect ratio preserved, idempotent regeneration                       |
| `ProductImageVariantRepositoryTest` | `@DataJpaTest` with Testcontainers: unique constraint per product and variant                   |
| `ProductControllerTest`             | Extended: variant map present in detail and summary responses, `imageUrl` unchanged             |
| `ProductImage.test.tsx`             | `srcset` rendered, placeholder path unchanged when no image exists                              |
| Playwright viewport suite           | Home, PLP, PDP, cart, checkout, and admin render without horizontal overflow at all four widths |




### PERMISSION GATE

New `product_image_variant` table. Confirm the domain change before writing V30.

### REGRESSION GUARD

Products with only the legacy single image keep rendering everywhere after the backfill. Admin product
create and edit keep working, including CSV bulk upload, which supplies no images.

### DONE WHEN

All four viewports are clean, variants are served, and the backfill has been verified against a
database that already contains products.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/security-hardening/SC-18.0

TLS at the Compose nginx edge (self-signed for the local demo, swappable for a later deploy),
platform-wide rate limiting, and a documented encryption audit.

The testing point is "self-signed TLS certificate is configured". That is proven on
`docker compose up`, not by putting a PKCS12 on Tomcat. Local demo and a later public host share
one topology: the browser talks HTTPS to nginx; Spring stays HTTP on the private network and is
HTTPS-aware through env and forwarded headers. Only the certificate and the hostname values change.

### WHAT

- [x] Self-signed TLS certificate is configured
- [x] All sensitive data stored in the database is encrypted at rest
- [x] Encryption verified for user credentials, PII, shipping addresses, order details, and session tokens
- [x] Token bucket rate limiting is implemented
- [x] Student can explain CIA principles



### HOW

TLS:

1. Treat TLS as an edge concern. Terminate it on the frontend nginx in Compose. Spring keeps
  `server.port=8080` HTTP on the Compose network. Do **not** add `server.ssl.*` for this testing
  point: a keystore on Tomcat is a second terminator that a later reverse proxy or load balancer
  would have to undo, and it would break the existing in-container `curl http://localhost:8080/actuator/health`
  check. Official split: [Spring Boot SSL](https://docs.spring.io/spring-boot/reference/howto/webserver.html#howto.webserver.configure-ssl)
  when the app **is** the edge; [nginx HTTPS](https://nginx.org/en/docs/http/configuring_https_servers.html)
  when nginx is the edge. This stack already has nginx in front of the UI.
2. Generate a self-signed PEM pair for `localhost` (`openssl req -x509` or equivalent), keep it out
  of git, and mount it into the frontend container from a Compose volume. Document the generation
  command in the README in the same style as the reCAPTCHA and Google OAuth sections. Do not `COPY`
  the cert into the frontend image. A later deploy reuses the same `ssl_certificate` /
  `ssl_certificate_key` paths with a publicly trusted pair (Let's Encrypt or the platform load
  balancer) per [OWASP Transport Layer Protection](https://cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Protection_Cheat_Sheet.html);
  the application image does not change.
3. Add a `443` listener to [frontend/nginx.conf](frontend/nginx.conf), publish it as `443:443` so
  the demo URL is `https://localhost`, and redirect remaining HTTP listeners (`80` and, if still
  published, `5173`) to HTTPS. Proxy `/api/`, `/oauth2/`, and `/login/oauth2/` to
  `http://backend:8080` so the browser has one HTTPS origin. Keep host port `8080` published for
  Stripe CLI webhook forwarding (`stripe listen --forward-to localhost:8080/...`); that port is not
  the storefront entry point.
4. Drive every HTTPS-aware URL from env, never hardcode `https://localhost`. Compose demo values go
  in `.env.example`: `VITE_API_URL=https://localhost/api`, `APP_CORS_ALLOWED_ORIGINS=https://localhost`,
  OAuth success / failure / 2FA redirects on `https://localhost`, Google Cloud redirect URI
  `https://localhost/login/oauth2/code/google`, Stripe `return_url` origin `https://localhost`. A
  later host sets the public hostname in the same keys. Bind
  `server.forward-headers-strategy=framework` so Spring honours `X-Forwarded-Proto` from nginx
  ([Spring forwarded headers](https://docs.spring.io/spring-boot/reference/web/servlet.html#web.servlet.embedded-container)).
5. Mark refresh, cart, and guest-order cookies `Secure` from the existing env flags
  (`CART_GUEST_COOKIE_SECURE`, `CHECKOUT_GUEST_ORDER_COOKIE_SECURE`, plus the same pattern for the
  refresh cookie in [AuthCookieService.java](backend/src/main/java/backend/service/AuthCookieService.java)
  — it currently hardcodes `setSecure(false)`). On the Compose HTTPS path those flags are `true`.
  Host-dev (`npm run dev` + `spring-boot:run` on HTTP) may keep them `false`; that path is not the
  testing-point demonstration. Changing CORS, cookie flags, and the Stripe return origin together
  is mandatory: one without the others silently breaks checkout.

Token bucket:

1. Add Bucket4j and a `RateLimitProperties` class with per-bucket capacity and refill settings. No literals.
2. Add a filter that applies buckets by route class: strictest on `/api/auth/**`, `/api/contact`, and
  `/api/products/suggestions`; looser on catalog reads; authenticated writes keyed by user id, anonymous
   traffic keyed by client address.
3. Return `429` as a `ProblemDetail` through
  [GlobalExceptionHandler.java](backend/src/main/java/backend/exception/GlobalExceptionHandler.java)
   with a `Retry-After` header.
4. Leave the existing `TwoFactorVerifyRateLimiter` in place. It guards a different property, and removing
  it would weaken 2FA while the general limiter is being tuned.
5. Exclude the Stripe webhook route from the address-keyed bucket. Stripe retries from a narrow address
  range and must not be throttled into a missed settlement.

Encryption audit:

1. Produce a table of every column holding sensitive data with its protection: AES-GCM `v1:` ciphertext,
  BCrypt, SHA-256, or deliberate plaintext with a reason.
2. Close any gap the table exposes. Registered-user email uses AES-GCM ciphertext plus a keyed HMAC
  blind-index so login lookup does not require plaintext storage.
3. Verify session tokens: refresh tokens are SHA-256 hashed, reset tokens are hashed, and neither is
  recoverable from the database.
4. Write the CIA section: what confidentiality, integrity, and availability mean in this codebase and
  which control serves each.



### TECHNICAL CONSIDERATIONS

- No migration. This branch changes protection and transport, not the schema.
- Rate limiting is in-memory per instance. That is correct for this deployment; note in the README that
a distributed backing store would be required behind more than one instance.
- The limiter sits in the filter chain ahead of authentication so unauthenticated floods are cheap to reject.
- Local demo and later deploy are the same nginx-edge topology. The self-signed cert proves the
testing point on Docker; it is not the production credential. External-facing hosts must use a
publicly trusted certificate ([skills/security/security.md](skills/security/security.md)).
- A self-signed certificate makes browsers show "Not secure" even though the channel is encrypted.
That warning is an untrusted-issuer problem, not a missing handshake. The README must say so and
give the trust / proceed steps, or the reviewer will read the warning as a broken build.
- Mixed schemes (HTTPS UI talking to HTTP API, or the reverse) make the two localhost ports
cross-site and drop credentialed cookies. The nginx single origin (`https://localhost` serving UI
and `/api`) avoids that. Do not leave `VITE_API_URL` on `http://localhost:8080` once the UI is HTTPS.
- Turning on HTTPS touches CORS, cookies, OAuth redirect URIs (app + Google Cloud Console), and the
Stripe `return_url` together. Changing one without the others silently breaks checkout or Google
login, which is why they are one step here.
- Postgres, RabbitMQ, Mailpit, and the Stripe CLI path to published `8080` stay HTTP on the private
or host-local network. TLS is browser-to-nginx only.



### TESTING


| Class                        | Asserts                                                                                                         |
| ---------------------------- | --------------------------------------------------------------------------------------------------------------- |
| `RateLimitFilterTest`        | Bucket consumed per request, 429 after capacity, refill restores access, per-user and per-address keys separate |
| `RateLimitPropertiesTest`    | Configuration binds, invalid values rejected at startup                                                         |
| `StripeWebhookRateLimitTest` | Webhook route is not throttled                                                                                  |
| Compose TLS smoke (README)   | `curl -kI https://localhost` succeeds; `openssl s_client -connect localhost:443` shows the self-signed issuer; backend health stays HTTP inside the container |
| Cookie `Secure` flag tests   | Refresh, cart, and guest-order cookies follow configuration; Compose HTTPS `.env.example` sets the flags `true` |
| `EncryptionAuditIT`          | `@DataJpaTest` with Testcontainers: every audited column is ciphertext or a hash in native SQL, never plaintext |
| Security suite (SC-20.0)     | Injection and malformed input rejected on the new endpoints                                                     |




### PERMISSION GATE

Both major items change `SecurityConfig` and the filter chain:

1. Cookie `Secure` flags and CORS origins (HTTPS scheme). Nginx TLS itself does not belong in
  `SecurityConfig`; Spring does not terminate TLS in this branch.
2. The token bucket filter and its position in the chain.

Get sign-off on the filter ordering before implementation.

### REGRESSION GUARD

Login, refresh rotation, OAuth, 2FA, checkout, and Stripe webhooks all keep working over HTTPS. The
existing 2FA verify throttle keeps its own limits. No legitimate flow trips the new limiter under
normal single-user manual testing; if it does, the bucket is misconfigured.

### DONE WHEN

The Docker stack serves the storefront on `https://localhost` from nginx with a mounted self-signed
certificate, Spring remains HTTP behind it, the README documents local trust steps and how a later
host swaps in a public cert on the same paths, the limiter returns 429 with `Retry-After` under
abuse, the encryption audit table is in the README, and the full backend suite is green.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/seo-accessibility/SC-19.0

Runs after every page exists, so nothing is retrofitted twice.

### WHAT

- [x] Basic SEO: title tags under 60 characters, proper heading hierarchy (H2-H6), logical URL structure, descriptive alt text
- [x] All meaningful images include descriptive alt text
- [x] Text remains readable when zoomed to 200%



### HOW

SEO:

1. Add per-route document metadata. React 19 supports rendering `<title>` and `<meta>` from components,
  so no helmet dependency is needed; use a small shared `PageMeta` component for consistency.
2. Write one unique title per route, each under 60 characters, and a 155 to 160 character description.
  PDP and PLP titles are derived from product and category names with a length guard.
3. Replace the `<title>frontend</title>` placeholder in `frontend/index.html` with a real default.
4. Audit URL structure: `/product/:productId` and `/search` are already logical. Confirm the new SC-16.1
  routes follow the same shape and that none rely on a query string where a path segment belongs.
5. Add exactly one `<h1>` per page and make `<h2>` to `<h6>` follow without skipping levels. The current
  pages use heading tags for visual weight in places; fix those with classes instead.

Accessibility:

1. Sweep every image for descriptive alt text. Decorative images get `alt=""` so screen readers skip
  them; meaningful images describe content, not filenames.
2. Replace layout `<div>` wrappers with `<main>`, `<nav>`, `<header>`, `<footer>`, and `<section>` where
  they carry meaning. Some pages currently render without NavBar or Footer at all, for example
   [AccountSecurityPage.tsx](frontend/src/pages/AccountSecurityPage.tsx); give them the same landmark shell.
3. Convert fixed `px` font sizes to relative units so text reflows at 200% zoom without clipping or
  horizontal scroll.
4. Verify keyboard order across the new interactive components from SC-16.1: the cart dropdown and the
  search typeahead must both be reachable, operable, and dismissible without a mouse.
5. Check contrast against the amber and stone palette in [FRONTEND-STYLING.md](frontend/FRONTEND-STYLING.md):
  4.5:1 for body text, 3:1 for large text.
6. Write the semantic HTML rationale into the docs so it can be explained rather than recited.



### TECHNICAL CONSIDERATIONS

- No backend change and no migration.
- Title length is a hard cap. Product names can be long, so truncate on a word boundary and keep the
brand suffix short.
- Heading hierarchy and visual size are independent. Tailwind classes carry the size; the tag carries
the structure.
- Alt text on product images should come from the product name and its distinguishing attribute, not
from the object key.
- This branch touches nearly every component. Keep it mechanical and avoid mixing in behaviour changes,
or the diff becomes unreviewable.



### TESTING


| Class                     | Asserts                                                                    |
| ------------------------- | -------------------------------------------------------------------------- |
| `PageMeta.test.tsx`       | Title rendered per route, length under 60, description present             |
| `axe` accessibility suite | No serious or critical violations on home, PLP, PDP, cart, checkout, admin |
| Playwright zoom suite     | 200% zoom on the key pages produces no clipping and no horizontal scroll   |
| Keyboard navigation suite | Cart dropdown and search typeahead operable and dismissible by keyboard    |




### REGRESSION GUARD

Purely presentational. No route, endpoint, or data contract changes. Existing `aria-label` and
`sr-only` usage in [NavBar.tsx](frontend/src/components/NavBar.tsx) is extended, not replaced.

### DONE WHEN

Every route has unique compliant metadata, the axe suite is clean, and the 200% zoom pass shows no
clipping.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/test-suite/SC-20.0

Brings automated coverage up to all four required categories and makes it demonstrable.

### WHAT

- [] Automated tests exist for Unit, API integration, User flow, and Security tests
- [] Student can explain their approach to testing and the integration of automated and manual tests
- [] Tests can be demonstrated and explained on request



### HOW

Frontend test infrastructure:

1. Add Vitest and Testing Library to [frontend/package.json](frontend/package.json) with a `test` script,
  jsdom environment, and a setup file.
2. Land the component tests deferred from SC-15.1, SC-16.0, SC-16.1, SC-17.0, and SC-19.0.

User flow tests:

1. Add Playwright with a config that targets the Docker stack, so flows run against real services rather
  than mocks.
2. Write the required flows: registration through to a verified account; guest checkout end to end;
  signed-in checkout with prefill; add to cart from PLP through to order confirmation; product search
   through to PDP.
3. Drive Stripe with test card numbers against the sandbox. Never store a PAN in the repository; the
  card numbers used are Stripe's published test values and belong in the test file, not in `.env`.

Security tests:

1. Add an automated security suite: SQL injection and XSS payloads against every text input, authorisation
  matrix per role against `/api/admin/**`, rate limit enforcement from SC-18.0, refresh token single-use
   validation, and admin 2FA enforcement.
2. Assert that no endpoint returns a Stripe PaymentIntent id, a PAN, or a decrypted field that should
  not leave the server.

Coverage and documentation:

1. Add JaCoCo to [backend/pom.xml](backend/pom.xml) and aim for 80 percent as
  [skills/testing/testing.md](skills/testing/testing.md) requires.
2. Rewrite [TESTING-PLAN.md](TESTING-PLAN.md), which currently documents only the SC-12.0 profile work,
  to cover the whole suite by category with a run command per category.
3. Document which checks stay manual and why: CAPTCHA, OAuth consent, and the self-signed certificate
  trust prompt cannot be meaningfully automated here.



### TECHNICAL CONSIDERATIONS

- Playwright needs a running stack. Reuse the Docker compose services rather than a separate fixture
environment, so what is tested matches what is demonstrated.
- The security suite asserts on the SC-18.0 limiter. Run it against dedicated buckets or reset state
between tests, or the tests will interfere with each other.
- Keep the existing JUnit structure and naming. This branch adds categories, it does not restructure
what already passes.
- Tests must be explainable. Prefer one clear assertion per behaviour over a compressed parameterised
matrix that nobody can narrate during a review.



### TESTING

This branch is testing. Its own exit criteria:


| Category        | Location                                                   | Content                                                                                            |
| --------------- | ---------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| Unit            | `backend/src/test/java/**`, `frontend/src/**/*.test.ts(x)` | Cart totals, order calculations, JWT handling, input validation, product model, review helpfulness |
| API integration | `backend/src/test/java/backend/controller/**`              | Every endpoint: success, validation failure, authorisation failure, `ProblemDetail` shape          |
| User flow       | `frontend/e2e/**`                                          | Registration, guest checkout, signed-in checkout, search to PDP, add to cart to confirmation       |
| Security        | `backend/src/test/java/backend/security/**`                | Injection, XSS, authorisation matrix, rate limiting, token rotation, admin 2FA                     |




### REGRESSION GUARD

Every currently passing backend test keeps passing. Adding Vitest must not change the Vite production
build; verify `npm run build` output is unchanged.

### DONE WHEN

All four categories run green, coverage is measured and reported, `TESTING-PLAN.md` reflects reality,
and each suite can be run and explained individually.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/load-performance/SC-21.0

Measures the platform under load and turns the numbers into named bottlenecks with proposed fixes.

### WHAT

- [] Load test report identifies the maximum concurrent users before response times exceed 5 seconds
- [] Load test report shows transaction throughput
- [] Bottlenecks are identified with proposed solutions



### HOW

1. Add k6 as a compose service so the tests run against the containerised stack with no host
  prerequisite beyond Docker.
2. Add a seed script that creates enough products, users, and orders that queries hit realistic data
  volumes. Testing against ten rows measures nothing.
3. Write at least three scenarios that mimic real behaviour:
  - Browse: home, PLP with facet filtering, PDP, including the suggestion endpoint from SC-16.1.
  - Search: quick search typeahead followed by a filtered and sorted result page.
  - Purchase: register or sign in, add to cart, checkout against the Stripe sandbox, confirmation.
4. Run a ramping profile to find the point where the 95th percentile crosses 5 seconds, and record the
  concurrent user count at that point.
5. Record throughput in transactions per second at the sustained level, plus the error rate.
6. Capture container CPU and memory during the run and record the load at which either exceeds 90 percent.
7. Compare against the project targets: 90 percent of requests under 2 seconds, 50 concurrent users
  without degradation, at least 10 transactions per second at peak, 98 percent transaction success,
   error rate under 5 percent.
8. Write `docs/performance/LOAD-TEST-REPORT.md` with method, environment, raw numbers, the breaking
  point, named bottlenecks, and a proposed fix per bottleneck with expected impact.



### TECHNICAL CONSIDERATIONS

- Expected first bottlenecks, to be confirmed rather than assumed: the suggestion endpoint on every
keystroke, facet aggregation on the PLP, image payload size before the SC-17.0 variants take effect,
the connection pool under concurrent checkout, and row locking during stock holds.
- The SC-18.0 rate limiter will throttle a load test. Either raise the buckets for the load profile or
key the test traffic separately, and state which was done in the report. Silently disabling security
to make numbers look good invalidates the result.
- Stripe sandbox has its own limits. Purchase scenarios need a lower rate than browse scenarios.
- Run each scenario in isolation before combining, or the attribution of a slowdown is guesswork.
- Report the environment honestly. Numbers from a laptop running Docker are not production numbers,
and the report should say so.



### TESTING

The scenarios are the test. Validate the harness itself first: assert each scenario reaches a 200
response at a single virtual user before ramping, so a failed run is distinguishable from a broken script.

### REGRESSION GUARD

Load tooling is additive and must not alter application behaviour. Any bucket or pool value changed for
the test run is reverted, or is made a documented profile-specific property rather than a new default.

### DONE WHEN

The report exists with the maximum concurrent user figure, the throughput figure, and at least three
named bottlenecks each with a proposed solution.

**BUILD GATE (mandatory):** `backend` `./mvnw -DskipTests compile test-compile` is green, the Spring
context starts without bean or import failures, `frontend` `npm run lint` and `npm run build` are
green. Fix every failure before calling the branch done.

---



## feature/docs-release/SC-22.0

Final quality pass and the deliverable documentation.

### WHAT

- [] README is a concise entry point containing the project overview, architecture, Docker quick start,
  usage guide, performance summary, and links to detailed documentation
- [] TLS, encryption, key handling, and certificate operations are documented in
  `docs/operations/TLS-AND-ENCRYPTION.md`, not duplicated in the README
- [] Environment-variable explanations, detailed test instructions, and Stripe test-card data live in
  their owning documents; the README links to them
- [] UI/UX design quality, consistency, and responsiveness across all pages
- [] Admin interface functionality, data presentation, and workflow efficiency
- [] Error handling and user guidance throughout all interactions and edge cases
- [] Implementation of additional features beyond basic requirements
- [] Security implementation quality, performance optimisation, and accessibility compliance
- [] Project application is containerised using Docker
- [] Host prerequisites limited to Docker and the payment simulation CLI
- [] The single Maven backend module passes a clean compile, test compile, complete test run, and package
- [] Backend and frontend images build without cache and the clean Docker stack reaches healthy state
- [] Checkout, Stripe settlement, signed webhooks, refunds, stock handling, and RabbitMQ payment events
  pass the automated and sandbox regression matrix
- [] Release evidence records every command, result, test count, skipped test, and manual verification



### HOW

Documentation:

1. Replace the current long README with a concise navigation document:
   - project purpose and completed scope;
   - a small architecture diagram and current ERD generated from the shipped migration set;
   - Docker-only quick start and the storefront, Mailpit, RabbitMQ, and API URLs;
   - short customer and admin usage flows;
   - one-command summaries for build and test verification;
   - the measured SC-21.0 performance result, with a link to the full report;
   - a documentation index for API, database, testing, operations, security, accessibility, and
     performance.
2. Move detailed configuration setup out of the README. Keep the source-of-truth values in
   `.env.example` and `frontend/.env.local.example`, and document their categories and external setup
   links in an environment guide. Never copy real secret values into a document.
3. Create `docs/operations/TLS-AND-ENCRYPTION.md` with:
   - the browser -> nginx HTTPS -> Spring HTTP topology and why TLS terminates only at nginx;
   - a Docker-based self-signed certificate generation path, local trust instructions, expiry and
     replacement, and the unchanged PEM mount paths used by a public certificate;
   - the atomic HTTPS checklist covering `VITE_API_URL`, CORS, Secure cookies, OAuth redirects,
     password-reset URLs, forwarded headers, and the Stripe return origin;
   - TLS 1.2/1.3 handshake verification, certificate inspection, mixed-content diagnosis, and common
     startup failures;
   - the AES-GCM, BCrypt, and SHA-256 column audit, deliberate plaintext decisions, key generation,
     separation, rotation limits, backup implications, and recovery consequences;
   - the production boundary: a publicly trusted certificate is mandatory, while Spring, Postgres,
     RabbitMQ, and Mailpit remain private-network services in this Compose topology.
4. Keep detailed test commands and category coverage in `TESTING-PLAN.md`, API details in
   `docs/api/README.md`, and measured load results in `docs/performance/LOAD-TEST-REPORT.md`. Move
   Stripe test cards and webhook simulation instructions into the testing guide. The README gives each
   one a short description and a link instead of duplicating it.
5. Replace the README Deployment `TBD` with a link to the operations documentation and a concise
   explanation of how a public host supplies its trusted certificate and environment values without
   changing either application image.
6. Record the commands and outcomes below in `docs/release/SC-22.0-VERIFICATION.md`. The record includes
   the commit, date, environment, command, exit result, test count, skipped tests with reasons,
   container health, and every manual-flow result.

Backend release gate:

1. Confirm that `backend/pom.xml` is the only Maven module and that the SC-20.0 coverage tooling has
   actually landed. Do not document a Failsafe integration-test phase unless the POM configures one;
   the current suite runs through Surefire, including the Testcontainers classes.
2. From `backend/`, run `.\mvnw.cmd clean verify` on Windows or `./mvnw clean verify` on POSIX without
   `-DskipTests`. `verify` must compile main and test sources, run the complete suite, and package the
   executable JAR. Docker Engine must be available to the Testcontainers tests.
3. Treat any compiler error, failed test, unexplained skipped test, Spring context failure, or missing
   package as a failed gate. The Dockerfile's `clean package -DskipTests` is an image-build optimisation,
   not a substitute for this release gate.

Frontend release gate:

1. Confirm that the Vitest, Playwright, and axe scripts promised by SC-20.0 exist in
   `frontend/package.json`; this repository snapshot does not yet contain them, so SC-22.0 may not
   invent commands or mark the dependency complete.
2. From `frontend/`, run `npm ci`, `npm run lint`, the committed non-watch unit-test command, the
   committed Playwright/axe commands, and `npm run build`. Record the exact script names and results.
3. Run the Playwright flows against the Docker stack, not a mocked frontend. Exercise all required
   viewports and the 200 percent zoom checks from SC-17.0 and SC-19.0.

Docker and clean-clone gate:

1. Use a fresh clone or an isolated Compose project with no project images, build cache, `.env`, or
   application volumes. This must not destroy a developer's existing local database.
2. Copy `.env.example` to `.env`, supply only documented demo secrets, and generate the localhost
   certificate through Docker so OpenSSL is not an additional host prerequisite.
3. Run `docker compose config --quiet`, `docker compose build --no-cache`, then
   `docker compose up -d --build --wait`.
4. Prove that Postgres and RabbitMQ are healthy, the backend health check is green, Mailpit is
   reachable, HTTP redirects to HTTPS, and `curl -kI https://localhost` reaches the nginx storefront.
   Inspect service logs for migration, bean-creation, TLS, and connection failures.
5. Confirm that the runtime/reviewer path needs only Docker and Stripe CLI. Java 21 and Node.js remain
   optional contributor tools when Maven or npm gates are run directly on the host.

Payment regression gate:

1. Run the complete Maven suite first. Then run and record the focused checkout/payment group so its
   result is visible independently: `CheckoutServiceTest`, `CheckoutControllerTest`,
   `OrderPaymentSettlementServiceTest`, `StripeWebhookServiceTest`,
   `StripeWebhookControllerTest`, `StripePaymentClientImplTest`, `StripeExceptionMapperTest`,
   `PaymentDeclineMapperTest`, `PaymentStatusConsumerTest`, `PendingOrderExpiryTaskTest`,
   `OrderCancellationServiceTest`, `StripeWebhookRateLimitTest`, `ComposeHttpsEnvExampleTest`,
   `EncryptionAuditTest`, and `OrderPaymentFailedEmailListenerTest`.
2. Start Stripe CLI with
   `stripe listen --forward-to localhost:8080/api/payments/webhooks/stripe`. Port 8080 deliberately
   stays published for this host-local callback while shoppers use `https://localhost`.
3. Against the running stack with Stripe test-mode keys and `CAPTCHA_ENABLED=false`, walk guest and
   signed-in successful card checkout through order confirmation. Confirm the pending stock hold,
   terminal `paid` state, cart result, confirmation email, and payment-status message.
4. Exercise insufficient funds and a payment requiring additional authentication. A retryable decline
   keeps the order pending and its stock held for retry; cancellation or pending-order expiry restores
   stock. Confirm the user sees an actionable message without provider internals.
5. Send a valid signed webhook twice and prove one idempotent settlement. Send a missing or invalid
   signature and prove rejection. Confirm legitimate Stripe webhook traffic is excluded from the
   address-keyed rate-limit bucket.
6. Refund a paid order through the supported admin flow and verify the Stripe/refund status,
   RabbitMQ event, stock rule, and Mailpit notification.
7. Verify through native database reads and API responses that `payment.provider_reference` is stored
   as `v1:` ciphertext and remains readable through the application, while the PaymentIntent id never
   appears in an order response. Only the Stripe client secret required by Payment Element may reach
   the browser; PAN, CVC, and expiry must remain inside Stripe Elements.

Final quality pass:

1. Walk every user-facing error path and confirm the message tells the user what to do next, not just
   what failed. Cover payment declines, stock conflicts, expired sessions, rate limiting, and 404.
2. Check storefront and admin consistency: spacing, button hierarchy, responsive layouts, keyboard
   operation, loading states, empty states, validation, destructive-action confirmation, and recovery
   from failed requests.
3. List and link the features built beyond the minimum requirements, including cart recommendations,
   guest-cart merge on login, order-status events, encrypted order snapshots, and dead-letter queues.



### TECHNICAL CONSIDERATIONS

- No migration, domain-model change, `SecurityConfig` change, or intentional application behaviour
  change belongs in this documentation branch.
- If verification exposes a bug, fix it in a separate commit with a failing regression test first. A
  security-configuration or domain-model fix still requires the permission gate; SC-22.0 does not
  bypass it because the issue was found during release verification.
- The README is a release entry point, not the storage location for every configuration value. Its
  completeness comes from a tested quick start and maintained links to focused documents.
- TLS remains an nginx-edge concern. Adding `server.ssl.*` to Spring would create a second terminator
  and break the established health-check and Stripe CLI topology.
- The ERD must match the latest migration actually shipped, not the earlier V30 reservation. An
  outdated diagram is worse than no diagram.
- Clean-clone verification must use uncached images and new volumes; otherwise a stale `.env`,
  downloaded dependency, certificate, or database can hide a missing setup step.
- `clean verify` currently means Surefire tests plus packaging because no Failsafe phase is configured.
  Documentation must describe the POM that exists at release time, not the tooling originally planned.
- Runtime prerequisites and contributor prerequisites are different. The demonstrated application
  remains Docker + Stripe CLI only even though direct host builds optionally use Java 21 and Node.js.
- There is no CI configuration in this repository. Until an equivalent pipeline exists, the signed-off
  verification document is the mandatory release evidence.



### TESTING

| Gate | Command or evidence | Pass condition |
| --- | --- | --- |
| Backend release | `backend/ .\mvnw.cmd clean verify` or `./mvnw clean verify` | Compile, test compile, every Surefire test, and JAR packaging pass; skips are explained |
| Payment focus | Named checkout, settlement, webhook, queue, expiry, encryption, and HTTPS tests above | The focused group passes independently after the full suite |
| Frontend quality | `npm ci`, lint, committed Vitest, Playwright/axe, and production-build scripts | SC-20.0 scripts exist and all finish non-watch with exit code zero |
| Docker build | `docker compose config --quiet` and `docker compose build --no-cache` | Both local images build from the clean clone |
| Docker runtime | `docker compose up -d --build --wait`, health checks, logs, HTTPS smoke | Dependencies and backend are healthy; nginx serves HTTPS without startup errors |
| Payment sandbox | Stripe CLI plus guest, signed-in, decline, authentication, expiry, duplicate webhook, and refund passes | Order, payment, inventory, message, email, and user-visible results match the matrix |
| Security boundary | Native ciphertext inspection and response review | No PAN/CVC/expiry reaches the app, no PaymentIntent id leaks, hashes/ciphertext remain protected |
| Quality pass | All routes, required viewports, keyboard, 200 percent zoom, admin workflows, and error recovery | No blocking usability, accessibility, responsiveness, or guidance regression |

All results go into `docs/release/SC-22.0-VERIFICATION.md`. A checkbox without command output or a
recorded manual observation is not release evidence.

### REGRESSION GUARD

This branch is the regression guard for the whole project. Every cross-branch invariant is mapped to a
command or manual step in the release record. In particular:

1. guest and signed-in carts still add, update, remove, and merge on login;
2. checkout creates one pending order and stock hold, and only card payments are accepted;
3. Stripe signatures, event idempotency, retryable declines, cancellation, expiry, and refunds preserve
   the documented order/payment/inventory state machine;
4. payment and order status events still traverse RabbitMQ and failed messages retain their DLQ path;
5. encrypted fields remain readable and are never rewritten or exposed as plaintext by documentation
   setup changes;
6. the fresh Docker stack serves one HTTPS browser origin while direct port 8080 remains only for
   health/development and Stripe CLI forwarding;
7. access-token memory handling, refresh rotation, Secure cookies, CORS, OAuth redirects, and Stripe
   return URLs remain coherent after the TLS documentation split;
8. the real-user walkthrough supplements automated tests; neither one substitutes for the other.

### DONE WHEN

- The README is concise, its quick start works verbatim, and every detailed subject links to an
  existing maintained document.
- `docs/operations/TLS-AND-ENCRYPTION.md` covers local TLS, production certificate replacement,
  HTTPS-coupled configuration, cryptographic storage, key operations, verification, and troubleshooting.
- The ERD and performance summary match the artifacts actually shipped.
- `backend/ .\mvnw.cmd clean verify` (or POSIX equivalent) passes without `-DskipTests`; all skips are
  justified and the packaged JAR exists.
- The SC-20.0 frontend unit, user-flow, security/accessibility scripts exist and pass alongside lint and
  the production build.
- A no-cache Docker build and isolated clean-clone startup reach healthy dependencies, backend, and
  HTTPS frontend using only the documented runtime prerequisites.
- The complete Stripe sandbox matrix passes without breaking PCI boundaries, webhook idempotency,
  inventory settlement, RabbitMQ events, refunds, or encrypted provider references.
- `docs/release/SC-22.0-VERIFICATION.md` contains the reproducible evidence for every gate and
  cross-branch invariant.
- No unresolved compiler, test, context, container, TLS, payment, usability, accessibility, or
  documentation-link failure remains.

---



## Traceability

Every testing point from [i-love-shopping-3-plan.md](i-love-shopping-3-plan.md) maps to exactly one branch.


| Testing point                                                       | Branch           |
| ------------------------------------------------------------------- | ---------------- |
| Star rating with average from all reviews                           | SC-14.0          |
| Text reviews for purchased products                                 | SC-14.0          |
| Review sorting by helpfulness votes                                 | SC-14.0          |
| 2FA enforced for all admin accounts                                 | SC-15.0          |
| Product CRUD with all required fields                               | SC-15.0          |
| Admin manages products, categories, orders, refunds                 | SC-15.0          |
| Admin manages delivery options and order status                     | SC-15.0          |
| Admin views all users and assigns roles                             | SC-15.0          |
| Bulk upload via JSON/CSV                                            | SC-15.0          |
| Admin page CRUD, order, user, moderation, bulk UI                   | SC-15.1          |
| Home page featured products and collections                         | SC-16.0          |
| PLP details, ratings, filters, grid/list, search, sorting           | SC-16.0          |
| PDP information, images, reviews, CTA, related products             | SC-16.0          |
| Cart page contents and CTA                                          | SC-16.0 (verify) |
| Checkout page summary, address, shipping, payment                   | SC-16.0 (verify) |
| Order confirmation summary, delivery estimate, reference            | SC-16.0          |
| Search results filtering, sorting, count, pagination                | SC-16.0          |
| Contact/Support page with functioning form                          | SC-16.1          |
| About page                                                          | SC-16.1          |
| 404 error page                                                      | SC-16.1          |
| Quick cart preview                                                  | SC-16.1          |
| Quick search with dynamic suggestions                               | SC-16.1          |
| Product images in multiple sizes                                    | SC-17.0          |
| 320/768/1024/1440 viewports                                         | SC-17.0          |
| Self-signed TLS certificate                                         | SC-18.0          |
| All sensitive data encrypted at rest                                | SC-18.0          |
| Encryption verified for credentials, PII, addresses, orders, tokens | SC-18.0          |
| Token bucket rate limiting                                          | SC-18.0          |
| CIA principles explanation                                          | SC-18.0          |
| SEO titles, headings, URLs, alt text                                | SC-19.0          |
| Alt text on all meaningful images                                   | SC-19.0          |
| Text readable at 200% zoom                                          | SC-19.0          |
| Semantic HTML explanation                                           | SC-19.0          |
| Testing approach explanation                                        | SC-20.0          |
| Unit, API, user flow, security automation                           | SC-20.0          |
| Demonstrate and explain the tests                                   | SC-20.0          |
| Max concurrent users before 5 second responses                      | SC-21.0          |
| Transaction throughput                                              | SC-21.0          |
| Bottlenecks identified with proposed solutions                      | SC-21.0          |
| UI/UX quality, consistency, responsiveness                          | SC-22.0          |
| Admin interface functionality and workflow                          | SC-22.0          |
| Error handling and user guidance                                    | SC-22.0          |
| Additional features beyond requirements                             | SC-22.0          |
| Security, performance, accessibility quality                        | SC-22.0          |
| Docker containerisation                                             | SC-22.0          |
| Docker and payment CLI as only host prerequisites                   | SC-22.0          |


