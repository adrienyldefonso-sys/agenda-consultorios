package pe.agendaconsultorios.cita.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import pe.agendaconsultorios.cita.CanceladaPor;

public record CitaCancelarRequest(
        @NotNull(message = "indica quién cancela la cita")
        CanceladaPor canceladaPor,

        @Size(max = 255, message = "el motivo no puede superar 255 caracteres")
        String motivo) {
}
