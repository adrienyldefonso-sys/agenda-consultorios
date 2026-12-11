package pe.agendaconsultorios.notificacion.canal;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import pe.agendaconsultorios.notificacion.PropiedadesNotificaciones;
import pe.agendaconsultorios.paciente.CanalNotificacion;
import pe.agendaconsultorios.paciente.Paciente;

/**
 * Correo por SMTP. Con Gmail se usa smtp.gmail.com:587 y una contraseña de aplicación
 * (spring.mail.*). Si no hay servidor configurado, el canal queda no disponible.
 */
@Component
public class CorreoCanal implements CanalEnvio {

    private static final Logger log = LoggerFactory.getLogger(CorreoCanal.class);
    private static final String ASUNTO = "Recordatorio de tu cita";

    private final PropiedadesNotificaciones.Correo config;
    private final ObjectProvider<JavaMailSender> remitente;

    public CorreoCanal(PropiedadesNotificaciones propiedades, ObjectProvider<JavaMailSender> remitente) {
        this.config = propiedades.correo();
        this.remitente = remitente;
    }

    @Override
    public CanalNotificacion canal() {
        return CanalNotificacion.EMAIL;
    }

    @Override
    public boolean disponible() {
        return config.habilitado() && StringUtils.hasText(config.remitente()) && remitente.getIfAvailable() != null;
    }

    @Override
    public Optional<String> destino(Paciente paciente) {
        return Optional.ofNullable(paciente.getEmail()).filter(StringUtils::hasText);
    }

    @Override
    public String enviar(MensajeRecordatorio mensaje) {
        JavaMailSender servidor = remitente.getIfAvailable();
        if (servidor == null) {
            throw new EnvioFallidoException("No hay servidor de correo configurado");
        }
        try {
            MimeMessage correo = servidor.createMimeMessage();
            MimeMessageHelper ayudante = new MimeMessageHelper(correo, false, "UTF-8");
            ayudante.setFrom(config.remitente());
            ayudante.setTo(mensaje.destino());
            ayudante.setSubject(ASUNTO);
            ayudante.setText(mensaje.textoPlano(), false);
            servidor.send(correo);
            // JavaMail genera el Message-ID al enviar; sirve para rastrear el correo en el servidor
            String idMensaje = Optional.ofNullable(correo.getMessageID())
                    .orElseGet(() -> "<" + UUID.randomUUID() + "@agenda-consultorios>");
            log.info("Recordatorio enviado por correo, Message-ID {}", idMensaje);
            return idMensaje;
        } catch (MessagingException | MailException e) {
            throw new EnvioFallidoException("No se pudo enviar el correo: " + e.getMessage(), e);
        }
    }
}
