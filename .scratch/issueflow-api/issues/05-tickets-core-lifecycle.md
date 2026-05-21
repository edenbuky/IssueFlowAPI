Status: ready-for-agent

# Tickets core CRUD, lifecycle, and optimistic locking

## What to build

Core Ticket management with lifecycle rules and concurrency control.

- `Ticket` entity: title, description, status, priority, type, projectId, assigneeId, dueDate, isOverdue, version (`@Version`), deletedAt (nullable, unused until slice 06)
- Enums: status (TODO→IN_PROGRESS→IN_REVIEW→DONE), priority (LOW|MEDIUM|HIGH|CRITICAL), type (BUG|FEATURE|TECHNICAL)
- `GET /tickets?projectId=`, `GET /tickets/:id`, `POST /tickets`, `PATCH /tickets/:id`, `DELETE /tickets/:id`
- TicketLifecycle rules: new tickets always TODO; forward-only status transitions; DONE tickets reject any PATCH with 409
- OptimisticLock: PATCH must include `version`; mismatch → 409 Conflict via OptimisticLockException
- `isOverdue` included in all GET responses (false until escalation slice)
- AuditLog on ticket CREATE/UPDATE/DELETE
- Tests: lifecycle violations, optimistic lock conflict, DONE immutability

## Acceptance criteria

- [ ] Ticket CRUD matches README response shapes including isOverdue
- [ ] Backward status transition returns 400
- [ ] Concurrent PATCH with stale version returns 409
- [ ] DONE ticket PATCH returns 409
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/04-projects-and-project-members.md`
