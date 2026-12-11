package pe.agendaconsultorios.notificacion;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import pe.agendaconsultorios.notificacion.dto.RecordatorioResponse;

@Tag(name = "Recordatorios", description = "Seguimiento de los recordatorios enviados por cita")
@RestController
@PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION')")
public class RecordatorioController {

    private final RecordatorioService service;

    public RecordatorioController(RecordatorioService service) {
        this.service = service;
    }

    @Operation(summary = "Recordatorios de una cita",
            description = "Canal, estado de entrega (enviado, entregado, leído), intentos y respuesta del paciente.")
    @GetMapping("/api/v1/citas/{citaId}/recordatorios")
    public List<RecordatorioResponse> deCita(@PathVariable Long citaId) {
        return service.deCita(citaId);
    }
}
