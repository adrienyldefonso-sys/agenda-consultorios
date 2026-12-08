package pe.agendaconsultorios.comun.tenant;

/**
 * Indica con qué consultorio (tenant) se está trabajando en la solicitud actual.
 *
 * <p>Todos los servicios filtran sus consultas con este id. Lo resuelve
 * {@link pe.agendaconsultorios.seguridad.SesionJwt} a partir del claim "consultorio" del JWT,
 * que fija el servidor al iniciar sesión: el cliente no puede elegir otro consultorio.
 */
public interface ConsultorioActual {

    Long id();
}
