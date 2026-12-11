package pe.agendaconsultorios.integracion;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import pe.agendaconsultorios.notificacion.ProgramadorRecordatorios;
import pe.agendaconsultorios.notificacion.RecordatorioService;

/**
 * Scheduler de recordatorios contra MySQL real, con WhatsApp y Telegram simulados por WireMock.
 */
class RecordatorioIntegracionTest extends PruebaIntegracion {

    private static final String WHATSAPP = "/v24.0/123456789/messages";
    private static final String TELEGRAM = "/bot.*/sendMessage";

    @Autowired
    private ProgramadorRecordatorios programador;

    @Autowired
    private RecordatorioService recordatorios;

    @BeforeEach
    void apisQueResponden() {
        APIS_EXTERNAS.resetAll();
        APIS_EXTERNAS.stubFor(post(urlEqualTo(WHATSAPP)).willReturn(okJson("""
                {"messaging_product":"whatsapp","contacts":[{"input":"51987654321","wa_id":"51987654321"}],
                 "messages":[{"id":"wamid.PRUEBA1"}]}""")));
        APIS_EXTERNAS.stubFor(post(urlPathMatching(TELEGRAM)).willReturn(okJson("""
                {"ok":true,"result":{"message_id":321}}""")));
    }

    private Map<String, Object> recordatorioDe(long citaId, String canal) {
        return jdbc.queryForMap("SELECT * FROM recordatorios WHERE cita_id = ? AND canal = ?", citaId, canal);
    }

    private int recordatoriosDe(long citaId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM recordatorios WHERE cita_id = ?", Integer.class, citaId);
    }

    @Test
    void programaYEnviaElRecordatorioPorWhatsAppConLaPlantillaYLosBotones() {
        consentir(1, "RECORDATORIOS_WHATSAPP");
        long cita = citaDentroDe(Duration.ofHours(3));

        programador.ejecutar();

        Map<String, Object> recordatorio = recordatorioDe(cita, "WHATSAPP");
        assertThat(recordatorio.get("estado")).isEqualTo("ENVIADO");
        assertThat(recordatorio.get("id_mensaje_externo")).isEqualTo("wamid.PRUEBA1");
        assertThat(recordatorio.get("destino")).isEqualTo("+51987654321");
        assertThat(recordatorio.get("plantilla")).isEqualTo("recordatorio_cita");
        assertThat(recordatorio.get("fecha_envio")).isNotNull();

        APIS_EXTERNAS.verify(1, postRequestedFor(urlEqualTo(WHATSAPP))
                .withHeader("Authorization", equalTo("Bearer token-de-prueba"))
                .withRequestBody(matchingJsonPath("$.to", equalTo("51987654321")))
                .withRequestBody(matchingJsonPath("$.template.name", equalTo("recordatorio_cita")))
                .withRequestBody(matchingJsonPath("$.template.components[0].parameters[0].text", equalTo("Carlos")))
                .withRequestBody(matchingJsonPath("$.template.components[0].parameters[1].text",
                        equalTo("Rosa Quispe")))
                .withRequestBody(matchingJsonPath("$.template.components[1].parameters[0].payload",
                        equalTo("CONFIRMAR")))
                .withRequestBody(matchingJsonPath("$.template.components[2].parameters[0].payload",
                        equalTo("CANCELAR"))));

        // ShedLock dejó registrado su candado en la base
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shedlock WHERE name = 'recordatorios'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void volverAEjecutarNoDuplicaElRecordatorio() {
        consentir(1, "RECORDATORIOS_WHATSAPP");
        long cita = citaDentroDe(Duration.ofHours(5));

        recordatorios.programar();
        recordatorios.enviarPendientes();
        recordatorios.programar();
        recordatorios.enviarPendientes();

        assertThat(recordatoriosDe(cita)).isEqualTo(1);
        APIS_EXTERNAS.verify(1, postRequestedFor(urlEqualTo(WHATSAPP)));
    }

    @Test
    void sinConsentimientoOFueraDeLaVentanaNoSeProgramaNada() {
        long sinConsentimiento = citaDentroDe(Duration.ofHours(2));
        assertThat(recordatorios.programar()).isZero();
        assertThat(recordatoriosDe(sinConsentimiento)).isZero();

        consentir(1, "RECORDATORIOS_WHATSAPP");
        jdbc.update("DELETE FROM citas");
        long lejana = citaDentroDe(Duration.ofHours(30));
        assertThat(recordatorios.programar()).isZero();
        assertThat(recordatoriosDe(lejana)).isZero();
    }

    @Test
    void siWhatsAppFallaReintentaYLuegoUsaTelegramComoRespaldo() {
        APIS_EXTERNAS.stubFor(post(urlEqualTo(WHATSAPP)).willReturn(aResponse().withStatus(500)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":{\"message\":\"Service temporarily unavailable\",\"code\":2}}")));
        jdbc.update("UPDATE pacientes SET telegram_chat_id = '777' WHERE id = 1");
        consentir(1, "RECORDATORIOS_WHATSAPP");
        consentir(1, "RECORDATORIOS_TELEGRAM");
        long cita = citaDentroDe(Duration.ofHours(3));

        recordatorios.programar();
        recordatorios.enviarPendientes(); // intento 1
        Map<String, Object> tras1 = recordatorioDe(cita, "WHATSAPP");
        assertThat(tras1.get("estado")).isEqualTo("FALLIDO");
        assertThat(tras1.get("proximo_intento_en")).isNotNull();
        assertThat((String) tras1.get("ultimo_error")).contains("500").contains("temporarily unavailable");

        recordatorios.enviarPendientes(); // intento 2
        recordatorios.enviarPendientes(); // intento 3: se agota y pasa a Telegram en la misma vuelta

        Map<String, Object> whatsapp = recordatorioDe(cita, "WHATSAPP");
        assertThat(whatsapp.get("estado")).isEqualTo("FALLIDO");
        assertThat(((Number) whatsapp.get("intentos")).intValue()).isEqualTo(3);
        assertThat(whatsapp.get("proximo_intento_en")).isNull();

        Map<String, Object> telegram = recordatorioDe(cita, "TELEGRAM");
        assertThat(telegram.get("estado")).isEqualTo("ENVIADO");
        assertThat(telegram.get("destino")).isEqualTo("777");

        APIS_EXTERNAS.verify(3, postRequestedFor(urlEqualTo(WHATSAPP)));
        APIS_EXTERNAS.verify(1, postRequestedFor(urlPathMatching(TELEGRAM))
                .withRequestBody(matchingJsonPath("$.chat_id", equalTo("777")))
                .withRequestBody(matchingJsonPath("$.text", com.github.tomakehurst.wiremock.client.WireMock
                        .containing("Hola Carlos, te recordamos tu cita con Rosa Quispe"))));
    }

    @Test
    void siLaCitaSeCancelaAntesDelEnvioElRecordatorioSeCancela() {
        APIS_EXTERNAS.stubFor(post(urlEqualTo(WHATSAPP)).willReturn(aResponse().withStatus(503)));
        consentir(1, "RECORDATORIOS_WHATSAPP");
        long cita = citaDentroDe(Duration.ofHours(3));
        recordatorios.programar();
        recordatorios.enviarPendientes(); // falla una vez y queda para reintento

        jdbc.update("""
                UPDATE citas SET estado = 'CANCELADA', cancelada_en = NOW(), cancelada_por_tipo = 'CONSULTORIO'
                 WHERE id = ?""", cita);
        recordatorios.enviarPendientes();

        assertThat(recordatorioDe(cita, "WHATSAPP").get("estado")).isEqualTo("CANCELADO");
        APIS_EXTERNAS.verify(1, postRequestedFor(urlEqualTo(WHATSAPP)));
    }

    @Test
    void siElPacienteRetiraSuConsentimientoNoSeLeEnvia() {
        consentir(1, "RECORDATORIOS_WHATSAPP");
        long cita = citaDentroDe(Duration.ofHours(3));
        recordatorios.programar();
        jdbc.update("""
                INSERT INTO consentimientos (paciente_id, tipo, otorgado, medio, version_texto, registrado_en)
                VALUES (1, 'RECORDATORIOS_WHATSAPP', FALSE, 'OTRO', '2026-12', NOW() + INTERVAL 1 SECOND)""");

        recordatorios.enviarPendientes();

        assertThat(recordatorioDe(cita, "WHATSAPP").get("estado")).isEqualTo("CANCELADO");
        APIS_EXTERNAS.verify(0, postRequestedFor(urlEqualTo(WHATSAPP)));
    }

    @Test
    void laRecepcionVeElSeguimientoDeLosRecordatoriosDeUnaCita() throws Exception {
        consentir(1, "RECORDATORIOS_WHATSAPP");
        long cita = citaDentroDe(Duration.ofHours(3));
        programador.ejecutar();

        mvc.perform(get("/api/v1/citas/{id}/recordatorios", cita).header(AUTORIZACION, bearer(RECEPCION_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].canal").value("WHATSAPP"))
                .andExpect(jsonPath("$[0].estado").value("ENVIADO"))
                .andExpect(jsonPath("$[0].intentos").value(1));
        mvc.perform(get("/api/v1/citas/{id}/recordatorios", cita).header(AUTORIZACION, bearer(DOCTORA_UNO)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/citas/{id}/recordatorios", cita).header(AUTORIZACION, bearer(ADMIN_DOS)))
                .andExpect(status().isNotFound());
    }
}
