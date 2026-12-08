package pe.agendaconsultorios.cita;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Spy;
import org.mapstruct.factory.Mappers;
import org.springframework.http.HttpStatus;

import pe.agendaconsultorios.cita.dto.CitaCrearRequest;
import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.comun.tenant.ConsultorioActual;
import pe.agendaconsultorios.disponibilidad.DisponibilidadService;
import pe.agendaconsultorios.doctor.Doctor;
import pe.agendaconsultorios.doctor.DoctorRepository;
import pe.agendaconsultorios.paciente.Paciente;
import pe.agendaconsultorios.paciente.PacienteRepository;
import pe.agendaconsultorios.servicio.Servicio;
import pe.agendaconsultorios.servicio.ServicioRepository;
import pe.agendaconsultorios.auditoria.AuditoriaService;
import pe.agendaconsultorios.seguridad.Rol;
import pe.agendaconsultorios.seguridad.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    /** Lunes 11/01/2027 a las 08:00 en Lima. */
    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 11, 8, 0);
    private static final Long CONSULTORIO = 1L;

    @Mock private CitaRepository citas;
    @Mock private PacienteRepository pacientes;
    @Mock private DoctorRepository doctores;
    @Mock private ServicioRepository servicios;
    @Mock private DisponibilidadService disponibilidad;
    @Mock private AuditoriaService auditoria;
    @Spy private CitaMapper mapper = Mappers.getMapper(CitaMapper.class);

    private CitaService service;
    private Doctor doctor;

    @BeforeEach
    void preparar() {
        ConsultorioActual consultorio = () -> CONSULTORIO;
        Clock reloj = Clock.fixed(AHORA.atZone(LIMA).toInstant(), LIMA);
        service = new CitaService(citas, pacientes, doctores, servicios, disponibilidad, mapper, consultorio,
                recepcion(), auditoria, reloj);

        doctor = new Doctor();
        doctor.setId(1L);
        doctor.setConsultorioId(CONSULTORIO);
        doctor.setNombres("Rosa");
        doctor.setApellidos("Quispe");
        doctor.setDuracionCitaMin(30);
        doctor.setActivo(true);

        Paciente paciente = new Paciente();
        paciente.setId(1L);
        paciente.setNombres("Carlos");
        paciente.setApellidos("Ramírez");

        when(pacientes.findByIdAndConsultorioIdAndEliminadoEnIsNull(1L, CONSULTORIO)).thenReturn(Optional.of(paciente));
        when(doctores.findByIdAndConsultorioIdAndEliminadoEnIsNull(1L, CONSULTORIO)).thenReturn(Optional.of(doctor));
    }

    @Test
    void sinFinUsaLaDuracionDelServicio() {
        Servicio limpieza = new Servicio();
        limpieza.setId(3L);
        limpieza.setDuracionMin(45);
        limpieza.setActivo(true);
        when(servicios.findByIdAndConsultorioId(3L, CONSULTORIO)).thenReturn(Optional.of(limpieza));
        when(citas.saveAndFlush(any(Cita.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        service.crear(solicitud(3L, AHORA.plusHours(2), null, false));

        ArgumentCaptor<Cita> guardada = ArgumentCaptor.forClass(Cita.class);
        verify(citas).saveAndFlush(guardada.capture());
        assertThat(guardada.getValue().getFin()).isEqualTo(AHORA.plusHours(2).plusMinutes(45));
        assertThat(guardada.getValue().getConsultorioId()).isEqualTo(CONSULTORIO);
        assertThat(guardada.getValue().getEstado()).isEqualTo(EstadoCita.PENDIENTE);
    }

    @Test
    void sinServicioUsaLaDuracionDelDoctor() {
        when(citas.saveAndFlush(any(Cita.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        var respuesta = service.crear(solicitud(null, AHORA.plusHours(1), null, false));

        assertThat(respuesta.fin()).isEqualTo(AHORA.plusHours(1).plusMinutes(30));
        assertThat(respuesta.estadoFhir()).isEqualTo("pending");
    }

    @Test
    void rechazaUnaCitaEnElPasado() {
        assertThatThrownBy(() -> service.crear(solicitud(null, AHORA.minusMinutes(1), null, false)))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo(CodigosError.FECHA_EN_PASADO);
        verify(citas, never()).saveAndFlush(any());
    }

    @Test
    void rechazaFinAnteriorAlInicio() {
        LocalDateTime inicio = AHORA.plusHours(1);
        assertThatThrownBy(() -> service.crear(solicitud(null, inicio, inicio.minusMinutes(5), false)))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo(CodigosError.RANGO_INVALIDO);
    }

    @Test
    void rechazaUnCruceAunqueSeFuerce() {
        LocalDateTime inicio = AHORA.plusHours(1);
        when(citas.existeCruce(eq(1L), eq(inicio), any(), eq(null))).thenReturn(true);

        assertThatThrownBy(() -> service.crear(solicitud(null, inicio, null, true)))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(error -> {
                    ReglaNegocioException regla = (ReglaNegocioException) error;
                    assertThat(regla.getCodigo()).isEqualTo(CodigosError.CITA_CRUZADA);
                    assertThat(regla.getEstado()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    void fueraDeHorarioDevuelveLosMotivos() {
        LocalDateTime inicio = AHORA.plusHours(12);
        when(disponibilidad.motivosNoDisponible(eq(CONSULTORIO), eq(1L), eq(inicio), any()))
                .thenReturn(List.of("Fuera del horario de atención del doctor el lunes (09:00-13:00)."));

        assertThatThrownBy(() -> service.crear(solicitud(null, inicio, null, false)))
                .isInstanceOf(ReglaNegocioException.class)
                .satisfies(error -> {
                    ReglaNegocioException regla = (ReglaNegocioException) error;
                    assertThat(regla.getCodigo()).isEqualTo(CodigosError.FUERA_DE_DISPONIBILIDAD);
                    assertThat(regla.getEstado()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
                    assertThat(regla.getPropiedades()).containsKey("motivos");
                });
    }

    @Test
    void unSobrecupoAutorizadoSeRegistraFueraDeHorario() {
        LocalDateTime inicio = AHORA.plusHours(12);
        when(disponibilidad.motivosNoDisponible(eq(CONSULTORIO), eq(1L), eq(inicio), any()))
                .thenReturn(List.of("Fuera del horario de atención del doctor el lunes (09:00-13:00)."));
        when(citas.saveAndFlush(any(Cita.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        var respuesta = service.crear(solicitud(null, inicio, null, true));

        assertThat(respuesta.inicio()).isEqualTo(inicio);
    }

    @Test
    void unDoctorInactivoNoRecibeCitas() {
        doctor.setActivo(false);

        assertThatThrownBy(() -> service.crear(solicitud(null, AHORA.plusHours(1), null, false)))
                .isInstanceOf(ReglaNegocioException.class)
                .extracting("codigo").isEqualTo(CodigosError.DOCTOR_INACTIVO);
    }

    /** Sesión de recepción: ve la agenda de todos los doctores. */
    private static UsuarioActual recepcion() {
        return new UsuarioActual() {
            @Override
            public Optional<Long> idUsuario() {
                return Optional.of(2L);
            }

            @Override
            public Rol rol() {
                return Rol.RECEPCION;
            }

            @Override
            public Optional<Long> doctorId() {
                return Optional.empty();
            }
        };
    }

    private static CitaCrearRequest solicitud(Long servicioId, LocalDateTime inicio, LocalDateTime fin, boolean forzar) {
        return new CitaCrearRequest(1L, 1L, servicioId, inicio, fin, "Control", null, null, forzar);
    }
}
