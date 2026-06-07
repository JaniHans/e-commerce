ALTER TABLE app_user
    ADD COLUMN authority_id UUID;

ALTER TABLE app_user
    ADD CONSTRAINT fk_app_user_authority /** add a contstarint named like this **/
    FOREIGN KEY (authority_id) /** the referenced authoity row must exist**/
    REFERENCES authority (id);

ALTER TABLE app_user
    ADD CONSTRAINT uc_app_user_authority UNIQUE (authority_id); /** the same authority row cannot be reused by multiple users **/