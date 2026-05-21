# IssueFlow – Domain Glossary

## Ticket
The core work item tracked in the system. Belongs to exactly one Project. Also called "Issue" in the product name, but **Ticket** is the canonical term in all code, entity class names, table names, and variable names. Never use "Issue" as a code term.

## Project
A top-level container that groups related Tickets. Has a name, description, and an owner (a User).

## ProjectMember
An explicit membership record linking a User to a Project. Stored in a `project_members` join table. A User must be a ProjectMember to be a candidate for auto-assignment within that Project. Membership is managed independently of Ticket assignment.

## AuditLog
An append-only record of every state-changing action in the system. Never updated or deleted. Each entry records: `action` (CREATE | UPDATE | DELETE | RESTORE | AUTO_ASSIGN | AUTO_ESCALATE), `entityType` (USER | PROJECT | TICKET | COMMENT | ATTACHMENT | TICKET_DEPENDENCY), `entityId`, `performedBy` (userId or null for SYSTEM), `actor` (USER | SYSTEM), `timestamp`, and an optional `changes` JSON snapshot of what fields changed (stored as a JSON column). All of the following trigger an AuditLog entry: User CRUD, Project CRUD/RESTORE, Ticket CRUD/RESTORE, Comment CRUD, Attachment CREATE/DELETE, TicketDependency CREATE/DELETE, and all system-triggered AUTO_ASSIGN and AUTO_ESCALATE events.

## Attachment
A file uploaded by a user and associated with a Ticket. File content is stored on local disk under `./uploads/`. The DB stores only metadata: filename, content type, file path, and ticketId. Max size: 10 MB. Allowed types: image/png, image/jpeg, application/pdf, text/plain. Never store file bytes in the DB.

## OptimisticLock
The concurrency strategy for Tickets and Comments. Each entity has a `version` integer column managed by JPA's `@Version` annotation. A PATCH request must include the current `version`; if it doesn't match the DB value, JPA throws `OptimisticLockException` and the server returns `409 Conflict`. Never use pessimistic (SELECT FOR UPDATE) locking.

## ErrorResponse
The standard JSON error envelope returned on all error responses. Shape: `{ "status": <int>, "error": <string>, "message": <string | string[]>, "timestamp": <ISO-8601> }`. Single-message errors use a string; validation errors with multiple field violations use a string array for `message`. Implemented via a single `@RestControllerAdvice` global exception handler. Never leak stack traces or internal entity details in the response body.

## AccessControl
The authorization rules for all endpoints. Public (no JWT required): `POST /users` (registration), `POST /auth/login`. ADMIN-only: `POST /users/update/:id`, `DELETE /users/:id`, `GET /audit-logs`, `GET /tickets/deleted`, `GET /projects/deleted`, `POST /tickets/:id/restore`, `POST /projects/:id/restore`. All remaining endpoints require any authenticated user (ADMIN or DEVELOPER). The authenticated principal is extracted from the JWT on every protected request.

## JwtToken
A signed JWT issued on login. Library: `jjwt` (io.jsonwebtoken) version 0.12.x. Claims include: `sub` (username), `jti` (unique token ID used for the deny-list), `iat`, `exp`. Validated on every request by a `OncePerRequestFilter`. Token lifetime is 1 hour (`expiresIn: 3600`). The signing key is configured via `app.jwt.secret` in `application.yaml`.

## Mention
An association between a Comment and a User, created when `@username` appears in the comment body. Matching is case-insensitive. On comment create or update, all `@username` tokens are extracted and resolved against registered Users. If any `@username` does not match a registered User, the entire create/update is rejected with `400 Bad Request` listing the unknown usernames. On update, the mention list is fully re-evaluated: newly introduced mentions are created, removed mentions are deleted. Mentions are returned as `mentionedUsers: [{ id, username, fullName }]` in every Comment response.

## TicketDependency
A directional blocker relationship between two Tickets in the same Project. "Ticket A is blocked by Ticket B" means A cannot transition to DONE until B's status is DONE. A blocker is considered unresolved if its status is anything other than DONE — soft-deleting a blocker does NOT resolve it. To unblock a Ticket, either complete the blocker or explicitly remove the dependency via DELETE /tickets/:ticketId/dependencies/:blockerId.

## SoftDelete
The deletion strategy for Tickets and Projects. A `DELETE` request sets a `deletedAt` timestamp; the record is never physically removed. All standard list and get endpoints filter out soft-deleted records (`WHERE deleted_at IS NULL`). A `GET /tickets/:id` or `GET /projects/:id` for a soft-deleted record returns `404`. Soft-deleted records are only visible via `GET /tickets/deleted` and `GET /projects/deleted`, which are restricted to ADMIN users. Restoration (`POST /:id/restore`) clears `deletedAt`.

## TicketLifecycle
The ordered progression of a Ticket's status: TODO → IN_PROGRESS → IN_REVIEW → DONE. Rules: (1) A new Ticket always starts as TODO — the `status` field in the create request is ignored/rejected if not TODO. (2) Status can only move forward; backward transitions return 400. (3) A Ticket whose status is DONE cannot be updated at all — any PATCH returns 409.

## User
A registered identity in the system. Has: `username` (unique), `email` (unique), `fullName`, `role` (ADMIN or DEVELOPER), and `passwordHash` (BCrypt). The `POST /users` request body includes a plain-text `password` field; the system hashes it with `BCryptPasswordEncoder` before persisting. The plain-text password is never stored or returned. `GET /users` and all other responses never include `passwordHash`.

## EscalationScheduler
A Spring `@Scheduled` background job that promotes the priority of overdue Tickets. Runs at an interval configured by the `app.escalation.interval-ms` property in `application.yaml` (default: `3600000` — every hour). Tests override this in `src/test/resources/application.yaml`. Escalation is idempotent: CRITICAL tickets are never escalated further. Only affects tickets where `dueDate` is set and the current time is past it.

## RevokedToken
A server-side record of a JWT that has been invalidated via logout. Stored in a `revoked_tokens` table as `(jti, expiresAt)`. Every authenticated request checks this table. Expired entries can be cleaned up periodically. "Logout" means writing a RevokedToken — it does not mean deleting the User session.

## TestStrategy
Tests run against an in-memory H2 database (already in `pom.xml` as test-scoped). Test config lives in `src/test/resources/application.yaml` with `ddl-auto: create-drop`. No Testcontainers — tests must pass with `./mvnw test` without Docker. Avoid Postgres-specific SQL so H2 behaviour matches production closely enough.
