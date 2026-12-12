import { useEffect, useState, type FormEvent } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router'

import { AlertaError } from '../componentes/AlertaError'
import { Boton, Campo, claseControl } from '../componentes/ui'
import { useSesion } from '../sesion/contexto'

export function PaginaLogin() {
  const { usuario, entrar } = useSesion()
  const navegar = useNavigate()
  const ubicacion = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [lento, setLento] = useState(false)

  // En el plan gratuito el servidor se duerme tras 15 minutos sin uso y tarda cerca de un minuto en despertar
  useEffect(() => {
    if (!enviando) return
    const temporizador = setTimeout(() => setLento(true), 4000)
    return () => {
      clearTimeout(temporizador)
      setLento(false)
    }
  }, [enviando])

  const destino = (ubicacion.state as { desde?: string } | null)?.desde ?? '/agenda'
  if (usuario) {
    return <Navigate to={destino} replace />
  }

  async function enviar(e: FormEvent) {
    e.preventDefault()
    setEnviando(true)
    setError(null)
    try {
      await entrar(email.trim(), password)
      navegar(destino, { replace: true })
    } catch (err) {
      setError(err)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="flex min-h-dvh items-center justify-center bg-gradient-to-br from-teal-50 via-white to-sky-50 px-4">
      <div className="w-full max-w-sm">
        <div className="mb-6 flex flex-col items-center gap-2 text-center">
          <img src="/favicon.svg" alt="" className="size-12" />
          <h1 className="text-xl font-semibold text-slate-900">Agenda Consultorios</h1>
          <p className="text-sm text-slate-500">Citas y recordatorios por WhatsApp</p>
        </div>

        <form onSubmit={enviar} className="space-y-4 rounded-2xl bg-white p-6 shadow-sm ring-1 ring-slate-200" noValidate>
          <Campo etiqueta="Correo">
            {(props) => (
              <input
                {...props}
                type="email"
                autoComplete="username"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className={claseControl}
                placeholder="recepcion@consultorio.pe"
              />
            )}
          </Campo>
          <Campo etiqueta="Contraseña">
            {(props) => (
              <input
                {...props}
                type="password"
                autoComplete="current-password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className={claseControl}
              />
            )}
          </Campo>

          <AlertaError error={error} titulo="No se pudo iniciar sesión" />

          {lento && (
            <p role="status" className="rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-800 ring-1 ring-amber-200">
              El servidor está despertando, puede tardar hasta un minuto la primera vez.
            </p>
          )}

          <Boton type="submit" cargando={enviando} disabled={!email || !password} className="w-full">
            Ingresar
          </Boton>
        </form>

        {(import.meta.env.DEV || import.meta.env.VITE_MODO_DEMO === 'true') && (
          <p className="mt-4 text-center text-xs text-slate-500">
            Datos demo: recepcion@consultoriodemo.pe · Demo1234!
          </p>
        )}
      </div>
    </div>
  )
}
