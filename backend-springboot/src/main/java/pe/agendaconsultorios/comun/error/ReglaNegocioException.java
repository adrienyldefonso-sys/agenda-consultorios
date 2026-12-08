package pe.agendaconsultorios.comun.error;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * Error de negocio con un código estable que el frontend puede interpretar
 * (por ejemplo CITA_CRUZADA o PACIENTE_DUPLICADO) y el estado HTTP que le corresponde.
 */
public class ReglaNegocioException extends RuntimeException {

    private final HttpStatus estado;
    private final String codigo;
    private final Map<String, Object> propiedades;

    public ReglaNegocioException(HttpStatus estado, String codigo, String mensaje) {
        this(estado, codigo, mensaje, Map.of());
    }

    public ReglaNegocioException(HttpStatus estado, String codigo, String mensaje, Map<String, Object> propiedades) {
        super(mensaje);
        this.estado = estado;
        this.codigo = codigo;
        this.propiedades = Collections.unmodifiableMap(new LinkedHashMap<>(propiedades));
    }

    public static ReglaNegocioException conflicto(String codigo, String mensaje) {
        return new ReglaNegocioException(HttpStatus.CONFLICT, codigo, mensaje);
    }

    public static ReglaNegocioException noProcesable(String codigo, String mensaje) {
        return new ReglaNegocioException(HttpStatus.UNPROCESSABLE_CONTENT, codigo, mensaje);
    }

    public static ReglaNegocioException solicitudInvalida(String codigo, String mensaje) {
        return new ReglaNegocioException(HttpStatus.BAD_REQUEST, codigo, mensaje);
    }

    public HttpStatus getEstado() {
        return estado;
    }

    public String getCodigo() {
        return codigo;
    }

    public Map<String, Object> getPropiedades() {
        return propiedades;
    }
}
