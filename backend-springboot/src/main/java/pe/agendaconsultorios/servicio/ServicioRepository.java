package pe.agendaconsultorios.servicio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {

    Optional<Servicio> findByIdAndConsultorioId(Long id, Long consultorioId);

    List<Servicio> findByConsultorioIdAndActivoTrueOrderByNombreAsc(Long consultorioId);
}
