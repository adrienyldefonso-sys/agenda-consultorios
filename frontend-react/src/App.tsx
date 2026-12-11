import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router'
import { lazy, Suspense, type ReactNode } from 'react'

import { ErrorApi } from './api/cliente'
import { Layout } from './componentes/Layout'
import { Spinner } from './componentes/ui'
import { PaginaLogin } from './paginas/Login'
import { useSesion } from './sesion/contexto'
import { ProveedorSesion } from './sesion/SesionContext'

// FullCalendar pesa la mitad del bundle: cada página se descarga cuando se visita
const PaginaAgenda = lazy(() => import('./paginas/Agenda').then((m) => ({ default: m.PaginaAgenda })))
const PaginaPacientes = lazy(() => import('./paginas/Pacientes').then((m) => ({ default: m.PaginaPacientes })))
const PaginaPaciente = lazy(() => import('./paginas/Paciente').then((m) => ({ default: m.PaginaPaciente })))

const cargandoPagina = (
  <div className="flex min-h-dvh items-center justify-center text-teal-600">
    <Spinner className="size-8" />
  </div>
)

const clienteConsultas = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: true,
      // No reintentar errores del cliente (404, 403...): solo fallos de red o del servidor
      retry: (intentos, error) => intentos < 2 && !(error instanceof ErrorApi && error.estado < 500),
    },
  },
})

function RutaProtegida({ children }: { children: ReactNode }) {
  const { usuario, cargando } = useSesion()
  const ubicacion = useLocation()
  if (cargando) {
    return cargandoPagina
  }
  if (!usuario) {
    return <Navigate to="/login" replace state={{ desde: ubicacion.pathname }} />
  }
  return children
}

export default function App() {
  return (
    <QueryClientProvider client={clienteConsultas}>
      <ProveedorSesion>
        <BrowserRouter>
          <Suspense fallback={cargandoPagina}>
          <Routes>
            <Route path="/login" element={<PaginaLogin />} />
            <Route
              element={
                <RutaProtegida>
                  <Layout />
                </RutaProtegida>
              }
            >
              <Route path="/agenda" element={<PaginaAgenda />} />
              <Route path="/pacientes" element={<PaginaPacientes />} />
              <Route path="/pacientes/:id" element={<PaginaPaciente />} />
            </Route>
            <Route path="*" element={<Navigate to="/agenda" replace />} />
          </Routes>
          </Suspense>
        </BrowserRouter>
      </ProveedorSesion>
    </QueryClientProvider>
  )
}
