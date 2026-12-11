package pe.agendaconsultorios.notificacion.canal;

/**
 * Datos de un recordatorio ya formateados para el paciente, iguales para todos los canales.
 *
 * @param destino  teléfono E.164, correo o chat_id de Telegram
 * @param paciente nombre de pila del paciente
 * @param doctor   nombre del doctor con su título
 * @param fecha    fecha en texto, por ejemplo "martes 15 de diciembre"
 * @param hora     hora en texto, por ejemplo "10:30 a. m."
 * @param lugar    nombre del consultorio y su dirección
 */
public record MensajeRecordatorio(
        String destino,
        String paciente,
        String doctor,
        String fecha,
        String hora,
        String lugar) {

    /** Texto plano para los canales sin plantilla (correo y Telegram). */
    public String textoPlano() {
        return """
                Hola %s, te recordamos tu cita con %s el %s a las %s en %s.

                Si no puedes asistir, por favor avísanos para darle el espacio a otro paciente."""
                .formatted(paciente, doctor, fecha, hora, lugar);
    }
}
