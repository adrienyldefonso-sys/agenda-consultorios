package pe.agendaconsultorios.comun.error;

/**
 * Códigos de error estables que viajan en la propiedad "codigo" del ProblemDetail.
 */
public final class CodigosError {

    public static final String VALIDACION = "VALIDACION";
    public static final String SOLICITUD_MAL_FORMADA = "SOLICITUD_MAL_FORMADA";
    public static final String RECURSO_NO_ENCONTRADO = "RECURSO_NO_ENCONTRADO";
    public static final String CONFLICTO_DE_VERSION = "CONFLICTO_DE_VERSION";
    public static final String CONFLICTO_DE_DATOS = "CONFLICTO_DE_DATOS";
    public static final String PACIENTE_DUPLICADO = "PACIENTE_DUPLICADO";
    public static final String PACIENTE_CON_CITAS_FUTURAS = "PACIENTE_CON_CITAS_FUTURAS";
    public static final String CITA_CRUZADA = "CITA_CRUZADA";
    public static final String CITA_NO_EDITABLE = "CITA_NO_EDITABLE";
    public static final String TRANSICION_INVALIDA = "TRANSICION_INVALIDA";
    public static final String FECHA_EN_PASADO = "FECHA_EN_PASADO";
    public static final String RANGO_INVALIDO = "RANGO_INVALIDO";
    public static final String FUERA_DE_DISPONIBILIDAD = "FUERA_DE_DISPONIBILIDAD";
    public static final String DOCTOR_INACTIVO = "DOCTOR_INACTIVO";
    public static final String SERVICIO_INACTIVO = "SERVICIO_INACTIVO";
    public static final String NO_AUTENTICADO = "NO_AUTENTICADO";
    public static final String ACCESO_DENEGADO = "ACCESO_DENEGADO";
    public static final String EVIDENCIA_REQUERIDA = "EVIDENCIA_REQUERIDA";
    public static final String CANAL_SIN_DATOS = "CANAL_SIN_DATOS";
    public static final String FIRMA_INVALIDA = "FIRMA_INVALIDA";
    public static final String ERROR_INTERNO = "ERROR_INTERNO";

    private CodigosError() {
    }
}
