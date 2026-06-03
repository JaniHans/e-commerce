ALTER TABLE app_user
ADD CONSTRAINT fk_authority_id FOREIGN KEY (authority_id) REFERENCES authority (id, google_authorized, role, user_id);
