-- Attachments on a ticket: the bytes live on disk under a generated name, the row keeps the
-- display name the user uploaded and the content type this server verified from the bytes.
create table ticket_attachments (
    id                uuid         primary key,
    ticket_id         uuid         not null references tickets (id) on delete cascade,
    uploader_id       uuid         not null references users (id),
    original_filename varchar(200) not null,
    content_type      varchar(120) not null,
    byte_size         bigint       not null check (byte_size > 0),
    storage_key       varchar(120) not null unique,
    created_at        timestamptz  not null
);

create index idx_attachments_ticket_created on ticket_attachments (ticket_id, created_at);
