package pe.agendaconsultorios.disponibilidad;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BloqueoAgendaRepository extends JpaRepository<BloqueoAgenda, Long> {

    /** Bloqueos del doctor o de todo el consultorio que se cruzan con [inicio, fin). */
    @Query("""
            select b from BloqueoAgenda b
             where b.consultorioId = :consultorioId
               and (b.doctorId is null or b.doctorId = :doctorId)
               and b.inicio < :fin
               and :inicio < b.fin
             order by b.inicio
            """)
    List<BloqueoAgenda> buscarCruces(Long consultorioId, Long doctorId, LocalDateTime inicio, LocalDateTime fin);
}
