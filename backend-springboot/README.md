# Backend (Spring Boot)

API REST de la Agenda para Consultorios: pacientes, doctores, servicios y citas, con reglas de negocio de un consultorio real en Perú, protegida con JWT y roles.

> Estado: **rama 4, `feature/backend-auth`** (sobre la base de la rama 3). Los recordatorios llegan en `feature/backend-notificaciones`. Ver [docs/PLANIFICACION.md](../docs/PLANIFICACION.md).

## Stack

| Tema | Elección |
|---|---|
| Lenguaje y framework | Java 21, Spring Boot 4.2 (Spring Framework 7, Hibernate 7) |
| Construcción | Maven con Maven Wrapper (`mvnw`), no hace falta instalar Maven |
| Base de datos | MySQL 8 / MariaDB 10.11 |
| Migraciones | Flyway, leyendo `../database-mysql/migraciones` (una sola fuente de verdad) |
| Persistencia | Spring Data JPA con `ddl-auto=validate` |
| DTOs y mapeo | `record` de Java y MapStruct |
| Validación | Bean Validation con validadores propios (celular peruano, DNI/CE/pasaporte) |
| Seguridad | Spring Security 7 como servidor de recursos OAuth 2.0: JWT HS256 (Nimbus), BCrypt, `@PreAuthorize` por rol |
| Recordatorios | `@Scheduled` con ShedLock, `RestClient` para WhatsApp Cloud API y Telegram Bot API, Spring Mail (SMTP) |
| Errores | Problem Details (RFC 9457) en español con código estable |
| Documentación | OpenAPI 3.1 y Swagger UI (springdoc) |
| Pruebas | JUnit 5, Mockito, MockMvc, Testcontainers con MySQL real y WireMock para las APIs externas |

> Se usa Spring Boot 4 y no 3 porque la rama 3.5 dejó de recibir parches gratuitos en junio de 2026.

## Cómo ejecutarlo

Requisitos: **JDK 21** y **Docker Desktop**.

```powershell
# 1. Levantar MySQL con el esquema y los datos demo (desde la raíz del repo)
cd docker
Copy-Item .env.example .env   # solo la primera vez
docker compose up -d

# 2. Levantar la API (perfil dev por defecto)
cd ..\backend-springboot
.\mvnw.cmd spring-boot:run
```

En Linux o macOS se usa `./mvnw` en lugar de `.\mvnw.cmd`.

| Qué | Dónde |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI (JSON) | http://localhost:8080/v3/api-docs |
| Salud | http://localhost:8080/actuator/health |

Todas las rutas de `/api/**`, salvo login, refresh y logout, **necesitan un token**. Usuarios demo (contraseña `Demo1234!`):

| Correo | Rol |
|---|---|
| `admin@consultoriodemo.pe` | ADMIN |
| `recepcion@consultoriodemo.pe` | RECEPCION |
| `dra.quispe@consultoriodemo.pe` | DOCTOR (ficha de la Dra. Quispe) |

En Swagger UI: ejecuta `POST /api/v1/auth/login`, copia `tokenAcceso`, pulsa **Authorize** y pégalo. Desde PowerShell:

```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/login `
  -ContentType "application/json" -Body '{"email":"recepcion@consultoriodemo.pe","password":"Demo1234!"}'
Invoke-RestMethod -Uri http://localhost:8080/api/v1/citas -Headers @{ Authorization = "Bearer $($login.tokenAcceso)" }
```

### Pruebas

```powershell
.\mvnw.cmd verify
```

Hay 105 pruebas. Las de integración (`*IntegracionTest`, 51 en total) levantan un MySQL 8 temporal con Testcontainers, aplican todas las migraciones con Flyway, validan el esquema y prueban login, roles, aislamiento entre consultorios, recordatorios y el webhook de WhatsApp. Las APIs de WhatsApp y Telegram se simulan con WireMock, así que no se envía ningún mensaje real; **si Docker no está encendido se omiten** en lugar de fallar (revisa que diga `Skipped: 0`).

## Perfiles

| Perfil | Uso | Configuración |
|---|---|---|
| `dev` (por defecto) | Desarrollo local | MySQL de `docker-compose`, SQL en consola, salud con detalle |
| `prod` | Railway / Render | Todo por variables de entorno, Swagger apagado salvo `SWAGGER_ENABLED=true` |
| `test` | Pruebas de integración | La conexión la pone Testcontainers |

Variables de entorno:

| Variable | Por defecto (dev) | Descripción |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `3306`, `agenda_consultorios` | Conexión en dev |
| `DB_URL` | — | URL JDBC completa en prod |
| `DB_USER`, `DB_PASSWORD` | `agenda`, `agenda_local_123` | Credenciales |
| `PORT` | `8080` | Puerto HTTP (Railway y Render lo definen solos) |
| `SPRING_PROFILES_ACTIVE` | `dev` | `prod` en producción |
| `JWT_SECRETO` | clave de desarrollo | **Obligatoria en prod**: clave HMAC de 32 bytes o más (por ejemplo, 64 caracteres aleatorios) |
| `CORS_ORIGENES` | `http://localhost:5173` | Orígenes del frontend, separados por coma |
| `SWAGGER_ENABLED` | `false` en prod | Publicar la documentación |
| `NOTIFICACIONES_ACTIVAS` | `true` | Encender o apagar el scheduler de recordatorios |
| `WHATSAPP_HABILITADO` | `false` | Activar el canal WhatsApp |
| `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_TOKEN` | — | Id del número emisor y token de acceso de Meta |
| `WHATSAPP_PLANTILLA`, `WHATSAPP_IDIOMA` | `recordatorio_cita`, `es` | Plantilla aprobada y su idioma |
| `WHATSAPP_VERSION_API` | `v24.0` | Versión de la Graph API |
| `WHATSAPP_TOKEN_VERIFICACION` | — | Texto que se escribe en Meta al registrar el webhook |
| `WHATSAPP_SECRETO_APP` | — | App Secret de Meta, para validar la firma del webhook |
| `CORREO_HABILITADO`, `CORREO_REMITENTE` | `false`, — | Canal correo y su remitente |
| `SMTP_HOST`, `SMTP_PUERTO`, `SMTP_USUARIO`, `SMTP_PASSWORD` | `smtp.gmail.com`, `587`, —, — | Servidor de correo (con Gmail, contraseña de aplicación) |
| `TELEGRAM_HABILITADO`, `TELEGRAM_TOKEN` | `false`, — | Canal Telegram y el token del bot de @BotFather |

## Arquitectura

Organizada **por funcionalidad** (cada carpeta es un módulo del negocio) y dentro de cada una por capas `controller → service → repository`:

```
src/main/java/pe/agendaconsultorios/
├── AgendaBackendApplication.java
├── config/            Reloj de Lima, auditoría JPA, CORS, OpenAPI
├── comun/
│   ├── entidad/       EntidadAuditada (creado_en, actualizado_en, creado_por, actualizado_por)
│   ├── error/         ManejadorGlobalErrores (ProblemDetail), códigos de error
│   ├── tenant/        ConsultorioActual: de qué consultorio es la solicitud
│   ├── validacion/    @TelefonoPeruano, @DocumentoValido
│   └── web/           PaginaResponse
├── seguridad/         Spring Security, JWT, login, refresco rotativo, roles
├── auditoria/         Bitácora de accesos y cambios (Ley 29733)
├── consultorio/       Entidad del tenant
├── doctor/            Doctores y horarios semanales
├── servicio/          Catálogo de servicios
├── disponibilidad/    Feriados, bloqueos y DisponibilidadService
├── paciente/          CRUD de pacientes
├── consentimiento/    Consentimientos con evidencia (Ley 29733)
├── cita/              Agenda y ciclo de vida de la cita
└── notificacion/      Scheduler de recordatorios, reintentos y respaldo
    ├── canal/         WhatsApp Cloud API, correo SMTP, Telegram Bot API
    └── webhook/       Estados de entrega y botones Confirmar / Cancelar
```

```mermaid
flowchart LR
    Cliente -->|Authorization: Bearer JWT| Seguridad[Spring Security]
    Seguridad -->|rol y consultorio del token| Controller
    Controller -->|DTO record| Service
    Service --> Repository
    Service --> Disponibilidad[DisponibilidadService]
    Repository -->|JPA| MySQL[(MySQL 8)]
    Flyway -->|V1, V2, V3| MySQL
    Programador[Scheduler + ShedLock] --> Recordatorios[RecordatorioService]
    Recordatorios -->|plantilla| Meta[WhatsApp Cloud API]
    Meta -->|webhook firmado| Webhook[WhatsAppWebhookController]
    Webhook -->|confirmar / cancelar| Repository
    Service -.->|ReglaNegocioException| Manejador[ManejadorGlobalErrores]
    Manejador -.->|ProblemDetail| Cliente
```

## Decisiones técnicas

- **El esquema lo maneja Flyway, no Hibernate.** El `pom.xml` copia `database-mysql/migraciones/V*.sql` al classpath, así el SQL vive en un solo lugar. Hibernate corre con `ddl-auto=validate`: si una entidad no coincide con la base, la aplicación no arranca.
- **Base creada por docker-compose.** Esa base ya tiene V1 y V2 pero no la tabla de Flyway; con `baseline-on-migrate` Flyway la marca como versión 2 y solo aplicará lo nuevo (V3 en adelante). En `prod` está apagado: la base debe nacer con Flyway.
- **Multi-consultorio explícito.** Cada consulta filtra por `consultorio_id` usando `ConsultorioActual`, que lo lee del claim `consultorio` del JWT: lo fija el servidor al iniciar sesión y viaja firmado, el cliente no puede elegir otro. Pedir un recurso de otro consultorio responde 404, para no revelar qué ids existen. La base además lo garantiza con llaves foráneas compuestas.
- **Sin cruces de citas, en dos capas.** El servicio revisa el cruce antes de guardar (mensaje claro) y el trigger `trg_citas_sin_cruce_*` es la última barrera cuando dos personas reservan a la vez. Ambos casos responden `409 CITA_CRUZADA`. Los rangos son `[inicio, fin)`: una cita puede empezar justo cuando termina otra.
- **Disponibilidad con sobrecupo.** Fuera del horario del doctor, en feriado o en un bloqueo responde `422 FUERA_DE_DISPONIBILIDAD` con la lista de motivos; recepción puede forzar un sobrecupo con `forzarFueraDeHorario: true`. Un cruce con otra cita nunca se puede forzar.
- **Estados HL7 FHIR.** Las transiciones viven en `EstadoCita` y en los métodos de `Cita`; una transición inválida responde `409 TRANSICION_INVALIDA`. Las citas no se borran: se anulan con `registro-erroneo` (FHIR `entered-in-error`).
- **Reprogramar** cancela la cita original y crea una nueva enlazada con `citaAnteriorId` (FHIR `previousAppointment`), así queda la historia.
- **Borrado lógico de pacientes** con `eliminado_en`, filtrado en cada consulta. No se permite si el paciente tiene citas pendientes. Si se registra de nuevo a alguien eliminado (mismo documento), se restaura en vez de duplicarlo.
- **Bloqueo optimista** con `@Version`: al editar se envía la `version` leída; si otro usuario guardó antes, responde `409 CONFLICTO_DE_VERSION`.
- **Hora de Lima sin conversiones.** Las columnas `DATETIME` guardan hora local de Lima. La aplicación usa un `Clock` de `America/Lima` y `hibernate.type.java_time_use_direct_jdbc=true`, así un `LocalDateTime` llega a la base tal cual aunque el servidor esté en UTC (se comprobó que sin esa opción se desfasaba 5 horas).
- **Consentimiento (Ley 29733).** Un paciente nuevo nace con `aceptaRecordatorios = false`: se activa solo al registrar un consentimiento con evidencia (ver [Recordatorios](#recordatorios)).

## Recordatorios

Cada 15 minutos una tarea programada (`ProgramadorRecordatorios`) hace dos cosas:

1. **Programa** el recordatorio de las citas `PENDIENTE` o `CONFIRMADA` que empiezan en las próximas 24 horas. Usa el canal preferido del paciente si cumple tres condiciones: el canal está configurado, el paciente tiene ese dato de contacto y tiene vigente el consentimiento para ese canal. Si no, prueba con WhatsApp, correo y Telegram en ese orden. La clave única `(cita, tipo, canal)` impide duplicados.
2. **Envía** los pendientes y los reintentos que ya tocan, cada uno en su propia transacción. Si un envío falla, se reintenta con espera creciente (5, 10 y 20 minutos). Al tercer fallo, el recordatorio pasa al siguiente canal permitido en la misma vuelta. Antes de enviar se vuelve a comprobar que la cita siga activa y que el consentimiento no se haya retirado; si no, el recordatorio queda `CANCELADO`.

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE
    PENDIENTE --> ENVIADO: el proveedor lo acepta
    PENDIENTE --> FALLIDO: error (reintento con espera creciente)
    FALLIDO --> ENVIADO: reintento exitoso
    FALLIDO --> [*]: 3 intentos, pasa al canal de respaldo
    ENVIADO --> ENTREGADO: webhook delivered
    ENTREGADO --> LEIDO: webhook read
    ENVIADO --> FALLIDO: webhook failed
    PENDIENTE --> CANCELADO: la cita se canceló o se retiró el consentimiento
```

- **Una sola instancia a la vez.** ShedLock guarda un candado en la tabla `shedlock` (migración V3). Si el backend corre en dos servidores, solo uno ejecuta cada vuelta.
- **Webhook de WhatsApp** (`/api/v1/webhooks/whatsapp`, público). El `GET` responde la verificación de Meta solo si el token coincide. Cada `POST` debe traer la firma `X-Hub-Signature-256` (HMAC-SHA256 del cuerpo con el App Secret), que se compara en tiempo constante; sin firma válida responde `401`. Los estados `delivered`, `read` y `failed` actualizan el recordatorio sin retroceder aunque lleguen desordenados. El botón **Confirmar** pasa la cita a `CONFIRMADA` (vía WhatsApp) y **Cancelar** la cancela como cancelada por el paciente. Solo se acepta la respuesta si llega del mismo número al que se envió. Si Meta reenvía el mismo evento, no se aplica dos veces.
- **Consentimientos.** `consentimientos` es de solo inserción: otorgar o revocar crea una fila nueva con medio, versión del texto, evidencia, IP y usuario, y el estado vigente es la fila más reciente. Para otorgar se exige evidencia, salvo por formulario web, donde queda la IP. Revocar siempre se permite. En la misma transacción se actualiza `pacientes.acepta_recordatorios`.

### Configurar WhatsApp (modo prueba, gratis)

1. En [Meta for Developers](https://developers.facebook.com/) crea una app de tipo **Empresa** y agrégale el producto **WhatsApp**. Meta da un número de prueba y permite registrar hasta 5 números destino.
2. Copia el **Phone number ID** en `WHATSAPP_PHONE_NUMBER_ID` y crea un **token permanente** con un usuario del sistema en el Business Manager (el token temporal dura 24 horas) para `WHATSAPP_TOKEN`.
3. En **Plantillas de mensajes** crea `recordatorio_cita` (categoría *Utilidad*, idioma español) con este cuerpo y dos botones de respuesta rápida, **Confirmar** y **Cancelar**:

   ```
   Hola {{1}}, te recordamos tu cita con {{2}} el {{3}} a las {{4}} en {{5}}.
   ```

4. En **Configuración → Webhook** registra `https://<tu-dominio>/api/v1/webhooks/whatsapp` con el mismo texto de `WHATSAPP_TOKEN_VERIFICACION`, y suscribe el campo `messages`. Copia el **App Secret** (Configuración básica de la app) en `WHATSAPP_SECRETO_APP`.
5. Arranca con `WHATSAPP_HABILITADO=true`. En local, el webhook necesita una URL pública (por ejemplo, un túnel como ngrok o Cloudflare Tunnel).

## Seguridad

- **Token de acceso**: JWT firmado con HS256, dura 15 minutos. Claims: `sub` (usuario), `consultorio`, `rol`, `nombre` y `doctor` (si el usuario es un doctor con ficha). Se valida firma, vencimiento y emisor.
- **Token de refresco**: valor aleatorio de 256 bits, dura 7 días y es **de un solo uso**: cada `/auth/refresh` lo revoca y entrega otro. En la base se guarda solo su hash SHA-256 (`tokens_refresco`). Si alguien presenta un token ya usado, se considera robado y **se cierran todas las sesiones del usuario** (rotación con detección de reutilización, RFC 9700).
- **Bloqueo de cuenta**: 5 contraseñas incorrectas seguidas bloquean la cuenta 15 minutos (`423 CUENTA_BLOQUEADA`) y cierran sus sesiones. Un correo inexistente responde igual que una contraseña incorrecta, y tarda lo mismo (se compara contra un hash de relleno), para no revelar qué correos existen.
- **Sin estado y sin CSRF**: no hay sesión en el servidor; el token va en la cabecera `Authorization`, no en una cookie.
- **Auditoría (Ley 29733)**: la tabla `auditoria` registra inicios de sesión (exitosos y fallidos), cierres, y quién creó, vio, modificó o eliminó pacientes y citas, con IP y navegador. Los cambios de estado guardan el antes y el después. `creado_por` y `actualizado_por` se llenan solos con el usuario del token.
- **Secreto en producción**: el perfil `prod` no arranca sin la variable `JWT_SECRETO`.

### Permisos por rol

| Acción | ADMIN | RECEPCION | DOCTOR |
|---|:-:|:-:|:-:|
| Ver pacientes, doctores y servicios | ✅ | ✅ | ✅ |
| Registrar y editar pacientes | ✅ | ✅ | ❌ |
| Eliminar pacientes | ✅ | ❌ | ❌ |
| Ver citas | ✅ todas | ✅ todas | ✅ solo las suyas |
| Agendar, editar, reprogramar, confirmar, cancelar, llegada, no asistió | ✅ | ✅ | ❌ |
| Marcar como atendida | ✅ | ❌ | ✅ solo las suyas |
| Anular (registro erróneo) | ✅ | ❌ | ❌ |
| Ver y registrar consentimientos, ver recordatorios de una cita | ✅ | ✅ | ❌ |

## Endpoints (v1)

Todos bajo `/api/v1`. Salvo los marcados como públicos, requieren `Authorization: Bearer <tokenAcceso>`.

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/auth/login` | Público. Devuelve `tokenAcceso`, `tokenRefresco` y el usuario |
| POST | `/auth/refresh` | Público. Cambia un token de refresco por un par nuevo |
| POST | `/auth/logout` | Público. Revoca el token de refresco |
| GET | `/auth/me` | Usuario de la sesión |
| GET | `/pacientes?q=&page=&size=&sort=` | Buscar por nombre, apellido, documento o teléfono |
| GET | `/pacientes/{id}` | Ver un paciente |
| POST | `/pacientes` | Registrar (o restaurar si estaba eliminado) |
| PUT | `/pacientes/{id}` | Actualizar (requiere `version`) |
| DELETE | `/pacientes/{id}` | Borrado lógico |
| GET | `/citas?desde=&hasta=&doctorId=&pacienteId=&estado=` | Listar para el calendario (máx. 93 días) |
| GET | `/citas/{id}` | Ver una cita |
| POST | `/citas` | Agendar |
| PUT | `/citas/{id}` | Editar una cita pendiente o confirmada (requiere `version`) |
| POST | `/citas/{id}/reprogramar` | Reprogramar |
| POST | `/citas/{id}/confirmar` | PENDIENTE → CONFIRMADA |
| POST | `/citas/{id}/llegada` | → EN_ESPERA |
| POST | `/citas/{id}/atender` | EN_ESPERA → ATENDIDA |
| POST | `/citas/{id}/cancelar` | → CANCELADA |
| POST | `/citas/{id}/no-asistio` | → NO_ASISTIO (solo después de la hora de la cita) |
| POST | `/citas/{id}/registro-erroneo` | Anular una cita creada por error |
| GET | `/pacientes/{id}/consentimientos` | Consentimientos vigentes e historial |
| POST | `/pacientes/{id}/consentimientos` | Otorgar o revocar un consentimiento |
| GET | `/citas/{id}/recordatorios` | Canal, estado de entrega, intentos y respuesta del paciente |
| GET | `/webhooks/whatsapp` | Público. Verificación del webhook por Meta |
| POST | `/webhooks/whatsapp` | Público con firma. Estados de entrega y botones Confirmar / Cancelar |
| GET | `/doctores` | Doctores activos |
| GET | `/servicios` | Servicios activos |

### Formato de error

```json
{
  "type": "about:blank",
  "title": "Regla de negocio no cumplida",
  "status": 422,
  "detail": "El horario no está disponible. Si es un sobrecupo autorizado, envía forzarFueraDeHorario = true.",
  "instance": "/api/v1/citas",
  "codigo": "FUERA_DE_DISPONIBILIDAD",
  "timestamp": "2026-12-07T17:05:49-05:00",
  "motivos": ["El 08/12/2026 es feriado: Inmaculada Concepción."]
}
```

| Código | HTTP | Cuándo |
|---|---|---|
| `VALIDACION` | 400 | Datos inválidos (incluye `errores` con `campo` y `mensaje`) |
| `SOLICITUD_MAL_FORMADA` | 400 | JSON inválido, fecha mal escrita, valor fuera de la lista |
| `RANGO_INVALIDO` | 400 | Fin antes del inicio, más de 8 h o rango de búsqueda mayor a 93 días |
| `NO_AUTENTICADO` | 401 | Falta el token, está vencido o su firma no es válida |
| `FIRMA_INVALIDA` | 401 | Notificación al webhook de WhatsApp sin firma válida |
| `CREDENCIALES_INVALIDAS` | 401 | Correo o contraseña incorrectos |
| `TOKEN_INVALIDO` / `TOKEN_VENCIDO` | 401 | Token de refresco desconocido o vencido |
| `TOKEN_REUTILIZADO` | 401 | Token de refresco ya usado: se cerraron todas las sesiones |
| `ACCESO_DENEGADO` | 403 | El rol no permite la operación |
| `CUENTA_BLOQUEADA` | 423 | 5 intentos fallidos: cuenta bloqueada 15 minutos |
| `RECURSO_NO_ENCONTRADO` | 404 | No existe o es de otro consultorio |
| `PACIENTE_DUPLICADO` | 409 | Documento ya registrado en el consultorio |
| `PACIENTE_CON_CITAS_FUTURAS` | 409 | Se intenta eliminar un paciente con citas pendientes |
| `CITA_CRUZADA` | 409 | El doctor ya tiene una cita en ese horario |
| `TRANSICION_INVALIDA` / `CITA_NO_EDITABLE` | 409 | Cambio de estado no permitido |
| `CONFLICTO_DE_VERSION` | 409 | Otro usuario guardó antes (bloqueo optimista) |
| `FECHA_EN_PASADO` | 422 | La cita empieza en el pasado |
| `FUERA_DE_DISPONIBILIDAD` | 422 | Fuera de horario, feriado o bloqueo (incluye `motivos`) |
| `DOCTOR_INACTIVO` / `SERVICIO_INACTIVO` | 422 | No se pueden usar para nuevas citas |
| `EVIDENCIA_REQUERIDA` | 422 | Se otorga un consentimiento sin evidencia (salvo formulario web) |
| `CANAL_SIN_DATOS` | 422 | Se acepta un canal sin el dato de contacto (correo o chat de Telegram) |
