# Base de datos (MySQL / MariaDB)

Esquema de la Agenda para Consultorios. Funciona en MySQL 8.0.16+ y MariaDB 10.5+ (InnoDB, `utf8mb4`).

- `migraciones/`: scripts que crean y modifican tablas, numerados en orden con el formato de Flyway (`V1__...sql`, `V2__...sql`). Nunca se edita una migración ya subida; los cambios van en una nueva.
- `semillas/`: datos de prueba para desarrollo.

| Archivo | Qué hace |
|---|---|
| `migraciones/V1__esquema_inicial.sql` | Crea las 6 tablas, sus llaves foráneas, validaciones e índices |
| `semillas/datos_demo.sql` | 1 consultorio, 3 usuarios, 2 doctores, 5 pacientes, 8 citas y 5 recordatorios |

Para levantarla con Docker, mira [`docker/README.md`](../docker/README.md).

## Diagrama entidad-relación

```mermaid
erDiagram
    CONSULTORIOS ||--o{ USUARIOS : "tiene"
    CONSULTORIOS ||--o{ DOCTORES : "tiene"
    CONSULTORIOS ||--o{ PACIENTES : "atiende"
    CONSULTORIOS ||--o{ CITAS : "agenda"
    USUARIOS |o--o| DOCTORES : "puede ser"
    USUARIOS |o--o{ CITAS : "registra"
    DOCTORES ||--o{ CITAS : "atiende"
    PACIENTES ||--o{ CITAS : "reserva"
    CITAS ||--o{ RECORDATORIOS : "genera"

    CONSULTORIOS {
        bigint id PK
        varchar nombre
        char ruc UK "11 dígitos"
        varchar direccion
        varchar distrito
        varchar zona_horaria "America/Lima"
        boolean activo
    }
    USUARIOS {
        bigint id PK
        bigint consultorio_id FK
        varchar nombre_completo
        varchar email UK
        varchar password_hash "BCrypt"
        enum rol "ADMIN, DOCTOR, RECEPCION"
        boolean activo
        datetime ultimo_acceso
    }
    DOCTORES {
        bigint id PK
        bigint consultorio_id FK
        bigint usuario_id FK,UK "opcional"
        varchar nombres
        varchar apellidos
        varchar especialidad
        varchar numero_colegiatura "CMP, COP..."
        smallint duracion_cita_min
        boolean activo
    }
    PACIENTES {
        bigint id PK
        bigint consultorio_id FK
        varchar nombres
        varchar apellidos
        enum tipo_documento "DNI, CE, PASAPORTE"
        varchar numero_documento
        varchar telefono "+519XXXXXXXX"
        varchar email
        varchar telegram_chat_id
        enum canal_preferido "WHATSAPP, EMAIL, TELEGRAM"
        boolean acepta_recordatorios
    }
    CITAS {
        bigint id PK
        bigint consultorio_id FK
        bigint doctor_id FK
        bigint paciente_id FK
        datetime fecha_hora_inicio
        datetime fecha_hora_fin
        varchar motivo
        enum estado "PENDIENTE, CONFIRMADA, CANCELADA, ATENDIDA, NO_ASISTIO"
        bigint creado_por FK
    }
    RECORDATORIOS {
        bigint id PK
        bigint cita_id FK
        enum tipo "RECORDATORIO_24H, CONFIRMACION, CANCELACION"
        enum canal "WHATSAPP, EMAIL, TELEGRAM"
        enum estado "PENDIENTE, ENVIADO, FALLIDO, CANCELADO"
        varchar destino
        datetime fecha_programada
        datetime fecha_envio
        tinyint intentos
        varchar id_mensaje_externo
    }
```

Todas las tablas tienen además `creado_en` y `actualizado_en`.

## Decisiones de diseño

- **Multi-consultorio**: casi todas las tablas llevan `consultorio_id`, así un mismo sistema puede venderse a varios consultorios sin mezclar sus datos.
- **Teléfono en formato E.164**: `pacientes.telefono` solo acepta `+51` seguido de un celular de 9 dígitos que empieza en 9 (`+51987654321`). Es el formato que pide WhatsApp Cloud API; la validación está en la base (`CHECK`) y también se hará en el backend.
- **DNI**: si el tipo es `DNI`, el número debe tener 8 dígitos.
- **Hora de Perú**: las fechas `DATETIME` se guardan en hora local de Lima (UTC-5, sin horario de verano). Docker arranca MySQL con `--default-time-zone=-05:00` para que `NOW()` coincida.
- **Doctor con o sin usuario**: un doctor puede existir sin cuenta en el sistema (`usuario_id` opcional) y una cuenta solo puede estar ligada a un doctor.
- **Sin borrado en cascada de datos clínicos**: las llaves foráneas usan `RESTRICT`; para "eliminar" se marca `activo = FALSE`. Solo los recordatorios se borran junto con su cita.
- **Un recordatorio por cita, tipo y canal**: la clave única `(cita_id, tipo, canal)` evita mensajes duplicados aunque el scheduler corra cada 15 minutos.

## Estados de una cita

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE
    PENDIENTE --> CONFIRMADA : el paciente confirma
    PENDIENTE --> CANCELADA
    CONFIRMADA --> CANCELADA
    CONFIRMADA --> ATENDIDA
    CONFIRMADA --> NO_ASISTIO
    PENDIENTE --> ATENDIDA
    PENDIENTE --> NO_ASISTIO
```

## Consulta del scheduler

Cada 15 minutos el backend busca las citas activas de las próximas 24 horas que todavía no tienen recordatorio:

```sql
SELECT c.id, c.fecha_hora_inicio, p.nombres, p.telefono, p.canal_preferido
FROM citas c
JOIN pacientes p ON p.id = c.paciente_id
WHERE c.estado IN ('PENDIENTE', 'CONFIRMADA')
  AND c.fecha_hora_inicio BETWEEN NOW() AND NOW() + INTERVAL 24 HOUR
  AND p.acepta_recordatorios = TRUE
  AND NOT EXISTS (
      SELECT 1 FROM recordatorios r
      WHERE r.cita_id = c.id AND r.tipo = 'RECORDATORIO_24H'
  )
ORDER BY c.fecha_hora_inicio;
```

Usa el índice `idx_citas_estado_inicio (estado, fecha_hora_inicio)`. Con los datos demo devuelve solo la cita 4.

Para reintentar envíos fallidos se usa `idx_recordatorios_estado_programada (estado, fecha_programada)`:

```sql
SELECT * FROM recordatorios
WHERE estado = 'FALLIDO' AND intentos < 3 AND fecha_programada <= NOW();
```

## Índices

| Tabla | Índice | Para qué sirve |
|---|---|---|
| citas | `idx_citas_estado_inicio` | Consulta del scheduler |
| citas | `idx_citas_doctor_inicio` | Calendario del doctor y evitar cruces de horario |
| citas | `idx_citas_consultorio_inicio` | Agenda diaria del consultorio |
| citas | `idx_citas_paciente_inicio` | Historial del paciente |
| recordatorios | `uk_recordatorios_cita_tipo_canal` | Evita recordatorios duplicados |
| recordatorios | `idx_recordatorios_estado_programada` | Reintentos de envíos fallidos |
| pacientes | `uk_pacientes_documento` | Un documento por paciente en cada consultorio |
| pacientes | `idx_pacientes_telefono`, `idx_pacientes_apellidos` | Búsqueda rápida en recepción |

## Datos demo

Contraseña de todos los usuarios: `Demo1234!`

| Correo | Rol |
|---|---|
| admin@consultoriodemo.pe | ADMIN |
| dra.quispe@consultoriodemo.pe | DOCTOR |
| recepcion@consultoriodemo.pe | RECEPCION |

Las citas se crean con fechas relativas al día en que se carga el script, así siempre hay citas en las próximas 24 horas. Los teléfonos son ficticios (`+51900000001` a `+51900000005`); para probar WhatsApp en modo prueba, cambia el de un paciente por tu número verificado en Meta.

> Estado: esquema inicial listo (rama `feature/database-schema`).
