package pe.agendaconsultorios.disponibilidad;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.agendaconsultorios.doctor.HorarioDoctor;
import pe.agendaconsultorios.doctor.HorarioDoctorRepository;

/**
 * Revisa si un horario está dentro de la disponibilidad del doctor:
 * horario semanal − feriados − bloqueos de agenda.
 *
 * <p>No lanza excepciones: devuelve los motivos por los que el horario no está disponible,
 * porque recepción puede registrar un sobrecupo autorizado (ver
 * docs/investigacion-base-de-datos.md, sección 2). Los cruces con otras citas no se revisan
 * aquí: esos nunca se permiten.
 */
@Service
@Transactional(readOnly = true)
public class DisponibilidadService {

    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final HorarioDoctorRepository horarios;
    private final FeriadoRepository feriados;
    private final BloqueoAgendaRepository bloqueos;

    public DisponibilidadService(HorarioDoctorRepository horarios, FeriadoRepository feriados,
            BloqueoAgendaRepository bloqueos) {
        this.horarios = horarios;
        this.feriados = feriados;
        this.bloqueos = bloqueos;
    }

    /**
     * @return lista vacía si el horario está disponible; si no, los motivos en lenguaje natural
     */
    public List<String> motivosNoDisponible(Long consultorioId, Long doctorId, LocalDateTime inicio,
            LocalDateTime fin) {
        List<String> motivos = new ArrayList<>();
        LocalDate fecha = inicio.toLocalDate();

        feriados.buscarAplicables(consultorioId, fecha).forEach(feriado ->
                motivos.add("El %s es feriado: %s.".formatted(FECHA.format(fecha), feriado.getNombre())));

        revisarHorario(doctorId, inicio, fin).ifPresent(motivos::add);

        bloqueos.buscarCruces(consultorioId, doctorId, inicio, fin).forEach(bloqueo ->
                motivos.add("La agenda está bloqueada del %s al %s (%s)%s.".formatted(
                        FECHA_HORA.format(bloqueo.getInicio()),
                        FECHA_HORA.format(bloqueo.getFin()),
                        bloqueo.getTipo().name().toLowerCase(ES_PE),
                        bloqueo.getDescripcion() != null ? ": " + bloqueo.getDescripcion() : "")));

        return motivos;
    }

    private Optional<String> revisarHorario(Long doctorId, LocalDateTime inicio, LocalDateTime fin) {
        LocalDate fecha = inicio.toLocalDate();
        String dia = inicio.getDayOfWeek().getDisplayName(TextStyle.FULL, ES_PE);

        if (!fin.toLocalDate().equals(fecha) && !fin.toLocalTime().equals(LocalTime.MIDNIGHT)) {
            return Optional.of("La cita no puede pasar de un día a otro.");
        }

        List<HorarioDoctor> bloques = horarios.buscarVigentes(doctorId,
                (short) inicio.getDayOfWeek().getValue(), fecha);
        if (bloques.isEmpty()) {
            return Optional.of("El doctor no tiene horario de atención el %s.".formatted(dia));
        }
        // Una cita que termina justo a medianoche se compara como 23:59:59.999...
        LocalTime horaFin = fin.toLocalDate().equals(fecha) ? fin.toLocalTime() : LocalTime.MAX;
        boolean cubierta = bloques.stream().anyMatch(b -> b.cubre(inicio.toLocalTime(), horaFin));
        if (cubierta) {
            return Optional.empty();
        }
        String horario = bloques.stream()
                .map(b -> HORA.format(b.getHoraInicio()) + "-" + HORA.format(b.getHoraFin()))
                .collect(Collectors.joining(", "));
        return Optional.of("Fuera del horario de atención del doctor el %s (%s).".formatted(dia, horario));
    }
}
