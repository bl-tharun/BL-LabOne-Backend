ALTER TABLE audit_log DROP FOREIGN KEY fk_2;
ALTER TABLE audit_log ADD CONSTRAINT fk_audit_subject FOREIGN KEY (subject_user_id) REFERENCES app_user (id) ON DELETE SET NULL;
