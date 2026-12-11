package pe.agendaconsultorios.notificacion;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración de los recordatorios ({@code agenda.notificaciones.*} en application.yml).
 * Los secretos (tokens, contraseñas) llegan por variables de entorno, nunca en el repositorio.
 *
 * @param programadorActivo si el scheduler corre solo (en las pruebas se invoca a mano)
 * @param anticipacion      con cuánta anticipación a la cita se envía el recordatorio
 * @param maxIntentos       intentos por canal antes de pasar al canal de respaldo
 * @param esperaBase        espera antes del primer reintento; se duplica en cada intento
 */
@ConfigurationProperties("agenda.notificaciones")
public record PropiedadesNotificaciones(
        @DefaultValue("true") boolean programadorActivo,
        @DefaultValue("24h") Duration anticipacion,
        @DefaultValue("3") int maxIntentos,
        @DefaultValue("5m") Duration esperaBase,
        @DefaultValue WhatsApp whatsapp,
        @DefaultValue Correo correo,
        @DefaultValue Telegram telegram) {

    /**
     * WhatsApp Cloud API de Meta.
     *
     * @param phoneNumberId id del número emisor (panel de Meta for Developers)
     * @param token         token de acceso permanente de un usuario del sistema
     * @param plantilla     plantilla aprobada con 5 variables y botones Confirmar / Cancelar
     * @param tokenVerificacion texto que Meta envía al registrar el webhook
     * @param secretoApp    App Secret, para validar la firma X-Hub-Signature-256
     */
    public record WhatsApp(
            @DefaultValue("false") boolean habilitado,
            @DefaultValue("https://graph.facebook.com") String urlApi,
            @DefaultValue("v24.0") String versionApi,
            String phoneNumberId,
            String token,
            @DefaultValue("recordatorio_cita") String plantilla,
            @DefaultValue("es") String idioma,
            String tokenVerificacion,
            String secretoApp) {
    }

    /** Correo por SMTP (Gmail con contraseña de aplicación); el servidor va en spring.mail.*. */
    public record Correo(
            @DefaultValue("false") boolean habilitado,
            String remitente) {
    }

    /** Telegram Bot API, canal de respaldo. */
    public record Telegram(
            @DefaultValue("false") boolean habilitado,
            @DefaultValue("https://api.telegram.org") String urlApi,
            String token) {
    }
}
