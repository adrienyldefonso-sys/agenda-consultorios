package pe.agendaconsultorios.consentimiento;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Un otorgamiento o revocación de consentimiento. La tabla es de solo inserción: cada
 * cambio es una fila nueva y el estado vigente es la más reciente por paciente y tipo.
 * Así queda la prueba de qué aceptó el paciente, cuándo, cómo y quién lo registró.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "consentimientos")
public class Consentimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "paciente_id", nullable = false, updatable = false)
    private Long pacienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private TipoConsentimiento tipo;

    @Column(nullable = false, updatable = false)
    private boolean otorgado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MedioConsentimiento medio;

    /** Versión del texto informativo que vio el paciente. */
    @Column(name = "version_texto", nullable = false, length = 20, updatable = false)
    private String versionTexto;

    /** Ruta del documento firmado, wamid de la respuesta, etc. */
    @Column(length = 255, updatable = false)
    private String evidencia;

    @Column(name = "ip_origen", length = 45, updatable = false)
    private String ipOrigen;

    @Column(name = "registrado_por", updatable = false)
    private Long registradoPor;

    @Column(name = "registrado_en", nullable = false, updatable = false)
    private LocalDateTime registradoEn;

    public static Consentimiento registrar(Long pacienteId, TipoConsentimiento tipo, boolean otorgado,
            MedioConsentimiento medio, String versionTexto, String evidencia, String ipOrigen, Long registradoPor,
            LocalDateTime ahora) {
        Consentimiento consentimiento = new Consentimiento();
        consentimiento.pacienteId = pacienteId;
        consentimiento.tipo = tipo;
        consentimiento.otorgado = otorgado;
        consentimiento.medio = medio;
        consentimiento.versionTexto = versionTexto;
        consentimiento.evidencia = evidencia;
        consentimiento.ipOrigen = ipOrigen;
        consentimiento.registradoPor = registradoPor;
        consentimiento.registradoEn = ahora;
        return consentimiento;
    }
}
