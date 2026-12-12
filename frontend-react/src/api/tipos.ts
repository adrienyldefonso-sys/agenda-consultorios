// Tipos de la API REST del backend (DTOs record de Spring Boot).
// Las fechas viajan como texto en hora local de Lima, sin zona: "2026-12-15T10:30:00".

export type Rol = 'ADMIN' | 'RECEPCION' | 'DOCTOR'

export interface Usuario {
  id: number
  nombreCompleto: string
  email: string
  rol: Rol
  consultorioId: number
  doctorId: number | null
}

export interface Tokens {
  tokenAcceso: string
  tipo: string
  expiraEn: number
  tokenRefresco: string
  usuario: Usuario
}

export interface Pagina<T> {
  contenido: T[]
  pagina: number
  tamanio: number
  totalElementos: number
  totalPaginas: number
  esUltima: boolean
}

export type EstadoCita =
  | 'PENDIENTE'
  | 'CONFIRMADA'
  | 'EN_ESPERA'
  | 'ATENDIDA'
  | 'CANCELADA'
  | 'NO_ASISTIO'
  | 'REGISTRO_ERRONEO'

export type MedioConfirmacion = 'WHATSAPP' | 'EMAIL' | 'TELEGRAM' | 'TELEFONO' | 'PRESENCIAL'
export type CanceladaPor = 'PACIENTE' | 'CONSULTORIO' | 'DOCTOR' | 'SISTEMA'
export type Canal = 'WHATSAPP' | 'EMAIL' | 'TELEGRAM'
export type TipoDocumento = 'DNI' | 'CE' | 'PASAPORTE'
export type Sexo = 'FEMENINO' | 'MASCULINO' | 'OTRO' | 'NO_INDICA'

export interface Cita {
  id: number
  paciente: { id: number; nombreCompleto: string; telefono: string }
  doctor: { id: number; nombreCompleto: string; especialidad: string | null }
  servicio: { id: number; nombre: string; color: string | null } | null
  inicio: string
  fin: string
  motivo: string | null
  origen: string
  estado: EstadoCita
  estadoFhir: string
  confirmadaEn: string | null
  confirmadaVia: MedioConfirmacion | null
  llegadaEn: string | null
  canceladaEn: string | null
  canceladaPorTipo: CanceladaPor | null
  motivoCancelacion: string | null
  notas: string | null
  citaAnteriorId: number | null
  version: number
}

export interface CitaNueva {
  pacienteId: number
  doctorId: number
  servicioId?: number | null
  inicio: string
  fin?: string | null
  motivo?: string | null
  notas?: string | null
  forzarFueraDeHorario?: boolean
}

export interface Reprogramacion {
  inicio: string
  fin?: string | null
  doctorId?: number | null
  solicitadaPor?: CanceladaPor
  motivo?: string | null
  forzarFueraDeHorario?: boolean
}

export interface Doctor {
  id: number
  nombres: string
  apellidos: string
  nombreCompleto: string
  especialidad: string | null
  numeroColegiatura: string | null
  duracionCitaMin: number
}

export interface Servicio {
  id: number
  nombre: string
  descripcion: string | null
  duracionMin: number
  precio: number | null
  color: string | null
  instruccionesPaciente: string | null
}

export interface Paciente {
  id: number
  nombres: string
  apellidos: string
  nombreCompleto: string
  tipoDocumento: TipoDocumento
  numeroDocumento: string
  fechaNacimiento: string | null
  sexo: Sexo | null
  telefono: string
  email: string | null
  telegramChatId: string | null
  canalPreferido: Canal
  aceptaRecordatorios: boolean
  notas: string | null
  version: number
}

export interface PacienteFormulario {
  nombres: string
  apellidos: string
  tipoDocumento: TipoDocumento
  numeroDocumento: string
  fechaNacimiento: string | null
  sexo: Sexo | null
  telefono: string
  email: string | null
  telegramChatId: string | null
  canalPreferido: Canal
  notas: string | null
  version?: number
}

export type TipoConsentimiento =
  | 'TRATAMIENTO_DATOS'
  | 'RECORDATORIOS_WHATSAPP'
  | 'RECORDATORIOS_EMAIL'
  | 'RECORDATORIOS_TELEGRAM'
  | 'PUBLICIDAD'

export type MedioConsentimiento = 'FORMULARIO_WEB' | 'FIRMA_PRESENCIAL' | 'RESPUESTA_WHATSAPP' | 'OTRO'

export interface Consentimiento {
  id: number
  tipo: TipoConsentimiento
  otorgado: boolean
  medio: MedioConsentimiento
  versionTexto: string
  evidencia: string | null
  registradoPor: number | null
  registradoEn: string
}

export interface ConsentimientosPaciente {
  pacienteId: number
  aceptaRecordatorios: boolean
  vigentes: Record<TipoConsentimiento, boolean>
  historial: Consentimiento[]
}

export interface ConsentimientoNuevo {
  tipo: TipoConsentimiento
  otorgado: boolean
  medio: MedioConsentimiento
  versionTexto: string
  evidencia?: string | null
}

export type EstadoRecordatorio = 'PENDIENTE' | 'ENVIADO' | 'ENTREGADO' | 'LEIDO' | 'FALLIDO' | 'CANCELADO'

export interface Recordatorio {
  id: number
  tipo: string
  canal: Canal
  estado: EstadoRecordatorio
  intentos: number
  fechaProgramada: string
  fechaEnvio: string | null
  entregadoEn: string | null
  leidoEn: string | null
  respuesta: 'CONFIRMA' | 'CANCELA' | 'REPROGRAMAR' | null
  respondidoEn: string | null
  proximoIntentoEn: string | null
  ultimoError: string | null
}

/** Error del backend en formato Problem Details (RFC 9457) con el código estable "codigo". */
export interface ProblemDetail {
  type?: string
  title?: string
  status: number
  detail?: string
  codigo?: string
  errores?: { campo: string; mensaje: string }[]
  motivos?: string[]
}
