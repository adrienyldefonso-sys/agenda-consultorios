package pe.agendaconsultorios.seguridad.dto;

import jakarta.validation.constraints.NotBlank;

public record RefrescoRequest(
        @NotBlank(message = "el token de refresco es obligatorio")
        String tokenRefresco) {
}
