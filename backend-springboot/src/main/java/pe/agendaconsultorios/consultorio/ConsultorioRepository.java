package pe.agendaconsultorios.consultorio;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultorioRepository extends JpaRepository<Consultorio, Long> {

    boolean existsByIdAndActivoTrueAndEliminadoEnIsNull(Long id);
}
