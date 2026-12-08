package pe.agendaconsultorios.cita.dto;

import java.time.LocalDateTime;

import pe.agendaconsultorios.cita.CanceladaPor;
import pe.agendaconsultorios.cita.EstadoCita;
import pe.agendaconsultorios.cita.MedioConfirmacion;
import pe.agendaconsultorios.cita.OrigenCita;

public record CitaResponse(
        Long id,
        PacienteResumen paciente,
        DoctorResumen doctor,
        ServicioResumen servicio,
        LocalDateTime inicio,
        LocalDateTime fin,
        String motivo,
        OrigenCita origen,
        EstadoCita estado,
        String estadoFhir,
        LocalDateTime confirmadaEn,
        MedioConfirmacion confirmadaVia,
        LocalDateTime llegadaEn,
        LocalDateTime canceladaEn,
        CanceladaPor canceladaPorTipo,
        String motivoCancelacion,
        String notas,
        Long citaAnteriorId,
        Integer version,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn) {

    public record PacienteResumen(Long id, String nombreCompleto, String telefono) {
    }

    public record DoctorResumen(Long id, String nombreCompleto, String especialidad) {
    }

    public record ServicioResumen(Long id, String nombre, String color) {
    }
}
