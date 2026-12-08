package pe.agendaconsultorios.doctor;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    Optional<Doctor> findByIdAndConsultorioIdAndEliminadoEnIsNull(Long id, Long consultorioId);

    List<Doctor> findByConsultorioIdAndActivoTrueAndEliminadoEnIsNullOrderByApellidosAscNombresAsc(Long consultorioId);
}
