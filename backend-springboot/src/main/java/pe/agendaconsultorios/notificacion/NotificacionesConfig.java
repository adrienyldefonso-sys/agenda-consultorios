package pe.agendaconsultorios.notificacion;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;

@Configuration
@EnableConfigurationProperties(PropiedadesNotificaciones.class)
@EnableSchedulerLock(defaultLockAtMostFor = "PT14M")
public class NotificacionesConfig {

    /** Candado en la tabla shedlock (migración V3) usando la hora de la base, no la de cada servidor. */
    @Bean
    public LockProvider proveedorDeCandados(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }

    /** El scheduler se puede apagar (agenda.notificaciones.programador-activo=false), por ejemplo en pruebas. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "agenda.notificaciones.programador-activo", havingValue = "true",
            matchIfMissing = true)
    static class ProgramacionActiva {
    }
}
