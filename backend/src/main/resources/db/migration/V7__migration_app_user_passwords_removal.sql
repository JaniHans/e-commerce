INSERT INTO password_credential (
    id,
    hashed_password,
    user_id,
    created_at,
    deleted_at
)
SELECT gen_random_uuid(),
       u.hashed_password,
       u.id,
       COALESCE(u.created_at, CURRENT_TIMESTAMP),
       u.deleted_at
FROM app_user u
WHERE u.hashed_password IS NOT NULL
    AND NOT EXISTS (
        SELECT 1
        FROM password_credential pc
        WHERE pc.user_id = u.id
);
ALTER TABLE app_user
    DROP COLUMN hashed_password;