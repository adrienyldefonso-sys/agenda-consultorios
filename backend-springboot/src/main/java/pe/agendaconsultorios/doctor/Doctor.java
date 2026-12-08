package pe.agendaconsultorios.doctor;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pe.agendaconsultorios.comun.entidad.EntidadAuditada;

/**
 * Profesional que atiende citas. usuario_id es opcional: un doctor puede no usar el sistema.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "doctores")
public class Doctor extends EntidadAuditada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(nullable = false, length = 100)
    private String nombres;

    @Column(nullable = false, length = 100)
    private String apellidos;

    @Column(nullable = false, length = 100)
    private String especialidad;

    @Column(name = "numero_colegiatura", length = 20)
    private String numeroColegiatura;

    @Column(length = 16)
    private String telefono;

    @Column(length = 150)
    private String email;

    @Column(name = "duracion_cita_min", nullable = false)
    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer duracionCitaMin;

    @Column(nullable = false)
    private boolean activo;

    @Column(name = "eliminado_en")
    private LocalDateTime eliminadoEn;

    public String getNombreCompleto() {
        return nombres + " " + apellidos;
    }
}
