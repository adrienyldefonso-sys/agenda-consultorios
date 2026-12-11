package pe.agendaconsultorios.integracion;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpHeaders;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.testcontainers.mysql.MySQLContainer;

import pe.agendaconsultorios.doctor.Doctor;
import pe.agendaconsultorios.doctor.DoctorRepository;
import pe.agendaconsultorios.seguridad.TokenService;
import pe.agendaconsultorios.seguridad.Usuario;
import pe.agendaconsultorios.seguridad.UsuarioRepository;

/**
 * Base de las pruebas de integración: levanta un MySQL 8.0 real en Docker (Testcontainers),
 * Flyway aplica las migraciones de database-mysql/migraciones e Hibernate valida el esquema.
 * Las APIs de WhatsApp y Telegram se simulan con WireMock (un servidor HTTP local).
 *
 * <p>Si Docker no está disponible, estas pruebas se omiten (no fallan).
 *
 * <p>Usuarios de datos-prueba.sql (contraseña Demo1234!): 1 = ADMIN del consultorio 1,
 * 2 = RECEPCION del 1, 3 = DOCTOR del 1 (ficha de doctor 1), 4 = ADMIN del consultorio 2.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Sql(scripts = "/datos-prueba.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
abstract class PruebaIntegracion {

    /** Un solo contenedor para todas las clases de prueba (se reutiliza el contexto de Spring). */
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0")
            .withCommand(
                    "--character-set-server=utf8mb4",
                    "--collation-server=utf8mb4_unicode_ci",
                    "--default-time-zone=-05:00",
                    "--log-bin-trust-function-creators=1");

    /** Simula graph.facebook.com y api.telegram.org; lo comparten todas las clases de prueba. */
    static final WireMockServer APIS_EXTERNAS = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        MYSQL.start();
        APIS_EXTERNAS.start();
    }

    @DynamicPropertySource
    static void apisExternas(DynamicPropertyRegistry propiedades) {
        propiedades.add("agenda.notificaciones.whatsapp.url-api", APIS_EXTERNAS::baseUrl);
        propiedades.add("agenda.notificaciones.telegram.url-api", APIS_EXTERNAS::baseUrl);
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private DoctorRepository doctores;

    protected static final String AUTORIZACION = HttpHeaders.AUTHORIZATION;
    protected static final long ADMIN_UNO = 1;
    protected static final long RECEPCION_UNO = 2;
    protected static final long DOCTORA_UNO = 3;
    protected static final long ADMIN_DOS = 4;

    /** Cabecera Authorization con un JWT válido del usuario indicado (sin pasar por el login). */
    protected String bearer(long usuarioId) {
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow();
        Long doctorId = doctores.findByUsuarioIdAndEliminadoEnIsNull(usuarioId).map(Doctor::getId).orElse(null);
        return "Bearer " + tokenService.emitirAcceso(usuario, doctorId);
    }

    /** Hora actual de Lima, como la guarda la base (sin fracciones de segundo). */
    protected static LocalDateTime ahoraEnLima() {
        return LocalDateTime.now(ZoneId.of("America/Lima")).withNano(0);
    }

    /** Inserta una cita PENDIENTE de 30 minutos del paciente 1 con la doctora 1 y devuelve su id. */
    protected long citaDentroDe(Duration tiempo) {
        LocalDateTime inicio = ahoraEnLima().plus(tiempo);
        jdbc.update("""
                INSERT INTO citas (consultorio_id, doctor_id, paciente_id, fecha_hora_inicio, fecha_hora_fin)
                VALUES (1, 1, 1, ?, ?)""", inicio, inicio.plusMinutes(30));
        return jdbc.queryForObject("SELECT MAX(id) FROM citas", Long.class);
    }

    /** Registra en la base el consentimiento del paciente, como lo haría el endpoint. */
    protected void consentir(long pacienteId, String tipo) {
        jdbc.update("""
                INSERT INTO consentimientos (paciente_id, tipo, otorgado, medio, version_texto, evidencia)
                VALUES (?, ?, TRUE, 'FIRMA_PRESENCIAL', '2026-12', 'prueba.pdf')""", pacienteId, tipo);
        jdbc.update("UPDATE pacientes SET acepta_recordatorios = TRUE WHERE id = ?", pacienteId);
    }

    /** Primer día desde dentro de 30 días que no es feriado nacional. */
    protected LocalDate diaLaborable() {
        List<LocalDate> feriados = jdbc.queryForList(
                "SELECT fecha FROM feriados WHERE consultorio_id IS NULL", LocalDate.class);
        LocalDate dia = LocalDate.now().plusDays(30);
        while (feriados.contains(dia)) {
            dia = dia.plusDays(1);
        }
        return dia;
    }
}
