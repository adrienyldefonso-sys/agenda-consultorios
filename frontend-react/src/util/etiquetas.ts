import type {
  Canal,
  CanceladaPor,
  EstadoCita,
  EstadoRecordatorio,
  MedioConfirmacion,
  MedioConsentimiento,
  TipoConsentimiento,
} from '../api/tipos'

export const ESTADO_CITA: Record<EstadoCita, { texto: string; clase: string; color: string }> = {
  PENDIENTE: { texto: 'Pendiente', clase: 'bg-amber-100 text-amber-800', color: '#d97706' },
  CONFIRMADA: { texto: 'Confirmada', clase: 'bg-teal-100 text-teal-800', color: '#0d9488' },
  EN_ESPERA: { texto: 'En sala de espera', clase: 'bg-sky-100 text-sky-800', color: '#0284c7' },
  ATENDIDA: { texto: 'Atendida', clase: 'bg-slate-200 text-slate-700', color: '#64748b' },
  CANCELADA: { texto: 'Cancelada', clase: 'bg-rose-100 text-rose-800', color: '#e11d48' },
  NO_ASISTIO: { texto: 'No asistió', clase: 'bg-orange-100 text-orange-800', color: '#ea580c' },
  REGISTRO_ERRONEO: { texto: 'Anulada', clase: 'bg-slate-100 text-slate-500', color: '#94a3b8' },
}

export const MEDIO_CONFIRMACION: Record<MedioConfirmacion, string> = {
  TELEFONO: 'Por teléfono',
  PRESENCIAL: 'En persona',
  WHATSAPP: 'Por WhatsApp',
  EMAIL: 'Por correo',
  TELEGRAM: 'Por Telegram',
}

export const CANCELADA_POR: Record<CanceladaPor, string> = {
  PACIENTE: 'El paciente',
  CONSULTORIO: 'El consultorio',
  DOCTOR: 'El doctor',
  SISTEMA: 'El sistema',
}

export const CANAL: Record<Canal, string> = { WHATSAPP: 'WhatsApp', EMAIL: 'Correo', TELEGRAM: 'Telegram' }

export const ESTADO_RECORDATORIO: Record<EstadoRecordatorio, { texto: string; clase: string }> = {
  PENDIENTE: { texto: 'Por enviar', clase: 'bg-amber-100 text-amber-800' },
  ENVIADO: { texto: 'Enviado', clase: 'bg-sky-100 text-sky-800' },
  ENTREGADO: { texto: 'Entregado', clase: 'bg-teal-100 text-teal-800' },
  LEIDO: { texto: 'Leído', clase: 'bg-emerald-100 text-emerald-800' },
  FALLIDO: { texto: 'Falló', clase: 'bg-rose-100 text-rose-800' },
  CANCELADO: { texto: 'Cancelado', clase: 'bg-slate-100 text-slate-600' },
}

export const TIPO_CONSENTIMIENTO: Record<TipoConsentimiento, string> = {
  TRATAMIENTO_DATOS: 'Tratamiento de datos personales',
  RECORDATORIOS_WHATSAPP: 'Recordatorios por WhatsApp',
  RECORDATORIOS_EMAIL: 'Recordatorios por correo',
  RECORDATORIOS_TELEGRAM: 'Recordatorios por Telegram',
  PUBLICIDAD: 'Publicidad y promociones',
}

export const MEDIO_CONSENTIMIENTO: Record<MedioConsentimiento, string> = {
  FIRMA_PRESENCIAL: 'Firma en el consultorio',
  FORMULARIO_WEB: 'Formulario web',
  RESPUESTA_WHATSAPP: 'Respuesta por WhatsApp',
  OTRO: 'Otro medio',
}
