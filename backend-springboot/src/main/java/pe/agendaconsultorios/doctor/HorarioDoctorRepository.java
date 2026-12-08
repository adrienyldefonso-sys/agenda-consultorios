package pe.agendaconsultorios.doctor;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HorarioDoctorRepository extends JpaRepository<HorarioDoctor, Long> {

    /** Bloques del doctor para ese día de la semana, vigentes en la fecha indicada. */
    @Query("""
            select h from HorarioDoctor h
             where h.doctorId = :doctorId
               and h.diaSemana = :diaSemana
               and h.vigenteDesde <= :fecha
               and (h.vigenteHasta is null or h.vigenteHasta >= :fecha)
             order by h.horaInicio
            """)
    List<HorarioDoctor> buscarVigentes(Long doctorId, Short diaSemana, LocalDate fecha);
}
