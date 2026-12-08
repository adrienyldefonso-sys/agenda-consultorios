package pe.agendaconsultorios.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import javax.crypto.spec.SecretKeySpec;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.ResultActions;

class SeguridadIntegracionTest extends PruebaIntegracion {

    private static final String CLAVE = "Demo1234!";

    @Test
    void loginDevuelveTokensQueSirvenParaLlamarALaApi() throws Exception {
        String respuesta = login("recepcion@uno.pe", CLAVE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").value(900))
                .andExpect(jsonPath("$.usuario.rol").value("RECEPCION"))
                .andExpect(jsonPath("$.usuario.consultorioId").value(1))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/api/v1/auth/me").header(AUTORIZACION, "Bearer " + acceso(respuesta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("recepcion@uno.pe"));

        // Solo se guarda el hash del token de refresco, nunca el token
        String refresco = JsonPath.read(respuesta, "$.tokenRefresco");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tokens_refresco WHERE token_hash = ?",
                Integer.class, refresco)).isZero();
        assertThat(jdbc.queryForObject("SELECT ultimo_acceso IS NOT NULL FROM usuarios WHERE id = 2",
                Boolean.class)).isTrue();
    }

    @Test
    void elTokenDelDoctorIncluyeSuFichaDeDoctor() throws Exception {
        login("quispe@uno.pe", CLAVE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.doctorId").value(1));
    }

    @Test
    void credencialesIncorrectasDanElMismoErrorExistaONoElCorreo() throws Exception {
        login("recepcion@uno.pe", "otra-clave")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"));
        login("nadie@uno.pe", CLAVE)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria WHERE accion = 'SESION_FALLIDA'",
                Integer.class)).isEqualTo(2);
    }

    @Test
    void cincoIntentosFallidosBloqueanLaCuenta() throws Exception {
        for (int i = 1; i <= 4; i++) {
            login("admin@uno.pe", "mala").andExpect(status().isUnauthorized());
        }
        login("admin@uno.pe", "mala")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.codigo").value("CUENTA_BLOQUEADA"));

        // Ni con la contraseña correcta entra mientras dure el bloqueo
        login("admin@uno.pe", CLAVE).andExpect(status().isLocked());
    }

    @Test
    void elTokenDeRefrescoRotaYReutilizarloCierraTodasLasSesiones() throws Exception {
        String primero = JsonPath.read(login("admin@uno.pe", CLAVE).andReturn().getResponse().getContentAsString(),
                "$.tokenRefresco");

        String respuesta = refrescar(primero).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String segundo = JsonPath.read(respuesta, "$.tokenRefresco");
        assertThat(segundo).isNotEqualTo(primero);

        // Alguien usa otra vez el primero: se considera robado
        refrescar(primero)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("TOKEN_REUTILIZADO"));
        refrescar(segundo).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM tokens_refresco WHERE usuario_id = 1 AND revocado_en IS NULL",
                Integer.class)).isZero();
    }

    @Test
    void cerrarSesionInvalidaElTokenDeRefresco() throws Exception {
        String refresco = JsonPath.read(login("admin@uno.pe", CLAVE).andReturn().getResponse().getContentAsString(),
                "$.tokenRefresco");

        mvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tokenRefresco\":\"%s\"}".formatted(refresco)))
                .andExpect(status().isNoContent());
        refrescar(refresco).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria WHERE accion = 'CERRAR_SESION'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() throws Exception {
        var claveFalsa = new SecretKeySpec("una-clave-que-no-es-la-del-servidor-1234567890".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        String falso = NimbusJwtEncoder.withSecretKey(claveFalsa).algorithm(MacAlgorithm.HS256).build()
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), JwtClaimsSet.builder()
                        .issuer("agenda-consultorios").subject("1").claim("consultorio", 1).claim("rol", "ADMIN")
                        .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600)).build()))
                .getTokenValue();

        mvc.perform(get("/api/v1/pacientes").header(AUTORIZACION, "Bearer " + falso))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void swaggerYSaludSonPublicos() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private ResultActions refrescar(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tokenRefresco\":\"%s\"}".formatted(token)));
    }

    private static String acceso(String respuesta) {
        return JsonPath.read(respuesta, "$.tokenAcceso");
    }
}
