-- Buyer reviews are public immediately. Promote leftover pending rows and
-- rebuild denormalized product averages from approved reviews only.

UPDATE review
SET moderation_status = 'approved'
WHERE moderation_status = 'pending';

UPDATE product p
SET
    rating_avg = agg.avg_rating,
    rating_count = agg.cnt
FROM (
    SELECT
        product_id,
        ROUND(AVG(rating)::numeric, 1) AS avg_rating,
        COUNT(*)::integer AS cnt
    FROM review
    WHERE moderation_status = 'approved'
    GROUP BY product_id
) agg
WHERE p.id = agg.product_id;

UPDATE product p
SET
    rating_avg = 0,
    rating_count = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM review r
    WHERE r.product_id = p.id
      AND r.moderation_status = 'approved'
);
