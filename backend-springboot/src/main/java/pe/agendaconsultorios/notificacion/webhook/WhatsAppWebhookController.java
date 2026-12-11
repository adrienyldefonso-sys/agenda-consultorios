package pe.agendaconsultorios.notificacion.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.notificacion.PropiedadesNotificaciones;

/**
 * Webhook de WhatsApp Cloud API. Es público (Meta no envía JWT) y se protege con:
 * el token de verificación al registrarlo y la firma HMAC de cada notificación.
 */
@Tag(name = "Webhooks", description = "Notificaciones de WhatsApp: estados de entrega y respuestas del paciente")
@RestController
@RequestMapping("/api/v1/webhooks/whatsapp")
public class WhatsAppWebhookController {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);

    private final WhatsAppWebhookService service;
    private final PropiedadesNotificaciones.WhatsApp config;

    public WhatsAppWebhookController(WhatsAppWebhookService service, PropiedadesNotificaciones propiedades) {
        this.service = service;
        this.config = propiedades.whatsapp();
    }

    @Operation(summary = "Verificación del webhook",
            description = "Meta la llama una vez al registrar la URL: hay que devolver hub.challenge si el token coincide.")
    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verificar(
            @RequestParam(name = "hub.mode", required = false) String modo,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String desafio) {
        boolean valido = "subscribe".equals(modo) && config.tokenVerificacion() != null
                && !config.tokenVerificacion().isBlank() && config.tokenVerificacion().equals(token);
        if (!valido) {
            log.warn("Intento de verificación del webhook con un token incorrecto");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(desafio);
    }

    @Operation(summary = "Recibe estados de entrega y respuestas del paciente",
            description = "Exige la cabecera X-Hub-Signature-256. Responde 200 aunque un evento no aplique, "
                    + "para que Meta no lo reenvíe.")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> recibir(@RequestBody byte[] cuerpo,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String firma) {
        if (!FirmaWebhook.esValida(cuerpo, firma, config.secretoApp())) {
            log.warn("Notificación de WhatsApp rechazada: firma ausente o inválida");
            throw new ReglaNegocioException(HttpStatus.UNAUTHORIZED, CodigosError.FIRMA_INVALIDA,
                    "La firma X-Hub-Signature-256 no es válida.");
        }
        service.procesar(cuerpo);
        return ResponseEntity.ok().build();
    }
}
