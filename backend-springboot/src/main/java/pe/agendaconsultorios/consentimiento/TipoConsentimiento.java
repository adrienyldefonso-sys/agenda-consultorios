package pe.agendaconsultorios.consentimiento;

import java.util.Optional;

import pe.agendaconsultorios.paciente.CanalNotificacion;

/** Finalidades por las que se pide consentimiento (Ley 29733, art. 13: libre, previo, expreso e informado). */
public enum TipoConsentimiento {
    TRATAMIENTO_DATOS,
    RECORDATORIOS_WHATSAPP,
    RECORDATORIOS_EMAIL,
    RECORDATORIOS_TELEGRAM,
    PUBLICIDAD;

    /** Consentimiento que autoriza a enviar recordatorios por el canal indicado. */
    public static TipoConsentimiento recordatoriosPor(CanalNotificacion canal) {
        return switch (canal) {
            case WHATSAPP -> RECORDATORIOS_WHATSAPP;
            case EMAIL -> RECORDATORIOS_EMAIL;
            case TELEGRAM -> RECORDATORIOS_TELEGRAM;
        };
    }

    public boolean esDeRecordatorios() {
        return canal().isPresent();
    }

    public Optional<CanalNotificacion> canal() {
        return switch (this) {
            case RECORDATORIOS_WHATSAPP -> Optional.of(CanalNotificacion.WHATSAPP);
            case RECORDATORIOS_EMAIL -> Optional.of(CanalNotificacion.EMAIL);
            case RECORDATORIOS_TELEGRAM -> Optional.of(CanalNotificacion.TELEGRAM);
            default -> Optional.empty();
        };
    }
}
