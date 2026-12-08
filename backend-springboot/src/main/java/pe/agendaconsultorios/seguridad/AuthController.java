package pe.agendaconsultorios.seguridad;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.agendaconsultorios.seguridad.dto.LoginRequest;
import pe.agendaconsultorios.seguridad.dto.RefrescoRequest;
import pe.agendaconsultorios.seguridad.dto.TokensResponse;
import pe.agendaconsultorios.seguridad.dto.UsuarioResponse;

@Tag(name = "Autenticación", description = "Inicio de sesión con JWT y tokens de refresco rotativos")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService service;
    private final UsuarioActual usuarioActual;

    public AuthController(AuthService service, UsuarioActual usuarioActual) {
        this.service = service;
        this.usuarioActual = usuarioActual;
    }

    @Operation(summary = "Inicia sesión",
            description = "Devuelve un JWT de acceso (15 min) y un token de refresco (7 días). "
                    + "Tras 5 intentos fallidos la cuenta se bloquea 15 minutos (423).")
    @SecurityRequirements
    @PostMapping("/login")
    public TokensResponse login(@Valid @RequestBody LoginRequest request) {
        return service.iniciarSesion(request);
    }

    @Operation(summary = "Renueva los tokens",
            description = "El token de refresco es de un solo uso: se entrega uno nuevo. "
                    + "Reutilizar uno ya usado cierra todas las sesiones del usuario.")
    @SecurityRequirements
    @PostMapping("/refresh")
    public TokensResponse refrescar(@Valid @RequestBody RefrescoRequest request) {
        return service.refrescar(request.tokenRefresco());
    }

    @Operation(summary = "Cierra la sesión", description = "Revoca el token de refresco indicado.")
    @SecurityRequirements
    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(@Valid @RequestBody RefrescoRequest request) {
        service.cerrarSesion(request.tokenRefresco());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Datos del usuario de la sesión")
    @GetMapping("/me")
    public UsuarioResponse yo() {
        return service.perfil(usuarioActual.idUsuario().orElseThrow());
    }
}
