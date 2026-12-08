package pe.agendaconsultorios.cita.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import pe.agendaconsultorios.cita.OrigenCita;

public record CitaCrearRequest(
        @NotNull(message = "el paciente es obligatorio")
        @Schema(example = "1")
        Long pacienteId,

        @NotNull(message = "el doctor es obligatorio")
        @Schema(example = "1")
        Long doctorId,

        @Schema(example = "1", description = "Opcional; define la duración por defecto")
        Long servicioId,

        @NotNull(message = "la fecha y hora de inicio es obligatoria")
        @Schema(example = "2027-01-11T09:00:00", description = "Hora local de Lima")
        LocalDateTime inicio,

        @Schema(description = "Opcional; si falta se usa la duración del servicio o la del doctor")
        LocalDateTime fin,

        @Size(max = 255, message = "el motivo no puede superar 255 caracteres")
        @Schema(example = "Control de presión arterial")
        String motivo,

        @Schema(description = "Por defecto RECEPCION")
        OrigenCita origen,

        @Size(max = 2000, message = "las notas no pueden superar 2000 caracteres")
        String notas,

        @Schema(description = "true para registrar un sobrecupo fuera del horario, en feriado o en un bloqueo")
        Boolean forzarFueraDeHorario) {

    /** Sobrecupo autorizado; si no se envía, false. */
    public boolean forzar() {
        return Boolean.TRUE.equals(forzarFueraDeHorario);
    }
}
