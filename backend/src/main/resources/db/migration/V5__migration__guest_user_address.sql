ALTER TABLE guest_user
    ADD COLUMN address_id NUMERIC(38, 0);

ALTER TABLE guest_user
    ADD CONSTRAINT fk_guest_user_address
    FOREIGN KEY (address_id)
    REFERENCES address (id);

ALTER TABLE guest_user
    ADD CONSTRAINT uc_guest_user_address UNIQUE (address_id);
