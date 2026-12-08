package pe.agendaconsultorios.paciente;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import pe.agendaconsultorios.paciente.dto.PacienteRequest;

class PacienteRequestValidacionTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void iniciar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @Test
    void unPacienteCorrectoNoTieneErrores() {
        assertThat(validador.validate(paciente(TipoDocumento.DNI, "45678912", "987654321"))).isEmpty();
    }

    @Test
    void elDniDebeTenerOchoDigitos() {
        Set<ConstraintViolation<PacienteRequest>> errores =
                validador.validate(paciente(TipoDocumento.DNI, "4567891", "987654321"));

        assertThat(errores).singleElement().satisfies(error -> {
            assertThat(error.getPropertyPath()).hasToString("numeroDocumento");
            assertThat(error.getMessage()).contains("8 dígitos");
        });
    }

    @Test
    void elPasaporteAceptaLetras() {
        assertThat(validador.validate(paciente(TipoDocumento.PASAPORTE, "YA1234567", "987654321"))).isEmpty();
    }

    @Test
    void elTelefonoDebeSerCelularPeruano() {
        Set<ConstraintViolation<PacienteRequest>> errores =
                validador.validate(paciente(TipoDocumento.DNI, "45678912", "014567890"));

        assertThat(errores).singleElement()
                .satisfies(error -> assertThat(error.getPropertyPath()).hasToString("telefono"));
    }

    private static PacienteRequest paciente(TipoDocumento tipo, String documento, String telefono) {
        return new PacienteRequest("Carlos", "Ramírez Torres", tipo, documento, LocalDate.of(1988, 4, 15),
                Sexo.MASCULINO, telefono, "carlos@example.com", null, CanalNotificacion.WHATSAPP, null, null);
    }
}
