ALTER TABLE app_user
    ADD CONSTRAINT uc_app_user_email
    UNIQUE (email)