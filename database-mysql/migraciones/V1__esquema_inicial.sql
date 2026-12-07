-- =====================================================================
-- V1__esquema_inicial.sql
-- Esquema inicial de la Agenda para Consultorios.
-- Compatible con MySQL 8.0.16+ y MariaDB 10.5+ (motor InnoDB, utf8mb4).
--
-- Convención de fechas: todas las columnas DATETIME guardan la hora local
-- de Perú (America/Lima, UTC-5, sin horario de verano). El contenedor de
-- Docker arranca MySQL con default-time-zone = '-05:00'.
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- consultorios: cada cliente que usa el sistema (multi-consultorio)
-- ---------------------------------------------------------------------
CREATE TABLE consultorios (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    nombre          VARCHAR(150)    NOT NULL,
    ruc             CHAR(11)        NULL,
    direccion       VARCHAR(255)    NULL,
    distrito        VARCHAR(100)    NULL,
    ciudad          VARCHAR(100)    NOT NULL DEFAULT 'Lima',
    telefono        VARCHAR(20)     NULL,
    email           VARCHAR(150)    NULL,
    zona_horaria    VARCHAR(50)     NOT NULL DEFAULT 'America/Lima',
    activo          BOOLEAN         NOT NULL DEFAULT TRUE,
    creado_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_consultorios_ruc (ruc),
    CONSTRAINT ck_consultorios_ruc CHECK (ruc IS NULL OR ruc REGEXP '^(10|15|17|20)[0-9]{9}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- usuarios: personas que inician sesión (JWT)
-- ---------------------------------------------------------------------
CREATE TABLE usuarios (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id  BIGINT UNSIGNED NOT NULL,
    nombre_completo VARCHAR(150)    NOT NULL,
    email           VARCHAR(150)    NOT NULL,
    password_hash   VARCHAR(100)    NOT NULL COMMENT 'BCrypt',
    rol             ENUM('ADMIN','DOCTOR','RECEPCION') NOT NULL,
    activo          BOOLEAN         NOT NULL DEFAULT TRUE,
    ultimo_acceso   DATETIME        NULL,
    creado_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usuarios_email (email),
    KEY idx_usuarios_consultorio (consultorio_id),
    CONSTRAINT fk_usuarios_consultorio FOREIGN KEY (consultorio_id)
        REFERENCES consultorios (id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- doctores: profesionales que atienden citas.
-- usuario_id es opcional: un doctor puede no tener acceso al sistema.
-- ---------------------------------------------------------------------
CREATE TABLE doctores (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id      BIGINT UNSIGNED NOT NULL,
    usuario_id          BIGINT UNSIGNED NULL,
    nombres             VARCHAR(100)    NOT NULL,
    apellidos           VARCHAR(100)    NOT NULL,
    especialidad        VARCHAR(100)    NOT NULL,
    numero_colegiatura  VARCHAR(20)     NULL COMMENT 'CMP, COP, CPsP, etc.',
    telefono            VARCHAR(16)     NULL,
    email               VARCHAR(150)    NULL,
    duracion_cita_min   SMALLINT UNSIGNED NOT NULL DEFAULT 30,
    activo              BOOLEAN         NOT NULL DEFAULT TRUE,
    creado_en           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_doctores_usuario (usuario_id),
    KEY idx_doctores_consultorio (consultorio_id, activo),
    CONSTRAINT fk_doctores_consultorio FOREIGN KEY (consultorio_id)
        REFERENCES consultorios (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_doctores_usuario FOREIGN KEY (usuario_id)
        REFERENCES usuarios (id) ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT ck_doctores_duracion CHECK (duracion_cita_min BETWEEN 5 AND 480)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- pacientes: el teléfono se guarda en formato E.164 de Perú: +519XXXXXXXX
-- (celular de 9 dígitos que empieza en 9), que es lo que pide WhatsApp.
-- ---------------------------------------------------------------------
CREATE TABLE pacientes (
    id                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id        BIGINT UNSIGNED NOT NULL,
    nombres               VARCHAR(100)    NOT NULL,
    apellidos             VARCHAR(100)    NOT NULL,
    tipo_documento        ENUM('DNI','CE','PASAPORTE') NOT NULL DEFAULT 'DNI',
    numero_documento      VARCHAR(15)     NOT NULL,
    fecha_nacimiento      DATE            NULL,
    telefono              VARCHAR(16)     NOT NULL,
    email                 VARCHAR(150)    NULL,
    telegram_chat_id      VARCHAR(50)     NULL,
    canal_preferido       ENUM('WHATSAPP','EMAIL','TELEGRAM') NOT NULL DEFAULT 'WHATSAPP',
    acepta_recordatorios  BOOLEAN         NOT NULL DEFAULT TRUE,
    notas                 TEXT            NULL,
    activo                BOOLEAN         NOT NULL DEFAULT TRUE,
    creado_en             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pacientes_documento (consultorio_id, tipo_documento, numero_documento),
    KEY idx_pacientes_telefono (consultorio_id, telefono),
    KEY idx_pacientes_apellidos (consultorio_id, apellidos, nombres),
    CONSTRAINT fk_pacientes_consultorio FOREIGN KEY (consultorio_id)
        REFERENCES consultorios (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT ck_pacientes_telefono CHECK (telefono REGEXP '^\\+519[0-9]{8}$'),
    CONSTRAINT ck_pacientes_dni CHECK (tipo_documento <> 'DNI' OR numero_documento REGEXP '^[0-9]{8}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- citas
-- Estados: PENDIENTE -> CONFIRMADA -> ATENDIDA
--          y en cualquier momento CANCELADA o NO_ASISTIO
-- ---------------------------------------------------------------------
CREATE TABLE citas (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id    BIGINT UNSIGNED NOT NULL,
    doctor_id         BIGINT UNSIGNED NOT NULL,
    paciente_id       BIGINT UNSIGNED NOT NULL,
    fecha_hora_inicio DATETIME        NOT NULL,
    fecha_hora_fin    DATETIME        NOT NULL,
    motivo            VARCHAR(255)    NULL,
    estado            ENUM('PENDIENTE','CONFIRMADA','CANCELADA','ATENDIDA','NO_ASISTIO') NOT NULL DEFAULT 'PENDIENTE',
    notas             TEXT            NULL,
    motivo_cancelacion VARCHAR(255)   NULL,
    creado_por        BIGINT UNSIGNED NULL,
    creado_en         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- Scheduler: citas PENDIENTE/CONFIRMADA que empiezan en las próximas 24 h
    KEY idx_citas_estado_inicio (estado, fecha_hora_inicio),
    -- Calendario del doctor y validación de cruces de horario
    KEY idx_citas_doctor_inicio (doctor_id, fecha_hora_inicio),
    -- Agenda diaria del consultorio
    KEY idx_citas_consultorio_inicio (consultorio_id, fecha_hora_inicio),
    -- Historial del paciente
    KEY idx_citas_paciente_inicio (paciente_id, fecha_hora_inicio),
    KEY idx_citas_creado_por (creado_por),
    CONSTRAINT fk_citas_consultorio FOREIGN KEY (consultorio_id)
        REFERENCES consultorios (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_citas_doctor FOREIGN KEY (doctor_id)
        REFERENCES doctores (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_citas_paciente FOREIGN KEY (paciente_id)
        REFERENCES pacientes (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_citas_creado_por FOREIGN KEY (creado_por)
        REFERENCES usuarios (id) ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT ck_citas_horario CHECK (fecha_hora_fin > fecha_hora_inicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- recordatorios: un registro por cada mensaje que se intenta enviar.
-- La clave única (cita_id, tipo, canal) evita que el scheduler, que corre
-- cada 15 minutos, mande dos veces el mismo recordatorio por el mismo canal.
-- ---------------------------------------------------------------------
CREATE TABLE recordatorios (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    cita_id             BIGINT UNSIGNED NOT NULL,
    tipo                ENUM('RECORDATORIO_24H','CONFIRMACION','CANCELACION') NOT NULL DEFAULT 'RECORDATORIO_24H',
    canal               ENUM('WHATSAPP','EMAIL','TELEGRAM') NOT NULL,
    estado              ENUM('PENDIENTE','ENVIADO','FALLIDO','CANCELADO') NOT NULL DEFAULT 'PENDIENTE',
    destino             VARCHAR(150)    NOT NULL COMMENT 'Teléfono, correo o chat_id usado',
    fecha_programada    DATETIME        NOT NULL,
    fecha_envio         DATETIME        NULL,
    intentos            TINYINT UNSIGNED NOT NULL DEFAULT 0,
    id_mensaje_externo  VARCHAR(100)    NULL COMMENT 'wamid de WhatsApp, Message-ID, etc.',
    ultimo_error        VARCHAR(500)    NULL,
    creado_en           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_recordatorios_cita_tipo_canal (cita_id, tipo, canal),
    -- Reintentos: recordatorios PENDIENTE/FALLIDO cuya fecha programada ya pasó
    KEY idx_recordatorios_estado_programada (estado, fecha_programada),
    CONSTRAINT fk_recordatorios_cita FOREIGN KEY (cita_id)
        REFERENCES citas (id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT ck_recordatorios_envio CHECK (estado <> 'ENVIADO' OR fecha_envio IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
