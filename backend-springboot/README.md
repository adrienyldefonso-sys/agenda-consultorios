# Backend (Spring Boot)

API REST de la Agenda para Consultorios: pacientes, doctores, servicios y citas, con reglas de negocio de un consultorio real en Perú.

> Estado: **rama 3, `feature/backend-base`**. El inicio de sesión (JWT) llega en `feature/backend-auth` y los recordatorios en `feature/backend-notificaciones`. Ver [docs/PLANIFICACION.md](../docs/PLANIFICACION.md).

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
| Errores | Problem Details (RFC 9457) en español con código estable |
| Documentación | OpenAPI 3.1 y Swagger UI (springdoc) |
| Pruebas | JUnit 5, Mockito, MockMvc y Testcontainers con MySQL real |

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

Mientras no exista login, **todas las llamadas a `/api/**` necesitan la cabecera `X-Consultorio-Id`** (en los datos demo es `1`). Swagger UI ya la muestra en cada endpoint.

```powershell
curl.exe -H "X-Consultorio-Id: 1" http://localhost:8080/api/v1/citas
```

### Pruebas

```powershell
.\mvnw.cmd verify
```

Hay 63 pruebas. Las de integración (`*IntegracionTest`) levantan un MySQL 8 temporal con Testcontainers, aplican V1 y V2 con Flyway y validan el esquema; **si Docker no está encendido se omiten** en lugar de fallar.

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
| `SWAGGER_ENABLED` | `false` en prod | Publicar la documentación |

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
├── consultorio/       Entidad del tenant
├── doctor/            Doctores y horarios semanales
├── servicio/          Catálogo de servicios
├── disponibilidad/    Feriados, bloqueos y DisponibilidadService
├── paciente/          CRUD de pacientes
└── cita/              Agenda y ciclo de vida de la cita
```

```mermaid
flowchart LR
    Cliente -->|HTTP + X-Consultorio-Id| Controller
    Controller -->|DTO record| Service
    Service --> Repository
    Service --> Disponibilidad[DisponibilidadService]
    Repository -->|JPA| MySQL[(MySQL 8)]
    Flyway -->|V1, V2| MySQL
    Service -.->|ReglaNegocioException| Manejador[ManejadorGlobalErrores]
    Manejador -.->|ProblemDetail| Cliente
```

## Decisiones técnicas

- **El esquema lo maneja Flyway, no Hibernate.** El `pom.xml` copia `database-mysql/migraciones/V*.sql` al classpath, así el SQL vive en un solo lugar. Hibernate corre con `ddl-auto=validate`: si una entidad no coincide con la base, la aplicación no arranca.
- **Base creada por docker-compose.** Esa base ya tiene V1 y V2 pero no la tabla de Flyway; con `baseline-on-migrate` Flyway la marca como versión 2 y solo aplicará lo nuevo (V3 en adelante). En `prod` está apagado: la base debe nacer con Flyway.
- **Multi-consultorio explícito.** Cada consulta filtra por `consultorio_id` usando `ConsultorioActual`. Hoy lo resuelve la cabecera `X-Consultorio-Id`; en la rama de autenticación se cambia la implementación para leerlo del JWT sin tocar ningún servicio. Pedir un recurso de otro consultorio responde 404, para no revelar qué ids existen. La base además lo garantiza con llaves foráneas compuestas.
- **Sin cruces de citas, en dos capas.** El servicio revisa el cruce antes de guardar (mensaje claro) y el trigger `trg_citas_sin_cruce_*` es la última barrera cuando dos personas reservan a la vez. Ambos casos responden `409 CITA_CRUZADA`. Los rangos son `[inicio, fin)`: una cita puede empezar justo cuando termina otra.
- **Disponibilidad con sobrecupo.** Fuera del horario del doctor, en feriado o en un bloqueo responde `422 FUERA_DE_DISPONIBILIDAD` con la lista de motivos; recepción puede forzar un sobrecupo con `forzarFueraDeHorario: true`. Un cruce con otra cita nunca se puede forzar.
- **Estados HL7 FHIR.** Las transiciones viven en `EstadoCita` y en los métodos de `Cita`; una transición inválida responde `409 TRANSICION_INVALIDA`. Las citas no se borran: se anulan con `registro-erroneo` (FHIR `entered-in-error`).
- **Reprogramar** cancela la cita original y crea una nueva enlazada con `citaAnteriorId` (FHIR `previousAppointment`), así queda la historia.
- **Borrado lógico de pacientes** con `eliminado_en`, filtrado en cada consulta. No se permite si el paciente tiene citas pendientes. Si se registra de nuevo a alguien eliminado (mismo documento), se restaura en vez de duplicarlo.
- **Bloqueo optimista** con `@Version`: al editar se envía la `version` leída; si otro usuario guardó antes, responde `409 CONFLICTO_DE_VERSION`.
- **Hora de Lima sin conversiones.** Las columnas `DATETIME` guardan hora local de Lima. La aplicación usa un `Clock` de `America/Lima` y `hibernate.type.java_time_use_direct_jdbc=true`, así un `LocalDateTime` llega a la base tal cual aunque el servidor esté en UTC (se comprobó que sin esa opción se desfasaba 5 horas).
- **Consentimiento (Ley 29733).** Un paciente nuevo nace con `aceptaRecordatorios = false`: se activa solo al registrar un consentimiento con evidencia, en la rama de notificaciones.

## Endpoints (v1)

Todos bajo `/api/v1` y con la cabecera `X-Consultorio-Id`.

| Método | Ruta | Descripción |
|---|---|---|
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
| `CONSULTORIO_REQUERIDO` / `CONSULTORIO_INVALIDO` | 400 | Falta la cabecera o el consultorio no existe |
| `RANGO_INVALIDO` | 400 | Fin antes del inicio, más de 8 h o rango de búsqueda mayor a 93 días |
| `RECURSO_NO_ENCONTRADO` | 404 | No existe o es de otro consultorio |
| `PACIENTE_DUPLICADO` | 409 | Documento ya registrado en el consultorio |
| `PACIENTE_CON_CITAS_FUTURAS` | 409 | Se intenta eliminar un paciente con citas pendientes |
| `CITA_CRUZADA` | 409 | El doctor ya tiene una cita en ese horario |
| `TRANSICION_INVALIDA` / `CITA_NO_EDITABLE` | 409 | Cambio de estado no permitido |
| `CONFLICTO_DE_VERSION` | 409 | Otro usuario guardó antes (bloqueo optimista) |
| `FECHA_EN_PASADO` | 422 | La cita empieza en el pasado |
| `FUERA_DE_DISPONIBILIDAD` | 422 | Fuera de horario, feriado o bloqueo (incluye `motivos`) |
| `DOCTOR_INACTIVO` / `SERVICIO_INACTIVO` | 422 | No se pueden usar para nuevas citas |
