package pe.agendaconsultorios.notificacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import pe.agendaconsultorios.paciente.CanalNotificacion;

class RecordatorioTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 14, 9, 0);
    private static final Duration BASE = Duration.ofMinutes(5);

    private static Recordatorio nuevo() {
        return Recordatorio.nuevo(null, TipoRecordatorio.RECORDATORIO_24H, CanalNotificacion.WHATSAPP,
                "+51987654321", "recordatorio_cita", AHORA);
    }

    @Test
    void laEsperaEntreReintentosSeDuplica() {
        Recordatorio recordatorio = nuevo();

        assertThat(recordatorio.registrarFallo("500", 3, BASE, AHORA)).isFalse();
        assertThat(recordatorio.getProximoIntentoEn()).isEqualTo(AHORA.plusMinutes(5));

        assertThat(recordatorio.registrarFallo("500", 3, BASE, AHORA)).isFalse();
        assertThat(recordatorio.getProximoIntentoEn()).isEqualTo(AHORA.plusMinutes(10));

        assertThat(recordatorio.registrarFallo("500", 3, BASE, AHORA)).isTrue();
        assertThat(recordatorio.getProximoIntentoEn()).isNull();
        assertThat(recordatorio.estaAgotado()).isTrue();
        assertThat(recordatorio.getIntentos()).isEqualTo(3);
    }

    @Test
    void unEnvioExitosoLimpiaElErrorAnterior() {
        Recordatorio recordatorio = nuevo();
        recordatorio.registrarFallo("timeout", 3, BASE, AHORA);

        recordatorio.marcarEnviado("wamid.1", AHORA.plusMinutes(5));

        assertThat(recordatorio.getEstado()).isEqualTo(EstadoRecordatorio.ENVIADO);
        assertThat(recordatorio.getUltimoError()).isNull();
        assertThat(recordatorio.getProximoIntentoEn()).isNull();
        assertThat(recordatorio.getIntentos()).isEqualTo(2);
    }

    @Test
    void losEstadosDeEntregaNoRetrocedenSiLleganDesordenados() {
        Recordatorio recordatorio = nuevo();
        recordatorio.marcarEnviado("wamid.1", AHORA);

        recordatorio.registrarEntrega(EstadoRecordatorio.LEIDO, AHORA.plusMinutes(2));
        recordatorio.registrarEntrega(EstadoRecordatorio.ENTREGADO, AHORA.plusMinutes(1));

        assertThat(recordatorio.getEstado()).isEqualTo(EstadoRecordatorio.LEIDO);
        assertThat(recordatorio.getLeidoEn()).isEqualTo(AHORA.plusMinutes(2));
        assertThat(recordatorio.getEntregadoEn()).isEqualTo(AHORA.plusMinutes(2));
    }

    @Test
    void elErrorSeRecortaAlLargoDeLaColumna() {
        Recordatorio recordatorio = nuevo();
        recordatorio.registrarFallo("x".repeat(800), 3, BASE, AHORA);

        assertThat(recordatorio.getUltimoError()).hasSize(Recordatorio.LARGO_ERROR);
    }

    @Test
    void tomaSoloElPrimerNombreParaElSaludo() {
        assertThat(RecordatorioService.primerNombre("María José")).isEqualTo("María");
        assertThat(RecordatorioService.primerNombre(" Carlos ")).isEqualTo("Carlos");
    }
}
