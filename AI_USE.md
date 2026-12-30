# AI use

CampusFlow was built with Claude Code (Claude Opus 5.6, with Sonnet 5.6 and Haiku 5.5 used in the review). AI wrote the code, tests and documentation in this repository, including this file. I set the direction and approved the design and the final changes.

## Official requirements

CodeChef-VIT asked for the backend of a campus events platform, without a frontend. Students discover, search, save and register for events, and can cancel and see their registrations. Organizers draft, edit and publish events, close registrations, and view and export registrants. The stack, architecture, database design and APIs were left open.

## My decisions

- **Stack:** Java 21, Spring Boot, PostgreSQL, Flyway, JWT security, Testcontainers and Docker Compose. I approved Spring Boot 4 instead of 3 on the AI's advice, because 3.x was out of free support.
- **Scope:** only what the task needs, with no microservices, caching or message queues.
- **Correctness rules:** one registration per student per event, no overbooking under concurrent requests, role and ownership checks for organizers, drafts hidden from students, and proper error codes.
- **Approvals:** the design before any code was written, and the review's corrections. I also chose which reported limitations to fix and which to accept.

## AI-generated work

- **Architecture:** the schema, API, row-locking approach, assumptions and the reasoning in DESIGN.md. I approved these as a whole.
- **Implementation:** the Java code, SQL migration, seed data and Docker setup.
- **Testing:** the integration and concurrency tests, and the end-to-end checks over HTTP.
- **Code review:** a review before submission in which separate AI agents examined the project, corrected what they found and checked the corrections. I requested the review, but did not find or fix the problems myself.
- **Documentation:** README.md, DESIGN.md and PROGRESS.md.

The test results and known limitations are in PROGRESS.md.
