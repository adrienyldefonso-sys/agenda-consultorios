package pe.agendaconsultorios.consentimiento.dto;

import java.time.LocalDateTime;

import pe.agendaconsultorios.consentimiento.Consentimiento;
import pe.agendaconsultorios.consentimiento.MedioConsentimiento;
import pe.agendaconsultorios.consentimiento.TipoConsentimiento;

public record ConsentimientoResponse(
        Long id,
        TipoConsentimiento tipo,
        boolean otorgado,
        MedioConsentimiento medio,
        String versionTexto,
        String evidencia,
        Long registradoPor,
        LocalDateTime registradoEn) {

    public static ConsentimientoResponse de(Consentimiento c) {
        return new ConsentimientoResponse(c.getId(), c.getTipo(), c.isOtorgado(), c.getMedio(), c.getVersionTexto(),
                c.getEvidencia(), c.getRegistradoPor(), c.getRegistradoEn());
    }
}
