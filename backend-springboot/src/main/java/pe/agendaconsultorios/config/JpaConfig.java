package pe.agendaconsultorios.config;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import pe.agendaconsultorios.seguridad.UsuarioActual;

/**
 * Auditoría automática de JPA: llena creado_en, actualizado_en, creado_por y actualizado_por.
 * Está en una clase aparte (y no en la clase principal) para que las pruebas de
 * controlador con {@code @WebMvcTest} no intenten levantar JPA.
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "proveedorFechaHora", auditorAwareRef = "auditorActual")
public class JpaConfig {

    @Bean
    public DateTimeProvider proveedorFechaHora(Clock reloj) {
        return () -> Optional.of(LocalDateTime.now(reloj));
    }

    /** Usuario que hace el cambio, tomado del JWT (vacío en tareas sin sesión). */
    @Bean
    public AuditorAware<Long> auditorActual(UsuarioActual usuarioActual) {
        return usuarioActual::idUsuario;
    }
}
