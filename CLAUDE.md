# CLAUDE.md

## About this project
Claims platform for motor and property claims in 6 APAC markets.
Two types of users: CLAIMANT and CLAIMS_OFFICER. Both use the same Angular app.
Backend first. Frontend only if time is left.

## Stack
- Java 25, Spring Boot, Maven wrapper
- PostgreSQL 17 with Flyway
- Kafka with Spring Kafka
- Angular 21, standalone components
- Tests: JUnit 5, AssertJ, Testcontainers

## Rules
- Money is BigDecimal plus currency code. Never double.
- Claim status changes only through the state machine. No setStatus().
- Don't return entities from controllers. Use records as DTOs.
- Save events to the outbox table in the same transaction. Don't call KafkaTemplate inside a transaction.
- Kafka consumers must handle duplicate events (check event id).
- Use @Version on Claim.
- Claimants can only see their own claims. Check this in the backend.
- No CORS *, don't turn off security, no secrets in code.
- Every DB change is a new Flyway file. Don't edit old ones.
- Constructor injection only.

## How I want you to work
- Show me a plan before big changes and wait for my ok.
- Only change what the task needs.
- Run build and tests before you say it's done.
- If you are not sure about something, ask me. Don't guess.
- Don't commit. I will commit.