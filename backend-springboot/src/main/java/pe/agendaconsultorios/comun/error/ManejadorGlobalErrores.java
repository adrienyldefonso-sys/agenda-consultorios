package pe.agendaconsultorios.comun.error;

import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Convierte todas las excepciones en respuestas Problem Details (RFC 9457) en español.
 *
 * <p>Además de los campos estándar (type, title, status, detail, instance) cada respuesta
 * incluye "codigo" (estable, para el frontend) y "timestamp".
 */
@RestControllerAdvice
public class ManejadorGlobalErrores extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorGlobalErrores.class);

    private final Clock reloj;

    public ManejadorGlobalErrores(Clock reloj) {
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------
    // Errores propios
    // ------------------------------------------------------------------

    @ExceptionHandler(ReglaNegocioException.class)
    public ProblemDetail reglaNegocio(ReglaNegocioException ex, WebRequest request) {
        ProblemDetail problema = crear(ex.getEstado(), tituloPara(ex.getEstado()), ex.getMessage(), ex.getCodigo(), request);
        ex.getPropiedades().forEach(problema::setProperty);
        return problema;
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail noEncontrado(RecursoNoEncontradoException ex, WebRequest request) {
        return crear(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage(),
                CodigosError.RECURSO_NO_ENCONTRADO, request);
    }

    /** Ordenamiento por un campo que no existe, por ejemplo ?sort=foo. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail ordenInvalido(PropertyReferenceException ex, WebRequest request) {
        return crear(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                "No se puede ordenar por '%s'.".formatted(ex.getPropertyName()),
                CodigosError.SOLICITUD_MAL_FORMADA, request);
    }

    /**
     * 403 que lanza @PreAuthorize dentro del controlador. Sin este manejador caería en el
     * de Exception y respondería 500.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail accesoDenegado(AccessDeniedException ex, WebRequest request) {
        return crear(HttpStatus.FORBIDDEN, "Acceso denegado", "Tu rol no tiene permiso para esta operación.",
                CodigosError.ACCESO_DENEGADO, request);
    }

    // ------------------------------------------------------------------
    // Base de datos
    // ------------------------------------------------------------------

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail conflictoVersion(OptimisticLockingFailureException ex, WebRequest request) {
        return crear(HttpStatus.CONFLICT, "Conflicto de edición",
                "Otro usuario modificó este registro mientras lo editabas. Vuelve a cargarlo e intenta de nuevo.",
                CodigosError.CONFLICTO_DE_VERSION, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integridad(DataIntegrityViolationException ex, WebRequest request) {
        if (ErroresSql.violaRestriccion(ex, "uk_pacientes_documento")) {
            return crear(HttpStatus.CONFLICT, "Conflicto",
                    "Ya existe un paciente con ese documento en el consultorio.",
                    CodigosError.PACIENTE_DUPLICADO, request);
        }
        log.warn("Violación de integridad no prevista: {}", ex.getMostSpecificCause().getMessage());
        return crear(HttpStatus.CONFLICT, "Conflicto",
                "La operación no respeta una regla de la base de datos.",
                CodigosError.CONFLICTO_DE_DATOS, request);
    }

    /**
     * Captura, entre otros, el SIGNAL del trigger anticruce: es la última barrera cuando
     * dos personas reservan el mismo horario exactamente al mismo tiempo.
     */
    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail accesoDatos(DataAccessException ex, WebRequest request) {
        if (ErroresSql.esCitaCruzada(ex)) {
            return crear(HttpStatus.CONFLICT, "Conflicto",
                    "El doctor ya tiene una cita en ese horario.",
                    CodigosError.CITA_CRUZADA, request);
        }
        return errorInterno(ex, request);
    }

    // ------------------------------------------------------------------
    // Errores de la solicitud (sobrescriben los de Spring para traducirlos)
    // ------------------------------------------------------------------

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, Object>> errores = new java.util.ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> errores.add(errorDeCampo(error)));
        ex.getBindingResult().getGlobalErrors().forEach(error ->
                errores.add(Map.of("campo", error.getObjectName(), "mensaje", mensaje(error))));
        return validacion(errores, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, Object>> errores = new java.util.ArrayList<>();
        ex.getParameterValidationResults().forEach(resultado -> resultado.getResolvableErrors().forEach(error ->
                errores.add(Map.of(
                        "campo", resultado.getMethodParameter().getParameterName() != null
                                ? resultado.getMethodParameter().getParameterName() : "parametro",
                        "mensaje", mensaje(error)))));
        return validacion(errores, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = crear(HttpStatus.BAD_REQUEST, "Solicitud mal formada",
                "El cuerpo de la solicitud no es un JSON válido o tiene un valor con formato incorrecto "
                        + "(revisa fechas ISO-8601 y valores de listas cerradas).",
                CodigosError.SOLICITUD_MAL_FORMADA, request);
        return ResponseEntity.badRequest().body(problema);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String nombre = ex.getPropertyName() != null ? ex.getPropertyName() : "parámetro";
        ProblemDetail problema = crear(HttpStatus.BAD_REQUEST, "Solicitud mal formada",
                "El valor '%s' no es válido para '%s'.".formatted(ex.getValue(), nombre),
                CodigosError.SOLICITUD_MAL_FORMADA, request);
        return ResponseEntity.badRequest().body(problema);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        // Completa los ProblemDetail que arma Spring (404 de ruta, 405, 415...) con codigo y timestamp
        if (body instanceof ProblemDetail problema && problema.getProperties() == null) {
            problema.setProperty("codigo", HttpStatus.valueOf(statusCode.value()).name());
            problema.setProperty("timestamp", OffsetDateTime.now(reloj));
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    // ------------------------------------------------------------------
    // Cualquier otro error
    // ------------------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ProblemDetail inesperado(Exception ex, WebRequest request) {
        return errorInterno(ex, request);
    }

    // ------------------------------------------------------------------

    private ProblemDetail errorInterno(Exception ex, WebRequest request) {
        log.error("Error no controlado en {}", ruta(request), ex);
        return crear(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error inesperado. Si el problema continúa, contacta al soporte.",
                CodigosError.ERROR_INTERNO, request);
    }

    private ResponseEntity<Object> validacion(List<Map<String, Object>> errores, WebRequest request) {
        ProblemDetail problema = crear(HttpStatus.BAD_REQUEST, "Datos inválidos",
                errores.size() == 1 ? "La solicitud tiene 1 dato inválido."
                        : "La solicitud tiene %d datos inválidos.".formatted(errores.size()),
                CodigosError.VALIDACION, request);
        problema.setProperty("errores", errores);
        return ResponseEntity.badRequest().body(problema);
    }

    private ProblemDetail crear(HttpStatusCode estado, String titulo, String detalle, String codigo,
            WebRequest request) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        String ruta = ruta(request);
        if (ruta != null) {
            problema.setInstance(URI.create(ruta));
        }
        problema.setProperty("codigo", codigo);
        problema.setProperty("timestamp", OffsetDateTime.now(reloj));
        return problema;
    }

    private static Map<String, Object> errorDeCampo(FieldError error) {
        return Map.of("campo", error.getField(), "mensaje", mensaje(error));
    }

    private static String mensaje(MessageSourceResolvable error) {
        return error.getDefaultMessage() != null ? error.getDefaultMessage() : "Valor inválido";
    }

    private static String tituloPara(HttpStatus estado) {
        return switch (estado) {
            case BAD_REQUEST -> "Solicitud inválida";
            case CONFLICT -> "Conflicto";
            case UNPROCESSABLE_CONTENT -> "Regla de negocio no cumplida";
            case NOT_FOUND -> "Recurso no encontrado";
            case UNAUTHORIZED -> "No autenticado";
            case FORBIDDEN -> "Acceso denegado";
            case LOCKED -> "Cuenta bloqueada";
            default -> estado.getReasonPhrase();
        };
    }

    private static String ruta(WebRequest request) {
        return request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : null;
    }
}
