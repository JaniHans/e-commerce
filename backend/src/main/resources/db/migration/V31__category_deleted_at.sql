-- Soft-delete for categories. V30 is reserved for SC-17 product image variants.
-- Partial unique index lets a name be reused after the previous row is soft-deleted.

ALTER TABLE product_category
    ADD COLUMN deleted_at TIMESTAMP WITHOUT TIME ZONE;

ALTER TABLE product_category
    DROP CONSTRAINT IF EXISTS uc_product_category_name;

CREATE UNIQUE INDEX uq_product_category_name_active
    ON product_category (name)
    WHERE deleted_at IS NULL;
