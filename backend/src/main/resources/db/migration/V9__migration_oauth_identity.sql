CREATE TABLE "oauth-identity"
(
    id                 UUID         NOT NULL,
    provider           VARCHAR(255) NOT NULL,
    provider_subject   VARCHAR(255) NOT NULL,
    email_at_link_time VARCHAR(255),
    email_verified     BOOLEAN      NOT NULL,
    linked_at          TIMESTAMP    NOT NULL,
    user_id            UUID         NOT NULL,
    CONSTRAINT pk_oauth_identity PRIMARY KEY (id)
);

ALTER TABLE "oauth-identity"
    ADD CONSTRAINT fk_oauth_identity_user
    FOREIGN KEY (user_id)
    REFERENCES app_user (id);

ALTER TABLE "oauth-identity"
    ADD CONSTRAINT uc_oauth_identity_provider_subject
    UNIQUE (provider, provider_subject);
