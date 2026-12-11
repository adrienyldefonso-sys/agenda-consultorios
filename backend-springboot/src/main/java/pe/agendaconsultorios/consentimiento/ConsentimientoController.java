package pe.agendaconsultorios.consentimiento;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import pe.agendaconsultorios.consentimiento.dto.ConsentimientoRequest;
import pe.agendaconsultorios.consentimiento.dto.ConsentimientosPacienteResponse;

@Tag(name = "Consentimientos", description = "Consentimientos del paciente con evidencia (Ley 29733)")
@RestController
@RequestMapping("/api/v1/pacientes/{pacienteId}/consentimientos")
@PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
public class ConsentimientoController {

    private final ConsentimientoService service;

    public ConsentimientoController(ConsentimientoService service) {
        this.service = service;
    }

    @Operation(summary = "Estado vigente e historial de consentimientos del paciente")
    @GetMapping
    public ConsentimientosPacienteResponse consultar(@PathVariable Long pacienteId) {
        return service.consultar(pacienteId);
    }

    @Operation(summary = "Otorga o revoca un consentimiento",
            description = "Cada registro es una fila nueva (no se edita ni se borra). Revocar siempre se permite.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsentimientosPacienteResponse registrar(@PathVariable Long pacienteId,
            @Valid @RequestBody ConsentimientoRequest request, HttpServletRequest http) {
        return service.registrar(pacienteId, request, http.getRemoteAddr());
    }
}
