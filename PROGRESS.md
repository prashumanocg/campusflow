# Progress

Deadline: 5 January 2027, 11:59 PM IST.

| Phase | Status |
|---|---|
| 1. Design | Done |
| 2. Scaffold, migrations, entities, core endpoints | Done |
| 3. Security and tests | Done |
| 4. Documentation, Swagger check, final review | Done |
| 5. Review before submission | Done |
| 6. Final fixes: deleted-user tokens, localhost binding | Done, 66 tests pass |

## Last verification (29 December 2026)

Run on the final code:

- `./mvnw clean test`: 66 run, 0 failures, 0 errors, 0 skipped. The new deleted-user test failed with `500` before the fix.
- With both row locks removed in a copy, the overbooking tests failed in three runs out of three.
- `docker compose up -d --build --wait` from a clean copy: the app is healthy, the seed script loads, and Swagger UI, login and registration work.
- `./mvnw spring-boot:run` listens on `127.0.0.1` only. It answers on `localhost` and refuses connections to the computer's network address.
- A deleted user's token gets `401` for browsing, registering, saving and creating an event, in both setups.

Run on the version before the deleted-user token and localhost binding fixes, and not repeated in full:

- Nine faults were put into a copy of the project one at a time, including each row lock and the unique constraint removed. The tests caught all nine.
- The README's Docker steps were followed from a clean copy, with the images built without a cache and with changed ports. The schema, seed script and Swagger UI all worked.
- `./mvnw spring-boot:run` works against the Compose database and uses the ports in `.env`.
- The student and organizer workflows and the documented errors were run over HTTP: 827 checks passed and none failed.
- The app refuses to start when `JWT_SECRET` is missing or too short.

## Review before submission (29 December 2026)

The review found no way around the login, role, ownership or draft rules, and no way to overbook an event. These problems were confirmed and fixed:

| Problem | Fix |
|---|---|
| A badly encoded query such as `?q=100%` returned `500` | Returns `400 VALIDATION_FAILED` |
| Start and end times less than a microsecond apart returned `500` | Returns `400 VALIDATION_FAILED` |
| Capacity `5000.9` was saved as `5000`, and category `1` as `CULTURAL` | Both return `400 BAD_REQUEST` |
| Ports 5432 and 8080 were fixed, so setup failed if either was in use | `DB_PORT` and `APP_PORT` can be set in `.env` |
| The overbooking test usually passed even without the row lock | Added a test with one seat, which failed in every run without the lock |
| No test for the database's unique constraint, most CSV formula characters, the order of saved events and of a student's registrations, the capacity limit, or editing a closed event after it starts | Tests added |
| A token for a user no longer in the database got `500` when registering, saving or creating an event, and still worked for reading | Returns `401 UNAUTHENTICATED` everywhere |
| `./mvnw spring-boot:run` accepted connections from the whole network | Listens on `127.0.0.1`. The Docker image sets `SERVER_ADDRESS=0.0.0.0` so that Compose can reach it |
| Swagger did not mention `PASSWORD_TOO_LONG`, and two test descriptions in DESIGN.md were inaccurate | Corrected |

Found but left alone:

- The token check looks up the user id only. If the database is reset and filled again, an old token works for whichever new user has the same id, until it expires.
- If the database is unreachable, a request with a token gets a `500` in Spring's default format, without `code`. The user lookup fails before the request reaches the code that formats errors.
- Login answers faster for an unknown email than for a wrong password. Signup already says when an email is taken, so this gives nothing extra away.
- An `Accept` header the API cannot satisfy gets `406` after the change has been saved. This is standard Spring behaviour.
- Broken Unicode characters in names are stored as `?`.

## Changes from the original design

DESIGN.md has been updated to match each of these.

| Change | Why |
|---|---|
| Spring Boot 4.2.1 instead of 3.x | 3.x is out of free support. |
| Browsing and saving have no service class | They have no business rules, so a service would only forward calls. |
| New error code `PASSWORD_TOO_LONG` | BCrypt's limit is in bytes, which the normal length check cannot express. |
| Codes such as `BAD_REQUEST` and `NOT_FOUND` for errors Spring raises itself | Every error body has a `code`, including those outside the design's list. |
| Upper limits on `q` (100 characters) and `page` (100000) | Very large page numbers overflow the database offset. |
| An event ending before it starts is reported under `errors.timeRange` | The rule involves two fields, so it belongs to neither. |
| Error bodies have no `type` or `instance` field | Both are optional in RFC 9457, and this Spring version leaves them out by default. `code` already identifies the error. |
| The lock is `FOR NO KEY UPDATE` | This is what Hibernate sends to PostgreSQL. It still makes registrations for the same event wait for each other. |

## Open

- Testing was on macOS with Colima only. Windows, Linux and Docker Desktop have not been tried.
