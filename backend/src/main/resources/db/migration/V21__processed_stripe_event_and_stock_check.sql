-- SC-9.1: Stripe webhook idempotency and non-negative catalog stock.
-- Inventory hold uses product.stock_quantity; no separate reservation table.

CREATE SEQUENCE IF NOT EXISTS processed_stripe_event_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE processed_stripe_event
(
    id           NUMERIC(38, 0) NOT NULL DEFAULT nextval('processed_stripe_event_id_seq'),
    event_id     VARCHAR(255)   NOT NULL,
    event_type   VARCHAR(128)   NOT NULL,
    processed_at TIMESTAMP      NOT NULL,
    CONSTRAINT pk_processed_stripe_event PRIMARY KEY (id),
    CONSTRAINT uq_processed_stripe_event_event_id UNIQUE (event_id)
);

ALTER TABLE product
    ADD CONSTRAINT chk_product_stock_quantity_non_negative CHECK (stock_quantity >= 0);
