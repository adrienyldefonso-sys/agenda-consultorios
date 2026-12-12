import { useState } from 'react'
import { NavLink, Outlet } from 'react-router'

import { useSesion } from '../sesion/contexto'

const ROL: Record<string, string> = { ADMIN: 'Administrador', RECEPCION: 'Recepción', DOCTOR: 'Doctor' }

const enlaces = [
  { a: '/agenda', texto: 'Agenda' },
  { a: '/pacientes', texto: 'Pacientes' },
]

export function Layout() {
  const { usuario, salir } = useSesion()
  const [menuAbierto, setMenuAbierto] = useState(false)

  const claseEnlace = ({ isActive }: { isActive: boolean }) =>
    `rounded-lg px-3 py-2 text-sm font-medium ${
      isActive ? 'bg-teal-50 text-teal-700' : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
    }`

  return (
    <div className="min-h-dvh bg-slate-50">
      <header className="sticky top-0 z-20 border-b border-slate-200 bg-white/90 backdrop-blur">
        <div className="mx-auto flex h-14 max-w-7xl items-center gap-4 px-4">
          <NavLink to="/agenda" className="flex items-center gap-2 font-semibold text-slate-900">
            <img src="/favicon.svg" alt="" className="size-7" />
            <span className="hidden sm:inline">Agenda Consultorios</span>
          </NavLink>

          <nav aria-label="Principal" className="hidden items-center gap-1 md:flex">
            {enlaces.map((e) => (
              <NavLink key={e.a} to={e.a} className={claseEnlace}>
                {e.texto}
              </NavLink>
            ))}
          </nav>

          <div className="ml-auto hidden items-center gap-3 md:flex">
            <div className="text-right leading-tight">
              <p className="text-sm font-medium text-slate-900">{usuario?.nombreCompleto}</p>
              <p className="text-xs text-slate-500">{usuario && ROL[usuario.rol]}</p>
            </div>
            <button
              type="button"
              onClick={() => void salir()}
              className="rounded-lg px-3 py-2 text-sm text-slate-600 hover:bg-slate-100"
            >
              Salir
            </button>
          </div>

          <button
            type="button"
            className="ml-auto rounded-lg p-2 text-slate-600 hover:bg-slate-100 md:hidden"
            aria-label="Abrir menú"
            aria-expanded={menuAbierto}
            onClick={() => setMenuAbierto((v) => !v)}
          >
            <svg viewBox="0 0 24 24" className="size-6" aria-hidden="true">
              <path d="M4 7h16M4 12h16M4 17h16" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
            </svg>
          </button>
        </div>

        {menuAbierto && (
          <nav aria-label="Menú móvil" className="border-t border-slate-200 px-4 py-2 md:hidden">
            <div className="flex flex-col gap-1">
              {enlaces.map((e) => (
                <NavLink key={e.a} to={e.a} className={claseEnlace} onClick={() => setMenuAbierto(false)}>
                  {e.texto}
                </NavLink>
              ))}
              <div className="mt-2 flex items-center justify-between border-t border-slate-100 pt-2">
                <span className="text-sm text-slate-600">
                  {usuario?.nombreCompleto} · {usuario && ROL[usuario.rol]}
                </span>
                <button type="button" onClick={() => void salir()} className="text-sm font-medium text-teal-700">
                  Salir
                </button>
              </div>
            </div>
          </nav>
        )}
      </header>

      <main className="mx-auto max-w-7xl px-4 py-5">
        <Outlet />
      </main>
    </div>
  )
}
