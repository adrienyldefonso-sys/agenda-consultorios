package pe.agendaconsultorios.comun.validacion;

import java.util.regex.Pattern;

/**
 * Normaliza celulares peruanos al formato E.164 (+519XXXXXXXX), que es el que exige
 * WhatsApp Cloud API y el CHECK ck_pacientes_telefono de la base.
 *
 * <p>Acepta, por ejemplo: "987654321", "987 654 321", "51987654321", "+51 987-654-321".
 */
public final class TelefonoPeru {

    private static final Pattern E164_PERU = Pattern.compile("^\\+519\\d{8}$");
    private static final Pattern SEPARADORES = Pattern.compile("[\\s\\-().]");

    private TelefonoPeru() {
    }

    /**
     * @return el teléfono en formato +519XXXXXXXX, o {@code null} si no es un celular peruano válido
     */
    public static String normalizar(String telefono) {
        if (telefono == null) {
            return null;
        }
        String limpio = SEPARADORES.matcher(telefono.trim()).replaceAll("");
        if (limpio.startsWith("00")) {
            limpio = "+" + limpio.substring(2);
        }
        if (limpio.matches("^9\\d{8}$")) {
            limpio = "+51" + limpio;
        } else if (limpio.matches("^519\\d{8}$")) {
            limpio = "+" + limpio;
        }
        return E164_PERU.matcher(limpio).matches() ? limpio : null;
    }

    public static boolean esValido(String telefono) {
        return normalizar(telefono) != null;
    }
}
