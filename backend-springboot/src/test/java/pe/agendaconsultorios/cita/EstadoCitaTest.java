package pe.agendaconsultorios.cita;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class EstadoCitaTest {

    @Test
    void pendienteSigueElDiagramaFhir() {
        assertThat(EstadoCita.PENDIENTE.siguientes()).containsExactlyInAnyOrder(
                EstadoCita.CONFIRMADA, EstadoCita.EN_ESPERA, EstadoCita.CANCELADA,
                EstadoCita.NO_ASISTIO, EstadoCita.REGISTRO_ERRONEO);
    }

    @Test
    void soloDesdeEnEsperaSePuedeAtender() {
        assertThat(EstadoCita.EN_ESPERA.puedeCambiarA(EstadoCita.ATENDIDA)).isTrue();
        assertThat(EstadoCita.PENDIENTE.puedeCambiarA(EstadoCita.ATENDIDA)).isFalse();
        assertThat(EstadoCita.CONFIRMADA.puedeCambiarA(EstadoCita.ATENDIDA)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = {"ATENDIDA", "CANCELADA", "NO_ASISTIO", "REGISTRO_ERRONEO"})
    void losEstadosFinalesNoCambian(EstadoCita estado) {
        assertThat(estado.siguientes()).isEmpty();
        assertThat(estado.esEditable()).isFalse();
    }

    @Test
    void losEstadosQueOcupanHorarioCoincidenConElTrigger() {
        assertThat(EstadoCita.OCUPAN_HORARIO).containsExactlyInAnyOrder(
                EstadoCita.PENDIENTE, EstadoCita.CONFIRMADA, EstadoCita.EN_ESPERA, EstadoCita.ATENDIDA);
    }

    @Test
    void cadaEstadoTieneSuCodigoFhir() {
        assertThat(EstadoCita.CONFIRMADA.codigoFhir()).isEqualTo("booked");
        assertThat(EstadoCita.NO_ASISTIO.codigoFhir()).isEqualTo("noshow");
        assertThat(EstadoCita.REGISTRO_ERRONEO.codigoFhir()).isEqualTo("entered-in-error");
    }
}
