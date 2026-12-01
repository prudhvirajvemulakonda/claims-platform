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

```bash
# 1. Infrastructure
docker compose up -d

# 2. Backend
cd backend/claims-service && ./mvnw spring-boot:run

# 3. Frontend
cd frontend && npm install && npm start
```

## Architecture

> To be completed. See `docs/decisions.md` for the decision log.

## What's built / what's stubbed

> To be completed.

## Time spent

| Session | Start | End | Notes |
| --- | --- | --- | --- |
| 1 | | | |

## What I'd do next

> To be completed.
