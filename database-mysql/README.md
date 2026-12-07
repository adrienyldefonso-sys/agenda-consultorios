# Base de datos (MySQL / MariaDB)

Esquema de la Agenda para Consultorios. Funciona en MySQL 8.0.16+ y MariaDB 10.5+ (InnoDB, `utf8mb4`).

- `migraciones/`: scripts que crean y modifican tablas, numerados en orden con el formato de Flyway (`V1__...sql`, `V2__...sql`). Nunca se edita una migración ya subida; los cambios van en una nueva.
- `semillas/`: datos de prueba para desarrollo.

| Archivo | Qué hace |
|---|---|
| `migraciones/V1__esquema_inicial.sql` | Crea las 6 tablas base, sus llaves foráneas, validaciones e índices |
| `migraciones/V2__modelo_profesional.sql` | Estados FHIR, disponibilidad, prevención de cruces, consentimientos, auditoría y seguimiento de WhatsApp |
| `semillas/datos_demo.sql` | Consultorio, usuarios, doctores con horarios, pacientes con consentimientos, servicios, citas, recordatorios y auditoría de ejemplo |

Las decisiones están justificadas, con fuentes, en [`docs/investigacion-base-de-datos.md`](../docs/investigacion-base-de-datos.md).

Para levantarla con Docker, mira [`docker/README.md`](../docker/README.md).

Probado en MySQL 8.0.46 y MariaDB 10.11.

## Diagrama entidad-relación

```mermaid
erDiagram
    CONSULTORIOS ||--o{ USUARIOS : "tiene"
    CONSULTORIOS ||--o{ DOCTORES : "tiene"
    CONSULTORIOS ||--o{ PACIENTES : "atiende"
    CONSULTORIOS ||--o{ SERVICIOS : "ofrece"
    CONSULTORIOS ||--o{ CITAS : "agenda"
    CONSULTORIOS ||--o{ BLOQUEOS_AGENDA : "programa"
    CONSULTORIOS |o--o{ FERIADOS : "define (NULL = nacional)"
    USUARIOS |o--o| DOCTORES : "puede ser"
    USUARIOS ||--o{ TOKENS_REFRESCO : "inicia sesión"
    USUARIOS |o--o{ AUDITORIA : "realiza"
    DOCTORES ||--o{ HORARIOS_DOCTOR : "atiende en"
    DOCTORES |o--o{ BLOQUEOS_AGENDA : "no atiende en"
    DOCTORES ||--o{ CITAS : "atiende"
    PACIENTES ||--o{ CITAS : "reserva"
    PACIENTES ||--o{ CONSENTIMIENTOS : "otorga o revoca"
    SERVICIOS |o--o{ CITAS : "tipo de"
    CITAS |o--o| CITAS : "reprograma"
    CITAS ||--o{ RECORDATORIOS : "genera"

    CONSULTORIOS {
        bigint id PK
        varchar nombre
        char ruc UK
        varchar zona_horaria "America/Lima"
        boolean activo
        datetime eliminado_en "borrado lógico"
    }
    USUARIOS {
        bigint id PK
        bigint consultorio_id FK
        varchar email UK
        varchar password_hash "BCrypt"
        enum rol "ADMIN, DOCTOR, RECEPCION"
        tinyint intentos_fallidos
        datetime bloqueado_hasta
        datetime eliminado_en
    }
    DOCTORES {
        bigint id PK
        bigint consultorio_id FK
        bigint usuario_id FK "opcional"
        varchar especialidad
        varchar numero_colegiatura
        smallint duracion_cita_min
        datetime eliminado_en
    }
    PACIENTES {
        bigint id PK
        bigint consultorio_id FK
        enum tipo_documento "DNI, CE, PASAPORTE"
        varchar numero_documento
        varchar telefono "+519XXXXXXXX"
        enum canal_preferido
        boolean acepta_recordatorios "resumen de consentimientos"
        int version "bloqueo optimista"
        datetime eliminado_en
    }
    SERVICIOS {
        bigint id PK
        bigint consultorio_id FK
        varchar nombre
        smallint duracion_min
        decimal precio
        char color
        varchar instrucciones_paciente
    }
    HORARIOS_DOCTOR {
        bigint id PK
        bigint doctor_id FK
        tinyint dia_semana "1 = lunes"
        time hora_inicio
        time hora_fin
        date vigente_desde
        date vigente_hasta
    }
    BLOQUEOS_AGENDA {
        bigint id PK
        bigint consultorio_id FK
        bigint doctor_id FK "NULL = todo el consultorio"
        datetime inicio
        datetime fin
        enum tipo
    }
    FERIADOS {
        bigint id PK
        bigint consultorio_id FK "NULL = nacional"
        date fecha
        varchar nombre
    }
    CITAS {
        bigint id PK
        bigint consultorio_id FK
        bigint doctor_id FK
        bigint paciente_id FK
        bigint servicio_id FK
        datetime fecha_hora_inicio
        datetime fecha_hora_fin
        enum estado "estados FHIR"
        enum origen
        datetime confirmada_en
        datetime llegada_en
        datetime cancelada_en
        enum cancelada_por_tipo
        bigint cita_anterior_id FK
        int version
    }
    RECORDATORIOS {
        bigint id PK
        bigint cita_id FK
        enum tipo
        enum canal "WHATSAPP, EMAIL, TELEGRAM"
        enum estado "PENDIENTE a LEIDO"
        varchar plantilla
        varchar id_mensaje_externo UK "wamid"
        datetime fecha_envio
        datetime entregado_en
        datetime leido_en
        enum respuesta "CONFIRMA, CANCELA, REPROGRAMAR"
        datetime proximo_intento_en
    }
    CONSENTIMIENTOS {
        bigint id PK
        bigint paciente_id FK
        enum tipo "datos, WhatsApp, correo..."
        boolean otorgado
        enum medio
        varchar version_texto
        varchar evidencia
        datetime registrado_en
    }
    AUDITORIA {
        bigint id PK
        bigint usuario_id FK
        enum accion "CREAR, VER, EXPORTAR..."
        varchar entidad
        bigint entidad_id
        json cambios
        varchar ip_origen
        datetime creado_en
    }
    TOKENS_REFRESCO {
        bigint id PK
        bigint usuario_id FK
        char token_hash UK "SHA-256"
        datetime expira_en
        datetime revocado_en
    }
```

Todas las tablas tienen además `creado_en` y `actualizado_en`, y las principales `creado_por` y `actualizado_por`.

## Decisiones de diseño

Resumen (la justificación completa, con fuentes, está en [`docs/investigacion-base-de-datos.md`](../docs/investigacion-base-de-datos.md)):

- **Estados de cita de HL7 FHIR R5**, con cancelación, confirmación, llegada y reprogramación registradas.
- **Multi-consultorio seguro**: `consultorio_id` en las tablas principales y llaves foráneas compuestas, así una cita no puede mezclar doctores o pacientes de otro consultorio.
- **Sin cruces de citas**: un trigger con bloqueo por doctor impide dos citas activas superpuestas, incluso si se reservan al mismo tiempo.
- **Disponibilidad por reglas**: horarios semanales, bloqueos y feriados; los espacios libres se calculan, no se guardan.
- **Ley 29733 y opt-in de WhatsApp**: consentimientos con historial y evidencia, separados por finalidad.
- **Trazabilidad**: tabla `auditoria` con quién vio o cambió qué, cuándo y desde qué IP.
- **Teléfono en formato E.164**: `+51` y un celular de 9 dígitos que empieza en 9, el formato que pide WhatsApp.
- **Hora de Lima**: `DATETIME` en hora local (UTC-5, sin horario de verano).
- **Borrado lógico y bloqueo optimista** (`eliminado_en`, `version`).

## Estados de una cita

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE
    PENDIENTE --> CONFIRMADA : el paciente confirma
    PENDIENTE --> EN_ESPERA : llega sin confirmar
    CONFIRMADA --> EN_ESPERA : el paciente llega
    EN_ESPERA --> ATENDIDA
    PENDIENTE --> CANCELADA
    CONFIRMADA --> CANCELADA
    PENDIENTE --> NO_ASISTIO
    CONFIRMADA --> NO_ASISTIO
    PENDIENTE --> REGISTRO_ERRONEO
    CONFIRMADA --> REGISTRO_ERRONEO
    CANCELADA --> [*] : puede reprogramarse en una cita nueva
```

## Consulta del scheduler

Cada 15 minutos el backend busca las citas activas de las próximas 24 horas cuyos pacientes aceptan recordatorios y que todavía no tienen uno:

```sql
SELECT c.id, c.fecha_hora_inicio, p.nombres, p.telefono, p.canal_preferido
FROM citas c
JOIN pacientes p ON p.id = c.paciente_id
WHERE c.estado IN ('PENDIENTE', 'CONFIRMADA')
  AND c.fecha_hora_inicio BETWEEN NOW() AND NOW() + INTERVAL 24 HOUR
  AND p.acepta_recordatorios = TRUE
  AND p.eliminado_en IS NULL
  AND NOT EXISTS (
      SELECT 1 FROM recordatorios r
      WHERE r.cita_id = c.id AND r.tipo = 'RECORDATORIO_24H'
  )
ORDER BY c.fecha_hora_inicio;
```

Usa el índice `idx_citas_estado_inicio (estado, fecha_hora_inicio)`. Con los datos demo devuelve solo la cita 4.

Antes de enviar por un canal, el backend comprueba que el último consentimiento de ese canal esté otorgado:

```sql
SELECT otorgado FROM consentimientos
WHERE paciente_id = ? AND tipo = 'RECORDATORIOS_WHATSAPP'
ORDER BY registrado_en DESC, id DESC
LIMIT 1;
```

Reintentos de envíos fallidos, con el índice `idx_recordatorios_reintento (estado, proximo_intento_en)`:

```sql
SELECT * FROM recordatorios
WHERE estado = 'FALLIDO' AND intentos < 3 AND proximo_intento_en <= NOW();
```

## Espacios libres de un doctor en una fecha

Lo calcula el backend con estas tres consultas (más los feriados):

```sql
-- 1. Horario de ese día de la semana (WEEKDAY: 0 = lunes, por eso + 1)
SELECT hora_inicio, hora_fin FROM horarios_doctor
WHERE doctor_id = ? AND dia_semana = WEEKDAY(?) + 1
  AND vigente_desde <= ? AND (vigente_hasta IS NULL OR vigente_hasta >= ?);

-- 2. Bloqueos que tocan ese día (del doctor o de todo el consultorio)
SELECT inicio, fin FROM bloqueos_agenda
WHERE consultorio_id = ? AND (doctor_id = ? OR doctor_id IS NULL)
  AND inicio < ? + INTERVAL 1 DAY AND fin > ?;

-- 3. Citas que ocupan horario
SELECT fecha_hora_inicio, fecha_hora_fin FROM citas
WHERE doctor_id = ? AND estado IN ('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA')
  AND fecha_hora_inicio >= ? AND fecha_hora_inicio < ? + INTERVAL 1 DAY;
```

## Índices

| Tabla | Índice | Para qué sirve |
|---|---|---|
| citas | `idx_citas_estado_inicio` | Consulta del scheduler |
| citas | `idx_citas_doctor_inicio` | Calendario del doctor y búsqueda de cruces del trigger |
| citas | `idx_citas_consultorio_inicio` | Agenda diaria del consultorio |
| citas | `idx_citas_paciente_inicio` | Historial del paciente |
| recordatorios | `uk_recordatorios_cita_tipo_canal` | Evita recordatorios duplicados |
| recordatorios | `uk_recordatorios_mensaje_externo` | Encontrar el recordatorio cuando llega el webhook de WhatsApp |
| recordatorios | `idx_recordatorios_reintento` | Reintentos de envíos fallidos |
| horarios_doctor | `idx_horarios_doctor_dia` | Horario de un doctor en un día |
| bloqueos_agenda | `idx_bloqueos_doctor_inicio`, `idx_bloqueos_consultorio_inicio` | Bloqueos de un rango de fechas |
| feriados | `uk_feriados_ambito_fecha` | Un feriado por fecha, nacional o por consultorio |
| consentimientos | `idx_consentimientos_vigente` | Último consentimiento por paciente y tipo |
| auditoria | `idx_auditoria_entidad`, `idx_auditoria_usuario` | Quién tocó un registro y qué hizo un usuario |
| pacientes | `uk_pacientes_documento` | Un documento por paciente en cada consultorio |

## Vista

`v_citas_calendario` junta cita, doctor, paciente, servicio y color, lista para FullCalendar. Excluye los registros erróneos.

## Datos demo

Contraseña de todos los usuarios: `Demo1234!`

| Correo | Rol |
|---|---|
| admin@consultoriodemo.pe | ADMIN |
| dra.quispe@consultoriodemo.pe | DOCTOR |
| recepcion@consultoriodemo.pe | RECEPCION |

Las citas se crean con fechas relativas al día en que se carga el script, así siempre hay citas en las próximas 24 horas. Incluye una cita cancelada y reprogramada, una paciente que revocó su permiso de WhatsApp, horarios semanales, vacaciones de un doctor y un cierre del local. Los teléfonos son ficticios (`+51900000001` a `+51900000005`); para probar WhatsApp en modo prueba, cambia el de un paciente por tu número verificado en Meta.

> Estado: modelo profesional listo (ramas `feature/database-schema` y `feature/database-profesional`).
