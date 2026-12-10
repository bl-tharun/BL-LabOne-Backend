-- BLO-06 · V1: baseline of the schema already built by hand on TiDB Cloud (labone_db, dumped 2026-12-07), D-37.
-- The live database is baselined at version 1 and never runs this file; new databases (CI, staging, production) do.
-- Keep it identical to that dump (schema and reference data): change anything only in a new V<n> file.
--
-- Differences from docs/design/schema-draft-postgres.sql, all on purpose or fixed later:
-- * No CHECK constraints and no triggers: every rule lives in the services (CLAUDE.md, "Rules the database no
--   longer enforces").
-- * Foreign keys have no ON DELETE action (RESTRICT): rows are deactivated, not deleted.
-- * utf8mb4_bin collation everywhere, so email uniqueness is case-sensitive: services lower-case emails.
-- * designation.nrank (not rank: RANK is a reserved word in MySQL 8) is the seniority number.

CREATE TABLE designation (
  code       VARCHAR(40)  NOT NULL,
  name       VARCHAR(120) NOT NULL,
  nrank      SMALLINT     NOT NULL,
  home_view  VARCHAR(80)  NOT NULL,
  logs_time  TINYINT(1)   NOT NULL DEFAULT '0',
  PRIMARY KEY (code) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY name (name)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE location (
  id          CHAR(36)     NOT NULL,
  code        VARCHAR(20)  NOT NULL,
  name        VARCHAR(120) NOT NULL,
  kind        VARCHAR(160) DEFAULT NULL,
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY code (code),
  UNIQUE KEY name (name)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

-- fk_coe_head is added after app_user exists
CREATE TABLE coe_lab (
  id            CHAR(36)     NOT NULL,
  code          VARCHAR(40)  NOT NULL,
  name          VARCHAR(120) NOT NULL,
  university    VARCHAR(160) NOT NULL,
  location_id   CHAR(36)     NOT NULL,
  head_user_id  CHAR(36)     DEFAULT NULL,
  created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY code (code),
  UNIQUE KEY name (name),
  KEY fk_1 (location_id),
  KEY fk_coe_head (head_user_id),
  CONSTRAINT fk_1 FOREIGN KEY (location_id) REFERENCES location (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE app_user (
  id                CHAR(36)     NOT NULL,
  email             VARCHAR(254) NOT NULL,
  full_name         VARCHAR(160) NOT NULL,
  designation_code  VARCHAR(40)  NOT NULL,
  location_id       CHAR(36)     DEFAULT NULL,
  coe_lab_id        CHAR(36)     DEFAULT NULL,
  base_code         VARCHAR(40)  DEFAULT NULL,
  manager_id        CHAR(36)     DEFAULT NULL,
  qualification     VARCHAR(160) DEFAULT NULL,
  branch            VARCHAR(160) DEFAULT NULL,
  total_exp_months  SMALLINT     DEFAULT NULL,
  bl_exp_months     SMALLINT     DEFAULT NULL,
  joined_on         DATE         DEFAULT NULL,
  capacity_hours    SMALLINT     NOT NULL DEFAULT '40',
  status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
  google_subject    VARCHAR(255) DEFAULT NULL,
  last_login_at     DATETIME     DEFAULT NULL,
  created_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY ix_user_manager (manager_id),
  KEY ix_user_coe (coe_lab_id),
  KEY ix_user_location (location_id),
  KEY ix_user_designation (designation_code),
  KEY ix_user_name_search (full_name),
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY email (email),
  UNIQUE KEY google_subject (google_subject),
  CONSTRAINT fk_1 FOREIGN KEY (designation_code) REFERENCES designation (code),
  CONSTRAINT fk_2 FOREIGN KEY (location_id) REFERENCES location (id),
  CONSTRAINT fk_3 FOREIGN KEY (coe_lab_id) REFERENCES coe_lab (id),
  CONSTRAINT fk_4 FOREIGN KEY (manager_id) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

ALTER TABLE coe_lab ADD CONSTRAINT fk_coe_head FOREIGN KEY (head_user_id) REFERENCES app_user (id);

CREATE TABLE skill (
  id    SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name  VARCHAR(100)      NOT NULL,
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY name (name)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE user_skill (
  user_id      CHAR(36)          NOT NULL,
  skill_id     SMALLINT UNSIGNED NOT NULL,
  level        SMALLINT          NOT NULL,
  verified_by  CHAR(36)          DEFAULT NULL,
  PRIMARY KEY (user_id, skill_id) /*T![clustered_index] CLUSTERED */,
  KEY fk_2 (skill_id),
  KEY fk_3 (verified_by),
  CONSTRAINT fk_1 FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT fk_2 FOREIGN KEY (skill_id) REFERENCES skill (id),
  CONSTRAINT fk_3 FOREIGN KEY (verified_by) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE import_job (
  id             CHAR(36)     NOT NULL,
  file_name      VARCHAR(255) NOT NULL,
  uploaded_by    CHAR(36)     NOT NULL,
  rows_read      INT          NOT NULL DEFAULT '0',
  rows_created   INT          NOT NULL DEFAULT '0',
  rows_updated   INT          NOT NULL DEFAULT '0',
  rows_rejected  INT          NOT NULL DEFAULT '0',
  errors         JSON         DEFAULT NULL,
  created_at     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  KEY fk_1 (uploaded_by),
  CONSTRAINT fk_1 FOREIGN KEY (uploaded_by) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE project (
  id           CHAR(36)     NOT NULL,
  name         VARCHAR(180) NOT NULL,
  type         VARCHAR(20)  NOT NULL DEFAULT 'INTERNAL',
  coe_lab_id   CHAR(36)     DEFAULT NULL,
  lead_id      CHAR(36)     NOT NULL,
  status       VARCHAR(20)  NOT NULL DEFAULT 'PLANNING',
  start_date   DATE         NOT NULL,
  end_date     DATE         NOT NULL,
  description  TEXT         DEFAULT NULL,
  created_by   CHAR(36)     NOT NULL,
  created_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY ix_project_coe (coe_lab_id),
  KEY ix_project_lead (lead_id),
  KEY ix_project_status (status),
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  UNIQUE KEY name (name),
  KEY fk_3 (created_by),
  CONSTRAINT fk_1 FOREIGN KEY (coe_lab_id) REFERENCES coe_lab (id),
  CONSTRAINT fk_2 FOREIGN KEY (lead_id) REFERENCES app_user (id),
  CONSTRAINT fk_3 FOREIGN KEY (created_by) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE project_member (
  project_id          CHAR(36)     NOT NULL,
  user_id             CHAR(36)     NOT NULL,
  role                VARCHAR(100) NOT NULL DEFAULT 'Developer',
  planned_hours_week  SMALLINT     NOT NULL DEFAULT '8',
  added_by            CHAR(36)     DEFAULT NULL,
  added_at            TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (project_id, user_id) /*T![clustered_index] CLUSTERED */,
  KEY ix_member_user (user_id),
  KEY fk_3 (added_by),
  CONSTRAINT fk_1 FOREIGN KEY (project_id) REFERENCES project (id),
  CONSTRAINT fk_2 FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT fk_3 FOREIGN KEY (added_by) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE task (
  id              CHAR(36)      NOT NULL,
  project_id      CHAR(36)      DEFAULT NULL,
  title           VARCHAR(160)  NOT NULL,
  description     TEXT          DEFAULT NULL,
  assignee_id     CHAR(36)      DEFAULT NULL,
  assigned_by     CHAR(36)      DEFAULT NULL,
  assigned_at     DATETIME      DEFAULT NULL,
  status          VARCHAR(20)   NOT NULL DEFAULT 'TODO',
  priority        VARCHAR(10)   NOT NULL DEFAULT 'MEDIUM',
  start_date      DATE          DEFAULT NULL,
  due_date        DATE          NOT NULL,
  estimate_hours  DECIMAL(5,1)  NOT NULL DEFAULT '4.0',
  blocked_reason  TEXT          DEFAULT NULL,
  completed_on    DATE          DEFAULT NULL,
  created_by      CHAR(36)      NOT NULL,
  created_at      TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
  updated_at      TIMESTAMP     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  version         INT           NOT NULL DEFAULT '0',
  KEY ix_task_project_status (project_id, status),
  KEY ix_task_assignee_status (assignee_id, status),
  KEY ix_task_due_status (due_date, status),
  KEY ix_task_unassigned (project_id, assignee_id, status),
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  KEY fk_3 (assigned_by),
  KEY fk_4 (created_by),
  CONSTRAINT fk_1 FOREIGN KEY (project_id) REFERENCES project (id),
  CONSTRAINT fk_2 FOREIGN KEY (assignee_id) REFERENCES app_user (id),
  CONSTRAINT fk_3 FOREIGN KEY (assigned_by) REFERENCES app_user (id),
  CONSTRAINT fk_4 FOREIGN KEY (created_by) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE task_skill (
  task_id   CHAR(36)          NOT NULL,
  skill_id  SMALLINT UNSIGNED NOT NULL,
  PRIMARY KEY (task_id, skill_id) /*T![clustered_index] CLUSTERED */,
  KEY fk_2 (skill_id),
  CONSTRAINT fk_1 FOREIGN KEY (task_id) REFERENCES task (id),
  CONSTRAINT fk_2 FOREIGN KEY (skill_id) REFERENCES skill (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE task_status_history (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  task_id      CHAR(36)        NOT NULL,
  from_status  VARCHAR(20)     DEFAULT NULL,
  to_status    VARCHAR(20)     NOT NULL,
  source       VARCHAR(20)     NOT NULL,
  note         TEXT            DEFAULT NULL,
  changed_by   CHAR(36)        DEFAULT NULL,
  changed_at   TIMESTAMP       DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  KEY ix_task_history_task (task_id, changed_at),
  KEY fk_2 (changed_by),
  CONSTRAINT fk_1 FOREIGN KEY (task_id) REFERENCES task (id),
  CONSTRAINT fk_2 FOREIGN KEY (changed_by) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE timesheet_day (
  id             CHAR(36)     NOT NULL,
  user_id        CHAR(36)     NOT NULL,
  work_date      DATE         NOT NULL,
  status         VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
  total_minutes  INT          NOT NULL DEFAULT '0',
  blockers       TEXT         DEFAULT NULL,
  next_plan      TEXT         DEFAULT NULL,
  summary        TEXT         DEFAULT NULL,
  submitted_at   DATETIME     DEFAULT NULL,
  reviewer_id    CHAR(36)     DEFAULT NULL,
  reviewed_at    DATETIME     DEFAULT NULL,
  review_note    TEXT         DEFAULT NULL,
  created_at     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uq_timesheet_day (user_id, work_date),
  KEY ix_tsday_status_date (status, work_date),
  KEY ix_tsday_date (work_date),
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  KEY fk_2 (reviewer_id),
  CONSTRAINT fk_1 FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT fk_2 FOREIGN KEY (reviewer_id) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE timesheet_entry (
  id                CHAR(36)     NOT NULL,
  timesheet_day_id  CHAR(36)     NOT NULL,
  user_id           CHAR(36)     NOT NULL,
  work_date         DATE         NOT NULL,
  activity_type     VARCHAR(30)  NOT NULL,
  project_id        CHAR(36)     DEFAULT NULL,
  task_id           CHAR(36)     DEFAULT NULL,
  minutes           SMALLINT     NOT NULL,
  work_status       VARCHAR(20)  DEFAULT NULL,
  description       VARCHAR(200) NOT NULL,
  auto_added        TINYINT(1)   NOT NULL DEFAULT '0',
  created_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY ix_entry_user_date (user_id, work_date),
  KEY ix_entry_task (task_id),
  KEY ix_entry_project (project_id, work_date),
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  KEY fk_1 (timesheet_day_id),
  CONSTRAINT fk_1 FOREIGN KEY (timesheet_day_id) REFERENCES timesheet_day (id),
  CONSTRAINT fk_2 FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT fk_3 FOREIGN KEY (project_id) REFERENCES project (id),
  CONSTRAINT fk_4 FOREIGN KEY (task_id) REFERENCES task (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

CREATE TABLE notification (
  id             CHAR(36)     NOT NULL,
  user_id        CHAR(36)     NOT NULL,
  type           VARCHAR(40)  NOT NULL,
  title          VARCHAR(180) NOT NULL,
  body           TEXT         DEFAULT NULL,
  link           VARCHAR(500) DEFAULT NULL,
  email_sent_at  DATETIME     DEFAULT NULL,
  read_at        DATETIME     DEFAULT NULL,
  created_at     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  KEY ix_notification_user_created (user_id, created_at),
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  CONSTRAINT fk_1 FOREIGN KEY (user_id) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

-- Append-only (NFR-06): the app's database user gets SELECT and INSERT only (D-13).
CREATE TABLE audit_log (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  occurred_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP,
  actor_id         CHAR(36)        DEFAULT NULL,
  action           VARCHAR(40)     NOT NULL,
  entity_type      VARCHAR(80)     NOT NULL,
  entity_id        VARCHAR(100)    NOT NULL,
  subject_user_id  CHAR(36)        DEFAULT NULL,
  summary          TEXT            NOT NULL,
  before_data      JSON            DEFAULT NULL,
  after_data       JSON            DEFAULT NULL,
  request_id       VARCHAR(100)    DEFAULT NULL,
  ip_address       VARCHAR(45)     DEFAULT NULL,
  PRIMARY KEY (id) /*T![clustered_index] CLUSTERED */,
  KEY ix_audit_time (occurred_at),
  KEY ix_audit_entity (entity_type, entity_id),
  KEY ix_audit_subject (subject_user_id, occurred_at),
  KEY fk_1 (actor_id),
  CONSTRAINT fk_1 FOREIGN KEY (actor_id) REFERENCES app_user (id),
  CONSTRAINT fk_2 FOREIGN KEY (subject_user_id) REFERENCES app_user (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_bin;

-- Reporting views (TSK-10, RPT-01 to 03)
CREATE VIEW v_task_progress AS
SELECT t.id AS task_id,
       t.project_id,
       t.assignee_id,
       t.status,
       t.priority,
       t.start_date,
       t.due_date,
       t.estimate_hours,
       COALESCE(SUM(e.minutes), 0) / 60.0 AS logged_hours,
       (t.status <> 'DONE' AND t.due_date < CURRENT_DATE()) AS is_overdue,
       (t.assignee_id IS NULL AND t.status <> 'DONE') AS is_unassigned
  FROM task t
  LEFT JOIN timesheet_entry e ON e.task_id = t.id
 GROUP BY t.id, t.project_id, t.assignee_id, t.status, t.priority, t.start_date, t.due_date, t.estimate_hours;

CREATE VIEW v_project_task_summary AS
SELECT project_id,
       COUNT(1) AS tasks,
       SUM(status = 'DONE') AS done,
       SUM(status IN ('IN_PROGRESS', 'IN_REVIEW')) AS in_progress,
       SUM(status = 'TODO') AS pending,
       SUM(status = 'BLOCKED') AS blocked,
       SUM(is_overdue) AS overdue,
       SUM(is_unassigned) AS unassigned,
       SUM(logged_hours) AS logged_hours,
       SUM(estimate_hours) AS estimate_hours
  FROM v_task_progress
 GROUP BY project_id;

CREATE VIEW v_engineer_task_summary AS
SELECT assignee_id AS user_id,
       COUNT(1) AS assigned,
       SUM(status = 'DONE') AS done,
       SUM(status IN ('IN_PROGRESS', 'IN_REVIEW')) AS in_progress,
       SUM(status = 'TODO') AS pending,
       SUM(status = 'BLOCKED') AS blocked,
       SUM(is_overdue) AS overdue
  FROM v_task_progress
 WHERE assignee_id IS NOT NULL
 GROUP BY assignee_id;

CREATE VIEW v_timesheet_report AS
SELECT e.user_id,
       e.work_date,
       DATE_SUB(e.work_date, INTERVAL WEEKDAY(e.work_date) DAY) AS week_start,
       CAST(DATE_FORMAT(e.work_date, '%Y-%m-01') AS DATE) AS month_start,
       d.status AS day_status,
       e.activity_type,
       e.project_id,
       SUM(e.minutes) AS minutes
  FROM timesheet_entry e
  JOIN timesheet_day d ON d.id = e.timesheet_day_id
 GROUP BY e.user_id, e.work_date, d.status, e.activity_type, e.project_id;

-- Reference data, copied from labone_db on 2026-12-07 with the same ids, so every environment matches.
-- No people (NFR-07): coe_lab.head_user_id is set later through the app. Skills were empty.
INSERT INTO designation (code, name, nrank, home_view, logs_time) VALUES
  ('CEO',                'Chief Executive Officer',       100, 'dashboard', 0),
  ('CTO',                'Chief Technology Officer',       90, 'dashboard', 0),
  ('COO',                'Chief Operating Officer',        80, 'dashboard', 0),
  ('COE_HEAD',           'Centre of Excellence Lab Head',  70, 'dashboard', 0),
  ('ENG_LEAD',           'Engineering Lead',               60, 'dashboard', 0),
  ('MODULE_LEAD',        'Module Lead',                    50, 'dashboard', 0),
  ('ASST_PRACTICE_HEAD', 'Assistant Practice Head',        40, 'dashboard', 0),
  ('SSE',                'Senior Software Engineer',       30, 'dashboard', 1),
  ('SE',                 'Software Engineer',              20, 'dashboard', 1),
  ('ASE',                'Associate Software Engineer',    10, 'dashboard', 1);

INSERT INTO location (id, code, name, kind) VALUES
  ('e11d9569-f075-11f1-95c0-d6fb7ec8ddca', 'BLR-LAB', 'Bangalore',  'HeadOffice'),
  ('e11d9b45-f075-11f1-95c0-d6fb7ec8ddca', 'MUM-LAB', 'Mumbai',     'BranchOffice'),
  ('e11d9aee-f075-11f1-95c0-d6fb7ec8ddca', 'CHT-CoE', 'Chandigarh', 'COELAB'),
  ('e11d9b11-f075-11f1-95c0-d6fb7ec8ddca', 'SRM-CoE', 'Chennai',    'COELAB'),
  ('e11d9b2a-f075-11f1-95c0-d6fb7ec8ddca', 'GLA-CoE', 'Mathura',    'COELAB');

INSERT INTO coe_lab (id, code, name, university, location_id) VALUES
  ('2e85e267-f07c-11f1-83a0-0630e78fb6d3', 'CHT-CoE', 'Chandigarh CoE', 'Chandigarh University',                  'e11d9aee-f075-11f1-95c0-d6fb7ec8ddca'),
  ('2e85e83b-f07c-11f1-83a0-0630e78fb6d3', 'SRM-CoE', 'SRM CoE',        'SRM Institute of Science and Technology', 'e11d9b11-f075-11f1-95c0-d6fb7ec8ddca'),
  ('2e85e86c-f07c-11f1-83a0-0630e78fb6d3', 'GLA-CoE', 'GLA CoE',        'GLA University',                          'e11d9b2a-f075-11f1-95c0-d6fb7ec8ddca');
