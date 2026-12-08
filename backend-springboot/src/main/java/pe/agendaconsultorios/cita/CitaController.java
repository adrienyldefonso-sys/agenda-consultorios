package pe.agendaconsultorios.cita;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.Set;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import pe.agendaconsultorios.cita.dto.CitaActualizarRequest;
import pe.agendaconsultorios.cita.dto.CitaCancelarRequest;
import pe.agendaconsultorios.cita.dto.CitaConfirmarRequest;
import pe.agendaconsultorios.cita.dto.CitaCrearRequest;
import pe.agendaconsultorios.cita.dto.CitaFiltro;
import pe.agendaconsultorios.cita.dto.CitaReprogramarRequest;
import pe.agendaconsultorios.cita.dto.CitaResponse;
import pe.agendaconsultorios.comun.web.PaginaResponse;

@Tag(name = "Citas", description = "Agenda con estados HL7 FHIR, control de cruces y disponibilidad")
@RestController
@RequestMapping("/api/v1/citas")
public class CitaController {

    private final CitaService service;

    public CitaController(CitaService service) {
        this.service = service;
    }

    @Operation(summary = "Lista citas con filtros",
            description = "Sin 'estado' se ocultan las marcadas como REGISTRO_ERRONEO. Rango máximo: 93 días. "
                    + "Un DOCTOR solo ve su propia agenda.")
    @GetMapping
    public PaginaResponse<CitaResponse> listar(
            @Parameter(description = "Desde (inclusive), hora de Lima", example = "2027-01-11T00:00:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @Parameter(description = "Hasta (exclusivo), hora de Lima", example = "2027-01-18T00:00:00")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long pacienteId,
            @Parameter(description = "Uno o varios estados") @RequestParam(required = false) Set<EstadoCita> estado,
            @ParameterObject @PageableDefault(size = 50, sort = "inicio", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return service.listar(new CitaFiltro(desde, hasta, doctorId, pacienteId, estado), pageable);
    }

    @Operation(summary = "Obtiene una cita")
    @GetMapping("/{id}")
    public CitaResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @Operation(summary = "Agenda una cita",
            description = "Rechaza cruces con otras citas del doctor (409). Fuera de horario, en feriado o "
                    + "en un bloqueo responde 422, salvo que se envíe forzarFueraDeHorario = true.")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping
    public ResponseEntity<CitaResponse> crear(@Valid @RequestBody CitaCrearRequest request) {
        return creada(service.crear(request));
    }

    @Operation(summary = "Edita una cita pendiente o confirmada", description = "Requiere la versión leída.")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PutMapping("/{id}")
    public CitaResponse actualizar(@PathVariable Long id, @Valid @RequestBody CitaActualizarRequest request) {
        return service.actualizar(id, request);
    }

    @Operation(summary = "Reprograma una cita",
            description = "Cancela la cita y crea una nueva enlazada con citaAnteriorId (FHIR previousAppointment).")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping("/{id}/reprogramar")
    public ResponseEntity<CitaResponse> reprogramar(@PathVariable Long id,
            @Valid @RequestBody CitaReprogramarRequest request) {
        return creada(service.reprogramar(id, request));
    }

    @Operation(summary = "Confirma la cita (FHIR booked)")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping("/{id}/confirmar")
    public CitaResponse confirmar(@PathVariable Long id, @Valid @RequestBody CitaConfirmarRequest request) {
        return service.confirmar(id, request);
    }

    @Operation(summary = "Registra la llegada del paciente (FHIR arrived)")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping("/{id}/llegada")
    public CitaResponse registrarLlegada(@PathVariable Long id) {
        return service.registrarLlegada(id);
    }

    @Operation(summary = "Marca la cita como atendida (FHIR fulfilled)")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR')")
    @PostMapping("/{id}/atender")
    public CitaResponse atender(@PathVariable Long id) {
        return service.marcarAtendida(id);
    }

    @Operation(summary = "Cancela la cita (FHIR cancelled)")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping("/{id}/cancelar")
    public CitaResponse cancelar(@PathVariable Long id, @Valid @RequestBody CitaCancelarRequest request) {
        return service.cancelar(id, request);
    }

    @Operation(summary = "Marca que el paciente no asistió (FHIR noshow)")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping("/{id}/no-asistio")
    public CitaResponse noAsistio(@PathVariable Long id) {
        return service.marcarNoAsistio(id);
    }

    @Operation(summary = "Anula una cita creada por error (FHIR entered-in-error)",
            description = "Reemplaza al borrado: la cita queda en la base pero no aparece en listas ni reportes.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/registro-erroneo")
    public CitaResponse registroErroneo(@PathVariable Long id) {
        return service.marcarRegistroErroneo(id);
    }

    private static ResponseEntity<CitaResponse> creada(CitaResponse cita) {
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/citas/{id}").buildAndExpand(cita.id()).toUri();
        return ResponseEntity.created(ubicacion).body(cita);
    }
}
