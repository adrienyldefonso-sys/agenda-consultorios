package pe.agendaconsultorios.paciente;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import pe.agendaconsultorios.comun.validacion.TelefonoPeru;
import pe.agendaconsultorios.paciente.dto.PacienteRequest;
import pe.agendaconsultorios.paciente.dto.PacienteResponse;

@Mapper(imports = TelefonoPeru.class)
public interface PacienteMapper {

    PacienteResponse aResponse(Paciente paciente);

    /**
     * Copia los datos editables del request a la entidad. Lo que controla el sistema
     * (id, consultorio, auditoría, versión, borrado, consentimiento) no se toca.
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.SET_TO_NULL)
    @Mapping(target = "telefono", expression = "java(TelefonoPeru.normalizar(request.telefono()))")
    @Mapping(target = "numeroDocumento", expression = "java(request.numeroDocumento().trim().toUpperCase())")
    @Mapping(target = "nombres", expression = "java(request.nombres().trim())")
    @Mapping(target = "apellidos", expression = "java(request.apellidos().trim())")
    @Mapping(target = "canalPreferido", defaultValue = "WHATSAPP")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "consultorioId", ignore = true)
    @Mapping(target = "aceptaRecordatorios", ignore = true)
    @Mapping(target = "activo", ignore = true)
    @Mapping(target = "eliminadoEn", ignore = true)
    @Mapping(target = "version", ignore = true)
    void copiar(PacienteRequest request, @MappingTarget Paciente paciente);
}
