# AI Usage — IssueFlow (TDP 2026)

This document describes how AI agents were used throughout the assignment, which models were involved, and the main prompts that shaped the implementation. I remain fully responsible for the submitted code and verified behavior via tests and manual API exploration.

---

## Models used

| Phase | Model / tool | Role |
|-------|----------------|------|
| Domain & planning | **Google Gemini** (free), **Grok** (free) | Drafting `CONTEXT.md`, researching patterns for ticket/issue backends |
| Initial implementation | **Cursor — Composer 2.5** | Full project implementation from README + CONTEXT |
| Q&A & security gaps | **Claude Sonnet** (Cursor) | Clarifying missing rules, authorization, error handling |
| Edge-case brainstorming | **Claude** + [superpowers](https://github.com/obra/superpowers) skill | Deadlocks, circular dependencies, concurrency edge cases |
| Gap analysis & tests | **Cursor — Composer 2.5** | Implement missing CONTEXT rules + integration tests |

---

## Workflow overview

### 1. Building the domain context (Gemini + Grok)

Before writing application code, I used **Gemini** and **Grok** (free tiers) to:

- Read the assignment requirements (`TDP_issueflow_requirements.pdf`) and the API contract in `README.md`
- Research common design choices for issue-tracking backends (soft delete, JWT auth, optimistic locking, audit logs, CSV import)
- Produce an initial **`CONTEXT.md`** — a domain glossary with explicit decisions where the README is silent (membership model, authorization matrix, CSV warnings, etc.)

I also prepared a parallel **`issueflow-typescript/CONTEXT.md`** with the same domain language, so both skeletons (Java and TypeScript) would share one vocabulary even though I implemented only the Java version.

**Representative prompt (Gemini / Grok):**

> Based on `TDP_issueflow_requirements.pdf` and `README.md`, help me build `CONTEXT.md` for the IssueFlow project.  
> Document design decisions that are not explicitly defined: project membership model, authorization per endpoint, soft delete behavior, optimistic locking strategy, audit log scope, and CSV import edge cases.

**Outcome:** First drafts of domain terms (Ticket, Project, ProjectMember, AccessControl, OptimisticLock, etc.) and a shared glossary for implementation.

---

### 2. Core implementation (Cursor — Composer 2.5)

After `CONTEXT.md` and `README.md` were stable, I opened the Java skeleton in **Cursor** and used **Composer 2.5**. I chose it deliberately to compare performance with heavier models (e.g. Opus) on a full-stack backend task — it felt like a good opportunity to validate whether a faster model could deliver comparable results on a well-specified project.

**Main implementation prompt:**

> Implement the IssueFlow backend according to `@issueflow-java/README.md` and `@issueflow-java/CONTEXT.md`.  
> Use Spring Boot, JPA, JWT auth, PostgreSQL. Cover all APIs in the README, follow CONTEXT decisions, and add integration tests for the main flows.

**What I did after the agent finished:**

1. `./mvnw test` — ran the test suite it generated
2. Read the integration tests to understand coverage
3. Confirmed BUILD SUCCESS, then `./mvnw spring-boot:run` + manual smoke tests

---

### 3. Visual API exploration (Bruno)

From industry experience, I prefer a REST client for exploring APIs visually. I installed **Bruno** and built a collection under `~/Documents/bruno/IssueFlow` (local, not in this repo):

- Organized requests by area: Auth, Users, Projects, Tickets, Comments, Dependencies, Attachments, Audit Logs
- Ran Login → Create Project → Create Ticket → Comments / CSV / etc.
- Used this to validate happy paths and spot missing headers (JWT) or wrong URLs

---

### 4. Gap analysis & security (Claude Sonnet)

While exploring with Bruno, I had many questions about behavior not spelled out in README — e.g. who can add project members, what happens on duplicate CSV import, scoped audit logs for DEVELOPER vs ADMIN.

For these **Q&A sessions** I switched to **Claude Sonnet** in Cursor (lighter/faster for iterative questions).

**Representative prompts:**

> Compare `@issueflow-java/README.md` against the codebase — what edge cases are not handled?  
> Document the decisions in `CONTEXT.md`.

> What should the authorization look like for `POST /projects/:id/members`?  
> What is the difference between 401 and 403? Add `ForbiddenException` and `AuthorizationService`.

We updated **`issueflow-java/CONTEXT.md`** (and mirrored relevant decisions in **`issueflow-typescript/CONTEXT.md`**) with:

- Explicit `AccessControl` rules and `403 Forbidden` vs `401 Unauthorized`
- ProjectMember API and assignee validation
- Audit log scoping for DEVELOPER
- CSV `warnings` for invalid assignees
- Ticket `createdById`, attachment uploader rules

---

### 5. Edge-case brainstorming (superpowers skill)

I used the **brainstorming** skill from [obra/superpowers](https://github.com/obra/superpowers) to stress-test the design for cases I had not considered — circular ticket dependencies, self-blockers, soft-deleted tickets in escalation, restore duplicate title conflicts, idempotent logout, etc.

**Representative prompt:**

> /brainstorm — What edge cases are missing from CONTEXT for ticket dependencies (cycles, self-block), soft delete + escalation, and concurrent PATCH with version?

**Outcome:** Additional CONTEXT entries; later implemented and tested.

---

### 6. Implement gaps + edge-case tests (Composer 2.5)

Once CONTEXT reflected the full rule set, I asked Composer to align code and tests.

**Representative prompt:**

> Compare `@issueflow-java/CONTEXT.md` to the codebase. Implement anything still missing.  
> Write integration tests for every approved edge case in CONTEXT. Run `./mvnw test`.

**Outcome:**

- `AuthorizationService`, project members endpoints, scoped audit logs, CSV warnings
- New test classes: `*AuthorizationEdgeCaseIntegrationTest`, `UserEdgeCaseIntegrationTest`, etc.
- **92 tests** passing at time of submission

---

### 7. Final verification (Bruno)

I reopened Bruno, ran through the full collection (with fresh Login for JWT), and confirmed endpoints behaved as expected — including authenticated routes like `POST /projects/:id/members` after setting `Authorization: Bearer {{token}}`.

---

## Artifacts in this repository

| File | Purpose |
|------|---------|
| `CONTEXT.md` | Domain glossary + design decisions (AI-assisted draft, human-reviewed) |
| `run.md` | Setup, build, run, test, curl smoke tests |
| `prompts.md` | This file — AI usage documentation |
| `src/test/java/.../*IntegrationTest.java` | Behavior verification (reviewed, not blindly trusted) |

**Not in repo:** Bruno collection (`~/Documents/bruno/IssueFlow`), `issueflow-typescript/` skeleton, local agent skills under `.agents/skills/`.

---

## What I verified myself

- Ran `./mvnw test` after each major agent pass
- Read integration tests to ensure they assert real behavior, not trivial mocks
- Manual exploration via Bruno and curl (`run.md` §5)
- Reviewed authorization logic in `AuthorizationService` and security config before commit
- Understood trade-offs recorded in CONTEXT (e.g. optimistic locking, no unassign on PATCH)

---

## Accountability

All code in this repository was generated or modified with AI assistance as described above. I reviewed, ran, and debugged the result; I can explain the implementation in a technical interview or code review.
