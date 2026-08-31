-- Review moderation. Existing rows stay publicly visible (approved).
-- Application creates new reviews as pending; this default only backfills current data.

ALTER TABLE review
    ADD COLUMN moderation_status VARCHAR(16) NOT NULL DEFAULT 'approved';

ALTER TABLE review
    ADD CONSTRAINT ck_review_moderation_status
        CHECK (moderation_status IN ('pending', 'approved', 'rejected'));

CREATE INDEX idx_review_moderation_status ON review (moderation_status);

CREATE INDEX idx_review_product_moderation ON review (product_id, moderation_status);
