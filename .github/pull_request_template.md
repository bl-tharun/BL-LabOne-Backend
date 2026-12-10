<!-- PR title: "BLO-xx: short imperative summary" -->

**Task:** BLO-
**Requirements:** <!-- e.g. PPL-02, TS-05, NFR-05 -->

## What changed

## Why
<!-- Context a reviewer needs. If this makes or changes a decision, add it to DECISIONS.md in this PR. -->

## How it was tested
<!-- Tests added or run, and anything checked by hand (endpoint, role, data). -->

## Checklist
- [ ] Title and branch carry the task ID (`BLO-xx`)
- [ ] Every new read and write goes through `ScopeService`; out-of-scope returns 404 (tested for at least one role in and one out)
- [ ] Creates, updates, deletes, approvals and returns write an audit entry
- [ ] Rules that used to be DB triggers (see CLAUDE.md) are enforced and tested where this PR touches them
- [ ] Unit tests on new services (≥ 70% lines); integration tests on Testcontainers TiDB where the DB is involved
- [ ] OpenAPI annotations updated; errors are RFC 9457 problem JSON with the right status
- [ ] Touched an entity (`entity/`: new entity, field, column name, type, length, nullability, unique, relation)? Added a new
      `src/main/resources/db/migration/V<next>__description.sql` for it. Never edit an applied `V<n>` file and never change
      the database by hand: the app starts with `ddl-auto: validate`, so an entity without its migration fails CI and deploys
- [ ] No secrets, no real personal data in code, fixtures or logs
- [ ] `DECISIONS.md` updated if a decision was made or changed
- [ ] API contract change agreed with the frontend (if any)
