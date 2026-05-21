Status: ready-for-agent

# Foundation, ErrorResponse, and User registration/read

## What to build

Bootstrap the application infrastructure and deliver the first user-facing endpoints end-to-end.

- Add missing Maven dependencies: `spring-boot-starter-security`, `jjwt-api`/`jjwt-impl`/`jjwt-jackson` (0.12.x).
- Enable `@EnableScheduling` on the main application class (needed later for EscalationScheduler).
- Configure `app.jwt.secret` and `app.escalation.interval-ms` in `application.yaml`.
- Implement `ErrorResponse` envelope and a single `@RestControllerAdvice` global exception handler per CONTEXT.md.
- Create `User` JPA entity (username, email, fullName, role, passwordHash — never expose hash in responses).
- `POST /users` — public registration; hash password with BCrypt; reject duplicate username/email.
- `GET /users` and `GET /users/:userId` — require authentication (security filter can be permissive stub until slice 02 completes).
- Remove placeholder `schema.sql` task table; rely on JPA `ddl-auto`.
- Integration tests against H2 covering registration, duplicate rejection, and authenticated list/get.

## Acceptance criteria

- [ ] `./mvnw test` passes with H2
- [ ] `POST /users` returns 200 with user DTO (no password fields)
- [ ] Duplicate username or email returns 400 with ErrorResponse
- [ ] Validation errors return ErrorResponse with string-array `message`
- [ ] Global handler never leaks stack traces

## Blocked by

None — can start immediately
