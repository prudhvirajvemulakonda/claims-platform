# Claims Platform

Take-home assessment: a claims platform for motor and property claims across six APAC markets.
Claimants report incidents, track claims, respond to information requests and receive decisions.
Claims staff pick up, assess and progress claims, and see team workload and liability exposure.

## Stack

| Layer | Choice |
| --- | --- |
| Backend | Java 25, Spring Boot |
| Frontend | Angular 21 |
| Database | PostgreSQL 17 + Flyway |
| Messaging | Apache Kafka (KRaft, single node) |
| Local runtime | Docker Compose |

## Repository layout

```
claims-platform/
├── backend/
│   └── claims-service/      # core claims service (reporting-service added later)
├── frontend/                # Angular 21 app (claimant + staff areas)
├── docs/
│   └── decisions.md         # architecture decision log
├── docker-compose.yml       # Postgres + Kafka for local development
├── AI_JOURNAL.md            # running log of AI usage
└── README.md
```

## Running locally

Prerequisites: JDK 25 (`JAVA_HOME` must point to it; the build stops with a clear error otherwise) and Docker.

```bash
# 1. Postgres + Kafka
docker compose up -d

# 2. Local config (git-ignored): DB_PASSWORD and SEED_USER_PASSWORD
cd backend/claims-service
cp .env.example .env

# 3. Build and test (Testcontainers: Docker must be running)
./mvnw verify

# 4. Run with the dev profile, which seeds test users and policies
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

The API runs on http://localhost:8080. Swagger UI: http://localhost:8080/swagger-ui.html (click **Authorize** and log in with a test user).

Frontend (Node 24, in a second terminal from the repo root; `/api` is proxied to `localhost:8080`):

```bash
cd frontend
npm install
npm start          # http://localhost:4200
```

### Test users (dev profile)

All use the password set as `SEED_USER_PASSWORD` in `.env`.

| Username | Role | Market | Policies |
| --- | --- | --- | --- |
| `claimant.sg` | CLAIMANT | SG | `POL-SG-MOTOR-0001`, `POL-SG-PROP-0001` (SGD) |
| `claimant.id` | CLAIMANT | ID | `POL-ID-MOTOR-0001`, `POL-ID-PROP-0001` (IDR) |
| `officer.sg` | CLAIMS_OFFICER | SG | |
| `officer.au` | CLAIMS_OFFICER | AU | |

## Architecture

One Spring Boot service (`claims-service`) with one PostgreSQL database. Decisions and trade-offs are in [docs/decisions.md](docs/decisions.md).

- **Writes** go through the `Claim` aggregate (JPA, `@Version`). Status changes only through one state-machine table. Each change saves the claim, a status-history row and an outbox event in one transaction.
- **Outstanding liability** is an append-only reserve ledger; `claim.outstanding_reserve` caches its sum in the same transaction.
- **Reads** (lists, workload, exposure) are plain SQL returning records, separate from the write model on purpose.
- **Events:** a poller publishes the outbox to Kafka topic `claims.events` (key = claim id). A notification consumer in the same service turns them into claimant notifications and skips duplicates by event id.
- **Security:** HTTP Basic against bcrypt hashes, stateless, standing in for OIDC. Claimants use `/api/claimant/**`, officers `/api/staff/**`. A claimant only ever sees their own claims (another claimant's claim is a 404).

## What's built

- Claimant API: my policies, submit a claim, list my claims, claim detail with history, answer an information request, withdraw, my notifications. `GET /api/me` returns the logged-in user's role.
- Staff API: unassigned queue, my claims, claim detail, pick up (with initial reserve), request info, set reserve, approve, decline, close.
- Angular frontend: login (credentials in memory only), role-guarded lazy areas. Claimant: submit claim (policy dropdown), my claims, claim detail with answer box, notifications. Staff: unassigned queue with pick-up, my queue, claim detail with request info / approve / decline / close. Backend error messages are shown on failed actions.
- Workload per officer (open claims, age buckets 0–7 / 8–30 / 31+ days, waiting on claimant) and exposure (outstanding reserve by market and currency).
- Transactional outbox → Kafka → idempotent notification consumer.
- Errors as problem+json (400, 401, 403, 404, 409, 415). CORS only for `http://localhost:4200`.
- Tests: state-machine and money unit tests; integration tests with Testcontainers for migrations and constraints, the claim flow with a ledger check after every step, API security, and Kafka (publish + duplicate delivery).

Stubbed: policies are seeded reference data (no cover checks), payment is a single "close" step, no documents/attachments, no FX.

### Known gaps

- No test for `GET /api/claimant/notifications`.
- No frontend tests (only `ng build`), and the UI has no withdraw, set-reserve, workload or exposure screens (the API has them; use Swagger).
- No dead-letter topic: a Kafka record that keeps failing in the notification consumer is retried twice, then logged and skipped.
- No unit `ClaimTest` for these `Claim` rules: a reserve in the wrong currency, a non-positive reserve, a non-assigned officer acting on a claim, `adjustReserve`, and `withdraw`.

## Time spent

| Session | Start | End | Notes |
| --- | --- | --- | --- |
| 1 | | | |

## What I'd do next

- **reporting-service:** its own read model fed by `claims.events`, once reporting needs outgrow sync queries (see ADR-002).
- **Reassign claim:** let a team lead move a claim to another officer.
- **JWT/OIDC** instead of HTTP Basic.
- **`ConcurrentUpdateIT`:** two concurrent moves on one claim; one fails on `@Version`, leaving exactly one history row and one outbox row.
- **`DevSeederIT`:** the seeder is idempotent and stores bcrypt hashes (checked manually so far).
