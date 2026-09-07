ALTER TABLE app_user
    DROP CONSTRAINT IF EXISTS uc_app_user_email;

ALTER TABLE app_user
    ALTER COLUMN email TYPE VARCHAR(1024),
    ADD COLUMN email_lookup_hash VARCHAR(64);

CREATE UNIQUE INDEX ux_app_user_email_lookup_hash
    ON app_user (email_lookup_hash)
    WHERE email_lookup_hash IS NOT NULL;

ALTER TABLE "oauth-identity"
    ALTER COLUMN email_at_link_time TYPE VARCHAR(1024);
