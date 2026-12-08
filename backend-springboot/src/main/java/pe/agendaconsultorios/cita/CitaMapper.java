package pe.agendaconsultorios.cita;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import pe.agendaconsultorios.cita.dto.CitaResponse;
import pe.agendaconsultorios.doctor.Doctor;
import pe.agendaconsultorios.paciente.Paciente;
import pe.agendaconsultorios.servicio.Servicio;

@Mapper
public interface CitaMapper {

    @Mapping(target = "estadoFhir", expression = "java(cita.getEstado().codigoFhir())")
    CitaResponse aResponse(Cita cita);

    CitaResponse.PacienteResumen aResumen(Paciente paciente);

    CitaResponse.DoctorResumen aResumen(Doctor doctor);

    CitaResponse.ServicioResumen aResumen(Servicio servicio);
}
