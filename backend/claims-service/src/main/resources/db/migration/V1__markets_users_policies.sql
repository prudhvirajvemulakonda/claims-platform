-- Reference data and the people/policies that claims hang off.
-- Markets are an assumption: the brief says "6 APAC markets" without naming them (see ADR-002).

create table market (
    code             varchar(2)   primary key,
    name             varchar(100) not null,
    default_currency varchar(3)   not null
);

insert into market (code, name, default_currency) values
    ('SG', 'Singapore', 'SGD'),
    ('HK', 'Hong Kong', 'HKD'),
    ('MY', 'Malaysia',  'MYR'),
    ('TH', 'Thailand',  'THB'),
    ('ID', 'Indonesia', 'IDR'),
    ('AU', 'Australia', 'AUD');

create table app_user (
    id            uuid         primary key,
    username      varchar(100) not null unique,
    password_hash varchar(100) not null,
    role          varchar(20)  not null check (role in ('CLAIMANT', 'CLAIMS_OFFICER')),
    market        varchar(2)   not null references market (code),
    created_at    timestamptz  not null default now()
);

create table policy (
    id            uuid        primary key,
    policy_number varchar(50) not null unique,
    holder_id     uuid        not null references app_user (id),
    market        varchar(2)  not null references market (code),
    line          varchar(20) not null check (line in ('MOTOR', 'PROPERTY')),
    currency      varchar(3)  not null,
    created_at    timestamptz not null default now()
);

create index ix_policy_holder on policy (holder_id);
