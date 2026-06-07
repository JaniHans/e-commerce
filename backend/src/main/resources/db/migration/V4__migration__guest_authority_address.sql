ALTER TABLE address
    ADD COLUMN phone_number VARCHAR(255);

ALTER TABLE guest_user
    ADD COLUMN authority_id UUID;

ALTER TABLE guest_user
    ADD CONSTRAINT fk_guest_user_authority
    FOREIGN KEY (authority_id)
    REFERENCES authority (id);

ALTER TABLE guest_user
    ADD CONSTRAINT uc_guest_user_authority UNIQUE (authority_id);

ALTER TABLE authority
    DROP CONSTRAINT IF EXISTS fk_authority_on_user;

ALTER TABLE authority
    DROP COLUMN IF EXISTS user_id;
