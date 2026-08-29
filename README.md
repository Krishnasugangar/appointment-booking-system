# Appointment Booking System

A full-stack appointment booking application built with **Spring Boot 3** and **React 18**.

The interesting part of a booking system is not the CRUD - it is what happens when two
people click "book" on the same slot at the same moment, and what happens when they
are in different timezones. This project is built around those two problems.

![Slot grid](docs/screenshot-dashboard.png)

<p align="center">
  <img src="docs/screenshot-booking-modal.png" alt="Booking confirmation modal" width="720">
</p>

---

## Table of contents

- [What it does](#what-it-does)
- [Tech stack](#tech-stack)
- [Quick start](#quick-start)
- [Architecture](#architecture)
- [How double-booking is prevented](#how-double-booking-is-prevented)
- [How time is handled](#how-time-is-handled)
- [API reference](#api-reference)
- [Error contract](#error-contract)
- [Data model](#data-model)
- [Testing](#testing)
- [Configuration](#configuration)
- [Project layout](#project-layout)

---

## What it does

- Browse providers and see a day's slots at a glance, colour-coded **Available / Booked / Cancelled**
- Book a slot in two clicks, as a saved profile or by entering new details
- Cancel a booking
- Concurrent bookings of the same slot resolve to exactly one winner; everyone else gets a
  clear "this slot was just booked by someone else" message rather than a duplicate appointment
- All times stored in UTC and rendered in the viewer's own timezone

---

## Tech stack

| Layer | Technology |
| --- | --- |
| Backend | Java 17+, Spring Boot 3.3, Spring Web, Spring Data JPA, Hibernate 6 |
| Database | MySQL 8 (production), H2 (zero-setup demo and tests) |
| Frontend | React 18, Vite 5, Tailwind CSS 3, Axios, date-fns, react-hot-toast |
| Tooling | Lombok, springdoc-openapi (Swagger UI), JUnit 5, Mockito, AssertJ |

---

## Quick start

### Option A - no database to install (recommended for a first run)

The `h2` profile runs the whole backend on an in-memory database and seeds it with
providers, users and two weeks of slots.

```bash
# Terminal 1 - backend on http://localhost:8080
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=h2

# Terminal 2 - frontend on http://localhost:5173
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>.

> The seeder only generates **weekday** slots, so a Saturday or Sunday will correctly show
> "No slots on this day". Pick a weekday in the date strip.

### Option B - with MySQL

```bash
docker compose up -d mysql     # MySQL 8 on :3306, database `appointment_db`

cd backend && mvn spring-boot:run
cd frontend && npm install && npm run dev
```

Without Docker, create the database and point the app at it:

```bash
DB_HOST=localhost DB_PORT=3306 DB_NAME=appointment_db \
DB_USERNAME=root  DB_PASSWORD=yourpassword \
mvn spring-boot:run
```

### Useful URLs

| | |
| --- | --- |
| App | <http://localhost:5173> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| OpenAPI JSON | <http://localhost:8080/v3/api-docs> |
| H2 console (`h2` profile) | <http://localhost:8080/h2-console> |

---

## Architecture

```
React (Vite)
   │  axios, /api proxied to :8080
   ▼
Controller   ← @Valid request DTOs, HTTP concerns only
   │
Service      ← @Transactional boundaries, business rules
   │
Repository   ← Spring Data JPA, fetch-joined queries
   │
Entity       ← state transitions + @Version optimistic lock
   │
MySQL
```

Each layer only knows the one below it:

- **Controllers** parse and validate input, then delegate. No business logic.
- **Services** own transaction boundaries. Every service has an interface, so the
  transactional implementation can be swapped or mocked.
- **Entities** own their own state transitions. `slot.book(user, now)` is what decides
  whether a booking is legal - not an `if` statement scattered across a service.
- **Mappers** convert entities to DTOs, so JPA concerns never leak into JSON.

---

## How double-booking is prevented

`AppointmentSlot` carries a JPA `@Version` column, which turns every update into a
compare-and-swap:

```sql
UPDATE appointment_slots
   SET status = 'BOOKED', booked_by_user_id = ?, version = version + 1
 WHERE id = ? AND version = ?
```

When two transactions both read the row as `AVAILABLE`, both try this update. The first
commits and bumps the version to 1. The second matches **zero rows**, Hibernate raises an
optimistic locking failure, and the service converts it into `409 SLOT_UNAVAILABLE`.

Three details make this work in practice:

1. **The status check is not the safety mechanism.** Checking `status == AVAILABLE` produces
   a friendly error for the common case (the slot was taken a minute ago). It cannot prevent
   the actual race, because both transactions pass the check before either commits. The
   version column is what makes double-booking impossible.

2. **`saveAndFlush`, not `save`.** Flushing inside the service forces the versioned `UPDATE`
   to execute where the conflict can still be caught and translated. With a plain `save`, the
   failure would surface at commit time - after the method returned, too late to map to a
   meaningful response.

3. **A safety net in the exception handler.** `GlobalExceptionHandler` also handles
   `OptimisticLockingFailureException`, so a conflict raised outside the service's own
   try/catch still returns 409 rather than 500.

This is verified by a test that fires ten simultaneous bookings at one slot and asserts
exactly one succeeds, nine are rejected, and the row ends at `version = 1`. The same race
run over real HTTP produces the same result:

```
REJECTED user=1 http=409 code=SLOT_UNAVAILABLE     (x9)
WON      user=2 version=1
Winners: 1 / 10
```

**Why optimistic and not pessimistic locking?** Booking conflicts are rare - the overwhelming
majority of requests touch a slot nobody else wants. Optimistic locking costs nothing on the
happy path, whereas `SELECT ... FOR UPDATE` would serialise every read of a popular provider's
calendar. Under sustained contention on a single row the trade-off would flip.

---

## How time is handled

**Everything is stored as UTC.** `start_time` and `end_time` are `Instant`s - absolute points
on the timeline with no zone attached.

Three things enforce this end to end:

- `hibernate.jdbc.time_zone=UTC` makes Hibernate bind and read every timestamp in UTC,
  regardless of the JVM's or database server's own zone. Without it, values silently shift
  by the local offset.
- The JVM default zone is pinned to UTC at start-up, so behaviour does not change with the
  host.
- Jackson serialises instants as ISO-8601 (`2026-09-01T09:30:00Z`), never as epoch numbers.

**A calendar date is not a point in time.** `2026-09-01` only becomes a time range once a zone
is applied, so the availability endpoints accept an optional `zoneId`:

```
GET /api/v1/appointments/available?providerId=1&date=2026-09-01&zoneId=Asia/Kolkata
```

`DayWindow` converts that into the half-open UTC interval `[start, end)`. Using
`atStartOfDay(zone)` rather than adding 24 hours means daylight-saving transitions are handled
correctly - a spring-forward day is 23 hours long, and there is a test asserting exactly that.

The React client sends its own zone from `Intl.DateTimeFormat().resolvedOptions().timeZone` and
renders instants through `date-fns`, which converts to local time automatically. A slot seeded
at `09:00Z` shows as **14:30** to a viewer in India - the same instant, displayed correctly.

---

## API reference

Base path: `/api/v1`

### Providers

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/providers` | List all providers |
| `GET` | `/providers/{id}` | Fetch one provider |

### Appointments

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/appointments/available?providerId&date&zoneId` | Bookable slots only |
| `GET` | `/appointments/schedule?providerId&date&zoneId` | Every slot, any status (drives the grid) |
| `POST` | `/appointments/book` | Book a slot — `{ "slotId": 1, "userId": 1 }` |
| `POST` | `/appointments/cancel/{slotId}` | Cancel a booking |

### Users

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/users` | List users |
| `GET` | `/users/{id}` | Fetch one user |
| `GET` | `/users/by-email?email=` | Look up by email |
| `POST` | `/users` | Register — idempotent on email |
| `GET` | `/users/{id}/appointments` | A user's booked appointments |

`/available` returns only bookable slots as the specification requires; `/schedule` exists
because the calendar grid also has to render booked and cancelled blocks.

### Example

```bash
curl "http://localhost:8080/api/v1/appointments/available?providerId=1&date=2026-08-31&zoneId=UTC"

curl -X POST http://localhost:8080/api/v1/appointments/book \
  -H "Content-Type: application/json" \
  -d '{"slotId": 2, "userId": 1}'
```

```json
{
  "id": 2,
  "providerId": 1,
  "providerName": "Dr. Anita Rao",
  "startTime": "2026-08-31T09:30:00Z",
  "endTime": "2026-08-31T10:00:00Z",
  "durationMinutes": 30,
  "status": "BOOKED",
  "bookedBy": { "id": 1, "name": "Priya Sharma", "email": "priya.sharma@example.com" },
  "bookedAt": "2026-08-29T18:05:02.603Z",
  "version": 1
}
```

---

## Error contract

Every failure returns the same shape from `@RestControllerAdvice`, so the client has one
structure to parse. The HTTP status says *how* to react; the `code` says *what* happened,
without parsing prose.

```json
{
  "timestamp": "2026-08-29T18:05:33.610Z",
  "status": 409,
  "error": "Conflict",
  "code": "SLOT_UNAVAILABLE",
  "message": "This slot was just booked by someone else. Please pick another time.",
  "path": "/api/v1/appointments/book"
}
```

| Code | Status | Cause |
| --- | --- | --- |
| `SLOT_UNAVAILABLE` | 409 | Slot already taken, or lost the optimistic-locking race |
| `CONCURRENT_MODIFICATION` | 409 | Optimistic lock failure outside the booking path |
| `DUPLICATE_RESOURCE` | 409 | Uniqueness violation, e.g. duplicate email |
| `RESOURCE_NOT_FOUND` | 404 | Unknown provider, slot or user |
| `INVALID_BOOKING` | 400 | Business rule broken — past slot, cancelling an unbooked slot |
| `VALIDATION_FAILED` | 400 | Bean-validation failure; includes a `fieldErrors` array |
| `INVALID_PARAMETER` | 400 | Unparseable query parameter, e.g. `date=31-08-2026` |
| `INVALID_DATE_TIME` | 400 | Unknown timezone id |
| `MALFORMED_REQUEST_BODY` | 400 | Body missing or not valid JSON |
| `INTERNAL_ERROR` | 500 | Anything unforeseen; logged with a stack trace, never leaked |

Validation failures name the offending fields:

```json
{
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "One or more fields are invalid.",
  "fieldErrors": [{ "field": "slotId", "message": "slotId is required" }]
}
```

---

## Data model

```
providers                users
─────────                ─────
id (PK)                  id (PK)
name                     name
specialization           email  (UNIQUE)
bio                      phone

              appointment_slots
              ─────────────────
              id (PK)
              provider_id        FK → providers
              start_time         UTC instant
              end_time           UTC instant
              status             AVAILABLE | BOOKED | CANCELLED
              booked_by_user_id  FK → users, null unless BOOKED
              booked_at
              cancelled_at
              version            ← optimistic lock
              created_at / updated_at

              UNIQUE (provider_id, start_time)
              INDEX  (provider_id, start_time), (status), (booked_by_user_id)
```

Notes:

- `UNIQUE (provider_id, start_time)` makes it impossible to create two slots that start at the
  same moment for the same provider — a second line of defence independent of application code.
- `status` is persisted as a string, so reordering the enum can never corrupt existing rows.
- Cancelling moves a slot to `CANCELLED` and detaches the user. Cancelled slots are not
  re-offered, which is why the enum distinguishes them from `AVAILABLE`.

---

## Testing

```bash
cd backend && mvn verify
```

45 tests, covering four levels:

| Suite | What it proves |
| --- | --- |
| `AppointmentSlotTest` | The entity's state machine — booking a past slot, double booking, cancelling something never booked |
| `AppointmentServiceImplTest` | Business rules with mocks and a **fixed clock**, so "in the past" is deterministic; includes optimistic-lock translation |
| `AppointmentApiIntegrationTest` | Full HTTP round trips against a real database — routing, validation, JSON contract, every error code |
| `ConcurrentBookingIntegrationTest` | Ten threads racing for one slot; asserts exactly one winner and `version = 1` |
| `DayWindowTest` | Timezone conversion, including a 23-hour daylight-saving day |

The concurrency test is deliberately **not** `@Transactional` — a test-managed transaction
would keep every thread on one connection and the race would never happen.

```bash
cd frontend && npm run build     # production build
```

---

## Configuration

Backend settings live in `backend/src/main/resources/application.properties` and can all be
overridden by environment variables.

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | MySQL location |
| `DB_NAME` | `appointment_db` | Database name |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `root` | Credentials |
| `app.seed.enabled` | `true` | Seed demo data when the database is empty |
| `app.seed.days-ahead` | `14` | How far ahead to generate slots |
| `app.seed.working-day-start` / `-end` | `09:00` / `17:00` | Working hours, UTC |
| `app.seed.slot-duration-minutes` | `30` | Slot length |
| `app.cors.allowed-origins` | `http://localhost:5173,…` | Origins allowed to call the API |

Frontend settings go in `frontend/.env` (see `.env.example`). By default the Vite dev server
proxies `/api` to `http://localhost:8080`, so development needs no CORS at all.

Profiles: default = MySQL, `h2` = in-memory demo, `test` = in-memory for the test suite.

---

## Project layout

```
.
├── backend/
│   └── src/main/java/com/portfolio/appointment/
│       ├── config/        Clock, CORS, OpenAPI, demo data seeder
│       ├── controller/    REST endpoints
│       ├── domain/        JPA entities + state transitions
│       ├── dto/           Request/response records
│       ├── exception/     Custom exceptions + GlobalExceptionHandler
│       ├── mapper/        Entity → DTO
│       ├── repository/    Spring Data JPA
│       ├── service/       Interfaces + transactional implementations
│       └── util/          DayWindow (date + zone → UTC interval)
├── frontend/
│   └── src/
│       ├── api/           Axios client + endpoint wrappers
│       ├── components/    Header, ProviderSelect, DatePicker, SlotGrid, SlotCard, BookingModal
│       ├── hooks/         useProviders, useDaySchedule
│       └── utils/         date-fns formatting helpers
└── docker-compose.yml     MySQL 8, pinned to UTC
```

---

## Licence

MIT
