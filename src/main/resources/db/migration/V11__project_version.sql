-- Optimistic locking for projects: an update based on an old copy is refused with 409 instead of overwriting newer changes.
ALTER TABLE project ADD COLUMN version INT NOT NULL DEFAULT 0;
