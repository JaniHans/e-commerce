# Database Design And ERD

## Current Database Stack

The backend uses PostgreSQL as the relational database, Spring Data JPA as the object-relational mapping layer, and Flyway SQL migrations as the schema history mechanism.

Current runtime configuration:

- `spring.jpa.hibernate.ddl-auto=validate` means Hibernate validates the mapped entities against the existing schema instead of generating schema changes automatically.
- `spring.flyway.enabled=true` means schema changes are expected to come from versioned migration files under `backend/src/main/resources/db/migration`.
- The schema is currently represented by migrations `V1` through `V8`.

Why this matters:

```text
Entities describe the Java model.
Flyway migrations describe the database truth.
Hibernate validate checks whether those two shapes still match.
```

This is the correct direction for a growing e-commerce project because schema changes become explicit, reviewable, ordered, and repeatable.

## Official References

Use these as the primary references when reasoning about this document:

- Spring declarative transactions and `@Transactional`: https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html
- Spring `org.springframework.transaction.annotation.Transactional` Javadoc: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/annotation/Transactional.html
- PostgreSQL transactions: https://www.postgresql.org/docs/current/tutorial-transactions.html
- PostgreSQL constraints: https://www.postgresql.org/docs/current/ddl-constraints.html
- PostgreSQL indexes: https://www.postgresql.org/docs/current/indexes.html
- PostgreSQL MVCC and concurrency control: https://www.postgresql.org/docs/current/mvcc.html
- Flyway versioned migrations: https://documentation.red-gate.com/flyway/flyway-concepts/migrations/flyway-versioned-migrations
- Jakarta Persistence `@JoinColumn`: https://jakarta.ee/specifications/persistence/4.0/apidocs/jakarta.persistence/jakarta/persistence/joincolumn
- Jakarta Persistence `@OneToOne`: https://jakarta.ee/specifications/persistence/4.0/apidocs/jakarta.persistence/jakarta/persistence/onetoone
- Jakarta Persistence `@ManyToOne`: https://jakarta.ee/specifications/persistence/4.0/apidocs/jakarta.persistence/jakarta/persistence/manytoone
- Spring Data JPA query methods: https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html
- PostgreSQL full-text search indexes: https://www.postgresql.org/docs/current/textsearch-indexes.html

## Transaction Annotation Import Decision

For Spring service-layer transaction methods, prefer this import:

```java
import org.springframework.transaction.annotation.Transactional;
```

Do not use this as the default in this project:

```java
import jakarta.transaction.Transactional;
```

Reason:

- Spring's annotation is the one documented in Spring transaction management.
- It exposes Spring-specific transaction options such as `readOnly`, `propagation`, `isolation`, `timeout`, `rollbackFor`, and `noRollbackFor`.
- The current backend is a Spring Boot application using Spring Data JPA, so service-level transaction design should follow Spring's transaction abstraction.

Mental rule:

```text
JPA annotations such as @Entity, @OneToOne, @ManyToOne, @JoinColumn come from jakarta.persistence.
Spring service transaction boundaries should use org.springframework.transaction.annotation.Transactional.
```

## Schema Growth Since The Earlier Design

The database has grown from a basic user/product/order schema into a clearer authentication and commerce foundation.

Important schema changes:

- `refresh_token.family_id` was added for refresh-token rotation families.
- `authority` is now referenced by both `app_user.authority_id` and `guest_user.authority_id`.
- The old `authority.user_id` foreign key was removed because authority ownership moved to user/guest-user rows.
- `address.phone_number` was added.
- `guest_user.address_id` was added.
- `password_credential` was created as a separate table.
- `app_user.hashed_password` was migrated into `password_credential.hashed_password` and then removed from `app_user`.
- `app_user.email` is AES-GCM ciphertext; `email_lookup_hash` has a partial unique index for login lookup.

The most important design improvement is separation of identity from credentials:

```text
app_user = account identity
password_credential = email-password credential material
authority = authorization role and OAuth-related authority metadata
refresh_token = persisted refresh-session security state
```

This keeps the user row from becoming a dumping ground for authentication mechanisms. It also prepares the model for OAuth because a user may authenticate through local password credentials, Google OAuth, or later additional credential types without placing every mechanism directly on `app_user`.

## Current Core Tables

### `app_user`

Purpose:

```text
registered account identity
```

Main columns:

- `id` as UUID primary key
- `username`
- `email` as AES-GCM ciphertext
- `email_lookup_hash` as a keyed HMAC blind-index
- `created_at`
- `deleted_at`
- `profile_id`
- `address_id`
- `authority_id`

Relationships:

- one user can have many orders
- one user can have many reviews
- one user can have many refresh tokens
- one user can have zero or one profile
- one user can have zero or one address
- one user can have zero or one authority
- one user can have zero or one password credential

Important current note:

```text
app_user no longer stores hashed_password after V7.
```

Password data now belongs to `password_credential`.

Current email constraint:

```text
ux_app_user_email_lookup_hash UNIQUE (email_lookup_hash)
```

Business meaning:

```text
registered account email is a database-enforced unique login identifier
```

### `password_credential`

Purpose:

```text
local email-password authentication credential for a registered user
```

Main columns:

- `id` as UUID primary key
- `hashed_password`
- `user_id`
- `created_at`
- `deleted_at`

Constraints:

- `fk_password_credential_user` points to `app_user(id)`.
- `uc_password_credential_user` makes the relationship one-to-one from credential to user.

Business meaning:

```text
one registered account should not have multiple active password credential rows in this schema shape
```

This design is cleaner than storing `hashed_password` directly on `app_user` because the user identity and credential mechanism are separate.

### `authority`

Purpose:

```text
authorization role plus OAuth-related account metadata
```

Main columns:

- `id` as UUID primary key
- `google_authorized`
- `role`

Current ownership:

```text
app_user.authority_id -> authority.id
guest_user.authority_id -> authority.id
```

The side with `@JoinColumn` writes the foreign key. In the current entity model, `User.authority` and `GuestUser.authority` are owning sides. `Authority.user` and `Authority.guestUser` are inverse navigation sides with `mappedBy = "authority"`.

Meaning:

```text
user.setAuthority(authority) writes app_user.authority_id
guestUser.setAuthority(authority) writes guest_user.authority_id
authority.setUser(user) alone does not write the FK
```

The database uses unique constraints on the owner-side authority columns to avoid sharing the same authority row across multiple users or guest users.

### `guest_user`

Purpose:

```text
persisted guest identity for guest checkout and guest reviews
```

Main columns:

- `id` as UUID primary key
- `first_name`
- `last_name`
- `email`
- `created_at`
- `deleted_at`
- `authority_id`
- `address_id`

Relationships:

- one guest user can have many orders
- one guest user can have many reviews
- one guest user can have zero or one authority
- one guest user can have zero or one address

Important distinction:

```text
anonymous visitor = no authenticated backend principal
GUEST_USER authority = persisted guest identity with a database row
```

Do not treat frontend-only guest state as backend authorization truth.

### `refresh_token`

Purpose:

```text
persisted server-side refresh-token state
```

Main columns:

- `id`
- `hashed_token`
- `family_id`
- `is_expired`
- `is_revoked`
- `created_at`
- `expired_at`
- `revoked_at`
- `user_id`

Relationship:

```text
app_user 1 -> 0..* refresh_token
```

Business meaning:

- a user can have many refresh-token records over time
- old records are useful for revocation, rotation history, and reuse detection
- raw refresh tokens should not be stored; the persisted value is a hash

Refresh-token rotation needs service-level transaction protection:

```text
old token becomes revoked
new token is created in the same family
```

Those changes must be one database state transition.

## Catalog And Product Tables

### `product`

Purpose:

```text
sellable catalog item
```

Main columns:

- `id`
- `name`
- `description`
- `price`
- `stock_quantity`
- `brand`
- `weight`
- embedded dimension columns `width` and `height`
- `size`
- `created_at`
- `updated_at`
- `deleted_at`
- `inventory_id`

Relationships:

- one product can appear in many reviews
- one product can appear in many cart items
- one product can appear in many order items
- many products can belong to one inventory grouping

### `product_category`

Purpose:

```text
flat catalog categories for browsing and filtering (no hierarchy)
```

Current shape:

```text
product_category(id, name UNIQUE, created_at)
product * -> 0..1 product_category via product.category_id
```

Default seed categories: `Candles`, `Decorations`. Admin can add more via `POST /api/admin/categories`.

### `inventory`

Purpose:

```text
inventory grouping/root for products
```

Current shape:

```text
inventory 1 -> 0..* product
```

Current stock quantity still lives on `product.stock_quantity`. For early product catalog work, this is acceptable. For checkout concurrency, inventory will need stronger rules around stock reservation, stock decrement, and concurrent purchases.

## Cart, Order, Payment, And Review Tables

### `cart` and `cart_item`

Purpose:

```text
shopping cart and cart lines before checkout
```

Relationships:

- one cart can have many cart items
- each cart item points to one product

Current cart item data includes quantity and a price field. For cart display, current product price can be read from `product`. For historical purchase records, final price should be copied into `order_item.unit_price_at_purchase` during checkout.

Future consistency concern:

```text
one cart should not accidentally contain duplicate lines for the same product variant
```

That rule should eventually be enforced with application logic plus an appropriate database uniqueness rule once product variants are modeled clearly.

### `customer_order` and `order_item`

Purpose:

```text
completed or in-progress purchase record and immutable order lines
```

Relationships:

- one registered user can have many orders
- one guest user can have many orders
- one order can have many order items
- one order can reference one payment
- each order item points to one product

Important design point:

```text
order_item.unit_price_at_purchase protects order history from future product price changes
```

If a product price changes later, existing order items should still show the price that was used when the order was placed.

### `payment`

Purpose:

```text
payment attempt/status linked to an order
```

Current columns:

- `id`
- `amount`
- `provider`
- `status`
- `created_at`
- `updated_at`

Current limitation:

```text
status is boolean, which is too small for real payment state
```

Future checkout/payment flow should distinguish states such as:

- pending
- successful
- failed
- cancelled
- refunded

The current project requirements already point toward asynchronous payment-status handling through a message queue. That future flow should avoid treating payment provider calls and local database writes as one simple local transaction.

### `review`

Purpose:

```text
product feedback from registered users or guest users
```

Relationships:

- review can point to `app_user`
- review can point to `guest_user`
- review points to `product`

Future rule to clarify:

```text
a review should normally belong to either a registered user or a guest user, not both
```

That rule can eventually be enforced with validation and possibly database check constraints.

## Relationship Ownership And Cardinality

Cardinality defines valid data shape. It is not the "C" in ACID, but it supports consistency.

Current important cardinalities:

```text
app_user 1 -> 0..* refresh_token
app_user 1 -> 0..* customer_order
app_user 1 -> 0..* review
app_user 0..1 -> 0..1 profile
app_user 0..1 -> 0..1 address
app_user 0..1 -> 0..1 authority
app_user 0..1 -> 0..1 password_credential

guest_user 1 -> 0..* customer_order
guest_user 1 -> 0..* review
guest_user 0..1 -> 0..1 address
guest_user 0..1 -> 0..1 authority

product 1 -> 0..* cart_item
product 1 -> 0..* order_item
product 1 -> 0..* review
product * -> 0..1 product_category

customer_order 1 -> 0..* order_item
customer_order 0..1 -> 0..1 payment
cart 1 -> 0..* cart_item
inventory 1 -> 0..* product
```

Owning-side rule:

```text
The entity field with @JoinColumn owns the relationship and writes the foreign key.
The entity field with mappedBy mirrors the relationship in Java but does not write the foreign key.
```

Current examples:

- `User.authority` owns `app_user.authority_id`.
- `GuestUser.authority` owns `guest_user.authority_id`.
- `PasswordCredential.user` owns `password_credential.user_id`.
- `RefreshToken.user` owns `refresh_token.user_id`.
- `OrderItem.order` owns `order_item.order_id`.
- `CartItem.product` owns `cart_item.product_id`.

## ACID In This Project

### Atomicity

Atomicity means a complete business operation should fully succeed or leave the database as if it never happened.

Current strongest example: registration.

Registration currently creates:

```text
Authority
User
PasswordCredential
```

These rows represent one complete local account. If authority creation succeeds but user creation fails, the database can contain an orphan authority. If user creation succeeds but password credential creation fails, the account identity exists but cannot authenticate by password. Registration should therefore be one service-level transaction.

Expected registration outcome:

```text
create authority + user + password credential
or create none of them
```

Current strongest security example: refresh-token rotation.

Refresh rotation changes two pieces of state:

```text
old refresh token -> revoked
new refresh token -> created with same family_id
```

Both changes must happen together. If only one happens, the security model becomes inconsistent.

Future strongest commerce example: checkout.

Checkout will likely require:

```text
create order
create order items
create pending payment
reserve/decrement stock
update cart state
```

The local database part of that workflow must be atomic. External payment provider calls should be designed carefully around pending state, idempotency, and follow-up status updates rather than assumed to be atomic with the local database.

### Consistency

Consistency means the database moves from one valid state to another valid state.

This is enforced by:

- primary keys
- foreign keys
- unique constraints
- not-null constraints
- validation in the service layer
- transaction boundaries around complete business operations

Current examples:

- `refresh_token.user_id` must reference an existing `app_user`.
- `password_credential.user_id` must reference an existing `app_user`.
- `app_user.authority_id` must reference an existing `authority`.
- `guest_user.address_id` must reference an existing `address`.
- `customer_order.payment_id` is unique so one payment is not shared by multiple orders.
- `app_user.profile_id`, `app_user.address_id`, and `app_user.authority_id` are unique to support one-to-one relationships.
- `app_user.email_lookup_hash` is unique through `ux_app_user_email_lookup_hash`, so duplicate
  normalized registered-account emails are rejected without exposing plaintext.

The service-level email-exists check is still useful for a friendly `409 CONFLICT` response before attempting insert. The database unique constraint is the final consistency and concurrency guard.

### Isolation

Isolation means concurrent transactions should not corrupt each other's view or state.

Current authentication example:

```text
two refresh requests using the same cookie arrive at almost the same time
```

The desired result is not two valid replacement tokens. The service should treat refresh-token rotation as one isolated state transition. The schema already has state fields such as `family_id`, `is_revoked`, and `is_expired`; the service transaction and future locking/versioning strategy should prevent double-use from becoming valid.

Current registration example:

```text
two requests attempt to register the same email at the same time
```

The application-level existence check can race. The unique database index on the keyed email
blind-index is the final protection.

Current status:

```text
V34__encrypt_user_emails.sql adds ux_app_user_email_lookup_hash UNIQUE (email_lookup_hash)
```

So the schema now has the database-level protection. If two concurrent registration requests pass the application check, the database constraint still prevents both rows from committing with the same email.

Future checkout example:

```text
two shoppers try to buy the last unit of a product
```

A transaction boundary is necessary, but inventory correctness may also require one of these:

- row-level locking
- optimistic versioning
- a guarded update query
- database constraints
- a dedicated reservation model

`@Transactional` defines the unit of work. It does not automatically solve every race condition by itself.

### Durability

Durability means committed data remains recorded after restart, crash, or network interruption.

Current examples:

- A committed user remains available for login.
- A committed password credential remains linked to its user.
- A committed refresh-token revocation remains revoked after restart.
- A committed authority role remains the source for security decisions.

Future commerce examples:

- A committed order remains in order history.
- A committed order item preserves `unit_price_at_purchase` even when product price changes later.
- A committed payment result remains linked to the order.

## Transaction Boundaries In The Current Backend

Use Spring's `org.springframework.transaction.annotation.Transactional` on public service methods that own complete database business operations.

Current methods that strongly fit this rule:

```text
AuthService.register(...)
RefreshTokenService.issueInitialRefreshToken(...)
RefreshTokenService.rotateRefreshToken(...)
RefreshTokenService.logout(...)
```

Reasoning:

- `register` creates multiple related rows.
- `issueInitialRefreshToken` creates persistent session state.
- `rotateRefreshToken` revokes old state and creates replacement state.
- `logout` revokes persistent security state.

Do not decide transaction usage from HTTP method alone.

```text
POST does not automatically mean transaction.
GET does not automatically mean no transaction.
```

Decision rule:

```text
If this service method can leave invalid partial database state when it fails halfway, it should usually be transactional.
```

HTTP response handling is separate:

```text
@Transactional decides commit vs rollback.
ControllerAdvice decides how exceptions become HTTP responses.
```

## Scalability Position

PostgreSQL is appropriate for this project because the domain is relational:

- users own orders
- orders own order items
- cart items reference products
- reviews reference users/guests and products
- refresh tokens belong to users
- credentials and authorities attach to identities

The schema is normalized enough that high-growth tables can grow independently:

- `refresh_token` grows with login/session activity
- `review` grows with product engagement
- `cart_item` grows with shopping activity
- `customer_order` and `order_item` grow with purchases
- `password_credential` stays focused on local credential storage

Indexes will be added around observed query paths. The current schema already includes `idx_orders_user_id`, which supports order lookup by user. Future likely indexes include:

- `app_user.email_lookup_hash` supports unique login lookup without exposing plaintext email.
- `refresh_token.hashed_token` for refresh-token lookup
- `refresh_token.family_id` for family revocation/reuse checks
- product search fields or a PostgreSQL full-text search index when catalog size grows
- `review.product_id` for product detail pages with reviews

## Search Design

The product search should start from the `product` table because the searchable catalog fields are currently:

- `product.name`
- `product.description`
- `product.brand`
- `product_category.name`
- `product.price`
- `product.size`

A basic implementation can start with Spring Data JPA query methods or declared queries for case-insensitive matching and filters.

When the catalog grows, PostgreSQL full-text search can be introduced with:

- `tsvector`
- `tsquery`
- GIN indexes
- ranking/relevance logic

This should be added through Flyway migrations, not by relying on Hibernate DDL generation.

## ERD Coverage

The current ERD should show:

- primary keys
- foreign keys
- one-to-one relationships
- one-to-many relationships
- optional vs mandatory sides
- implemented authentication tables
- planned commerce tables already present in the schema

Text ERD summary:

```text
app_user
  -> profile via app_user.profile_id, optional one-to-one
  -> address via app_user.address_id, optional one-to-one
  -> authority via app_user.authority_id, optional one-to-one
  -> password_credential via password_credential.user_id, optional one-to-one
  -> refresh_token via refresh_token.user_id, one-to-many
  -> customer_order via customer_order.user_id, one-to-many
  -> review via review.user_id, one-to-many

guest_user
  -> address via guest_user.address_id, optional one-to-one
  -> authority via guest_user.authority_id, optional one-to-one
  -> customer_order via customer_order.guest_user_id, one-to-many
  -> review via review.guest_user_id, one-to-many

product
  -> product_category via product.category_id, many-to-one
  -> cart_item via cart_item.product_id, one-to-many
  -> order_item via order_item.product_id, one-to-many
  -> review via review.product_id, one-to-many
  -> inventory via product.inventory_id, many-to-one

cart
  -> cart_item via cart_item.cart_id, one-to-many

customer_order
  -> order_item via order_item.order_id, one-to-many
  -> payment via customer_order.payment_id, optional one-to-one
```

## Current Design Risks To Track

These are not all immediate fixes, but they are important architecture notes:

- `refresh_token.hashed_token` should eventually be indexed and likely unique.
- `refresh_token.family_id` should likely be indexed for family-wide revocation queries.
- Payment status should evolve from boolean to an explicit status enum/string.
- Review ownership should clearly enforce registered user or guest user, not both.
- Cart duplicate item rules should be clarified once product variants are modeled.
- Inventory correctness needs a concurrency strategy before real checkout.
- OAuth account linking should reuse the same `app_user` and `authority` model instead of creating a parallel identity model.

## Short Rule For Future Migration Work

When the Java entity model changes, the database migration must express the same ownership and cardinality.

Checklist:

- If an entity gets `@JoinColumn`, verify the owning table has the FK column.
- If the relationship is one-to-one, verify the FK column is unique where appropriate.
- If a field is removed from an entity, migrate existing data before dropping the column.
- If service logic depends on uniqueness, prefer a database unique constraint as the final guard.
- If query paths become frequent, add indexes through Flyway.
- Keep `ddl-auto=validate` so migrations remain the source of schema truth.
