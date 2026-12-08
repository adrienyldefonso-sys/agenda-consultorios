package pe.agendaconsultorios.seguridad;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import pe.agendaconsultorios.auditoria.AccionAuditoria;
import pe.agendaconsultorios.auditoria.AuditoriaService;
import pe.agendaconsultorios.doctor.Doctor;
import pe.agendaconsultorios.doctor.DoctorRepository;
import pe.agendaconsultorios.seguridad.dto.LoginRequest;
import pe.agendaconsultorios.seguridad.dto.TokensResponse;
import pe.agendaconsultorios.seguridad.dto.UsuarioResponse;

/**
 * Inicio de sesión, refresco rotativo de tokens y cierre de sesión.
 *
 * <p>Refresco rotativo: cada token de refresco sirve una sola vez. Si alguien presenta uno
 * ya usado, es señal de que fue robado (lo usó el atacante o el dueño legítimo, uno de los
 * dos), así que se cierran todas las sesiones del usuario (OAuth 2.0 Security BCP, RFC 9700).
 */
@Service
public class AuthService {

    /** Hash BCrypt de relleno: se compara aunque el correo no exista, para no revelarlo por el tiempo de respuesta. */
    private static final String HASH_FALSO = "$2a$10$ommhuZ5rO0Gb/yt1c4Iu2.25Eh.jr33z2oazppLlqUupeM6VQ50me";

    private final UsuarioRepository usuarios;
    private final TokenRefrescoRepository tokens;
    private final DoctorRepository doctores;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoria;
    private final PropiedadesSeguridad propiedades;
    private final Clock reloj;

    public AuthService(UsuarioRepository usuarios, TokenRefrescoRepository tokens, DoctorRepository doctores,
            TokenService tokenService, PasswordEncoder passwordEncoder, AuditoriaService auditoria,
            PropiedadesSeguridad propiedades, Clock reloj) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.doctores = doctores;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.auditoria = auditoria;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Transactional(noRollbackFor = AutenticacionException.class)
    public TokensResponse iniciarSesion(LoginRequest request) {
        LocalDateTime ahora = ahora();
        Optional<Usuario> encontrado = usuarios.findByEmailIgnoreCase(request.email().trim());

        if (encontrado.isEmpty()) {
            passwordEncoder.matches(request.password(), HASH_FALSO);
            auditoria.registrar(null, null, AccionAuditoria.SESION_FALLIDA, "usuarios", null, null);
            throw AutenticacionException.credencialesInvalidas();
        }
        Usuario usuario = encontrado.get();

        if (usuario.estaBloqueado(ahora)) {
            auditoria.registrar(usuario.getConsultorioId(), usuario.getId(), AccionAuditoria.SESION_FALLIDA,
                    "usuarios", usuario.getId(), Map.of("motivo", Map.of("despues", "CUENTA_BLOQUEADA")));
            throw new AutenticacionException(HttpStatus.LOCKED, "CUENTA_BLOQUEADA",
                    "La cuenta está bloqueada por intentos fallidos. Intenta de nuevo en unos minutos.");
        }

        if (!passwordEncoder.matches(request.password(), usuario.getPasswordHash()) || !usuario.puedeIniciarSesion()) {
            boolean bloqueada = usuario.registrarIntentoFallido(propiedades.maxIntentos(),
                    ahora.plus(propiedades.duracionBloqueo()));
            auditoria.registrar(usuario.getConsultorioId(), usuario.getId(), AccionAuditoria.SESION_FALLIDA,
                    "usuarios", usuario.getId(), null);
            if (bloqueada) {
                tokens.revocarTodos(usuario.getId(), ahora);
                throw new AutenticacionException(HttpStatus.LOCKED, "CUENTA_BLOQUEADA",
                        "Demasiados intentos fallidos: la cuenta quedó bloqueada por %d minutos."
                                .formatted(propiedades.duracionBloqueo().toMinutes()));
            }
            throw AutenticacionException.credencialesInvalidas();
        }

        usuario.registrarAccesoExitoso(ahora);
        auditoria.registrar(usuario.getConsultorioId(), usuario.getId(), AccionAuditoria.INICIAR_SESION,
                "usuarios", usuario.getId(), null);
        return emitirTokens(usuario, ahora);
    }

    @Transactional(noRollbackFor = AutenticacionException.class)
    public TokensResponse refrescar(String tokenRefresco) {
        LocalDateTime ahora = ahora();
        TokenRefresco token = tokens.findByTokenHash(TokenService.hash(tokenRefresco))
                .orElseThrow(AuthService::refrescoInvalido);

        if (token.estaRevocado()) {
            // Reutilización: un token ya usado o cerrado vuelve a aparecer
            int cerradas = tokens.revocarTodos(token.getUsuarioId(), ahora);
            Usuario usuario = usuarios.findById(token.getUsuarioId()).orElse(null);
            auditoria.registrar(usuario != null ? usuario.getConsultorioId() : null, token.getUsuarioId(),
                    AccionAuditoria.SESION_FALLIDA, "tokens_refresco", token.getId(),
                    Map.of("motivo", Map.of("despues", "TOKEN_REUTILIZADO"),
                            "sesionesCerradas", Map.of("despues", cerradas)));
            throw new AutenticacionException(HttpStatus.UNAUTHORIZED, "TOKEN_REUTILIZADO",
                    "Este token de refresco ya se usó. Por seguridad se cerraron todas tus sesiones; inicia sesión de nuevo.");
        }
        if (token.estaVencido(ahora)) {
            throw new AutenticacionException(HttpStatus.UNAUTHORIZED, "TOKEN_VENCIDO",
                    "La sesión expiró. Inicia sesión de nuevo.");
        }
        Usuario usuario = usuarios.findById(token.getUsuarioId())
                .filter(Usuario::puedeIniciarSesion)
                .filter(u -> !u.estaBloqueado(ahora))
                .orElseThrow(AuthService::refrescoInvalido);

        token.revocar(ahora);
        return emitirTokens(usuario, ahora);
    }

    /** Cierra la sesión del token indicado. Es idempotente: un token desconocido no da error. */
    @Transactional
    public void cerrarSesion(String tokenRefresco) {
        tokens.findByTokenHash(TokenService.hash(tokenRefresco)).ifPresent(token -> {
            if (!token.estaRevocado()) {
                token.revocar(ahora());
                Long consultorioId = usuarios.findById(token.getUsuarioId()).map(Usuario::getConsultorioId).orElse(null);
                auditoria.registrar(consultorioId, token.getUsuarioId(), AccionAuditoria.CERRAR_SESION,
                        "tokens_refresco", token.getId(), null);
            }
        });
    }

    @Transactional(readOnly = true)
    public UsuarioResponse perfil(Long usuarioId) {
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow(AuthService::refrescoInvalido);
        return aResponse(usuario, doctorDe(usuario));
    }

    // ------------------------------------------------------------------

    private TokensResponse emitirTokens(Usuario usuario, LocalDateTime ahora) {
        Long doctorId = doctorDe(usuario);
        String refresco = tokenService.nuevoTokenRefresco();

        TokenRefresco registro = new TokenRefresco();
        registro.setUsuarioId(usuario.getId());
        registro.setTokenHash(TokenService.hash(refresco));
        registro.setCreadoEn(ahora);
        registro.setExpiraEn(ahora.plus(propiedades.duracionRefresco()));
        HttpServletRequest request = solicitudActual();
        if (request != null) {
            registro.setIpOrigen(request.getRemoteAddr());
            String agente = request.getHeader("User-Agent");
            registro.setUserAgent(agente != null && agente.length() > 255 ? agente.substring(0, 255) : agente);
        }
        tokens.save(registro);

        return new TokensResponse(tokenService.emitirAcceso(usuario, doctorId), "Bearer",
                propiedades.duracionAcceso().toSeconds(), refresco, aResponse(usuario, doctorId));
    }

    private Long doctorDe(Usuario usuario) {
        if (usuario.getRol() != Rol.DOCTOR) {
            return null;
        }
        return doctores.findByUsuarioIdAndEliminadoEnIsNull(usuario.getId()).map(Doctor::getId).orElse(null);
    }

    private static UsuarioResponse aResponse(Usuario usuario, Long doctorId) {
        return new UsuarioResponse(usuario.getId(), usuario.getNombreCompleto(), usuario.getEmail(),
                usuario.getRol(), usuario.getConsultorioId(), doctorId);
    }

    private static AutenticacionException refrescoInvalido() {
        return new AutenticacionException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALIDO",
                "El token de refresco no es válido. Inicia sesión de nuevo.");
    }

    private static HttpServletRequest solicitudActual() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos
                ? atributos.getRequest() : null;
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }
}
