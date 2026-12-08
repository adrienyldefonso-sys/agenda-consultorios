package pe.agendaconsultorios.paciente;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.agendaconsultorios.comun.entidad.EntidadAuditada;

/**
 * Paciente de un consultorio. Se elimina con borrado lógico (eliminado_en) para
 * conservar su historial de citas, y usa bloqueo optimista (version).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "pacientes")
public class Paciente extends EntidadAuditada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(nullable = false, length = 100)
    private String nombres;

    @Column(nullable = false, length = 100)
    private String apellidos;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_documento", nullable = false)
    private TipoDocumento tipoDocumento;

    @Column(name = "numero_documento", nullable = false, length = 15)
    private String numeroDocumento;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Enumerated(EnumType.STRING)
    @Column(name = "sexo")
    private Sexo sexo;

    /** Formato E.164: +519XXXXXXXX. */
    @Column(nullable = false, length = 16)
    private String telefono;

    @Column(length = 150)
    private String email;

    @Column(name = "telegram_chat_id", length = 50)
    private String telegramChatId;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_preferido", nullable = false)
    private CanalNotificacion canalPreferido = CanalNotificacion.WHATSAPP;

    /**
     * Resumen de los consentimientos vigentes (Ley 29733). Nace en false: solo se activa
     * cuando se registra un consentimiento con evidencia (rama de notificaciones).
     */
    @Column(name = "acepta_recordatorios", nullable = false)
    private boolean aceptaRecordatorios;

    @Column(columnDefinition = "text")
    private String notas;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "eliminado_en")
    private LocalDateTime eliminadoEn;

    @Version
    @Column(nullable = false)
    private Integer version;

    public String getNombreCompleto() {
        return nombres + " " + apellidos;
    }

    public boolean estaEliminado() {
        return eliminadoEn != null;
    }

    public void eliminar(LocalDateTime ahora) {
        this.eliminadoEn = ahora;
        this.activo = false;
    }

    public void restaurar() {
        this.eliminadoEn = null;
        this.activo = true;
    }
}
