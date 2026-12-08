package pe.agendaconsultorios.paciente.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Sexo;
import pe.agendaconsultorios.paciente.TipoDocumento;

public record PacienteResponse(
        Long id,
        String nombres,
        String apellidos,
        String nombreCompleto,
        TipoDocumento tipoDocumento,
        String numeroDocumento,
        LocalDate fechaNacimiento,
        Sexo sexo,
        String telefono,
        String email,
        String telegramChatId,
        CanalNotificacion canalPreferido,
        boolean aceptaRecordatorios,
        String notas,
        Integer version,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn) {
}
