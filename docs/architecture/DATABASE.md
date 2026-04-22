# Database Design And Scalability

## Purpose

This note explains how the current database design supports scalability for the e-commerce platform and what could be considered next as the project grows.

The main point is not that the system is built for massive traffic today. The stronger argument is that the current relational design supports **structured growth**, **maintainability**, and **predictable expansion**.

## Current Database Choices That Support Scalability

### 1. Normalized relational structure

The database is split into separate tables for the main business areas, including users, products, orders, order items, reviews, payments, categories, carts, and inventory in [backend/migration/V1__.sql](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/migration/V1__.sql:3).

This supports scalability because:

- data is organized by responsibility instead of being stored in one very large table
- duplication is reduced
- updates are easier to manage
- growth happens by adding rows to related tables rather than redesigning the whole schema

For an e-commerce system, this is important because orders, reviews, and cart items can grow much faster than users or products.

### 2. Foreign keys and entity relationships

The schema already uses foreign keys in [backend/migration/V1__.sql](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/migration/V1__.sql:111), and the JPA model maps the core business relationships:

- `User` to `Order` and `Review` in [backend/src/main/java/backend/entity/User.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/User.java:52)
- `Order` to `OrderItem` and `Payment` in [backend/src/main/java/backend/entity/Order.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Order.java:29)
- `Product` to `Review`, `OrderItem`, and `CartItem` in [backend/src/main/java/backend/entity/Product.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Product.java:68)
- `Review` to `User` and `Product` in [backend/src/main/java/backend/entity/Review.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Review.java:27)

This supports scalability because:

- referential integrity prevents inconsistent data as volume grows
- business entities stay connected in a predictable way
- the schema can grow without losing structure

In practice, scalable systems are not only about speed. They also need data integrity to remain reliable as the number of records increases.

### 3. One-to-many design for high-growth data

Some parts of the schema are naturally high-volume, especially:

- `OrderItem`
- `CartItem`
- `Review`

These are modeled as child records rather than repeated fields inside parent tables. Examples:

- `Order` to `OrderItem` in [backend/src/main/java/backend/entity/Order.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Order.java:29)
- `Cart` to `CartItem` in [backend/src/main/java/backend/entity/CartItem.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/CartItem.java:42)
- `Product` to `Review` in [backend/src/main/java/backend/entity/Product.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Product.java:68)

This supports scalability because the database can handle growth in transactional and user-generated data without bloating core tables such as `product` or `app_user`.

### 4. Lazy loading reduces unnecessary retrieval

Several associations use `FetchType.LAZY`, for example:

- `User.orders` and `User.reviews` in [backend/src/main/java/backend/entity/User.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/User.java:52)
- `Product.reviews`, `Product.orderItems`, and `Product.cartItems` in [backend/src/main/java/backend/entity/Product.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Product.java:68)
- `Order.orderItems` in [backend/src/main/java/backend/entity/Order.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/Order.java:29)

This helps application scalability because:

- the backend does not need to load full related collections every time a parent entity is read
- query cost can stay lower for common operations
- large object graphs are avoided unless needed

That matters more as the number of orders, reviews, and cart items increases.

### 5. Indexing has already started

The current migration defines an index on `customer_order(user_id)` in [backend/migration/V1__.sql](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/migration/V1__.sql:129).

This is a good scalability choice because order history is a common e-commerce access pattern. Without an index, performance degrades more quickly as the number of orders grows.

### 6. Schema evolution is managed through Flyway

The project includes Flyway in [backend/pom.xml](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/pom.xml:18).

This supports scalability from a maintenance perspective because:

- database changes can be versioned
- schema evolution is repeatable
- future growth can be handled through controlled migrations instead of manual database edits

For a growing application, that makes expansion safer and more manageable.

## Honest Evaluation Of The Current State

The current design supports **clean growth** better than **high-scale production traffic**, which is an appropriate position for this project.

That is still a valid scalability argument. A scalable design begins with:

- good table separation
- correct entity relationships
- foreign keys
- sensible fetch strategies
- targeted indexing
- controlled schema evolution

However, the current implementation also has some limitations that should be acknowledged.

### Schema and entity mismatch

Some JPA entities define fields and relationships that are not fully reflected in the SQL migration yet.

Example:

- [backend/src/main/java/backend/entity/OrderItem.java](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/src/main/java/backend/entity/OrderItem.java:29) defines fields such as `name`, `quantity`, `order_id`, and `product_id`
- but the `order_item` table in [backend/migration/V1__.sql](/C:/Users/ThinkpadT580/Desktop/i-love-shopping1/backend/migration/V1__.sql:59) currently only defines the primary key column

This means the design direction is sound, but the schema still needs refinement before it can fully support the intended model.

### Limited indexing so far

Only one explicit index is currently present in the migration. That is a useful start, but more indexes will likely be needed as the platform grows.

### Missing uniqueness constraints on business keys

Fields such as `email` and possibly `username` should usually have unique constraints. This helps both correctness and scalability because lookup paths stay efficient and duplicate user records are prevented.

## What Could Be Considered Next

These are reasonable next-step scalability improvements that do not depend on adding more hardware.

### 1. Add more indexes based on access patterns

Useful examples include indexes on:

- `review(product_id)`
- `review(user_id)`
- `order_item(order_id)`
- `order_item(product_id)`
- `cart_item(cart_id)`
- `cart_item(product_id)`
- product search/filter fields such as `name`, `brand`, and category references

The key principle is that indexes should support real query patterns, not be added everywhere without reason.

### 2. Add unique constraints for important business fields

Good candidates:

- `app_user.email`
- `app_user.username`

This improves both data quality and query efficiency.

### 3. Use pagination for large result sets

As product listings, reviews, and order history grow, pagination becomes important so the database does not return large result sets in one request.

This is especially relevant for:

- product catalog pages
- customer order history
- product reviews
- admin dashboards

### 4. Plan for archiving or partitioning later

If transactional tables such as orders or reviews become large over time, older data could later be archived or partitioned.

That is not necessary now, but it is a valid scalability consideration for the future because these tables usually grow continuously.

### 5. Cache read-heavy catalog data later

If the platform grows, some read-heavy data such as product listings or category pages could be cached at the application layer.

This would reduce repeated database reads while keeping transactional data such as orders and payments strongly consistent in the relational database.

## Presentation-Friendly Conclusion

A good way to explain the current design is:

> The database design supports scalability mainly through a normalized relational structure in PostgreSQL. Core areas such as users, products, orders, order items, reviews, and payments are separated into dedicated tables, which reduces duplication and allows the platform to grow by adding related records instead of redesigning large tables. Foreign keys help maintain data integrity as the dataset grows, lazy-loaded relationships reduce unnecessary data retrieval, and indexing has already started for common access patterns such as fetching orders by user. To improve scalability further, more indexes, unique constraints, pagination, and later archiving or caching strategies could be added.

## Key Takeaway

The current project does not claim to be built for massive traffic today. Its strength is that the database design already follows several scalable principles:

- normalized data structure
- clear entity mappings
- foreign key relationships
- lazy loading for collections
- initial indexing
- migration-based schema evolution

That is a credible and academically sound explanation of how the chosen database design supports future e-commerce growth.
