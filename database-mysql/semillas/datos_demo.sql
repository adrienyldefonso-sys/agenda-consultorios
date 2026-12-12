-- =====================================================================
-- datos_demo.sql
-- Datos de prueba para desarrollo. NO usar en producción.
-- Requiere las migraciones V1 y V2.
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
-- Fechas en hora de Lima aunque el servidor esté en UTC (Railway, nubes en general)
SET time_zone = '-05:00';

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

-- Servicios ------------------------------------------------------------
INSERT INTO servicios (id, consultorio_id, nombre, duracion_min, precio, color, instrucciones_paciente) VALUES
(1, 1, 'Consulta de medicina general', 30, 80.00,  '#3B82F6', 'Traer DNI y exámenes previos si los tiene.'),
(2, 1, 'Certificado médico',           30, 60.00,  '#8B5CF6', 'Traer DNI.'),
(3, 1, 'Limpieza dental',              45, 120.00, '#10B981', 'Cepillarse antes de la cita.'),
(4, 1, 'Curación dental',              45, 150.00, '#F59E0B', NULL),
(5, 1, 'Evaluación de ortodoncia',     45, 100.00, '#EC4899', 'Traer radiografía panorámica si la tiene.');

-- Horarios semanales (1 = lunes ... 7 = domingo) ------------------------
INSERT INTO horarios_doctor (doctor_id, dia_semana, hora_inicio, hora_fin, vigente_desde) VALUES
-- Dra. Quispe: lunes a viernes, mañana y tarde
(1, 1, '09:00', '13:00', '2026-01-01'), (1, 1, '15:00', '19:00', '2026-01-01'),
(1, 2, '09:00', '13:00', '2026-01-01'), (1, 2, '15:00', '19:00', '2026-01-01'),
(1, 3, '09:00', '13:00', '2026-01-01'), (1, 3, '15:00', '19:00', '2026-01-01'),
(1, 4, '09:00', '13:00', '2026-01-01'), (1, 4, '15:00', '19:00', '2026-01-01'),
(1, 5, '09:00', '13:00', '2026-01-01'), (1, 5, '15:00', '19:00', '2026-01-01'),
-- Dr. Mendoza: martes, jueves y sábado
(2, 2, '10:00', '18:00', '2026-01-01'),
(2, 4, '10:00', '18:00', '2026-01-01'),
(2, 6, '09:00', '13:00', '2026-01-01');

-- Bloqueos de agenda ---------------------------------------------------
INSERT INTO bloqueos_agenda (consultorio_id, doctor_id, inicio, fin, tipo, descripcion, creado_por) VALUES
(1, 2,    TIMESTAMP(CURDATE() + INTERVAL 10 DAY, '00:00:00'), TIMESTAMP(CURDATE() + INTERVAL 15 DAY, '00:00:00'), 'VACACIONES',    'Vacaciones del Dr. Mendoza', 1),
(1, NULL, TIMESTAMP(CURDATE() + INTERVAL 5 DAY,  '13:00:00'), TIMESTAMP(CURDATE() + INTERVAL 5 DAY,  '15:00:00'), 'MANTENIMIENTO', 'Fumigación del local', 1);

-- Feriado propio del consultorio (los nacionales vienen en la migración V2)
INSERT INTO feriados (consultorio_id, fecha, nombre) VALUES
(1, '2026-12-31', 'Cierre por inventario de fin de año');

-- Consentimientos (Ley 29733 y opt-in de WhatsApp) -----------------------
INSERT INTO consentimientos (paciente_id, tipo, otorgado, medio, version_texto, evidencia, registrado_por, registrado_en) VALUES
(1, 'TRATAMIENTO_DATOS',      TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-1.pdf', 3, NOW() - INTERVAL 30 DAY),
(1, 'RECORDATORIOS_WHATSAPP', TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-1.pdf', 3, NOW() - INTERVAL 30 DAY),
(2, 'TRATAMIENTO_DATOS',      TRUE,  'FORMULARIO_WEB',   'v1.0', NULL, NULL, NOW() - INTERVAL 20 DAY),
(2, 'RECORDATORIOS_WHATSAPP', TRUE,  'FORMULARIO_WEB',   'v1.0', NULL, NULL, NOW() - INTERVAL 20 DAY),
(2, 'RECORDATORIOS_EMAIL',    TRUE,  'FORMULARIO_WEB',   'v1.0', NULL, NULL, NOW() - INTERVAL 20 DAY),
(3, 'TRATAMIENTO_DATOS',      TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-3.pdf', 3, NOW() - INTERVAL 15 DAY),
(3, 'RECORDATORIOS_TELEGRAM', TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-3.pdf', 3, NOW() - INTERVAL 15 DAY),
(4, 'TRATAMIENTO_DATOS',      TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-4.pdf', 3, NOW() - INTERVAL 10 DAY),
(4, 'RECORDATORIOS_EMAIL',    TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-4.pdf', 3, NOW() - INTERVAL 10 DAY),
(5, 'TRATAMIENTO_DATOS',      TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-5.pdf', 3, NOW() - INTERVAL 5 DAY),
-- La paciente 5 aceptó WhatsApp y luego lo revocó: queda el historial
(5, 'RECORDATORIOS_WHATSAPP', TRUE,  'FIRMA_PRESENCIAL', 'v1.0', 'consentimientos/paciente-5.pdf', 3, NOW() - INTERVAL 5 DAY),
(5, 'RECORDATORIOS_WHATSAPP', FALSE, 'RESPUESTA_WHATSAPP', 'v1.0', 'wamid.DEMO-BAJA-0005', NULL, NOW() - INTERVAL 2 DAY);

-- Citas (fechas relativas a hoy) ---------------------------------------
INSERT INTO citas (id, consultorio_id, doctor_id, paciente_id, servicio_id, fecha_hora_inicio, fecha_hora_fin, motivo, origen, estado, confirmada_en, confirmada_via, llegada_en, creado_por) VALUES
-- Ayer: ya pasaron
(1, 1, 1, 1, 1, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '09:30:00'), 'Control de presión arterial', 'TELEFONO',  'ATENDIDA',   NOW() - INTERVAL 2 DAY, 'WHATSAPP', TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '08:52:00'), 3),
(2, 1, 2, 2, 3, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '11:00:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '11:45:00'), 'Limpieza dental',             'RECEPCION', 'NO_ASISTIO', NULL, NULL, NULL, 3),
-- Próximas 24 horas: las que debe encontrar el scheduler
(3, 1, 1, 2, 1, NOW() + INTERVAL 3 HOUR,  NOW() + INTERVAL 3 HOUR  + INTERVAL 30 MINUTE, 'Consulta por dolor de cabeza', 'WHATSAPP',  'CONFIRMADA', NOW() - INTERVAL 20 HOUR, 'WHATSAPP', NULL, 3),
(4, 1, 2, 3, 4, NOW() + INTERVAL 20 HOUR, NOW() + INTERVAL 20 HOUR + INTERVAL 45 MINUTE, 'Curación de caries',           'RECEPCION', 'PENDIENTE',  NULL, NULL, NULL, 3),
(5, 1, 1, 4, 1, NOW() + INTERVAL 22 HOUR, NOW() + INTERVAL 22 HOUR + INTERVAL 30 MINUTE, 'Chequeo general',              'TELEFONO',  'PENDIENTE',  NULL, NULL, NULL, 3),
(6, 1, 1, 5, 2, NOW() + INTERVAL 23 HOUR, NOW() + INTERVAL 23 HOUR + INTERVAL 30 MINUTE, 'Certificado médico',           'RECEPCION', 'PENDIENTE',  NULL, NULL, NULL, 1),
-- Más adelante
(7, 1, 2, 1, 5, TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '16:00:00'), TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '16:45:00'), 'Evaluación de ortodoncia', 'WEB',       'PENDIENTE', NULL, NULL, NULL, 3),
(8, 1, 1, 3, 1, TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '10:00:00'), TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '10:30:00'), 'Control mensual',          'RECEPCION', 'PENDIENTE', NULL, NULL, NULL, 2);

-- La cita 5 se cancela y se reprograma en la cita 9
UPDATE citas
   SET estado = 'CANCELADA',
       cancelada_en = NOW() - INTERVAL 1 HOUR,
       cancelada_por_tipo = 'PACIENTE',
       cancelada_por = 3,
       motivo_cancelacion = 'El paciente reprogramará por viaje'
 WHERE id = 5;

INSERT INTO citas (id, consultorio_id, doctor_id, paciente_id, servicio_id, fecha_hora_inicio, fecha_hora_fin, motivo, origen, estado, cita_anterior_id, creado_por) VALUES
(9, 1, 1, 4, 1, TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '11:00:00'), TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '11:30:00'), 'Chequeo general (reprogramada)', 'TELEFONO', 'PENDIENTE', 5, 3);

-- Recordatorios -------------------------------------------------------
INSERT INTO recordatorios (cita_id, tipo, canal, estado, destino, fecha_programada, fecha_envio, intentos, id_mensaje_externo, ultimo_error) VALUES
-- Historial de las citas de ayer
(1, 'RECORDATORIO_24H', 'WHATSAPP', 'LEIDO',   '+51900000001', TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '09:05:12'), 1, 'wamid.DEMO0001', NULL),
(2, 'RECORDATORIO_24H', 'WHATSAPP', 'FALLIDO', '+51900000002', TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '11:00:00'), NULL, 3, NULL, '(#131030) Recipient phone number not in allowed list'),
(2, 'RECORDATORIO_24H', 'EMAIL',    'ENVIADO', 'maria.gonzales@example.com', TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '11:15:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '11:15:40'), 1, '<demo-0002@consultoriodemo.pe>', NULL),
-- Cita 3 (en 3 horas): ya se envió el recordatorio
(3, 'RECORDATORIO_24H', 'WHATSAPP', 'LEIDO',   '+51900000002', NOW() - INTERVAL 21 HOUR, NOW() - INTERVAL 21 HOUR + INTERVAL 1 MINUTE, 1, 'wamid.DEMO0003', NULL),
-- Cita 5 cancelada: su recordatorio quedó cancelado
(5, 'RECORDATORIO_24H', 'EMAIL',    'CANCELADO', 'luis.chavez@example.com', NOW() - INTERVAL 2 HOUR, NULL, 0, NULL, NULL);

UPDATE recordatorios SET plantilla = 'recordatorio_cita_24h' WHERE canal = 'WHATSAPP';
-- Estados del webhook de WhatsApp y respuesta del paciente con botón
UPDATE recordatorios
   SET entregado_en = fecha_envio + INTERVAL 3 SECOND,
       leido_en     = fecha_envio + INTERVAL 10 MINUTE,
       respuesta    = 'CONFIRMA',
       respondido_en = fecha_envio + INTERVAL 11 MINUTE
 WHERE id_mensaje_externo IN ('wamid.DEMO0001', 'wamid.DEMO0003');

-- La cita 4 queda SIN recordatorio a propósito: es la que el scheduler debe enviar.
-- La cita 6 tampoco tiene, pero la paciente revocó su consentimiento.

-- Bitácora de auditoría (ejemplos) -------------------------------------
INSERT INTO auditoria (consultorio_id, usuario_id, accion, entidad, entidad_id, cambios, ip_origen, creado_en) VALUES
(1, 3, 'INICIAR_SESION', 'usuarios', 3, NULL, '192.168.1.20', NOW() - INTERVAL 2 HOUR),
(1, 3, 'CREAR',      'citas', 9, JSON_OBJECT('estado', JSON_OBJECT('antes', NULL, 'despues', 'PENDIENTE')), '192.168.1.20', NOW() - INTERVAL 1 HOUR),
(1, 3, 'ACTUALIZAR', 'citas', 5, JSON_OBJECT('estado', JSON_OBJECT('antes', 'PENDIENTE', 'despues', 'CANCELADA')), '192.168.1.20', NOW() - INTERVAL 1 HOUR),
(1, 2, 'VER',        'pacientes', 1, NULL, '192.168.1.31', NOW() - INTERVAL 30 MINUTE);
