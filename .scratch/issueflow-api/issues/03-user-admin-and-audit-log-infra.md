Status: ready-for-agent

# User admin operations and AuditLog infrastructure

## What to build

ADMIN-only user management and the append-only AuditLog recording layer used by all subsequent modules.

- `POST /users/update/:userId` — ADMIN only; update fullName and/or role
- `DELETE /users/:userId` — ADMIN only
- `AuditLog` entity: action, entityType, entityId, performedBy, actor (USER|SYSTEM), timestamp, optional changes JSON column
- `AuditLogService` to append entries; never update or delete audit rows
- Record AuditLog on all User CRUD actions
- Enforce AccessControl role checks per CONTEXT.md
- Tests: non-ADMIN blocked from update/delete; audit entries created on user mutations

## Acceptance criteria

- [ ] ADMIN can update and delete users; DEVELOPER receives 403
- [ ] AuditLog entries created for CREATE/UPDATE/DELETE on users
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/02-jwt-authentication.md`
