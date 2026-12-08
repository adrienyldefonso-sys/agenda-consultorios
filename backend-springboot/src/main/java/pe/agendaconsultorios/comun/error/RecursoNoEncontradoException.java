package pe.agendaconsultorios.comun.error;

/**
 * El recurso no existe o pertenece a otro consultorio. En ambos casos se responde 404
 * para no revelar qué identificadores existen en otros consultorios.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String recurso, Object id) {
        super("No se encontró %s con id %s".formatted(recurso, id));
    }
}
