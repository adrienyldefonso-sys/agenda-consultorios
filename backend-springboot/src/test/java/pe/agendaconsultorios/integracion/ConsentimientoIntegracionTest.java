package pe.agendaconsultorios.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Consentimientos con evidencia (Ley 29733) y su efecto en pacientes.acepta_recordatorios. */
class ConsentimientoIntegracionTest extends PruebaIntegracion {

    private static final String URL = "/api/v1/pacientes/{id}/consentimientos";

    private ResultActions registrar(long usuario, long pacienteId, String json) throws Exception {
        return mvc.perform(post(URL, pacienteId).header(AUTORIZACION, bearer(usuario))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String consentimiento(String tipo, boolean otorgado, String medio, String evidencia) {
        return """
                {"tipo":"%s","otorgado":%s,"medio":"%s","versionTexto":"2026-12"%s}
                """.formatted(tipo, otorgado, medio, evidencia == null ? "" : ",\"evidencia\":\"" + evidencia + "\"");
    }

    private boolean aceptaRecordatorios(long pacienteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT acepta_recordatorios FROM pacientes WHERE id = ?", Boolean.class, pacienteId));
    }

    @Test
    void otorgarYRevocarActualizaElResumenDelPacienteYGuardaElHistorial() throws Exception {
        registrar(RECEPCION_UNO, 1, consentimiento("RECORDATORIOS_WHATSAPP", true, "FIRMA_PRESENCIAL", "hoja-123.pdf"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aceptaRecordatorios").value(true))
                .andExpect(jsonPath("$.vigentes.RECORDATORIOS_WHATSAPP").value(true))
                .andExpect(jsonPath("$.vigentes.PUBLICIDAD").value(false));
        assertThat(aceptaRecordatorios(1)).isTrue();

        // Revocar siempre se permite y no pide evidencia
        registrar(RECEPCION_UNO, 1, consentimiento("RECORDATORIOS_WHATSAPP", false, "OTRO", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aceptaRecordatorios").value(false));
        assertThat(aceptaRecordatorios(1)).isFalse();

        mvc.perform(get(URL, 1).header(AUTORIZACION, bearer(ADMIN_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historial.length()").value(2))
                .andExpect(jsonPath("$.historial[0].otorgado").value(false))
                .andExpect(jsonPath("$.historial[1].evidencia").value("hoja-123.pdf"))
                .andExpect(jsonPath("$.historial[1].registradoPor").value(RECEPCION_UNO));

        Integer auditados = jdbc.queryForObject(
                "SELECT COUNT(*) FROM auditoria WHERE entidad = 'consentimientos'", Integer.class);
        assertThat(auditados).isEqualTo(3); // dos registros y una consulta
    }

    @Test
    void otorgarPideEvidenciaSalvoPorFormularioWeb() throws Exception {
        registrar(ADMIN_UNO, 1, consentimiento("RECORDATORIOS_WHATSAPP", true, "FIRMA_PRESENCIAL", null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EVIDENCIA_REQUERIDA"));

        registrar(ADMIN_UNO, 1, consentimiento("RECORDATORIOS_WHATSAPP", true, "FORMULARIO_WEB", null))
                .andExpect(status().isCreated());
        String ip = jdbc.queryForObject("SELECT ip_origen FROM consentimientos", String.class);
        assertThat(ip).isNotBlank();
    }

    @Test
    void noSeAceptaUnCanalSinElDatoDeContacto() throws Exception {
        registrar(ADMIN_UNO, 1, consentimiento("RECORDATORIOS_EMAIL", true, "FIRMA_PRESENCIAL", "hoja.pdf"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CANAL_SIN_DATOS"));
    }

    @Test
    void elTratamientoDeDatosNoActivaLosRecordatorios() throws Exception {
        registrar(ADMIN_UNO, 1, consentimiento("TRATAMIENTO_DATOS", true, "FIRMA_PRESENCIAL", "hoja.pdf"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aceptaRecordatorios").value(false))
                .andExpect(jsonPath("$.vigentes.TRATAMIENTO_DATOS").value(true));
    }

    @Test
    void soloAdminYRecepcionDelMismoConsultorio() throws Exception {
        mvc.perform(get(URL, 1).header(AUTORIZACION, bearer(DOCTORA_UNO)))
                .andExpect(status().isForbidden());
        mvc.perform(get(URL, 1).header(AUTORIZACION, bearer(ADMIN_DOS)))
                .andExpect(status().isNotFound());
        registrar(ADMIN_DOS, 1, consentimiento("RECORDATORIOS_WHATSAPP", true, "FORMULARIO_WEB", null))
                .andExpect(status().isNotFound());
    }
}
