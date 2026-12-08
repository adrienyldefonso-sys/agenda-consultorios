package pe.agendaconsultorios.integracion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import pe.agendaconsultorios.comun.error.ErroresSql;

class CitaIntegracionTest extends PruebaIntegracion {

    @Test
    void cicloDeVidaCompletoSegunFhir() throws Exception {
        long id = crearCita(diaLaborable().atTime(9, 0), 1);

        accion(id, "confirmar", "{\"via\":\"WHATSAPP\"}")
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"))
                .andExpect(jsonPath("$.estadoFhir").value("booked"))
                .andExpect(jsonPath("$.confirmadaEn").isNotEmpty());
        accion(id, "llegada", null).andExpect(jsonPath("$.estado").value("EN_ESPERA"));
        accion(id, "atender", null).andExpect(jsonPath("$.estado").value("ATENDIDA"));
        accion(id, "cancelar", "{\"canceladaPor\":\"PACIENTE\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TRANSICION_INVALIDA"));
    }

    @Test
    void laDuracionSaleDelServicio() throws Exception {
        LocalDateTime inicio = diaLaborable().atTime(10, 0);
        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pacienteId":1,"doctorId":1,"servicioId":2,"inicio":"%s"}""".formatted(inicio)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fin").value(inicio.plusMinutes(45).toString() + ":00"))
                .andExpect(jsonPath("$.servicio.nombre").value("Limpieza dental"));
    }

    @Test
    void rechazaCitasCruzadasDelMismoDoctor() throws Exception {
        LocalDateTime inicio = diaLaborable().atTime(9, 0);
        crearCita(inicio, 1);

        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(inicio.plusMinutes(15), 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CITA_CRUZADA"));

        // Justo al terminar la anterior sí se puede: los rangos son [inicio, fin)
        crearCita(inicio.plusMinutes(30), 1);
    }

    @Test
    void elTriggerDeLaBaseBloqueaCrucesAunqueElBackendNoLosRevise() {
        LocalDateTime inicio = diaLaborable().atTime(11, 0);
        String insertar = """
                INSERT INTO citas (consultorio_id, doctor_id, paciente_id, fecha_hora_inicio, fecha_hora_fin)
                VALUES (1, 1, 1, ?, ?)""";
        jdbc.update(insertar, inicio, inicio.plusMinutes(30));

        assertThatThrownBy(() -> jdbc.update(insertar, inicio.plusMinutes(10), inicio.plusMinutes(40)))
                .satisfies(error -> assertThat(ErroresSql.esCitaCruzada(error)).isTrue());
    }

    @Test
    void unaCitaCanceladaLiberaElHorario() throws Exception {
        LocalDateTime inicio = diaLaborable().atTime(15, 0);
        long id = crearCita(inicio, 1);
        accion(id, "cancelar", "{\"canceladaPor\":\"PACIENTE\",\"motivo\":\"Viaje\"}")
                .andExpect(jsonPath("$.canceladaPorTipo").value("PACIENTE"));

        crearCita(inicio, 1);
    }

    @Test
    void fueraDeHorarioPideAutorizacionDeSobrecupo() throws Exception {
        LocalDateTime noche = diaLaborable().atTime(21, 0);

        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(cita(noche, 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("FUERA_DE_DISPONIBILIDAD"))
                .andExpect(jsonPath("$.motivos[0]").value(org.hamcrest.Matchers.startsWith("Fuera del horario")));

        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cita(noche, 1).replace("}", ",\"forzarFueraDeHorario\":true}")))
                .andExpect(status().isCreated());
    }

    @Test
    void respetaFeriadosYBloqueosDelConsultorio() throws Exception {
        LocalDate dia = diaLaborable();
        jdbc.update("INSERT INTO feriados (consultorio_id, fecha, nombre) VALUES (1, ?, 'Aniversario')", dia);

        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(cita(dia.atTime(9, 0), 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.motivos[0]").value(org.hamcrest.Matchers.containsString("Aniversario")));

        LocalDate otroDia = dia.plusDays(1);
        jdbc.update("""
                INSERT INTO bloqueos_agenda (consultorio_id, doctor_id, inicio, fin, tipo, descripcion)
                VALUES (1, NULL, ?, ?, 'MANTENIMIENTO', 'Fumigación')""",
                otroDia.atTime(13, 0), otroDia.atTime(15, 0));

        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(cita(otroDia.atTime(14, 0), 1)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.motivos[0]").value(org.hamcrest.Matchers.containsString("Fumigación")));
    }

    @Test
    void reprogramarCancelaLaOriginalYEnlazaLaNueva() throws Exception {
        LocalDateTime inicio = diaLaborable().atTime(9, 0);
        long original = crearCita(inicio, 1);

        String respuesta = mvc.perform(post("/api/v1/citas/{id}/reprogramar", original)
                        .header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"%s\"}".formatted(inicio.plusMinutes(15))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.citaAnteriorId").value(original))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Integer>read(respuesta, "$.id")).isNotEqualTo((int) original);

        mvc.perform(get("/api/v1/citas/{id}", original).header(AUTORIZACION, bearer(ADMIN_UNO)))
                .andExpect(jsonPath("$.estado").value("CANCELADA"))
                .andExpect(jsonPath("$.motivoCancelacion").value("Reprogramada"));
    }

    @Test
    void noSeMezclanDatosDeOtroConsultorio() throws Exception {
        // Paciente 2 y doctor 2 son del consultorio 2
        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pacienteId\":2,\"doctorId\":1,\"inicio\":\"%s\"}"
                                .formatted(diaLaborable().atTime(9, 0))))
                .andExpect(status().isNotFound());

        long id = crearCita(diaLaborable().atTime(9, 0), 1);
        mvc.perform(get("/api/v1/citas/{id}", id).header(AUTORIZACION, bearer(ADMIN_DOS)))
                .andExpect(status().isNotFound());
    }

    @Test
    void lasCitasErroneasNoAparecenEnLaLista() throws Exception {
        LocalDate dia = diaLaborable();
        long id = crearCita(dia.atTime(9, 0), 1);
        crearCita(dia.atTime(10, 0), 1);
        accion(id, "registro-erroneo", null).andExpect(jsonPath("$.estadoFhir").value("entered-in-error"));

        mvc.perform(get("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .param("desde", dia.atStartOfDay().toString())
                        .param("hasta", dia.plusDays(1).atStartOfDay().toString()))
                .andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .param("estado", "REGISTRO_ERRONEO"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void noSePuedeEliminarUnPacienteConCitasPendientes() throws Exception {
        crearCita(diaLaborable().atTime(9, 0), 1);

        mvc.perform(delete("/api/v1/pacientes/1").header(AUTORIZACION, bearer(ADMIN_UNO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PACIENTE_CON_CITAS_FUTURAS"));
    }

    // ------------------------------------------------------------------

    @Test
    void unDoctorSoloVeYAtiendeSuPropiaAgenda() throws Exception {
        LocalDate dia = diaLaborable();
        long propia = crearCita(dia.atTime(9, 0), 1);
        long ajena = crearCitaDe(dia.atTime(9, 0), 3);

        mvc.perform(get("/api/v1/citas").header(AUTORIZACION, bearer(DOCTORA_UNO))
                        .param("doctorId", "3"))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(propia));
        mvc.perform(get("/api/v1/citas/{id}", ajena).header(AUTORIZACION, bearer(DOCTORA_UNO)))
                .andExpect(status().isNotFound());

        accion(propia, "llegada", null).andExpect(status().isOk());
        mvc.perform(post("/api/v1/citas/{id}/atender", propia).header(AUTORIZACION, bearer(DOCTORA_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ATENDIDA"));
    }

    @Test
    void cadaRolSoloHaceLoQueLeCorresponde() throws Exception {
        long id = crearCita(diaLaborable().atTime(9, 0), 1);

        mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(DOCTORA_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(cita(diaLaborable().atTime(11, 0), 1)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/citas/{id}/atender", id).header(AUTORIZACION, bearer(RECEPCION_UNO)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/citas/{id}/registro-erroneo", id).header(AUTORIZACION, bearer(RECEPCION_UNO)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/citas/{id}/confirmar", id).header(AUTORIZACION, bearer(RECEPCION_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"via\":\"TELEFONO\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void losCambiosDeEstadoQuedanAuditados() throws Exception {
        long id = crearCita(diaLaborable().atTime(9, 0), 1);
        accion(id, "confirmar", "{\"via\":\"WHATSAPP\"}").andExpect(status().isOk());

        String cambios = jdbc.queryForObject("""
                SELECT cambios FROM auditoria
                 WHERE entidad = 'citas' AND entidad_id = ? AND accion = 'ACTUALIZAR'""", String.class, id);
        assertThat(cambios).contains("PENDIENTE").contains("CONFIRMADA");
    }

    private long crearCitaDe(LocalDateTime inicio, long doctorId) throws Exception {
        String respuesta = mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(ADMIN_UNO))
                        .contentType(MediaType.APPLICATION_JSON).content(cita(inicio, doctorId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Integer>read(respuesta, "$.id").longValue();
    }

    private long crearCita(LocalDateTime inicio, long consultorioId) throws Exception {
        String respuesta = mvc.perform(post("/api/v1/citas").header(AUTORIZACION, bearer(consultorioId == 1 ? ADMIN_UNO : ADMIN_DOS))
                        .contentType(MediaType.APPLICATION_JSON).content(cita(inicio, 1)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Integer>read(respuesta, "$.id").longValue();
    }

    private ResultActions accion(long id, String accion, String cuerpo) throws Exception {
        var solicitud = post("/api/v1/citas/{id}/{accion}", id, accion).header(AUTORIZACION, bearer(ADMIN_UNO));
        if (cuerpo != null) {
            solicitud.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        }
        return mvc.perform(solicitud);
    }

    private static String cita(LocalDateTime inicio, long doctorId) {
        return "{\"pacienteId\":1,\"doctorId\":%d,\"inicio\":\"%s\"}".formatted(doctorId, inicio);
    }
}
