package pe.agendaconsultorios.doctor;

import java.time.LocalDate;
import java.time.LocalTime;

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
 * Bloque semanal de atención de un doctor (equivalente a FHIR Schedule).
 * dia_semana sigue ISO-8601: 1 = lunes ... 7 = domingo, igual que {@link java.time.DayOfWeek}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "horarios_doctor")
public class HorarioDoctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doctor_id", nullable = false)
    private Long doctorId;

    @Column(name = "dia_semana", nullable = false)
    @JdbcTypeCode(SqlTypes.TINYINT)
    private Short diaSemana;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fin", nullable = false)
    private LocalTime horaFin;

    @Column(name = "vigente_desde", nullable = false)
    private LocalDate vigenteDesde;

    @Column(name = "vigente_hasta")
    private LocalDate vigenteHasta;

    /** true si el rango [inicio, fin) cabe completo dentro de este bloque. */
    public boolean cubre(LocalTime inicio, LocalTime fin) {
        return !inicio.isBefore(horaInicio) && !fin.isAfter(horaFin);
    }
}
