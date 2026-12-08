package pe.agendaconsultorios.cita;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados de una cita alineados con HL7 FHIR R5 (Appointment.status).
 *
 * <pre>
 * PENDIENTE  ─┬─> CONFIRMADA ─┬─> EN_ESPERA ──> ATENDIDA
 *             ├─> EN_ESPERA   ├─> CANCELADA
 *             ├─> CANCELADA   ├─> NO_ASISTIO
 *             ├─> NO_ASISTIO  └─> REGISTRO_ERRONEO
 *             └─> REGISTRO_ERRONEO
 * </pre>
 */
public enum EstadoCita {

    PENDIENTE("pending"),
    CONFIRMADA("booked"),
    EN_ESPERA("arrived"),
    ATENDIDA("fulfilled"),
    CANCELADA("cancelled"),
    NO_ASISTIO("noshow"),
    REGISTRO_ERRONEO("entered-in-error");

    /** Estados que ocupan el horario del doctor (los mismos que revisa el trigger anticruce). */
    public static final Set<EstadoCita> OCUPAN_HORARIO = EnumSet.of(PENDIENTE, CONFIRMADA, EN_ESPERA, ATENDIDA);

    private final String codigoFhir;

    EstadoCita(String codigoFhir) {
        this.codigoFhir = codigoFhir;
    }

    public String codigoFhir() {
        return codigoFhir;
    }

    public Set<EstadoCita> siguientes() {
        return switch (this) {
            case PENDIENTE -> EnumSet.of(CONFIRMADA, EN_ESPERA, CANCELADA, NO_ASISTIO, REGISTRO_ERRONEO);
            case CONFIRMADA -> EnumSet.of(EN_ESPERA, CANCELADA, NO_ASISTIO, REGISTRO_ERRONEO);
            case EN_ESPERA -> EnumSet.of(ATENDIDA);
            case ATENDIDA, CANCELADA, NO_ASISTIO, REGISTRO_ERRONEO -> EnumSet.noneOf(EstadoCita.class);
        };
    }

    public boolean puedeCambiarA(EstadoCita destino) {
        return siguientes().contains(destino);
    }

    /** Solo una cita que aún no ocurre se puede editar o reprogramar. */
    public boolean esEditable() {
        return this == PENDIENTE || this == CONFIRMADA;
    }

    public boolean ocupaHorario() {
        return OCUPAN_HORARIO.contains(this);
    }
}
