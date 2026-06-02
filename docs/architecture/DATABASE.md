# Database Design And ERD

## Required Explanation

**Scalability.** The chosen database is PostgreSQL, used with a normalized relational schema. Growth is supported by separating high-growth data into dedicated tables: `customer_order`, `order_item`, `cart_item`, `review`, and `refresh_token` grow independently instead of making `app_user` or `product` oversized. Primary keys and foreign keys protect relationship integrity as volume increases, while indexes support common lookup paths such as finding orders by `user_id`. PostgreSQL also supports more advanced growth options later, including additional indexes, full-text-search indexes, concurrency control through MVCC, and controlled schema evolution through Flyway migrations. Official references: [PostgreSQL constraints](https://www.postgresql.org/docs/current/ddl-constraints.html), [indexes](https://www.postgresql.org/docs/current/indexes.html), and [MVCC/concurrency control](https://www.postgresql.org/docs/current/mvcc.html).

**ACID.** ACID matters because e-commerce data must stay correct during authentication, profile management, cart changes, checkout, payment, stock updates, and order history. In the current branch, the implemented flow is centered on users, login, registration, JWT access tokens, and persisted refresh tokens. The cart, checkout, payment, and order tables already exist in the schema and entity model, but the purchase workflow is intended for the second branch. That means the strongest current ACID examples are around `app_user`, `profile`, `address`, and `refresh_token`, while the purchase examples describe the database guarantees the later checkout flow must rely on.

### Atomicity

Atomicity means a business operation should either fully complete or leave the database as if it never happened. The important idea is not "one SQL statement"; it is "one complete business change."

For user registration, the current system writes an `app_user` row with email, hashed password, and `created_at`. If registration later grows to create a `profile`, `address`, default `cart`, or authority record at the same time, those rows should be saved in one transaction. A user should not be created without the required dependent records if the application treats those dependencies as part of a complete account.

For login, the current backend authenticates the user and then issues an initial refresh token. The database part is the `refresh_token` row connected to `app_user` through `user_id`. The intended atomic boundary is: the token record should be created, linked to the correct user, and persisted together. A response should not tell the client that a refresh cookie exists if the matching database token was not saved.

For refresh token rotation, the old token is marked revoked and a new token in the same `family_id` is created. In production terms, those two changes belong in the same transaction: either the old token is revoked and the replacement token exists, or neither change should be committed. Otherwise the system could accidentally leave a user logged out without a valid replacement, or leave two usable tokens in the same rotation family.

For checkout in the next branch, atomicity becomes even more important. Creating `customer_order`, copying `cart_item` rows into `order_item`, linking `payment`, reducing `product.stock_quantity`, and clearing or updating the cart should be treated as one checkout transaction. The database should never persist a paid order without order items, an order item without its order, or a stock reduction without the corresponding order.

### Cardinality

Cardinality is not technically the "C" in ACID; ACID uses consistency. In this database design, cardinality is one of the main ways the schema enforces consistency because it defines which relationships are allowed.

The `app_user` table is the center of many dependencies. A user can have many `refresh_token` rows over time because refresh tokens rotate and old tokens are retained for revocation and reuse detection. This is modeled as `app_user 1 -> 0..* refresh_token`, with `refresh_token.user_id` referencing `app_user.id`. That relationship protects token ownership: a token should belong to one user, and a user may have many token records.

A user has optional one-to-one dependencies for `profile` and `address`. The migration adds unique constraints on `app_user.profile_id` and `app_user.address_id`, so the same profile or address row cannot be attached to multiple users. This supports the domain rule that a profile represents one account identity, not a shared record.

The purchase model uses similar cardinality rules. One user can have many `customer_order` rows, one order can have many `order_item` rows, and one order can reference one `payment`. The unique constraint on `customer_order.payment_id` prevents multiple orders from sharing the same payment row. `cart` to `cart_item` and `product` to `cart_item`/`order_item` relationships prepare the schema for the later checkout flow, where cart lines become order lines while preserving `unit_price_at_purchase`.

These cardinality rules support consistency because they prevent invalid shapes of data: refresh tokens without a valid user, order items without a valid order, cart items pointing to missing products, or multiple users sharing a one-to-one profile.

### Isolation

Isolation means concurrent requests should not corrupt each other's data. This matters even before checkout exists because auth flows can run concurrently.

For refresh token rotation, two requests using the same refresh cookie at almost the same time should not both succeed and create two valid replacement tokens. The current schema stores `family_id`, `is_revoked`, `is_expired`, and timestamps, which gives the service enough state to detect reuse and revoke a family. At the transaction level, the rotation operation should be isolated so one request sees the other request's revocation before it decides whether to create another valid token.

For registration, isolation protects uniqueness checks. The service checks whether an email already exists before saving a user. In a production schema, a database unique constraint on `app_user.email` would be the final protection against two concurrent registration requests creating the same email. Application checks help the user experience, but the database constraint is the reliable concurrency guard.

For checkout in the second branch, isolation protects stock and payment correctness. If two shoppers try to buy the last unit of a product, the order transaction must isolate the stock check and stock update so both orders cannot spend the same inventory. PostgreSQL supports this with transaction isolation, row-level locking, and MVCC, depending on the final checkout design.

### Durability

Durability means once the database commits a change, the system can rely on it after a crash, restart, or network interruption.

For users, a committed `app_user` row should remain available for future login. For profile and address data, committed changes should still be connected to that user after the application restarts. For refresh tokens, durability is security-critical: once a token is revoked or expired in the database, that state must survive so the same token cannot become valid again after a restart.

For token rotation, durability means the old token's revoked state and the new token's stored hash are not just in memory. The client receives a refresh cookie, but the server only trusts the persisted hashed token in `refresh_token`. If the application restarts, the database remains the source of truth for whether the token family is still valid.

For checkout later, durability means a completed order, its order items, payment reference, and purchased prices must remain recorded after commit. This is why `order_item.unit_price_at_purchase` is important: even if the product price changes later, the historical order keeps the price that was used at purchase time.

Official references: [PostgreSQL transactions](https://www.postgresql.org/docs/current/tutorial-transactions.html), [PostgreSQL constraints](https://www.postgresql.org/docs/current/ddl-constraints.html), [PostgreSQL MVCC/concurrency control](https://www.postgresql.org/docs/current/mvcc.html), and [Spring transaction management](https://docs.spring.io/spring-framework/reference/data-access/transaction.html).

**ERD coverage.** The ERD below shows entities, main attributes, primary keys, foreign keys, cardinality, and modality. `1` means mandatory one, `0..1` means optional one, and `0..*` means optional many.

**Search.** The product search should start from the `product` table because the searchable catalog fields are `name`, `description`, and `brand`, with `product_category.name` supporting category filtering. A basic implementation can use Spring Data JPA query methods or declared queries for case-insensitive text matching, then later move to PostgreSQL full-text search with `tsvector`/`tsquery` and a GIN index when the catalog becomes large. Official references: [Spring Data JPA query methods](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html) and [PostgreSQL text-search indexes](https://www.postgresql.org/docs/current/textsearch-indexes.html).
