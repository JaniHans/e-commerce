-- Fulfilment-time delivery window chosen by an admin when marking an order shipped.

ALTER TABLE customer_order
    ADD COLUMN estimated_delivery_window VARCHAR(32);

ALTER TABLE customer_order
    ADD CONSTRAINT ck_customer_order_delivery_window CHECK (
        estimated_delivery_window IS NULL
        OR estimated_delivery_window IN ('1-3 days', '4-6 days', '1 week')
    );
