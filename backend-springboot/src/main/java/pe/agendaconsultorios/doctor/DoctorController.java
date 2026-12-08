package pe.agendaconsultorios.doctor;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.agendaconsultorios.comun.tenant.ConsultorioActual;

@Tag(name = "Doctores", description = "Profesionales del consultorio (solo lectura en esta versión)")
@RestController
@RequestMapping("/api/v1/doctores")
public class DoctorController {

    private final DoctorRepository doctores;
    private final ConsultorioActual consultorioActual;

    public DoctorController(DoctorRepository doctores, ConsultorioActual consultorioActual) {
        this.doctores = doctores;
        this.consultorioActual = consultorioActual;
    }

    @Operation(summary = "Lista los doctores activos del consultorio")
    @GetMapping
    @Transactional(readOnly = true)
    public List<DoctorResponse> listar() {
        return doctores.findByConsultorioIdAndActivoTrueAndEliminadoEnIsNullOrderByApellidosAscNombresAsc(
                        consultorioActual.id())
                .stream().map(DoctorResponse::de).toList();
    }
}
