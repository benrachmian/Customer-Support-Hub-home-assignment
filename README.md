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
- [Design decisions](#design-decisions)
- [Known limitations](#known-limitations)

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

## Design decisions

### One `users` table for all three roles

Separate `admins`, `agents` and `customers` tables would force login to probe three places to resolve
one username, and username uniqueness across them could not be enforced by a constraint. A single
table with a `role` column and a self-referencing `agent_id` keeps login to one indexed lookup.

`role` is a single column rather than a `user_roles` join table because the roles are mutually
exclusive — an agent is never also a customer. A many-to-many would model a state that cannot exist.

### The database rejects impossible users

An owning agent is meaningful only for customers, so a nullable `agent_id` could otherwise hold
nonsense. A `CHECK` constraint makes those rows impossible:

```sql
CONSTRAINT chk_users_agent_only_for_customers CHECK (
    (role  = 'CUSTOMER' AND agent_id IS NOT NULL) OR
    (role <> 'CUSTOMER' AND agent_id IS NULL))
```

This needs **MySQL 8.0.16+**; older servers parse `CHECK` and silently ignore it. The database cannot
also verify that `agent_id` points at a row whose role is `AGENT`, because that is a cross-row
condition — the service layer enforces that half, and there is a test for it.

### `agent_id` on `users`, not a membership table

The specification's hardest query is *"agents search tickets created by their own customers"*. With
the agent on the user row it is a single join:

```sql
SELECT t.* FROM tickets t JOIN users o ON t.owner_id = o.id WHERE o.agent_id = :agentId
```

Only customers carry a non-null `agent_id`, so admin- and agent-owned tickets fall out of the join
with no role filter needed. A join table would have added a hop to every ownership check and would
have permitted many agents per customer without an extra unique constraint.

### `CHAR(36)` for UUID keys

UUIDs keep sequential integers out of public URLs, so the id space cannot be walked and row counts do
not leak. Stored as `CHAR(36)` rather than `BINARY(16)`: 20 bytes more per key, and InnoDB copies the
primary key into every secondary index entry, so that cost multiplies. In exchange the ids are
readable in any SQL client without `BIN_TO_UUID()`. At this scale readability wins; at volume
`BINARY(16)` with a time-ordered UUID would be the better trade.

The entities need `@JdbcTypeCode(SqlTypes.CHAR)`, because Hibernate maps `UUID` to `binary(16)` on
MySQL regardless of what the migration declares.

### Flyway owns the schema

`spring.jpa.hibernate.ddl-auto` is `validate`, never `update`. Flyway creates the schema and Hibernate
only checks that the entities match it, failing fast at startup on a mismatch rather than silently
altering tables.

Roles and statuses are `VARCHAR` plus a `CHECK` rather than MySQL `ENUM`, so adding a value is an
application change instead of an `ALTER TABLE`. Timestamps are `DATETIME(6)` rather than `TIMESTAMP`,
which has a 2038 ceiling and applies implicit session-timezone conversion; the application writes UTC.

### Resources you cannot see return 404, not 403

A `403` on someone else's customer or ticket would confirm the id is real, which is all an attacker
needs to enumerate the customer base. "Does not exist", "is not a customer" and "belongs to another
agent" all collapse into one indistinguishable 404. Wrong credentials and an unknown username also
return the same 401 for the same reason.

### The caller is a parameter, not a thread-local

Services take an `AuthenticatedUser` argument instead of reading `SecurityContextHolder`. The
dependency is visible in the signature, the services stay unit-testable without a Spring context, and
they keep working off the request thread. It also means the authentication mechanism can change
without touching a single service — the JWT converter rebuilds `AuthenticatedUser` from token claims,
so controllers and services never learn that tokens exist.

Role checks live in `@PreAuthorize` on the controller; ownership checks live in the service, where
the data needed to answer them is.

### PATCH really is partial

`PATCH /api/users/me` treats a null field as "leave unchanged", so `{"fullName":"New Name"}` does not
blank the email. That rules out `@NotBlank`, which rejects null — hence the small `@NullOrNotBlank`
constraint, which passes on null and rejects blank. An empty body is a 400 rather than a silent
success.

One consequence worth naming: a plain DTO cannot distinguish `{"email": null}` from `{}` — both
arrive as null. Here that is harmless, since neither column is nullable and there is no legitimate way
to set a field to null. Distinguishing them would need a wrapper type such as `JsonNullable`.

### Errors are handled in two places, deliberately

`@RestControllerAdvice` cannot see 401s and 403s raised inside the security filter chain, because
filters run before the `DispatcherServlet` — a request without a token is rejected long before a
controller is chosen. `SecurityErrorResponder` implements `AuthenticationEntryPoint` and
`AccessDeniedHandler` so those responses match the shape of every other error.

### Ticket listings fetch their owner in one query

`TicketResponse` exposes the owner's username, and `@ManyToOne` associations are lazy, so a page of
20 tickets would issue 21 queries. Every finder in `TicketRepository` carries
`@EntityGraph(attributePaths = "owner")`, which turns that into a single join. Verified against SQL
logs: one statement returns a page of tickets with their owners.

`spring.jpa.open-in-view` is `false`, so this kind of problem surfaces as an error during development
rather than as silent extra queries in production.

### Paging returns an explicit shape

Endpoints return a `PageResponse` record rather than Spring's `Page`, whose JSON structure is unstable
across versions and would leak framework internals into the API contract.

### Why not Spring Authorization Server

The specification says *"use Spring OAuth to authenticate a user via username/password credentials"*.
The password grant that phrase describes was **removed in OAuth 2.1**, and Spring Authorization Server
does not implement it — supporting it would mean writing a custom grant with its own
`AuthenticationConverter` and `AuthenticationProvider`.

This project instead uses `spring-boot-starter-oauth2-resource-server` to validate bearer tokens and
Spring Security's own `NimbusJwtEncoder` to issue them from a login endpoint. No JWT handling is
hand-rolled and no custom filters exist: Spring's OAuth2 machinery does the work. The result is closer
to the literal requirement — a username and password are exchanged for a token — than any grant the
authorization server actually supports.

A full authorization server would be the right choice the moment third-party clients, scopes or
consent screens enter the picture.

### The first users are created in code, not in a migration

MySQL has no BCrypt function, so seeding users in SQL would mean pasting a hash generated offline into
a migration — publishing a password equivalent in a public repository, and pinning the cost factor
into a file that can never be edited once applied. `DataInitializer` runs on `ApplicationReadyEvent`,
hashes with the same encoder the application uses everywhere, and creates nothing if the usernames
already exist.

### Container image

A two-stage build: the first stage compiles with the Maven wrapper, the second starts from a JRE and
copies only the jar, so no compiler, sources or Maven cache ship. Dependencies are resolved before the
sources are copied, so editing a Java file does not invalidate the cached dependency layer. The
process runs as an unprivileged user, sizes its heap from the container's memory limit rather than the
host's, and `exec`s so the JVM is PID 1 and receives `SIGTERM` for a graceful shutdown.

The application waits on a MySQL healthcheck rather than plain `depends_on`, because a started
container and a server accepting connections are different moments.

---

## Known limitations

Deliberate scope choices, listed rather than hidden:

- **The signing key is generated on every boot.** Restarting invalidates outstanding tokens, and two
  instances could not verify each other's. A real deployment would load a persisted key or a JWKS
  endpoint.
- **No refresh token.** Access tokens live one hour and there is no renewal; a client re-authenticates.
- **Roles are copied into the token at issue time**, so a role change does not take effect until the
  token expires. The short lifetime is the mitigation.
- **`PATCH /api/tickets/{id}/status` is not in the specification.** It exists because without a way to
  move a ticket off `OPEN`, the `status` column and the search filter built on it could never be
  exercised. Removing it is a one-file change.
- **There is no endpoint that creates agents.** The specification never says who does, so agents are
  seeded. Adding an admin-only user-creation endpoint would be the natural next step.
- **Default bootstrap passwords are weak and documented.** They are development defaults, overridable
  by environment variable, and the application logs a warning when it uses them.
- **`users.role` is not indexed.** With three distinct values the optimiser would almost certainly scan
  regardless, so the admin-wide customer listing accepts a scan.
- **No integration tests against a real database.** The unit tests use mocks; Testcontainers would add
  a layer that exercises Flyway, the constraints and the JPA mappings together.
- **The image is 383 MB**, mostly the JRE base. An Alpine base would land near 200 MB, and `jlink` with
  a stripped runtime lower still, at the cost of running the JVM on musl.
- **Single-implementation service interfaces.** `UserService`, `CustomerService`, `TicketService` and
  `AuthService` each have exactly one implementation. Conventional in Spring codebases, and arguably
  indirection that has not earned its place yet.
