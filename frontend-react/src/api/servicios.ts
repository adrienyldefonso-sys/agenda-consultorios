import { api, sesion } from './cliente'
import type {
  CanceladaPor,
  Cita,
  CitaNueva,
  ConsentimientoNuevo,
  ConsentimientosPaciente,
  Doctor,
  EstadoCita,
  MedioConfirmacion,
  Paciente,
  PacienteFormulario,
  Pagina,
  Recordatorio,
  Reprogramacion,
  Servicio,
  Tokens,
  Usuario,
} from './tipos'

// ---------------------------------------------------------------- Autenticación

export async function iniciarSesion(email: string, password: string) {
  const tokens = await api<Tokens>('/auth/login', { metodo: 'POST', cuerpo: { email, password }, publica: true })
  sesion.guardar(tokens)
  return tokens
}

export async function cerrarSesion() {
  const token = sesion.tokenRefresco()
  sesion.limpiar()
  if (token) {
    // Revoca el token en el servidor; si falla, igual se cerró en este navegador
    await api('/auth/logout', { metodo: 'POST', cuerpo: { tokenRefresco: token }, publica: true }).catch(() => {})
  }
}

export const usuarioActual = () => api<Usuario>('/auth/me')

// ---------------------------------------------------------------- Catálogos

export const listarDoctores = () => api<Doctor[]>('/doctores')
export const listarServicios = () => api<Servicio[]>('/servicios')

// ---------------------------------------------------------------- Citas

/** Todas las citas del rango (el backend pagina de 100 en 100 como máximo). */
export async function listarCitas(desde: string, hasta: string, doctorId?: number | null) {
  const citas: Cita[] = []
  for (let pagina = 0; ; pagina++) {
    const respuesta = await api<Pagina<Cita>>('/citas', {
      parametros: { desde, hasta, doctorId, page: pagina, size: 100, sort: 'inicio' },
    })
    citas.push(...respuesta.contenido)
    if (respuesta.esUltima || respuesta.contenido.length === 0) {
      return citas
    }
  }
}

export const obtenerCita = (id: number) => api<Cita>(`/citas/${id}`)
export const crearCita = (cita: CitaNueva) => api<Cita>('/citas', { metodo: 'POST', cuerpo: cita })
export const reprogramarCita = (id: number, datos: Reprogramacion) =>
  api<Cita>(`/citas/${id}/reprogramar`, { metodo: 'POST', cuerpo: datos })
export const confirmarCita = (id: number, via: MedioConfirmacion) =>
  api<Cita>(`/citas/${id}/confirmar`, { metodo: 'POST', cuerpo: { via } })
export const cancelarCita = (id: number, canceladaPor: CanceladaPor, motivo: string) =>
  api<Cita>(`/citas/${id}/cancelar`, { metodo: 'POST', cuerpo: { canceladaPor, motivo: motivo || null } })

/** Cambios de estado sin datos adicionales. */
export type AccionSimple = 'llegada' | 'atender' | 'no-asistio' | 'registro-erroneo'
export const accionCita = (id: number, accion: AccionSimple) => api<Cita>(`/citas/${id}/${accion}`, { metodo: 'POST' })

export const recordatoriosDeCita = (id: number) => api<Recordatorio[]>(`/citas/${id}/recordatorios`)

export const ESTADOS_ACTIVOS: EstadoCita[] = ['PENDIENTE', 'CONFIRMADA', 'EN_ESPERA', 'ATENDIDA']

// ---------------------------------------------------------------- Pacientes

export const buscarPacientes = (texto: string, pagina = 0, tamanio = 20) =>
  api<Pagina<Paciente>>('/pacientes', { parametros: { q: texto, page: pagina, size: tamanio } })
export const obtenerPaciente = (id: number) => api<Paciente>(`/pacientes/${id}`)
export const crearPaciente = (datos: PacienteFormulario) =>
  api<Paciente>('/pacientes', { metodo: 'POST', cuerpo: datos })
export const actualizarPaciente = (id: number, datos: PacienteFormulario) =>
  api<Paciente>(`/pacientes/${id}`, { metodo: 'PUT', cuerpo: datos })
export const eliminarPaciente = (id: number) => api<void>(`/pacientes/${id}`, { metodo: 'DELETE' })

export const consentimientosDe = (pacienteId: number) =>
  api<ConsentimientosPaciente>(`/pacientes/${pacienteId}/consentimientos`)
export const registrarConsentimiento = (pacienteId: number, datos: ConsentimientoNuevo) =>
  api<ConsentimientosPaciente>(`/pacientes/${pacienteId}/consentimientos`, { metodo: 'POST', cuerpo: datos })
