package pe.agendaconsultorios.paciente;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Todas las consultas reciben el consultorio (multi-tenant) y excluyen a los eliminados,
 * salvo {@link #findByConsultorioIdAndTipoDocumentoAndNumeroDocumento}, que se usa para restaurar.
 */
public interface PacienteRepository extends JpaRepository<Paciente, Long> {

    Optional<Paciente> findByIdAndConsultorioIdAndEliminadoEnIsNull(Long id, Long consultorioId);

    /** Incluye eliminados: el documento es único aunque el paciente esté dado de baja. */
    Optional<Paciente> findByConsultorioIdAndTipoDocumentoAndNumeroDocumento(Long consultorioId,
            TipoDocumento tipoDocumento, String numeroDocumento);

    /**
     * Búsqueda por nombre, apellido, documento o teléfono. Con texto vacío devuelve todos.
     */
    @Query("""
            select p from Paciente p
             where p.consultorioId = :consultorioId
               and p.eliminadoEn is null
               and (:texto is null
                    or lower(concat(p.nombres, ' ', p.apellidos)) like lower(concat('%', :texto, '%'))
                    or lower(concat(p.apellidos, ' ', p.nombres)) like lower(concat('%', :texto, '%'))
                    or p.numeroDocumento like concat(:texto, '%')
                    or p.telefono like concat('%', :texto, '%'))
            """)
    Page<Paciente> buscar(Long consultorioId, String texto, Pageable pageable);
}
