-- V3 was edited after it had already run on the deployed database (Flyway checksum mismatch).
-- V3 is restored as it ran there; its later change, Module Lead logging time, moves here.
UPDATE designation SET logs_time = 1 WHERE code = 'MODULE_LEAD';
