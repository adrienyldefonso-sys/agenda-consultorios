package pe.agendaconsultorios.seguridad.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokensResponse(
        @Schema(description = "JWT para la cabecera Authorization: Bearer ...")
        String tokenAcceso,
        @Schema(example = "Bearer")
        String tipo,
        @Schema(description = "Segundos de vida del token de acceso", example = "900")
        long expiraEn,
        @Schema(description = "Token opaco para pedir un nuevo par en /auth/refresh. Es de un solo uso.")
        String tokenRefresco,
        UsuarioResponse usuario) {
}
