-- Leaders land on the Executive overview page (placeholder in release 1); replaces 'reports' from V5.
UPDATE designation SET home_view = 'overview' WHERE code IN ('CEO', 'COO', 'CTO');
