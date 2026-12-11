package pe.agendaconsultorios.notificacion.canal;

import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import pe.agendaconsultorios.notificacion.PropiedadesNotificaciones;
import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Paciente;

/**
 * Telegram Bot API, gratis y sin plantillas: sirve de respaldo cuando WhatsApp falla.
 * El paciente debe haber iniciado un chat con el bot para que exista su chat_id.
 */
@Component
public class TelegramCanal implements CanalEnvio {

    private static final Logger log = LoggerFactory.getLogger(TelegramCanal.class);

    private final PropiedadesNotificaciones.Telegram config;
    private final RestClient cliente;

    public TelegramCanal(PropiedadesNotificaciones propiedades) {
        this.config = propiedades.telegram();
        this.cliente = ClientesHttp.crear(config.urlApi());
    }

    @Override
    public CanalNotificacion canal() {
        return CanalNotificacion.TELEGRAM;
    }

    @Override
    public boolean disponible() {
        return config.habilitado() && StringUtils.hasText(config.token());
    }

    @Override
    public Optional<String> destino(Paciente paciente) {
        return Optional.ofNullable(paciente.getTelegramChatId()).filter(StringUtils::hasText);
    }

    @Override
    public String enviar(MensajeRecordatorio mensaje) {
        try {
            RespuestaTelegram respuesta = cliente.post()
                    // El token va en la ruta por diseño de la API de Telegram
                    .uri("/bot{token}/sendMessage", config.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("chat_id", mensaje.destino(), "text", mensaje.textoPlano()))
                    .retrieve()
                    .body(RespuestaTelegram.class);
            if (respuesta == null || !respuesta.ok() || respuesta.result() == null) {
                throw new EnvioFallidoException("Telegram no confirmó el envío");
            }
            String id = String.valueOf(respuesta.result().message_id());
            log.info("Recordatorio enviado por Telegram, message_id {}", id);
            return "tg:" + mensaje.destino() + ":" + id;
        } catch (RestClientResponseException e) {
            throw new EnvioFallidoException("Telegram respondió %d: %s"
                    .formatted(e.getStatusCode().value(), ClientesHttp.resumen(e.getResponseBodyAsString())), e);
        } catch (RestClientException e) {
            // No se incluye e.getMessage(): la URL lleva el token del bot
            throw new EnvioFallidoException("No se pudo conectar con Telegram", e);
        }
    }

    record RespuestaTelegram(boolean ok, Resultado result) {
        record Resultado(long message_id) {
        }
    }
}
