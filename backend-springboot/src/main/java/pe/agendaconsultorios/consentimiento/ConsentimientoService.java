package pe.agendaconsultorios.consentimiento;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import pe.agendaconsultorios.auditoria.AccionAuditoria;
import pe.agendaconsultorios.auditoria.AuditoriaService;
import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.RecursoNoEncontradoException;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.comun.tenant.ConsultorioActual;
import pe.agendaconsultorios.consentimiento.dto.ConsentimientoRequest;
import pe.agendaconsultorios.consentimiento.dto.ConsentimientoResponse;
import pe.agendaconsultorios.consentimiento.dto.ConsentimientosPacienteResponse;
import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Paciente;
import pe.agendaconsultorios.paciente.PacienteRepository;
import pe.agendaconsultorios.seguridad.UsuarioActual;

/**
 * Consentimientos del paciente (Ley 29733 y política de opt-in de WhatsApp).
 *
 * <p>Al registrar uno, actualiza en la misma transacción {@code pacientes.acepta_recordatorios},
 * el resumen que usa el scheduler para descartar rápido a quien no quiere recordatorios.
 */
@Service
@Transactional
public class ConsentimientoService {

    private final ConsentimientoRepository consentimientos;
    private final PacienteRepository pacientes;
    private final ConsultorioActual consultorioActual;
    private final UsuarioActual usuarioActual;
    private final AuditoriaService auditoria;
    private final Clock reloj;

    public ConsentimientoService(ConsentimientoRepository consentimientos, PacienteRepository pacientes,
            ConsultorioActual consultorioActual, UsuarioActual usuarioActual, AuditoriaService auditoria, Clock reloj) {
        this.consentimientos = consentimientos;
        this.pacientes = pacientes;
        this.consultorioActual = consultorioActual;
        this.usuarioActual = usuarioActual;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    /** Estado vigente e historial. Consultarlo queda auditado, como la ficha del paciente. */
    public ConsentimientosPacienteResponse consultar(Long pacienteId) {
        Paciente paciente = buscarPaciente(pacienteId);
        List<Consentimiento> historial = consentimientos.findByPacienteIdOrderByRegistradoEnDescIdDesc(pacienteId);
        auditoria.registrar(paciente.getConsultorioId(), AccionAuditoria.VER, "consentimientos", pacienteId);
        return respuesta(paciente, historial);
    }

    public ConsentimientosPacienteResponse registrar(Long pacienteId, ConsentimientoRequest request, String ip) {
        Paciente paciente = buscarPaciente(pacienteId);
        boolean otorgado = request.otorgado();
        validar(paciente, request);

        Consentimiento nuevo = consentimientos.save(Consentimiento.registrar(pacienteId, request.tipo(), otorgado,
                request.medio(), request.versionTexto().trim(), limpiar(request.evidencia()), ip,
                usuarioActual.idUsuario().orElse(null), LocalDateTime.now(reloj)));

        List<Consentimiento> historial = consentimientos.findByPacienteIdOrderByRegistradoEnDescIdDesc(pacienteId);
        boolean antes = paciente.isAceptaRecordatorios();
        boolean ahora = aceptaAlgunRecordatorio(vigentes(historial));
        if (antes != ahora) {
            paciente.setAceptaRecordatorios(ahora);
            pacientes.saveAndFlush(paciente);
        }

        auditoria.registrar(paciente.getConsultorioId(), AccionAuditoria.CREAR, "consentimientos", nuevo.getId(),
                Map.of("paciente_id", pacienteId, "tipo", request.tipo(), "otorgado", otorgado,
                        "acepta_recordatorios", Map.of("antes", antes, "despues", ahora)));
        return respuesta(paciente, historial);
    }

    /** ¿El paciente tiene vigente el consentimiento para recibir recordatorios por este canal? */
    @Transactional(readOnly = true)
    public boolean aceptaRecordatoriosPor(Long pacienteId, CanalNotificacion canal) {
        return vigentes(consentimientos.findByPacienteIdOrderByRegistradoEnDescIdDesc(pacienteId))
                .getOrDefault(TipoConsentimiento.recordatoriosPor(canal), false);
    }

    // ------------------------------------------------------------------

    private void validar(Paciente paciente, ConsentimientoRequest request) {
        if (!request.otorgado()) {
            return; // revocar siempre se permite, sin condiciones (derecho del titular)
        }
        if (request.medio() != MedioConsentimiento.FORMULARIO_WEB && !StringUtils.hasText(request.evidencia())) {
            throw ReglaNegocioException.noProcesable(CodigosError.EVIDENCIA_REQUERIDA,
                    "Para registrar un consentimiento %s indica la evidencia (documento firmado, id del mensaje...)."
                            .formatted(request.medio()));
        }
        request.tipo().canal().ifPresent(canal -> {
            boolean tieneDato = switch (canal) {
                case WHATSAPP -> StringUtils.hasText(paciente.getTelefono());
                case EMAIL -> StringUtils.hasText(paciente.getEmail());
                case TELEGRAM -> StringUtils.hasText(paciente.getTelegramChatId());
            };
            if (!tieneDato) {
                throw ReglaNegocioException.noProcesable(CodigosError.CANAL_SIN_DATOS,
                        "El paciente no tiene registrado su %s; agrégalo antes de aceptar recordatorios por ese canal."
                                .formatted(nombreDato(canal)));
            }
        });
    }

    private static String nombreDato(CanalNotificacion canal) {
        return switch (canal) {
            case WHATSAPP -> "celular";
            case EMAIL -> "correo";
            case TELEGRAM -> "chat de Telegram";
        };
    }

    static Map<TipoConsentimiento, Boolean> vigentes(List<Consentimiento> historialRecienteAntes) {
        Map<TipoConsentimiento, Boolean> vigentes = new EnumMap<>(TipoConsentimiento.class);
        for (TipoConsentimiento tipo : TipoConsentimiento.values()) {
            vigentes.put(tipo, false);
        }
        // El historial viene del más reciente al más antiguo: gana la primera fila de cada tipo
        Map<TipoConsentimiento, Boolean> vistos = new EnumMap<>(TipoConsentimiento.class);
        for (Consentimiento c : historialRecienteAntes) {
            vistos.putIfAbsent(c.getTipo(), c.isOtorgado());
        }
        vigentes.putAll(vistos);
        return vigentes;
    }

    private static boolean aceptaAlgunRecordatorio(Map<TipoConsentimiento, Boolean> vigentes) {
        return vigentes.entrySet().stream().anyMatch(e -> e.getKey().esDeRecordatorios() && e.getValue());
    }

    private ConsentimientosPacienteResponse respuesta(Paciente paciente, List<Consentimiento> historial) {
        return new ConsentimientosPacienteResponse(paciente.getId(), paciente.isAceptaRecordatorios(),
                vigentes(historial), historial.stream().map(ConsentimientoResponse::de).toList());
    }

    private Paciente buscarPaciente(Long id) {
        return pacientes.findByIdAndConsultorioIdAndEliminadoEnIsNull(id, consultorioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("el paciente", id));
    }

    private static String limpiar(String texto) {
        return StringUtils.hasText(texto) ? texto.trim() : null;
    }
}
