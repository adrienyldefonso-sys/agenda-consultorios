package pe.agendaconsultorios.seguridad;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import pe.agendaconsultorios.comun.tenant.ConsultorioActual;

/**
 * Lee la sesión del JWT ya validado por Spring Security.
 *
 * <p>Reemplaza a la cabecera X-Consultorio-Id de la rama anterior: ahora el consultorio
 * lo fija el servidor al iniciar sesión y viaja firmado, el cliente no puede cambiarlo.
 */
@Component
public class SesionJwt implements UsuarioActual, ConsultorioActual {

    @Override
    public Long id() {
        // ConsultorioActual.id(): el consultorio de la sesión
        return jwt().<Number>getClaim(TokenService.CLAIM_CONSULTORIO).longValue();
    }

    @Override
    public Optional<Long> idUsuario() {
        return jwtOpcional().map(jwt -> Long.valueOf(jwt.getSubject()));
    }

    @Override
    public Rol rol() {
        return Rol.valueOf(jwt().getClaimAsString(TokenService.CLAIM_ROL));
    }

    @Override
    public Optional<Long> doctorId() {
        return Optional.ofNullable(jwt().<Number>getClaim(TokenService.CLAIM_DOCTOR)).map(Number::longValue);
    }

    private static Jwt jwt() {
        return jwtOpcional().orElseThrow(() ->
                new IllegalStateException("No hay un usuario autenticado en esta solicitud"));
    }

    private static Optional<Jwt> jwtOpcional() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion instanceof JwtAuthenticationToken token) {
            return Optional.of(token.getToken());
        }
        return Optional.empty();
    }
}
