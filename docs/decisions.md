# Architecture Decision Log

Short records of the key decisions, the options considered, and why. One entry per decision.

---

## Template

### ADR-NNN: <title>

- **Status:** Proposed / Accepted / Superseded
- **Context:** <the problem or force driving the decision>
- **Options considered:** <A, B, C>
- **Decision:** <what was chosen>
- **Consequences:** <trade-offs accepted, what this makes harder>

---

## Decisions

### ADR-001: Backend stack

- **Status:** Accepted
- **Context:** About 3.5 hours of build time. The domain needs a strict state machine, exact money handling, transactional outbox and solid integration tests against real Postgres and Kafka.
- **Options considered:** C#/.NET, Java/Spring Boot
- **Decision:** Java 25 + Spring Boot (Web, Data JPA, Security, Spring Kafka), PostgreSQL 17 with Flyway, Maven wrapper. Tests with JUnit 5, AssertJ and Testcontainers. Money is `BigDecimal` + ISO currency code; `Claim` uses `@Version` for optimistic locking.
- **Consequences:** Mature support for every piece we need and fast to scaffold. JPA needs care: status changes only through the state machine (no `setStatus()`), and controllers return record DTOs, never entities.

### ADR-002: Service boundaries

- **Status:** Accepted
- **Context:** Claimants report and track claims; officers assess them and managers need outstanding liability (exposure) and workload. Limited time.
- **Options considered:** (A) one `claims-service` owning claims, reserves, information requests and notifications; (B) `claims-service` plus a separate `reporting-service` fed by Kafka events.
- **Decision:** (A). One service, one database. Domain model:
  - `Claim` (status, assigned officer, currency, cached `outstanding_reserve`, `@Version`), `ClaimStatusHistory`, `InformationRequest`, `Notification`.
  - Reads and writes are split on purpose: commands go through the JPA aggregate (`Claim` + `ClaimService`, state machine, `@Version`); queries (lists, detail, workload, exposure) are plain SQL via JdbcTemplate returning records, so reporting queries don't bend the domain model.
  - Outstanding liability = append-only `ReserveMovement` ledger (INITIAL / ADJUST / PAYMENT / RELEASE). The ledger is the source of truth; `Claim.outstanding_reserve` is a cache updated in the same transaction, so exposure is a cheap `GROUP BY`. Totals are per market and currency, no FX.
  - Status flow: SUBMITTED → UNDER_REVIEW → (INFO_REQUESTED ⇄ UNDER_REVIEW) → APPROVED → CLOSED, or → DECLINED; claimant can WITHDRAW before a decision. Claimant: submit, answer info request, withdraw. Officer: pick up, request info, adjust reserve, approve, decline, close. After pick-up only the assigned officer can act on the claim. All allowed moves live in one table (`ClaimStateMachine`); there is no `setStatus()`.
- **Insurance assumptions:**
  - One claim = one policy, one incident, in the policy's currency.
  - "Outstanding liability" = case reserve not yet paid (incurred − paid). No IBNR.
  - An officer must set an initial reserve when picking up a claim.
  - Settlement is a single payment; no partial payments.
  - DECLINED is final (no dispute or reopen). No claimant drafts: creating a claim submits it.
  - Officers are not restricted by team or market.
  - Policies are seeded reference data; no coverage or limit checks.
  - Markets: the brief says "6 APAC markets" but doesn't name them. Assumed list: SG, HK, MY, TH, ID, AU, held in a `market` reference table (code, name, default currency) seeded by Flyway; `policy.market` and `claim.market` are FKs to it.
  - Claim numbers are `CLM-<market>-<year>-<number>` from one DB sequence, zero-padded to at least 6 digits and allowed to grow; the year is the UTC year.
- **Consequences:** Exposure and workload are strongly consistent and simple to query. **Next step:** a separate `reporting-service` consuming the outbox events into its own read model. Not built now because (1) managers need correct numbers right now, and an event-fed read model would be eventually consistent; (2) it adds a second deployable, schema and consumer for no functional gain at this size; (3) the outbox events already carry what it would need, so extracting it later doesn't need changes to the claims-service.
  **Next step:** reassign a claim to another officer (e.g. a team lead moving work). Not built; until then a claim stays with the officer who picked it up.

### ADR-003: What uses REST and what uses Kafka

- **Status:** Accepted
- **Context:** Commands and queries from the UI need immediate answers. Claimants also need to be told about progress and decisions without the claim transaction depending on Kafka.
- **Options considered:** (A) REST only; (B) REST for UI, Kafka for domain events via a transactional outbox; (C) publish to Kafka directly from the service layer.
- **Decision:** (B).
  - REST: all claimant and officer commands and queries, including exposure and workload (sync queries on the claims DB).
  - Kafka: domain events (`ClaimSubmitted`, `InformationRequested`, `ClaimApproved`, `ClaimDeclined`, `ClaimClosed`, …). Every state change writes an `outbox_event` row in the same transaction; a scheduled poller publishes and marks it sent. `KafkaTemplate` is never called inside a business transaction.
  - A notification consumer stores claimant notifications (submitted, info requested, approved, declined, closed), exposed at `GET /api/claimant/notifications`. This is how the claimant "receives decisions". It ignores duplicates by recording event ids in `processed_event`.
  - Ordering: the poller publishes in `outbox_event.seq` order. `seq` is insert order, not commit order, but per-claim order is still safe: `@Version` on `Claim` stops two transactions on the same claim from both committing, so a claim's events are written one transaction after another. The Kafka key is the claim id, so they stay in order on one partition.
  - The notification consumer lives in claims-service for now: there is no time for another deployable and database, and it is already decoupled. It only reads `claims.events` (own group `claims-notifications`), has no code dependency on the claim domain, and writes only its own tables (`notification`, `processed_event`). **Next step:** move it to a notification-service: new service, move those two tables, drop the `notification` FKs to `claim` and `app_user`.
- **Consequences:** Delivery is at-least-once, so consumers must be idempotent. Notifications appear with a small delay. The poller runs as a single instance; to run more, it would claim rows with `SELECT … FOR UPDATE SKIP LOCKED`.

### ADR-004: Frontend structure for two user types

- **Status:** Accepted
- **Context:** CLAIMANT and CLAIMS_OFFICER use the same Angular app. Frontend is lower priority than the backend.
- **Options considered:** (A) two separate apps; (B) one app with role-based lazy-loaded areas.
- **Decision:** (B). Angular 21 (as generated; not upgraded to 22 for time) standalone components with signals, `/claimant` and `/staff` lazy route areas with role guards. Credentials are kept in memory only; `GET /api/me` checks them and gives the role for routing.
  - Auth: HTTP Basic against seeded users, bcrypt passwords, stateless (no sessions). Stands in for OIDC. Seed passwords come from configuration, not code.
  - Guards are only for UX; the backend enforces roles and that claimants see only their own claims. Another claimant's claim returns 404 for reads and commands alike, so its existence isn't revealed.
  - Claimant responses never include reserves: a case reserve is the insurer's internal estimate. Staff responses do include them.
  - Every POST/PUT takes a JSON body, even moves with nothing to send (withdraw, close take an optional `{"note": …}`, saved as the history reason). This keeps the `application/json` rule without exceptions, and Swagger then sends the header too.
  - CSRF protection is off. That is safe only because our clients (Angular, Swagger) set the `Authorization` header themselves; browsers cache Basic credentials after a native login popup and then send them automatically, which would make CSRF possible. So a 401 has no `WWW-Authenticate: Basic` header (no popup, just a problem+json body), and every POST/PUT requires `Content-Type: application/json`, which a cross-site form can't send without a CORS preflight. CORS allows only `http://localhost:4200`.
- **Consequences:** One build and shared components. HTTP Basic is not production auth; moving to OIDC changes the security config and the frontend login, not the domain.
