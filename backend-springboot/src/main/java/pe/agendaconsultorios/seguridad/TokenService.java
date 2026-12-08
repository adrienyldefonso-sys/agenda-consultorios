package pe.agendaconsultorios.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Emite el JWT de acceso y genera tokens de refresco opacos.
 */
@Service
public class TokenService {

    public static final String CLAIM_CONSULTORIO = "consultorio";
    public static final String CLAIM_ROL = "rol";
    public static final String CLAIM_DOCTOR = "doctor";
    public static final String CLAIM_NOMBRE = "nombre";

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final JwtEncoder codificador;
    private final PropiedadesSeguridad propiedades;
    private final Clock reloj;

    public TokenService(JwtEncoder codificador, PropiedadesSeguridad propiedades, Clock reloj) {
        this.codificador = codificador;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** JWT de acceso de vida corta con el consultorio, el rol y el doctor del usuario. */
    public String emitirAcceso(Usuario usuario, Long doctorId) {
        Instant ahora = reloj.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(propiedades.emisor())
                .subject(usuario.getId().toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(propiedades.duracionAcceso()))
                .claim(CLAIM_CONSULTORIO, usuario.getConsultorioId())
                .claim(CLAIM_ROL, usuario.getRol().name())
                .claim(CLAIM_NOMBRE, usuario.getNombreCompleto());
        if (doctorId != null) {
            claims.claim(CLAIM_DOCTOR, doctorId);
        }
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return codificador.encode(JwtEncoderParameters.from(cabecera, claims.build())).getTokenValue();
    }

    /** Token de refresco aleatorio de 256 bits, en Base64 URL. Solo lo conoce el cliente. */
    public String nuevoTokenRefresco() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 en hexadecimal: lo que se guarda en tokens_refresco.token_hash. */
    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
