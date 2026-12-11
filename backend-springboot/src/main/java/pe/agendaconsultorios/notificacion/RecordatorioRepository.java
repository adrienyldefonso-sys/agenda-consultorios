package pe.agendaconsultorios.notificacion;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import pe.agendaconsultorios.paciente.CanalNotificacion;

public interface RecordatorioRepository extends JpaRepository<Recordatorio, Long> {

    /**
     * Recordatorios listos para enviarse: pendientes cuya hora llegó, o fallidos cuyo
     * reintento ya toca. Usa los índices (estado, fecha_programada) y (estado, proximo_intento_en).
     */
    @Query("""
            select r.id from Recordatorio r
             where (r.estado = pe.agendaconsultorios.notificacion.EstadoRecordatorio.PENDIENTE
                    and r.fechaProgramada <= :ahora)
                or (r.estado = pe.agendaconsultorios.notificacion.EstadoRecordatorio.FALLIDO
                    and r.proximoIntentoEn <= :ahora)
             order by r.fechaProgramada
            """)
    List<Long> idsPorEnviar(LocalDateTime ahora);

    @EntityGraph(attributePaths = {"cita", "cita.paciente", "cita.doctor"})
    Optional<Recordatorio> findWithCitaById(Long id);

    @EntityGraph(attributePaths = {"cita", "cita.paciente"})
    Optional<Recordatorio> findByIdMensajeExterno(String idMensajeExterno);

    boolean existsByCitaIdAndTipoAndCanal(Long citaId, TipoRecordatorio tipo, CanalNotificacion canal);

    List<Recordatorio> findByCitaIdOrderByCreadoEnAscIdAsc(Long citaId);
}
