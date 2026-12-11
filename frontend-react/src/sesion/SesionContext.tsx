import { useEffect, useMemo, useState, type ReactNode } from 'react'

import { refrescarTokens, sesion } from '../api/cliente'
import { cerrarSesion, iniciarSesion } from '../api/servicios'
import type { Usuario } from '../api/tipos'
import { Contexto, type Sesion } from './contexto'

export function ProveedorSesion({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [cargando, setCargando] = useState(() => sesion.tokenRefresco() !== null)

  useEffect(() => {
    const desuscribir = sesion.suscribir((tokens) => setUsuario(tokens?.usuario ?? null))
    // Si hay un token de refresco guardado, se recupera la sesión sin pedir la contraseña
    if (sesion.tokenRefresco()) {
      refrescarTokens()
        .catch(() => sesion.limpiar())
        .finally(() => setCargando(false))
    }
    return desuscribir
  }, [])

  const valor = useMemo<Sesion>(
    () => ({
      usuario,
      cargando,
      entrar: async (email, password) => {
        await iniciarSesion(email, password)
      },
      salir: cerrarSesion,
      tieneRol: (...roles) => usuario !== null && roles.includes(usuario.rol),
    }),
    [usuario, cargando],
  )

  return <Contexto value={valor}>{children}</Contexto>
}
