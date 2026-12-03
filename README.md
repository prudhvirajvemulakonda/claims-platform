# Claims Platform

Take-home assessment: a claims platform for motor and property claims across six APAC markets.
Claimants report incidents, track claims, respond to information requests and receive decisions.
Claims staff pick up, assess and progress claims, and see team workload and liability exposure.

## Stack

| Layer | Choice |
| --- | --- |
| Backend | Java 25, Spring Boot |
| Frontend | Angular 22 |
| Database | PostgreSQL 17 + Flyway |
| Messaging | Apache Kafka (KRaft, single node) |
| Local runtime | Docker Compose |

## Repository layout

```
claims-platform/
├── backend/
│   └── claims-service/      # core claims service (reporting-service added later)
├── frontend/                # Angular 22 app (claimant + staff areas)
├── docs/
│   └── decisions.md         # architecture decision log
├── docker-compose.yml       # Postgres + Kafka for local development
├── AI_JOURNAL.md            # running log of AI usage
└── README.md
```

## Running locally

> To be completed as the build progresses.

Prerequisites: JDK 25 (`JAVA_HOME` must point to it; the build stops with a clear error otherwise) and Docker.

```bash
# 1. Infrastructure
docker compose up -d

# 2. Local config: copy the example env file (git-ignored; holds DB_PASSWORD)
cd backend/claims-service && cp .env.example .env

# 3. Backend (tests use Testcontainers, so Docker must be running)
./mvnw verify
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"   # dev profile seeds users and policies

# 4. Frontend (from the repo root)
cd frontend && npm install && npm start
```

## Architecture

> To be completed. See `docs/decisions.md` for the decision log.

## What's built / what's stubbed

> To be completed.

### Known gaps

- No unit `ClaimTest` for these `Claim` rules: a reserve in the wrong currency, a non-positive reserve, a non-assigned officer acting on a claim, `adjustReserve`, and `withdraw`.
- No `ConcurrentUpdateIT` (two concurrent moves on one claim: one fails on `@Version`, exactly one history row and one outbox row).
- No `DevSeederIT` (seeder is idempotent and stores bcrypt hashes; checked manually only).
- No dead-letter topic: a Kafka record that keeps failing in the notification consumer is retried twice, then logged and skipped.

## Time spent

| Session | Start | End | Notes |
| --- | --- | --- | --- |
| 1 | | | |

## What I'd do next

> To be completed.
