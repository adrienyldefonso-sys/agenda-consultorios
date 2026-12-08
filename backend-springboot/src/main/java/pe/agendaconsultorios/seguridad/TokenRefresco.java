package pe.agendaconsultorios.seguridad;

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
 * Token de refresco. Solo se guarda su hash SHA-256: si alguien roba la base,
 * no puede usar los tokens guardados.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tokens_refresco")
public class TokenRefresco {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Long usuarioId;

    @Column(name = "token_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String tokenHash;

    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    @Column(name = "revocado_en")
    private LocalDateTime revocadoEn;

    @Column(name = "ip_origen", length = 45)
    private String ipOrigen;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    public boolean estaRevocado() {
        return revocadoEn != null;
    }

    public boolean estaVencido(LocalDateTime ahora) {
        return !expiraEn.isAfter(ahora);
    }

    public void revocar(LocalDateTime ahora) {
        if (revocadoEn == null) {
            revocadoEn = ahora;
        }
    }
}
