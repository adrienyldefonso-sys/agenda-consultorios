package pe.agendaconsultorios.servicio;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.agendaconsultorios.comun.tenant.ConsultorioActual;

@Tag(name = "Servicios", description = "Catálogo de servicios del consultorio (solo lectura en esta versión)")
@RestController
@RequestMapping("/api/v1/servicios")
public class ServicioController {

    private final ServicioRepository servicios;
    private final ConsultorioActual consultorioActual;

    public ServicioController(ServicioRepository servicios, ConsultorioActual consultorioActual) {
        this.servicios = servicios;
        this.consultorioActual = consultorioActual;
    }

    @Operation(summary = "Lista los servicios activos del consultorio")
    @GetMapping
    @Transactional(readOnly = true)
    public List<ServicioResponse> listar() {
        return servicios.findByConsultorioIdAndActivoTrueOrderByNombreAsc(consultorioActual.id())
                .stream().map(ServicioResponse::de).toList();
    }
}
