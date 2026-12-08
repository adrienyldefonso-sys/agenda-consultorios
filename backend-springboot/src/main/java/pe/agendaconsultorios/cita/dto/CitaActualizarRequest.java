package pe.agendaconsultorios.cita.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Edición de una cita PENDIENTE o CONFIRMADA (corregir hora, doctor, servicio o datos).
 * Para que quede el historial de que el paciente pidió otro horario, usar "reprogramar".
 */
public record CitaActualizarRequest(
        @NotNull(message = "el doctor es obligatorio")
        Long doctorId,

        Long servicioId,

        @NotNull(message = "la fecha y hora de inicio es obligatoria")
        LocalDateTime inicio,

        LocalDateTime fin,

        @Size(max = 255, message = "el motivo no puede superar 255 caracteres")
        String motivo,

        @Size(max = 2000, message = "las notas no pueden superar 2000 caracteres")
        String notas,

        Boolean forzarFueraDeHorario,

        @NotNull(message = "la versión es obligatoria")
        @Schema(description = "La versión que se leyó (bloqueo optimista)", example = "0")
        Integer version) {

    /** Sobrecupo autorizado; si no se envía, false. */
    public boolean forzar() {
        return Boolean.TRUE.equals(forzarFueraDeHorario);
    }
}
