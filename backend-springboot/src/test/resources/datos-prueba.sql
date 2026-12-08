-- Datos de prueba para las pruebas de integración. Se recargan antes de cada prueba.
-- Dos consultorios para comprobar el aislamiento multi-consultorio.
DELETE FROM recordatorios;
DELETE FROM consentimientos;
DELETE FROM citas;
DELETE FROM bloqueos_agenda;
DELETE FROM horarios_doctor;
DELETE FROM servicios;
DELETE FROM pacientes;
DELETE FROM doctores;
DELETE FROM feriados WHERE consultorio_id IS NOT NULL;
DELETE FROM usuarios;
DELETE FROM consultorios;

INSERT INTO consultorios (id, nombre, ruc) VALUES
(1, 'Consultorio Uno', '20111111111'),
(2, 'Consultorio Dos', '20222222222');

INSERT INTO doctores (id, consultorio_id, nombres, apellidos, especialidad, duracion_cita_min) VALUES
(1, 1, 'Rosa', 'Quispe', 'Medicina General', 30),
(2, 2, 'Jorge', 'Mendoza', 'Odontología', 45);

-- Horario amplio todos los días para que las pruebas no dependan del día de la semana
INSERT INTO horarios_doctor (doctor_id, dia_semana, hora_inicio, hora_fin, vigente_desde) VALUES
(1, 1, '08:00', '20:00', '2026-01-01'), (1, 2, '08:00', '20:00', '2026-01-01'),
(1, 3, '08:00', '20:00', '2026-01-01'), (1, 4, '08:00', '20:00', '2026-01-01'),
(1, 5, '08:00', '20:00', '2026-01-01'), (1, 6, '08:00', '20:00', '2026-01-01'),
(1, 7, '08:00', '20:00', '2026-01-01');

INSERT INTO servicios (id, consultorio_id, nombre, duracion_min) VALUES
(1, 1, 'Consulta general', 30),
(2, 1, 'Limpieza dental', 45);

INSERT INTO pacientes (id, consultorio_id, nombres, apellidos, tipo_documento, numero_documento, telefono) VALUES
(1, 1, 'Carlos', 'Ramírez Torres', 'DNI', '45678912', '+51987654321'),
(2, 2, 'Lucía', 'Flores Díaz', 'DNI', '70000001', '+51987000001');
