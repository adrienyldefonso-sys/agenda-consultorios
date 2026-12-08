package pe.agendaconsultorios.auditoria;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import pe.agendaconsultorios.seguridad.UsuarioActual;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bitácora de auditoría (Ley 29733: trazabilidad de quién vio o cambió datos personales).
 *
 * <p>Se escribe con JDBC dentro de la misma transacción que el cambio: si el cambio se
 * revierte, su registro de auditoría también. La tabla es de solo inserción.
 */
@Service
public class AuditoriaService {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);
    private static final String INSERTAR = """
            INSERT INTO auditoria (consultorio_id, usuario_id, accion, entidad, entidad_id, cambios,
                                   ip_origen, user_agent, creado_en)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";

    private final JdbcTemplate jdbc;
    private final UsuarioActual usuarioActual;
    private final JsonMapper json;
    private final Clock reloj;

    public AuditoriaService(JdbcTemplate jdbc, UsuarioActual usuarioActual, JsonMapper json, Clock reloj) {
        this.jdbc = jdbc;
        this.usuarioActual = usuarioActual;
        this.json = json;
        this.reloj = reloj;
    }

    /** Registra una acción del usuario de la sesión actual. */
    public void registrar(Long consultorioId, AccionAuditoria accion, String entidad, Long entidadId) {
        registrar(consultorioId, usuarioActual.idUsuario().orElse(null), accion, entidad, entidadId, null);
    }

    /** Registra una acción con el detalle de los cambios: {"campo": {"antes": x, "despues": y}}. */
    public void registrar(Long consultorioId, AccionAuditoria accion, String entidad, Long entidadId,
            Map<String, ?> cambios) {
        registrar(consultorioId, usuarioActual.idUsuario().orElse(null), accion, entidad, entidadId, cambios);
    }

    /** Versión explícita, para el login (todavía no hay sesión). */
    public void registrar(Long consultorioId, Long usuarioId, AccionAuditoria accion, String entidad,
            Long entidadId, Map<String, ?> cambios) {
        HttpServletRequest request = solicitudActual();
        String ip = request != null ? request.getRemoteAddr() : null;
        String agente = request != null ? recortar(request.getHeader("User-Agent"), 255) : null;
        String detalle = cambios == null || cambios.isEmpty() ? null : json.writeValueAsString(cambios);
        jdbc.update(INSERTAR, consultorioId, usuarioId, accion.name(), entidad, entidadId, detalle, ip, agente,
                LocalDateTime.now(reloj));
        log.debug("Auditoría: {} {} {} por usuario {}", accion, entidad, entidadId, usuarioId);
    }

    private static HttpServletRequest solicitudActual() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos
                ? atributos.getRequest() : null;
    }

    static String recortar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
