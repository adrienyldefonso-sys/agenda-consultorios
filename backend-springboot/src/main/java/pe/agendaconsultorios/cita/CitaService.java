package pe.agendaconsultorios.cita;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.agendaconsultorios.cita.dto.CitaActualizarRequest;
import pe.agendaconsultorios.cita.dto.CitaCancelarRequest;
import pe.agendaconsultorios.cita.dto.CitaConfirmarRequest;
import pe.agendaconsultorios.cita.dto.CitaCrearRequest;
import pe.agendaconsultorios.cita.dto.CitaFiltro;
import pe.agendaconsultorios.cita.dto.CitaReprogramarRequest;
import pe.agendaconsultorios.cita.dto.CitaResponse;
import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.RecursoNoEncontradoException;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.comun.tenant.ConsultorioActual;
import pe.agendaconsultorios.comun.web.PaginaResponse;
import pe.agendaconsultorios.disponibilidad.DisponibilidadService;
import pe.agendaconsultorios.doctor.Doctor;
import pe.agendaconsultorios.doctor.DoctorRepository;
import pe.agendaconsultorios.paciente.Paciente;
import pe.agendaconsultorios.paciente.PacienteRepository;
import pe.agendaconsultorios.servicio.Servicio;
import pe.agendaconsultorios.servicio.ServicioRepository;

/**
 * Reglas de la agenda: multi-consultorio, sin cruces, disponibilidad del doctor
 * y ciclo de vida FHIR de la cita.
 */
@Service
@Transactional
public class CitaService {

    /** Rango máximo de una consulta de calendario (un trimestre). */
    static final Duration RANGO_MAXIMO = Duration.ofDays(93);

    private final CitaRepository citas;
    private final PacienteRepository pacientes;
    private final DoctorRepository doctores;
    private final ServicioRepository servicios;
    private final DisponibilidadService disponibilidad;
    private final CitaMapper mapper;
    private final ConsultorioActual consultorioActual;
    private final Clock reloj;

    public CitaService(CitaRepository citas, PacienteRepository pacientes, DoctorRepository doctores,
            ServicioRepository servicios, DisponibilidadService disponibilidad, CitaMapper mapper,
            ConsultorioActual consultorioActual, Clock reloj) {
        this.citas = citas;
        this.pacientes = pacientes;
        this.doctores = doctores;
        this.servicios = servicios;
        this.disponibilidad = disponibilidad;
        this.mapper = mapper;
        this.consultorioActual = consultorioActual;
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------
    // Consultas
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PaginaResponse<CitaResponse> listar(CitaFiltro filtro, Pageable pageable) {
        if (filtro.desde() != null && filtro.hasta() != null) {
            if (!filtro.hasta().isAfter(filtro.desde())) {
                throw ReglaNegocioException.solicitudInvalida(CodigosError.RANGO_INVALIDO,
                        "'hasta' debe ser posterior a 'desde'.");
            }
            if (Duration.between(filtro.desde(), filtro.hasta()).compareTo(RANGO_MAXIMO) > 0) {
                throw ReglaNegocioException.solicitudInvalida(CodigosError.RANGO_INVALIDO,
                        "El rango de fechas no puede superar %d días.".formatted(RANGO_MAXIMO.toDays()));
            }
        }
        Specification<Cita> especificacion = Specification.allOf(
                CitaEspecificaciones.delConsultorio(consultorioActual.id()),
                CitaEspecificaciones.desde(filtro.desde()),
                CitaEspecificaciones.hasta(filtro.hasta()),
                CitaEspecificaciones.delDoctor(filtro.doctorId()),
                CitaEspecificaciones.delPaciente(filtro.pacienteId()),
                CitaEspecificaciones.conEstados(filtro.estados()));
        return PaginaResponse.de(citas.findAll(especificacion, pageable), mapper::aResponse);
    }

    @Transactional(readOnly = true)
    public CitaResponse obtener(Long id) {
        return mapper.aResponse(buscar(id));
    }

    // ------------------------------------------------------------------
    // Agenda
    // ------------------------------------------------------------------

    public CitaResponse crear(CitaCrearRequest request) {
        Long consultorioId = consultorioActual.id();
        Paciente paciente = pacientes.findByIdAndConsultorioIdAndEliminadoEnIsNull(request.pacienteId(), consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("el paciente", request.pacienteId()));
        Doctor doctor = doctorActivo(request.doctorId(), consultorioId);
        Servicio servicio = servicioActivo(request.servicioId(), consultorioId);

        LocalDateTime fin = calcularFin(request.inicio(), request.fin(), servicio, doctor);
        validarHorario(consultorioId, doctor, request.inicio(), fin, null, request.forzar());

        Cita cita = new Cita();
        cita.setConsultorioId(consultorioId);
        cita.setPaciente(paciente);
        cita.setDoctor(doctor);
        cita.setServicio(servicio);
        cita.setInicio(request.inicio());
        cita.setFin(fin);
        cita.setMotivo(request.motivo());
        cita.setNotas(request.notas());
        if (request.origen() != null) {
            cita.setOrigen(request.origen());
        }
        return mapper.aResponse(citas.saveAndFlush(cita));
    }

    public CitaResponse actualizar(Long id, CitaActualizarRequest request) {
        Cita cita = buscar(id);
        cita.verificarEditable();
        if (!request.version().equals(cita.getVersion())) {
            throw ReglaNegocioException.conflicto(CodigosError.CONFLICTO_DE_VERSION,
                    "Otro usuario modificó esta cita mientras la editabas. Vuelve a cargarla e intenta de nuevo.");
        }
        Long consultorioId = cita.getConsultorioId();
        Doctor doctor = doctorActivo(request.doctorId(), consultorioId);
        Servicio servicio = servicioActivo(request.servicioId(), consultorioId);
        LocalDateTime fin = calcularFin(request.inicio(), request.fin(), servicio, doctor);
        validarHorario(consultorioId, doctor, request.inicio(), fin, cita.getId(), request.forzar());

        cita.setDoctor(doctor);
        cita.setServicio(servicio);
        cita.setInicio(request.inicio());
        cita.setFin(fin);
        cita.setMotivo(request.motivo());
        cita.setNotas(request.notas());
        return mapper.aResponse(citas.saveAndFlush(cita));
    }

    /**
     * Cancela la cita original y crea una nueva enlazada (FHIR previousAppointment).
     * Primero se cancela, así el horario original queda libre por si la nueva lo reutiliza en parte.
     */
    public CitaResponse reprogramar(Long id, CitaReprogramarRequest request) {
        Cita original = buscar(id);
        original.verificarEditable();
        Long consultorioId = original.getConsultorioId();

        Doctor doctor = request.doctorId() == null
                ? original.getDoctor()
                : doctorActivo(request.doctorId(), consultorioId);
        Duration duracion = Duration.between(original.getInicio(), original.getFin());
        LocalDateTime fin = request.fin() != null ? request.fin() : request.inicio().plus(duracion);

        CanceladaPor solicitadaPor = request.solicitadaPor() != null ? request.solicitadaPor() : CanceladaPor.PACIENTE;
        String motivo = request.motivo() != null ? request.motivo() : "Reprogramada";
        LocalDateTime ahora = ahora();
        original.cancelar(solicitadaPor, motivo, ahora);
        citas.saveAndFlush(original);

        validarHorario(consultorioId, doctor, request.inicio(), fin, null, request.forzar());

        Cita nueva = new Cita();
        nueva.setConsultorioId(consultorioId);
        nueva.setPaciente(original.getPaciente());
        nueva.setDoctor(doctor);
        nueva.setServicio(original.getServicio());
        nueva.setInicio(request.inicio());
        nueva.setFin(fin);
        nueva.setMotivo(original.getMotivo());
        nueva.setNotas(original.getNotas());
        nueva.setOrigen(original.getOrigen());
        nueva.setCitaAnteriorId(original.getId());
        return mapper.aResponse(citas.saveAndFlush(nueva));
    }

    // ------------------------------------------------------------------
    // Cambios de estado
    // ------------------------------------------------------------------

    public CitaResponse confirmar(Long id, CitaConfirmarRequest request) {
        Cita cita = buscar(id);
        cita.confirmar(request.via(), ahora());
        return guardar(cita);
    }

    public CitaResponse registrarLlegada(Long id) {
        Cita cita = buscar(id);
        cita.registrarLlegada(ahora());
        return guardar(cita);
    }

    public CitaResponse marcarAtendida(Long id) {
        Cita cita = buscar(id);
        cita.marcarAtendida();
        return guardar(cita);
    }

    public CitaResponse cancelar(Long id, CitaCancelarRequest request) {
        Cita cita = buscar(id);
        cita.cancelar(request.canceladaPor(), request.motivo(), ahora());
        return guardar(cita);
    }

    public CitaResponse marcarNoAsistio(Long id) {
        Cita cita = buscar(id);
        if (cita.getInicio().isAfter(ahora())) {
            throw ReglaNegocioException.conflicto(CodigosError.TRANSICION_INVALIDA,
                    "No se puede marcar inasistencia antes de la hora de la cita.");
        }
        cita.marcarNoAsistio();
        return guardar(cita);
    }

    /** Equivalente al borrado de una cita: queda en la base pero no cuenta en listas ni reportes. */
    public CitaResponse marcarRegistroErroneo(Long id) {
        Cita cita = buscar(id);
        cita.marcarRegistroErroneo();
        return guardar(cita);
    }

    // ------------------------------------------------------------------

    private Cita buscar(Long id) {
        return citas.findByIdAndConsultorioId(id, consultorioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("la cita", id));
    }

    private CitaResponse guardar(Cita cita) {
        return mapper.aResponse(citas.saveAndFlush(cita));
    }

    private Doctor doctorActivo(Long doctorId, Long consultorioId) {
        Doctor doctor = doctores.findByIdAndConsultorioIdAndEliminadoEnIsNull(doctorId, consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("el doctor", doctorId));
        if (!doctor.isActivo()) {
            throw ReglaNegocioException.noProcesable(CodigosError.DOCTOR_INACTIVO,
                    "El doctor %s está inactivo y no puede recibir citas.".formatted(doctor.getNombreCompleto()));
        }
        return doctor;
    }

    private Servicio servicioActivo(Long servicioId, Long consultorioId) {
        if (servicioId == null) {
            return null;
        }
        Servicio servicio = servicios.findByIdAndConsultorioId(servicioId, consultorioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("el servicio", servicioId));
        if (!servicio.isActivo()) {
            throw ReglaNegocioException.noProcesable(CodigosError.SERVICIO_INACTIVO,
                    "El servicio %s ya no se ofrece.".formatted(servicio.getNombre()));
        }
        return servicio;
    }

    private static LocalDateTime calcularFin(LocalDateTime inicio, LocalDateTime fin, Servicio servicio, Doctor doctor) {
        if (fin != null) {
            return fin;
        }
        int minutos = servicio != null ? servicio.getDuracionMin() : doctor.getDuracionCitaMin();
        return inicio.plusMinutes(minutos);
    }

    /**
     * Orden de validación: rango → fecha futura → cruce con otra cita (nunca se permite)
     * → disponibilidad (se puede forzar como sobrecupo).
     */
    private void validarHorario(Long consultorioId, Doctor doctor, LocalDateTime inicio, LocalDateTime fin,
            Long excluirCitaId, boolean forzar) {
        if (!fin.isAfter(inicio)) {
            throw ReglaNegocioException.solicitudInvalida(CodigosError.RANGO_INVALIDO,
                    "La hora de fin debe ser posterior a la de inicio.");
        }
        if (Duration.between(inicio, fin).toMinutes() > 480) {
            throw ReglaNegocioException.solicitudInvalida(CodigosError.RANGO_INVALIDO,
                    "Una cita no puede durar más de 8 horas.");
        }
        if (!inicio.isAfter(ahora())) {
            throw ReglaNegocioException.noProcesable(CodigosError.FECHA_EN_PASADO,
                    "No se puede agendar una cita en una fecha u hora que ya pasó.");
        }
        if (citas.existeCruce(doctor.getId(), inicio, fin, excluirCitaId)) {
            throw ReglaNegocioException.conflicto(CodigosError.CITA_CRUZADA,
                    "El doctor %s ya tiene una cita en ese horario.".formatted(doctor.getNombreCompleto()));
        }
        List<String> motivos = disponibilidad.motivosNoDisponible(consultorioId, doctor.getId(), inicio, fin);
        if (!motivos.isEmpty() && !forzar) {
            throw new ReglaNegocioException(HttpStatus.UNPROCESSABLE_CONTENT, CodigosError.FUERA_DE_DISPONIBILIDAD,
                    "El horario no está disponible. Si es un sobrecupo autorizado, envía forzarFueraDeHorario = true.",
                    Map.of("motivos", motivos));
        }
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }
}
