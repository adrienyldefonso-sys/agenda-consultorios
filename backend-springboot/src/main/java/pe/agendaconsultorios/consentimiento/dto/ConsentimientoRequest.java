package pe.agendaconsultorios.consentimiento.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import pe.agendaconsultorios.consentimiento.MedioConsentimiento;
import pe.agendaconsultorios.consentimiento.TipoConsentimiento;

public record ConsentimientoRequest(
        @NotNull TipoConsentimiento tipo,
        @Schema(description = "true para otorgar, false para revocar o rechazar")
        @NotNull Boolean otorgado,
        @NotNull MedioConsentimiento medio,
        @Schema(description = "Versión del texto informativo que vio el paciente", example = "2026-12")
        @NotBlank @Size(max = 20) String versionTexto,
        @Schema(description = "Prueba del consentimiento: ruta del documento firmado, wamid, etc. "
                + "Obligatoria al otorgar, salvo por formulario web (queda la IP).")
        @Size(max = 255) String evidencia) {
}
