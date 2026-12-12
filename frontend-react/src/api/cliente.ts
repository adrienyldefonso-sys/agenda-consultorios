import type { ProblemDetail, Tokens } from './tipos'

/**
 * Cliente HTTP de la API.
 *
 * - El token de acceso (15 min) vive solo en memoria; el de refresco (7 días) en localStorage
 *   para no pedir la contraseña cada vez que se recarga la página.
 * - Si una llamada responde 401, renueva los tokens una vez y la repite.
 * - El refresco es "de un solo vuelo": si varias llamadas reciben 401 a la vez, todas esperan
 *   la misma renovación. Es importante porque el backend detecta la reutilización de un token
 *   de refresco y, si dos pestañas o llamadas usaran el mismo, cerraría todas las sesiones.
 */

const BASE = (import.meta.env.VITE_API_URL ?? '').replace(/\/$/, '') + '/api/v1'
const CLAVE_REFRESCO = 'agenda.tokenRefresco'

/** Error de la API con el ProblemDetail ya interpretado. */
export class ErrorApi extends Error {
  readonly problema: ProblemDetail

  constructor(problema: ProblemDetail) {
    super(problema.detail ?? problema.title ?? `Error ${problema.status}`)
    this.name = 'ErrorApi'
    this.problema = problema
  }

  get estado() {
    return this.problema.status
  }

  get codigo() {
    return this.problema.codigo
  }
}

type Oyente = (tokens: Tokens | null) => void

let tokenAcceso: string | null = null
let refrescoEnCurso: Promise<Tokens> | null = null
const oyentes = new Set<Oyente>()

export const sesion = {
  guardar(tokens: Tokens) {
    tokenAcceso = tokens.tokenAcceso
    localStorage.setItem(CLAVE_REFRESCO, tokens.tokenRefresco)
    oyentes.forEach((o) => o(tokens))
  },
  limpiar() {
    tokenAcceso = null
    localStorage.removeItem(CLAVE_REFRESCO)
    oyentes.forEach((o) => o(null))
  },
  tokenRefresco() {
    return localStorage.getItem(CLAVE_REFRESCO)
  },
  /** Avisa cuando los tokens cambian (login, refresco o cierre de sesión). */
  suscribir(oyente: Oyente) {
    oyentes.add(oyente)
    return () => {
      oyentes.delete(oyente)
    }
  },
}

/** Renueva el par de tokens. Las llamadas simultáneas comparten la misma promesa. */
export function refrescarTokens(): Promise<Tokens> {
  if (!refrescoEnCurso) {
    const token = sesion.tokenRefresco()
    refrescoEnCurso = (async () => {
      if (!token) {
        throw new ErrorApi({ status: 401, codigo: 'NO_AUTENTICADO', detail: 'Inicia sesión para continuar.' })
      }
      const respuesta = await fetch(`${BASE}/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ tokenRefresco: token }),
      })
      if (!respuesta.ok) {
        sesion.limpiar()
        throw await leerError(respuesta)
      }
      const tokens = (await respuesta.json()) as Tokens
      sesion.guardar(tokens)
      return tokens
    })().finally(() => {
      refrescoEnCurso = null
    })
  }
  return refrescoEnCurso
}

export interface Opciones {
  metodo?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  cuerpo?: unknown
  parametros?: Record<string, string | number | boolean | null | undefined | (string | number)[]>
  /** Para login y refresco: no adjunta token ni reintenta con 401. */
  publica?: boolean
}

export async function api<T>(ruta: string, opciones: Opciones = {}): Promise<T> {
  const respuesta = await enviar(ruta, opciones)
  if (respuesta.status === 401 && !opciones.publica && sesion.tokenRefresco()) {
    await refrescarTokens()
    return procesar<T>(await enviar(ruta, opciones))
  }
  return procesar<T>(respuesta)
}

function enviar(ruta: string, { metodo = 'GET', cuerpo, parametros, publica }: Opciones) {
  const cabeceras: Record<string, string> = { Accept: 'application/json' }
  if (cuerpo !== undefined) {
    cabeceras['Content-Type'] = 'application/json'
  }
  if (!publica && tokenAcceso) {
    cabeceras.Authorization = `Bearer ${tokenAcceso}`
  }
  return fetch(BASE + ruta + consulta(parametros), {
    method: metodo,
    headers: cabeceras,
    body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
  })
}

async function procesar<T>(respuesta: Response): Promise<T> {
  if (!respuesta.ok) {
    throw await leerError(respuesta)
  }
  if (respuesta.status === 204 || respuesta.headers.get('Content-Length') === '0') {
    return undefined as T
  }
  const texto = await respuesta.text()
  return (texto ? JSON.parse(texto) : undefined) as T
}

async function leerError(respuesta: Response): Promise<ErrorApi> {
  if (respuesta.headers.get('x-agenda-aviso') === 'respuesta-de-otro-servidor') {
    return new ErrorApi({
      status: respuesta.status,
      title: 'El backend no es el de la agenda',
      detail:
        'Respondió otro programa en el puerto del backend (pidió usuario y contraseña Basic). ' +
        'Revisa que Spring Boot esté corriendo o usa otro puerto con BACKEND_URL (ver README).',
    })
  }
  try {
    const problema = (await respuesta.json()) as ProblemDetail
    return new ErrorApi({ ...problema, status: problema.status ?? respuesta.status })
  } catch {
    return new ErrorApi({
      status: respuesta.status,
      detail:
        respuesta.status >= 500
          ? 'El servidor tuvo un problema. Inténtalo de nuevo en unos segundos.'
          : `La solicitud falló (${respuesta.status}).`,
    })
  }
}

function consulta(parametros: Opciones['parametros']) {
  if (!parametros) {
    return ''
  }
  const busqueda = new URLSearchParams()
  for (const [clave, valor] of Object.entries(parametros)) {
    if (valor === undefined || valor === null || valor === '') continue
    if (Array.isArray(valor)) {
      valor.forEach((v) => busqueda.append(clave, String(v)))
    } else {
      busqueda.append(clave, String(valor))
    }
  }
  const texto = busqueda.toString()
  return texto ? `?${texto}` : ''
}
