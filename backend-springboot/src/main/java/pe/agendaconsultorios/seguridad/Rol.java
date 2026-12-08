package pe.agendaconsultorios.seguridad;

/** Roles del sistema (columna usuarios.rol). */
public enum Rol {
    /** Dueño o administrador del consultorio: todo lo permitido. */
    ADMIN,
    /** Profesional: ve su propia agenda y marca citas como atendidas. */
    DOCTOR,
    /** Recepción: registra pacientes y gestiona la agenda de todos los doctores. */
    RECEPCION;

    /** Nombre de la autoridad de Spring Security (ROLE_ADMIN...). */
    public String autoridad() {
        return "ROLE_" + name();
    }
}
