-- AUTH-02: long-lived refresh tokens issued at Google sign-in, rotated on every refresh, revoked on logout.
-- Only a SHA-256 hash of each token is stored, so a database leak does not hand out working tokens.
CREATE TABLE refresh_token (
  id          CHAR(36)   NOT NULL,
  user_id     CHAR(36)   NOT NULL,
  token_hash  CHAR(64)   NOT NULL,
  expires_at  TIMESTAMP  NOT NULL,
  revoked_at  TIMESTAMP  NULL DEFAULT NULL,
  created_at  TIMESTAMP  DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_refresh_token_hash (token_hash),
  KEY idx_refresh_token_user (user_id),
  CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;
