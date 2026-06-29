CREATE TABLE two_factor_credential
(
    id                UUID         NOT NULL,
    user_id           UUID         NOT NULL,
    type              VARCHAR(50)  NOT NULL,
    secret_ciphertext VARCHAR(512) NOT NULL,
    enabled           BOOLEAN      NOT NULL,
    verified_at       TIMESTAMP,
    created_at        TIMESTAMP    NOT NULL,
    updated_at        TIMESTAMP,
    disabled_at       TIMESTAMP,
    CONSTRAINT pk_two_factor_credential PRIMARY KEY (id)
);

ALTER TABLE two_factor_credential
    ADD CONSTRAINT fk_two_factor_credential_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE two_factor_credential
    ADD CONSTRAINT uc_two_factor_credential_user_type
    UNIQUE (user_id, type);
