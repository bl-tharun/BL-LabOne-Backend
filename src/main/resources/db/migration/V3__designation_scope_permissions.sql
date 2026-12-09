-- ORG-03: store scope_level and permissions JSON on designation so nrank is used only for seniority.

ALTER TABLE designation
  ADD COLUMN scope_level VARCHAR(40) NOT NULL DEFAULT 'OWN',
  ADD COLUMN permissions JSON NULL;

UPDATE designation
   SET scope_level = 'ORG',
       permissions = JSON_ARRAY(
         'MANAGE_LOCATIONS',
         'MANAGE_COE_LABS',
         'MANAGE_PEOPLE',
         'MANAGE_PROJECTS',
         'ADD_TASKS',
         'ASSIGN_TASKS',
         'UPDATE_TASK_STATUS',
         'REVIEW_TASKS',
         'APPROVE_TIMESHEETS',
         'VIEW_REPORTS',
         'VIEW_AUDIT_LOG'
       )
 WHERE code = 'CEO';

UPDATE designation
   SET scope_level = 'ORG_BY_LOCATION',
       permissions = JSON_ARRAY(
         'MANAGE_LOCATIONS',
         'MANAGE_PEOPLE',
         'MANAGE_PROJECTS',
         'ADD_TASKS',
         'ASSIGN_TASKS',
         'UPDATE_TASK_STATUS',
         'REVIEW_TASKS',
         'APPROVE_TIMESHEETS',
         'VIEW_REPORTS',
         'VIEW_AUDIT_LOG'
       )
 WHERE code = 'COO';

UPDATE designation
   SET scope_level = 'BELOW_CTO',
       permissions = JSON_ARRAY(
         'MANAGE_COE_LABS',
         'MANAGE_PEOPLE',
         'MANAGE_PROJECTS',
         'ADD_TASKS',
         'ASSIGN_TASKS',
         'UPDATE_TASK_STATUS',
         'REVIEW_TASKS',
         'APPROVE_TIMESHEETS',
         'VIEW_REPORTS',
         'VIEW_AUDIT_LOG'
       )
 WHERE code = 'CTO';

UPDATE designation
   SET scope_level = 'COE_LAB_AND_REPORTING_LINE',
       permissions = JSON_ARRAY(
         'MANAGE_PEOPLE',
         'MANAGE_PROJECTS',
         'ADD_TASKS',
         'ASSIGN_TASKS',
         'UPDATE_TASK_STATUS',
         'REVIEW_TASKS',
         'APPROVE_TIMESHEETS',
         'VIEW_REPORTS',
         'VIEW_AUDIT_LOG'
       )
 WHERE code IN ('COE_HEAD', 'ASST_PRACTICE_HEAD');

UPDATE designation
   SET scope_level = 'REPORTING_LINE',
       permissions = JSON_ARRAY(
         'MANAGE_PROJECTS',
         'ADD_TASKS',
         'ASSIGN_TASKS',
         'UPDATE_TASK_STATUS',
         'REVIEW_TASKS',
         'APPROVE_TIMESHEETS',
         'VIEW_REPORTS',
         'VIEW_AUDIT_LOG'
       )
 WHERE code = 'ENG_LEAD';

UPDATE designation
   SET scope_level = 'TEAM_AND_LED_PROJECTS',
       logs_time = 1,
       permissions = JSON_ARRAY(
         'ADD_TASKS',
         'ASSIGN_TASKS',
         'UPDATE_TASK_STATUS',
         'REVIEW_TASKS',
         'LOG_TIMESHEET',
         'APPROVE_TIMESHEETS',
         'VIEW_REPORTS'
       )
 WHERE code = 'MODULE_LEAD';

UPDATE designation
   SET scope_level = 'OWN',
       permissions = JSON_ARRAY(
         'UPDATE_TASK_STATUS',
         'LOG_TIMESHEET',
         'VIEW_REPORTS'
       )
 WHERE code IN ('SSE', 'SE', 'ASE');

UPDATE designation SET permissions = JSON_ARRAY() WHERE permissions IS NULL;

ALTER TABLE designation
  MODIFY COLUMN permissions JSON NOT NULL;
