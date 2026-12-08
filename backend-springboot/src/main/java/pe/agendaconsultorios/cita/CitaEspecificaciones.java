package pe.agendaconsultorios.cita;

import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.data.jpa.domain.Specification;

/**
 * Filtros combinables para listar citas. Si un filtro no se envía, el método devuelve
 * {@code Specification.unrestricted()} para poder combinarlos sin revisar nulos.
 */
final class CitaEspecificaciones {

    private CitaEspecificaciones() {
    }

    static Specification<Cita> delConsultorio(Long consultorioId) {
        return (raiz, consulta, cb) -> cb.equal(raiz.get("consultorioId"), consultorioId);
    }

    static Specification<Cita> desde(LocalDateTime desde) {
        return desde == null ? Specification.unrestricted() : (raiz, consulta, cb) -> cb.greaterThanOrEqualTo(raiz.get("inicio"), desde);
    }

    static Specification<Cita> hasta(LocalDateTime hasta) {
        return hasta == null ? Specification.unrestricted() : (raiz, consulta, cb) -> cb.lessThan(raiz.get("inicio"), hasta);
    }

    static Specification<Cita> delDoctor(Long doctorId) {
        return doctorId == null ? Specification.unrestricted() : (raiz, consulta, cb) -> cb.equal(raiz.get("doctor").get("id"), doctorId);
    }

    static Specification<Cita> delPaciente(Long pacienteId) {
        return pacienteId == null ? Specification.unrestricted() : (raiz, consulta, cb) -> cb.equal(raiz.get("paciente").get("id"), pacienteId);
    }

    /** Sin estados explícitos se ocultan los REGISTRO_ERRONEO (no cuentan como citas reales). */
    static Specification<Cita> conEstados(Set<EstadoCita> estados) {
        if (estados == null || estados.isEmpty()) {
            return (raiz, consulta, cb) -> cb.notEqual(raiz.get("estado"), EstadoCita.REGISTRO_ERRONEO);
        }
        return (raiz, consulta, cb) -> raiz.get("estado").in(estados);
    }
}
