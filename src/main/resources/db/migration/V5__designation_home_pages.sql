-- AUTH-03, ORG-03, US-01: each designation lands on its own page after sign-in; GET /me returns this as homePage.
-- Values are page keys the frontend maps to routes. Leadership dashboards are not in release 1, so leaders land on
-- the nearest working screen; a later migration moves them to their overview page.

UPDATE designation SET home_view = 'reports'   WHERE code IN ('CEO', 'COO', 'CTO');
UPDATE designation SET home_view = 'approvals' WHERE code IN ('COE_HEAD', 'ASST_PRACTICE_HEAD', 'ENG_LEAD');
UPDATE designation SET home_view = 'my-day'    WHERE code IN ('MODULE_LEAD', 'SSE', 'SE', 'ASE');
