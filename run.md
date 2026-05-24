# IssueFlow — Run Guide

## Prerequisites

- **Java 21** (or 25)
- **Docker** (PostgreSQL via `compose.yml`)
- **curl** (optional, for manual API smoke tests)

### macOS one-time setup (Homebrew)

If `java -version` or `docker --version` fail, install with:

```bash
# Java 21 + Docker (Colima — lightweight, no Docker Desktop GUI required)
brew install openjdk@21 colima docker docker-compose

# Add Java to your shell (already in ~/.zprofile if set up for you)
echo 'export PATH="/opt/homebrew/opt/openjdk@21/bin:$PATH"' >> ~/.zprofile
echo 'export JAVA_HOME="/opt/homebrew/opt/openjdk@21"' >> ~/.zprofile
source ~/.zprofile

# Enable `docker compose` subcommand
mkdir -p ~/.docker
# Ensure ~/.docker/config.json contains:
#   "cliPluginsExtraDirs": ["/opt/homebrew/lib/docker/cli-plugins"]

# Start the Docker VM (do this after each reboot, or: brew services start colima)
colima start
```

Verify:

```bash
java -version    # openjdk 21.x
docker --version
docker compose version
```

---

## 1. Start PostgreSQL

From the `issueflow-java/` directory:

```bash
docker compose up -d
```

This starts Postgres on **localhost:5432** with:

| Setting  | Value      |
|----------|------------|
| Database | `issueflow` |
| User     | `issueflow` |
| Password | `issueflow` |

Wait a few seconds for the DB to be ready before starting the app.

---

## 2. Build the project

```bash
./mvnw clean package -DskipTests
```

Or with tests:

```bash
./mvnw clean package
```

---

## 3. Run the application

```bash
./mvnw spring-boot:run
```

The API listens on **http://localhost:8080**.

On first startup, Hibernate creates/updates tables automatically (`ddl-auto: update`).  
Uploaded files are stored under `./uploads/` (created automatically).

---

## 4. Run tests (no Docker required)

Tests use an in-memory H2 database:

```bash
./mvnw test
```

Expected: **92 tests**, BUILD SUCCESS.

---

## 5. Quick smoke test (curl)

Most endpoints require a JWT. Register and login first:

### Register an admin user (public)

On a **fresh database** (zero users), the first registration may use `"role": "ADMIN"`. All later registrations are forced to `DEVELOPER` regardless of the request body.

```bash
curl -s -X POST http://localhost:8080/users \
  -H "Content-Type: application/json" \
  -d '{
    "username": "admin1",
    "email": "admin1@example.com",
    "fullName": "Admin User",
    "role": "ADMIN",
    "password": "password123"
  }'
```

### Login (public)

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin1","password":"password123"}' \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['accessToken'])")

echo $TOKEN
```

### Create a project

```bash
curl -s -X POST http://localhost:8080/projects \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Demo Project",
    "description": "My first project",
    "ownerId": 1
  }'
```

Use the `id` from the response as `PROJECT_ID` below.

### Create a ticket

```bash
curl -s -X POST http://localhost:8080/tickets \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Fix login bug",
    "description": "Users cannot log in on mobile",
    "priority": "HIGH",
    "type": "BUG",
    "projectId": 1
  }'
```

### List tickets in a project

```bash
curl -s "http://localhost:8080/tickets?projectId=1" \
  -H "Authorization: Bearer $TOKEN"
```

---

## 6. CSV format

The import endpoint (`POST /tickets/import`) accepts a CSV file with the following headers:

```
id,title,description,status,priority,type,assigneeId
```

- `id` — leave empty for new tickets (the database assigns the real ID)
- `status` — one of: `TODO`, `IN_PROGRESS`, `IN_REVIEW`, `DONE`
- `priority` — one of: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`
- `type` — one of: `BUG`, `FEATURE`, `TECHNICAL`
- `assigneeId` — optional, leave empty if unassigned
- `projectId` is passed as a **form field**, not a CSV column
- **Invalid assigneeId:** row still imports; assignee ignored and auto-assign runs if possible; a warning is added to `warnings` (does not increment `failed`)
- **Duplicate prevention:** within a project, two active tickets cannot share the same `title` + `description`. Re-importing the same CSV (or POSTing the same ticket twice) rejects duplicates with `409 Conflict` on direct create, or counts them in `failed` / `errors` during CSV import

Fields with commas or quotes inside must be wrapped in double-quotes, and internal quotes must be doubled:

```csv
id,title,description,status,priority,type,assigneeId
,Fix login bug,Users cannot log in on mobile,TODO,HIGH,BUG,
,"Title with, a comma","Description with, commas inside",TODO,HIGH,BUG,
,"Title with ""quotes""","She said ""ship it"" and we did",TODO,MEDIUM,FEATURE,
```

A sample file is available at `bruno/sample-tickets.csv`.

---

## 7. What to explore

| Feature | Endpoint |
|---------|----------|
| Comments + `@mentions` | `GET/POST /tickets/:id/comments` |
| Ticket dependencies | `GET/POST /tickets/:id/dependencies` |
| Attachments | `POST /tickets/:id/attachments` (multipart `file`) |
| CSV export | `GET /tickets/export?projectId=1` |
| CSV import | `POST /tickets/import` (multipart `file` + `projectId`) — skips rows that duplicate an existing ticket's title+description in the project |
| Project workload | `GET /projects/:id/workload` |
| Project members | `POST /projects/:id/members` `{ "userId": 2 }`, `DELETE /projects/:id/members/:userId` (owner or ADMIN) |
| Audit logs | `GET /audit-logs` — ADMIN: all; DEVELOPER: scoped to member projects |
| Soft-deleted tickets (ADMIN) | `GET /tickets/deleted?projectId=1` |

**Auto-escalation** runs in the background every hour (`app.escalation.interval-ms: 3600000`).  
Create a ticket with a `dueDate` in the past and wait, or temporarily lower the interval in `application.yaml` for local testing.

**Auto-assignment** triggers when you create a ticket **without** `assigneeId` and the project has DEVELOPER members. Add members via `POST /projects/:id/members` or register developers and add them as project members.

---

## 8. Explore with Bruno

A [Bruno](https://www.usebruno.com/) collection is included at `bruno/` in this repository. It contains all 44 API requests organized into folders (Auth, Users, Projects, Tickets, Comments, Dependencies, Attachments, Audit Logs).

### Open the collection

1. [Download and install Bruno](https://www.usebruno.com/downloads) (free, open-source).
2. Open Bruno → **Open Collection** → select the `bruno/` folder inside this repo.
3. In the top-right environment selector, choose **Prod**.

### Recommended flow

1. **Users → Register Admin** — run once on a fresh database (first user becomes ADMIN).
2. **Auth → Login** — the post-response script saves the JWT automatically to the `token` variable.
3. **Projects → Create Project** — saves `projectId`.
4. **Tickets → Create Ticket** — saves `ticketId`.
5. Explore Comments, Dependencies, Attachments, CSV export/import, Audit Logs.

### Notes

- All authenticated requests inherit `Authorization: Bearer {{token}}` from the collection root — no need to set headers manually after logging in.
- `version` is required on `PATCH /tickets/:id` and `PATCH .../comments/:id` — use the value returned by the previous GET or POST.
- The `sample-tickets.csv` file for CSV import is at `bruno/sample-tickets.csv`.

---

## 9. Stop services

```bash
# Stop the Spring Boot app: Ctrl+C in the terminal running spring-boot:run

# Stop Postgres
docker compose down
```

---

## Troubleshooting

| Problem | Fix |
|---------|-----|
| `Connection refused` to Postgres | Run `docker compose up -d` and wait ~5s |
| Port 8080 in use | Stop other apps on 8080 or change `server.port` in `application.yaml` |
| Port 5432 in use | Stop local Postgres or change the published port in `compose.yml` |
| `401 Unauthorized` | Include `Authorization: Bearer <token>` header |
| Java not found | Set PATH to Java 21 (see Prerequisites) |
