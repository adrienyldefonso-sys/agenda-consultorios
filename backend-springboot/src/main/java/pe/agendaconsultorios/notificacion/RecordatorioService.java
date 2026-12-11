package pe.agendaconsultorios.notificacion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import pe.agendaconsultorios.cita.Cita;
import pe.agendaconsultorios.cita.CitaRepository;
import pe.agendaconsultorios.cita.EstadoCita;
import pe.agendaconsultorios.comun.error.RecursoNoEncontradoException;
import pe.agendaconsultorios.comun.tenant.ConsultorioActual;
import pe.agendaconsultorios.consentimiento.ConsentimientoService;
import pe.agendaconsultorios.consultorio.Consultorio;
import pe.agendaconsultorios.consultorio.ConsultorioRepository;
import pe.agendaconsultorios.notificacion.canal.CanalEnvio;
import pe.agendaconsultorios.notificacion.canal.EnvioFallidoException;
import pe.agendaconsultorios.notificacion.canal.MensajeRecordatorio;
import pe.agendaconsultorios.notificacion.dto.RecordatorioResponse;
import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Paciente;

/**
 * Programa y envía los recordatorios de 24 horas.
 *
 * <ol>
 *   <li>{@link #programar()} crea un recordatorio por cada cita activa que entra en la ventana,
 *       por el canal preferido del paciente si tiene consentimiento vigente y el dato de contacto.</li>
 *   <li>{@link #enviarPendientes()} envía los pendientes y los reintentos que ya tocan. Cada
 *       recordatorio va en su propia transacción: si uno falla, los demás siguen.</li>
 *   <li>Si un canal agota sus intentos, se programa el mismo recordatorio por el siguiente
 *       canal permitido (respaldo).</li>
 * </ol>
 */
@Service
public class RecordatorioService {

    private static final Logger log = LoggerFactory.getLogger(RecordatorioService.class);
    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES_PE);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", ES_PE);
    /** Orden de respaldo después del canal preferido. */
    private static final List<CanalNotificacion> ORDEN_RESPALDO =
            List.of(CanalNotificacion.WHATSAPP, CanalNotificacion.EMAIL, CanalNotificacion.TELEGRAM);

    private final RecordatorioRepository recordatorios;
    private final CitaRepository citas;
    private final ConsultorioRepository consultorios;
    private final ConsentimientoService consentimientos;
    private final ConsultorioActual consultorioActual;
    private final Map<CanalNotificacion, CanalEnvio> canales = new EnumMap<>(CanalNotificacion.class);
    private final PropiedadesNotificaciones propiedades;
    private final TransactionTemplate transaccion;
    private final Clock reloj;

    public RecordatorioService(RecordatorioRepository recordatorios, CitaRepository citas,
            ConsultorioRepository consultorios, ConsentimientoService consentimientos,
            ConsultorioActual consultorioActual, List<CanalEnvio> canales, PropiedadesNotificaciones propiedades,
            PlatformTransactionManager transacciones, Clock reloj) {
        this.recordatorios = recordatorios;
        this.citas = citas;
        this.consultorios = consultorios;
        this.consentimientos = consentimientos;
        this.consultorioActual = consultorioActual;
        canales.forEach(canal -> this.canales.put(canal.canal(), canal));
        this.propiedades = propiedades;
        this.transaccion = new TransactionTemplate(transacciones);
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------
    // 1. Programar
    // ------------------------------------------------------------------

    /** Crea los recordatorios de las citas que entran en la ventana. Devuelve cuántos creó. */
    @Transactional
    public int programar() {
        LocalDateTime ahora = ahora();
        int creados = 0;
        for (Cita cita : citas.paraRecordar(ahora, ahora.plus(propiedades.anticipacion()))) {
            Optional<Recordatorio> nuevo = crearPorPrimerCanalPermitido(cita, Set.of(), ahora);
            if (nuevo.isPresent()) {
                creados++;
            } else {
                log.debug("La cita {} no tiene un canal permitido para recordatorios", cita.getId());
            }
        }
        if (creados > 0) {
            log.info("Recordatorios programados: {}", creados);
        }
        return creados;
    }

    // ------------------------------------------------------------------
    // 2. Enviar
    // ------------------------------------------------------------------

    /**
     * Envía los recordatorios pendientes y los reintentos que ya tocan. Hace una segunda
     * pasada para los respaldos creados en la primera, así no esperan a la siguiente vuelta.
     */
    public int enviarPendientes() {
        Set<Long> procesados = new HashSet<>();
        int enviados = 0;
        for (int pasada = 0; pasada < 2; pasada++) {
            List<Long> ids = recordatorios.idsPorEnviar(ahora()).stream().filter(procesados::add).toList();
            if (ids.isEmpty()) {
                break;
            }
            for (Long id : ids) {
                if (Boolean.TRUE.equals(transaccion.execute(estado -> enviar(id)))) {
                    enviados++;
                }
            }
        }
        return enviados;
    }

    private boolean enviar(Long id) {
        Recordatorio recordatorio = recordatorios.findWithCitaById(id).orElse(null);
        if (recordatorio == null || !(recordatorio.getEstado() == EstadoRecordatorio.PENDIENTE
                || recordatorio.getEstado() == EstadoRecordatorio.FALLIDO)) {
            return false;
        }
        LocalDateTime ahora = ahora();
        Cita cita = recordatorio.getCita();

        if (!citaSigueActiva(cita, ahora)) {
            recordatorio.cancelar("La cita ya no está activa (%s)".formatted(cita.getEstado()));
            return false;
        }
        if (!consentimientos.aceptaRecordatoriosPor(cita.getPaciente().getId(), recordatorio.getCanal())) {
            recordatorio.cancelar("El paciente retiró su consentimiento para " + recordatorio.getCanal());
            return false;
        }

        CanalEnvio canal = canales.get(recordatorio.getCanal());
        try {
            if (canal == null || !canal.disponible()) {
                throw new EnvioFallidoException("El canal %s no está configurado".formatted(recordatorio.getCanal()));
            }
            String idExterno = canal.enviar(mensaje(recordatorio));
            recordatorio.marcarEnviado(idExterno, ahora);
            return true;
        } catch (EnvioFallidoException e) {
            // Un canal sin configurar no mejora con reintentos: se agota de inmediato
            int maximo = canal == null || !canal.disponible() ? 1 : propiedades.maxIntentos();
            boolean agotado = recordatorio.registrarFallo(e.getMessage(), maximo, propiedades.esperaBase(), ahora);
            log.warn("Falló el recordatorio {} por {} (intento {}): {}", id, recordatorio.getCanal(),
                    recordatorio.getIntentos(), e.getMessage());
            if (agotado) {
                programarRespaldo(recordatorio, ahora);
            }
            return false;
        }
    }

    /**
     * WhatsApp avisó por el webhook que no pudo entregar un mensaje que había aceptado.
     * Se trata como un intento fallido: se reintenta o se pasa al canal de respaldo.
     */
    @Transactional
    public void registrarFalloInformado(Recordatorio recordatorio, String error) {
        LocalDateTime ahora = ahora();
        boolean agotado = recordatorio.registrarFalloInformado(error, propiedades.maxIntentos(),
                propiedades.esperaBase(), ahora);
        if (agotado && citaSigueActiva(recordatorio.getCita(), ahora)) {
            programarRespaldo(recordatorio, ahora);
        }
    }

    private void programarRespaldo(Recordatorio fallido, LocalDateTime ahora) {
        Cita cita = fallido.getCita();
        Set<CanalNotificacion> usados = new HashSet<>();
        recordatorios.findByCitaIdOrderByCreadoEnAscIdAsc(cita.getId()).stream()
                .filter(r -> r.getTipo() == fallido.getTipo())
                .forEach(r -> usados.add(r.getCanal()));
        usados.add(fallido.getCanal());
        crearPorPrimerCanalPermitido(cita, usados, ahora).ifPresentOrElse(
                respaldo -> log.info("Recordatorio de la cita {} pasa de {} a {}", cita.getId(), fallido.getCanal(),
                        respaldo.getCanal()),
                () -> log.warn("La cita {} se queda sin recordatorio: no hay más canales permitidos", cita.getId()));
    }

    // ------------------------------------------------------------------
    // Consulta
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<RecordatorioResponse> deCita(Long citaId) {
        citas.findByIdAndConsultorioId(citaId, consultorioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("la cita", citaId));
        return recordatorios.findByCitaIdOrderByCreadoEnAscIdAsc(citaId).stream()
                .map(RecordatorioResponse::de).toList();
    }

    // ------------------------------------------------------------------

    /**
     * Primer canal que cumple todo: está configurado, el paciente tiene el dato de contacto
     * y su consentimiento vigente. Empieza por el canal preferido del paciente.
     */
    private Optional<Recordatorio> crearPorPrimerCanalPermitido(Cita cita, Set<CanalNotificacion> excluidos,
            LocalDateTime ahora) {
        Paciente paciente = cita.getPaciente();
        Set<CanalNotificacion> orden = new LinkedHashSet<>();
        orden.add(paciente.getCanalPreferido());
        orden.addAll(ORDEN_RESPALDO);
        for (CanalNotificacion candidato : orden) {
            if (excluidos.contains(candidato)) {
                continue;
            }
            CanalEnvio canal = canales.get(candidato);
            if (canal == null || !canal.disponible()) {
                continue;
            }
            Optional<String> destino = canal.destino(paciente);
            if (destino.isEmpty() || !consentimientos.aceptaRecordatoriosPor(paciente.getId(), candidato)) {
                continue;
            }
            Recordatorio nuevo = Recordatorio.nuevo(cita, TipoRecordatorio.RECORDATORIO_24H, candidato,
                    destino.get(), canal.plantilla(), ahora);
            return Optional.of(recordatorios.save(nuevo));
        }
        return Optional.empty();
    }

    private MensajeRecordatorio mensaje(Recordatorio recordatorio) {
        Cita cita = recordatorio.getCita();
        Paciente paciente = cita.getPaciente();
        String lugar = consultorios.findById(cita.getConsultorioId())
                .map(RecordatorioService::lugar).orElse("el consultorio");
        return new MensajeRecordatorio(
                recordatorio.getDestino(),
                primerNombre(paciente.getNombres()),
                cita.getDoctor().getNombres() + " " + cita.getDoctor().getApellidos(),
                cita.getInicio().format(FECHA),
                cita.getInicio().format(HORA),
                lugar);
    }

    private static String lugar(Consultorio consultorio) {
        if (!StringUtils.hasText(consultorio.getDireccion())) {
            return consultorio.getNombre();
        }
        String distrito = StringUtils.hasText(consultorio.getDistrito()) ? ", " + consultorio.getDistrito() : "";
        return "%s (%s%s)".formatted(consultorio.getNombre(), consultorio.getDireccion(), distrito);
    }

    static String primerNombre(String nombres) {
        String limpio = nombres == null ? "" : nombres.trim();
        int espacio = limpio.indexOf(' ');
        return espacio < 0 ? limpio : limpio.substring(0, espacio);
    }

    private static boolean citaSigueActiva(Cita cita, LocalDateTime ahora) {
        return (cita.getEstado() == EstadoCita.PENDIENTE || cita.getEstado() == EstadoCita.CONFIRMADA)
                && cita.getInicio().isAfter(ahora);
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }
}
