-- Helpfulness ranking for product reviews.
-- review.helpful_count is a denormalized counter and is authoritative for sorting.
-- review_helpful_vote is authoritative for "did this account already vote", which keeps
-- the counter rebuildable from the vote rows.
ALTER TABLE review ADD COLUMN IF NOT EXISTS helpful_count INTEGER NOT NULL DEFAULT 0;

CREATE SEQUENCE IF NOT EXISTS review_helpful_vote_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE review_helpful_vote
(
    id            NUMERIC(38, 0)              NOT NULL DEFAULT nextval('review_helpful_vote_id_seq'),
    review_id     NUMERIC(38, 0)              NOT NULL,
    voter_user_id UUID                        NOT NULL,
    created_at    TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT pk_review_helpful_vote PRIMARY KEY (id),
    CONSTRAINT uq_review_helpful_vote UNIQUE (review_id, voter_user_id),
    CONSTRAINT fk_review_helpful_vote_on_review FOREIGN KEY (review_id) REFERENCES review (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_helpful_vote_on_app_user FOREIGN KEY (voter_user_id) REFERENCES app_user (id)
);

-- The trailing id keeps pagination stable when two reviews share a sort key.
CREATE INDEX idx_review_product_helpful ON review (product_id, helpful_count DESC, id DESC);
CREATE INDEX idx_review_product_created ON review (product_id, created_at DESC, id DESC);
CREATE INDEX idx_review_helpful_vote_voter ON review_helpful_vote (voter_user_id);
