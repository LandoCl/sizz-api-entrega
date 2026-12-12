# Copia académica de SIZZ API

## Ejecución local

El archivo `.env` contiene las credenciales de esta instalación y Git lo excluye.
Si empiezas desde una copia sin ese archivo, usa `.env.example` como plantilla.
En la copia local, inicia el API y PostgreSQL con `docker compose up --build`.
Consulta `APP_PORT` para conocer el puerto del API.

## Administrador inicial

Configura `SIZZ_BOOTSTRAP_ADMIN_ENABLED=true`, `SIZZ_BOOTSTRAP_ADMIN_EMAIL` y
`SIZZ_BOOTSTRAP_ADMIN_PASSWORD`. El backend crea una cuenta activa con rol
`ADMIN` tras iniciar con el esquema migrado. El login usa ese correo y esa
contraseña. La contraseña se guarda como hash y el alta funciona sin SMTP.

Si el correo ya existe, se conserva la cuenta y su estado. Cambiar el valor de
la variable después del primer alta no rota la contraseña existente. Usa el
flujo habitual de cambio de contraseña. Una vez creada y verificada la cuenta,
puedes desactivar el alta y retirar su contraseña de las variables de Render.

## Gmail

Activa la verificación en dos pasos y crea una contraseña de aplicación en
https://myaccount.google.com/apppasswords. Guarda esa clave en
`SPRING_MAIL_PASSWORD` en `.env` para Docker Compose o en Environment en Render.
El remitente se configura con `SPRING_MAIL_USERNAME`. El perfil SMTP usa
`smtp.gmail.com`, puerto 587 y STARTTLS. Configura `SIZZ_PORTAL_URL` con la
URL del frontend para que el enlace de verificación apunte a la copia.

## Render

Crea una base de datos PostgreSQL 17 y un Web Service con runtime Docker desde
este repositorio. Configura las variables `SPRING_DATASOURCE_*` con el host
interno, usuario y contraseña de la base. La URL usa el formato
`jdbc:postgresql://HOST:5432/BASE`. Define `SECURITY_JWT_SECRET` y
`SECURITY_CORS_ALLOWED_ORIGINS` y usa `/api` como health check.

Para Gmail por SMTP necesitas un servicio de Render con salida al puerto 587.
Render Free bloquea ese puerto.
