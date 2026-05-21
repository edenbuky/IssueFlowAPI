Status: ready-for-agent

# Auto-assignment and project workload API

## What to build

Automatic assignee selection on ticket creation and workload reporting.

- On `POST /tickets` without assigneeId: auto-assign to least-loaded DEVELOPER who is a ProjectMember
- Workload = count of non-DONE tickets assigned to user within same project
- Tie-break by user registration order (oldest first)
- If no eligible DEVELOPER ProjectMembers: assigneeId=null, no error
- ADMIN users excluded from auto-assignment candidates
- Auto-assignment NOT triggered on PATCH; explicit assigneeId in PATCH overrides
- `GET /projects/:projectId/workload` → `[{ userId, username, openTicketCount }]` sorted ascending by openTicketCount
- AuditLog with actor=SYSTEM, action=AUTO_ASSIGN
- Tests: least-loaded selection, tie-break, no developer → null assignee, workload endpoint

## Acceptance criteria

- [ ] Ticket created without assigneeId gets auto-assigned to least-loaded DEVELOPER ProjectMember
- [ ] Workload endpoint returns sorted counts per README shape
- [ ] AUTO_ASSIGN audit entries created
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/04-projects-and-project-members.md`
- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
