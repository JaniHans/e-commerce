-- Flatten category model: drop unused parent hierarchy, seed default candle-shop categories.

ALTER TABLE product_category
    DROP CONSTRAINT IF EXISTS fk_product_category_parent;

ALTER TABLE product_category
    DROP COLUMN IF EXISTS parent_id;

INSERT INTO product_category (name, created_at)
VALUES ('Candles', NOW()), ('Decorations', NOW())
ON CONFLICT (name) DO NOTHING;
