package pe.agendaconsultorios.seguridad;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuración de seguridad (prefijo agenda.seguridad). En producción el secreto
 * llega por la variable de entorno JWT_SECRETO.
 *
 * @param jwtSecreto        clave HMAC-SHA256 para firmar los JWT (mínimo 32 bytes)
 * @param emisor            valor del claim "iss"
 * @param duracionAcceso    vida del JWT de acceso
 * @param duracionRefresco  vida del token de refresco
 * @param maxIntentos       intentos fallidos antes de bloquear la cuenta
 * @param duracionBloqueo   tiempo de bloqueo de la cuenta
 */
@Validated
@ConfigurationProperties(prefix = "agenda.seguridad")
public record PropiedadesSeguridad(
        @NotBlank String jwtSecreto,
        @NotBlank String emisor,
        @NotNull Duration duracionAcceso,
        @NotNull Duration duracionRefresco,
        @Min(1) @Max(20) int maxIntentos,
        @NotNull Duration duracionBloqueo) {

    public PropiedadesSeguridad {
        if (jwtSecreto != null && jwtSecreto.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "agenda.seguridad.jwt-secreto debe tener al menos 32 bytes (256 bits) para HS256");
        }
    }
}
