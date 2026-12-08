package pe.agendaconsultorios.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;


class PacienteIntegracionTest extends PruebaIntegracion {

    private static final String NUEVO = """
            {"nombres":"María","apellidos":"Gonzales Vega","tipoDocumento":"DNI",
             "numeroDocumento":"72345678","telefono":"+51 912 345 678","canalPreferido":"EMAIL",
             "email":"maria@example.com"}
            """;

    @Test
    void registraYNormalizaElTelefono() throws Exception {
        mvc.perform(post("/api/v1/pacientes").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(NUEVO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.telefono").value("+51912345678"))
                .andExpect(jsonPath("$.aceptaRecordatorios").value(false))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.creadoEn").isNotEmpty());
    }

    @Test
    void noPermiteDosPacientesConElMismoDocumento() throws Exception {
        mvc.perform(post("/api/v1/pacientes").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NUEVO.replace("72345678", "45678912")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PACIENTE_DUPLICADO"));
    }

    @Test
    void elMismoDocumentoPuedeExistirEnOtroConsultorio() throws Exception {
        mvc.perform(post("/api/v1/pacientes").header(AUTORIZACION, bearer(ADMIN_DOS))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NUEVO.replace("72345678", "45678912")))
                .andExpect(status().isCreated());
    }

    @Test
    void unConsultorioNoVeLosPacientesDeOtro() throws Exception {
        mvc.perform(get("/api/v1/pacientes/1").header(AUTORIZACION, bearer(ADMIN_DOS)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/pacientes").header(AUTORIZACION, bearer(ADMIN_DOS)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].nombres").value("Lucía"));
    }

    @Test
    void buscaPorApellidoDocumentoOTelefono() throws Exception {
        for (String texto : new String[] {"ramírez", "4567", "987654321"}) {
            mvc.perform(get("/api/v1/pacientes").param("q", texto).header(AUTORIZACION, bearer(ADMIN_UNO)))
                    .andExpect(jsonPath("$.totalElementos").value(1));
        }
    }

    @Test
    void borradoLogicoYRestauracionAlVolverARegistrarlo() throws Exception {
        mvc.perform(delete("/api/v1/pacientes/1").header(AUTORIZACION, bearer(ADMIN_UNO)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/pacientes/1").header(AUTORIZACION, bearer(ADMIN_UNO)))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT eliminado_en IS NOT NULL FROM pacientes WHERE id = 1", Boolean.class))
                .isTrue();

        mvc.perform(post("/api/v1/pacientes").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NUEVO.replace("72345678", "45678912")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nombres").value("María"));
    }

    @Test
    void bloqueoOptimistaRechazaUnaVersionVieja() throws Exception {
        String edicion = NUEVO.replace("72345678", "45678912").replace("}", ",\"version\":%d}");

        mvc.perform(put("/api/v1/pacientes/1").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(edicion.formatted(0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        mvc.perform(put("/api/v1/pacientes/1").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(edicion.formatted(0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO_DE_VERSION"));
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/v1/pacientes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void registrarQuedaAuditadoConElUsuarioDelToken() throws Exception {
        mvc.perform(post("/api/v1/pacientes").header(AUTORIZACION, bearer(RECEPCION_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(NUEVO))
                .andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("SELECT creado_por FROM pacientes WHERE numero_documento = '72345678'",
                Long.class)).isEqualTo(RECEPCION_UNO);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM auditoria
                 WHERE accion = 'CREAR' AND entidad = 'pacientes' AND usuario_id = ? AND consultorio_id = 1""",
                Integer.class, RECEPCION_UNO)).isEqualTo(1);
    }

    @Test
    void recepcionNoPuedeEliminarPacientes() throws Exception {
        mvc.perform(delete("/api/v1/pacientes/1").header(AUTORIZACION, bearer(RECEPCION_UNO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }
}
