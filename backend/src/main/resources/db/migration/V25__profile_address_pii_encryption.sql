-- Profile and saved-address PII at rest: EncryptedStringUserType ciphertext (v1:)
-- plus dual-read of legacy plaintext. Same width as order snapshots (V20) and guest_user (V24).

ALTER TABLE profile

    ALTER COLUMN first_name TYPE VARCHAR(1024);

ALTER TABLE profile
    ALTER COLUMN last_name TYPE VARCHAR(1024);

ALTER TABLE address
    ALTER COLUMN street TYPE VARCHAR(1024);

ALTER TABLE address
    ALTER COLUMN city TYPE VARCHAR(1024);

ALTER TABLE address
    ALTER COLUMN state TYPE VARCHAR(1024);

ALTER TABLE address
    ALTER COLUMN zip_code TYPE VARCHAR(1024);

ALTER TABLE address
    ALTER COLUMN country TYPE VARCHAR(1024);

ALTER TABLE address
    ALTER COLUMN phone_number TYPE VARCHAR(1024);

