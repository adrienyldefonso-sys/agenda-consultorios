package pe.agendaconsultorios.seguridad;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import pe.agendaconsultorios.comun.entidad.EntidadAuditada;

/**
 * Persona que inicia sesión. La contraseña se guarda como hash BCrypt.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "usuarios")
public class Usuario extends EntidadAuditada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consultorio_id", nullable = false, updatable = false)
    private Long consultorioId;

    @Column(name = "nombre_completo", nullable = false, length = 150)
    private String nombreCompleto;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo;

    @Column(name = "ultimo_acceso")
    private LocalDateTime ultimoAcceso;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "intentos_fallidos", nullable = false)
    private Integer intentosFallidos = 0;

    @Column(name = "bloqueado_hasta")
    private LocalDateTime bloqueadoHasta;

    @Column(name = "password_cambiado_en")
    private LocalDateTime passwordCambiadoEn;

    @Column(name = "eliminado_en")
    private LocalDateTime eliminadoEn;

    public boolean estaBloqueado(LocalDateTime ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    public boolean puedeIniciarSesion() {
        return activo && eliminadoEn == null;
    }

    /**
     * Suma un intento fallido; al llegar al máximo bloquea la cuenta y reinicia el contador.
     *
     * @return true si la cuenta quedó bloqueada con este intento
     */
    public boolean registrarIntentoFallido(int maximo, LocalDateTime bloquearHasta) {
        intentosFallidos = intentosFallidos + 1;
        if (intentosFallidos >= maximo) {
            bloqueadoHasta = bloquearHasta;
            intentosFallidos = 0;
            return true;
        }
        return false;
    }

    public void registrarAccesoExitoso(LocalDateTime ahora) {
        intentosFallidos = 0;
        bloqueadoHasta = null;
        ultimoAcceso = ahora;
    }
}
