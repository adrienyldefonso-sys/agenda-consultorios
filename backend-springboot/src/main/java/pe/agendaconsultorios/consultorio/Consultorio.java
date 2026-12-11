package pe.agendaconsultorios.consultorio;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Cliente del sistema (tenant). Por ahora solo se lee: para el multi-consultorio y los recordatorios.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "consultorios")
public class Consultorio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 11)
    private String ruc;

    @Column(length = 255)
    private String direccion;

    @Column(length = 100)
    private String distrito;

    @Column(length = 20)
    private String telefono;

    @Column(name = "zona_horaria", nullable = false, length = 50)
    private String zonaHoraria;

    @Column(nullable = false)
    private boolean activo;

    @Column(name = "eliminado_en")
    private LocalDateTime eliminadoEn;
}
