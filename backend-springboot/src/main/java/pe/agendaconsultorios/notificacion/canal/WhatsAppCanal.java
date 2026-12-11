package pe.agendaconsultorios.notificacion.canal;

import java.util.List;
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
 * WhatsApp Cloud API de Meta. Fuera de la ventana de 24 horas de conversación, WhatsApp
 * solo permite iniciar el chat con una plantilla aprobada, así que el recordatorio usa
 * la plantilla configurada con 5 variables y dos botones de respuesta rápida:
 *
 * <pre>
 * Hola {{1}}, te recordamos tu cita con {{2}} el {{3}} a las {{4}} en {{5}}.
 * [Confirmar]  [Cancelar]
 * </pre>
 *
 * Los botones devuelven los payloads CONFIRMAR y CANCELAR al webhook.
 */
@Component
public class WhatsAppCanal implements CanalEnvio {

    public static final String PAYLOAD_CONFIRMAR = "CONFIRMAR";
    public static final String PAYLOAD_CANCELAR = "CANCELAR";

    private static final Logger log = LoggerFactory.getLogger(WhatsAppCanal.class);

    private final PropiedadesNotificaciones.WhatsApp config;
    private final RestClient cliente;

    public WhatsAppCanal(PropiedadesNotificaciones propiedades) {
        this.config = propiedades.whatsapp();
        this.cliente = ClientesHttp.crear(config.urlApi());
    }

    @Override
    public CanalNotificacion canal() {
        return CanalNotificacion.WHATSAPP;
    }

    @Override
    public boolean disponible() {
        return config.habilitado() && StringUtils.hasText(config.token()) && StringUtils.hasText(config.phoneNumberId());
    }

    @Override
    public Optional<String> destino(Paciente paciente) {
        return Optional.ofNullable(paciente.getTelefono()).filter(StringUtils::hasText);
    }

    @Override
    public String plantilla() {
        return config.plantilla();
    }

    @Override
    public String enviar(MensajeRecordatorio mensaje) {
        Map<String, Object> cuerpo = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                // La API acepta el número en formato internacional sin el signo +
                "to", mensaje.destino().replace("+", ""),
                "type", "template",
                "template", Map.of(
                        "name", config.plantilla(),
                        "language", Map.of("code", config.idioma()),
                        "components", List.of(
                                Map.of("type", "body", "parameters", List.of(
                                        texto(mensaje.paciente()), texto(mensaje.doctor()), texto(mensaje.fecha()),
                                        texto(mensaje.hora()), texto(mensaje.lugar()))),
                                boton(0, PAYLOAD_CONFIRMAR),
                                boton(1, PAYLOAD_CANCELAR))));
        try {
            RespuestaMeta respuesta = cliente.post()
                    .uri("/{version}/{numero}/messages", config.versionApi(), config.phoneNumberId())
                    .headers(cabeceras -> cabeceras.setBearerAuth(config.token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(RespuestaMeta.class);
            if (respuesta == null || respuesta.messages() == null || respuesta.messages().isEmpty()) {
                throw new EnvioFallidoException("WhatsApp respondió sin id de mensaje");
            }
            String wamid = respuesta.messages().getFirst().id();
            log.info("Recordatorio enviado por WhatsApp, wamid {}", wamid);
            return wamid;
        } catch (RestClientResponseException e) {
            throw new EnvioFallidoException("WhatsApp respondió %d: %s"
                    .formatted(e.getStatusCode().value(), ClientesHttp.resumen(e.getResponseBodyAsString())), e);
        } catch (RestClientException e) {
            throw new EnvioFallidoException("No se pudo conectar con WhatsApp: " + e.getMessage(), e);
        }
    }

    private static Map<String, String> texto(String valor) {
        return Map.of("type", "text", "text", valor);
    }

    private static Map<String, Object> boton(int indice, String payload) {
        return Map.of(
                "type", "button",
                "sub_type", "quick_reply",
                "index", String.valueOf(indice),
                "parameters", List.of(Map.of("type", "payload", "payload", payload)));
    }

    /** Parte de la respuesta de Meta que interesa: el wamid del mensaje creado. */
    record RespuestaMeta(List<MensajeCreado> messages) {
        record MensajeCreado(String id) {
        }
    }
}
