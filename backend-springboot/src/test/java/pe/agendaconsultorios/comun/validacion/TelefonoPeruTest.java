package pe.agendaconsultorios.comun.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TelefonoPeruTest {

    @ParameterizedTest
    @ValueSource(strings = {"987654321", "987 654 321", "987-654-321", "51987654321", "+51987654321",
            "+51 987 654 321", "0051987654321", "(+51) 987.654.321"})
    void normalizaFormatosHabituales(String telefono) {
        assertThat(TelefonoPeru.normalizar(telefono)).isEqualTo("+51987654321");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "887654321", "014567890", "+1987654321", "9876543210", "+5198765432a"})
    void rechazaLoQueNoEsCelularPeruano(String telefono) {
        assertThat(TelefonoPeru.normalizar(telefono)).isNull();
        assertThat(TelefonoPeru.esValido(telefono)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void nuloOVacioNoEsValido(String telefono) {
        assertThat(TelefonoPeru.esValido(telefono)).isFalse();
    }
}
