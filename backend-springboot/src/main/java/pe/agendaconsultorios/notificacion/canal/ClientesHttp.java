package pe.agendaconsultorios.notificacion.canal;

import java.time.Duration;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** RestClient con tiempos de espera cortos: un proveedor lento no debe frenar al scheduler. */
final class ClientesHttp {

    private static final Duration CONEXION = Duration.ofSeconds(5);
    private static final Duration LECTURA = Duration.ofSeconds(15);

    private ClientesHttp() {
    }

    static RestClient crear(String urlBase) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(CONEXION);
        fabrica.setReadTimeout(LECTURA);
        return RestClient.builder().baseUrl(urlBase).requestFactory(fabrica).build();
    }

    /** Recorta el cuerpo de un error del proveedor para guardarlo en ultimo_error. */
    static String resumen(String cuerpo) {
        if (cuerpo == null || cuerpo.isBlank()) {
            return "";
        }
        String limpio = cuerpo.replaceAll("\\s+", " ").trim();
        return limpio.length() <= 300 ? limpio : limpio.substring(0, 300);
    }
}
