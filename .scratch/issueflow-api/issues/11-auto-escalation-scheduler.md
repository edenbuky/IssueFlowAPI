Status: ready-for-agent

# Auto-escalation scheduler (EscalationScheduler)

## What to build

Background job that promotes priority of overdue Tickets.

- `@Scheduled` job at interval from `app.escalation.interval-ms` (default 3600000; override in test config)
- Only tickets with dueDate set and current time past dueDate
- Promote priority one level: LOW→MEDIUM→HIGH→CRITICAL; CRITICAL never escalated further (idempotent)
- When CRITICAL and still overdue: set `isOverdue = true`
- Manual PATCH priority resets escalation state (`isOverdue` cleared)
- Escalation does not change status; only priority and isOverdue
- AuditLog with actor=SYSTEM, action=AUTO_ESCALATE
- Tests: overdue promotion chain, idempotent CRITICAL, manual reset, isOverdue flag

## Acceptance criteria

- [ ] Overdue ticket priority promoted one level per cycle
- [ ] CRITICAL overdue ticket gets isOverdue=true without further priority change
- [ ] Manual priority PATCH clears isOverdue
- [ ] AUTO_ESCALATE audit entries created
- [ ] `./mvnw test` passes

## Blocked by

- `.scratch/issueflow-api/issues/05-tickets-core-lifecycle.md`
