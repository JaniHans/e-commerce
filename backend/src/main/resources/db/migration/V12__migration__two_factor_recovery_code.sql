CREATE TABLE two_factor_recovery_code
(
    id         UUID         NOT NULL,
    user_id    UUID         NOT NULL,
    code_hash  VARCHAR(255) NOT NULL,
    used_at    TIMESTAMP,
    created_at TIMESTAMP    NOT NULL,
    CONSTRAINT pk_two_factor_recovery_code PRIMARY KEY (id)
);

ALTER TABLE two_factor_recovery_code
    ADD CONSTRAINT fk_two_factor_recovery_code_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE two_factor_recovery_code
    ADD CONSTRAINT uc_two_factor_recovery_code_hash
    UNIQUE (code_hash);
