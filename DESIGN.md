# CampusFlow: design

CampusFlow is the backend for a VIT campus events platform. Students find events and register for them. Organizers create events, publish them and manage who has registered. There is no frontend; the API is used through Swagger UI or any HTTP client.

## 1. Requirements

**Students** can

- browse and search upcoming events
- save and unsave events
- register for an event and cancel a registration
- see their own registrations

**Organizers** can

- create an event as a draft, edit it and publish it
- close registrations
- view the registrants of their events and export them as CSV

**Rules the system must never break**

1. A student has at most one registration per event.
2. An event never has more registrations than its capacity, even when many requests arrive together.
3. Only organizers can use organizer endpoints, and only on their own events.
4. Students never see draft events.

## 2. Architecture

One Spring Boot application and one PostgreSQL database.

```
HTTP request
   -> Security filter chain   checks the JWT and the role
   -> Controller              reads the request, validates it, returns the response
   -> Service                 business rules and transactions (skipped where there are none)
   -> Repository              database queries (Spring Data JPA)
   -> PostgreSQL              tables, constraints, row locks
```

Code is grouped by feature, so everything about registrations sits in one package:

| Package | Contents |
|---|---|
| `auth` | signup, login, user entity, token creation |
| `event` | event entity, student browsing, organizer event management |
| `registration` | register, cancel, registrant list, CSV export |
| `saved` | save and unsave |
| `common` | security configuration, error handling |

Browsing and saving have no rules beyond their query, so those two controllers call their repository directly. A service there would only pass calls along.

Controllers send and receive Java records (DTOs), never JPA entities. This keeps fields such as `password_hash` out of responses, and the table layout can change without changing the API.

## 3. Database schema

Flyway creates the schema. Hibernate only validates it (`ddl-auto=validate`). All timestamps are `timestamptz`.

**users**

| Column | Type | Constraints |
|---|---|---|
| id | bigint identity | primary key |
| email | varchar(255) | not null, unique, `CHECK (email = lower(email))` |
| password_hash | varchar(100) | not null |
| full_name | varchar(100) | not null |
| role | varchar(20) | not null, `STUDENT` or `ORGANIZER` |

**events**

| Column | Type | Constraints |
|---|---|---|
| id | bigint identity | primary key |
| organizer_id | bigint | not null, foreign key to users, indexed |
| title | varchar(150) | not null |
| description | varchar(5000) | not null |
| category | varchar(20) | not null, `TECHNICAL`, `CULTURAL`, `SPORTS`, `WORKSHOP` or `OTHER` |
| venue | varchar(150) | not null |
| starts_at | timestamptz | not null, indexed |
| ends_at | timestamptz | not null, `CHECK (ends_at > starts_at)` |
| capacity | int | not null, `CHECK (capacity BETWEEN 1 AND 5000)` |
| status | varchar(20) | not null, `DRAFT`, `PUBLISHED` or `CLOSED` |

**registrations**

| Column | Type | Constraints |
|---|---|---|
| id | bigint identity | primary key |
| event_id | bigint | not null, foreign key to events |
| student_id | bigint | not null, foreign key to users, indexed |
| registered_at | timestamptz | not null |
| | | **`UNIQUE (event_id, student_id)`** |

**saved_events**

| Column | Type | Constraints |
|---|---|---|
| id | bigint identity | primary key |
| student_id | bigint | not null, foreign key to users |
| event_id | bigint | not null, foreign key to events |
| saved_at | timestamptz | not null |
| | | `UNIQUE (student_id, event_id)` |

The unique constraint on `registrations` also gives an index starting with `event_id`, so counting an event's registrations needs no extra index.

### Event lifecycle

```
DRAFT --publish--> PUBLISHED --close registrations--> CLOSED
```

| Status | Students can see it | Students can register |
|---|---|---|
| DRAFT | no | no |
| PUBLISHED | yes | yes, until it starts or fills up |
| CLOSED | yes | no |

Status only moves forward. "Full" and "started" are not statuses: they are worked out from the registration count and the clock, so they can never be out of date.

## 4. API

Base path is `/api`. Bodies are JSON and times are ISO-8601 in UTC, for example `2027-01-20T12:30:00Z`.

Every endpoint except signup and login needs `Authorization: Bearer <token>`. These responses apply throughout and are not repeated in the tables:

- `401 UNAUTHENTICATED` when the token is missing, invalid or expired, or its user no longer exists
- `403 FORBIDDEN` when the token is valid but the role is wrong
- `400` when the body or a parameter fails validation

Signup and login need no token, but an invalid one is still rejected with `401`, so clients should leave the header out there.

### Auth

| Method and path | Role | Request | Success | Errors |
|---|---|---|---|---|
| `POST /auth/signup` | public | `email`, `password`, `fullName` | `201` `id, email, fullName, role` | `400 PASSWORD_TOO_LONG`, `409 EMAIL_TAKEN` |
| `POST /auth/login` | public | `email`, `password` | `200` `accessToken, expiresInSeconds` | `401 BAD_CREDENTIALS` |

Signup always creates a `STUDENT`. Passwords must be 8 to 72 characters, otherwise the error is `VALIDATION_FAILED`. `PASSWORD_TOO_LONG` covers passwords within that limit that take more than 72 bytes, which BCrypt cannot use. Letters such as `é` take two bytes each.

### Browsing

| Method and path | Role | Request | Success | Errors |
|---|---|---|---|---|
| `GET /events` | any logged-in user | query: `q`, `category`, `page` (0), `size` (20, max 100) | `200` page of `EventResponse`, soonest first, as `content` and `page` | |
| `GET /events/{id}` | any logged-in user | | `200` `EventResponse` | `404 EVENT_NOT_FOUND` |

`GET /events` returns events that are `PUBLISHED` or `CLOSED` and have not started. `q` is a case-insensitive match on title, description and venue, up to 100 characters. `page` can go up to 100000. `GET /events/{id}` also works for past events, because a student's registrations can point to them. A draft returns `404` here for everybody.

`EventResponse`: `id, title, description, category, venue, startsAt, endsAt, capacity, seatsLeft, status, organizerName`

### Student actions

| Method and path | Role | Request | Success | Errors |
|---|---|---|---|---|
| `PUT /events/{id}/save` | STUDENT | | `204` | `404 EVENT_NOT_FOUND` |
| `DELETE /events/{id}/save` | STUDENT | | `204` | |
| `GET /me/saved-events` | STUDENT | | `200` list of `EventResponse` | |
| `POST /events/{id}/registration` | STUDENT | | `201` `registeredAt, event` | `404 EVENT_NOT_FOUND`, `409 ALREADY_REGISTERED`, `409 REGISTRATION_CLOSED`, `409 EVENT_STARTED`, `409 EVENT_FULL` |
| `DELETE /events/{id}/registration` | STUDENT | | `204` | `404 REGISTRATION_NOT_FOUND`, `409 EVENT_STARTED` |
| `GET /me/registrations` | STUDENT | | `200` list of `registeredAt, event` | |

Saving twice, or unsaving something that was not saved, still returns `204`. The student is always taken from the token and never from the request, so one student cannot act for another.

### Organizer actions

| Method and path | Role | Request | Success | Errors |
|---|---|---|---|---|
| `POST /organizer/events` | ORGANIZER | event fields | `201` `EventResponse` with status `DRAFT` | |
| `GET /organizer/events` | ORGANIZER | | `200` list of own events, drafts included | |
| `GET /organizer/events/{id}` | ORGANIZER, owner | | `200` `EventResponse` | `404` |
| `PUT /organizer/events/{id}` | ORGANIZER, owner | event fields | `200` `EventResponse` | `404`, `409 EVENT_STARTED`, `409 CAPACITY_BELOW_REGISTERED` |
| `POST /organizer/events/{id}/publish` | ORGANIZER, owner | | `200` `EventResponse` | `404`, `409 INVALID_STATUS`, `409 EVENT_STARTED` |
| `POST /organizer/events/{id}/close-registrations` | ORGANIZER, owner | | `200` `EventResponse` | `404`, `409 INVALID_STATUS` |
| `GET /organizer/events/{id}/registrants` | ORGANIZER, owner | | `200` list of `fullName, email, registeredAt` | `404` |
| `GET /organizer/events/{id}/registrants/export` | ORGANIZER, owner | | `200` `text/csv` download, same columns | `404` |

Event fields: `title, description, category, venue, startsAt, endsAt, capacity`. All are required, `startsAt` must be in the future and `endsAt` must be after it. A fractional `capacity` or a number in place of a category name is rejected as `400 BAD_REQUEST` instead of being converted. `EVENT_STARTED` on `PUT` applies to published and closed events. A draft whose start time has passed can still be edited, since nobody has seen it.

`404` in this table is always `EVENT_NOT_FOUND`, and it covers both "no such event" and "not your event".

### Error format

Errors use Spring's `ProblemDetail` (the RFC 9457 standard) plus a `code` that a client can check without reading the English text:

```json
{
  "title": "Conflict",
  "status": 409,
  "detail": "This event is full.",
  "code": "EVENT_FULL"
}
```

Validation errors have the code `VALIDATION_FAILED`. When specific fields are at fault, an extra `errors` object maps each one to its message; an event that ends before it starts is reported under `timeRange`. Errors that Spring detects itself, such as unreadable JSON or an unknown path, use the name of the HTTP status as their code: `BAD_REQUEST`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`. A few malformed URLs, such as `/api/events//1`, are refused by Spring Security or Tomcat before they reach the application, and get their default `400` response without a `code`. An unexpected failure returns `500 INTERNAL_ERROR` with a generic message; the details go to the log only. The one exception is a database outage: the user lookup during the token check fails first, and the `500` has Spring's default body.

## 5. Preventing overbooking

### The problem

One seat is left. Two requests each count the registrations, both see a free seat, and both insert a row. The event is now overbooked. The code looks correct when read line by line, because the bug is in the gap between counting and inserting.

### The solution: lock the event row

Registering is a single transaction:

1. Load the event **with a row lock** (`@Lock(PESSIMISTIC_WRITE)`, which Hibernate sends to PostgreSQL as `SELECT ... FOR NO KEY UPDATE`).
2. Reject if the student is already registered, registrations are closed or the event has started.
3. Count the registrations. Reject if the count has reached capacity.
4. Insert the registration and commit. The commit releases the lock.

```
Student A                          Student B
lock event 12      (gets it)
                                   lock event 12      (waits)
count = 49 of 50   -> insert
commit             (lock released)
                                   (gets the lock)
                                   count = 50 of 50   -> 409 EVENT_FULL
```

Only requests for the same event wait for each other. Registrations for different events run in parallel.

Three details matter:

- **Every operation that affects the rule takes the same lock.** Editing capacity, publishing and closing also lock the event row first. An organizer cannot lower the capacity to 40 in the gap where registration number 41 is being added.
- **It depends on the `READ COMMITTED` isolation level**, which is PostgreSQL's default and is also set explicitly on these methods. The count runs as a new statement after the lock is obtained, so it sees the row that the previous transaction committed. Under `REPEATABLE READ` the count could use an older snapshot and miss it.
- **Cancelling does not need the lock.** It only frees a seat. The worst case is that someone registering at the same instant is told the event is full, which is safe.

### Alternatives considered

| Approach | Why it was not chosen |
|---|---|
| Counter column with `UPDATE events SET registered = registered + 1 WHERE id = ? AND registered < capacity` | Works and holds the lock for less time. It stores the same fact twice, so a counter bug would leave it disagreeing with the real rows. It is the next step if one event gets very heavy traffic. |
| Optimistic locking with `@Version` | Best when conflicts are rare. Registration opening is when conflicts are most common, so many requests would fail and need retry code. |
| `synchronized` in Java | Only works inside one running copy of the app. It breaks as soon as a second copy is started. |

### One registration per student

The lock already makes the "already registered" check reliable. The `UNIQUE (event_id, student_id)` constraint is still there because the database should enforce the rule even if a later code change forgets the check. If the constraint is ever hit, the API returns `409`, not `500`.

## 6. Security

- **Passwords** are hashed with BCrypt.
- **Login** returns a JWT signed with HMAC-SHA256. It holds the user id, the role and an expiry one hour away. The signing key comes from the `JWT_SECRET` environment variable, and the app refuses to start if it is missing or shorter than 32 bytes.
- **Token checking** uses Spring Security's own JWT support (`oauth2-resource-server`), not a hand-written filter. One check is added to it: the user in the token must still exist. That costs one primary key lookup per request, and without it a deleted user's token would keep working until it expired.
- **Role check:** one rule covers everything under `/api/organizer/**`. A new organizer endpoint is protected as soon as its path starts with that prefix.
- **Ownership check:** organizer queries search by event id and organizer id together, so another organizer's event is simply not found.
- **CSRF protection is off.** CSRF attacks rely on browsers attaching cookies automatically, and this API reads its token from a header instead.
- **Network:** the app listens on `127.0.0.1` by default, because the demo passwords are public. The Docker image listens on all of the container's addresses, and Compose publishes the port on `127.0.0.1` only.
- **CSV export:** spreadsheet programs run cells that begin with `=`, `+`, `-` or `@` as formulas. A student could sign up with such a name, so those cells are prefixed with `'` before export.

## 7. Key decisions

| Decision | Why |
|---|---|
| One application, one database | Nothing in the requirements needs more, and one transaction can protect the registration rules. |
| Spring Boot 4.2 on Java 21 | It is the current stable line. The last 3.x release stopped getting free updates in June 2026. |
| PostgreSQL | The data is relational, and the two hardest rules need constraints and row locks. |
| Flyway owns the schema | Every schema change is a reviewed SQL file, and each environment ends up with the same tables. |
| Lock the event row when registering | It is correct under concurrency and simple: everyone queues for the event, then counts. |
| Count registrations instead of storing a counter | There is one source of truth, so nothing can go out of step. |
| Cancelling deletes the row | The seat is freed, and the unique constraint allows registering again with no special case. The cost is losing cancellation history. |
| `404` for drafts and for other organizers' events | `403` would confirm that the event exists. |
| `403` for the wrong role | The user is known but not allowed, and there is nothing to hide about the endpoint itself. |
| Public signup creates students only | If the request could choose a role, anyone could make themselves an organizer. |
| JWT instead of server sessions | There is no browser frontend, and the server does not have to store sessions. The cost is that a token cannot be revoked before it expires, so expiry is short. |
| Published events stay editable until they start | Venues and times change in practice. Capacity cannot go below the number already registered. |
| `PUT` for save, `POST` for register | Saving twice is harmless, so it is idempotent. Registering twice is a conflict the student should hear about. |
| Only `GET /events` is paginated | It is the only list that keeps growing. The rest are limited by one user's activity or by the capacity limit of 5000. |
| Search uses `LIKE` | A campus has hundreds of events, not millions, so a simple scan is fast enough. |
| Tests run on real PostgreSQL through Testcontainers | The locking and constraints are PostgreSQL behaviour. An in-memory database could pass tests that production would fail. |

## 8. Assumptions

1. An account is either a student or an organizer. Someone who needs both uses two accounts.
2. Organizer accounts are created by the platform's maintainers. In this version that means the seed script or SQL.
3. Each event has exactly one organizer account. A club can use one account for the whole club.
4. Users must log in to browse, since this is a campus platform.
5. Any email address can sign up. Checking for a VIT domain would prove little without also verifying the address.
6. Registration is free and first come, first served.
7. Registrations stop when the event starts, even if the organizer never closed them.
8. Students can cancel until the event starts, including after registrations are closed.
9. A `CLOSED` event stays in the upcoming list, so students can still find its time and venue.
10. Closing registrations is permanent in this version.
11. A student may register for two events at the same time of day.

## 9. Testing

Integration tests send real HTTP requests to the running application with a PostgreSQL container behind it. The list of endpoints for the token and role checks is read from Spring at run time. The tests also state how many endpoints they expect, so adding one that needs a token fails the test until someone updates the count.

| Area | What is checked |
|---|---|
| Overbooking | 50 students register at the same moment for 10 seats: exactly 10 succeed, 40 get `409`, and the table has 10 rows. The same test runs with a single seat |
| Duplicates | one student sends the same registration many times at once: exactly one row exists. A direct SQL insert shows that the database refuses a duplicate too |
| Capacity edit during registration | the count never ends above the capacity |
| Other races | cancelling, saving and signing up many times at once never causes a `500` |
| Roles | every organizer endpoint returns `401` without a token and `403` for a student |
| Ownership | organizer B gets `404` on every action on organizer A's event |
| Drafts | not in the list or search, and `404` by id, save and register |
| Lifecycle | invalid status changes, closed events and started events are rejected |
| Cancel | the seat is freed and the student can register again |
| CSV | commas, quotes and formula-like names are written safely |
| Auth | duplicate email, wrong password, expired token, tampered token, token of a deleted user |

The concurrency tests were also run with each row lock removed, to confirm that they can fail. Without the lock in `register`, an event with 10 seats ended up with as many as 18 registrations, and an event with one seat ended up with 10. The one-seat test is the more reliable of the two: the app opens 10 database connections by default, so only about 10 requests run at once, and those can fill 10 seats exactly without showing the bug.

## 10. Out of scope

Frontend, payments, notifications, file uploads, event check-in, and deployment.

## 11. Future work

- Waitlist that fills a seat when someone cancels
- Cancelling an event, reopening registrations and deleting drafts
- An admin role for approving organizers
- Email verification or VIT single sign-on
- Refresh tokens and logout
- Rate limiting on login and registration
- Student registration number on the profile and in the CSV
- More filters, such as date range
- Full-text search if the number of events grows
- Cancellation history
