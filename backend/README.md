# CloudPulse Backend

Spring Boot (Java 21) REST API for CloudPulse.

## What works

- Register, sign in, sign out, current user (JWT in an HTTP-only cookie)
- Create, list, view, edit, pause, resume and delete monitors
- PostgreSQL with Flyway migrations
- Input validation, standard JSON errors, SSRF protection for monitor URLs
- Unit and integration tests

## Run

1. Start PostgreSQL (container `cloudpulse-db`).
2. Copy `.env.example` (repo root) to `.env.local` and fill in `DB_PASSWORD` and `JWT_SECRET`.
3. From the repo root:

```bash
./dev.sh        # start the API
./dev.sh test   # run the tests
```

The port comes from `SERVER_PORT` in `.env.local`. Health check: `GET /api/health`.

## Structure

| Package | Purpose |
|---|---|
| `auth` | Users, registration, login, JWT |
| `monitor` | Monitors: rules, endpoints, URL safety |
| `common` | Errors, pagination, security configuration |

Database changes live in `src/main/resources/db/migration`. Never edit an
applied migration; add a new one.

## Not built yet

The monitoring worker, check history, incidents, notifications, status
pages and dashboard data arrive in Phase 8.
