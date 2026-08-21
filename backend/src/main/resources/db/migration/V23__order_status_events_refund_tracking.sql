-- Order management: refunded payments, status timeline, tracking, admin list index.
-- Timeline stays off encrypted PII columns so list filters remain on created_at/status.

ALTER TABLE customer_order
    ADD COLUMN tracking_number VARCHAR(64) NULL;

ALTER TABLE payment DROP CONSTRAINT chk_payment_status;
ALTER TABLE payment
    ADD CONSTRAINT chk_payment_status CHECK (
        status IN ('pending', 'succeeded', 'failed', 'refunded')
    );

CREATE SEQUENCE IF NOT EXISTS order_status_event_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE order_status_event
(
    id          NUMERIC(38, 0) NOT NULL DEFAULT nextval('order_status_event_id_seq'),
    order_id    NUMERIC(38, 0) NOT NULL,
    status      VARCHAR(32)    NOT NULL,
    occurred_at TIMESTAMP      NOT NULL,
    actor       VARCHAR(16)    NOT NULL,
    note        VARCHAR(255)   NULL,
    CONSTRAINT pk_order_status_event PRIMARY KEY (id),
    CONSTRAINT fk_order_status_event_order
        FOREIGN KEY (order_id) REFERENCES customer_order (id),
    CONSTRAINT chk_order_status_event_status CHECK (
        status IN ('pending', 'paid', 'shipped', 'delivered', 'cancelled')
    ),
    CONSTRAINT chk_order_status_event_actor CHECK (
        actor IN ('USER', 'ADMIN', 'SYSTEM')
    )
);

CREATE INDEX idx_order_status_event_order_occurred
    ON order_status_event (order_id, occurred_at);

CREATE INDEX idx_customer_order_status_created_at
    ON customer_order (status, created_at);

INSERT INTO order_status_event (order_id, status, occurred_at, actor)
SELECT id, 'pending', created_at, 'SYSTEM'
FROM customer_order;

INSERT INTO order_status_event (order_id, status, occurred_at, actor)
SELECT id, status, updated_at, 'SYSTEM'
FROM customer_order
WHERE status <> 'pending';
