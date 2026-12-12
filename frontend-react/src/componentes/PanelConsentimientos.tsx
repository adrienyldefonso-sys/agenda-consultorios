import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'

import { consentimientosDe, registrarConsentimiento } from '../api/servicios'
import type { MedioConsentimiento, TipoConsentimiento } from '../api/tipos'
import { MEDIO_CONSENTIMIENTO, TIPO_CONSENTIMIENTO } from '../util/etiquetas'
import { fechaHoraCorta } from '../util/fechas'
import { AlertaError } from './AlertaError'
import { Boton, Campo, Insignia, Spinner, claseControl } from './ui'

/** Versión vigente del texto informativo que firma el paciente (Ley 29733). */
export const VERSION_TEXTO = '2026-12'

/**
 * Consentimientos del paciente: el estado vigente de cada uno y el historial completo.
 * Cada cambio es un registro nuevo con medio y evidencia; nada se edita ni se borra.
 */
export function PanelConsentimientos({ pacienteId, editable }: { pacienteId: number; editable: boolean }) {
  const cliente = useQueryClient()
  const { data, isPending, error } = useQuery({
    queryKey: ['consentimientos', pacienteId],
    queryFn: () => consentimientosDe(pacienteId),
  })
  const [cambio, setCambio] = useState<{ tipo: TipoConsentimiento; otorgar: boolean } | null>(null)
  const [medio, setMedio] = useState<MedioConsentimiento>('FIRMA_PRESENCIAL')
  const [evidencia, setEvidencia] = useState('')

  const registrar = useMutation({
    mutationFn: () =>
      registrarConsentimiento(pacienteId, {
        tipo: cambio!.tipo,
        otorgado: cambio!.otorgar,
        medio,
        versionTexto: VERSION_TEXTO,
        evidencia: evidencia.trim() || null,
      }),
    onSuccess: async (respuesta) => {
      cliente.setQueryData(['consentimientos', pacienteId], respuesta)
      setCambio(null)
      setEvidencia('')
      await cliente.invalidateQueries({ queryKey: ['paciente', pacienteId] })
      await cliente.invalidateQueries({ queryKey: ['pacientes'] })
    },
  })

  if (isPending) return <Spinner />
  if (error) return <AlertaError error={error} />

  function enviar(e: FormEvent) {
    e.preventDefault()
    registrar.mutate()
  }

  const pideEvidencia = cambio?.otorgar && medio !== 'FORMULARIO_WEB'

  return (
    <div className="space-y-4">
      <ul className="divide-y divide-slate-100 rounded-xl ring-1 ring-slate-200">
        {(Object.keys(TIPO_CONSENTIMIENTO) as TipoConsentimiento[]).map((tipo) => {
          const vigente = data.vigentes[tipo]
          return (
            <li key={tipo} className="flex flex-wrap items-center gap-3 px-4 py-3">
              <span className="text-sm text-slate-800">{TIPO_CONSENTIMIENTO[tipo]}</span>
              <Insignia clase={vigente ? 'bg-teal-100 text-teal-800' : 'bg-slate-100 text-slate-600'}>
                {vigente ? 'Acepta' : 'No acepta'}
              </Insignia>
              {editable && (
                <button
                  type="button"
                  className="ml-auto text-sm font-medium text-teal-700 hover:underline"
                  onClick={() => {
                    registrar.reset()
                    setCambio({ tipo, otorgar: !vigente })
                  }}
                >
                  {vigente ? 'Registrar revocación' : 'Registrar aceptación'}
                </button>
              )}
            </li>
          )
        })}
      </ul>

      {cambio && (
        <form onSubmit={enviar} className="space-y-3 rounded-xl bg-slate-50 p-4">
          <p className="text-sm font-medium text-slate-900">
            {cambio.otorgar ? 'Aceptación' : 'Revocación'}: {TIPO_CONSENTIMIENTO[cambio.tipo]}
          </p>
          <div className="grid gap-3 sm:grid-cols-2">
            <Campo etiqueta="Medio">
              {(p) => (
                <select
                  {...p}
                  value={medio}
                  onChange={(e) => setMedio(e.target.value as MedioConsentimiento)}
                  className={claseControl}
                >
                  {Object.entries(MEDIO_CONSENTIMIENTO).map(([v, t]) => (
                    <option key={v} value={v}>
                      {t}
                    </option>
                  ))}
                </select>
              )}
            </Campo>
            <Campo
              etiqueta={pideEvidencia ? 'Evidencia (obligatoria)' : 'Evidencia (opcional)'}
              ayuda="Código del documento firmado, id del mensaje…"
            >
              {(p) => (
                <input {...p} value={evidencia} onChange={(e) => setEvidencia(e.target.value)} className={claseControl} />
              )}
            </Campo>
          </div>
          <p className="text-xs text-slate-500">Texto informativo versión {VERSION_TEXTO}.</p>
          <AlertaError error={registrar.error} />
          <div className="flex justify-end gap-2">
            <Boton variante="fantasma" onClick={() => setCambio(null)}>
              Cancelar
            </Boton>
            <Boton type="submit" cargando={registrar.isPending} disabled={Boolean(pideEvidencia && !evidencia.trim())}>
              Registrar
            </Boton>
          </div>
        </form>
      )}

      {data.historial.length > 0 && (
        <details className="text-sm">
          <summary className="cursor-pointer font-medium text-slate-700">
            Historial ({data.historial.length} registros)
          </summary>
          <ul className="mt-2 space-y-1">
            {data.historial.map((c) => (
              <li key={c.id} className="text-slate-600">
                {fechaHoraCorta(c.registradoEn)} · {c.otorgado ? 'Aceptó' : 'Revocó'} {TIPO_CONSENTIMIENTO[c.tipo].toLowerCase()}{' '}
                · {MEDIO_CONSENTIMIENTO[c.medio].toLowerCase()}
                {c.evidencia && ` · ${c.evidencia}`}
              </li>
            ))}
          </ul>
        </details>
      )}
    </div>
  )
}
