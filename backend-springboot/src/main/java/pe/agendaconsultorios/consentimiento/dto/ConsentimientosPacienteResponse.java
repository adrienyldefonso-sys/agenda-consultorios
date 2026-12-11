package pe.agendaconsultorios.consentimiento.dto;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

import pe.agendaconsultorios.consentimiento.TipoConsentimiento;

public record ConsentimientosPacienteResponse(
        Long pacienteId,
        @Schema(description = "true si el paciente acepta recordatorios por al menos un canal")
        boolean aceptaRecordatorios,
        @Schema(description = "Estado vigente de cada tipo (el último registro); los no registrados son false")
        Map<TipoConsentimiento, Boolean> vigentes,
        List<ConsentimientoResponse> historial) {
}
