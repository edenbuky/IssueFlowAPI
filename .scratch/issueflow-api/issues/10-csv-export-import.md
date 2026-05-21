Status: ready-for-agent

# CSV ticket export and import

## What to build

Bulk ticket export/import via Apache Commons CSV.

- `GET /tickets/export?projectId=` → CSV download with columns: id, title, description, status, priority, type, assigneeId
- `POST /tickets/import` — multipart: `file` (CSV) + form field `projectId`
- Response: `{ "created": N, "failed": M, "errors": [...] }`
- CSV must correctly handle commas and quotes in field values
- Imported tickets start as TODO; validation errors counted in failed/errors
- AuditLog on bulk CREATE from import
- Tests: round-trip export/import, malformed rows reported in errors

## Acceptance criteria

- [ ] Export produces valid CSV with all required columns
- [ ] Import creates tickets and returns accurate created/failed/errors summary
- [ ] Fields containing commas/quotes round-trip correctly
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
