INSERT INTO system_parameter (param_key, param_value, description)
SELECT 'museum_max_capacity', '', 'Máximo de personas que pueden estar en el museo al mismo tiempo.'
WHERE NOT EXISTS (SELECT 1 FROM system_parameter WHERE param_key = 'museum_max_capacity');

CREATE TABLE portal_section_content (
    section_key VARCHAR(24) PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(400) NOT NULL
);

INSERT INTO portal_section_content (section_key, title, description) VALUES
    ('inicio', 'Tu visita a Zigzag empieza aquí.', 'Descubre experiencias, consulta fechas disponibles y organiza tu visita de forma sencilla, desde cualquier lugar.'),
    ('experiencias', 'Experiencias para vivir la ciencia', 'Conoce las actividades incluidas con tu entrada general a Zigzag. Elige cuáles quieres descubrir durante tu visita.'),
    ('eventos', 'Eventos para descubrir juntos', 'Actividades especiales, talleres y noches temáticas para toda la familia'),
    ('ayuda', '¿Cómo podemos ayudarte?', 'Encuentra respuestas o consulta el estado de tu reservación.');
