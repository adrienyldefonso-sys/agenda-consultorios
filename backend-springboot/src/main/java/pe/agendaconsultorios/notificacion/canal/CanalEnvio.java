package pe.agendaconsultorios.notificacion.canal;

import java.util.Optional;

import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Paciente;

/**
 * Un medio por el que se envían recordatorios. Cada implementación habla con un proveedor
 * (Meta, SMTP, Telegram) y el servicio de recordatorios elige cuál usar según el canal
 * preferido y los consentimientos del paciente.
 */
public interface CanalEnvio {

    CanalNotificacion canal();

    /** Si el canal está configurado en este entorno (token, servidor SMTP...). */
    boolean disponible();

    /** Dirección del paciente en este canal, si la tiene registrada. */
    Optional<String> destino(Paciente paciente);

    /** Plantilla usada (solo WhatsApp), para guardarla en el recordatorio. */
    default String plantilla() {
        return null;
    }

    /**
     * Envía el mensaje y devuelve el id que le asignó el proveedor.
     *
     * @throws EnvioFallidoException si el proveedor lo rechaza o no responde
     */
    String enviar(MensajeRecordatorio mensaje);
}
