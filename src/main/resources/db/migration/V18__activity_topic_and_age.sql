-- V18 — Tema y rango de edad sugerido para actividades (portal público)

alter table activity
    add column topic   varchar(30) not null default 'FISICA',
    add column min_age integer check (min_age >= 0),
    add column max_age integer check (max_age >= 0);

alter table activity
    add constraint chk_activity_topic
        check (topic in ('FISICA', 'ASTRONOMIA', 'OPTICA', 'INFANTIL', 'AMBIENTE', 'TECNOLOGIA')),
    add constraint chk_activity_age_range
        check (min_age is null or max_age is null or min_age <= max_age);