-- Single image per product: move object key onto product, drop product_image.

ALTER TABLE product
    ADD COLUMN IF NOT EXISTS image_object_key VARCHAR(512);

UPDATE product p
SET image_object_key = sub.object_key
FROM (
    SELECT DISTINCT ON (product_id)
        product_id,
        object_key
    FROM product_image
    WHERE deleted_at IS NULL
    ORDER BY product_id, is_primary DESC, sort_order ASC, id ASC
) sub
WHERE p.id = sub.product_id
  AND p.image_object_key IS NULL;

DROP INDEX IF EXISTS idx_product_image_product_id;
DROP TABLE IF EXISTS product_image;
