# LabOne: requirements (condensed)

Condensed from **"BL-LabOne: Requirements and Design (AI-DLC)"**, 3 Dec 2026, by Sunil.
The approved HTML prototype (`BL-LabOne.html`) is the reference for every screen, role and workflow.
If this file and the source document disagree, the source document wins, except where
[DECISIONS.md](../DECISIONS.md) records a change (for example, the database).

## 1. Intent

One system for projects, tasks and daily timesheets at BridgeLabz. Managers assign project work to the
right engineer, engineers log their day against it, leaders see progress without chasing anyone.

**Release 1:** 8 weeks, Mon 7 Dec 2026 to Fri 29 Jan 2027.

Problems it solves:
- Work is assigned in chats and spreadsheets: nobody sees who does what, by when.
- Daily status is collected by hand; managers can't see how time is spent.
- Task status goes stale because it isn't tied to logged work.
- Reporting lines, CoE labs and locations live in a spreadsheet no tool enforces.

Goals for release 1:
1. Every engineer logs and submits a daily timesheet against projects and tasks.
2. Managers assign tasks project-first and track them by project and by engineer.
3. Timesheet entries update task status, and managers approve or return each submitted day.
4. Access follows designation, CoE lab and reporting line, and every change is audited.

Success measures, 4 weeks after go-live:

| Measure | Target |
|---|---|
| People with active accounts (from the team sheet) | All 86 |
| Working days with a submitted timesheet | ≥ 90% |
| Submitted timesheets approved within 1 working day | ≥ 85% |
| Open tasks with owner, deadline and current status | 100% |
| Manager time spent collecting status | Halved (self-reported) |

### Scope

| In release 1 | Later releases (leave room in the data model, don't build) |
|---|---|
| Google sign-in, roles, scoped access | Leadership dashboards (Executive, Operations, CoE labs), headcount drill-downs |
| Locations, CoE labs, designations, reporting lines | Batches, timetables, campus sync (Google Sheets, STEP Track DB) |
| People, skills, capacity | Responsibilities and workload planning |
| Projects, members, project tasks | AI daily-log writer, Ask the Hub, risk alerts, KRA/KPI scorecards |
| Project-first task assignment and status workflow | Multi-tenant SaaS, billing, partner portal |
| Daily timesheets: submit, approve, return | Mobile app |
| Daily / weekly / monthly timesheet reports, CSV export | |
| Task tracking by project and by engineer | |
| Audit log and global search | |

## 2. Roles and permissions

Access = **designation** (what you can do) + **CoE lab / location** (where) + **reporting line** (whose work
you see by default). Assignment is looser than reporting: CEO and CTO can assign to anyone from CoE Lab Head down.

| Designation | Code | Rank | Default scope | Headcount |
|---|---|---|---|---|
| CEO | CEO | 100 | Whole org, all locations; system admin | 1 |
| COO | COO | 90 | Whole org, by location | 1 |
| CTO | CTO | 90 | Everyone ranked below CTO | 1 |
| CoE Lab Head | COE_HEAD | 70 | Their CoE lab + their reporting line | 3 |
| Assistant Practice Head | APH | 60 | Their CoE lab + their reporting line | 1 |
| Engineering Lead | ENG_LEAD | 50 | Their reporting line | 2 |
| Module Lead | MODULE_LEAD | 40 | Their team + members of projects they lead | 8 |
| Senior SE / SE / Associate SE | SSE / SE / ASE | 30 / 20 / 10 | Their own work | 69 (10 SSE, 49 SE, 10 ASE) |

### Permissions matrix

| Capability | CEO | COO, CTO | CoE Lab Head, APH | Eng. Lead | Module Lead | Engineer |
|---|---|---|---|---|---|---|
| Manage locations | Yes | COO only | No | No | No | No |
| Manage CoE labs | Yes | CTO only | No | No | No | No |
| Add, edit, deactivate people | Anyone | Anyone ranked below | In own CoE, ranked below | No | No | No |
| Create, edit, delete projects | Any | Any | In own CoE | In own CoE | No | No |
| Add tasks to a project | Any | Any | Projects in scope | Projects in scope | Projects they lead or staff | No |
| Assign or reassign tasks | Anyone ranked below | Anyone ranked below | Anyone ranked below in scope | Reporting line | Team and project members | No |
| Update task status | Any in scope | Any in scope | Any in scope | Any in scope | Team | Own tasks |
| Accept or return tasks in review | Yes | Yes | Yes | Yes | Yes | No |
| Log and submit own timesheet | No | No | No | No | Yes | Yes |
| Approve or return timesheets | Anyone ranked below | Anyone ranked below | Scope; direct reports first | Reporting line | Direct reports | No |
| View timesheet reports | Org | Org | CoE lab | Reporting line | Team | Own |
| View audit log | Org | Org | Scope | Scope | No | No |

**Rules everywhere:** nobody approves their own timesheet; a record outside your scope returns **404, never 403**;
every create, update, approval and delete writes an audit entry.

## 3. Functional requirements (46: 39 Must, 7 Should)

**AUTH: sign-in and access**
- AUTH-01 (Must) Google work account sign-in; only active, provisioned users get in.
- AUTH-02 (Must) Session JWT, 8 hours, refreshed silently while active.
- AUTH-03 (Must) Resolve scope from designation, CoE lab, location, reporting line on every request.
- AUTH-04 (Must) Return "not found" for any record outside the caller's scope.
- AUTH-05 (Must) Switch account, sign out; deactivated users are signed out at once.

**ORG: organisation**
- ORG-01 (Must) CRUD locations; block delete while people, CoE labs or projects use it.
- ORG-02 (Must) CRUD CoE labs (name, university, location, lab head); block delete while projects use it.
- ORG-03 (Must) Maintain the 10 designations with rank, home page, permissions.
- ORG-04 (Should) Org chart from reporting lines, expandable per person.

**PPL: people**
- PPL-01 (Must) Add, edit, deactivate, delete people (name, email, designation, base, CoE, location, manager).
- PPL-02 (Must) Prevent reporting loops when a manager is set.
- PPL-03 (Must) Qualification, branch, total and BridgeLabz experience, joining date.
- PPL-04 (Must) Skills (1 to 5) and weekly capacity in hours.
- PPL-05 (Must) Import the team sheet (CSV or Excel) to create people in bulk.
- PPL-06 (Must) People list: search, filter by location, CoE, designation, skill.
- PPL-07 (Must) Profile: role, reporting line, projects, open tasks, recent timesheets, history.

**PRJ: projects**
- PRJ-01 (Must) CRUD projects (name, type, CoE, lead, status, dates, description).
- PRJ-02 (Must) Add/remove members with role and planned hours a week.
- PRJ-03 (Must) Project page: KPIs, task table with progress, team with hours logged this week.
- PRJ-04 (Must) Project list with search, CoE and status filters.

**TSK: tasks and assignment**
- TSK-01 (Must) Create a task in a project: name, description, skills, estimate, priority, start date, deadline.
- TSK-02 (Must) Assign project-first: project → task → engineer, start date, deadline, priority.
- TSK-03 (Must) While assigning, show project, task, description, assignee, dates, priority, current status.
- TSK-04 (Should) Rank candidates by skill match, free hours, project membership.
- TSK-05 (Should) Assigning a non-member adds them to the project at 4 h a week.
- TSK-06 (Must) Statuses: To do, In progress, Blocked, In review, Done; Blocked needs a reason.
- TSK-07 (Must) Manager accepts a task in review (→ Done) or returns it with a note (→ In progress).
- TSK-08 (Must) Views: board, list, by project, by engineer; status counts filter on click.
- TSK-09 (Must) Track pending, in progress, overdue, blocked, unassigned, completed by project and by engineer.
- TSK-10 (Must) Hours logged against each task's estimate.

**TS: timesheets**
- TS-01 (Must) Weekly timesheet (Mon to Sat) with hours and status per day.
- TS-02 (Must) Entry: activity type, project, task, description, hours (0.5 steps), work status.
- TS-03 (Must) Edit/delete entries while the day is Draft or Returned.
- TS-04 (Must) Work status updates the task: Completed → In review, Blocked → Blocked, In progress → starts it.
- TS-05 (Must) Submit a day with optional blockers and plan; submitted days lock.
- TS-06 (Must) Manager approves or returns a submitted day; return needs a note the engineer sees.
- TS-07 (Must) Approval queue: direct reports first, option for whole scope, bulk approve.
- TS-08 (Should) Flag days < 7 h or > 10 h; block days > 16 h.
- TS-09 (Should) Days not submitted by 19:30 become Auto-written at 20:00 from what was logged.

**RPT: reports**
- RPT-01 (Must) Daily: each engineer's status, hours, time by project.
- RPT-02 (Must) Weekly: engineer × day hours, coloured by approval status, against target to date.
- RPT-03 (Must) Monthly: hours by project and by engineer, days approved.
- RPT-04 (Must) CSV export of each report.

**AUD: audit and search**
- AUD-01 (Must) Append-only, searchable audit log: who, what, when.
- AUD-02 (Should) Global search over people, projects, tasks, locations, limited to scope.
- AUD-03 (Should) Email when a task is assigned, a timesheet is returned, or a task is blocked for 2 days.

## 4. User stories

Done when acceptance criteria pass as automated API tests **and** one end-to-end UI test.

| ID | As a | I want to | Acceptance criteria | Covers |
|---|---|---|---|---|
| US-01 | Any employee | sign in with Google | Active account lands on role's home page; deactivated/unknown is refused with a clear message | AUTH-01..05 |
| US-02 | CEO | load the team sheet | 86 people created with designation, base, experience; bad rows listed and skipped; re-import updates, never duplicates (match on email) | PPL-01, 03, 05 |
| US-03 | CoE Lab Head | create a project and tasks | Project with lead and members, tasks with estimate, priority, deadline; other CoEs can't see it unless their people are members | PRJ-01, 02, TSK-01 |
| US-04 | Manager | assign project-first | See project tasks with assignee, dates, priority, status; task shows details and ranked engineers; saving sets owner, dates, priority and notifies; can't assign outside scope or above own rank | TSK-02..05, AUD-03 |
| US-05 | Engineer | log my day | Entries with project, task, description, hours, work status; day total updates; no future days, no more than 16 h | TS-01..03, TS-08 |
| US-06 | Engineer | report progress via timesheet | Completed → task In review; Blocked → task Blocked with my description as reason; In progress starts a To do task | TS-04, TSK-06 |
| US-07 | Engineer | submit my day | Needs ≥ 1 entry; optional blocker and plan; day locks, goes to manager; shows "Awaiting approval" | TS-05 |
| US-08 | Manager | approve or return timesheets | Direct reports first; approve → Approved; return needs note, unlocks day, note shows on engineer's My day; bulk approve on visible list | TS-06, 07 |
| US-09 | Manager | close or return finished work | In review → Accept = Done with today's date; Return needs note → In progress | TSK-07 |
| US-10 | Manager | track progress and time | Counts by project and engineer (done, in progress, pending, blocked, overdue, unassigned), hours vs estimate; reports export CSV with the same numbers as on screen | TSK-08..10, RPT-01..04 |

**Definition of done (every story):** reviewed by the lead (Tharunprabu Radhakrishnan); ≥ 70% line coverage on new
services; API in OpenAPI; audit entries written; no critical/high findings in dependency and static scans; demoed on staging.

## 5. Non-functional requirements

| ID | Area | Requirement |
|---|---|---|
| NFR-01 | Performance | Screens < 2 s; APIs < 300 ms p95 at 100 concurrent users |
| NFR-02 | Scale | 500 users, 3 years of timesheets (~400,000 entries) without redesign |
| NFR-03 | Availability | 99.5% monthly uptime, 08:00 to 21:00 IST |
| NFR-04 | Security | Google OAuth 2.0, JWT sessions, TLS ≥ 1.2, secrets in a vault, OWASP Top 10 checks in CI |
| NFR-05 | Authorisation | Scope checked in the service layer on every call; nothing returned outside scope |
| NFR-06 | Audit | Every change: actor, time, entity, before/after; audit rows never updated or deleted |
| NFR-07 | Data protection | Work-needed personal data only (no gender, no personal contacts); access logged; India DPDP Act |
| NFR-08 | Backup | Daily backups kept 30 days; point-in-time recovery 7 days; restore tested before go-live |
| NFR-09 | Usability | Prototype design system; 1280 px laptop and 390 px phone; WCAG 2.1 AA |
| NFR-10 | Time zone | Store UTC, show IST; working week Mon to Sat |
| NFR-11 | Maintainability | Modular monolith, one package per module; OpenAPI from code; Flyway migrations |
| NFR-12 | Observability | Structured JSON logs, request IDs, health and readiness endpoints, error alerts to the lead |
| NFR-13 | Quality | ≥ 70% unit coverage on services; integration tests on Testcontainers DB; Playwright for the 10 stories |

## 6. API (all under `/api/v1`)

JSON over HTTPS, OpenAPI via springdoc, JWT on every call, scope resolved before any read or write.
Lists are paged `?page=0&size=25&sort=dueDate,asc` and searchable `?q=`.

| Module | Method and path | Purpose | Req |
|---|---|---|---|
| Auth | `POST /auth/google` | Google ID token → app JWT | AUTH-01, 02 |
| Auth | `GET /me` | Current user, designation, scope, home page | AUTH-03 |
| Org | `GET, POST /locations` · `PUT, DELETE /locations/{id}` | Locations; delete in use → 409 | ORG-01 |
| Org | `GET, POST /coe-labs` · `PUT, DELETE /coe-labs/{id}` | CoE labs and lab head | ORG-02 |
| Org | `GET /designations` · `GET /org-chart` | Designations; reporting tree | ORG-03, 04 |
| People | `GET, POST /users` · `GET, PUT, DELETE /users/{id}` | People list with filters; CRUD | PPL-01, 06, 07 |
| People | `PATCH /users/{id}/status` | Activate / deactivate | PPL-01 |
| People | `PUT /users/{id}/skills` | Replace skill levels | PPL-04 |
| People | `POST /imports/team-sheet` · `GET /imports/{id}` | Upload team sheet; results | PPL-05 |
| Projects | `GET, POST /projects` · `GET, PUT, DELETE /projects/{id}` | Project CRUD, detail with KPIs | PRJ-01, 03, 04 |
| Projects | `POST /projects/{id}/members` · `DELETE /projects/{id}/members/{userId}` | Members | PRJ-02 |
| Tasks | `GET, POST /projects/{id}/tasks` | Tasks of a project; create | TSK-01, 02 |
| Tasks | `GET /tasks` | All tasks in scope; filters: status, project, assignee, overdue, unassigned | TSK-08, 09 |
| Tasks | `GET, PUT, DELETE /tasks/{id}` | Detail (logged hours, history); edit | TSK-01, 03, 10 |
| Tasks | `GET /tasks/{id}/candidates` | Ranked engineers | TSK-04 |
| Tasks | `POST /tasks/{id}/assignment` | Assign/reassign: assignee, start, deadline, priority | TSK-02, 05 |
| Tasks | `POST /tasks/{id}/status` | Change status; BLOCKED needs reason | TSK-06 |
| Tasks | `POST /tasks/{id}/review` | `{decision: ACCEPT or RETURN, note}` | TSK-07 |
| Tasks | `GET /tracking/projects` · `GET /tracking/engineers` | Counts and hours | TSK-09 |
| Timesheets | `GET /timesheets/me?week=2026-12-07` | My week | TS-01 |
| Timesheets | `POST /timesheets/me/{date}/entries` · `PUT, DELETE /timesheet-entries/{id}` | Entries on Draft/Returned day | TS-02..04 |
| Timesheets | `POST /timesheets/me/{date}/submit` | Submit with blockers and plan | TS-05 |
| Timesheets | `GET /timesheets/approvals?scope=direct\|all` | Approval queue | TS-07 |
| Timesheets | `GET /timesheets/{userId}/{date}` | One day in detail | TS-06 |
| Timesheets | `POST /timesheets/{userId}/{date}/approve` · `.../return` · `POST /timesheets/approvals/bulk` | Approve, return, bulk | TS-06, 07 |
| Reports | `GET /reports/timesheets/daily?date=` · `/weekly?week=` · `/monthly?month=` | Scoped report data | RPT-01..03 |
| Reports | same paths with `Accept: text/csv` | CSV export | RPT-04 |
| Audit | `GET /audit?q=&entity=&from=&to=` | Scoped audit log | AUD-01 |
| Search | `GET /search?q=` | People, projects, tasks, locations in scope | AUD-02 |
| Notifications | `GET /notifications` · `POST /notifications/{id}/read` | In-app notifications | AUD-03 |

**Errors** (RFC 9457 problem JSON): 400 validation (field-level messages) · 401 not signed in ·
404 not found **or out of scope** · 409 conflict (stale version, record in use, day already submitted) ·
422 business rule (e.g. assignee ranked at or above the assigner).

## 7. Screens (18, all from the prototype)

Layout, sidebar navigation, colours and components stay unchanged from the prototype.

| # | Screen | Who sees it | What it does | Req |
|---|---|---|---|---|
| 1 | Sign-in | Everyone | Google sign-in; refuses inactive accounts | AUTH-01 |
| 2 | My day | Module Lead, engineers | Today's timesheet, returned days, open tasks with Log time, recent timesheets, team today (Module Lead) | TS-01, TSK-10 |
| 3 | My timesheet | Module Lead, engineers | Week strip (Mon to Sat), day entries, add or edit entry form, submit day, week by project | TS-01..05, TS-08 |
| 4 | Timesheets: approvals | Module Lead and above | Queue of submitted days, direct reports first; review, approve, return, approve all | TS-06, 07 |
| 5 | Timesheets: daily report | Module Lead and above | Status, hours and time by project per engineer for a chosen day; CSV | RPT-01, 04 |
| 6 | Timesheets: weekly report | Module Lead and above | Engineer × day grid coloured by status, total against target to date; CSV | RPT-02, 04 |
| 7 | Timesheets: monthly report | Module Lead and above | Hours by project and by engineer, days approved; CSV | RPT-03, 04 |
| 8 | Day review (modal) | Approver, the engineer | Entries, summary, approve or return with a note | TS-06 |
| 9 | Assign work | Module Lead and above | Step 1 project list; step 2 project tasks with filters and New task; step 3 assignment panel with best matches | TSK-02..05 |
| 10 | Tasks | Everyone (own tasks for engineers) | Status tiles that filter; Board, List, By project and By engineer views | TSK-06, 08, 09 |
| 11 | Projects | Everyone in scope | Project list with search; add, edit, delete for managers | PRJ-01, 04 |
| 12 | Project detail | Everyone in scope | KPIs, task table with progress and review actions, team with hours this week | PRJ-02, 03, TSK-07, 10 |
| 13 | People | Module Lead and above | Search and filters; add, edit, delete for permitted roles | PPL-01, 06 |
| 14 | Profile | Self and people in scope | Role, reporting line, experience, skills, projects, tasks, timesheets, history | PPL-03, 04, 07 |
| 15 | People and access | CEO | Every account: designation, location, CoE, manager, status; team-sheet import | PPL-01, 02, 05 |
| 16 | Locations and CoE labs | CEO, COO, CTO | Lists with add, edit and delete | ORG-01, 02 |
| 17 | Organisation | Engineering Lead and above | Reporting tree and designation rules | ORG-03, 04 |
| 18 | Audit log | Engineering Lead and above | Searchable change history | AUD-01 |

Leadership dashboards show as "coming soon". Every screen shares the top bar (breadcrumb, global search,
notifications, theme switch, account menu) and toasts for confirmations.

## 8. Plan

| Sprint | Dates | Goal |
|---|---|---|
| 0 | 3 to 5 Dec 2026 | Kick-off, repo, cloud and OAuth set-up |
| 1 | 7 to 18 Dec | Foundation: sign-in, scope, org and people, import, timesheet back end |
| 2 | 21 Dec to 1 Jan 2027 | Projects, tasks, assignment (reduced: 25 Dec, 1 Jan holidays) |
| 3 | 4 to 15 Jan | Timesheet screens, approvals, task review, notifications |
| 4 | 18 to 29 Jan | Reports, tracking, audit, hardening, UAT (SRM-CoE pilot), go-live |

Tasks are tracked as `BLO-01` to `BLO-65` in the "BL-LabOne Task Tracker" sheet.

## 9. Risks (from the source document)

| Risk | Mitigation |
|---|---|
| Holiday week in Sprint 2 | Timesheet back end front-loaded into Sprint 1; Sprint 2 at 80% |
| Scope creep toward dashboards and batches | Lead holds the scope table; new asks go to the later-release backlog |
| Scope rules implemented inconsistently → data leaks between CoE labs | One ScopeService for every query; integration tests per role |
| Real reporting lines differ from the prototype | Import updates managers; approval queue falls back to anyone ranked above in scope |
| Low timesheet adoption | SRM-CoE pilot in week 7; reminder at 18:30; Module Leads review daily |
