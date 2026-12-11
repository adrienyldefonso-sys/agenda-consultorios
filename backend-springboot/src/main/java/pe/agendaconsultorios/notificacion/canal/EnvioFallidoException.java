package pe.agendaconsultorios.notificacion.canal;

/** El proveedor rechazó el mensaje o no respondió; el recordatorio se reintentará. */
public class EnvioFallidoException extends RuntimeException {

    public EnvioFallidoException(String mensaje) {
        super(mensaje);
    }

    public EnvioFallidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
