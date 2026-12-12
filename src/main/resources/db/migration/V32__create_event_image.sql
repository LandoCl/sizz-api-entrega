create table event_image (
                             id          uuid primary key default sizz_uuid_v7(),
                             event_id    uuid not null references event(id) on delete cascade,
                             storage_key varchar(120) not null,
                             media_type  varchar(40) not null,
                             size_bytes  integer not null,
                             position    integer not null,
                             created_at  timestamptz not null default now()
);

create index idx_event_image_event on event_image (event_id, position);