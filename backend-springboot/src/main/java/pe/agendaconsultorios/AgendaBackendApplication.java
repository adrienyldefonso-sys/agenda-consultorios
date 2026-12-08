package pe.agendaconsultorios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API REST de la Agenda para Consultorios con recordatorios por WhatsApp.
 */
@SpringBootApplication
public class AgendaBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgendaBackendApplication.class, args);
    }
}
