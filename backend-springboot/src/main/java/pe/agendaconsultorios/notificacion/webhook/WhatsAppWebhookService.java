package pe.agendaconsultorios.notificacion.webhook;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import pe.agendaconsultorios.auditoria.AccionAuditoria;
import pe.agendaconsultorios.auditoria.AuditoriaService;
import pe.agendaconsultorios.cita.CanceladaPor;
import pe.agendaconsultorios.cita.Cita;
import pe.agendaconsultorios.cita.CitaRepository;
import pe.agendaconsultorios.cita.EstadoCita;
import pe.agendaconsultorios.cita.MedioConfirmacion;
import pe.agendaconsultorios.notificacion.EstadoRecordatorio;
import pe.agendaconsultorios.notificacion.Recordatorio;
import pe.agendaconsultorios.notificacion.RecordatorioRepository;
import pe.agendaconsultorios.notificacion.RecordatorioService;
import pe.agendaconsultorios.notificacion.RespuestaPaciente;
import pe.agendaconsultorios.notificacion.canal.WhatsAppCanal;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Procesa las notificaciones del webhook de WhatsApp:
 * <ul>
 *   <li>{@code statuses}: sent, delivered, read y failed del mensaje enviado.</li>
 *   <li>{@code messages}: el paciente tocó Confirmar o Cancelar en la plantilla.</li>
 * </ul>
 * Cada evento va en su propia transacción. Meta puede reenviar el mismo evento, así que
 * todo es idempotente: una respuesta ya registrada no se vuelve a aplicar.
 */
@Service
public class WhatsAppWebhookService {

    static final String MOTIVO_CANCELACION = "Cancelada por el paciente desde WhatsApp";
    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookService.class);

    private final RecordatorioRepository recordatorios;
    private final RecordatorioService recordatorioService;
    private final CitaRepository citas;
    private final AuditoriaService auditoria;
    private final JsonMapper json;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public WhatsAppWebhookService(RecordatorioRepository recordatorios, RecordatorioService recordatorioService,
            CitaRepository citas, AuditoriaService auditoria, JsonMapper json, PlatformTransactionManager transacciones,
            Clock reloj) {
        this.recordatorios = recordatorios;
        this.recordatorioService = recordatorioService;
        this.citas = citas;
        this.auditoria = auditoria;
        this.json = json;
        this.transaccion = new TransactionTemplate(transacciones);
        this.reloj = reloj;
    }

    public void procesar(byte[] cuerpo) {
        JsonNode raiz = json.readTree(cuerpo);
        if (!"whatsapp_business_account".equals(raiz.path("object").asString(""))) {
            log.debug("Notificación ignorada: no es de WhatsApp Business");
            return;
        }
        for (JsonNode entrada : raiz.path("entry")) {
            for (JsonNode cambio : entrada.path("changes")) {
                JsonNode valor = cambio.path("value");
                for (JsonNode estado : valor.path("statuses")) {
                    aislado("estado", () -> procesarEstado(estado));
                }
                for (JsonNode mensaje : valor.path("messages")) {
                    aislado("mensaje", () -> procesarMensaje(mensaje));
                }
            }
        }
    }

    /** Un evento que falla no impide procesar los demás de la misma notificación. */
    private void aislado(String tipo, Runnable accion) {
        try {
            transaccion.executeWithoutResult(estado -> accion.run());
        } catch (RuntimeException e) {
            log.error("No se pudo procesar un {} del webhook de WhatsApp", tipo, e);
        }
    }

    // ------------------------------------------------------------------
    // Estados de entrega
    // ------------------------------------------------------------------

    private void procesarEstado(JsonNode estado) {
        String wamid = estado.path("id").asString("");
        Optional<Recordatorio> encontrado = recordatorios.findByIdMensajeExterno(wamid);
        if (encontrado.isEmpty()) {
            log.debug("Estado de un mensaje desconocido: {}", wamid);
            return;
        }
        Recordatorio recordatorio = encontrado.get();
        LocalDateTime cuando = momento(estado.path("timestamp").asString(""));
        switch (estado.path("status").asString("")) {
            case "delivered" -> recordatorio.registrarEntrega(EstadoRecordatorio.ENTREGADO, cuando);
            case "read" -> recordatorio.registrarEntrega(EstadoRecordatorio.LEIDO, cuando);
            case "failed" -> {
                if (recordatorio.getEstado() != EstadoRecordatorio.FALLIDO) {
                    JsonNode error = estado.path("errors").path(0);
                    recordatorioService.registrarFalloInformado(recordatorio, "WhatsApp no entregó el mensaje: %s %s"
                            .formatted(error.path("code").asString(""), error.path("title").asString("")).trim());
                }
            }
            default -> {
                // "sent": ya se registró al enviar
            }
        }
    }

    // ------------------------------------------------------------------
    // Respuestas del paciente
    // ------------------------------------------------------------------

    private void procesarMensaje(JsonNode mensaje) {
        String payload = payloadDelBoton(mensaje);
        if (payload == null) {
            log.debug("Mensaje de WhatsApp sin botón (texto libre): se ignora");
            return;
        }
        String wamidOriginal = mensaje.path("context").path("id").asString("");
        Recordatorio recordatorio = recordatorios.findByIdMensajeExterno(wamidOriginal).orElse(null);
        if (recordatorio == null) {
            log.warn("Respuesta a un mensaje que no es un recordatorio: {}", wamidOriginal);
            return;
        }
        Cita cita = recordatorio.getCita();
        String remitente = mensaje.path("from").asString("");
        if (!soloDigitos(cita.getPaciente().getTelefono()).equals(soloDigitos(remitente))) {
            log.warn("La respuesta al recordatorio {} llegó de otro número; se ignora", recordatorio.getId());
            return;
        }
        if (recordatorio.yaRespondido()) {
            log.debug("El recordatorio {} ya tenía respuesta; evento repetido", recordatorio.getId());
            return;
        }

        LocalDateTime ahora = LocalDateTime.now(reloj);
        EstadoCita antes = cita.getEstado();
        switch (payload) {
            case WhatsAppCanal.PAYLOAD_CONFIRMAR -> {
                recordatorio.registrarRespuesta(RespuestaPaciente.CONFIRMA, ahora);
                if (antes == EstadoCita.PENDIENTE) {
                    cita.confirmar(MedioConfirmacion.WHATSAPP, ahora);
                }
            }
            case WhatsAppCanal.PAYLOAD_CANCELAR -> {
                recordatorio.registrarRespuesta(RespuestaPaciente.CANCELA, ahora);
                if (antes.esEditable()) {
                    cita.cancelar(CanceladaPor.PACIENTE, MOTIVO_CANCELACION, ahora);
                }
            }
            default -> {
                log.warn("Botón desconocido en la respuesta de WhatsApp: {}", payload);
                return;
            }
        }
        if (cita.getEstado() != antes) {
            citas.saveAndFlush(cita);
            // Sin usuario: el cambio lo hizo el paciente desde WhatsApp
            auditoria.registrar(cita.getConsultorioId(), null, AccionAuditoria.ACTUALIZAR, "citas", cita.getId(),
                    Map.of("estado", Map.of("antes", antes, "despues", cita.getEstado()),
                            "origen", "WHATSAPP", "recordatorio_id", recordatorio.getId()));
            log.info("Cita {} pasó de {} a {} por respuesta de WhatsApp", cita.getId(), antes, cita.getEstado());
        } else {
            log.info("Respuesta {} a la cita {} registrada sin cambio de estado ({})", payload, cita.getId(), antes);
        }
    }

    /** Payload del botón: plantilla (type=button) o mensaje interactivo (button_reply). */
    private static String payloadDelBoton(JsonNode mensaje) {
        return switch (mensaje.path("type").asString("")) {
            case "button" -> mensaje.path("button").path("payload").asString(null);
            case "interactive" -> mensaje.path("interactive").path("button_reply").path("id").asString(null);
            default -> null;
        };
    }

    private LocalDateTime momento(String segundosEpoch) {
        try {
            return LocalDateTime.ofInstant(Instant.ofEpochSecond(Long.parseLong(segundosEpoch)), reloj.getZone());
        } catch (NumberFormatException e) {
            return LocalDateTime.now(reloj);
        }
    }

    private static String soloDigitos(String telefono) {
        return telefono == null ? "" : telefono.replaceAll("\\D", "");
    }
}
