package pe.agendaconsultorios.notificacion.dto;

import java.time.LocalDateTime;

import pe.agendaconsultorios.notificacion.EstadoRecordatorio;
import pe.agendaconsultorios.notificacion.Recordatorio;
import pe.agendaconsultorios.notificacion.RespuestaPaciente;
import pe.agendaconsultorios.notificacion.TipoRecordatorio;
import pe.agendaconsultorios.paciente.CanalNotificacion;

/** Seguimiento de un recordatorio para la recepción (no incluye el destino completo). */
public record RecordatorioResponse(
        Long id,
        TipoRecordatorio tipo,
        CanalNotificacion canal,
        EstadoRecordatorio estado,
        int intentos,
        LocalDateTime fechaProgramada,
        LocalDateTime fechaEnvio,
        LocalDateTime entregadoEn,
        LocalDateTime leidoEn,
        RespuestaPaciente respuesta,
        LocalDateTime respondidoEn,
        LocalDateTime proximoIntentoEn,
        String ultimoError) {

    public static RecordatorioResponse de(Recordatorio r) {
        return new RecordatorioResponse(r.getId(), r.getTipo(), r.getCanal(), r.getEstado(), r.getIntentos(),
                r.getFechaProgramada(), r.getFechaEnvio(), r.getEntregadoEn(), r.getLeidoEn(), r.getRespuesta(),
                r.getRespondidoEn(), r.getProximoIntentoEn(), r.getUltimoError());
    }
}
