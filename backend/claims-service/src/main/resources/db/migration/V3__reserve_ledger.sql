-- Append-only reserve ledger. Outstanding liability of a claim = sum(amount).
-- Payments and releases are negative; claim.outstanding_reserve caches the sum.

create table reserve_movement (
    id         uuid           primary key,
    claim_id   uuid           not null,
    type       varchar(10)    not null check (type in ('INITIAL', 'ADJUST', 'PAYMENT', 'RELEASE')),
    amount     numeric(19, 2) not null,
    currency   varchar(3)     not null,
    reason     text,
    created_by uuid           not null references app_user (id),
    created_at timestamptz    not null,
    constraint fk_reserve_movement_claim_currency
        foreign key (claim_id, currency) references claim (id, currency),
    constraint chk_reserve_movement_sign check (
        (type = 'INITIAL' and amount > 0)
        or (type = 'ADJUST' and amount <> 0)
        or (type in ('PAYMENT', 'RELEASE') and amount < 0)
    )
);

create index ix_reserve_movement_claim on reserve_movement (claim_id, created_at);
