-- product.id was created in V1 without generation; JPA catalog inserts need a sequence
CREATE SEQUENCE IF NOT EXISTS product_id_seq START WITH 1 INCREMENT BY 1;
ALTER TABLE product ALTER COLUMN id SET DEFAULT nextval('product_id_seq');
SELECT setval(
    'product_id_seq',
    COALESCE((SELECT MAX(id) FROM product), 0)::bigint + 1,
    false
);
