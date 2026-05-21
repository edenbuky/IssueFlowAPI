Status: ready-for-agent

# Soft delete and restore for Tickets and Projects

## What to build

Soft-delete semantics for Tickets and Projects with ADMIN-only recovery.

- DELETE sets `deletedAt` timestamp; records are never physically removed
- Standard GET/list endpoints filter `deletedAt IS NULL`; GET by id for soft-deleted record → 404
- `GET /tickets/deleted?projectId=` — ADMIN only
- `GET /projects/deleted` — ADMIN only
- `POST /tickets/:id/restore` and `POST /projects/:id/restore` — ADMIN only; clears deletedAt
- AuditLog on DELETE (soft) and RESTORE
- Tests: deleted hidden from standard queries, ADMIN can list/restore, non-ADMIN gets 403

## Acceptance criteria

- [ ] Soft-deleted tickets/projects invisible to standard endpoints
- [ ] ADMIN can list deleted records and restore them
- [ ] RESTORE clears deletedAt and record reappears in standard queries
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
