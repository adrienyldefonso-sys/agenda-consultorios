package pe.agendaconsultorios.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Webhook de WhatsApp: verificación, firma, estados de entrega y botones Confirmar / Cancelar. */
class WhatsAppWebhookIntegracionTest extends PruebaIntegracion {

    private static final String URL = "/api/v1/webhooks/whatsapp";
    private static final String WAMID = "wamid.RECORDATORIO1";
    private static final String NUMERO_PACIENTE = "51987654321";

    private long cita;
    private long recordatorio;

    /** Una cita con su recordatorio ya enviado por WhatsApp. */
    @BeforeEach
    void recordatorioEnviado() {
        cita = citaDentroDe(Duration.ofHours(20));
        jdbc.update("""
                INSERT INTO recordatorios (cita_id, tipo, canal, estado, destino, plantilla, fecha_programada,
                                           fecha_envio, intentos, id_mensaje_externo)
                VALUES (?, 'RECORDATORIO_24H', 'WHATSAPP', 'ENVIADO', '+51987654321', 'recordatorio_cita',
                        NOW(), NOW(), 1, ?)""", cita, WAMID);
        recordatorio = jdbc.queryForObject("SELECT MAX(id) FROM recordatorios", Long.class);
    }

    // ------------------------------------------------------------------

    private ResultActions enviar(String cuerpo) throws Exception {
        return enviar(cuerpo, firma(cuerpo, "secreto-de-prueba"));
    }

    private ResultActions enviar(String cuerpo, String firma) throws Exception {
        var solicitud = post(URL).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        if (firma != null) {
            solicitud.header("X-Hub-Signature-256", firma);
        }
        return mvc.perform(solicitud);
    }

    private static String firma(String cuerpo, String secreto) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(cuerpo.getBytes(StandardCharsets.UTF_8)));
    }

    private static String notificacion(String valor) {
        return """
                {"object":"whatsapp_business_account","entry":[{"id":"WABA","changes":[{"field":"messages",
                 "value":{"messaging_product":"whatsapp","metadata":{"phone_number_id":"123456789"},%s}}]}]}
                """.formatted(valor);
    }

    private static String estado(String status) {
        long ahora = ahoraEnLima().atZone(ZoneId.of("America/Lima")).toEpochSecond();
        return notificacion("""
                "statuses":[{"id":"%s","status":"%s","timestamp":"%d","recipient_id":"%s"%s}]"""
                .formatted(WAMID, status, ahora, NUMERO_PACIENTE, "failed".equals(status)
                        ? ",\"errors\":[{\"code\":131026,\"title\":\"Message undeliverable\"}]" : ""));
    }

    private static String boton(String payload, String desde) {
        return notificacion("""
                "contacts":[{"profile":{"name":"Carlos"},"wa_id":"%2$s"}],
                "messages":[{"context":{"from":"15550000000","id":"%1$s"},"from":"%2$s","id":"wamid.RESPUESTA",
                 "timestamp":"1765000000","type":"button","button":{"payload":"%3$s","text":"%3$s"}}]"""
                .formatted(WAMID, desde, payload));
    }

    private Map<String, Object> filaCita() {
        return jdbc.queryForMap("SELECT * FROM citas WHERE id = ?", cita);
    }

    private Map<String, Object> filaRecordatorio() {
        return jdbc.queryForMap("SELECT * FROM recordatorios WHERE id = ?", recordatorio);
    }

    // ------------------------------------------------------------------

    @Test
    void verificaElWebhookSoloConElTokenCorrecto() throws Exception {
        mvc.perform(get(URL).param("hub.mode", "subscribe").param("hub.verify_token", "verificacion-de-prueba")
                        .param("hub.challenge", "1158201444"))
                .andExpect(status().isOk())
                .andExpect(content().string("1158201444"));
        mvc.perform(get(URL).param("hub.mode", "subscribe").param("hub.verify_token", "otro")
                        .param("hub.challenge", "1158201444"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rechazaNotificacionesSinFirmaOConFirmaFalsa() throws Exception {
        String cuerpo = boton("CONFIRMAR", NUMERO_PACIENTE);
        enviar(cuerpo, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("FIRMA_INVALIDA"));
        enviar(cuerpo, firma(cuerpo, "secreto-falso"))
                .andExpect(status().isUnauthorized());

        assertThat(filaCita().get("estado")).isEqualTo("PENDIENTE");
    }

    @Test
    void registraEntregaYLecturaSinRetroceder() throws Exception {
        enviar(estado("delivered")).andExpect(status().isOk());
        assertThat(filaRecordatorio().get("estado")).isEqualTo("ENTREGADO");

        enviar(estado("read")).andExpect(status().isOk());
        enviar(estado("delivered")).andExpect(status().isOk()); // llega tarde: no retrocede

        Map<String, Object> fila = filaRecordatorio();
        assertThat(fila.get("estado")).isEqualTo("LEIDO");
        assertThat(fila.get("entregado_en")).isNotNull();
        assertThat(fila.get("leido_en")).isNotNull();
    }

    @Test
    void unFalloInformadoPorWhatsAppProgramaUnReintento() throws Exception {
        enviar(estado("failed")).andExpect(status().isOk());

        Map<String, Object> fila = filaRecordatorio();
        assertThat(fila.get("estado")).isEqualTo("FALLIDO");
        assertThat((String) fila.get("ultimo_error")).contains("131026");
        assertThat(fila.get("proximo_intento_en")).isNotNull();
    }

    @Test
    void elBotonConfirmarConfirmaLaCitaUnaSolaVez() throws Exception {
        enviar(boton("CONFIRMAR", NUMERO_PACIENTE)).andExpect(status().isOk());
        enviar(boton("CONFIRMAR", NUMERO_PACIENTE)).andExpect(status().isOk()); // Meta reenvía el evento

        Map<String, Object> fila = filaCita();
        assertThat(fila.get("estado")).isEqualTo("CONFIRMADA");
        assertThat(fila.get("confirmada_via")).isEqualTo("WHATSAPP");
        assertThat(filaRecordatorio().get("respuesta")).isEqualTo("CONFIRMA");

        Map<String, Object> auditoria = jdbc.queryForMap(
                "SELECT * FROM auditoria WHERE entidad = 'citas' AND entidad_id = ?", cita);
        assertThat(auditoria.get("usuario_id")).isNull();
        assertThat(auditoria.get("cambios").toString()).contains("WHATSAPP");
    }

    @Test
    void elBotonCancelarCancelaLaCitaComoCanceladaPorElPaciente() throws Exception {
        enviar(boton("CANCELAR", NUMERO_PACIENTE)).andExpect(status().isOk());

        Map<String, Object> fila = filaCita();
        assertThat(fila.get("estado")).isEqualTo("CANCELADA");
        assertThat(fila.get("cancelada_por_tipo")).isEqualTo("PACIENTE");
        assertThat(fila.get("motivo_cancelacion")).isEqualTo("Cancelada por el paciente desde WhatsApp");
        assertThat(filaRecordatorio().get("respuesta")).isEqualTo("CANCELA");
    }

    @Test
    void unaRespuestaDesdeOtroNumeroSeIgnora() throws Exception {
        enviar(boton("CANCELAR", "51900000000")).andExpect(status().isOk());

        assertThat(filaCita().get("estado")).isEqualTo("PENDIENTE");
        assertThat(filaRecordatorio().get("respuesta")).isNull();
    }
}
