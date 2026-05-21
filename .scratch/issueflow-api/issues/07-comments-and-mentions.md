Status: ready-for-agent

# Comments with mentions and optimistic locking

## What to build

Comment CRUD on tickets with @mention parsing, validation, and optimistic concurrency.

- `Comment` entity with `@Version`, ticketId, authorId, content
- `Mention` association entity linking Comment ↔ User
- Endpoints: `GET /tickets/:ticketId/comments`, `POST`, `PATCH`, `DELETE`
- On create/update: extract `@username` tokens (case-insensitive); reject entire operation with 400 listing unknown usernames
- On update: fully re-evaluate mentions (add new, remove old)
- Response includes `mentionedUsers: [{ id, username, fullName }]`
- `GET /users/:userId/mentions` with optional `page`/`pageSize`; newest first; paginated `{ data, total, page }`
- OptimisticLock on comment PATCH (version required; stale → 409)
- AuditLog on comment CREATE/UPDATE/DELETE
- Tests: mention validation, mention re-evaluation on update, optimistic lock, mentions query

## Acceptance criteria

- [ ] Comments CRUD matches README shapes with mentionedUsers
- [ ] Unknown @username rejected with 400 listing names
- [ ] GET /users/:userId/mentions returns paginated results newest first
- [ ] Concurrent comment edit returns 409
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
