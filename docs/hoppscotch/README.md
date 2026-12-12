# API SIZZ en Hoppscotch

## Swagger / OpenAPI

La API también se documenta automáticamente desde Spring en `http://localhost:8080/swagger-ui.html`; el esquema JSON está en `http://localhost:8080/v3/api-docs`. La interfaz permite probar rutas protegidas pegando un JWT con **Authorize**. Las fechas `startDate` y `endDate` delimitan el semestre de la beca; `opensOn` y `closesOn` delimitan el registro y corrección de documentos de cada convocatoria, por lo que pueden ocurrir antes del semestre.

Importa `SIZZ-API.postman_collection.json` en Hoppscotch con **Collections → Import → Import from Postman**. También importa `SIZZ-API.postman_environment.json` en la sección de entornos. El archivo usa Postman Collection v2.1, formato que Hoppscotch admite para importar colecciones [según su guía oficial](https://docs.hoppscotch.io/documentation/features/importer).

La URL predeterminada es `http://localhost:8080`, que corresponde al puerto de la app en Docker Compose local. Si usas Hoppscotch en un navegador, puede que este no permita enviar solicitudes a localhost por las reglas CORS. Usa Hoppscotch Desktop/Agent o una instalación local con acceso al host; no pongas un token de administrador en un proxy público.

## Uso

1. Importa la colección y el entorno `SIZZ local Docker`.
2. Ajusta `base_url` si la app está en otro host o puerto.
3. Ejecuta `GET Información de la API` para confirmar que la app responde.
4. Inicia sesión con `POST Iniciar sesión` usando una cuenta administradora provisionada. Copia `accessToken` de la respuesta en la variable secreta `admin_token`. La colección no incluye credenciales ni tokens reales.
5. Crea un periodo y una categoría con los ejemplos; copia sus IDs a `period_id` y `category_id`.
6. Crea una convocatoria en borrador, configura los formularios y evaluaciones de cada modalidad y luego ábrela. Para probar el otorgamiento, ciérrala y usa el ID de un alumno existente.

Antes de abrir una convocatoria, crea un formulario `APPLICATION` por cada modalidad habilitada y al menos un formulario `EXAM`; asigna sus versiones con `POST /api/scholarships/calls/{callId}/forms`. Puedes asignar una misma versión de examen a distintas convocatorias y crear versiones nuevas sin cambiar las convocatorias que ya usan la versión anterior.

El alumno usa su propio token: `GET /api/scholarships/open-calls` devuelve la modalidad que le corresponde y el formulario que debe llenar. Después crea su borrador con `POST /api/scholarships/applications`, guarda respuestas con `PUT /api/scholarships/applications/{id}/answers`, carga cada archivo en `/api/scholarships/applications/{id}/files/{fieldKey}` y lo envía con `POST /api/scholarships/applications/{id}/submit`. Puede corregir documentos hasta `closesOn`. Los administradores consultan `/api/scholarships/admin/calls/{callId}/applications` y revisan cada archivo en `/api/scholarships/admin/applications/{applicationId}/files/{fileId}/review`.

`ADMIN` y `SCHOLARSHIP_MANAGER` (encargado de becarios) pueden gestionar formularios de solicitud (`APPLICATION`) y exámenes (`EXAM`), incluidas sus versiones, preguntas y respuestas correctas; también pueden asignarlos a convocatorias. Ambos roles gestionan periodos, categorías, convocatorias y sus estados, consultan solicitudes y descargan/revisan documentos. Solo `ADMIN` puede asignar roles, otorgar becas, consultar el orden de mérito y administrar capacitación y horas. Un administrador asigna el nuevo rol con `PUT /api/admin/users/{id}/role` y `{"role":"SCHOLARSHIP_MANAGER"}`; el usuario debe iniciar sesión de nuevo para obtener un token con ese rol.

Las convocatorias pasan de `DRAFT` a `OPEN` y luego a `CLOSED`. Los otorgamientos solo se aceptan una vez cerrada la convocatoria. Cada otorgamiento congela el monto mensual y las horas de la categoría, calcula el compromiso como monto mensual × meses, y descuenta el presupuesto compartido de forma transaccional. La base impide dos otorgamientos al mismo alumno en un semestre.

Los cuerpos de ejemplo para crear una categoría y otorgar una beca modifican la base de datos si se envían. La categoría de `$6,000` y `60` horas es solo un ejemplo; sustituye esos valores por los autorizados.

## Rutas incluidas

`GET /api/scholarships/calls/{id}/grants` lista las becas ya otorgadas en esa convocatoria. `POST` en la misma ruta otorga una beca al alumno indicado (`studentId`) en una categoría habilitada (`categoryId`); exige una convocatoria cerrada y verifica el presupuesto.

Los errores usan siempre `{ "code": "...", "message": "...", "details": [] }`. En validaciones, `details` incluye los campos por corregir. Los errores inesperados responden con un mensaje genérico y se registran con su traza en la consola de la aplicación (visible con `docker compose logs app`).

| Área | Rutas |
|---|---|
| Información pública | `GET /api` |
| Autenticación | `POST /api/auth/send-verification-code`, `/register`, `/login`, `/refresh` |
| Perfil | `GET/PUT /api/users/me`; `GET /api/users/{id}` (propio o admin) |
| Periodos | `GET/POST /api/scholarships/periods` |
| Categorías | `GET/POST /api/scholarships/categories`; `PUT /api/scholarships/categories/{id}` |
| Convocatorias | `GET/POST /api/scholarships/calls`; `PUT /api/scholarships/calls/{id}/status` |
| Becas otorgadas | `GET/POST /api/scholarships/calls/{id}/grants` |
| Formularios dinámicos | `GET/POST /api/scholarships/forms`; `GET /api/scholarships/forms/{id}`; `POST /api/scholarships/forms/{id}/versions` |
| Formularios por convocatoria | `GET/POST /api/scholarships/calls/{callId}/forms` |
| Convocatorias y solicitudes de alumno | `GET /api/scholarships/open-calls`; `GET /api/scholarships/applications/mine`; `POST /api/scholarships/applications`; `GET /api/scholarships/applications/{id}` |
| Respuestas y documentos | `PUT /api/scholarships/applications/{id}/answers`; `POST /api/scholarships/applications/{id}/files/{fieldKey}`; `GET /api/scholarships/applications/{id}/files/{fileId}`; `POST /api/scholarships/applications/{id}/submit` |
| Revisión administrativa | `GET /api/scholarships/admin/calls/{callId}/applications`; `PUT /api/scholarships/admin/applications/{applicationId}/files/{fileId}/review` |

## Límites actuales

- No hay un navegador ni una instancia de Hoppscotch conectados a esta sesión. Por eso dejé la colección y el entorno listos para importar, pero aún no los he importado a un workspace de Hoppscotch.
- Probé solo solicitudes de lectura contra la app activa: `/api` devolvió `200` y `/api/scholarships/periods` devolvió `401` sin autenticación. No usé credenciales de administrador ni envié solicitudes que escriban en la base.
- Esta colección documenta el diseño y asignación de formularios, el envío de solicitudes, las respuestas dinámicas, la carga y revisión de documentos y el presupuesto de becas. La respuesta a evaluaciones, ponderación del examen/capacitaciones, horas del checador y cálculo de pagos estimados todavía están pendientes.
