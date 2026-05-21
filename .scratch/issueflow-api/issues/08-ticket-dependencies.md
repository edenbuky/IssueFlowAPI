Status: ready-for-agent

# Ticket dependencies (blockers)

## What to build

Directional blocker relationships between Tickets in the same Project.

- `TicketDependency` entity: ticketId (blocked), blockerId (blocks)
- `POST /tickets/:ticketId/dependencies` with `{ "blockedBy": <blockerId> }`
- `GET /tickets/:ticketId/dependencies` → list of blocking tickets with id, title, status
- `DELETE /tickets/:ticketId/dependencies/:blockerId`
- Both tickets must exist, belong to same project; reject cross-project dependencies
- Ticket cannot transition to DONE while any blocker status ≠ DONE (soft-deleted blocker still blocks)
- AuditLog on dependency CREATE/DELETE
- Tests: blocker prevents DONE transition, cross-project rejected, soft-deleted blocker still blocks

## Acceptance criteria

- [ ] Dependency CRUD works per README
- [ ] Transition to DONE blocked when unresolved blockers exist
- [ ] Removing dependency or completing blocker allows DONE transition
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
