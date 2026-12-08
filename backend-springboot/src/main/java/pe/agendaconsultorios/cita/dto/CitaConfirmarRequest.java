package pe.agendaconsultorios.cita.dto;

import jakarta.validation.constraints.NotNull;

import pe.agendaconsultorios.cita.MedioConfirmacion;

public record CitaConfirmarRequest(
        @NotNull(message = "indica por qué medio confirmó el paciente")
        MedioConfirmacion via) {
}
