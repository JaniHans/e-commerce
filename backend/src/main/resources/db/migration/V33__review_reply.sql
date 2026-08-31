-- Store-staff comments on a product, and replies to a customer review.
-- review_id is null for a product-level comment; set when the row answers one review.

CREATE SEQUENCE IF NOT EXISTS review_reply_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE review_reply
(
    id              NUMERIC(38, 0) NOT NULL DEFAULT nextval('review_reply_id_seq'),
    product_id      NUMERIC(38, 0) NOT NULL,
    review_id       NUMERIC(38, 0),
    author_user_id  UUID           NOT NULL,
    body            VARCHAR(2000)  NOT NULL,
    created_at      TIMESTAMP      NOT NULL,
    deleted_at      TIMESTAMP,
    CONSTRAINT pk_review_reply PRIMARY KEY (id),
    CONSTRAINT fk_review_reply_on_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_review_reply_on_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_reply_on_author FOREIGN KEY (author_user_id) REFERENCES app_user (id)
);

CREATE INDEX idx_review_reply_review ON review_reply (review_id, created_at);
CREATE INDEX idx_review_reply_product_open ON review_reply (product_id, created_at)
    WHERE review_id IS NULL AND deleted_at IS NULL;
