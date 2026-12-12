-- Preguntas y respuestas del portal
CREATE TABLE portal_help_question (
    topic integer NOT NULL,
    position integer NOT NULL,
    question varchar(300) NOT NULL,
    answer varchar(2000) NOT NULL,
    PRIMARY KEY (topic, position)
);

INSERT INTO portal_help_question (topic, position, question, answer) VALUES
(0, 0, '¿Cómo puedo reservar una visita para mi grupo?', 'Crea una cuenta, inicia sesión y completa el formulario. Selecciona una actividad, consulta una fecha y horario disponibles y envía la solicitud; recibirás un folio para darle seguimiento.'),
(0, 1, '¿Con cuánta anticipación debo solicitar una reservación?', 'El sistema permite elegir una fecha actual o futura y muestra los horarios disponibles. No se publica aquí un plazo mínimo; el aforo se vuelve a validar al enviar la solicitud.'),
(0, 2, '¿Cuánto cuesta una visita grupal?', 'La solicitud de reservación no calcula ni incluye precios. El desglose de visitantes sólo sirve para indicar cantidades por tipo de visitante.'),
(0, 3, '¿Puedo cancelar o modificar mi reservación?', 'En Mis reservaciones, abre el detalle de tu solicitud. Si sigue pendiente y el horario aún no empieza, puedes corregir el contacto y las notas, reprogramar o cancelar.'),
(0, 4, '¿Cuál es el tamaño máximo de grupo?', 'Depende del cupo libre de cada horario. Puedes consultar los lugares disponibles en el formulario. El cupo se confirma al enviar la solicitud.'),
(1, 0, '¿Qué métodos de pago aceptan?', 'El flujo de reservaciones no gestiona pagos ni incluye un importe. Consulta la información de taquilla para conocer las opciones vigentes.'),
(1, 1, '¿Ofrecen descuentos para grupos escolares?', 'Consulta en taquilla las tarifas vigentes y los descuentos disponibles para grupos escolares.'),
(1, 2, '¿Puedo comprar entradas en línea?', 'La solicitud de visita grupal no compra entradas ni registra pagos. Consulta las opciones de compra disponibles en la información de taquilla.'),
(2, 0, '¿Qué experiencias están disponibles?', 'Ofrecemos talleres interactivos, recorridos guiados y exposiciones permanentes de ciencia y tecnología. Consulta la sección de Experiencias para más detalles.'),
(2, 1, '¿Hay estacionamiento disponible?', 'Sí, contamos con estacionamiento gratuito para visitantes. El área de estacionamiento se encuentra junto a la entrada principal.'),
(2, 2, '¿Puedo llevar alimentos al centro?', 'Contamos con área de comida donde puedes disfrutar tus alimentos. No se permite llevar comida a las áreas de exhibición.'),
(2, 3, '¿El centro es accesible para personas con discapacidad?', 'Sí, nuestras instalaciones cuentan con rampas, baños accesibles y señalización adaptada para garantizar una visita cómoda para todos.'),
(3, 0, '¿Cómo creo una cuenta en SIZZ?', 'Haz clic en ''Crear cuenta'' en la parte superior derecha del sitio. Completa el formulario con tus datos y verifica tu correo electrónico.'),
(3, 1, '¿Olvidé mi contraseña, ¿qué hago?', 'En la página de inicio de sesión, haz clic en ''¿Olvidaste tu contraseña?'' y sigue las instrucciones para restablecerla.'),
(3, 2, '¿Puedo consultar el historial de mis reservaciones?', 'Sí, desde Mis reservaciones puedes consultar tus folios, fechas, estados y respuestas enviadas. El módulo no genera folios de pago.');

-- Descuentos respaldados por oficio
ALTER TABLE reservation DROP CONSTRAINT chk_reservation_letter_discount;
ALTER TABLE reservation ADD CONSTRAINT chk_reservation_letter_discount CHECK (
    (discount_letter_number IS NULL AND discount_percentage IS NULL AND discount_reason IS NULL)
    OR (discount_letter_number IS NOT NULL AND discount_percentage IS NOT NULL AND discount_percentage BETWEEN 1 AND 100)
);

-- Boletos de entrada general
ALTER TABLE tariff DROP CONSTRAINT chk_tariff_general_scope;
ALTER TABLE tariff ADD CONSTRAINT chk_tariff_general_scope CHECK (is_season_special OR visitor_type_id IS NOT NULL);

INSERT INTO visitor_type (code, name) VALUES
    ('NINO', 'Niño'), ('NINA', 'Niña'), ('ADOLESCENTE', 'Adolescente'),
    ('ADULTO', 'Adulto'), ('ADULTO_MAYOR', 'Adultos mayores')
ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name, active = true;

-- Agenda general y ajustes de cupo
ALTER TABLE schedule_template ALTER COLUMN activity_id DROP NOT NULL;
ALTER TABLE time_slot ALTER COLUMN activity_id DROP NOT NULL;
ALTER TABLE time_slot ADD COLUMN capacity_override integer CHECK (capacity_override > 0);
ALTER TABLE reservation ADD COLUMN activity_id uuid REFERENCES activity(id);
CREATE UNIQUE INDEX uq_general_slot_start ON time_slot (slot_date, start_time) WHERE activity_id IS NULL;

-- Identificadores de documentos administrativos
ALTER TABLE administrative_document ALTER COLUMN id SET DEFAULT sizz_uuid_v7();

-- El remitente de notificaciones se configura en SMTP.
DELETE FROM system_parameter WHERE param_key = 'email_remitente';
