package pe.agendaconsultorios.paciente;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.agendaconsultorios.auditoria.AccionAuditoria;
import pe.agendaconsultorios.auditoria.AuditoriaService;
import pe.agendaconsultorios.cita.CitaRepository;
import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.RecursoNoEncontradoException;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.comun.tenant.ConsultorioActual;
import pe.agendaconsultorios.comun.web.PaginaResponse;
import pe.agendaconsultorios.paciente.dto.PacienteRequest;
import pe.agendaconsultorios.paciente.dto.PacienteResponse;

@Service
@Transactional
public class PacienteService {

    private final PacienteRepository pacientes;
    private final CitaRepository citas;
    private final PacienteMapper mapper;
    private final ConsultorioActual consultorioActual;
    private final AuditoriaService auditoria;
    private final Clock reloj;

    public PacienteService(PacienteRepository pacientes, CitaRepository citas, PacienteMapper mapper,
            ConsultorioActual consultorioActual, AuditoriaService auditoria, Clock reloj) {
        this.pacientes = pacientes;
        this.citas = citas;
        this.mapper = mapper;
        this.consultorioActual = consultorioActual;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<PacienteResponse> buscar(String texto, Pageable pageable) {
        String filtro = texto == null || texto.isBlank() ? null : texto.trim();
        return PaginaResponse.de(pacientes.buscar(consultorioActual.id(), filtro, pageable), mapper::aResponse);
    }

    /** Ver la ficha completa queda auditado (Ley 29733: acceso a datos personales de salud). */
    public PacienteResponse obtener(Long id) {
        Paciente paciente = buscarActivo(id);
        auditoria.registrar(paciente.getConsultorioId(), AccionAuditoria.VER, "pacientes", paciente.getId());
        return mapper.aResponse(paciente);
    }

    /**
     * Registra un paciente. Si su documento pertenece a un paciente eliminado, lo restaura
     * con los datos nuevos en vez de crear otro (el documento es único por consultorio).
     */
    public PacienteResponse crear(PacienteRequest request) {
        Long consultorioId = consultorioActual.id();
        String documento = request.numeroDocumento().trim().toUpperCase();

        Paciente paciente = pacientes
                .findByConsultorioIdAndTipoDocumentoAndNumeroDocumento(consultorioId, request.tipoDocumento(), documento)
                .map(existente -> {
                    if (!existente.estaEliminado()) {
                        throw documentoDuplicado();
                    }
                    existente.restaurar();
                    return existente;
                })
                .orElseGet(() -> {
                    Paciente nuevo = new Paciente();
                    nuevo.setConsultorioId(consultorioId);
                    return nuevo;
                });

        boolean restaurado = paciente.getId() != null;
        mapper.copiar(request, paciente);
        Paciente guardado = pacientes.saveAndFlush(paciente);
        auditoria.registrar(consultorioId, restaurado ? AccionAuditoria.ACTUALIZAR : AccionAuditoria.CREAR,
                "pacientes", guardado.getId());
        return mapper.aResponse(guardado);
    }

    public PacienteResponse actualizar(Long id, PacienteRequest request) {
        Paciente paciente = buscarActivo(id);
        verificarVersion(request.version(), paciente.getVersion());

        String documento = request.numeroDocumento().trim().toUpperCase();
        pacientes.findByConsultorioIdAndTipoDocumentoAndNumeroDocumento(
                        paciente.getConsultorioId(), request.tipoDocumento(), documento)
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw documentoDuplicado();
                });

        mapper.copiar(request, paciente);
        Paciente guardado = pacientes.saveAndFlush(paciente);
        auditoria.registrar(guardado.getConsultorioId(), AccionAuditoria.ACTUALIZAR, "pacientes", guardado.getId());
        return mapper.aResponse(guardado);
    }

    /**
     * Borrado lógico. Se rechaza si el paciente tiene citas activas a futuro,
     * para no dejar citas huérfanas que el scheduler intentaría recordar.
     */
    public void eliminar(Long id) {
        Paciente paciente = buscarActivo(id);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        long futuras = citas.contarActivasDesde(paciente.getId(), ahora);
        if (futuras > 0) {
            throw ReglaNegocioException.conflicto(CodigosError.PACIENTE_CON_CITAS_FUTURAS,
                    "El paciente tiene %d cita(s) pendiente(s). Cancélalas antes de eliminarlo.".formatted(futuras));
        }
        paciente.eliminar(ahora);
        auditoria.registrar(paciente.getConsultorioId(), AccionAuditoria.ELIMINAR, "pacientes", paciente.getId());
    }

    Paciente buscarActivo(Long id) {
        return pacientes.findByIdAndConsultorioIdAndEliminadoEnIsNull(id, consultorioActual.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("el paciente", id));
    }

    static void verificarVersion(Integer enviada, Integer actual) {
        if (enviada == null) {
            throw ReglaNegocioException.solicitudInvalida(CodigosError.VALIDACION,
                    "Envía la versión del registro que estás editando (campo 'version').");
        }
        if (!Objects.equals(enviada, actual)) {
            throw ReglaNegocioException.conflicto(CodigosError.CONFLICTO_DE_VERSION,
                    "Otro usuario modificó este registro mientras lo editabas. Vuelve a cargarlo e intenta de nuevo.");
        }
    }

    private static ReglaNegocioException documentoDuplicado() {
        return ReglaNegocioException.conflicto(CodigosError.PACIENTE_DUPLICADO,
                "Ya existe un paciente con ese documento en el consultorio.");
    }
}
