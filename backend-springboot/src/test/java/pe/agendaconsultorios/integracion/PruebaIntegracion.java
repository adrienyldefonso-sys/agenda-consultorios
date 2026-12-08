package pe.agendaconsultorios.integracion;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Base de las pruebas de integración: levanta un MySQL 8.0 real en Docker (Testcontainers),
 * Flyway aplica V1 y V2 desde database-mysql/migraciones e Hibernate valida el esquema.
 *
 * <p>Si Docker no está disponible, estas pruebas se omiten (no fallan).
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

    static {
        MYSQL.start();
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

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
