package pe.agendaconsultorios.notificacion.webhook;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Valida la cabecera X-Hub-Signature-256 de Meta: "sha256=" + HMAC-SHA256 del cuerpo
 * crudo con el App Secret. Sin esta validación cualquiera podría confirmar o cancelar
 * citas enviando un POST al webhook.
 */
final class FirmaWebhook {

    private static final String PREFIJO = "sha256=";

    private FirmaWebhook() {
    }

    static boolean esValida(byte[] cuerpo, String cabecera, String secretoApp) {
        if (secretoApp == null || secretoApp.isBlank() || cabecera == null || !cabecera.startsWith(PREFIJO)) {
            return false;
        }
        byte[] recibida;
        try {
            recibida = HexFormat.of().parseHex(cabecera.substring(PREFIJO.length()));
        } catch (IllegalArgumentException e) {
            return false;
        }
        // Comparación en tiempo constante para no filtrar la firma byte a byte
        return MessageDigest.isEqual(calcular(cuerpo, secretoApp), recibida);
    }

    static byte[] calcular(byte[] cuerpo, String secretoApp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretoApp.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(cuerpo);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no está disponible", e);
        }
    }
}
