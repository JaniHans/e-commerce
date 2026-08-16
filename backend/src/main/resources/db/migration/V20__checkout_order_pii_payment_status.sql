-- SC-8.0 checkout: order lifecycle columns, PII snapshot tables, payment status as VARCHAR.
-- PII stays out of customer_order so SC-10.0 filters (status, created_at) never hit encrypted columns.
-- Column widths are encryption-ready (SC-11.0 AES-GCM ciphertext); 8.0 stores plaintext via NoOp converter.

DELETE FROM order_item
WHERE order_id IN (
    SELECT id FROM customer_order WHERE user_id IS NULL AND guest_user_id IS NULL
);
DELETE FROM customer_order
WHERE user_id IS NULL AND guest_user_id IS NULL;

ALTER TABLE customer_order ALTER COLUMN id SET DEFAULT nextval('customer_order_seq');
SELECT setval(
    'customer_order_seq',
    COALESCE((SELECT MAX(id) FROM customer_order), 0)::bigint + 1,
    false
);

ALTER TABLE order_item ALTER COLUMN id SET DEFAULT nextval('order_item_seq');
SELECT setval(
    'order_item_seq',
    COALESCE((SELECT MAX(id) FROM order_item), 0)::bigint + 1,
    false
);

CREATE SEQUENCE IF NOT EXISTS payment_id_seq START WITH 1 INCREMENT BY 1;
ALTER TABLE payment ALTER COLUMN id SET DEFAULT nextval('payment_id_seq');
SELECT setval(
    'payment_id_seq',
    COALESCE((SELECT MAX(id) FROM payment), 0)::bigint + 1,
    false
);

ALTER TABLE customer_order
    ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'pending',
    ADD COLUMN created_at TIMESTAMP NULL,
    ADD COLUMN updated_at TIMESTAMP NULL,
    ADD COLUMN shipping_method VARCHAR(32) NULL,
    ADD COLUMN shipping_amount DECIMAL(19, 2) NOT NULL DEFAULT 0;

UPDATE customer_order
SET created_at = COALESCE(created_at, NOW()),
    updated_at = COALESCE(updated_at, NOW()),
    shipping_method = COALESCE(shipping_method, 'standard');

ALTER TABLE customer_order
    ALTER COLUMN created_at SET NOT NULL,
    ALTER COLUMN updated_at SET NOT NULL,
    ALTER COLUMN shipping_method SET NOT NULL;

ALTER TABLE customer_order
    ADD CONSTRAINT chk_customer_order_owner_xor CHECK (
        (user_id IS NOT NULL AND guest_user_id IS NULL)
            OR (user_id IS NULL AND guest_user_id IS NOT NULL)
    );

ALTER TABLE customer_order
    ADD CONSTRAINT chk_customer_order_status CHECK (
        status IN ('pending', 'paid', 'shipped', 'delivered', 'cancelled')
    );

CREATE INDEX idx_customer_order_user_created_at
    ON customer_order (user_id, created_at);

CREATE SEQUENCE IF NOT EXISTS order_customer_details_id_seq START WITH 1 INCREMENT BY 1;
CREATE TABLE order_customer_details
(
    id         NUMERIC(38, 0) NOT NULL DEFAULT nextval('order_customer_details_id_seq'),
    order_id   NUMERIC(38, 0) NOT NULL,
    email      VARCHAR(1024)  NOT NULL,
    first_name VARCHAR(1024)  NOT NULL,
    last_name  VARCHAR(1024)  NOT NULL,
    phone      VARCHAR(1024)  NOT NULL,
    CONSTRAINT pk_order_customer_details PRIMARY KEY (id),
    CONSTRAINT uq_order_customer_details_order UNIQUE (order_id),
    CONSTRAINT fk_order_customer_details_order
        FOREIGN KEY (order_id) REFERENCES customer_order (id)
);

CREATE SEQUENCE IF NOT EXISTS order_shipping_address_id_seq START WITH 1 INCREMENT BY 1;
CREATE TABLE order_shipping_address
(
    id          NUMERIC(38, 0) NOT NULL DEFAULT nextval('order_shipping_address_id_seq'),
    order_id    NUMERIC(38, 0) NOT NULL,
    street      VARCHAR(1024)  NOT NULL,
    city        VARCHAR(1024)  NOT NULL,
    state       VARCHAR(1024)  NULL,
    postal_code VARCHAR(1024)  NOT NULL,
    country     VARCHAR(1024)  NOT NULL,
    phone       VARCHAR(1024)  NOT NULL,
    CONSTRAINT pk_order_shipping_address PRIMARY KEY (id),
    CONSTRAINT uq_order_shipping_address_order UNIQUE (order_id),
    CONSTRAINT fk_order_shipping_address_order
        FOREIGN KEY (order_id) REFERENCES customer_order (id)
);

ALTER TABLE payment
    ALTER COLUMN status DROP DEFAULT;

ALTER TABLE payment
    ALTER COLUMN status TYPE VARCHAR(32)
    USING (
        CASE
            WHEN status IS TRUE THEN 'succeeded'
            WHEN status IS FALSE THEN 'pending'
            ELSE 'pending'
        END
    );

ALTER TABLE payment
    ALTER COLUMN status SET DEFAULT 'pending',
    ALTER COLUMN status SET NOT NULL,
    ADD COLUMN provider_reference VARCHAR(1024) NULL;

ALTER TABLE payment
    ADD CONSTRAINT chk_payment_status CHECK (
        status IN ('pending', 'succeeded', 'failed')
    );
