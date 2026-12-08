package pe.agendaconsultorios.disponibilidad;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FeriadoRepository extends JpaRepository<Feriado, Long> {

    /** Feriados nacionales y propios del consultorio en una fecha. */
    @Query("""
            select f from Feriado f
             where f.fecha = :fecha
               and (f.consultorioId is null or f.consultorioId = :consultorioId)
            """)
    List<Feriado> buscarAplicables(Long consultorioId, LocalDate fecha);
}
