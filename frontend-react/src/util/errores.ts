import { ErrorApi } from '../api/cliente'

/** Errores de validación por campo, para mostrarlos debajo de cada input. */
export function erroresPorCampo(error: unknown): Record<string, string> {
  if (!(error instanceof ErrorApi) || !error.problema.errores) return {}
  return Object.fromEntries(error.problema.errores.map((e) => [e.campo, e.mensaje]))
}
