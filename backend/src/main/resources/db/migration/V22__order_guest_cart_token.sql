-- SC-12.0: persist guest cart token on the order so webhook/expiry/cancel
-- can restore the anonymous cart without the browser cookie.

ALTER TABLE customer_order
    ADD COLUMN guest_cart_token UUID NULL;

CREATE INDEX idx_customer_order_guest_cart_token
    ON customer_order (guest_cart_token)
    WHERE guest_cart_token IS NOT NULL;
