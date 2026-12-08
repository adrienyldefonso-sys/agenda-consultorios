package pe.agendaconsultorios.seguridad;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import pe.agendaconsultorios.comun.error.CodigosError;
import tools.jackson.databind.json.JsonMapper;

/**
 * Respuestas 401 y 403 de los filtros de seguridad con el mismo formato ProblemDetail
 * que el resto de la API (los filtros actúan antes de llegar al @RestControllerAdvice).
 */
@Component
public class RespuestasSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper json;
    private final Clock reloj;

    public RespuestasSeguridad(JsonMapper json, Clock reloj) {
        this.json = json;
        this.reloj = reloj;
    }

    /** 401: falta el token, está vencido o su firma no es válida. */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException excepcion) throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        escribir(request, response, HttpStatus.UNAUTHORIZED, "No autenticado",
                "Inicia sesión y envía el token en la cabecera Authorization: Bearer <token>.",
                CodigosError.NO_AUTENTICADO);
    }

    /** 403: el usuario está autenticado pero su rol no permite la operación. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException excepcion) throws IOException {
        escribir(request, response, HttpStatus.FORBIDDEN, "Acceso denegado",
                "Tu rol no tiene permiso para esta operación.", CodigosError.ACCESO_DENEGADO);
    }

    private void escribir(HttpServletRequest request, HttpServletResponse response, HttpStatus estado,
            String titulo, String detalle, String codigo) throws IOException {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setInstance(URI.create(request.getRequestURI()));
        problema.setProperty("codigo", codigo);
        problema.setProperty("timestamp", OffsetDateTime.now(reloj));
        response.setStatus(estado.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(), problema);
    }
}
