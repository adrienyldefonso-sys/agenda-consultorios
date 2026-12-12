# Planificación del proyecto

Guía de trabajo de la **Agenda para Consultorios**: qué se construye en cada rama, en qué orden, cuándo se da por terminada y cómo se trabaja con Git.

Cada rama sale de `main`, se trabaja de forma aislada y vuelve a `main` con un Pull Request. Al cerrar una rama se actualiza su **estado** en este documento y se agrega una fila en la bitácora del [README raíz](../README.md#bitácora-de-avances).

---

## Resumen del roadmap

| # | Rama | Objetivo | Estado |
|---|---|---|---|
| 1 | `feature/database-schema` | Esquema inicial de la base de datos y entorno Docker | ✅ Hecho |
| 2 | `feature/database-profesional` | Modelo de datos profesional (HL7 FHIR, Ley 29733, disponibilidad, auditoría) | ✅ Hecho |
| 3 | `feature/backend-base` | API REST en Spring Boot con pacientes y citas | ✅ Hecho |
| 4 | `feature/backend-auth` | Inicio de sesión con JWT, roles y tokens de refresco | ✅ Hecho |
| 5 | `feature/backend-notificaciones` | Recordatorios automáticos por WhatsApp, correo y Telegram | ✅ Hecho |
| 6 | `feature/frontend` | Interfaz web con calendario | ✅ Hecho |
| 7 | `feature/deploy` | Publicación gratuita en internet y material para el CV | 🟡 En curso |

```mermaid
flowchart LR
    A[1 database-schema] --> B[2 database-profesional] --> C[3 backend-base] --> D[4 backend-auth]
    D --> E[5 backend-notificaciones]
    D --> F[6 frontend]
    E --> G[7 deploy]
    F --> G
```

Las ramas 5 y 6 dependen de la 4 (necesitan usuarios y roles) pero no entre sí, así que pueden avanzar en paralelo si Becker y Sheila se reparten el trabajo.

---

## 1. `feature/database-schema` ✅ Hecho

**Objetivo**: tener una base de datos que soporte la agenda y los recordatorios desde el primer día.

**Alcance**
- Migración `V1__esquema_inicial.sql`: consultorios, usuarios, doctores, pacientes, citas y recordatorios.
- Índices pensados para el scheduler de 24 horas y para el calendario.
- Teléfonos en formato E.164 de Perú (`+519XXXXXXXX`).
- Datos demo y `docker-compose.yml` con MySQL 8.
- Diagrama entidad-relación en Mermaid.

**Criterios de terminado**
- [x] `docker compose up -d` levanta MySQL con el esquema y los datos demo.
- [x] Las restricciones (`CHECK`, llaves foráneas, únicas) rechazan datos inválidos.
- [x] Diagrama ER publicado en `database-mysql/README.md`.

---

## 2. `feature/database-profesional` ✅ Hecho

**Objetivo**: llevar el modelo a un nivel profesional, basado en estándares y en la ley peruana.

**Alcance**
- Investigación documentada en [`investigacion-base-de-datos.md`](investigacion-base-de-datos.md).
- Migración `V2__modelo_profesional.sql`: estados de cita de HL7 FHIR R5, servicios, horarios, bloqueos, feriados, trigger contra cruces de citas, consentimientos (Ley 29733 y opt-in de WhatsApp), auditoría, borrado lógico, bloqueo optimista, tokens de refresco y estados del webhook de WhatsApp.

**Criterios de terminado**
- [x] V1 + V2 + datos demo cargan sin errores en MySQL 8.0 y MariaDB 10.11.
- [x] El trigger anticruce resiste dos reservas simultáneas del mismo horario.
- [x] Decisiones de diseño justificadas con fuentes.

---

## 3. `feature/backend-base` ✅ Hecho

**Objetivo**: primera versión de la API REST, con una arquitectura que aguante las ramas siguientes sin rehacerse.

**Alcance**
- Spring Boot 4.2 con Java 21 y Maven (incluye Maven Wrapper).
- Arquitectura por funcionalidades (`paciente`, `cita`, `doctor`, `disponibilidad`...), cada una con sus capas `controller → service → repository`.
- Entidades JPA mapeadas al esquema V2, con `ddl-auto=validate` (Hibernate solo comprueba que el código coincide con la base, nunca la modifica).
- Flyway aplica las migraciones de `database-mysql/migraciones` (una sola fuente de verdad).
- DTOs como `record`, mappers con MapStruct y validación con Bean Validation (teléfono peruano, DNI de 8 dígitos).
- Errores con `ProblemDetail` (RFC 9457) y mensajes en español.
- CRUD de pacientes con borrado lógico y restauración, y bloqueo optimista.
- Citas: crear, listar por rango, editar, reprogramar y cambiar de estado siguiendo HL7 FHIR.
- Validación de disponibilidad (horario del doctor, feriados y bloqueos) con opción de sobrecupo autorizado.
- Multi-consultorio: toda consulta filtra por `consultorio_id` (en esta rama, por la cabecera temporal `X-Consultorio-Id`; la rama 4 la reemplazó por el JWT).
- OpenAPI 3 con Swagger UI, perfiles `dev` y `prod`, Actuator para salud.
- Pruebas unitarias, de controlador y de integración con Testcontainers (MySQL real).

**Fuera de alcance**: login y roles (rama 4), recordatorios (rama 5).

**Criterios de terminado**
- [x] `mvnw verify` compila y pasa todas las pruebas.
- [x] La aplicación arranca contra la base de Docker con `ddl-auto=validate` sin errores.
- [x] Swagger UI documenta todos los endpoints.
- [x] Un consultorio no puede ver ni modificar datos de otro (probado).
- [x] Dos citas cruzadas del mismo doctor devuelven `409 Conflict` (probado contra el trigger real).
- [x] README de `backend-springboot/` con cómo ejecutar, probar y la lista de endpoints.

---

## 4. `feature/backend-auth` ✅ Hecho

**Objetivo**: que solo usuarios registrados usen la API y cada uno vea únicamente lo que su rol permite.

**Alcance**
- Spring Security 7 sin estado, como servidor de recursos OAuth 2.0, con JWT de acceso de corta duración (15 min) firmado con HS256.
- Token de refresco rotativo: se guarda solo su hash SHA-256 en `tokens_refresco`; al usarse se revoca y se emite uno nuevo. Si se reutiliza uno ya usado, se cierran todas las sesiones del usuario.
- Endpoints `POST /api/v1/auth/login`, `/refresh`, `/logout` y `GET /api/v1/auth/me`.
- Roles `ADMIN`, `DOCTOR` y `RECEPCION` con `@PreAuthorize`. Un doctor solo ve su propia agenda.
- El consultorio se toma del JWT y reemplaza la cabecera `X-Consultorio-Id`.
- Bloqueo de cuenta tras 5 intentos fallidos (`intentos_fallidos`, `bloqueado_hasta`) durante 15 minutos.
- `AuditorAware` llena `creado_por` y `actualizado_por`; la tabla `auditoria` registra inicios de sesión, lecturas de fichas de pacientes y cambios.
- CORS configurado para el frontend.

**Criterios de terminado**
- [x] Sin token, todo endpoint (salvo login, salud y Swagger) responde `401`.
- [x] Con un rol sin permiso responde `403`.
- [x] Reutilizar un token de refresco cierra todas las sesiones del usuario.
- [x] Pruebas de seguridad por rol y de aislamiento entre consultorios con JWT (78 pruebas, 32 contra MySQL real).

---

## 5. `feature/backend-notificaciones` ✅ Hecho

**Objetivo**: enviar los recordatorios automáticos, que es el valor principal del producto.

**Alcance**
- Tarea `@Scheduled` cada 15 minutos que busca citas `PENDIENTE` o `CONFIRMADA` en las próximas 24 horas y crea los recordatorios (la clave única evita duplicados).
- Bloqueo distribuido (ShedLock) para que dos instancias no envíen lo mismo.
- Paquete `notificaciones` con una interfaz `CanalNotificacion` y tres implementaciones:
  - WhatsApp Cloud API de Meta en modo prueba, con plantillas aprobadas y botones Confirmar / Cancelar.
  - Correo con Gmail SMTP (contraseña de aplicación).
  - Telegram Bot API como respaldo.
- Endpoints de consentimientos (otorgar y revocar con evidencia) que actualizan `pacientes.acepta_recordatorios` en la misma transacción.
- Respeta el canal preferido y los consentimientos vigentes del paciente (Ley 29733).
- Webhook de WhatsApp: verificación del token, firma `X-Hub-Signature-256`, estados `sent/delivered/read/failed` y respuesta del paciente (confirma o cancela la cita).
- Reintentos con espera creciente (`proximo_intento_en`).

**Criterios de terminado**
- [ ] Un recordatorio real llega por WhatsApp a un número de prueba (pendiente: crear la app en Meta for Developers y aprobar la plantilla; pasos en `backend-springboot/README.md`).
- [x] Tocar "Confirmar" en WhatsApp cambia la cita a `CONFIRMADA` (probado con notificaciones firmadas como las de Meta).
- [x] Si WhatsApp falla, se reintenta y luego se usa el canal de respaldo.
- [x] Pruebas con WireMock para las APIs externas (105 pruebas, 51 contra MySQL real).

---

## 6. `feature/frontend` ✅ Hecho

**Objetivo**: interfaz web que la recepcionista pueda usar todo el día.

**Alcance**
- React + Vite + TypeScript + Tailwind CSS.
- FullCalendar con vistas día, semana y mes por doctor; arrastrar para reprogramar.
- Pantallas: login, calendario, pacientes (lista, búsqueda, ficha), cita (crear, cambiar estado), consentimientos y seguimiento de recordatorios.
- La configuración de horarios queda para una rama posterior: el backend todavía no expone endpoints para editarlos.
- Cliente HTTP con renovación automática del token de refresco.
- Formularios con validación y mensajes en español; diseño adaptable a celular.

**Criterios de terminado**
- [x] Flujo completo: iniciar sesión, registrar paciente, agendar cita y verla en el calendario (probado en navegador contra el backend y la base demo).
- [x] Los errores `ProblemDetail` del backend se muestran de forma clara.
- [x] Funciona en celular y escritorio.

---

## 7. `feature/deploy` 🟡 En curso

**Objetivo**: tener el sistema publicado gratis y listo para mostrar en el CV y a clientes.

**Alcance**
- Dockerfile del backend (multi-etapa) y `docker-compose` completo para local.
- Frontend en Vercel, backend en Render (Docker) y MySQL en Railway. Aiven retiró su MySQL gratuito, Render solo ofrece PostgreSQL y TiDB no admite triggers (detalle en [`DESPLIEGUE.md`](DESPLIEGUE.md)).
- GitHub Actions: compilar y probar en cada Pull Request.
- Variables de entorno y secretos fuera del código.
- Capturas de pantalla y GIF del flujo para el README y el CV.

**Criterios de terminado**
- [x] Imágenes Docker probadas como en producción: base vacía, perfil `prod`, 512 MB de memoria.
- [x] Guía de despliegue paso a paso en [`DESPLIEGUE.md`](DESPLIEGUE.md) y blueprint `render.yaml`.
- [x] README raíz con capturas, GIF y usuario de prueba.
- [ ] CI en verde en `main`.
- [ ] URL pública del frontend y de Swagger funcionando (requiere crear las cuentas de Railway, Render y Vercel).

---

## Convenciones

### Ramas

| Tipo | Formato | Ejemplo |
|---|---|---|
| Funcionalidad | `feature/<nombre-corto>` | `feature/backend-auth` |
| Corrección | `fix/<nombre-corto>` | `fix/cruce-citas-medianoche` |
| Documentación | `docs/<nombre-corto>` | `docs/guia-whatsapp` |
| Mantenimiento | `chore/<nombre-corto>` | `chore/actualizar-spring` |

- `main` siempre compila y está estable: nunca se trabaja directamente en ella.
- Cada rama sale del `main` más reciente (`git checkout main` y `git pull` antes de crearla).
- Nombres en minúsculas, con guiones y sin tildes.

### Commits

Se usa [Conventional Commits](https://www.conventionalcommits.org/es/v1.0.0/) en español:

```
<tipo>(<alcance>): <descripción en minúscula, en presente>
```

| Tipo | Uso |
|---|---|
| `feat` | Nueva funcionalidad |
| `fix` | Corrección de un error |
| `docs` | Solo documentación |
| `test` | Agregar o corregir pruebas |
| `refactor` | Cambio de código que no altera el comportamiento |
| `chore` | Configuración, dependencias, herramientas |

Alcances habituales: `db`, `backend`, `auth`, `notificaciones`, `frontend`, `deploy`, `docs`.

Ejemplos: `feat(backend): crud de pacientes con borrado lógico`, `fix(db): índice faltante en recordatorios`.

### Pull Requests

- Un PR por rama, hacia `main`.
- Título con el mismo formato que los commits.
- La descripción explica **qué** cambia, **por qué** y **cómo probarlo**.
- Antes de abrirlo: las pruebas pasan, se actualizó el README de la carpeta, la fila de la bitácora y el estado de la rama en este documento.
- Se fusiona con **merge commit** para que la historia muestre cada rama completa.
- Después de fusionar se borra la rama remota.

### Versionado de la base de datos

- Una migración ya fusionada en `main` **nunca** se edita: los cambios van en una nueva (`V3__...`, `V4__...`).
- Flyway lleva el registro en la tabla `flyway_schema_history`.
