-- Guest + persistent (logged-in) shopping carts.
-- Orphan V1 carts have no owner columns; clear them before XOR/CHECK constraints apply.
DELETE FROM cart_item;
DELETE FROM cart;

CREATE SEQUENCE IF NOT EXISTS cart_id_seq START WITH 1 INCREMENT BY 1;
ALTER TABLE cart ALTER COLUMN id SET DEFAULT nextval('cart_id_seq');
SELECT setval(
    'cart_id_seq',
    COALESCE((SELECT MAX(id) FROM cart), 0)::bigint + 1,
    false
);

ALTER TABLE cart_item ALTER COLUMN id SET DEFAULT nextval('cart_item_seq');
SELECT setval(
    'cart_item_seq',
    COALESCE((SELECT MAX(id) FROM cart_item), 0)::bigint + 1,
    false
);

ALTER TABLE cart
    ADD COLUMN user_id UUID NULL,
    ADD COLUMN guest_token UUID NULL,
    ADD COLUMN created_at TIMESTAMP NULL,
    ADD COLUMN updated_at TIMESTAMP NULL,
    ADD COLUMN expires_at TIMESTAMP NULL;

ALTER TABLE cart
    ADD CONSTRAINT fk_cart_on_app_user
        FOREIGN KEY (user_id) REFERENCES app_user (id);

ALTER TABLE cart
    ADD CONSTRAINT chk_cart_owner_xor
        CHECK (
            (user_id IS NOT NULL AND guest_token IS NULL)
                OR (user_id IS NULL AND guest_token IS NOT NULL)
        );

CREATE UNIQUE INDEX uq_cart_user_id
    ON cart (user_id)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_cart_guest_token
    ON cart (guest_token)
    WHERE guest_token IS NOT NULL;

CREATE UNIQUE INDEX uq_cart_item_cart_product
    ON cart_item (cart_id, product_id);
