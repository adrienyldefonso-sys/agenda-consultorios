package pe.agendaconsultorios.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "el correo es obligatorio")
        @Email(message = "el correo no es válido")
        @Schema(example = "recepcion@consultoriodemo.pe")
        String email,

        @NotBlank(message = "la contraseña es obligatoria")
        @Size(max = 72, message = "la contraseña no puede superar 72 caracteres")
        @Schema(example = "Demo1234!")
        String password) {
}
