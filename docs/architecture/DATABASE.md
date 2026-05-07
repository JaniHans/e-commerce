# Database Design And ERD

## Required Explanation

**Scalability.** The chosen database is PostgreSQL, used with a normalized relational schema. Growth is supported by separating high-growth data into dedicated tables: `customer_order`, `order_item`, `cart_item`, `review`, and `refresh_token` grow independently instead of making `app_user` or `product` oversized. Primary keys and foreign keys protect relationship integrity as volume increases, while indexes support common lookup paths such as finding orders by `user_id`. PostgreSQL also supports more advanced growth options later, including additional indexes, full-text-search indexes, concurrency control through MVCC, and controlled schema evolution through Flyway migrations. Official references: [PostgreSQL constraints](https://www.postgresql.org/docs/current/ddl-constraints.html), [indexes](https://www.postgresql.org/docs/current/indexes.html), and [MVCC/concurrency control](https://www.postgresql.org/docs/current/mvcc.html).

**ACID.** ACID matters because e-commerce data must stay correct during checkout, payment, stock changes, and account activity. Atomicity means a checkout should not be half-saved; consistency means constraints keep orders, users, products, and payments valid; isolation means concurrent shoppers should not corrupt each other's changes; durability means completed orders and payments must survive after commit. In this design, foreign keys, unique constraints, and transactions are the main database-level tools that support those guarantees.

**ERD coverage.** The ERD below shows entities, main attributes, primary keys, foreign keys, cardinality, and modality. `1` means mandatory one, `0..1` means optional one, and `0..*` means optional many.

**Search.** The product search should start from the `product` table because the searchable catalog fields are `name`, `description`, and `brand`, with `product_category.name` supporting category filtering. A basic implementation can use Spring Data JPA query methods or declared queries for case-insensitive text matching, then later move to PostgreSQL full-text search with `tsvector`/`tsquery` and a GIN index when the catalog becomes large. Official references: [Spring Data JPA query methods](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html) and [PostgreSQL text-search indexes](https://www.postgresql.org/docs/current/textsearch-indexes.html).

## Entity Relationship Diagram

```mermaid
flowchart LR
    subgraph Identity["Identity And Access"]
        APP_USER["APP_USER<br/><b>PK</b> id UUID<br/>username<br/>hashed_password<br/>email<br/><b>FK</b> profile_id<br/><b>FK</b> address_id<br/>created_at<br/>deleted_at"]
        GUEST_USER["GUEST_USER<br/><b>PK</b> id UUID<br/>first_name<br/>last_name<br/>email<br/>created_at<br/>deleted_at"]
        PROFILE["PROFILE<br/><b>PK</b> id numeric<br/>first_name<br/>last_name<br/>dob"]
        ADDRESS["ADDRESS<br/><b>PK</b> id numeric<br/>street<br/>city<br/>state<br/>zip_code<br/>country"]
        AUTHORITY["AUTHORITY<br/><b>PK</b> id UUID<br/>google_authorized<br/>role<br/><b>FK</b> user_id"]
        REFRESH_TOKEN["REFRESH_TOKEN<br/><b>PK</b> id numeric<br/>token<br/>is_expired<br/>is_revoked<br/>created_at<br/>expired_at<br/>revoked_at<br/><b>FK</b> user_id"]
    end

    subgraph Catalog["Catalog And Inventory"]
        PRODUCT["PRODUCT<br/><b>PK</b> id numeric<br/>name<br/>description<br/>price<br/>stock_quantity<br/>brand<br/>weight<br/>width<br/>height<br/>size<br/><b>FK</b> inventory_id<br/>created_at<br/>updated_at<br/>deleted_at"]
        PRODUCT_CATEGORY["PRODUCT_CATEGORY<br/><b>PK</b> id bigint<br/>name<br/><b>FK</b> product_id"]
        INVENTORY["INVENTORY<br/><b>PK</b> id bigint<br/>name"]
        REVIEW["REVIEW<br/><b>PK</b> id numeric<br/><b>FK</b> user_id<br/><b>FK</b> guest_user_id<br/><b>FK</b> product_id<br/>comment<br/>rating<br/>created_at"]
    end

    subgraph Shopping["Cart And Checkout"]
        CART["CART<br/><b>PK</b> id numeric"]
        CART_ITEM["CART_ITEM<br/><b>PK</b> id numeric<br/>name<br/>quantity<br/>unit_price_at_purchase<br/><b>FK</b> cart_id<br/><b>FK</b> product_id<br/>created_at<br/>updated_at"]
        CUSTOMER_ORDER["CUSTOMER_ORDER<br/><b>PK</b> id numeric<br/><b>FK</b> user_id<br/><b>FK</b> guest_user_id<br/><b>FK</b> payment_id"]
        ORDER_ITEM["ORDER_ITEM<br/><b>PK</b> id numeric<br/>name<br/>discount_applied<br/>quantity<br/>unit_price_at_purchase<br/><b>FK</b> order_id<br/><b>FK</b> product_id<br/>created_at<br/>updated_at"]
        PAYMENT["PAYMENT<br/><b>PK</b> id numeric<br/>amount<br/>provider<br/>status<br/>created_at<br/>updated_at"]
    end

    APP_USER <-->|"0..1 to 0..1"| PROFILE
    APP_USER <-->|"0..1 to 0..1"| ADDRESS
    APP_USER -->|"1 to 0..*"| AUTHORITY
    APP_USER -->|"1 to 0..*"| REFRESH_TOKEN
    APP_USER -->|"1 to 0..*"| CUSTOMER_ORDER
    GUEST_USER -->|"1 to 0..*"| CUSTOMER_ORDER
    PAYMENT <-->|"0..1 to 0..1"| CUSTOMER_ORDER
    CUSTOMER_ORDER -->|"1 to 0..*"| ORDER_ITEM
    PRODUCT -->|"1 to 0..*"| ORDER_ITEM
    INVENTORY -->|"1 to 0..*"| PRODUCT
    PRODUCT -->|"1 to 0..*"| PRODUCT_CATEGORY
    PRODUCT -->|"1 to 0..*"| CART_ITEM
    CART -->|"1 to 0..*"| CART_ITEM
    PRODUCT -->|"1 to 0..*"| REVIEW
    APP_USER -->|"1 to 0..*"| REVIEW
    GUEST_USER -->|"1 to 0..*"| REVIEW

    classDef identity fill:#e8f2ff,stroke:#2563eb,stroke-width:1.5px,color:#111827
    classDef catalog fill:#ecfdf3,stroke:#16a34a,stroke-width:1.5px,color:#111827
    classDef shopping fill:#fff7ed,stroke:#ea580c,stroke-width:1.5px,color:#111827
    classDef important fill:#fef2f2,stroke:#dc2626,stroke-width:1.5px,color:#111827

    class APP_USER,GUEST_USER,PROFILE,ADDRESS,AUTHORITY,REFRESH_TOKEN identity
    class PRODUCT,PRODUCT_CATEGORY,INVENTORY,REVIEW catalog
    class CART,CART_ITEM,CUSTOMER_ORDER,ORDER_ITEM shopping
    class PAYMENT important
```
