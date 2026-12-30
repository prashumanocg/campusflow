# CampusFlow

Backend for a VIT campus events platform. Students search for events, save them, and register or cancel. Organizers create draft events, publish them, close registrations, and view or export the list of registrants.

There is no frontend. Use Swagger UI or any HTTP client.

- [DESIGN.md](DESIGN.md): architecture, schema, API, decisions and assumptions
- [AI_USE.md](AI_USE.md): AI use disclosure
- [PROGRESS.md](PROGRESS.md): status and changes from the original design

## Stack

Java 21, Spring Boot 4.2.1 (Web MVC, Data JPA, Security), PostgreSQL 18, Flyway, springdoc-openapi 3.3.1, JUnit, Testcontainers, Maven, Docker Compose.

## Run it

You need Docker with Compose. The commands here need a Unix shell (macOS, Linux, or WSL / Git Bash on Windows). Windows has not been tested.

1. Create `.env` with a freshly generated signing key:

   ```bash
   sed "s|^JWT_SECRET=.*|JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')|" .env.example > .env
   ```

2. Start PostgreSQL and the app. The database tables are created on startup.

   ```bash
   docker compose up -d --build --wait
   ```

3. Load the demo data (optional):

   ```bash
   docker compose exec -T db psql -q -v ON_ERROR_STOP=1 -U campusflow -d campusflow < seed/seed.sql
   ```

4. Open Swagger UI at <http://localhost:8080/swagger-ui.html>.

If port 5432 or 8080 is already in use (a local PostgreSQL often takes 5432), add `DB_PORT=5433` or `APP_PORT=8081` to `.env` and run step 2 again. With a different `APP_PORT`, use that port in the Swagger URL. If the app container exits, `docker compose logs app` shows why.

Stop with `docker compose down`. Add `-v` to delete the database as well.

## Try it

The demo accounts all use the password `campusflow-demo`:

| Email | Role |
|---|---|
| `coding.club@campusflow.example` | organizer |
| `music.club@campusflow.example` | organizer |
| `asha@campusflow.example`, `ravi@campusflow.example`, `meera@campusflow.example`, `kabir@campusflow.example` | student |

In Swagger UI, call `POST /api/auth/login`, copy `accessToken` from the response, click **Authorize** and paste it. Tokens last one hour.

The Git and GitHub Workshop is already full, so registering for it as Asha returns `409 EVENT_FULL`.

Signup only creates students. Organizer accounts come from the seed script or from SQL; the reason is in DESIGN.md.

## Environment variables

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `JWT_SECRET` | yes | | Key that signs access tokens, at least 32 bytes. The app will not start without it. |
| `DB_PASSWORD` | yes | | Database password |
| `DB_URL` | no | `jdbc:postgresql://localhost:${DB_PORT}/campusflow` | JDBC URL. Compose sets its own. |
| `DB_USERNAME` | no | `campusflow` | Database user. Compose sets its own. |
| `DB_PORT` | no | `5432` | Port PostgreSQL gets on your machine |
| `APP_PORT` | no | `8080` | Port the app gets on your machine |

`.env` is ignored by Git.

## Run without the app container

This needs JDK 21. Maven is downloaded by the wrapper, and the app reads `.env` from the project folder. Run this way, it only accepts connections from your own computer.

```bash
docker compose up -d --wait db
```

```bash
./mvnw spring-boot:run
```

If the full stack is already running, stop its app first with `docker compose stop app`, since both use the same port.

## Tests

The tests need JDK 21 and a running Docker. Testcontainers starts its own PostgreSQL, so Compose does not have to be running.

```bash
./mvnw test
```

With Colima instead of Docker Desktop, first tell Testcontainers where the Docker socket is:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock" TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

## Code layout

```
src/main/java/com/campusflow/
  auth/           signup, login, users
  event/          browsing for students, event management for organizers
  registration/   register, cancel, registrant list, CSV export
  saved/          saved events
  common/         security, error handling, OpenAPI settings
src/main/resources/db/migration/   Flyway migrations
seed/seed.sql                      synthetic demo data
```
