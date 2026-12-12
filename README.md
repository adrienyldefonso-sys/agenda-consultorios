# Agenda para Consultorios con Recordatorios por WhatsApp

Aplicación web para que consultorios (médicos, dentales, psicológicos, etc.) en Perú gestionen sus citas y envíen recordatorios automáticos a sus pacientes por WhatsApp, con correo y Telegram como respaldo.

Proyecto creado por **Becker** y **Sheila**, pensado para venderse a consultorios reales y como proyecto de portafolio.

---

## Stack tecnológico

| Componente | Tecnología |
|---|---|
| Backend | Spring Boot 4.2 (Java 21, Maven), Spring Data JPA, Flyway, MapStruct, OpenAPI; Spring Security + JWT |
| Recordatorios | Tarea programada `@Scheduled` cada 15 minutos que busca las citas de las próximas 24 horas |
| Notificaciones | WhatsApp Cloud API de Meta (modo prueba, gratis), correo por Gmail SMTP y Telegram como respaldo |
| Frontend | React + Vite + Tailwind CSS + FullCalendar |
| Base de datos | MySQL / MariaDB |
| Entorno local | Docker y Docker Compose |
| Despliegue (gratis) | Vercel para el frontend; Railway o Render para el backend y la base de datos |

Por ahora no se usa ninguna API de pago.

---

## Estructura del proyecto

```
agenda-consultorios/
├── backend-springboot/    API REST en Spring Boot (seguridad JWT, citas, recordatorios y módulo de notificaciones)
├── frontend-react/        Interfaz web en React + Vite + Tailwind + FullCalendar
├── database-mysql/        Scripts SQL de la base de datos
│   ├── migraciones/       Creación y cambios de tablas, en orden
│   └── semillas/          Datos de prueba
├── docker/                Dockerfiles y docker-compose para levantar todo en local
├── docs/                  Documentación: arquitectura, decisiones, guías de despliegue
└── README.md              Este archivo (incluye la bitácora de avances)
```

Cada carpeta tiene su propio `README.md` que explica qué va dentro. El roadmap por ramas y las convenciones de Git están en [`docs/PLANIFICACION.md`](docs/PLANIFICACION.md).

---

## Flujo de trabajo con Git

- `main` siempre tiene la versión estable.
- Cada sección se trabaja en su propia rama, por ejemplo `feature/backend-base`, `feature/frontend-calendario` o `feature/notificaciones-whatsapp`.
- Al terminar una sección se abre un Pull Request hacia `main` y se anota el avance en la bitácora.
- Convenciones completas de ramas, commits (Conventional Commits) y Pull Requests en [`docs/PLANIFICACION.md`](docs/PLANIFICACION.md#convenciones).

---

## Bitácora de avances

Cada paso del proyecto se registra aquí, del más reciente al más antiguo.

| Fecha | Paso | Detalle |
|---|---|---|
| 2026-12-11 | 8. Interfaz web | Rama `feature/frontend`: React 19 + TypeScript + Vite + Tailwind CSS 4. Calendario FullCalendar por doctor con vistas día, semana, mes y lista, agendar seleccionando un horario y reprogramar arrastrando (con sobrecupo autorizado si cae fuera de la disponibilidad). Detalle de cita con cambios de estado según el rol y seguimiento de recordatorios de WhatsApp, pacientes con búsqueda y validación, ficha con consentimientos e historial (Ley 29733). Cliente HTTP con renovación automática y de un solo vuelo del token de refresco, errores ProblemDetail claros, carga diferida de páginas, diseño adaptable a celular y 17 pruebas con Vitest y Testing Library. |
| 2026-12-11 | 7. Recordatorios automáticos | Rama `feature/backend-notificaciones`: scheduler cada 15 minutos con bloqueo distribuido ShedLock (migración `V3__notificaciones.sql`) que programa el recordatorio de 24 horas por el canal preferido del paciente, solo con consentimiento vigente (Ley 29733). Canales WhatsApp Cloud API (plantilla con botones Confirmar / Cancelar), correo SMTP y Telegram Bot API, con reintentos de espera creciente y paso automático al canal de respaldo. Endpoints de consentimientos con evidencia e historial de solo inserción, webhook de WhatsApp con verificación de token y firma `X-Hub-Signature-256` que registra entregado / leído y confirma o cancela la cita según el botón, seguimiento de recordatorios por cita y 105 pruebas (WireMock para las APIs externas y 51 contra MySQL real). |
| 2026-12-08 | 6. Autenticación y roles | Rama `feature/backend-auth`: Spring Security 7 como servidor de recursos OAuth 2.0 con JWT HS256 de 15 minutos, tokens de refresco de un solo uso guardados como hash SHA-256 y con detección de reutilización (cierra todas las sesiones), bloqueo de cuenta tras 5 intentos fallidos, roles ADMIN / RECEPCION / DOCTOR con `@PreAuthorize` (el doctor solo ve y atiende su agenda), consultorio tomado del JWT en lugar de la cabecera `X-Consultorio-Id`, auditoría de sesiones, lecturas y cambios (Ley 29733), CORS para el frontend, Swagger con botón Authorize y 78 pruebas (32 de integración con MySQL real). |
| 2026-12-07 | 5. Backend base | Rama `feature/backend-base`: guía de planificación con el roadmap por ramas y convenciones en `docs/PLANIFICACION.md`, y API REST en Spring Boot 4.2 con Java 21 organizada por funcionalidades. Entidades JPA validadas contra el esquema V2 (`ddl-auto=validate`), Flyway leyendo `database-mysql/migraciones`, DTOs `record` con MapStruct, validación de celular peruano y DNI, errores Problem Details (RFC 9457) en español, CRUD de pacientes con borrado lógico, restauración y bloqueo optimista, citas con estados HL7 FHIR, reprogramación, control de cruces (servicio + trigger) y disponibilidad con sobrecupo, multi-consultorio por cabecera `X-Consultorio-Id` (temporal hasta JWT), Swagger UI, perfiles dev/prod y 63 pruebas (19 de integración con MySQL real en Testcontainers). |
| 2026-12-07 | 4. Modelo de datos profesional | Rama `feature/database-profesional`: investigación documentada en `docs/investigacion-base-de-datos.md` (HL7 FHIR R5, Ley 29733 y su reglamento, opt-in de WhatsApp, multi-consultorio, zona horaria) y migración `V2__modelo_profesional.sql` con estados de cita FHIR, horarios, bloqueos y feriados, trigger contra cruces de citas probado con concurrencia, consentimientos con historial, auditoría, tokens de refresco y estados del webhook de WhatsApp. Probado en MySQL 8.0 y MariaDB 10.11. |
| 2026-12-07 | 3. Diseño de la base de datos | Rama `feature/database-schema`: migración `V1__esquema_inicial.sql` con las tablas consultorios, usuarios, doctores, pacientes, citas y recordatorios (índices para el scheduler de 24 h y teléfonos en formato +51), datos demo, `docker-compose.yml` con MySQL 8 que carga ambos scripts, y diagrama ER en Mermaid en `database-mysql/README.md`. |
| 2026-12-07 | 2. Primer commit en GitHub | Se subió la estructura base a la rama `main` y se definió el flujo de trabajo por ramas. |
| 2026-12-07 | 1. Estructura base del monorepo | Se crearon las carpetas `backend-springboot`, `frontend-react`, `database-mysql` (con `migraciones` y `semillas`), `docker` y `docs`, cada una con su README, y este README raíz con el stack, la estructura y la bitácora. Todavía no hay código de aplicación. |

---

## Autores

- Becker
- Sheila
