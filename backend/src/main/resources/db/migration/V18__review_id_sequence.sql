-- review.id was created in V1 without generation; JPA review inserts need a sequence
CREATE SEQUENCE IF NOT EXISTS review_id_seq START WITH 1 INCREMENT BY 1;
ALTER TABLE review ALTER COLUMN id SET DEFAULT nextval('review_id_seq');
SELECT setval(
    'review_id_seq',
    COALESCE((SELECT MAX(id) FROM review), 0)::bigint + 1,
    false
);
