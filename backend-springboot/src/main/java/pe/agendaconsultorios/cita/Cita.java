package pe.agendaconsultorios.cita;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.agendaconsultorios.comun.entidad.EntidadAuditada;
import pe.agendaconsultorios.comun.error.CodigosError;
import pe.agendaconsultorios.comun.error.ReglaNegocioException;
import pe.agendaconsultorios.doctor.Doctor;
import pe.agendaconsultorios.paciente.Paciente;
import pe.agendaconsultorios.servicio.Servicio;

/**
 * Cita médica (FHIR Appointment). Los cambios de estado pasan por métodos de la entidad
 * que validan la transición y registran cuándo ocurrió, para que la regla viva en un solo lugar.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "citas")
public class Cita extends EntidadAuditada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false, updatable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "servicio_id")
    private Servicio servicio;

    @Column(name = "fecha_hora_inicio", nullable = false)
    private LocalDateTime inicio;

    @Column(name = "fecha_hora_fin", nullable = false)
    private LocalDateTime fin;

    @Column(length = 255)
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrigenCita origen = OrigenCita.RECEPCION;

    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCita estado = EstadoCita.PENDIENTE;

    @Setter(AccessLevel.NONE)
    @Column(name = "confirmada_en")
    private LocalDateTime confirmadaEn;

    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(name = "confirmada_via")
    private MedioConfirmacion confirmadaVia;

    @Setter(AccessLevel.NONE)
    @Column(name = "llegada_en")
    private LocalDateTime llegadaEn;

    @Setter(AccessLevel.NONE)
    @Column(name = "cancelada_en")
    private LocalDateTime canceladaEn;

    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    @Column(name = "cancelada_por_tipo")
    private CanceladaPor canceladaPorTipo;

    /** Usuario que registró la cancelación (se llenará con el JWT). */
    @Setter(AccessLevel.NONE)
    @Column(name = "cancelada_por")
    private Long canceladaPorUsuario;

    @Setter(AccessLevel.NONE)
    @Column(name = "motivo_cancelacion", length = 255)
    private String motivoCancelacion;

    @Column(columnDefinition = "text")
    private String notas;

    /** Cita que esta reprograma (FHIR previousAppointment). */
    @Column(name = "cita_anterior_id", updatable = false)
    private Long citaAnteriorId;

    @Version
    @Column(nullable = false)
    private Integer version;

    // ------------------------------------------------------------------
    // Ciclo de vida (HL7 FHIR Appointment.status)
    // ------------------------------------------------------------------

    public void confirmar(MedioConfirmacion via, LocalDateTime ahora) {
        cambiarEstado(EstadoCita.CONFIRMADA);
        this.confirmadaEn = ahora;
        this.confirmadaVia = via;
    }

    public void registrarLlegada(LocalDateTime ahora) {
        cambiarEstado(EstadoCita.EN_ESPERA);
        this.llegadaEn = ahora;
    }

    public void marcarAtendida() {
        cambiarEstado(EstadoCita.ATENDIDA);
    }

    public void cancelar(CanceladaPor por, String motivo, LocalDateTime ahora) {
        cambiarEstado(EstadoCita.CANCELADA);
        this.canceladaEn = ahora;
        this.canceladaPorTipo = por;
        this.motivoCancelacion = motivo;
    }

    public void marcarNoAsistio() {
        cambiarEstado(EstadoCita.NO_ASISTIO);
    }

    public void marcarRegistroErroneo() {
        cambiarEstado(EstadoCita.REGISTRO_ERRONEO);
    }

    public void verificarEditable() {
        if (!estado.esEditable()) {
            throw ReglaNegocioException.conflicto(CodigosError.CITA_NO_EDITABLE,
                    "Solo se puede modificar una cita PENDIENTE o CONFIRMADA; esta está %s.".formatted(estado));
        }
    }

    private void cambiarEstado(EstadoCita destino) {
        if (!estado.puedeCambiarA(destino)) {
            throw ReglaNegocioException.conflicto(CodigosError.TRANSICION_INVALIDA,
                    "Una cita %s no puede pasar a %s.".formatted(estado, destino));
        }
        this.estado = destino;
    }
}
