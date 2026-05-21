Status: ready-for-agent

# Projects CRUD and ProjectMember membership

## What to build

Project management with explicit membership for auto-assignment eligibility.

- `Project` entity with name, description, ownerId (User FK)
- `ProjectMember` join entity in `project_members` table linking User ↔ Project
- Endpoints: `GET /projects`, `GET /projects/:id`, `POST /projects`, `PATCH /projects/:id`, `DELETE /projects/:id` (hard delete for now — soft delete in slice 06)
- On project create, owner is automatically added as ProjectMember
- AuditLog on project CREATE/UPDATE/DELETE
- Input validation and ErrorResponse on invalid input
- Tests covering CRUD and membership seeding

## Acceptance criteria

- [ ] All project endpoints match README response shapes
- [ ] ProjectMember record created for owner on project creation
- [ ] AuditLog entries on project mutations
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/03-user-admin-and-audit-log-infra.md`
