Status: ready-for-agent

# Audit log read API

## What to build

ADMIN-only read endpoint for the append-only AuditLog, verifying cross-module audit coverage.

- `GET /audit-logs` — ADMIN only
- Optional query filters: `entityType`, `entityId`, `action`, `actor`
- Response shape per README: id, action, entityType, entityId, performedBy, actor, timestamp (+ changes if useful)
- Integration test verifying audit entries exist across User, Project, Ticket, Comment, Attachment, Dependency, and SYSTEM actions from prior slices
- Non-ADMIN receives 403

## Acceptance criteria

- [ ] ADMIN can retrieve audit logs with optional filters
- [ ] Filters correctly narrow results
- [ ] Non-ADMIN receives 403
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/03-user-admin-and-audit-log-infra.md`
