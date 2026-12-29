# AI use

This project was built with Claude Code (Anthropic's coding assistant, model Claude Opus 5.6). The AI wrote most of what is in this repository, including this file. The split below is meant to make that clear.

## What I decided

- The original stack: Java 21, Spring Boot, PostgreSQL, Flyway, JWT security, Testcontainers and Docker Compose.
- The scope: the features in the task and nothing extra, with no microservices, caching or message queues.
- The rules that had to hold: one registration per student enforced by the database, no overbooking under concurrent requests, role checks on every organizer endpoint, organizers limited to their own events, drafts hidden from students, and proper error codes.
- The process: design first, no code until I approved it, tests that must not be weakened to pass, and synthetic data only.
- Approving the design in DESIGN.md, and moving from Spring Boot 3 to 4 after the AI pointed out that 3.x was out of support.

## What the AI produced

- The design proposal in DESIGN.md: the schema, the endpoints, the row-locking approach, the alternatives, and the assumptions. I approved it as a whole.
- All of the Java code, the SQL migration, the seed data, the Docker files and the tests.
- README.md, PROGRESS.md and this file.

## What went wrong along the way

- The first search test failed because the test client encoded `%` twice. The test's request was wrong, so the client was fixed and the assertion was kept.
- One concurrency test sometimes failed because it expected at least one capacity edit to succeed. Losing every race is a valid result, so that status check was corrected. The check for overbooking did not change.
- Compose first reported the app as ready before its migrations had run, so loading the demo data failed. This was found by running the setup steps for real, and fixed with a health check.

## How it was checked

- The full test suite runs against a real PostgreSQL database.
- The AI removed each row lock in a copy of the project and confirmed that the concurrency tests then failed.
- The AI ran the main workflows over HTTP against the app started with Docker Compose.
- Library versions were checked against Spring Initializr, Maven Central, and the Spring Boot and springdoc documentation.
