-- Registro diario de entradas/salidas por boleto para controlar el aforo.
create table if not exists guide_ticket_access (
    id           uuid primary key default gen_random_uuid(),
    folio        varchar(25) not null,
    visit_date   date not null,
    visitors     integer not null check (visitors > 0),
    entered_at   timestamptz not null default now(),
    exited_at    timestamptz,
    constraint uq_guide_ticket_access unique (folio, visit_date)
);

create index if not exists idx_guide_ticket_access_date on guide_ticket_access (visit_date, entered_at);