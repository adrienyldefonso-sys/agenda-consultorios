import { ErrorApi } from '../api/cliente'

/**
 * Muestra un error del backend (ProblemDetail) en lenguaje claro: el detalle, la lista de
 * campos inválidos y los motivos (por ejemplo, por qué un horario no está disponible).
 */
export function AlertaError({ error, titulo }: { error: unknown; titulo?: string }) {
  if (!error) return null
  const problema = error instanceof ErrorApi ? error.problema : null
  const mensaje =
    problema?.detail ??
    (error instanceof TypeError
      ? 'No se pudo conectar con el servidor. Revisa tu conexión o que el backend esté encendido.'
      : error instanceof Error
        ? error.message
        : 'Ocurrió un error inesperado.')

  return (
    <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
      <p className="font-medium">{titulo ?? problema?.title ?? 'No se pudo completar la acción'}</p>
      <p className="mt-0.5">{mensaje}</p>
      {problema?.errores && problema.errores.length > 0 && (
        <ul className="mt-2 list-disc space-y-0.5 pl-5">
          {problema.errores.map((e) => (
            <li key={e.campo + e.mensaje}>
              <span className="font-medium">{e.campo}</span>: {e.mensaje}
            </li>
          ))}
        </ul>
      )}
      {problema?.motivos && problema.motivos.length > 0 && (
        <ul className="mt-2 list-disc space-y-0.5 pl-5">
          {problema.motivos.map((m) => (
            <li key={m}>{m}</li>
          ))}
        </ul>
      )}
    </div>
  )
}
