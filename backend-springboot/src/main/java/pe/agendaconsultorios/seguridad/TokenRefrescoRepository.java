package pe.agendaconsultorios.seguridad;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenRefrescoRepository extends JpaRepository<TokenRefresco, Long> {

    Optional<TokenRefresco> findByTokenHash(String tokenHash);

    /** Cierra todas las sesiones abiertas del usuario. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update TokenRefresco t set t.revocadoEn = :ahora
             where t.usuarioId = :usuarioId and t.revocadoEn is null
            """)
    int revocarTodos(Long usuarioId, LocalDateTime ahora);

    long countByUsuarioIdAndRevocadoEnIsNull(Long usuarioId);
}
