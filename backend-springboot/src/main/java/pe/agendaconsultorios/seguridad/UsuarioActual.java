package pe.agendaconsultorios.seguridad;

import java.util.Optional;

/**
 * Datos del usuario que hace la solicitud, tomados del JWT.
 */
public interface UsuarioActual {

    /** Vacío si no hay sesión (por ejemplo, en el login o en una tarea programada). */
    Optional<Long> idUsuario();

    Rol rol();

    /** Doctor asociado al usuario, si su rol es DOCTOR y tiene ficha de doctor. */
    Optional<Long> doctorId();

    default boolean esDoctor() {
        return rol() == Rol.DOCTOR;
    }
}
