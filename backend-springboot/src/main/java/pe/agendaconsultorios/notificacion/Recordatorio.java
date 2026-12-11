package pe.agendaconsultorios.notificacion;

import java.time.Duration;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import pe.agendaconsultorios.cita.Cita;
import pe.agendaconsultorios.paciente.CanalNotificacion;

/**
 * Un mensaje de recordatorio de una cita por un canal. La clave única
 * (cita, tipo, canal) impide mandar dos veces lo mismo por el mismo canal aunque el
 * scheduler corra varias veces sobre la misma cita.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "recordatorios")
public class Recordatorio {

    /** Máximo de recordatorios.ultimo_error. */
    static final int LARGO_ERROR = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cita_id", nullable = false, updatable = false)
    private Cita cita;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private TipoRecordatorio tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private CanalNotificacion canal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoRecordatorio estado = EstadoRecordatorio.PENDIENTE;

    /** Teléfono, correo o chat_id al que se envió. */
    @Column(nullable = false, length = 150)
    private String destino;

    @Column(length = 100)
    private String plantilla;

    @Column(name = "fecha_programada", nullable = false)
    private LocalDateTime fechaProgramada;

    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    @Column(name = "entregado_en")
    private LocalDateTime entregadoEn;

    @Column(name = "leido_en")
    private LocalDateTime leidoEn;

    @Enumerated(EnumType.STRING)
    @Column(name = "respuesta")
    private RespuestaPaciente respuesta;

    @Column(name = "respondido_en")
    private LocalDateTime respondidoEn;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false)
    private int intentos;

    @Column(name = "proximo_intento_en")
    private LocalDateTime proximoIntentoEn;

    /** wamid de WhatsApp, Message-ID del correo o message_id de Telegram. */
    @Column(name = "id_mensaje_externo", length = 100)
    private String idMensajeExterno;

    @Column(name = "ultimo_error", length = LARGO_ERROR)
    private String ultimoError;

    @Column(name = "creado_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadoEn;

    public static Recordatorio nuevo(Cita cita, TipoRecordatorio tipo, CanalNotificacion canal, String destino,
            String plantilla, LocalDateTime programado) {
        Recordatorio recordatorio = new Recordatorio();
        recordatorio.cita = cita;
        recordatorio.tipo = tipo;
        recordatorio.canal = canal;
        recordatorio.destino = destino;
        recordatorio.plantilla = plantilla;
        recordatorio.fechaProgramada = programado;
        return recordatorio;
    }

    // ------------------------------------------------------------------
    // Envío y reintentos
    // ------------------------------------------------------------------

    public void marcarEnviado(String idExterno, LocalDateTime ahora) {
        this.intentos++;
        this.estado = EstadoRecordatorio.ENVIADO;
        this.fechaEnvio = ahora;
        this.idMensajeExterno = idExterno;
        this.ultimoError = null;
        this.proximoIntentoEn = null;
    }

    /**
     * Registra un intento fallido. Mientras queden intentos, programa el siguiente con
     * espera creciente (base, 2×base, 4×base...). Devuelve true si ya no habrá más intentos.
     */
    public boolean registrarFallo(String error, int maxIntentos, Duration esperaBase, LocalDateTime ahora) {
        this.intentos++;
        return fallar(error, maxIntentos, esperaBase, ahora);
    }

    /**
     * WhatsApp aceptó el mensaje pero luego avisó por el webhook que no pudo entregarlo:
     * el intento ya se contó al enviarlo, así que solo se reprograma.
     */
    public boolean registrarFalloInformado(String error, int maxIntentos, Duration esperaBase, LocalDateTime ahora) {
        return fallar(error, maxIntentos, esperaBase, ahora);
    }

    private boolean fallar(String error, int maxIntentos, Duration esperaBase, LocalDateTime ahora) {
        this.estado = EstadoRecordatorio.FALLIDO;
        this.ultimoError = recortar(error);
        if (intentos >= maxIntentos) {
            this.proximoIntentoEn = null;
            return true;
        }
        this.proximoIntentoEn = ahora.plus(esperaBase.multipliedBy(1L << (intentos - 1)));
        return false;
    }

    /** Se agotaron los intentos y no habrá más envíos por este canal. */
    public boolean estaAgotado() {
        return estado == EstadoRecordatorio.FALLIDO && proximoIntentoEn == null;
    }

    public void cancelar(String motivo) {
        this.estado = EstadoRecordatorio.CANCELADO;
        this.proximoIntentoEn = null;
        this.ultimoError = recortar(motivo);
    }

    // ------------------------------------------------------------------
    // Estados que informa el webhook de WhatsApp
    // ------------------------------------------------------------------

    /** Avanza a ENTREGADO o LEIDO sin retroceder si los avisos llegan desordenados. */
    public void registrarEntrega(EstadoRecordatorio nuevo, LocalDateTime cuando) {
        if (nuevo == EstadoRecordatorio.ENTREGADO || nuevo == EstadoRecordatorio.LEIDO) {
            if (entregadoEn == null) {
                entregadoEn = cuando;
            }
            if (nuevo == EstadoRecordatorio.LEIDO && leidoEn == null) {
                leidoEn = cuando;
            }
        }
        if (nuevo.nivelEntrega() > estado.nivelEntrega()) {
            this.estado = nuevo;
        }
    }

    public boolean yaRespondido() {
        return respuesta != null;
    }

    public void registrarRespuesta(RespuestaPaciente respuesta, LocalDateTime ahora) {
        this.respuesta = respuesta;
        this.respondidoEn = ahora;
    }

    static String recortar(String texto) {
        return texto == null || texto.length() <= LARGO_ERROR ? texto : texto.substring(0, LARGO_ERROR);
    }
}
