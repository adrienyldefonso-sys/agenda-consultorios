package pe.agendaconsultorios.comun.error;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;

/**
 * Utilidades para reconocer errores que vienen de la base de datos.
 */
public final class ErroresSql {

    /** SQLSTATE que usa SIGNAL en el trigger trg_citas_sin_cruce_*. */
    private static final String SQLSTATE_SIGNAL = "45000";

    private ErroresSql() {
    }

    /** true si la excepción viene del trigger que impide cruces de citas. */
    public static boolean esCitaCruzada(Throwable error) {
        return buscarSqlException(error)
                .filter(sql -> SQLSTATE_SIGNAL.equals(sql.getSQLState()))
                .map(SQLException::getMessage)
                .filter(mensaje -> mensaje != null && mensaje.contains(CodigosError.CITA_CRUZADA))
                .isPresent();
    }

    /** true si la excepción menciona la restricción indicada (nombre del índice o CHECK). */
    public static boolean violaRestriccion(Throwable error, String restriccion) {
        String buscado = restriccion.toLowerCase(Locale.ROOT);
        for (Throwable actual = error; actual != null; actual = actual.getCause()) {
            String mensaje = actual.getMessage();
            if (mensaje != null && mensaje.toLowerCase(Locale.ROOT).contains(buscado)) {
                return true;
            }
        }
        return false;
    }

    private static Optional<SQLException> buscarSqlException(Throwable error) {
        for (Throwable actual = error; actual != null; actual = actual.getCause()) {
            if (actual instanceof SQLException sql) {
                return Optional.of(sql);
            }
        }
        return Optional.empty();
    }
}
