package pe.agendaconsultorios.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reloj único de la aplicación en hora de Lima.
 * Inyectar {@link Clock} en vez de llamar a {@code LocalDateTime.now()} permite
 * que las pruebas fijen la hora y que el servidor funcione igual aunque esté en UTC.
 */
@Configuration
public class TiempoConfig {

    @Bean
    public Clock reloj(@Value("${agenda.zona-horaria}") String zonaHoraria) {
        // Precisión de segundos: igual que las columnas DATETIME de la base
        return Clock.tickSeconds(ZoneId.of(zonaHoraria));
    }
}
