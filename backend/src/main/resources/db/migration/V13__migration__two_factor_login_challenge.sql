CREATE TABLE two_factor_login_challenge
(
    id             UUID         NOT NULL,
    user_id        UUID         NOT NULL,
    challenge_hash VARCHAR(255) NOT NULL,
    created_at     TIMESTAMP    NOT NULL,
    expires_at     TIMESTAMP    NOT NULL,
    consumed_at    TIMESTAMP,
    failure_count  INTEGER      NOT NULL,
    CONSTRAINT pk_two_factor_login_challenge PRIMARY KEY (id)
);

ALTER TABLE two_factor_login_challenge
    ADD CONSTRAINT fk_two_factor_login_challenge_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE two_factor_login_challenge
    ADD CONSTRAINT uc_two_factor_login_challenge_hash
    UNIQUE (challenge_hash);
