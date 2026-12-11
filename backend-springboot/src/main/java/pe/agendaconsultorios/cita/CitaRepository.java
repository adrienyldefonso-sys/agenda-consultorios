package pe.agendaconsultorios.cita;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CitaRepository extends JpaRepository<Cita, Long>, JpaSpecificationExecutor<Cita> {

    @EntityGraph(attributePaths = {"doctor", "paciente", "servicio"})
    Optional<Cita> findByIdAndConsultorioId(Long id, Long consultorioId);

    /** Lista con doctor, paciente y servicio cargados en la misma consulta (evita N+1). */
    @Override
    @EntityGraph(attributePaths = {"doctor", "paciente", "servicio"})
    Page<Cita> findAll(Specification<Cita> especificacion, Pageable pageable);

    /**
     * ¿El doctor tiene otra cita activa que se cruza con [inicio, fin)?
     * Dos rangos [a,b) y [c,d) se cruzan si a &lt; d y c &lt; b. El trigger de la base
     * hace la misma comprobación con bloqueo, como última barrera ante reservas simultáneas.
     */
    @Query("""
            select count(c) > 0 from Cita c
             where c.doctor.id = :doctorId
               and c.estado in (pe.agendaconsultorios.cita.EstadoCita.PENDIENTE,
                                pe.agendaconsultorios.cita.EstadoCita.CONFIRMADA,
                                pe.agendaconsultorios.cita.EstadoCita.EN_ESPERA,
                                pe.agendaconsultorios.cita.EstadoCita.ATENDIDA)
               and c.inicio < :fin
               and :inicio < c.fin
               and (:excluirId is null or c.id <> :excluirId)
            """)
    boolean existeCruce(Long doctorId, LocalDateTime inicio, LocalDateTime fin, Long excluirId);

    @Query("""
            select count(c) from Cita c
             where c.paciente.id = :pacienteId
               and c.estado in (pe.agendaconsultorios.cita.EstadoCita.PENDIENTE,
                                pe.agendaconsultorios.cita.EstadoCita.CONFIRMADA)
               and c.inicio >= :desde
            """)
    long contarActivasDesde(Long pacienteId, LocalDateTime desde);

    /**
     * Citas activas que empiezan dentro de la ventana del recordatorio, de pacientes que
     * aceptan recordatorios y que todavía no tienen su recordatorio de 24 horas por ningún canal.
     */
    @Query("""
            select c from Cita c
              join fetch c.paciente p
              join fetch c.doctor
             where c.estado in (pe.agendaconsultorios.cita.EstadoCita.PENDIENTE,
                                pe.agendaconsultorios.cita.EstadoCita.CONFIRMADA)
               and c.inicio > :desde
               and c.inicio <= :hasta
               and p.aceptaRecordatorios = true
               and p.eliminadoEn is null
               and not exists (select 1 from pe.agendaconsultorios.notificacion.Recordatorio r
                                where r.cita = c
                                  and r.tipo = pe.agendaconsultorios.notificacion.TipoRecordatorio.RECORDATORIO_24H)
             order by c.inicio
            """)
    List<Cita> paraRecordar(LocalDateTime desde, LocalDateTime hasta);
}
