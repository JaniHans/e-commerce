-- Guest confirm cookie: SHA-256 hash of a random transport token (not the sequential order id).
-- Guest PII at rest: EncryptedStringUserType ciphertext (v1:) plus dual-read of legacy plaintext.

ALTER TABLE customer_order
    ADD COLUMN checkout_access_token_hash VARCHAR(64) NULL;

ALTER TABLE guest_user
    ALTER COLUMN email TYPE VARCHAR(1024);

ALTER TABLE guest_user
    ALTER COLUMN first_name TYPE VARCHAR(1024);

ALTER TABLE guest_user
    ALTER COLUMN last_name TYPE VARCHAR(1024);
