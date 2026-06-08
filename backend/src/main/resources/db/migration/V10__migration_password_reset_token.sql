CREATE TABLE password_reset_token
(
    id                UUID         NOT NULL,
    user_id           UUID         NOT NULL,
    token_hash        VARCHAR(255) NOT NULL,
    created_at        TIMESTAMP    NOT NULL,
    expires_at        TIMESTAMP    NOT NULL,
    used_at           TIMESTAMP,
    requested_ip_hash VARCHAR(255),
    user_agent_hash   VARCHAR(255),
    CONSTRAINT pk_password_reset_token PRIMARY KEY (id)
);

ALTER TABLE password_reset_token
    ADD CONSTRAINT fk_password_reset_token_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE password_reset_token
    ADD CONSTRAINT uc_password_reset_token_hash
    UNIQUE (token_hash);
