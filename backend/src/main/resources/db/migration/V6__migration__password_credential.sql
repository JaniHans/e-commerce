CREATE TABLE password_credential
(
    id              UUID         NOT NULL,
    hashed_password VARCHAR(255) NOT NULL,
    user_id         UUID,
    created_at      TIMESTAMP,
    deleted_at      TIMESTAMP,
    CONSTRAINT pk_password_credential PRIMARY KEY (id)
);

ALTER TABLE password_credential
    ADD CONSTRAINT fk_password_credential_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE password_credential
    ADD CONSTRAINT uc_password_credential_user
    UNIQUE (user_id);
