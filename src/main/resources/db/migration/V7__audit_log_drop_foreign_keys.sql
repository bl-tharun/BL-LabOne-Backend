-- audit_log is append-only and must outlive the rows it describes (NFR-06), so actor_id and
-- subject_user_id are plain ids without foreign keys. Their indexes (fk_1, ix_audit_subject) stay.
ALTER TABLE audit_log DROP FOREIGN KEY fk_1;
ALTER TABLE audit_log DROP FOREIGN KEY fk_2;
