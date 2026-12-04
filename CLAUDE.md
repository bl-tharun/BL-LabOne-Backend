# LabOne backend

LabOne is BridgeLabz's system for projects, tasks and daily timesheets: managers assign project work,
engineers log their day against it, leaders see progress. This repo is the **Java REST API**.

- Requirements (condensed): [docs/requirements.md](docs/requirements.md). Source: "BL-LabOne: Requirements and
  Design (AI-DLC)", 3 Dec 2026. The approved HTML prototype `BL-LabOne.html` is the reference for screens and flows.
- Decisions and open questions: [DECISIONS.md](DECISIONS.md). **Read it before changing anything structural.**
- Schema design reference (PostgreSQL draft, not runnable here): [docs/design/schema-draft-postgres.sql](docs/design/schema-draft-postgres.sql).
- Release 1: Mon 7 Dec 2026 to Fri 29 Jan 2027, four 2-week sprints. Tasks `BLO-01` to `BLO-65` in the
  "BL-LabOne Task Tracker" sheet.

## Keep the decision log current

When a session makes or changes a decision (a library, a pattern, a rule, a deviation from the requirements, an
answer to an open question), add an entry to `DECISIONS.md` in the same PR. Mark your own defaults `Proposed`;
only the lead or the requirements make something `Accepted`. Never edit or delete an old entry: supersede it.
If the requirements and `DECISIONS.md` disagree, `DECISIONS.md` wins (it is newer).

## Repositories

| Repo | What | Owner |
|---|---|---|
| `BL-LabOne-Backend` (this) | Spring Boot API, database migrations, project docs | Tharunprabu (lead) |
| `BL-LabOne-Frontend` | React + TypeScript app built from the prototype | Niranjan |
| `BL-LabOne-Ai-agent` | Python AI agent (AI features are **not** in release 1) | Eswarraj |

All three are under `git@github-work:bl-tharun/` and cloned side by side locally. Team and GitHub handles:
`DECISIONS.md` D-05. Project-wide docs (this file's `DECISIONS.md`, `docs/`) live only in this repo.

## Stack

- Java 21, Spring Boot 4.1 (Spring Framework 7, Jakarta EE 11), Maven wrapper (`./mvnw`) (D-28). Only add
  libraries whose current version supports Boot 4.
- **TiDB** (MySQL-compatible), migrations with Flyway, integration tests on the Testcontainers TiDB module.
- springdoc OpenAPI, RFC 9457 problem JSON, JWT sessions after Google sign-in.
- Deployed as one container on Google Cloud Run (staging from CI, production in Sprint 4). Secrets from
  Secret Manager via env vars; nothing secret in the repo.
- TiDB Cloud Starter tier (D-26). Email through the Google Workspace SMTP relay on port 587, not 25 (D-24).

## Code layout

Modular monolith (NFR-11): one package per module under `com.bridgelabz.labone` (each has a `package-info.java`
saying what it owns): `auth` (sign-in, JWT, ScopeService), `org` (locations, CoE labs, designations, org chart),
`people` (users, skills, team-sheet import), `project`, `task` (tasks, assignment, review, tracking), `timesheet`,
`report`, `audit`, `search`, `notification`, `common` (errors, paging, shared config; no business rules).

- **`constant`**: every constant used by more than one module, one `final` class per area (`AppConstants` for
  API path, IST zone, daily target). A constant only one module uses stays in that module. No magic numbers for
  rules from the requirements or `DECISIONS.md`: name them here and cite the ID.
- Inside a module, create sub-packages as classes arrive: `controller`, `service`, `repository`, `entity`, `dto`.
- A module talks to another module through its service, never its repository.
- Migrations: `src/main/resources/db/migration/V<n>__description.sql`.

## Build and run

- `./mvnw verify` builds and runs the tests. Integration tests need Docker (Testcontainers TiDB `v8.5.7`); without
  Docker they are skipped, so CI is where they must pass.
- Run locally against a TiDB playground on port 4000, or set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. `PORT` sets
  the server port (Cloud Run).
- Swagger UI `/swagger-ui/index.html`, OpenAPI `/v3/api-docs`, probes `/actuator/health/liveness` and `/readiness`.

## Task IDs, branches, commits, PRs

- Every change belongs to a tracker task `BLO-xx`. No task, ask for one.
- Branch `feature/BLO-14-people-api` (or `fix/…`, `chore/…`). Commit and PR title `BLO-14: short imperative`.
- PRs use the template in `.github/pull_request_template.md`. Squash-merge into protected `main`.
- Reference requirement IDs (`PPL-02`, `TS-05`, `NFR-05`) in the PR and in test names where it helps.

## API rules

- Everything under `/api/v1`, paths and payloads as in `docs/requirements.md` §6. Change the contract only with a
  `DECISIONS.md` entry, because the frontend builds against it.
- Lists are paged `?page=0&size=25&sort=field,asc` and searchable with `?q=`.
- Errors: 400 validation with field messages · 401 not signed in · **404 for not found and for out of scope** ·
  409 stale version, record in use, day already submitted · 422 business rule (e.g. assignee ranked at or above
  the assigner). Body is RFC 9457 problem JSON.
- Optimistic locking with `@Version` on editable aggregates (stale write → 409).

## Access and audit (non-negotiable)

- Access = designation (what) + CoE lab / location (where) + reporting line (whose). Permission matrix:
  `docs/requirements.md` §2.
- **Every** read and write resolves the caller's scope through `ScopeService` in the service layer (NFR-05).
  Out of scope looks exactly like not found. Never filter scope in the controller or the frontend only.
- Nobody approves their own timesheet. Nobody assigns to someone ranked at or above themselves (CEO and CTO may
  assign to anyone from CoE Lab Head down).
- Timesheet rules added after the requirements: Module Leads also approve members of projects they lead, and such
  out-of-line approvals are flagged (D-21); daily target is 7 hours for everyone (D-22); Engineering Lead and above
  can reopen an approved day in scope (D-23).
- Every create, update, delete, assignment, submission, approval and return writes an `audit_log` row with actor,
  entity, before/after JSON, request ID (NFR-06). The app never updates or deletes audit rows.
- Personal data: work needs only. No gender, no personal phone or address (NFR-07). No real people in seed data,
  fixtures or tests: the team sheet is loaded through the import screen.

## Database (TiDB)

The PostgreSQL draft is the design; the TiDB V1 migration (BLO-06) is the truth once it exists. Write
MySQL-compatible SQL: no `citext` (use a case-insensitive collation for email), `jsonb` → `JSON`, `inet` →
`VARCHAR(45)`, no partial indexes, no `FILTER (WHERE …)` (use `SUM(CASE …)`), no `date_trunc`.
Never edit an applied migration: add `V<n>__description.sql`.

### Rules the database no longer enforces

TiDB has no triggers or deferrable constraints, so these rules from the draft live in services and **each needs a
test**:

| Rule | Where | Req |
|---|---|---|
| No reporting loops: walk the manager chain before setting `manager_id` | people | PPL-02 |
| Manager required when the designation has `requires_manager` and the user is active; checked after a whole import, not per row | people | PPL-01, 05 |
| Manager must be active and rank higher than the user | people | PPL-01 |
| Can't deactivate a user who still has active direct reports | people | PPL-01 |
| No timesheet entry insert / update / delete on a SUBMITTED or APPROVED day (lock the day row with `SELECT … FOR UPDATE`) | timesheet | TS-03, TS-05 |
| An entry's task belongs to the entry's project | timesheet | TS-02 |
| `timesheet_day.total_minutes` = sum of its entries, updated in the same transaction | timesheet | TS-01 |
| Entry minutes: 30 to 960 in steps of 30; day ≤ 960 minutes; no Sundays, no future days | timesheet | TS-02, TS-08 |
| `audit_log` append-only (also enforced by DB grants: app user has `SELECT, INSERT` only) | audit | NFR-06 |
| `updated_at` maintained (`ON UPDATE CURRENT_TIMESTAMP` or JPA) | all | |

CHECK constraints in the migration are a second line of defence only (they need `tidb_enable_check_constraint`);
validate in Java first.

## Time

Store UTC, show IST (`Asia/Kolkata`), working week Monday to Saturday (NFR-10). "Today", "future day" and the
19:30 / 20:00 timesheet cut-offs are IST. Inject a `Clock`; never call `LocalDate.now()` without one.

## Quality bar (definition of done)

- Unit tests ≥ 70% line coverage on new services; integration tests on Testcontainers TiDB for repositories,
  scope rules and the table above.
- Role-by-role scope tests for every new endpoint (BLO-44): one in scope, one out of scope returning 404.
- OpenAPI annotations on every endpoint. Audit entries written. No critical or high scan findings.
- Performance target: p95 < 300 ms at 100 concurrent users, ~400,000 timesheet entries (NFR-01, 02). Check new
  queries for index use.
- Reviewed by the lead before merge. Demoed on staging.

## Out of scope for release 1

Leadership dashboards, batches and timetables, campus sync, workload planning, AI features, KRA/KPI, multi-tenant,
mobile app. Leave room in the model; don't build them. New asks go to the later-release backlog, not into a sprint.
