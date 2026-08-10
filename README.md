# Customer Support Hub

A ticketing service with role-based access control, built with Spring Boot 3, Spring Data JPA over
MySQL, Spring Validation and JWT authentication.

Agents manage a book of customers. Customers open tickets. Agents search across the tickets their own
customers opened, and nobody else's.

---

## Contents

- [Roles](#roles)
- [Quick start](#quick-start)
- [API](#api)
- [Try it end to end](#try-it-end-to-end)
- [Running without Docker](#running-without-docker)
- [Tests](#tests)
- [Project layout](#project-layout)


---

## Roles

| Role | Can |
|---|---|
| `ADMIN` | Everything. Never restricted by ownership. |
| `AGENT` | Create customers under themselves, list and read their own customers, search their customers' tickets, move those tickets along. |
| `CUSTOMER` | Open tickets, read their own tickets, read and update their own profile. |

Both agents and customers can read and update their own profile.

---

## Quick start

Requires Docker. Nothing else — no Java, no Maven, no MySQL on the host.

```bash
docker compose up -d --build
```

That builds the application image, starts MySQL 8.4, waits for it to report healthy, runs the Flyway
migration, and seeds the bootstrap users.

| | |
|---|---|
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI document | http://localhost:8080/v3/api-docs |
| MySQL (host tools) | `localhost:3307`, database `support_hub`, user `support_hub` / `support_hub` |

Stop it, keeping the data:

```bash
docker compose down
```

Stop it and delete the database volume:

```bash
docker compose down -v
```

### Bootstrap users

The specification says agents create customers, but never says who creates agents — there is no such
endpoint, so an agent has to exist before anything else can happen. On startup the application
creates these **if they do not already exist**:

| Username | Password | Role |
|---|---|---|
| `admin` | `admin` | `ADMIN` |
| `agent` | `agent` | `AGENT` |

> These are development defaults and the application logs a warning when it uses them. Override
> `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_PASSWORD`, `BOOTSTRAP_AGENT_USERNAME` and
> `BOOTSTRAP_AGENT_PASSWORD` anywhere that matters.

In Swagger UI, click **Authorize** and paste the `accessToken` from `POST /api/auth/login`.

---

## API

All endpoints except `POST /api/auth/login` require `Authorization: Bearer <token>`.

### Authentication

| Method | Path | Who | Returns |
|---|---|---|---|
| `POST` | `/api/auth/login` | public | `{ accessToken, tokenType, expiresIn }` |

### Profile

| Method | Path | Who | Notes |
|---|---|---|---|
| `GET` | `/api/users/me` | any authenticated | The caller's own profile |
| `PATCH` | `/api/users/me` | any authenticated | Partial update of `fullName` and/or `email` |

### Customers

| Method | Path | Who | Notes |
|---|---|---|---|
| `POST` | `/api/customers` | `AGENT`, `ADMIN` | An agent registers the customer under themselves. An admin must supply `agentId`. |
| `GET` | `/api/customers` | `AGENT`, `ADMIN` | An agent sees only their own. An admin sees all, optionally filtered by `?agentId=`. |
| `GET` | `/api/customers/{id}` | `AGENT`, `ADMIN` | An agent may read only their own customers. |

Paging on the listing: `?page=0&size=20&sort=username,asc`.

### Tickets

| Method | Path | Who | Notes |
|---|---|---|---|
| `POST` | `/api/tickets` | `CUSTOMER`, `ADMIN` | A customer opens a ticket for themselves. An admin may pass `ownerId`. |
| `GET` | `/api/tickets` | any authenticated | Customer sees their own, agent sees their customers', admin sees all. Filter with `?status=`. |
| `GET` | `/api/tickets/{id}` | any authenticated | Same scoping. |
| `PATCH` | `/api/tickets/{id}/status` | `AGENT`, `ADMIN` | An agent may only move their own customers' tickets. |

Statuses: `OPEN`, `IN_PROGRESS`, `RESOLVED`, `CLOSED`.

### Status codes

| Code | When |
|---|---|
| `200` | Success |
| `201` | Customer or ticket created, with a `Location` header |
| `400` | Validation failure, malformed body, unknown enum or sort property, an admin omitting `agentId` |
| `401` | Missing, malformed or expired token; bad credentials at login |
| `403` | Authenticated but the role is not permitted, or an agent naming another agent |
| `404` | Not found — **including resources that exist but the caller may not see** |
| `409` | Username or email already in use |

Errors are [RFC 7807](https://datatracker.ietf.org/doc/html/rfc7807) problem documents:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "One or more fields are invalid",
  "instance": "/api/customers",
  "timestamp": "2026-08-09T14:53:25.126951700Z",
  "errors": {
    "password": "size must be between 8 and 72",
    "username": "may contain only letters, digits, dot, underscore and hyphen"
  }
}
```

---

## Try it end to end

On Windows use Git Bash, or click through Swagger UI instead — `cmd` and PowerShell handle the
single quotes around JSON differently.

**1. Log in as the seeded agent**

```bash
curl -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"agent","password":"agent"}'
```

**2. Create a customer** (paste the token from step 1)

```bash
curl -X POST http://localhost:8080/api/customers -H "Authorization: Bearer $AGENT_TOKEN" -H 'Content-Type: application/json' -d '{"username":"alice","password":"Passw0rd!","fullName":"Alice Adams","email":"alice@example.com"}'
```

**3. Log in as that customer**

```bash
curl -X POST http://localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"alice","password":"Passw0rd!"}'
```

**4. Open a ticket as the customer**

```bash
curl -X POST http://localhost:8080/api/tickets -H "Authorization: Bearer $ALICE_TOKEN" -H 'Content-Type: application/json' -d '{"subject":"Cannot log in","description":"The password reset email never arrives"}'
```

**5. The agent sees it, because Alice is their customer**

```bash
curl http://localhost:8080/api/tickets -H "Authorization: Bearer $AGENT_TOKEN"
```

**6. The agent starts working on it**

```bash
curl -X PATCH http://localhost:8080/api/tickets/$TICKET_ID/status -H "Authorization: Bearer $AGENT_TOKEN" -H 'Content-Type: application/json' -d '{"status":"IN_PROGRESS"}'
```

---

## Running without Docker

Requires Java 17 and a MySQL 8.0.16+ server. The easiest path is to run only the database in Docker:

```bash
docker compose up -d mysql
```

Then start the application against it (compose publishes MySQL on 3307):

```bash
DB_PORT=3307 ./mvnw spring-boot:run
```

Every setting is overridable by environment variable:

| Variable | Default |
|---|---|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `3306` / `support_hub` |
| `DB_USERNAME` / `DB_PASSWORD` | `support_hub` / `support_hub` |
| `SERVER_PORT` | `8080` |
| `JWT_EXPIRY_SECONDS` | `3600` |
| `BOOTSTRAP_ADMIN_USERNAME` / `BOOTSTRAP_ADMIN_PASSWORD` | `admin` / `admin` |
| `BOOTSTRAP_AGENT_USERNAME` / `BOOTSTRAP_AGENT_PASSWORD` | `agent` / `agent` |

---

## Tests

```bash
./mvnw test
```

41 tests, no database required — they run entirely on mocks.

| Class | Covers |
|---|---|
| `UserServiceImplTest` | Profile read and partial update, conflict on a taken email |
| `CustomerServiceImplTest` | Creation rules, agent resolution, listing scope, visibility |
| `TicketServiceImplTest` | Ownership, per-role query dispatch, status transitions |
| `CustomerControllerSecurityTest` | The `@PreAuthorize` annotations, against the real `SecurityConfig` |

The service tests need no Spring context because services take the caller as an `AuthenticatedUser`
parameter rather than reading `SecurityContextHolder`. Security-relevant cases are marked `SECURITY`
in their display names and cover the rules that are expensive to get wrong:

- an agent naming another agent when creating a customer is refused, not silently redirected
- another agent's customer reports as missing rather than forbidden
- an agent passing someone else's `agentId` to the listing still gets only their own
- a customer cannot open a ticket in another customer's name
- tickets do not leak sideways between two customers of the same agent
- the raw password never reaches the repository

`CustomerControllerSecurityTest` imports the real `SecurityConfig` rather than a test stand-in, so a
mistake in the actual filter chain fails the build. It was validated by deleting `@PreAuthorize` from
the listing endpoint and confirming the test failed with `403 expected but 200`.

---

## Project layout

```
src/main/java/com/surense/supporthub/
├── bootstrap/     DataInitializer - seeds admin and agent when absent
├── config/        SecurityConfig, JwtConfig, OpenApiConfig
├── dto/           request and response records
├── entity/        User, Ticket, Role, TicketStatus
├── exception/     BadRequestException, NotFoundException, ConflictException
├── repository/    Spring Data JPA repositories
├── security/      AuthenticatedUser, UserDetailsService, JWT converter, 401/403 responder
├── service/       business logic and authorization decisions
├── validation/    @NullOrNotBlank
└── web/           controllers and the exception handler

src/main/resources/db/migration/V1__init.sql
```

---

