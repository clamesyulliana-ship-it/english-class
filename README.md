# English Class API

Backend de una profesora de inglés online: alumnos, clases individuales y grupales, calendario variable, cancelaciones, recuperaciones y cobros anticipados del 1 al 5 de cada mes.

La especificación completa está en [docs/ENGLISH_CLASS_API_SPEC.md](docs/ENGLISH_CLASS_API_SPEC.md). El modelo está en [docs/modelo-er.md](docs/modelo-er.md). Hay peticiones de ejemplo en [docs/ejemplos.http](docs/ejemplos.http).

## Versiones

| Pieza | Versión |
| --- | --- |
| Java | 21 (imagen Docker `eclipse-temurin:21.0.7_6`) |
| Spring Boot | 4.1.3 |
| springdoc-openapi | 3.1.1 |
| PostgreSQL | 17.12 |
| Flyway | el que trae Spring Boot 4.1.3, más `flyway-database-postgresql` |
| Maven Wrapper | 3.9.9 |
| Testcontainers | el de la BOM de Spring Boot 4; artefacto `testcontainers-postgresql` |

Hibernate usa `ddl-auto=validate`. El esquema lo crea Flyway. No hay microservicios ni mensajería. El frontend de la profesora está en [`web/`](web/README.md).

## Requisitos

- JDK 21
- Docker, para PostgreSQL de desarrollo y para las pruebas
- OpenSSL, para las claves JWT locales

Maven no hace falta: el wrapper lo descarga.

## Arranque local

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
cp .env.example .env
sh scripts/generate-dev-jwt-keys.sh
docker compose up -d postgres
export POSTGRES_PASSWORD=english-class-dev
export APP_BOOTSTRAP_ENABLED=true
export APP_BOOTSTRAP_EMAIL=profe@example.com
export APP_BOOTSTRAP_PASSWORD='frase-secreta-larga'
export APP_BOOTSTRAP_NAME='Profe Demo'
export APP_BOOTSTRAP_TIMEZONE=Europe/Madrid
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

La API queda en `http://localhost:8080`. El primer administrador no se crea por HTTP: si `APP_BOOTSTRAP_ENABLED` es verdadero y todavía no hay un administrador activo, el arranque crea la única ficha de profesora con roles ADMIN y TEACHER. Esa cuenta entra directo con `POST /api/v1/auth/login`.

Una docente se da de alta con `POST /api/v1/auth/register` (correo, contraseña y nombre; la zona horaria es opcional). Eso crea su ficha de profesora, sin poder elegir rol, y no puede entrar hasta confirmar el correo. Los alumnos no se registran por ahí: los carga la docente. En el perfil `local` el enlace queda en `GET /api/v1/dev/mailbox`, visible solo para un ADMIN. En producción el enlace sale por la API de Brevo si `BREVO_API_KEY` está definida, porque Railway bloquea SMTP fuera del plan Pro. Si no hay clave, usa SMTP (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`). `APP_PUBLIC_URL` arma la dirección del mensaje. `MAIL_FROM` tiene que ser el remitente verificado en Brevo. La confirmación es `GET /api/v1/auth/confirm-email?token=...` o `POST /api/v1/auth/confirm-email`.

Con el perfil `local`, OpenAPI está en `/v3/api-docs` y Swagger UI en `/swagger-ui.html`. El buzón de desarrollo no envía correo real y no registra el token.

El perfil `prod` exige la URL de la base y las claves. Publica Swagger. El buzón de desarrollo queda apagado y la cookie de refresh lleva `Secure`.

`docker compose up` levanta Postgres y la API. Antes hay que generar `.secrets/`. El usuario de Compose es dueño del esquema porque la aplicación ejecuta Flyway. En un servidor real conviene un usuario migrador y otro de ejecución sin permiso de DDL.

## Frontend

```sh
cd web
cp .env.example .env.local
npm install
npm run dev
```

Queda en `http://127.0.0.1:43147`. `NEXT_PUBLIC_API_URL` es la base de la API y, si no se define, usa `https://api-production-0475e4e4.up.railway.app`. El detalle está en [web/README.md](web/README.md).

## Pruebas

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./mvnw -B verify
```

Las pruebas de integración usan PostgreSQL 17.12 real mediante Testcontainers. No usan H2. BCrypt está en coste 4 solo en el perfil `test`, para que la suite sea rápida; en ejecución normal el coste es 12.

La integración continua está en `.github/workflows/ci.yml` y ejecuta `./mvnw -B verify`. No despliega.

## Decisiones de negocio

- La igualdad en el umbral de aviso cuenta como cancelación temprana. La sección 1 de la especificación lo dejaba como propuesta; las secciones 6 y 17 lo exigen. El umbral inicial es 24 horas y cada versión de horario puede cambiarlo. El historial conserva el umbral de la sesión.
- Un grupo tiene una sesión compartida y una participación por alumno. Cada uno tiene su tarifa, asistencia, cancelación y cargo. Cancelar a un alumno no cancela a sus compañeros.
- Una cancelación temprana conserva el pago y abre una recuperación. Una tardía conserva el pago y no abre recuperación. La profesora, al cancelar la sesión, abre o reutiliza el derecho de quien todavía podía cursarla. Una cancelación tardía previa queda en revisión manual y no se convierte sola.
- Recuperar una clase ya pagada no crea otro cargo. El derecho no se consume dos veces. Cancelar temprano una recuperación reabre el mismo derecho; una cancelación tardía o una falta lo pierde.
- No existe un campo de nivel. La profesora elige la sesión destino, de la misma duración y de la misma profesora, con cupo y sin solape.
- La huella de la generación mensual usa reglas, matrículas, tarifas y bloqueos. Mover una clase ya creada no cambia esa huella: repetir la confirmación devuelve las sesiones existentes. Si cambian las entradas, la respuesta es `GENERATION_INPUT_CHANGED`.
- Un bloqueo de la profesora o un día sin alumnos es una exclusión y queda en la foto. Un hueco de horario de verano, una tarifa ausente o un solape es un conflicto y aborta toda la confirmación.
- El dinero es `BigDecimal` y `numeric`. EUR, USD y UYU se contabilizan por separado. El saldo de un pago no es lo mismo que una clase por recuperar.
- La generación, el cupo, la disponibilidad, la emisión y los pagos usan `Idempotency-Key` y bloqueos de transacción de PostgreSQL. Una respuesta fallida no consume la clave.
- Cada registro público crea la ficha de esa docente. Invitar a un usuario TEACHER no crea otra ficha. Un ADMIN sin ficha actúa sobre la primera que exista.
- El registro público crea una docente, con su propia ficha, y exige confirmar el correo antes del login. No acepta un rol ni otorga administración. Cada docente ve sus alumnos. La invitación sigue existiendo para las cuentas que arma una docente, y aceptar una invitación tampoco permite elegir el rol.
- El access token dura 10 minutos. Un logout individual no sube `securityVersion`; logout de todas las sesiones, cambio de contraseña, cambio de rol y deshabilitar la cuenta sí lo hacen.
- El límite de intentos por IP vive en memoria y vale para una sola instancia.
- No hay pasarela, reembolsos ni facturas fiscales. `APP_DEMO_SEED_ENABLED` existe y queda en falso: no hay un cargador de datos de demostración ni datos de un Excel.
