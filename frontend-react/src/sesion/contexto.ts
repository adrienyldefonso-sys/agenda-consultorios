import { createContext, use } from 'react'

import type { Rol, Usuario } from '../api/tipos'

export interface Sesion {
  usuario: Usuario | null
  /** true mientras se intenta recuperar la sesión guardada al abrir la página. */
  cargando: boolean
  entrar: (email: string, password: string) => Promise<void>
  salir: () => Promise<void>
  tieneRol: (...roles: Rol[]) => boolean
}

export const Contexto = createContext<Sesion | null>(null)

export function useSesion() {
  const contexto = use(Contexto)
  if (!contexto) {
    throw new Error('useSesion debe usarse dentro de <ProveedorSesion>')
  }
  return contexto
}
