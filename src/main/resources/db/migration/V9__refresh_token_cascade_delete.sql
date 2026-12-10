-- Deleting a user also deletes their refresh tokens, so a user who has signed in can still be deleted.
ALTER TABLE refresh_token DROP FOREIGN KEY fk_refresh_token_user;
ALTER TABLE refresh_token
  ADD CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE;
