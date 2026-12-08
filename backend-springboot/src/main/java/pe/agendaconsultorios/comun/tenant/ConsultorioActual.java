package pe.agendaconsultorios.comun.tenant;

/**
 * Indica con qué consultorio (tenant) se está trabajando en la solicitud actual.
 *
 * <p>Todos los servicios filtran sus consultas con este id. Hoy lo resuelve
 * {@link ConsultorioPorCabecera} a partir de la cabecera {@value #CABECERA}; en la rama
 * feature/backend-auth se reemplaza por una implementación que lo lee del JWT,
 * sin tocar ningún servicio.
 */
public interface ConsultorioActual {

    String CABECERA = "X-Consultorio-Id";

    Long id();
}
