# Progress

Deadline: 5 January 2027, 11:59 PM IST.

| Phase | Status |
|---|---|
| 1. Design | Done, approved |
| 2. Scaffold, migrations, entities, core endpoints | Done |
| 3. Security and tests | Done, 55 tests pass |
| 4. README, Swagger check, AI_USE.md, final review | Done |

## Last verification (29 December 2026)

- `./mvnw clean test`: 55 run, 0 failures, 0 errors, 0 skipped.
- With the row locks removed in a copy of the project, the concurrency tests failed, as they should.
- The overbooking and capacity-edit races were repeated 25 times each with no failure.
- The README's Docker steps were followed from a clean copy, and the main workflows were run over HTTP.
- `./mvnw spring-boot:run` works against the Compose database.
- The app refuses to start when `JWT_SECRET` is missing or too short.

## Changes from the approved design

DESIGN.md has been updated to match each of these.

| Change | Why |
|---|---|
| Spring Boot 4.2.1 instead of 3.x | 3.x is out of free support. Approved before the build started. |
| Browsing and saving have no service class | They have no business rules, so a service would only forward calls. |
| New error code `PASSWORD_TOO_LONG` | BCrypt's limit is in bytes, which the normal length check cannot express. |
| Codes such as `BAD_REQUEST` and `NOT_FOUND` for errors Spring raises itself | Every error body has a `code`, including those outside the design's list. |
| Upper limits on `q` (100 characters) and `page` (100000) | Very large page numbers overflow the database offset. |
| An event ending before it starts is reported under `errors.timeRange` | The rule involves two fields, so it belongs to neither. |
| Error bodies have no `type` or `instance` field | Both are optional in RFC 9457, and this Spring version leaves them out by default. `code` already identifies the error. |
| The lock is `FOR NO KEY UPDATE` | This is what Hibernate sends to PostgreSQL. It still makes registrations for the same event wait for each other. |

## Open

- Testing was on macOS with Colima only. Windows, Linux and Docker Desktop have not been tried.
