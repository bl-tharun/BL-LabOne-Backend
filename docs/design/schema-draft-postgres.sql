-- =====================================================================
-- Project / Task / Timesheet schema  (PostgreSQL 13+)
--
-- Changes from the first draft
--   * coe_lab.head_user_id column added (the FK referenced it but it did not exist)
--   * set_updated_at() is now defined before the triggers that use it
--   * manager_id is OPTIONAL by default and REQUIRED only where the
--     designation says so (designation.requires_manager). See section 2.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS citext;      -- case-insensitive email
CREATE EXTENSION IF NOT EXISTS pgcrypto;    -- gen_random_uuid() on PG < 13

-- Shared helper used by every updated_at trigger
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- =====================================================================
-- 1. ORGANISATION
-- =====================================================================

CREATE TABLE designation (
  code              text PRIMARY KEY,                  -- e.g. 'CEO', 'SE'
  name              text NOT NULL UNIQUE,
  rank              smallint NOT NULL CHECK (rank BETWEEN 1 AND 100),
  home_view         text NOT NULL,                     -- landing page key
  logs_time         boolean NOT NULL DEFAULT false,    -- keeps a timesheet
  requires_manager  boolean NOT NULL DEFAULT true      -- false = manager_id may stay NULL
);

CREATE TABLE location (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  code        text NOT NULL UNIQUE,                    -- e.g. 'BLR'
  name        text NOT NULL UNIQUE,
  kind        text,                                    -- e.g. 'BLR-LAB · head office lab'
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE coe_lab (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  code          text NOT NULL UNIQUE,                  -- e.g. 'SRM-CoE'
  name          text NOT NULL UNIQUE,
  university    text NOT NULL,
  location_id   uuid NOT NULL REFERENCES location(id) ON DELETE RESTRICT,
  head_user_id  uuid,                                  -- FK added after app_user exists
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now()
);

-- =====================================================================
-- 2. PEOPLE
-- =====================================================================

CREATE TABLE app_user (
  id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  email             citext NOT NULL UNIQUE,
  full_name         text NOT NULL,
  designation_code  text NOT NULL REFERENCES designation(code),
  location_id       uuid REFERENCES location(id) ON DELETE RESTRICT,   -- NULL = all locations (CEO, COO, CTO only)
  coe_lab_id        uuid REFERENCES coe_lab(id) ON DELETE SET NULL,
  base_code         text,                                              -- 'SRM-CoE', 'BLR-LAB' … as in the team sheet
  -- Optional by default. Required only when the designation has requires_manager = true
  -- (enforced by trg_user_manager_rules). RESTRICT so a manager cannot be deleted
  -- out from under people who still report to them.
  manager_id        uuid REFERENCES app_user(id) ON DELETE RESTRICT,
  qualification     text,
  branch            text,
  total_exp_months  smallint CHECK (total_exp_months >= 0),
  bl_exp_months     smallint CHECK (bl_exp_months >= 0),
  joined_on         date,
  capacity_hours    smallint NOT NULL DEFAULT 40 CHECK (capacity_hours BETWEEN 4 AND 60),
  status            text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','INACTIVE')),
  google_subject    text UNIQUE,                                       -- 'sub' claim, set at first sign-in
  last_login_at     timestamptz,
  created_at        timestamptz NOT NULL DEFAULT now(),
  updated_at        timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT chk_user_not_own_manager CHECK (manager_id IS NULL OR manager_id <> id)
);
CREATE INDEX ix_user_manager     ON app_user(manager_id);
CREATE INDEX ix_user_coe         ON app_user(coe_lab_id);
CREATE INDEX ix_user_location    ON app_user(location_id);
CREATE INDEX ix_user_designation ON app_user(designation_code);
CREATE INDEX ix_user_name_search ON app_user (lower(full_name));

ALTER TABLE coe_lab
  ADD CONSTRAINT fk_coe_head FOREIGN KEY (head_user_id) REFERENCES app_user(id) ON DELETE SET NULL;

-- ---------------------------------------------------------------------
-- Reporting-line rules
-- ---------------------------------------------------------------------

-- (a) No loops: nobody may end up reporting into their own reporting line.
CREATE OR REPLACE FUNCTION prevent_reporting_loop() RETURNS trigger AS $$
BEGIN
  IF NEW.manager_id IS NOT NULL AND EXISTS (
       WITH RECURSIVE chain(id) AS (
         SELECT NEW.manager_id
         UNION
         SELECT u.manager_id FROM app_user u JOIN chain c ON u.id = c.id WHERE u.manager_id IS NOT NULL
       ) SELECT 1 FROM chain WHERE id = NEW.id) THEN
    RAISE EXCEPTION 'Reporting loop: % cannot report into their own reporting line', NEW.id
      USING ERRCODE = 'check_violation';
  END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_user_no_loop BEFORE INSERT OR UPDATE OF manager_id ON app_user
  FOR EACH ROW EXECUTE FUNCTION prevent_reporting_loop();

-- (b) Manager is required only for designations that need one, and a manager
--     must be active and senior (higher rank) to the person.
--     This is a DEFERRABLE constraint trigger: it is checked at COMMIT, so a bulk
--     import can insert everyone first and fill in manager_id later in the same
--     transaction. Outside a transaction block it behaves like an immediate check.
CREATE OR REPLACE FUNCTION enforce_manager_rules() RETURNS trigger AS $$
DECLARE
  cur_user    app_user%ROWTYPE;
  u_rank      smallint;
  u_requires  boolean;
  m_rank      smallint;
  m_status    text;
BEGIN
  -- A deferred trigger sees the row as it was when the event was queued, so re-read
  -- the CURRENT version (later statements in the same transaction may have changed it).
  SELECT * INTO cur_user FROM app_user WHERE id = NEW.id;
  IF NOT FOUND THEN RETURN NULL; END IF;          -- row was deleted in the meantime

  SELECT d.rank, d.requires_manager INTO u_rank, u_requires
    FROM designation d WHERE d.code = cur_user.designation_code;

  IF cur_user.manager_id IS NULL THEN
    IF u_requires AND cur_user.status = 'ACTIVE' THEN
      RAISE EXCEPTION 'User % (%) needs a reporting manager for designation %',
        cur_user.full_name, cur_user.email, cur_user.designation_code
        USING ERRCODE = 'check_violation';
    END IF;
    RETURN NULL;
  END IF;

  SELECT d.rank, m.status INTO m_rank, m_status
    FROM app_user m JOIN designation d ON d.code = m.designation_code
   WHERE m.id = cur_user.manager_id;

  IF m_rank <= u_rank THEN
    RAISE EXCEPTION 'Manager of % must hold a more senior designation (manager rank %, user rank %)',
      cur_user.email, m_rank, u_rank USING ERRCODE = 'check_violation';
  END IF;
  IF m_status <> 'ACTIVE' AND cur_user.status = 'ACTIVE' THEN
    RAISE EXCEPTION 'Manager of % is inactive; assign an active manager', cur_user.email
      USING ERRCODE = 'check_violation';
  END IF;
  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE CONSTRAINT TRIGGER trg_user_manager_rules
  AFTER INSERT OR UPDATE OF manager_id, designation_code, status ON app_user
  DEFERRABLE INITIALLY DEFERRED
  FOR EACH ROW EXECUTE FUNCTION enforce_manager_rules();

-- (c) A manager cannot be deactivated while active people still report to them:
--     reassign the team first.
CREATE OR REPLACE FUNCTION block_deactivating_manager() RETURNS trigger AS $$
BEGIN
  IF NEW.status = 'INACTIVE' AND OLD.status = 'ACTIVE'
     AND EXISTS (SELECT 1 FROM app_user r WHERE r.manager_id = NEW.id AND r.status = 'ACTIVE') THEN
    RAISE EXCEPTION '% still has active direct reports; reassign them before deactivating', NEW.email
      USING ERRCODE = 'check_violation';
  END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_user_deactivate BEFORE UPDATE OF status ON app_user
  FOR EACH ROW EXECUTE FUNCTION block_deactivating_manager();

-- Handy for clean-up after an import: active users who need a manager but have none
-- (normally empty, because the constraint trigger refuses to commit them).
CREATE VIEW v_users_missing_manager AS
SELECT u.id, u.email, u.full_name, u.designation_code
  FROM app_user u
  JOIN designation d ON d.code = u.designation_code
 WHERE d.requires_manager AND u.manager_id IS NULL AND u.status = 'ACTIVE';

CREATE TABLE skill (
  id    smallserial PRIMARY KEY,
  name  text NOT NULL UNIQUE
);

CREATE TABLE user_skill (
  user_id   uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  skill_id  smallint NOT NULL REFERENCES skill(id) ON DELETE CASCADE,
  level     smallint NOT NULL CHECK (level BETWEEN 1 AND 5),
  verified_by uuid REFERENCES app_user(id) ON DELETE SET NULL,
  PRIMARY KEY (user_id, skill_id)
);

-- Team-sheet imports (PPL-05)
CREATE TABLE import_job (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  file_name     text NOT NULL,
  uploaded_by   uuid NOT NULL REFERENCES app_user(id),
  rows_read     integer NOT NULL DEFAULT 0,
  rows_created  integer NOT NULL DEFAULT 0,
  rows_updated  integer NOT NULL DEFAULT 0,
  rows_rejected integer NOT NULL DEFAULT 0,
  errors        jsonb NOT NULL DEFAULT '[]'::jsonb,    -- [{row, field, message}]
  created_at    timestamptz NOT NULL DEFAULT now()
);

-- =====================================================================
-- 3. PROJECTS
-- =====================================================================

CREATE TABLE project (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  name         text NOT NULL UNIQUE,
  type         text NOT NULL DEFAULT 'INTERNAL' CHECK (type IN ('INTERNAL','CLIENT')),
  coe_lab_id   uuid REFERENCES coe_lab(id) ON DELETE RESTRICT,   -- NULL = not under a CoE
  lead_id      uuid NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
  status       text NOT NULL DEFAULT 'PLANNING' CHECK (status IN ('PLANNING','ACTIVE','ON_HOLD','COMPLETED')),
  start_date   date NOT NULL,
  end_date     date NOT NULL,
  description  text,
  created_by   uuid NOT NULL REFERENCES app_user(id),
  created_at   timestamptz NOT NULL DEFAULT now(),
  updated_at   timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT chk_project_dates CHECK (end_date >= start_date)
);
CREATE INDEX ix_project_coe    ON project(coe_lab_id);
CREATE INDEX ix_project_lead   ON project(lead_id);
CREATE INDEX ix_project_status ON project(status);

CREATE TABLE project_member (
  project_id          uuid NOT NULL REFERENCES project(id) ON DELETE CASCADE,
  user_id             uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  role                text NOT NULL DEFAULT 'Developer',
  planned_hours_week  smallint NOT NULL DEFAULT 8 CHECK (planned_hours_week BETWEEN 1 AND 60),
  added_by            uuid REFERENCES app_user(id) ON DELETE SET NULL,
  added_at            timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (project_id, user_id)
);
CREATE INDEX ix_member_user ON project_member(user_id);

-- =====================================================================
-- 4. TASKS
-- =====================================================================

CREATE TABLE task (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  project_id      uuid REFERENCES project(id) ON DELETE SET NULL,  -- NULL = general task
  title           text NOT NULL CHECK (length(title) BETWEEN 3 AND 160),
  description     text,
  assignee_id     uuid REFERENCES app_user(id) ON DELETE SET NULL, -- NULL = unassigned (backlog)
  assigned_by     uuid REFERENCES app_user(id) ON DELETE SET NULL,
  assigned_at     timestamptz,
  status          text NOT NULL DEFAULT 'TODO'
                  CHECK (status IN ('TODO','IN_PROGRESS','BLOCKED','IN_REVIEW','DONE')),
  priority        text NOT NULL DEFAULT 'MEDIUM' CHECK (priority IN ('HIGH','MEDIUM','LOW')),
  start_date      date,
  due_date        date NOT NULL,
  estimate_hours  numeric(5,1) NOT NULL DEFAULT 4 CHECK (estimate_hours > 0 AND estimate_hours <= 500),
  blocked_reason  text,
  completed_on    date,
  created_by      uuid NOT NULL REFERENCES app_user(id),
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  version         integer NOT NULL DEFAULT 0,                       -- JPA @Version, optimistic locking
  CONSTRAINT chk_task_dates   CHECK (start_date IS NULL OR due_date >= start_date),
  CONSTRAINT chk_task_blocked CHECK (status <> 'BLOCKED' OR blocked_reason IS NOT NULL),
  CONSTRAINT chk_task_done    CHECK ((status = 'DONE') = (completed_on IS NOT NULL))
);
CREATE INDEX ix_task_project_status  ON task(project_id, status);
CREATE INDEX ix_task_assignee_status ON task(assignee_id, status);
CREATE INDEX ix_task_open_due        ON task(due_date) WHERE status <> 'DONE';
CREATE INDEX ix_task_unassigned      ON task(project_id) WHERE assignee_id IS NULL AND status <> 'DONE';

CREATE TABLE task_skill (
  task_id   uuid NOT NULL REFERENCES task(id) ON DELETE CASCADE,
  skill_id  smallint NOT NULL REFERENCES skill(id) ON DELETE CASCADE,
  PRIMARY KEY (task_id, skill_id)
);

-- Every status change, whether made on the board, by review or from a timesheet entry
CREATE TABLE task_status_history (
  id           bigserial PRIMARY KEY,
  task_id      uuid NOT NULL REFERENCES task(id) ON DELETE CASCADE,
  from_status  text,
  to_status    text NOT NULL,
  source       text NOT NULL CHECK (source IN ('MANUAL','TIMESHEET','REVIEW','ASSIGNMENT')),
  note         text,
  changed_by   uuid REFERENCES app_user(id) ON DELETE SET NULL,
  changed_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_task_history_task ON task_status_history(task_id, changed_at);

-- =====================================================================
-- 5. TIMESHEETS
-- =====================================================================

-- One row per engineer per working day: the unit that is submitted and approved
CREATE TABLE timesheet_day (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id        uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  work_date      date NOT NULL,
  status         text NOT NULL DEFAULT 'DRAFT'
                 CHECK (status IN ('DRAFT','SUBMITTED','APPROVED','RETURNED','AUTO_WRITTEN')),
  total_minutes  integer NOT NULL DEFAULT 0 CHECK (total_minutes BETWEEN 0 AND 960),
  blockers       text,
  next_plan      text,
  summary        text,                               -- generated or edited day summary
  submitted_at   timestamptz,
  reviewer_id    uuid REFERENCES app_user(id) ON DELETE SET NULL,
  reviewed_at    timestamptz,
  review_note    text,
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT uq_timesheet_day UNIQUE (user_id, work_date),
  CONSTRAINT chk_no_sunday   CHECK (extract(isodow FROM work_date) <> 7),
  CONSTRAINT chk_review_note CHECK (status <> 'RETURNED' OR review_note IS NOT NULL),
  CONSTRAINT chk_not_self_review CHECK (reviewer_id IS NULL OR reviewer_id <> user_id)
);
CREATE INDEX ix_tsday_status_date ON timesheet_day(status, work_date);
CREATE INDEX ix_tsday_date        ON timesheet_day(work_date);

CREATE TABLE timesheet_entry (
  id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  timesheet_day_id  uuid NOT NULL REFERENCES timesheet_day(id) ON DELETE CASCADE,
  user_id           uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,  -- denormalised for reports
  work_date         date NOT NULL,                                            -- denormalised for reports
  activity_type     text NOT NULL CHECK (activity_type IN
                      ('PROJECT_WORK','CLASS','DOUBT_CLEARING','EVALUATION','MEETING','INTERVIEW','LEARNING','OTHER')),
  project_id        uuid REFERENCES project(id) ON DELETE SET NULL,
  task_id           uuid REFERENCES task(id) ON DELETE SET NULL,
  minutes           smallint NOT NULL CHECK (minutes BETWEEN 30 AND 960 AND minutes % 30 = 0),
  work_status       text CHECK (work_status IN ('IN_PROGRESS','COMPLETED','BLOCKED')),
  description       text NOT NULL CHECK (length(description) BETWEEN 3 AND 200),
  auto_added        boolean NOT NULL DEFAULT false,                           -- e.g. from the class timetable
  created_at        timestamptz NOT NULL DEFAULT now(),
  updated_at        timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT chk_entry_project CHECK (activity_type <> 'PROJECT_WORK' OR project_id IS NOT NULL),
  CONSTRAINT chk_entry_task    CHECK (task_id IS NULL OR project_id IS NOT NULL),
  CONSTRAINT chk_entry_status  CHECK (work_status IS NULL OR task_id IS NOT NULL)
);
CREATE INDEX ix_entry_user_date ON timesheet_entry(user_id, work_date);
CREATE INDEX ix_entry_task      ON timesheet_entry(task_id) WHERE task_id IS NOT NULL;
CREATE INDEX ix_entry_project   ON timesheet_entry(project_id, work_date) WHERE project_id IS NOT NULL;

-- Refuse changes to locked days (new AND old day on a move) and keep task/project consistent
CREATE OR REPLACE FUNCTION timesheet_entry_guard() RETURNS trigger AS $$
DECLARE
  d_id     uuid;
  d_status text;
BEGIN
  FOR d_id IN
    SELECT DISTINCT x FROM unnest(ARRAY[
      CASE WHEN TG_OP <> 'INSERT' THEN OLD.timesheet_day_id END,
      CASE WHEN TG_OP <> 'DELETE' THEN NEW.timesheet_day_id END]) AS x
     WHERE x IS NOT NULL
  LOOP
    SELECT status INTO d_status FROM timesheet_day WHERE id = d_id FOR UPDATE;
    IF d_status IN ('SUBMITTED','APPROVED') THEN
      RAISE EXCEPTION 'Timesheet day % is % and cannot be changed', d_id, d_status
        USING ERRCODE = 'check_violation';
    END IF;
  END LOOP;

  IF TG_OP <> 'DELETE' AND NEW.task_id IS NOT NULL AND NOT EXISTS
     (SELECT 1 FROM task t WHERE t.id = NEW.task_id AND t.project_id = NEW.project_id) THEN
    RAISE EXCEPTION 'Task % does not belong to project %', NEW.task_id, NEW.project_id
      USING ERRCODE = 'check_violation';
  END IF;
  IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Keep timesheet_day.total_minutes in step with its entries
CREATE OR REPLACE FUNCTION timesheet_day_recalc() RETURNS trigger AS $$
DECLARE
  d_id uuid;
BEGIN
  FOR d_id IN
    SELECT DISTINCT x FROM unnest(ARRAY[
      CASE WHEN TG_OP <> 'INSERT' THEN OLD.timesheet_day_id END,
      CASE WHEN TG_OP <> 'DELETE' THEN NEW.timesheet_day_id END]) AS x
     WHERE x IS NOT NULL
  LOOP
    UPDATE timesheet_day
       SET total_minutes = COALESCE((SELECT sum(minutes) FROM timesheet_entry WHERE timesheet_day_id = d_id), 0)
     WHERE id = d_id;
  END LOOP;
  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_entry_guard  BEFORE INSERT OR UPDATE OR DELETE ON timesheet_entry
  FOR EACH ROW EXECUTE FUNCTION timesheet_entry_guard();
CREATE TRIGGER trg_entry_recalc AFTER INSERT OR UPDATE OR DELETE ON timesheet_entry
  FOR EACH ROW EXECUTE FUNCTION timesheet_day_recalc();

-- =====================================================================
-- 6. NOTIFICATIONS AND AUDIT
-- =====================================================================

CREATE TABLE notification (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id     uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  type        text NOT NULL CHECK (type IN ('TASK_ASSIGNED','TASK_BLOCKED','TASK_RETURNED','TIMESHEET_RETURNED','TIMESHEET_REMINDER')),
  title       text NOT NULL,
  body        text,
  link        text,                                   -- in-app route, e.g. '/tasks/{id}'
  email_sent_at timestamptz,
  read_at     timestamptz,
  created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_notification_unread ON notification(user_id, created_at DESC) WHERE read_at IS NULL;

CREATE TABLE audit_log (
  id           bigserial PRIMARY KEY,
  occurred_at  timestamptz NOT NULL DEFAULT now(),
  actor_id     uuid REFERENCES app_user(id) ON DELETE SET NULL,
  action       text NOT NULL,                         -- CREATE, UPDATE, DELETE, ASSIGN, SUBMIT, APPROVE, RETURN, LOGIN …
  entity_type  text NOT NULL,                         -- 'task', 'timesheet_day', 'app_user' …
  entity_id    text NOT NULL,
  subject_user_id uuid REFERENCES app_user(id) ON DELETE SET NULL,  -- whose record it is, for scoped viewing
  summary      text NOT NULL,                         -- human-readable line shown in the UI
  before_data  jsonb,
  after_data   jsonb,
  request_id   text,
  ip_address   inet
);
CREATE INDEX ix_audit_time    ON audit_log(occurred_at DESC);
CREATE INDEX ix_audit_entity  ON audit_log(entity_type, entity_id);
CREATE INDEX ix_audit_subject ON audit_log(subject_user_id, occurred_at DESC);

-- Audit rows can be added, never changed or removed
CREATE OR REPLACE FUNCTION audit_log_append_only() RETURNS trigger AS $$
BEGIN
  RAISE EXCEPTION 'audit_log is append-only' USING ERRCODE = 'insufficient_privilege';
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_audit_no_update BEFORE UPDATE OR DELETE ON audit_log
  FOR EACH ROW EXECUTE FUNCTION audit_log_append_only();

-- =====================================================================
-- 7. updated_at triggers
-- =====================================================================
CREATE TRIGGER trg_location_upd  BEFORE UPDATE ON location        FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_coe_upd       BEFORE UPDATE ON coe_lab         FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_user_upd      BEFORE UPDATE ON app_user        FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_project_upd   BEFORE UPDATE ON project         FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_task_upd      BEFORE UPDATE ON task            FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_tsday_upd     BEFORE UPDATE ON timesheet_day   FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER trg_entry_upd     BEFORE UPDATE ON timesheet_entry FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- =====================================================================
-- 8. REPORTING VIEWS
-- =====================================================================

-- Task progress: hours logged against the estimate (TSK-10, project and engineer tracking)
CREATE VIEW v_task_progress AS
SELECT t.id                    AS task_id,
       t.project_id,
       t.assignee_id,
       t.status,
       t.priority,
       t.start_date,
       t.due_date,
       t.estimate_hours,
       COALESCE(sum(e.minutes), 0) / 60.0 AS logged_hours,
       (t.status <> 'DONE' AND t.due_date < CURRENT_DATE) AS is_overdue,
       (t.assignee_id IS NULL AND t.status <> 'DONE')      AS is_unassigned
  FROM task t
  LEFT JOIN timesheet_entry e ON e.task_id = t.id
 GROUP BY t.id;

-- Project-wise tracking (dashboard "By project")
CREATE VIEW v_project_task_summary AS
SELECT project_id,
       count(*)                                         AS tasks,
       count(*) FILTER (WHERE status = 'DONE')          AS done,
       count(*) FILTER (WHERE status IN ('IN_PROGRESS','IN_REVIEW')) AS in_progress,
       count(*) FILTER (WHERE status = 'TODO')          AS pending,
       count(*) FILTER (WHERE status = 'BLOCKED')       AS blocked,
       count(*) FILTER (WHERE is_overdue)               AS overdue,
       count(*) FILTER (WHERE is_unassigned)            AS unassigned,
       sum(logged_hours)                                AS logged_hours,
       sum(estimate_hours)                              AS estimate_hours
  FROM v_task_progress
 GROUP BY project_id;

-- Engineer-wise tracking (dashboard "By engineer")
CREATE VIEW v_engineer_task_summary AS
SELECT assignee_id                                      AS user_id,
       count(*)                                         AS assigned,
       count(*) FILTER (WHERE status = 'DONE')          AS done,
       count(*) FILTER (WHERE status IN ('IN_PROGRESS','IN_REVIEW')) AS in_progress,
       count(*) FILTER (WHERE status = 'TODO')          AS pending,
       count(*) FILTER (WHERE status = 'BLOCKED')       AS blocked,
       count(*) FILTER (WHERE is_overdue)               AS overdue
  FROM v_task_progress
 WHERE assignee_id IS NOT NULL
 GROUP BY assignee_id;

-- Daily / weekly / monthly timesheet reports (RPT-01 to 03): one row per person, day and project or activity
CREATE VIEW v_timesheet_report AS
SELECT e.user_id,
       e.work_date,
       date_trunc('week',  e.work_date)::date  AS week_start,
       date_trunc('month', e.work_date)::date  AS month_start,
       d.status                                 AS day_status,
       e.activity_type,
       e.project_id,
       sum(e.minutes)                           AS minutes
  FROM timesheet_entry e
  JOIN timesheet_day d ON d.id = e.timesheet_day_id
 GROUP BY e.user_id, e.work_date, d.status, e.activity_type, e.project_id;

-- =====================================================================
-- 9. REFERENCE DATA
-- =====================================================================

-- requires_manager = false for the leadership tier (they may or may not have a manager set);
-- true for everyone else. Change per designation with a simple UPDATE.
INSERT INTO designation (code, name, rank, home_view, logs_time, requires_manager) VALUES
  ('CEO',         'CEO',                          100, 'executive-overview', false, false),
  ('COO',         'COO',                           90, 'operations',         false, false),
  ('CTO',         'CTO',                           90, 'coe-labs',           false, false),
  ('COE_HEAD',    'CoE Lab Head',                  70, 'lab-overview',       false, true),
  ('APH',         'Assistant Practice Head',       60, 'lab-overview',       false, true),
  ('ENG_LEAD',    'Engineering Lead',              50, 'team-overview',      false, true),
  ('MODULE_LEAD', 'Module Lead',                   40, 'my-day',             true,  true),
  ('SSE',         'Senior Software Engineer',      30, 'my-day',             true,  true),
  ('SE',          'Software Engineer',             20, 'my-day',             true,  true),
  ('ASE',         'Associate Software Engineer',   10, 'my-day',             true,  true);

INSERT INTO location (code, name, kind) VALUES
  ('BLR', 'Bangalore',  'BLR-LAB · head office lab'),
  ('MUM', 'Mumbai',     'MUM-LAB'),
  ('CHN', 'Chennai',    'SRM-CoE campus'),
  ('MTR', 'Mathura',    'GLA-CoE campus'),
  ('CHD', 'Chandigarh', 'CHT-CoE campus');

INSERT INTO coe_lab (code, name, university, location_id) VALUES
  ('SRM-CoE', 'SRM-CoE', 'SRMIST',              (SELECT id FROM location WHERE code = 'CHN')),
  ('GLA-CoE', 'GLA-CoE', 'GLA University',      (SELECT id FROM location WHERE code = 'MTR')),
  ('CHT-CoE', 'CHT-CoE', 'Chitkara University', (SELECT id FROM location WHERE code = 'CHD'));

INSERT INTO skill (name) VALUES
  ('Java'), ('Spring Boot'), ('DSA'), ('SQL'), ('Python'), ('React'),
  ('System Design'), ('Docker'), ('Kafka'), ('Public speaking');

-- People are loaded from the BridgeLabz team sheet through the import screen (PPL-05),
-- not from this migration, so no personal data sits in source control.
--
-- Import tip: run the whole import in ONE transaction. Insert all users first, then set
-- manager_id; the manager rule is checked at COMMIT, so order inside the transaction
-- does not matter.
