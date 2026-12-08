package pe.agendaconsultorios.comun.tenant;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.consultorio.ConsultorioRepository;

/**
 * Resuelve el consultorio desde la cabecera X-Consultorio-Id. Solución temporal
 * hasta tener autenticación: no es segura porque el cliente elige el consultorio.
 *
 * <p>El resultado se guarda como atributo de la solicitud para consultar la base una sola vez.
 */
@Component
public class ConsultorioPorCabecera implements ConsultorioActual {

    private static final String ATRIBUTO = ConsultorioPorCabecera.class.getName() + ".id";

    private final ConsultorioRepository consultorios;

    public ConsultorioPorCabecera(ConsultorioRepository consultorios) {
        this.consultorios = consultorios;
    }

    @Override
    public Long id() {
        HttpServletRequest request = solicitudActual();
        if (request.getAttribute(ATRIBUTO) instanceof Long id) {
            return id;
        }
        Long id = leerCabecera(request);
        if (!consultorios.existsByIdAndActivoTrueAndEliminadoEnIsNull(id)) {
            throw ReglaNegocioException.solicitudInvalida(CodigosError.CONSULTORIO_INVALIDO,
                    "El consultorio %d no existe o está inactivo.".formatted(id));
        }
        request.setAttribute(ATRIBUTO, id);
        return id;
    }

    private static Long leerCabecera(HttpServletRequest request) {
        String valor = request.getHeader(CABECERA);
        if (valor == null || valor.isBlank()) {
            throw ReglaNegocioException.solicitudInvalida(CodigosError.CONSULTORIO_REQUERIDO,
                    "Falta la cabecera %s con el id del consultorio.".formatted(CABECERA));
        }
        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            throw ReglaNegocioException.solicitudInvalida(CodigosError.CONSULTORIO_INVALIDO,
                    "La cabecera %s debe ser un número.".formatted(CABECERA));
        }
    }

    private static HttpServletRequest solicitudActual() {
        RequestAttributes atributos = RequestContextHolder.getRequestAttributes();
        if (atributos instanceof ServletRequestAttributes servlet) {
            return servlet.getRequest();
        }
        throw new IllegalStateException("No hay una solicitud HTTP activa para resolver el consultorio");
    }
}
