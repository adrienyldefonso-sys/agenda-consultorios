package pe.agendaconsultorios.notificacion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

/**
 * Tarea programada de los recordatorios. Corre cada 15 minutos (configurable) y, gracias a
 * ShedLock, una sola instancia del backend la ejecuta a la vez aunque haya varias.
 */
@Component
public class ProgramadorRecordatorios {

    private static final Logger log = LoggerFactory.getLogger(ProgramadorRecordatorios.class);

    private final RecordatorioService service;

    public ProgramadorRecordatorios(RecordatorioService service) {
        this.service = service;
    }

    @Scheduled(cron = "${agenda.notificaciones.cron:0 */15 * * * *}", zone = "${agenda.zona-horaria}")
    @SchedulerLock(name = "recordatorios", lockAtMostFor = "PT14M", lockAtLeastFor = "PT30S")
    public void ejecutar() {
        int programados = service.programar();
        int enviados = service.enviarPendientes();
        log.info("Vuelta de recordatorios: {} programados, {} enviados", programados, enviados);
    }
}
