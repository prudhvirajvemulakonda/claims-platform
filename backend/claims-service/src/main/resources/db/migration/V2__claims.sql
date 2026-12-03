-- Claims, their status audit trail and information requests.

-- Claim numbers: CLM-<market>-<year>-<6 digits>, e.g. CLM-SG-2026-000042.
-- One global sequence (numbers never repeat across markets or years). The year is the UTC year.
-- MAXVALUE stops at 999999 with an error instead of silently producing a 7-digit or truncated number.
create sequence claim_number_seq maxvalue 999999 no cycle;

create function next_claim_number(p_market varchar) returns varchar
    language sql
    volatile
as
$$
select 'CLM-' || p_market || '-' || to_char(now() at time zone 'UTC', 'YYYY') || '-'
           || lpad(nextval('claim_number_seq')::text, 6, '0')
$$;

create table claim (
    id                  uuid          primary key,
    claim_number        varchar(30)   not null unique,
    policy_id           uuid          not null references policy (id),
    claimant_id         uuid          not null references app_user (id),
    assigned_officer_id uuid          references app_user (id),
    market              varchar(2)    not null references market (code),
    line                varchar(20)   not null check (line in ('MOTOR', 'PROPERTY')),
    incident_date       date          not null,
    description         text          not null,
    status              varchar(20)   not null check (status in ('SUBMITTED', 'UNDER_REVIEW', 'INFO_REQUESTED',
                                                                 'APPROVED', 'DECLINED', 'CLOSED', 'WITHDRAWN')),
    currency            varchar(3)    not null,
    -- Cache of sum(reserve_movement.amount); updated in the same transaction as each movement.
    outstanding_reserve numeric(19, 2) not null default 0 check (outstanding_reserve >= 0),
    submitted_at        timestamptz   not null,
    status_changed_at   timestamptz   not null,
    version             bigint        not null default 0,
    -- Target of the reserve ledger's (claim_id, currency) FK: a movement can't be in another currency.
    constraint uq_claim_id_currency unique (id, currency)
);

create index ix_claim_claimant on claim (claimant_id);
create index ix_claim_officer_status on claim (assigned_officer_id, status);
create index ix_claim_status_submitted on claim (status, submitted_at);

create table claim_status_history (
    id          bigserial   primary key,
    claim_id    uuid        not null references claim (id),
    from_status varchar(20),
    to_status   varchar(20) not null,
    actor_id    uuid        not null references app_user (id),
    reason      text,
    occurred_at timestamptz not null
);

create index ix_claim_status_history_claim on claim_status_history (claim_id, occurred_at);

create table information_request (
    id           uuid        primary key,
    claim_id     uuid        not null references claim (id),
    question     text        not null,
    requested_by uuid        not null references app_user (id),
    requested_at timestamptz not null,
    answer       text,
    answered_by  uuid        references app_user (id),
    answered_at  timestamptz,
    status       varchar(10) not null check (status in ('OPEN', 'ANSWERED')),
    constraint chk_information_request_answer check (
        (status = 'OPEN' and answer is null and answered_by is null and answered_at is null)
        or (status = 'ANSWERED' and answer is not null and answered_by is not null and answered_at is not null)
    )
);

create index ix_information_request_claim on information_request (claim_id);
-- At most one open request per claim.
create unique index uq_information_request_one_open on information_request (claim_id) where status = 'OPEN';
