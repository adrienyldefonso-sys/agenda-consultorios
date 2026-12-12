import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'

import { buscarPacientes } from '../api/servicios'
import type { Paciente } from '../api/tipos'
import { useRetrasado } from '../util/useRetrasado'
import { claseControl } from './ui'

/** Autocompletado de pacientes por nombre, documento o teléfono. */
export function BuscadorPaciente({
  id,
  seleccionado,
  onSeleccionar,
  invalido,
}: {
  id?: string
  seleccionado: Paciente | null
  onSeleccionar: (paciente: Paciente | null) => void
  invalido?: boolean
}) {
  const [texto, setTexto] = useState('')
  const busqueda = useRetrasado(texto.trim())
  const { data, isFetching } = useQuery({
    queryKey: ['pacientes', 'buscar', busqueda],
    queryFn: () => buscarPacientes(busqueda, 0, 8),
    enabled: busqueda.length >= 2 && !seleccionado,
  })

  if (seleccionado) {
    return (
      <div className="flex items-center justify-between rounded-lg border border-teal-200 bg-teal-50 px-3 py-2">
        <div>
          <p className="text-sm font-medium text-slate-900">{seleccionado.nombreCompleto}</p>
          <p className="text-xs text-slate-500">
            {seleccionado.tipoDocumento} {seleccionado.numeroDocumento} · {seleccionado.telefono}
          </p>
        </div>
        <button
          type="button"
          className="text-sm font-medium text-teal-700 hover:underline"
          onClick={() => {
            onSeleccionar(null)
            setTexto('')
          }}
        >
          Cambiar
        </button>
      </div>
    )
  }

  const resultados = data?.contenido ?? []
  return (
    <div className="relative">
      <input
        id={id}
        type="search"
        value={texto}
        onChange={(e) => setTexto(e.target.value)}
        placeholder="Escribe nombre, DNI o celular"
        aria-invalid={invalido}
        autoComplete="off"
        className={claseControl}
      />
      {busqueda.length >= 2 && (
        <ul
          role="listbox"
          className="absolute z-10 mt-1 max-h-60 w-full overflow-auto rounded-lg border border-slate-200 bg-white py-1 shadow-lg"
        >
          {isFetching && resultados.length === 0 && <li className="px-3 py-2 text-sm text-slate-500">Buscando…</li>}
          {!isFetching && resultados.length === 0 && (
            <li className="px-3 py-2 text-sm text-slate-500">Sin resultados. Regístralo en Pacientes.</li>
          )}
          {resultados.map((p) => (
            <li key={p.id} role="option" aria-selected={false}>
              <button
                type="button"
                onClick={() => onSeleccionar(p)}
                className="w-full px-3 py-2 text-left hover:bg-slate-50"
              >
                <span className="block text-sm text-slate-900">{p.nombreCompleto}</span>
                <span className="block text-xs text-slate-500">
                  {p.numeroDocumento} · {p.telefono}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
