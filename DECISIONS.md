# LabOne decision log

Every project decision goes here: product, architecture, tooling, process. This file is the record for
**all three repos** (backend, frontend, ai-service); the other repos link here.

How to add one:
- Next free number, newest at the bottom. Never renumber or delete an entry.
- To change a decision, add a new entry that says `Supersedes D-xx`, and mark the old one `Superseded by D-yy`.
- **Status:** `Accepted` (decided by the lead or written in the requirements) or `Proposed` (a sensible default
  nobody has confirmed yet; confirm or replace it before relying on it).
- Reference the task (`BLO-xx`) or requirement ID when there is one.

Sources: **Req** = "BL-LabOne: Requirements and Design (AI-DLC)", 3 Dec 2026 ([condensed](docs/requirements.md)).
**Tracker** = "BL-LabOne Task Tracker" sheet. **Lead** = Tharunprabu Radhakrishnan in a working session.

---

### D-01 · Product name is LabOne · Accepted · 2026-12-04
- Source: Lead. The requirements say "BL-LabOne"; the product name in the UI, docs and code is **LabOne**.
- Java base package `com.bridgelabz.labone`, Maven artifact `labone-backend` (Proposed with this entry).

### D-02 · Three repositories · Accepted · 2026-12-04
- Source: Lead.
- `BL-LabOne-Backend` (Java API), frontend (React + TypeScript), ai-service (Python).
- Remote host alias `git@github-work:bl-tharun/…`. Only the backend repo exists so far; the other two names are
  assumed to be `BL-LabOne-Frontend` and `BL-LabOne-AI-Service` (Proposed). Repo names superseded by D-20.

### D-03 · Project-wide docs live in the backend repo · Proposed · 2026-12-04
- `DECISIONS.md` and `docs/requirements.md` live here, owned by the lead. The frontend and ai-service
  `CLAUDE.md` files link to them instead of keeping copies, so there is one record.

### D-04 · Task IDs use the prefix BLO · Accepted · 2026-12-04
- Source: Lead, Tracker (`BLO-01` to `BLO-65`).
- Every branch, commit and PR title carries the task ID. See D-14.

### D-05 · Team and roles · Accepted · 2026-12-04
- Source: Lead. This list supersedes the Tracker "Team" sheet and the "six people" assumption in Req §11.

  | Name | Role | GitHub |
  |---|---|---|
  | Tharunprabu Radhakrishnan | Lead, back end | `@bl-tharun` (confirmed in D-20) |
  | Niranjan | Front end | `@BL-Niranjan` |
  | Chirag Patil | Full stack | `@BL-Chirag` |
  | Eswarraj Rajendiran | Back end, Python AI agent | `@BL-Eswarraj` |
  | Bala Kalidass | Full stack | `@BL-Balakalidass` |
  | P J Mugilan | Full stack (DevOps in Tracker) | `@BL-Mugilan` |
  | Abinaya | QA | to be added |

### D-06 · Database is TiDB (MySQL-compatible) · Accepted · 2026-12-04
- Source: Lead, Tracker BLO-03 / BLO-04 (TiDB set-up already in progress).
- **Overrides** Req §11 ("PostgreSQL 16 instance") and the PostgreSQL schema draft
  ([docs/design/schema-draft-postgres.sql](docs/design/schema-draft-postgres.sql)). The draft stays as the
  design reference for tables, columns and rules; BLO-06 rewrites it as the Flyway V1 migration for TiDB.
- Consequences:
  - TiDB has **no triggers, stored procedures or deferrable constraints**. Every rule the draft enforced with a
    trigger moves to the service layer (list in CLAUDE.md, "Rules the database no longer enforces").
  - No `citext`, `jsonb`, `inet`, partial indexes, `FILTER (WHERE …)`, `date_trunc`. Use a case-insensitive
    collation on email, `JSON`, `VARCHAR(45)`, full indexes, `SUM(CASE …)`, MySQL date functions.
  - CHECK constraints only work when `tidb_enable_check_constraint` is on; validate in Java regardless.
  - Integration tests use the Testcontainers TiDB module, not PostgreSQL (NFR-13 wording updated in spirit).

### D-07 · Spring Boot 3.5 on Java 21 · Superseded by D-28 · 2026-12-04
- Source: Lead, Tracker BLO-05.
- Known risk: open-source support for Spring Boot 3.5 ended in June 2026, so new CVEs may have no free fix and
  the dependency scan (NFR-04) may flag them. Revisit an upgrade to Spring Boot 4 after go-live.
  Under review before BLO-05 starts: see Q-12.

### D-08 · Maven · Accepted · 2026-12-04
- Source: Lead. Use the Maven wrapper (`./mvnw`) so CI and laptops run the same version.

### D-09 · Deploy on Google Cloud Run · Accepted · 2026-12-04
- Source: Tracker BLO-07 (staging), BLO-62 (production).
- The backend ships as one container. Staging deploys from CI; production deploy in Sprint 4.

### D-10 · Modular monolith, one package per module · Accepted · 2026-12-04
- Source: Req NFR-11, §8. Flyway migrations, OpenAPI generated from code (springdoc), RFC 9457 problem JSON errors.
- Modules: `auth`, `org`, `people`, `project`, `task`, `timesheet`, `report`, `audit`, `search`,
  `notification`, plus `common` for shared code (Proposed package names).

### D-11 · Google sign-in exchanged for an app JWT · Accepted · 2026-12-04
- Source: Req AUTH-01, AUTH-02, §8. `POST /auth/google` takes a Google ID token and returns an 8-hour app JWT,
  refreshed silently while the user is active. Only active, provisioned users get in.

### D-12 · One ScopeService; out of scope is 404 · Accepted · 2026-12-04
- Source: Req AUTH-03, AUTH-04, NFR-05, §11 risks. Every read and write resolves scope through one service;
  records outside scope return 404, never 403.

### D-13 · Audit log is append-only, enforced by database grants · Proposed · 2026-12-04
- Follows from D-06: the draft's append-only trigger cannot exist in TiDB.
- The application's database user gets only `SELECT, INSERT` on `audit_log`; migrations run as a separate user.

### D-14 · Branches, commits, PRs · Proposed · 2026-12-04
- `main` is protected: changes land only through a reviewed PR, squash-merged.
- Branch: `feature/BLO-14-people-api` (also `fix/…`, `chore/…`).
- Commit and PR title: `BLO-14: add reporting-loop check`. Work without a task gets a task first.

### D-15 · Code owners · Proposed · 2026-12-04
- Backend: lead plus the back-end and full-stack developers own the code by default; the lead alone owns
  access control (`auth`), audit, CI, `pom.xml` and project docs; lead and Chirag own the migrations (BLO-06).
- Req says the lead reviews every story (definition of done). With several owners on a path, any one owner's
  approval satisfies GitHub, so lead review outside the lead-only paths is a PR checklist item, not enforced.
- QA (Abinaya) joins when their handle is known.

### D-16 · AI service in Python · Accepted · 2026-12-04
- Source: Lead. Separate repo, owned by Eswarraj Rajendiran.
- Req keeps AI features (daily-log writer, Ask the Hub, risk alerts) **out of release 1**. How the service talks
  to the backend and which model provider it uses is still open.

### D-17 · Time handling · Accepted · 2026-12-04
- Source: Req NFR-10. Store UTC, show IST (`Asia/Kolkata`), working week Monday to Saturday, no Sunday timesheets.

### D-18 · Keys are UUIDs generated by the application · Proposed · 2026-12-04
- Follows from D-06: TiDB has no `gen_random_uuid()` default. Random UUIDs also avoid TiDB write hotspots.
- Store as `BINARY(16)`. Bigint keys on high-volume append tables (`audit_log`, `task_status_history`) use
  `AUTO_RANDOM`, not `AUTO_INCREMENT`, for the same reason. Final call in BLO-06.

### D-19 · Secrets in Google Secret Manager · Proposed · 2026-12-04
- Req NFR-04 asks for "a vault". On Cloud Run that is Secret Manager, mounted as env vars. Nothing secret in the repo.

### D-20 · Repository names and lead handle · Accepted · 2026-12-04
- Source: Lead. Supersedes the assumed names in D-02; answers Q-09 and Q-10.
- `bl-tharun/BL-LabOne-Backend`, `bl-tharun/BL-LabOne-Frontend`, `bl-tharun/BL-LabOne-Ai-agent`, cloned side by
  side locally. The lead's GitHub handle is `@bl-tharun`.
- Each repo has its own CODEOWNERS and PR template; the frontend and ai-agent `CLAUDE.md` files point here (D-03).

### D-21 · Module Leads may approve timesheets of their project members · Accepted · 2026-12-04
- Source: Lead, answers Q-01. Changes the Req §2 matrix: a Module Lead approves or returns days for direct
  reports **and** for engineers on projects they lead, even outside their reporting line.
- "It should be noted": an approval or return made outside the approver's reporting line is recorded as such
  (flag on the day and in the audit summary) so the engineer's line manager can see who approved it
  (how to record it: Proposed).

### D-22 · Daily target is 7 hours for everyone · Accepted · 2026-12-04
- Source: Lead, answers Q-02. Mentors with classes have the same 7-hour target.
- The weekly report's "target to date" (RPT-02) is 7 h × working days so far (Mon to Sat). The TS-08 "under 7 hours"
  flag uses the same number.

### D-23 · Approved timesheets can be reopened above Module Lead · Accepted · 2026-12-04
- Source: Lead, answers Q-03. Anyone ranked above Module Lead (Engineering Lead and up, rank > 40) can reopen an
  approved day for someone in their scope.
- How (Proposed): `POST /timesheets/{userId}/{date}/reopen` with a required note; the day goes APPROVED → RETURNED,
  so the engineer edits and resubmits through the normal flow; audited like an approval.

### D-24 · Email goes through the Google Workspace SMTP relay · Accepted · 2026-12-04
- Source: Lead, answers Q-04 (BLO-23).
- Consequence: Google Cloud blocks outbound port 25, so use `smtp-relay.gmail.com:587` with TLS. Cloud Run has no
  fixed outbound IP, so the relay must allow SMTP authentication with a Workspace account (credentials in Secret
  Manager), or the service needs a static egress IP through Cloud NAT. Workspace admin settings decide which.

### D-25 · No deadline for confirming reporting lines · Accepted · 2026-12-04
- Source: Lead, answers Q-05. Reporting lines below CoE Lab Head come from the prototype until HR's data arrives;
  re-importing the team sheet updates them (Req §11 assumption stands).

### D-26 · TiDB Cloud Starter tier · Accepted · 2026-12-04
- Source: Lead, answers Q-06 (BLO-04).
- Consequence, per PingCAP's docs as of Dec 2026: a free Starter cluster keeps backups for 1 day; a paid one
  (spending limit above zero) keeps them 1 to 30 days; Starter has **no point-in-time restore** (the Essential tier
  has 30 days). So NFR-08 (30-day backups, 7-day point-in-time recovery) is not met as written: see Q-11.

### D-27 · Code owners and PR templates for frontend and AI agent · Proposed · 2026-12-04
- Extends D-15 to the other repos. Each repo has `.github/CODEOWNERS` and `.github/pull_request_template.md`.
- Frontend: lead + everyone who builds screens (Niranjan, Chirag, Eswarraj, Bala, Mugilan, per the Tracker) by
  default; lead + Niranjan own `package.json` and the lockfile; lead alone owns `.github/` and `CLAUDE.md`.
- AI agent: lead + Eswarraj by default; lead alone owns `.github/` and `CLAUDE.md`.
- The AI agent PR checklist assumes it reads LabOne data only through the backend API in the caller's scope, and
  sends no personal data to an outside model without a decision. Confirm when Q-08 is answered.

### D-28 · Spring Boot 4.1 on Java 21 · Accepted · 2026-12-04
- Source: Lead, answers Q-12. Supersedes D-07.
- Why: Spring Boot 3.5 lost open-source support in June 2026 and 4.0 loses it on 31 Dec 2026; 4.1 is supported
  until 31 Jul 2027, past go-live. Java 21 stays.
- Consequences: the tracker text "Spring Boot 3 skeleton" (BLO-05) means Boot 4.1. Boot 4 brings Spring Framework 7
  and Jakarta EE 11; pick springdoc, Flyway and Testcontainers versions that support Boot 4 (the Boot BOM manages
  most of them). Plan the next minor upgrade before July 2027.

### D-29 · Backend project skeleton · Accepted (versions and layout) · 2026-12-04
- Source: Lead asked for the base folder structure with a designated constant package (part of BLO-05).
- Versions: Spring Boot 4.1.3 (latest 4.1 patch), springdoc 3.2.0 (the last release built on Boot 4.1; 3.2.1 needs
  4.2), Maven 3.9.16 through the wrapper, Testcontainers TiDB image `pingcap/tidb:v8.5.7`. MySQL Connector/J,
  Flyway (with `flyway-mysql`) and Testcontainers come from the Boot BOM.
- `com.bridgelabz.labone.constant` holds constants shared across modules, one class per area.
- Proposed: sub-packages inside a module are `controller`, `service`, `repository`, `entity`, `dto`.
- Not in the skeleton yet (later BLO-05 work or their own tasks): Spring Security and JWT (BLO-08), the global
  error handler beyond Boot's built-in problem details, environment profiles, structured JSON logs (NFR-12).
- Spring Boot 4.2.0 is also out; staying on 4.1 per D-28.

---

## Open questions

| # | Question | Raised | Owner |
|---|---|---|---|
Answered questions stay in the table with the decision that closed them.

| # | Question | Raised | Owner / answer |
|---|---|---|---|
| Q-01 | Can Module Leads approve timesheets for engineers on their projects but outside their reporting line? | Req §11 | Answered: D-21 |
| Q-02 | Is 8 hours the daily target for everyone, or do mentors with classes have another target? | Req §11 | Answered: D-22 |
| Q-03 | Can approved timesheets be reopened, and by whom? | Req §11 | Answered: D-23 |
| Q-04 | Which email service sends notifications (Workspace SMTP relay or other)? | Req §11 | Answered: D-24 |
| Q-05 | Who confirms the real reporting lines, and by when? | Req §11 | Answered (no deadline): D-25 |
| Q-06 | TiDB hosting, and how backups and point-in-time recovery (NFR-08) are met | D-06 | Tier answered: D-26; backups moved to Q-11 |
| Q-07 | Are foreign keys and CHECK constraints enabled on our TiDB cluster? | D-06 | Open: Eswarraj / Chirag |
| Q-08 | How does the ai-service talk to the backend, and which model provider does it use? | D-16 | Open: Eswarraj |
| Q-09 | Confirm the lead's GitHub handle and add QA's handle | D-05 | Lead handle answered: D-20; QA handle open |
| Q-10 | Final names of the frontend and ai-service repos | D-02 | Answered: D-20 |
| Q-11 | NFR-08 on TiDB Starter: accept 1 to 30-day backups with no point-in-time restore (paid Starter), move to Essential, or add our own exports? | D-26 | Open: Lead |
| Q-12 | Move from Spring Boot 3.5 to 4.1 (free support until 31 Jul 2027; 4.0 ends 31 Dec 2026) before BLO-05 starts? | D-07 | Answered: D-28 |
