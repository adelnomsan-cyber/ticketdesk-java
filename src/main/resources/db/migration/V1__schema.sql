-- TicketDesk schema (MVP). PostgreSQL 14+; all timestamps are stored with time zone and handled as UTC.

create table users (
    id            uuid primary key,
    email         varchar(255) not null unique,
    display_name  varchar(120) not null,
    password_hash varchar(255) not null,
    role          varchar(32)  not null,
    active        boolean      not null default true,
    created_at    timestamptz  not null
);

create table teams (
    id   uuid primary key,
    name varchar(120) not null unique
);

create table team_members (
    id      uuid primary key,
    team_id uuid not null references teams (id) on delete cascade,
    user_id uuid not null references users (id) on delete cascade,
    constraint uk_team_member unique (team_id, user_id)
);

create table categories (
    id     uuid primary key,
    name   varchar(80) not null unique,
    active boolean     not null default true
);

create sequence ticket_ref_seq start with 1000;

create table tickets (
    id           uuid primary key,
    ref          varchar(24)  not null unique,
    title        varchar(160) not null,
    description  text         not null,
    category_id  uuid         not null references categories (id),
    requester_id uuid         not null references users (id),
    team_id      uuid         not null references teams (id),
    assigned_to  uuid         references users (id),
    priority     varchar(8)   not null,
    status       varchar(16)  not null,
    version      bigint       not null default 0,
    due_at       timestamptz  not null,
    resolved_at  timestamptz,
    created_at   timestamptz  not null
);

create index idx_tickets_team_status_due on tickets (team_id, status, due_at);
create index idx_tickets_requester_created on tickets (requester_id, created_at desc);
create index idx_tickets_assigned on tickets (assigned_to);

create table comments (
    id         uuid primary key,
    ticket_id  uuid        not null references tickets (id) on delete cascade,
    author_id  uuid        not null references users (id),
    body       text        not null,
    visibility varchar(16) not null,
    created_at timestamptz not null
);

create index idx_comments_ticket_created on comments (ticket_id, created_at);

create table audit_events (
    id         uuid primary key,
    actor_id   uuid        references users (id),
    ticket_id  uuid        references tickets (id) on delete set null,
    action     varchar(40) not null,
    old_value  varchar(400),
    new_value  varchar(400),
    created_at timestamptz not null
);

create index idx_audit_created on audit_events (created_at desc);
create index idx_audit_ticket on audit_events (ticket_id, created_at);
