package pe.agendaconsultorios.seguridad;

import org.springframework.http.HttpStatus;

import pe.agendaconsultorios.comun.error.ReglaNegocioException;

/**
 * Fallo de inicio de sesión o de refresco. Se declara aparte para que la transacción
 * del login no se revierta: el contador de intentos fallidos debe quedar guardado.
 */
public class AutenticacionException extends ReglaNegocioException {

    public AutenticacionException(HttpStatus estado, String codigo, String mensaje) {
        super(estado, codigo, mensaje);
    }

    public static AutenticacionException credencialesInvalidas() {
        return new AutenticacionException(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS",
                "Correo o contraseña incorrectos.");
    }
}
