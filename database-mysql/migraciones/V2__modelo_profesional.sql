-- =====================================================================
-- V2__modelo_profesional.sql
-- Mejoras al esquema basadas en la investigación de docs/investigacion-base-de-datos.md:
--
--   1. Estados de cita alineados con HL7 FHIR R5 (Appointment.status)
--   2. Cancelación, confirmación, llegada y reprogramación trazables
--   3. Integridad multi-consultorio con llaves foráneas compuestas
--   4. Auditoría (creado_por / actualizado_por), borrado lógico y bloqueo optimista
--   5. Catálogo de servicios (FHIR Appointment.serviceType)
--   6. Disponibilidad: horarios semanales, bloqueos de agenda y feriados (FHIR Schedule/Slot)
--   7. Prevención de cruces de citas en la propia base (trigger con bloqueo)
--   8. Consentimientos (Ley 29733 y opt-in de WhatsApp) con historial
--   9. Seguimiento de recordatorios con los estados del webhook de WhatsApp
--  10. Bitácora de auditoría y seguridad de cuentas (JWT de refresco)
--
-- Compatible con MySQL 8.0.16+ y MariaDB 10.5+.
-- Requiere: log_bin_trust_function_creators=1 si la ejecuta un usuario sin
-- privilegio SUPER con binlog activo (ver docker-compose.yml).
-- =====================================================================

SET NAMES utf8mb4;

-- =====================================================================
-- 1 y 3. Integridad multi-consultorio
-- Una cita no puede mezclar un doctor o paciente de otro consultorio.
-- =====================================================================
ALTER TABLE doctores  ADD UNIQUE KEY uk_doctores_id_consultorio  (id, consultorio_id);
ALTER TABLE pacientes ADD UNIQUE KEY uk_pacientes_id_consultorio (id, consultorio_id);
ALTER TABLE usuarios  ADD UNIQUE KEY uk_usuarios_id_consultorio  (id, consultorio_id);

-- =====================================================================
-- 4. Auditoría y borrado lógico en tablas maestras
-- =====================================================================
ALTER TABLE consultorios
    ADD COLUMN eliminado_en DATETIME NULL AFTER activo;

ALTER TABLE usuarios
    ADD COLUMN intentos_fallidos     TINYINT UNSIGNED NOT NULL DEFAULT 0 AFTER ultimo_acceso,
    ADD COLUMN bloqueado_hasta       DATETIME NULL AFTER intentos_fallidos,
    ADD COLUMN password_cambiado_en  DATETIME NULL AFTER bloqueado_hasta,
    ADD COLUMN eliminado_en          DATETIME NULL AFTER password_cambiado_en,
    ADD COLUMN creado_por            BIGINT UNSIGNED NULL AFTER eliminado_en,
    ADD COLUMN actualizado_por       BIGINT UNSIGNED NULL AFTER creado_por,
    ADD CONSTRAINT fk_usuarios_creado_por      FOREIGN KEY (creado_por)      REFERENCES usuarios (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_usuarios_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES usuarios (id) ON DELETE SET NULL;

ALTER TABLE doctores
    ADD COLUMN eliminado_en     DATETIME NULL AFTER activo,
    ADD COLUMN creado_por       BIGINT UNSIGNED NULL AFTER eliminado_en,
    ADD COLUMN actualizado_por  BIGINT UNSIGNED NULL AFTER creado_por,
    ADD CONSTRAINT fk_doctores_creado_por      FOREIGN KEY (creado_por)      REFERENCES usuarios (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_doctores_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES usuarios (id) ON DELETE SET NULL;

ALTER TABLE pacientes
    ADD COLUMN sexo             ENUM('FEMENINO','MASCULINO','OTRO','NO_INDICA') NULL AFTER fecha_nacimiento,
    ADD COLUMN eliminado_en     DATETIME NULL AFTER activo,
    ADD COLUMN creado_por       BIGINT UNSIGNED NULL AFTER eliminado_en,
    ADD COLUMN actualizado_por  BIGINT UNSIGNED NULL AFTER creado_por,
    ADD COLUMN version          INT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'Bloqueo optimista (JPA @Version)' AFTER actualizado_por,
    ADD CONSTRAINT fk_pacientes_creado_por      FOREIGN KEY (creado_por)      REFERENCES usuarios (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_pacientes_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES usuarios (id) ON DELETE SET NULL;

-- =====================================================================
-- 5. Catálogo de servicios (FHIR Appointment.serviceType)
-- =====================================================================
CREATE TABLE servicios (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id  BIGINT UNSIGNED NOT NULL,
    nombre          VARCHAR(120)    NOT NULL,
    descripcion     VARCHAR(255)    NULL,
    duracion_min    SMALLINT UNSIGNED NOT NULL DEFAULT 30,
    precio          DECIMAL(10,2)   NULL COMMENT 'Soles (PEN), referencial',
    color           CHAR(7)         NULL COMMENT 'Color en el calendario, #RRGGBB',
    instrucciones_paciente VARCHAR(500) NULL COMMENT 'FHIR patientInstruction: ayuno, traer exámenes...',
    activo          BOOLEAN         NOT NULL DEFAULT TRUE,
    creado_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_servicios_nombre (consultorio_id, nombre),
    UNIQUE KEY uk_servicios_id_consultorio (id, consultorio_id),
    CONSTRAINT fk_servicios_consultorio FOREIGN KEY (consultorio_id) REFERENCES consultorios (id),
    CONSTRAINT ck_servicios_duracion CHECK (duracion_min BETWEEN 5 AND 480),
    CONSTRAINT ck_servicios_precio   CHECK (precio IS NULL OR precio >= 0),
    CONSTRAINT ck_servicios_color    CHECK (color IS NULL OR color REGEXP '^#[0-9A-Fa-f]{6}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
-- 1 y 2. Citas: estados FHIR, ciclo de vida trazable, reprogramación
--
--   Estado (BD)        FHIR R5            Significado
--   PENDIENTE          pending            Reservada, el paciente aún no confirma
--   CONFIRMADA         booked             El paciente confirmó
--   EN_ESPERA          arrived/checked-in El paciente llegó al consultorio
--   ATENDIDA           fulfilled          Se realizó la atención
--   CANCELADA          cancelled          Cancelada por paciente o consultorio
--   NO_ASISTIO         noshow             El paciente no vino
--   REGISTRO_ERRONEO   entered-in-error   Se creó por error; no cuenta en reportes
-- =====================================================================
ALTER TABLE citas
    MODIFY COLUMN estado ENUM('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA','CANCELADA','NO_ASISTIO','REGISTRO_ERRONEO')
        NOT NULL DEFAULT 'PENDIENTE';

ALTER TABLE citas
    ADD COLUMN servicio_id          BIGINT UNSIGNED NULL AFTER paciente_id,
    ADD COLUMN origen               ENUM('RECEPCION','TELEFONO','WHATSAPP','WEB') NOT NULL DEFAULT 'RECEPCION' AFTER motivo,
    ADD COLUMN confirmada_en        DATETIME NULL AFTER estado,
    ADD COLUMN confirmada_via       ENUM('WHATSAPP','EMAIL','TELEGRAM','TELEFONO','PRESENCIAL') NULL AFTER confirmada_en,
    ADD COLUMN llegada_en           DATETIME NULL COMMENT 'Hora en que el paciente llegó (EN_ESPERA)' AFTER confirmada_via,
    ADD COLUMN cancelada_en         DATETIME NULL AFTER llegada_en,
    ADD COLUMN cancelada_por_tipo   ENUM('PACIENTE','CONSULTORIO','DOCTOR','SISTEMA') NULL COMMENT 'FHIR cancellationReason' AFTER cancelada_en,
    ADD COLUMN cancelada_por        BIGINT UNSIGNED NULL COMMENT 'Usuario que registró la cancelación' AFTER cancelada_por_tipo,
    ADD COLUMN cita_anterior_id     BIGINT UNSIGNED NULL COMMENT 'Cita que esta reprograma (FHIR previousAppointment)' AFTER motivo_cancelacion,
    ADD COLUMN actualizado_por      BIGINT UNSIGNED NULL AFTER creado_por,
    ADD COLUMN version              INT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'Bloqueo optimista (JPA @Version)' AFTER actualizado_por;

-- Completar datos de cancelaciones existentes antes de exigirlos
UPDATE citas
   SET cancelada_en = actualizado_en,
       cancelada_por_tipo = 'CONSULTORIO'
 WHERE estado = 'CANCELADA' AND cancelada_en IS NULL;

UPDATE citas
   SET confirmada_en = creado_en,
       confirmada_via = 'PRESENCIAL'
 WHERE estado IN ('CONFIRMADA','ATENDIDA') AND confirmada_en IS NULL;

-- Reemplazar las FK simples por FK compuestas (mismo consultorio)
ALTER TABLE citas
    DROP FOREIGN KEY fk_citas_doctor,
    DROP FOREIGN KEY fk_citas_paciente;

ALTER TABLE citas
    ADD KEY idx_citas_doctor_consultorio   (doctor_id, consultorio_id),
    ADD KEY idx_citas_paciente_consultorio (paciente_id, consultorio_id),
    ADD KEY idx_citas_servicio_consultorio (servicio_id, consultorio_id),
    ADD KEY idx_citas_cita_anterior (cita_anterior_id),
    ADD CONSTRAINT fk_citas_doctor   FOREIGN KEY (doctor_id, consultorio_id)   REFERENCES doctores  (id, consultorio_id),
    ADD CONSTRAINT fk_citas_paciente FOREIGN KEY (paciente_id, consultorio_id) REFERENCES pacientes (id, consultorio_id),
    ADD CONSTRAINT fk_citas_servicio FOREIGN KEY (servicio_id, consultorio_id) REFERENCES servicios (id, consultorio_id),
    ADD CONSTRAINT fk_citas_cita_anterior   FOREIGN KEY (cita_anterior_id) REFERENCES citas (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_citas_cancelada_por   FOREIGN KEY (cancelada_por)    REFERENCES usuarios (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_citas_actualizado_por FOREIGN KEY (actualizado_por)  REFERENCES usuarios (id) ON DELETE SET NULL,
    ADD CONSTRAINT ck_citas_cancelacion CHECK (estado <> 'CANCELADA' OR (cancelada_en IS NOT NULL AND cancelada_por_tipo IS NOT NULL)),
    ADD CONSTRAINT ck_citas_confirmacion CHECK (estado <> 'CONFIRMADA' OR confirmada_en IS NOT NULL);

-- =====================================================================
-- 6. Disponibilidad (equivalente a FHIR Schedule / Slot)
-- Los espacios libres no se guardan: se calculan como
--   horario semanal − feriados − bloqueos − citas activas
-- =====================================================================
CREATE TABLE horarios_doctor (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    doctor_id       BIGINT UNSIGNED NOT NULL,
    dia_semana      TINYINT UNSIGNED NOT NULL COMMENT 'ISO-8601: 1 = lunes ... 7 = domingo (java.time.DayOfWeek)',
    hora_inicio     TIME            NOT NULL,
    hora_fin        TIME            NOT NULL,
    vigente_desde   DATE            NOT NULL DEFAULT (CURRENT_DATE),
    vigente_hasta   DATE            NULL,
    creado_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_horarios_doctor_dia (doctor_id, dia_semana),
    CONSTRAINT fk_horarios_doctor FOREIGN KEY (doctor_id) REFERENCES doctores (id) ON DELETE CASCADE,
    CONSTRAINT ck_horarios_dia     CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horarios_horas   CHECK (hora_fin > hora_inicio),
    CONSTRAINT ck_horarios_vigencia CHECK (vigente_hasta IS NULL OR vigente_hasta >= vigente_desde)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Bloqueos de agenda (FHIR Slot con estado busy-unavailable).
-- doctor_id NULL = bloquea a todo el consultorio (por ejemplo, fumigación).
CREATE TABLE bloqueos_agenda (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id  BIGINT UNSIGNED NOT NULL,
    doctor_id       BIGINT UNSIGNED NULL,
    inicio          DATETIME        NOT NULL,
    fin             DATETIME        NOT NULL,
    tipo            ENUM('VACACIONES','CAPACITACION','PERSONAL','MANTENIMIENTO','OTRO') NOT NULL DEFAULT 'OTRO',
    descripcion     VARCHAR(255)    NULL,
    creado_por      BIGINT UNSIGNED NULL,
    creado_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_bloqueos_doctor_inicio (doctor_id, inicio),
    KEY idx_bloqueos_consultorio_inicio (consultorio_id, inicio),
    CONSTRAINT fk_bloqueos_consultorio FOREIGN KEY (consultorio_id) REFERENCES consultorios (id),
    CONSTRAINT fk_bloqueos_doctor FOREIGN KEY (doctor_id, consultorio_id) REFERENCES doctores (id, consultorio_id),
    CONSTRAINT fk_bloqueos_creado_por FOREIGN KEY (creado_por) REFERENCES usuarios (id) ON DELETE SET NULL,
    CONSTRAINT ck_bloqueos_rango CHECK (fin > inicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Feriados. consultorio_id NULL = feriado nacional; con valor = día no
-- laborable propio del consultorio (aniversario, feriado regional...).
CREATE TABLE feriados (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id  BIGINT UNSIGNED NULL,
    fecha           DATE            NOT NULL,
    nombre          VARCHAR(120)    NOT NULL,
    -- Columna generada para que la clave única funcione también con NULL
    ambito          BIGINT UNSIGNED AS (IFNULL(consultorio_id, 0)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_feriados_ambito_fecha (ambito, fecha),
    KEY idx_feriados_fecha (fecha),
    CONSTRAINT fk_feriados_consultorio FOREIGN KEY (consultorio_id) REFERENCES consultorios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Feriados nacionales del Perú (fuente: gob.pe). Revisar cada año: el
-- Congreso agrega feriados y Semana Santa cambia de fecha.
INSERT INTO feriados (consultorio_id, fecha, nombre) VALUES
(NULL, '2026-01-01', 'Año Nuevo'),
(NULL, '2026-04-02', 'Jueves Santo'),
(NULL, '2026-04-03', 'Viernes Santo'),
(NULL, '2026-05-01', 'Día del Trabajo'),
(NULL, '2026-06-07', 'Batalla de Arica y Día de la Bandera'),
(NULL, '2026-06-29', 'San Pedro y San Pablo'),
(NULL, '2026-07-23', 'Día de la Fuerza Aérea del Perú'),
(NULL, '2026-07-28', 'Fiestas Patrias'),
(NULL, '2026-07-29', 'Fiestas Patrias'),
(NULL, '2026-08-06', 'Batalla de Junín'),
(NULL, '2026-08-30', 'Santa Rosa de Lima'),
(NULL, '2026-10-08', 'Combate de Angamos'),
(NULL, '2026-11-01', 'Día de Todos los Santos'),
(NULL, '2026-12-08', 'Inmaculada Concepción'),
(NULL, '2026-12-09', 'Batalla de Ayacucho'),
(NULL, '2026-12-25', 'Navidad'),
(NULL, '2027-01-01', 'Año Nuevo'),
(NULL, '2027-03-25', 'Jueves Santo'),
(NULL, '2027-03-26', 'Viernes Santo'),
(NULL, '2027-05-01', 'Día del Trabajo'),
(NULL, '2027-06-07', 'Batalla de Arica y Día de la Bandera'),
(NULL, '2027-06-29', 'San Pedro y San Pablo'),
(NULL, '2027-07-23', 'Día de la Fuerza Aérea del Perú'),
(NULL, '2027-07-28', 'Fiestas Patrias'),
(NULL, '2027-07-29', 'Fiestas Patrias'),
(NULL, '2027-08-06', 'Batalla de Junín'),
(NULL, '2027-08-30', 'Santa Rosa de Lima'),
(NULL, '2027-10-08', 'Combate de Angamos'),
(NULL, '2027-11-01', 'Día de Todos los Santos'),
(NULL, '2027-12-08', 'Inmaculada Concepción'),
(NULL, '2027-12-09', 'Batalla de Ayacucho'),
(NULL, '2027-12-25', 'Navidad');

-- =====================================================================
-- 7. Prevención de cruces de citas del mismo doctor
-- MySQL no tiene restricciones de exclusión (como EXCLUDE de PostgreSQL),
-- así que se usa un trigger. Para que dos recepcionistas no reserven el
-- mismo horario al mismo tiempo, el trigger primero bloquea la fila del
-- doctor (SELECT ... FOR UPDATE), así las reservas de un mismo doctor se
-- procesan una tras otra. Luego busca cruces con una lectura con bloqueo
-- (LOCK IN SHARE MODE), que siempre lee los datos confirmados más
-- recientes y no la foto de la transacción.
-- Dos rangos [a,b) y [c,d) se cruzan si a < d AND c < b.
-- Solo cuentan las citas activas; CANCELADA, NO_ASISTIO y REGISTRO_ERRONEO
-- liberan el horario.
-- =====================================================================
DROP TRIGGER IF EXISTS trg_citas_sin_cruce_ins;
DROP TRIGGER IF EXISTS trg_citas_sin_cruce_upd;

DELIMITER $$

CREATE TRIGGER trg_citas_sin_cruce_ins
BEFORE INSERT ON citas
FOR EACH ROW
BEGIN
    DECLARE v_bloqueo BIGINT UNSIGNED;
    DECLARE v_cruces INT DEFAULT 0;

    IF NEW.estado IN ('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA') THEN
        SELECT id INTO v_bloqueo FROM doctores WHERE id = NEW.doctor_id FOR UPDATE;

        SELECT COUNT(*) INTO v_cruces
          FROM citas c
         WHERE c.doctor_id = NEW.doctor_id
           AND c.estado IN ('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA')
           AND c.fecha_hora_inicio < NEW.fecha_hora_fin
           AND NEW.fecha_hora_inicio < c.fecha_hora_fin
           LOCK IN SHARE MODE;

        IF v_cruces > 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'CITA_CRUZADA: el doctor ya tiene una cita en ese horario';
        END IF;
    END IF;
END$$

CREATE TRIGGER trg_citas_sin_cruce_upd
BEFORE UPDATE ON citas
FOR EACH ROW
BEGIN
    DECLARE v_bloqueo BIGINT UNSIGNED;
    DECLARE v_cruces INT DEFAULT 0;

    IF NEW.estado IN ('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA')
       AND (NEW.doctor_id <> OLD.doctor_id
            OR NEW.fecha_hora_inicio <> OLD.fecha_hora_inicio
            OR NEW.fecha_hora_fin <> OLD.fecha_hora_fin
            OR OLD.estado NOT IN ('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA')) THEN

        SELECT id INTO v_bloqueo FROM doctores WHERE id = NEW.doctor_id FOR UPDATE;

        SELECT COUNT(*) INTO v_cruces
          FROM citas c
         WHERE c.doctor_id = NEW.doctor_id
           AND c.id <> OLD.id
           AND c.estado IN ('PENDIENTE','CONFIRMADA','EN_ESPERA','ATENDIDA')
           AND c.fecha_hora_inicio < NEW.fecha_hora_fin
           AND NEW.fecha_hora_inicio < c.fecha_hora_fin
           LOCK IN SHARE MODE;

        IF v_cruces > 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'CITA_CRUZADA: el doctor ya tiene una cita en ese horario';
        END IF;
    END IF;
END$$

DELIMITER ;

-- =====================================================================
-- 8. Consentimientos (Ley 29733, art. 13; política de opt-in de WhatsApp)
-- Tabla de solo inserción: cada otorgamiento o revocación es una fila
-- nueva, así queda la prueba de qué aceptó el paciente, cuándo y cómo.
-- El estado vigente es la fila más reciente por (paciente, tipo).
-- pacientes.acepta_recordatorios se mantiene como resumen rápido para el
-- scheduler y el backend lo actualiza en la misma transacción.
-- =====================================================================
CREATE TABLE consentimientos (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    paciente_id     BIGINT UNSIGNED NOT NULL,
    tipo            ENUM('TRATAMIENTO_DATOS','RECORDATORIOS_WHATSAPP','RECORDATORIOS_EMAIL','RECORDATORIOS_TELEGRAM','PUBLICIDAD') NOT NULL,
    otorgado        BOOLEAN         NOT NULL COMMENT 'TRUE = acepta, FALSE = revoca o rechaza',
    medio           ENUM('FORMULARIO_WEB','FIRMA_PRESENCIAL','RESPUESTA_WHATSAPP','OTRO') NOT NULL,
    version_texto   VARCHAR(20)     NOT NULL COMMENT 'Versión del texto informativo que vio el paciente',
    evidencia       VARCHAR(255)    NULL COMMENT 'Ruta del PDF firmado, wamid de la respuesta, etc.',
    ip_origen       VARCHAR(45)     NULL,
    registrado_por  BIGINT UNSIGNED NULL,
    registrado_en   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_consentimientos_vigente (paciente_id, tipo, registrado_en),
    CONSTRAINT fk_consentimientos_paciente FOREIGN KEY (paciente_id) REFERENCES pacientes (id) ON DELETE CASCADE,
    CONSTRAINT fk_consentimientos_usuario  FOREIGN KEY (registrado_por) REFERENCES usuarios (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
-- 9. Recordatorios: estados del webhook de WhatsApp y respuesta del paciente
-- =====================================================================
ALTER TABLE recordatorios
    MODIFY COLUMN estado ENUM('PENDIENTE','ENVIADO','ENTREGADO','LEIDO','FALLIDO','CANCELADO') NOT NULL DEFAULT 'PENDIENTE';

ALTER TABLE recordatorios DROP CONSTRAINT ck_recordatorios_envio;

ALTER TABLE recordatorios
    ADD CONSTRAINT ck_recordatorios_envio
        CHECK (estado NOT IN ('ENVIADO','ENTREGADO','LEIDO') OR fecha_envio IS NOT NULL),
    ADD COLUMN plantilla           VARCHAR(100) NULL COMMENT 'Nombre de la plantilla aprobada por Meta' AFTER destino,
    ADD COLUMN proximo_intento_en  DATETIME NULL COMMENT 'Reintento con espera creciente' AFTER intentos,
    ADD COLUMN entregado_en        DATETIME NULL AFTER fecha_envio,
    ADD COLUMN leido_en            DATETIME NULL AFTER entregado_en,
    ADD COLUMN respuesta           ENUM('CONFIRMA','CANCELA','REPROGRAMAR') NULL COMMENT 'Botón que tocó el paciente' AFTER leido_en,
    ADD COLUMN respondido_en       DATETIME NULL AFTER respuesta,
    ADD UNIQUE KEY uk_recordatorios_mensaje_externo (id_mensaje_externo),
    ADD KEY idx_recordatorios_reintento (estado, proximo_intento_en);

-- =====================================================================
-- 10a. Bitácora de auditoría (trazabilidad de accesos y cambios)
-- La llena el backend (no triggers) porque solo él conoce al usuario del
-- JWT, la IP y si fue una lectura. Solo inserción.
-- =====================================================================
CREATE TABLE auditoria (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    consultorio_id  BIGINT UNSIGNED NULL,
    usuario_id      BIGINT UNSIGNED NULL,
    accion          ENUM('CREAR','ACTUALIZAR','ELIMINAR','VER','EXPORTAR','INICIAR_SESION','SESION_FALLIDA','CERRAR_SESION') NOT NULL,
    entidad         VARCHAR(50)     NOT NULL COMMENT 'Nombre de la tabla: citas, pacientes...',
    entidad_id      BIGINT UNSIGNED NULL,
    cambios         JSON            NULL COMMENT '{"campo": {"antes": x, "despues": y}}',
    ip_origen       VARCHAR(45)     NULL,
    user_agent      VARCHAR(255)    NULL,
    creado_en       DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_auditoria_entidad (entidad, entidad_id, creado_en),
    KEY idx_auditoria_usuario (usuario_id, creado_en),
    KEY idx_auditoria_consultorio (consultorio_id, creado_en),
    CONSTRAINT fk_auditoria_consultorio FOREIGN KEY (consultorio_id) REFERENCES consultorios (id) ON DELETE SET NULL,
    CONSTRAINT fk_auditoria_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
-- 10b. Tokens de refresco del JWT (se guarda solo el hash SHA-256)
-- =====================================================================
CREATE TABLE tokens_refresco (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id      BIGINT UNSIGNED NOT NULL,
    token_hash      CHAR(64)        NOT NULL COMMENT 'SHA-256 en hexadecimal',
    expira_en       DATETIME        NOT NULL,
    revocado_en     DATETIME        NULL,
    ip_origen       VARCHAR(45)     NULL,
    user_agent      VARCHAR(255)    NULL,
    creado_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tokens_hash (token_hash),
    KEY idx_tokens_usuario (usuario_id, expira_en),
    CONSTRAINT fk_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
-- Vista de apoyo: citas activas con datos para el calendario (FullCalendar)
-- =====================================================================
CREATE OR REPLACE VIEW v_citas_calendario AS
SELECT c.id,
       c.consultorio_id,
       c.doctor_id,
       CONCAT(d.nombres, ' ', d.apellidos) AS doctor,
       c.paciente_id,
       CONCAT(p.nombres, ' ', p.apellidos) AS paciente,
       s.nombre AS servicio,
       COALESCE(s.color, '#3B82F6') AS color,
       c.fecha_hora_inicio,
       c.fecha_hora_fin,
       c.estado
  FROM citas c
  JOIN doctores  d ON d.id = c.doctor_id
  JOIN pacientes p ON p.id = c.paciente_id
  LEFT JOIN servicios s ON s.id = c.servicio_id
 WHERE c.estado <> 'REGISTRO_ERRONEO';
