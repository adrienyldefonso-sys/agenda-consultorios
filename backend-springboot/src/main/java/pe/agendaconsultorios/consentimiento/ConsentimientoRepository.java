package pe.agendaconsultorios.consentimiento;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentimientoRepository extends JpaRepository<Consentimiento, Long> {

    /** Historial completo, del más reciente al más antiguo (el id desempata registros del mismo segundo). */
    List<Consentimiento> findByPacienteIdOrderByRegistradoEnDescIdDesc(Long pacienteId);
}
