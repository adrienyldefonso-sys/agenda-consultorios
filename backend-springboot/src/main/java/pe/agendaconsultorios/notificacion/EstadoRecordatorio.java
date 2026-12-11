package pe.agendaconsultorios.notificacion;

/**
 * Ciclo de vida de un recordatorio.
 *
 * <pre>
 * PENDIENTE ──> ENVIADO ──> ENTREGADO ──> LEIDO     (estados que informa el webhook de WhatsApp)
 *     │            └──────> FALLIDO                 (WhatsApp no pudo entregarlo)
 *     ├──> FALLIDO ──> (reintento) ──> ENVIADO
 *     └──> CANCELADO                                (la cita se canceló o ya pasó)
 * </pre>
 */
public enum EstadoRecordatorio {
    PENDIENTE, ENVIADO, ENTREGADO, LEIDO, FALLIDO, CANCELADO;

    /** Orden de avance de los estados de entrega, para no retroceder si el webhook llega desordenado. */
    public int nivelEntrega() {
        return switch (this) {
            case ENVIADO -> 1;
            case ENTREGADO -> 2;
            case LEIDO -> 3;
            default -> 0;
        };
    }
}
