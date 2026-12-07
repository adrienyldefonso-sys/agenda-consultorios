-- =====================================================================
-- datos_demo.sql
-- Datos de prueba para desarrollo. NO usar en producción.
--
-- Usuarios de demo (contraseña de todos: Demo1234!)
--   admin@consultoriodemo.pe      ADMIN
--   dra.quispe@consultoriodemo.pe DOCTOR
--   recepcion@consultoriodemo.pe  RECEPCION
--
-- Las fechas de las citas se calculan a partir del día en que se carga el
-- script, así siempre hay citas en las próximas 24 horas para probar el
-- scheduler de recordatorios.
--
-- Los teléfonos son ficticios. Para probar WhatsApp en modo prueba, cambia
-- el teléfono de un paciente por tu número verificado en Meta.
-- =====================================================================

SET NAMES utf8mb4;

-- Consultorio ----------------------------------------------------------
INSERT INTO consultorios (id, nombre, ruc, direccion, distrito, ciudad, telefono, email) VALUES
(1, 'Consultorio Demo Salud Integral', '20123456789', 'Av. Javier Prado Este 1234, Of. 502', 'San Isidro', 'Lima', '+5114567890', 'contacto@consultoriodemo.pe');

-- Usuarios (hash BCrypt de "Demo1234!") --------------------------------
INSERT INTO usuarios (id, consultorio_id, nombre_completo, email, password_hash, rol) VALUES
(1, 1, 'Administrador Demo',   'admin@consultoriodemo.pe',      '$2a$10$ommhuZ5rO0Gb/yt1c4Iu2.25Eh.jr33z2oazppLlqUupeM6VQ50me', 'ADMIN'),
(2, 1, 'Dra. Rosa Quispe',     'dra.quispe@consultoriodemo.pe', '$2a$10$ommhuZ5rO0Gb/yt1c4Iu2.25Eh.jr33z2oazppLlqUupeM6VQ50me', 'DOCTOR'),
(3, 1, 'Lucía Flores (Recepción)', 'recepcion@consultoriodemo.pe', '$2a$10$ommhuZ5rO0Gb/yt1c4Iu2.25Eh.jr33z2oazppLlqUupeM6VQ50me', 'RECEPCION');

-- Doctores ------------------------------------------------------------
-- El doctor 2 no tiene usuario: muestra que el acceso al sistema es opcional.
INSERT INTO doctores (id, consultorio_id, usuario_id, nombres, apellidos, especialidad, numero_colegiatura, telefono, email, duracion_cita_min) VALUES
(1, 1, 2,    'Rosa',  'Quispe Huamán', 'Medicina General', 'CMP 054321', '+51900000101', 'dra.quispe@consultoriodemo.pe', 30),
(2, 1, NULL, 'Jorge', 'Mendoza Ríos',  'Odontología',      'COP 012345', '+51900000102', NULL,                            45);

-- Pacientes -----------------------------------------------------------
INSERT INTO pacientes (id, consultorio_id, nombres, apellidos, tipo_documento, numero_documento, fecha_nacimiento, telefono, email, telegram_chat_id, canal_preferido, acepta_recordatorios) VALUES
(1, 1, 'Carlos',   'Ramírez Torres',   'DNI',       '45678912',  '1988-04-15', '+51900000001', 'carlos.ramirez@example.com', NULL,        'WHATSAPP', TRUE),
(2, 1, 'María',    'Gonzales Vega',    'DNI',       '72345678',  '1995-09-02', '+51900000002', 'maria.gonzales@example.com', NULL,        'WHATSAPP', TRUE),
(3, 1, 'Ana',      'Paredes Castillo', 'DNI',       '40123456',  '1979-12-20', '+51900000003', 'ana.paredes@example.com',    '123456789', 'TELEGRAM', TRUE),
(4, 1, 'Luis',     'Chávez Rojas',     'DNI',       '70987654',  '2001-06-30', '+51900000004', 'luis.chavez@example.com',    NULL,        'EMAIL',    TRUE),
(5, 1, 'Valentina','Rossi',            'PASAPORTE', 'YA1234567', '1990-01-11', '+51900000005', NULL,                         NULL,        'WHATSAPP', FALSE);

-- Citas (fechas relativas a hoy) ---------------------------------------
INSERT INTO citas (id, consultorio_id, doctor_id, paciente_id, fecha_hora_inicio, fecha_hora_fin, motivo, estado, creado_por) VALUES
-- Ayer: ya pasaron
(1, 1, 1, 1, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:30:00'), 'Control de presión arterial', 'ATENDIDA',   3),
(2, 1, 2, 2, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '11:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '11:45:00'), 'Limpieza dental',             'NO_ASISTIO', 3),
-- Próximas 24 horas: las que debe encontrar el scheduler
(3, 1, 1, 2, NOW() + INTERVAL 3 HOUR,  NOW() + INTERVAL 3 HOUR  + INTERVAL 30 MINUTE, 'Consulta por dolor de cabeza', 'CONFIRMADA', 3),
(4, 1, 2, 3, NOW() + INTERVAL 20 HOUR, NOW() + INTERVAL 20 HOUR + INTERVAL 45 MINUTE, 'Curación de caries',           'PENDIENTE',  3),
(5, 1, 1, 4, NOW() + INTERVAL 22 HOUR, NOW() + INTERVAL 22 HOUR + INTERVAL 30 MINUTE, 'Chequeo general',              'CANCELADA',  3),
(6, 1, 1, 5, NOW() + INTERVAL 23 HOUR, NOW() + INTERVAL 23 HOUR + INTERVAL 30 MINUTE, 'Certificado médico',           'PENDIENTE',  1),
-- Más adelante
(7, 1, 2, 1, TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '16:00:00'), TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '16:45:00'), 'Evaluación de ortodoncia', 'PENDIENTE', 3),
(8, 1, 1, 3, TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '10:00:00'), TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '10:30:00'), 'Control mensual',          'PENDIENTE', 2);

UPDATE citas SET motivo_cancelacion = 'El paciente reprogramará por viaje' WHERE id = 5;

-- Recordatorios -------------------------------------------------------
INSERT INTO recordatorios (cita_id, tipo, canal, estado, destino, fecha_programada, fecha_envio, intentos, id_mensaje_externo, ultimo_error) VALUES
-- Historial de las citas de ayer
(1, 'RECORDATORIO_24H', 'WHATSAPP', 'ENVIADO', '+51900000001', TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '09:05:12'), 1, 'wamid.DEMO0001', NULL),
(2, 'RECORDATORIO_24H', 'WHATSAPP', 'FALLIDO', '+51900000002', TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '11:00:00'), NULL, 3, NULL, '(#131030) Recipient phone number not in allowed list'),
(2, 'RECORDATORIO_24H', 'EMAIL',    'ENVIADO', 'maria.gonzales@example.com', TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '11:15:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '11:15:40'), 1, '<demo-0002@consultoriodemo.pe>', NULL),
-- Cita 3 (en 3 horas): ya se envió el recordatorio
(3, 'RECORDATORIO_24H', 'WHATSAPP', 'ENVIADO', '+51900000002', NOW() - INTERVAL 21 HOUR, NOW() - INTERVAL 21 HOUR + INTERVAL 1 MINUTE, 1, 'wamid.DEMO0003', NULL),
-- Cita 5 cancelada: su recordatorio quedó cancelado
(5, 'RECORDATORIO_24H', 'EMAIL',    'CANCELADO', 'luis.chavez@example.com', NOW() - INTERVAL 2 HOUR, NULL, 0, NULL, NULL);
-- La cita 4 queda SIN recordatorio a propósito: es la que el scheduler debe enviar.
-- La cita 6 tampoco tiene, pero la paciente no acepta recordatorios.
