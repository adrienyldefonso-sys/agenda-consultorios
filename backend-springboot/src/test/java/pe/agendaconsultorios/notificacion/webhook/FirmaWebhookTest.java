package pe.agendaconsultorios.notificacion.webhook;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

class FirmaWebhookTest {

    private static final byte[] CUERPO = "{\"object\":\"whatsapp_business_account\"}".getBytes(StandardCharsets.UTF_8);
    private static final String SECRETO = "secreto";

    private static String firma(byte[] cuerpo, String secreto) {
        return "sha256=" + HexFormat.of().formatHex(FirmaWebhook.calcular(cuerpo, secreto));
    }

    @Test
    void aceptaLaFirmaCorrecta() {
        assertThat(FirmaWebhook.esValida(CUERPO, firma(CUERPO, SECRETO), SECRETO)).isTrue();
    }

    @Test
    void rechazaFirmaDeOtroSecretoOCuerpoAlterado() {
        assertThat(FirmaWebhook.esValida(CUERPO, firma(CUERPO, "otro"), SECRETO)).isFalse();
        byte[] alterado = "{\"object\":\"otro\"}".getBytes(StandardCharsets.UTF_8);
        assertThat(FirmaWebhook.esValida(alterado, firma(CUERPO, SECRETO), SECRETO)).isFalse();
    }

    @Test
    void rechazaCabeceraAusenteMalFormadaOSinSecretoConfigurado() {
        assertThat(FirmaWebhook.esValida(CUERPO, null, SECRETO)).isFalse();
        assertThat(FirmaWebhook.esValida(CUERPO, "sha1=abc", SECRETO)).isFalse();
        assertThat(FirmaWebhook.esValida(CUERPO, "sha256=no-es-hex", SECRETO)).isFalse();
        assertThat(FirmaWebhook.esValida(CUERPO, firma(CUERPO, SECRETO), "")).isFalse();
    }
}
