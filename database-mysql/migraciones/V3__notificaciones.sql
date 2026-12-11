-- =====================================================================
-- V3: soporte para el envío automático de recordatorios
-- =====================================================================

-- ---------------------------------------------------------------------
-- Bloqueo distribuido de tareas programadas (ShedLock).
-- Si el backend corre en dos instancias, solo una ejecuta el scheduler
-- de recordatorios en cada vuelta: la otra encuentra el candado tomado.
-- lock_until usa la hora de la base (usingDbTime) para no depender del
-- reloj de cada servidor.
-- ---------------------------------------------------------------------
CREATE TABLE shedlock (
    name        VARCHAR(64)  NOT NULL COMMENT 'Nombre de la tarea programada',
    lock_until  TIMESTAMP(3) NOT NULL COMMENT 'Hasta cuándo está tomado el candado',
    locked_at   TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    locked_by   VARCHAR(255) NOT NULL COMMENT 'Instancia que lo tomó (host)',
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
