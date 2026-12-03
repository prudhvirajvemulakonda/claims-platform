-- Transactional outbox, consumer de-duplication and claimant notifications.

create table outbox_event (
    id             uuid        primary key,          -- the event id consumers de-duplicate on
    seq            bigserial   not null unique,      -- publish order; the poller reads by seq
    aggregate_type varchar(50) not null,
    aggregate_id   uuid        not null,
    event_type     varchar(50) not null,
    payload        jsonb       not null,
    created_at     timestamptz not null default now(),
    published_at   timestamptz
);

create index ix_outbox_event_unpublished on outbox_event (seq) where published_at is null;

create table processed_event (
    event_id     uuid         not null,
    consumer     varchar(100) not null,
    processed_at timestamptz  not null default now(),
    primary key (event_id, consumer)
);

create table notification (
    id              uuid        primary key,
    recipient_id    uuid        not null references app_user (id),
    claim_id        uuid        not null references claim (id),
    type            varchar(30) not null check (type in ('CLAIM_SUBMITTED', 'INFO_REQUESTED', 'CLAIM_APPROVED',
                                                         'CLAIM_DECLINED', 'CLAIM_CLOSED')),
    message         text        not null,
    source_event_id uuid        not null unique,
    created_at      timestamptz not null default now(),
    read_at         timestamptz
);

create index ix_notification_recipient on notification (recipient_id, created_at desc);
