package pe.agendaconsultorios.servicio;

import java.math.BigDecimal;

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

/**
 * Tipo de atención que ofrece el consultorio (FHIR Appointment.serviceType).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "servicios")
public class Servicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    @Column(name = "duracion_min", nullable = false)
    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer duracionMin;

    @Column(precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(length = 7)
    private String color;

    @Column(name = "instrucciones_paciente", length = 500)
    private String instruccionesPaciente;

    @Column(nullable = false)
    private boolean activo;
}
