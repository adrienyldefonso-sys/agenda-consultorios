package pe.agendaconsultorios.cita.dto;

import java.time.LocalDateTime;
import java.util.Set;

import pe.agendaconsultorios.cita.EstadoCita;

/** Filtros de la lista de citas; todos opcionales. */
public record CitaFiltro(
        LocalDateTime desde,
        LocalDateTime hasta,
        Long doctorId,
        Long pacienteId,
        Set<EstadoCita> estados) {
}
