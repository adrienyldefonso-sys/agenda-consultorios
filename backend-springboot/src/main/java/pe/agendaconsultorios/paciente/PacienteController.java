package pe.agendaconsultorios.paciente;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import pe.agendaconsultorios.comun.web.PaginaResponse;
import pe.agendaconsultorios.paciente.dto.PacienteRequest;
import pe.agendaconsultorios.paciente.dto.PacienteResponse;

@Tag(name = "Pacientes", description = "Registro de pacientes con borrado lógico y bloqueo optimista")
@RestController
@RequestMapping("/api/v1/pacientes")
@PreAuthorize("isAuthenticated()")
public class PacienteController {

    private final PacienteService service;

    public PacienteController(PacienteService service) {
        this.service = service;
    }

    @Operation(summary = "Busca pacientes por nombre, apellido, documento o teléfono")
    @GetMapping
    public PaginaResponse<PacienteResponse> buscar(
            @Parameter(description = "Texto a buscar; vacío lista todos") @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20, sort = {"apellidos", "nombres"}, direction = Sort.Direction.ASC)
            Pageable pageable) {
        return service.buscar(q, pageable);
    }

    @Operation(summary = "Obtiene un paciente")
    @GetMapping("/{id}")
    public PacienteResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @Operation(summary = "Registra un paciente",
            description = "Si el documento pertenece a un paciente eliminado, lo restaura con los datos enviados.")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PostMapping
    public ResponseEntity<PacienteResponse> crear(@Valid @RequestBody PacienteRequest request) {
        PacienteResponse creado = service.crear(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @Operation(summary = "Actualiza un paciente", description = "Requiere la versión leída (bloqueo optimista).")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
    @PutMapping("/{id}")
    public PacienteResponse actualizar(@PathVariable Long id, @Valid @RequestBody PacienteRequest request) {
        return service.actualizar(id, request);
    }

    @Operation(summary = "Elimina un paciente (borrado lógico)",
            description = "Solo ADMIN. Se conserva su historial. No se permite si tiene citas pendientes a futuro.")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
