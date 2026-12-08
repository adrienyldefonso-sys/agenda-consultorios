package pe.agendaconsultorios.cita.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import pe.agendaconsultorios.cita.CanceladaPor;

/**
 * Reprogramación al estilo FHIR: la cita original queda CANCELADA y se crea una nueva
 * que la referencia (cita_anterior_id).
 */
public record CitaReprogramarRequest(
        @NotNull(message = "la nueva fecha y hora de inicio es obligatoria")
        LocalDateTime inicio,

        @Schema(description = "Opcional; si falta se mantiene la duración original")
        LocalDateTime fin,

        @Schema(description = "Opcional; si falta se mantiene el mismo doctor")
        Long doctorId,

        @Schema(description = "Quién pidió el cambio; por defecto PACIENTE")
        CanceladaPor solicitadaPor,

        @Size(max = 255, message = "el motivo no puede superar 255 caracteres")
        String motivo,

        Boolean forzarFueraDeHorario) {

    /** Sobrecupo autorizado; si no se envía, false. */
    public boolean forzar() {
        return Boolean.TRUE.equals(forzarFueraDeHorario);
    }
}
