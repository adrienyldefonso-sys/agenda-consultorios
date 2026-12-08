package pe.agendaconsultorios.paciente;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import pe.agendaconsultorios.comun.error.RecursoNoEncontradoException;
import pe.agendaconsultorios.config.TiempoConfig;
import pe.agendaconsultorios.seguridad.RespuestasSeguridad;
import pe.agendaconsultorios.seguridad.SeguridadConfig;
import pe.agendaconsultorios.paciente.dto.PacienteResponse;

/**
 * Prueba solo la capa web: seguridad por rol, validación, códigos HTTP y formato ProblemDetail.
 */
@WebMvcTest(PacienteController.class)
@Import({TiempoConfig.class, SeguridadConfig.class, RespuestasSeguridad.class})
class PacienteControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PacienteService service;

    @Test
    void registrarDevuelve201ConLocation() throws Exception {
        when(service.crear(any())).thenReturn(respuesta(7L));

        mvc.perform(post("/api/v1/pacientes").with(recepcion())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombres":"Carlos","apellidos":"Ramírez","tipoDocumento":"DNI",
                                 "numeroDocumento":"45678912","telefono":"987 654 321"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/pacientes/7"))
                .andExpect(jsonPath("$.telefono").value("+51987654321"));
    }

    @Test
    void datosInvalidosDevuelvenProblemDetailConCadaCampo() throws Exception {
        mvc.perform(post("/api/v1/pacientes").with(recepcion())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombres":"","apellidos":"Ramírez","tipoDocumento":"DNI",
                                 "numeroDocumento":"123","telefono":"12345","email":"no-es-correo"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.length()").value(4))
                .andExpect(jsonPath("$.errores[?(@.campo == 'numeroDocumento')].mensaje")
                        .value("el DNI debe tener exactamente 8 dígitos"));
    }

    @Test
    void jsonMalFormadoDevuelve400() throws Exception {
        mvc.perform(post("/api/v1/pacientes").with(recepcion())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDocumento\":\"LIBRETA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_MAL_FORMADA"));
    }

    @Test
    void pacienteInexistenteDevuelve404() throws Exception {
        when(service.obtener(99L)).thenThrow(new RecursoNoEncontradoException("el paciente", 99L));

        mvc.perform(get("/api/v1/pacientes/99").with(recepcion()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.instance").value("/api/v1/pacientes/99"));
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mvc.perform(get("/api/v1/pacientes/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void unDoctorNoPuedeRegistrarPacientes() throws Exception {
        mvc.perform(post("/api/v1/pacientes").with(rol("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombres":"Carlos","apellidos":"Ramírez","tipoDocumento":"DNI",
                                 "numeroDocumento":"45678912","telefono":"987654321"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    private static RequestPostProcessor recepcion() {
        return rol("RECEPCION");
    }

    private static RequestPostProcessor rol(String rol) {
        return jwt().jwt(token -> token.claim("consultorio", 1).claim("rol", rol))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private static PacienteResponse respuesta(Long id) {
        LocalDateTime ahora = LocalDateTime.of(2027, 1, 11, 9, 0);
        return new PacienteResponse(id, "Carlos", "Ramírez", "Carlos Ramírez", TipoDocumento.DNI, "45678912",
                null, null, "+51987654321", null, null, CanalNotificacion.WHATSAPP, false, null, 0, ahora, ahora);
    }
}
