-- V4 — Esquema de módulos: Catálogo, Taquilla, Reservaciones,
--       Eventos/Formularios y Administración
--
-- CATÁLOGO (actividades, tipos de visitante, tarifas)
-- En uso por: Taquilla (venta), Portal público (precios),
--                Reservaciones (cupos por actividad).

create table activity (
    id               uuid primary key default gen_random_uuid(),
    name             varchar(150) not null,
    description      varchar(1000),
    duration_minutes integer check (duration_minutes > 0),
    active           boolean not null default true,
    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now()
);

-- Tipos de visitante: ADULTO, INFANTIL, ADULTO_MAYOR, INAPAM, FESTIVAL, etc.
-- Se gestiona desde el panel de administración; el frontend ya usa las keys
-- 'adulto', 'infantil', 'adultoMayor', 'festival'
create table visitor_type (
    id     uuid primary key default gen_random_uuid(),
    code   varchar(50) not null unique,
    name   varchar(150) not null,
    active boolean not null default true
);

-- Tarifa vigente por (activity × visitor_type × periodo).
-- valid_until NULL = sin vencimiento definido.
-- La constraint uq_tariff_validity evita solapamientos de forma simple;
-- la validación de solapamiento de rangos se hace en el service.
create table tariff (
    id              uuid primary key default gen_random_uuid(),
    activity_id     uuid not null references activity(id),
    visitor_type_id uuid not null references visitor_type(id),
    price           numeric(10,2) not null check (price >= 0),
    valid_from      date not null,
    valid_until     date,
    active          boolean not null default true,
    created_at      timestamptz not null default now(),
    constraint uq_tariff_validity unique (activity_id, visitor_type_id, valid_from),
    constraint chk_tariff_validity check (valid_until is null or valid_until >= valid_from)
);

create index idx_tariff_activity on tariff (activity_id) where active = true;

-- DISPONIBILIDAD Y FRANJAS HORARIAS
-- Instancias reservables del calendario.
-- Modelo: plantilla semanal → genera franjas concretas.
-- Plantilla semanal reutilizable (1=lunes … 7=domingo).
-- Permite generar franjas para semanas futuras sin entrada manual.
create table schedule_template (
    id           uuid primary key default gen_random_uuid(),
    activity_id  uuid not null references activity(id),
    day_of_week  smallint not null check (day_of_week between 1 and 7),
    start_time   time not null,
    end_time     time not null,
    max_capacity integer not null check (max_capacity > 0),
    active       boolean not null default true,
    constraint chk_schedule_time_range check (end_time > start_time)
);

-- Franja concreta y reservable para una fecha específica.
-- reserved_count se incrementa dentro de la misma transacción que crea
-- la reservación (SELECT … FOR UPDATE) para evitar sobrecupo.
create table time_slot (
    id             uuid primary key default gen_random_uuid(),
    activity_id    uuid not null references activity(id),
    slot_date      date not null,
    start_time     time not null,
    end_time       time not null,
    max_capacity   integer not null check (max_capacity > 0),
    reserved_count integer not null default 0,
    -- DISPONIBLE: acepta reservaciones
    -- CERRADO: sin disponibilidad (manual o por horario)
    -- LLENO: reserved_count = max_capacity (se actualiza al confirmar)
    status         varchar(20) not null default 'AVAILABLE'
                   check (status in ('AVAILABLE', 'CLOSED', 'FULL')),
    created_at     timestamptz not null default now(),
    constraint uq_time_slot unique (activity_id, slot_date, start_time),
    constraint chk_time_slot_capacity check (reserved_count <= max_capacity),
    constraint chk_time_slot_range check (end_time > start_time)
);

create index idx_time_slot_date on time_slot (slot_date);
create index idx_time_slot_activity_date on time_slot (activity_id, slot_date);


-- TAQUILLA (turno de caja, ventas, ítems de venta)
-- Rol: CASHIER (frontend usa la key 'CASHIER' mapeada a rol taquilla).
-- El Dashboard de taquilla muestra: turno activo, ventas del turno,
-- efectivo, pagos con tarjeta, visitantes hoy.
-- Turno de caja. Un cajero solo puede tener un turno ABIERTO a la vez
-- (constraint validado en el service con query antes de abrir).
create table shift (
    id             uuid primary key default gen_random_uuid(),
    cashier_id     uuid references app_user(id) on delete set null,
    opened_at      timestamptz not null default now(),
    closed_at      timestamptz,
    opening_amount numeric(10,2) not null default 0 check (opening_amount >= 0),
    closing_amount numeric(10,2) check (closing_amount >= 0),
    -- ABIERTO | CERRADO
    status         varchar(20) not null default 'OPEN'
                   check (status in ('OPEN', 'CLOSED')),
    notes          varchar(500),
    created_at     timestamptz not null default now()
);

create index idx_shift_cashier_status on shift (cashier_id, status);

-- Venta individual. El folio es único globalmente (formato TQ-YYYYMMDD-NNNN).
-- Incluye datos opcionales del visitante capturados en el checkout.
-- El frontend muestra: folio, hora, boletos (total items), forma de pago,
-- total, status (Activo / Cancelado).
create table sale (
    id             uuid primary key default gen_random_uuid(),
    folio          varchar(25) not null unique,
    shift_id       uuid not null references shift(id),
    cashier_id     uuid references app_user(id) on delete set null,
    -- Datos opcionales del visitante (campo "Datos opcionales" del Checkout)
    visitor_name   varchar(300),
    visitor_email  varchar(320),
    -- Fecha de visita y horario seleccionados en Nueva Venta
    visit_date     date,
    time_slot_id   uuid references time_slot(id),
    -- Forma de pago: EFECTIVO | TARJETA | MIXTO
    payment_method varchar(20) not null
                   check (payment_method in ('CASH', 'CARD', 'MIXED')),
    cash_amount    numeric(10,2) not null default 0,
    card_amount    numeric(10,2) not null default 0,
    total          numeric(10,2) not null check (total >= 0),
    -- COMPLETADA | CANCELADA
    status         varchar(20) not null default 'COMPLETED'
                   check (status in ('COMPLETED', 'CANCELLED')),
    cancel_reason  varchar(500),
    cancelled_at   timestamptz,
    cancelled_by   uuid references app_user(id) on delete set null,
    created_at     timestamptz not null default now()
);

create index idx_sale_shift on sale (shift_id);
create index idx_sale_date on sale (created_at);
create index idx_sale_cashier on sale (cashier_id);

-- Línea de venta: una tarifa × cantidad.
-- La cantidad total de ítems = número de boletos mostrado en SalesHistory.
create table sale_item (
    id              uuid primary key default gen_random_uuid(),
    sale_id         uuid not null references sale(id) on delete cascade,
    tariff_id       uuid not null references tariff(id),
    visitor_type_id uuid not null references visitor_type(id),
    quantity        integer not null check (quantity > 0),
    unit_price      numeric(10,2) not null check (unit_price >= 0),
    subtotal        numeric(10,2) not null check (subtotal >= 0)
);

create index idx_sale_item_sale on sale_item (sale_id);


-- RESERVACIONES
-- Rol: GUIDE (guías/coordinadores de reservaciones).
-- Estados del frontend: SOLICITUD, PENDIENTE_VALIDACION, CONFIRMADA,
--                       ATENDIDA, CANCELADA, NO_PRESENTADA.
-- El módulo /cuenta/reservaciones muestra las reservaciones propias.
-- Reservación principal. El folio es único (formato RV-YYYYMMDD-NNNN).
create table reservation (
    id               uuid primary key default gen_random_uuid(),
    folio            varchar(25) not null unique,
    time_slot_id     uuid not null references time_slot(id),
    -- Tipo de grupo solicitante
    requester_type   varchar(20) not null default 'INDIVIDUAL'
                     check (requester_type in ('INDIVIDUAL', 'SCHOOL', 'GROUP')),
    contact_name     varchar(200) not null,
    contact_email    varchar(320) not null,
    contact_phone    varchar(20),
    institution      varchar(200),
    -- Número total de visitantes de la reservación
    visitor_count    integer not null check (visitor_count > 0),
    status           varchar(30) not null default 'PENDING'
                     check (status in (
                         'PENDING', 'PENDING_VALIDATION',
                         'CONFIRMED', 'ATTENDED',
                         'CANCELLED', 'NO_SHOW'
                     )),
    cancel_reason    varchar(500),
    notes            varchar(1000),
    privacy_accepted boolean not null default false,
    created_by       uuid references app_user(id) on delete set null,
    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now()
);

create index idx_reservation_status on reservation (status);
create index idx_reservation_time_slot on reservation (time_slot_id);
create index idx_reservation_email on reservation (contact_email);

-- Desglose de tipos de visitante dentro de la reservación
-- (ej. 5 adultos + 20 niños en el mismo folio, para calcular costo estimado).
create table reservation_detail (
    id              uuid primary key default gen_random_uuid(),
    reservation_id  uuid not null references reservation(id) on delete cascade,
    visitor_type_id uuid not null references visitor_type(id),
    quantity        integer not null check (quantity > 0),
    constraint uq_reservation_visitor_type unique (reservation_id, visitor_type_id)
);

-- Bitácora de cambios de estado (trazabilidad y responsabilidades).
create table reservation_history (
    id              uuid primary key default gen_random_uuid(),
    reservation_id  uuid not null references reservation(id) on delete cascade,
    previous_status varchar(30),
    new_status      varchar(30) not null,
    user_id         uuid references app_user(id) on delete set null,
    reason          varchar(500),
    created_at      timestamptz not null default now()
);

-- Notificaciones de reservación (confirmación, recordatorio, cancelación).
-- Un fallo en el envío NO revierte la reservación
-- se reintenta con base en este registro.
create table reservation_notification (
    id             uuid primary key default gen_random_uuid(),
    reservation_id uuid not null references reservation(id) on delete cascade,
    -- CONFIRMACION | RECORDATORIO | CANCELACION
    type           varchar(30) not null,
    channel        varchar(20) not null default 'EMAIL',
    -- PENDIENTE | ENVIADO | FALLIDO
    send_status    varchar(20) not null default 'PENDING'
                   check (send_status in ('PENDING', 'SENT', 'FAILED')),
    attempts       smallint not null default 0,
    sent_at        timestamptz,
    created_at     timestamptz not null default now()
);

create index idx_reservation_notification on reservation_notification (reservation_id);
create index idx_reservation_notification_pending on reservation_notification (send_status)
    where send_status = 'PENDING';


-- EVENTOS Y FORMULARIOS DINÁMICOS
-- Rol: CONTROL (coordinadores de eventos).
-- Rutas frontend: /app/eventos, /eventos (público).
-- Evento publicable. Un evento DRAFT no aparece en el portal público.
create table event (
    id           uuid primary key default gen_random_uuid(),
    title        varchar(300) not null,
    description  text,
    category     varchar(60),
    audience     varchar(60),
    venue        varchar(200),
    start_date   timestamptz,
    end_date     timestamptz,
    capacity     integer check (capacity > 0),
    cost         numeric(10,2) not null default 0 check (cost >= 0),
    -- BORRADOR | PUBLICADO | CERRADO | CANCELADO
    status       varchar(20) not null default 'DRAFT'
                 check (status in ('DRAFT', 'PUBLISHED', 'CLOSED', 'CANCELLED')),
    published_at timestamptz,
    closes_at    timestamptz,   -- cierre automático por fecha
    created_by   uuid references app_user(id) on delete set null,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now()
);

create index idx_event_status on event (status);
create index idx_event_start_date on event (start_date);

create table registration_form (
    id        uuid primary key default gen_random_uuid(),
    event_id  uuid not null references event(id) on delete cascade,
    is_open   boolean not null default false,
    closes_at timestamptz
);

create index idx_registration_form_event on registration_form (event_id);

-- Campos del formulario de inscripción configurable por evento.
-- field_type: SHORT_TEXT | LONG_TEXT | NUMBER | DATE | SELECT | CHECKBOX | FILE
-- Las opciones para SELECT/CHECKBOX se almacenan como JSONB
create table form_field (
    id          uuid primary key default gen_random_uuid(),
    form_id     uuid not null references registration_form(id) on delete cascade,
    field_order integer not null default 0,
    label       varchar(300) not null,
    field_type  varchar(30) not null
                check (field_type in (
                    'SHORT_TEXT', 'LONG_TEXT', 'NUMBER',
                    'DATE', 'SELECT', 'CHECKBOX', 'FILE'
                )),
    required    boolean not null default false,
    placeholder varchar(200),
    help_text   varchar(500),
    options     jsonb,
    max_length  integer,
    min_value   numeric,
    max_value   numeric,
    active      boolean not null default true
);

create index idx_form_field_form on form_field (form_id, field_order);

-- Participante inscrito a un evento.
-- El folio es único (formato EV-YYYYMMDD-NNNN).
-- La unicidad (event_id, email) previene inscripciones duplicadas.
create table participant (
    id               uuid primary key default gen_random_uuid(),
    form_id          uuid not null references registration_form(id),
    folio            varchar(25) not null unique,
    name             varchar(300) not null,
    email            varchar(320) not null,
    phone            varchar(20),
    privacy_accepted boolean not null default false,
    registered_at    timestamptz not null default now(),
    constraint uq_participant_form_email unique (form_id, email)
);

create index idx_participant_form on participant (form_id);

-- Respuestas del participante a los campos del formulario.
-- answer_value almacena el valor como texto; para SELECT múltiple se
-- guarda JSON serializado (["opcionA","opcionB"]).
create table participant_answer (
    id             uuid primary key default gen_random_uuid(),
    participant_id uuid not null references participant(id) on delete cascade,
    field_id       uuid not null references form_field(id),
    answer_value   text,
    constraint uq_participant_answer unique (participant_id, field_id)
);

-- Notificaciones de eventos (confirmación de inscripción, recordatorio).
create table event_notification (
    id             uuid primary key default gen_random_uuid(),
    participant_id uuid not null references participant(id) on delete cascade,
    type           varchar(40) not null,   -- CONFIRMACION_INSCRIPCION | RECORDATORIO
    channel        varchar(20) not null default 'EMAIL',
    send_status    varchar(20) not null default 'PENDING'
                   check (send_status in ('PENDING', 'SENT', 'FAILED')),
    attempts       smallint not null default 0,
    sent_at        timestamptz,
    created_at     timestamptz not null default now()
);

create index idx_event_notification_participant on event_notification (participant_id);
create index idx_event_notification_pending on event_notification (send_status)
    where send_status = 'PENDING';


-- ADMINISTRACIÓN
-- Rol: ADMIN. Parámetros de sistema y bitácora de auditoría.
-- La tabla app_role actúa como catálogo de los roles del enum Role.java
-- (USER, ADMIN, CASHIER, GUIDE, CONTROL, REPORT).
-- Catálogo de roles (espejo del enum Role.java para documentación y UI).
-- No se usa como FK en app_user; la restricción se aplica en el enum Java.
create table app_role (
    id          uuid primary key default gen_random_uuid(),
    code        varchar(50) not null unique,  -- debe coincidir con Role.java
    name        varchar(100) not null,
    description varchar(500),
    active      boolean not null default true
);

-- Seed inicial de roles alineados con Role.java
insert into app_role (code, name, description) values
    ('USER',         'Usuario',           'Usuario registrado sin módulo operativo asignado'),
    ('ADMIN',        'Administrador',     'Acceso total: catálogos, usuarios, roles y reportes'),
    ('CASHIER',      'Taquilla',          'Abre turno, registra ventas, emite folios y realiza corte'),
    ('GUIDE',        'Guia de recorrido', 'Guía física de recorridos; sin módulo administrativo por el momento'),
    ('RESERVATIONS', 'Reservaciones',     'Gestiona calendario de cupos y seguimiento de reservaciones'),
    ('CONTROL',      'Eventos',           'Publica eventos, construye formularios, consulta participantes'),
    ('REPORT',       'Consulta',          'Acceso de solo lectura a reportes de los tres módulos');

-- Parámetros operativos configurables desde el panel de administración.
-- Ejemplos: cupo_maximo_default, email_remitente, dias_anticipo_recordatorio.
create table system_parameter (
    id          uuid primary key default gen_random_uuid(),
    param_key   varchar(100) not null unique,
    param_value varchar(1000) not null,
    description varchar(500),
    updated_by  uuid references app_user(id) on delete set null,
    updated_at  timestamptz not null default now()
);

-- Seed de parámetros iniciales
insert into system_parameter (param_key, param_value, description) values
    ('folio_sale_prefix',        'TQ', 'Prefijo para folios de venta en taquilla'),
    ('folio_reservation_prefix', 'RV', 'Prefijo para folios de reservaciones'),
    ('folio_event_prefix',       'EV', 'Prefijo para folios de participantes'),
    ('email_remitente',          '',   'Dirección de correo para envío de notificaciones'),
    ('dias_recordatorio',        '2',  'Días antes de la visita para enviar recordatorio');

-- Bitácora de acciones sensibles
-- action: CANCELAR_VENTA, CONFIRMAR_RESERVACION, EDITAR_TARIFA, etc.
-- entity: sale, reservation, tariff, event, app_user, etc.
-- detail: JSONB con snapshot del estado antes/después.
create table audit_log (
    id         uuid primary key default gen_random_uuid(),
    user_id    uuid references app_user(id) on delete set null,
    action     varchar(100) not null,
    entity     varchar(100) not null,
    entity_id  uuid,
    detail     jsonb,
    source_ip  varchar(45),
    created_at timestamptz not null default now()
);

create index idx_audit_log_user on audit_log (user_id);
create index idx_audit_log_date on audit_log (created_at);
create index idx_audit_log_entity on audit_log (entity, entity_id);
