package pe.agendaconsultorios.paciente.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import pe.agendaconsultorios.comun.validacion.DocumentoIdentidad;
import pe.agendaconsultorios.comun.validacion.DocumentoValido;
import pe.agendaconsultorios.comun.validacion.TelefonoPeruano;
import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Sexo;
import pe.agendaconsultorios.paciente.TipoDocumento;

/**
 * Datos para registrar o actualizar un paciente.
 * Al actualizar, {@code version} es obligatoria (bloqueo optimista).
 */
@DocumentoValido
public record PacienteRequest(
        @NotBlank(message = "los nombres son obligatorios")
        @Size(max = 100, message = "los nombres no pueden superar 100 caracteres")
        @Schema(example = "Carlos")
        String nombres,

        @NotBlank(message = "los apellidos son obligatorios")
        @Size(max = 100, message = "los apellidos no pueden superar 100 caracteres")
        @Schema(example = "Ramírez Torres")
        String apellidos,

        @NotNull(message = "el tipo de documento es obligatorio")
        @Schema(example = "DNI")
        TipoDocumento tipoDocumento,

        @NotBlank(message = "el número de documento es obligatorio")
        @Schema(example = "45678912")
        String numeroDocumento,

        @Past(message = "la fecha de nacimiento debe ser anterior a hoy")
        @Schema(example = "1988-04-15")
        LocalDate fechaNacimiento,

        Sexo sexo,

        @NotBlank(message = "el teléfono es obligatorio")
        @TelefonoPeruano
        @Schema(example = "987654321", description = "Celular peruano; se guarda como +519XXXXXXXX")
        String telefono,

        @Email(message = "el correo no es válido")
        @Size(max = 150, message = "el correo no puede superar 150 caracteres")
        @Schema(example = "carlos.ramirez@example.com")
        String email,

        @Size(max = 50, message = "el chat de Telegram no puede superar 50 caracteres")
        String telegramChatId,

        @Schema(description = "Por defecto WHATSAPP")
        CanalNotificacion canalPreferido,

        @Size(max = 2000, message = "las notas no pueden superar 2000 caracteres")
        String notas,

        @Schema(description = "Obligatoria al actualizar: la versión que se leyó", example = "0")
        Integer version) implements DocumentoIdentidad {
}
