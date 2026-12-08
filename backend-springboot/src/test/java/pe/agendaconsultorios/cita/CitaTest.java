package pe.agendaconsultorios.cita;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;

class CitaTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 11, 8, 30);

    @Test
    void confirmarRegistraCuandoYPorDonde() {
        Cita cita = new Cita();

        cita.confirmar(MedioConfirmacion.WHATSAPP, AHORA);

        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
        assertThat(cita.getConfirmadaEn()).isEqualTo(AHORA);
        assertThat(cita.getConfirmadaVia()).isEqualTo(MedioConfirmacion.WHATSAPP);
    }

    @Test
    void flujoCompletoHastaAtendida() {
        Cita cita = new Cita();
        cita.confirmar(MedioConfirmacion.TELEFONO, AHORA);
        cita.registrarLlegada(AHORA.plusMinutes(25));
        cita.marcarAtendida();

        assertThat(cita.getEstado()).isEqualTo(EstadoCita.ATENDIDA);
        assertThat(cita.getLlegadaEn()).isEqualTo(AHORA.plusMinutes(25));
    }

    @Test
    void cancelarGuardaQuienYPorQue() {
        Cita cita = new Cita();

        cita.cancelar(CanceladaPor.PACIENTE, "Viaje", AHORA);

        assertThat(cita.getEstado()).isEqualTo(EstadoCita.CANCELADA);
        assertThat(cita.getCanceladaEn()).isEqualTo(AHORA);
        assertThat(cita.getCanceladaPorTipo()).isEqualTo(CanceladaPor.PACIENTE);
        assertThat(cita.getMotivoCancelacion()).isEqualTo("Viaje");
    }

    @Test
    void unaCitaCanceladaNoSePuedeConfirmarNiEditar() {
        Cita cita = new Cita();
        cita.cancelar(CanceladaPor.CONSULTORIO, null, AHORA);

        assertThatThrownBy(() -> cita.confirmar(MedioConfirmacion.WHATSAPP, AHORA))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo(CodigosError.TRANSICION_INVALIDA);
        assertThatThrownBy(cita::verificarEditable)
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo(CodigosError.CITA_NO_EDITABLE);
    }
}
