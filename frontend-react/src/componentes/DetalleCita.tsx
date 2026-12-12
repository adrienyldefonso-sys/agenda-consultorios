import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'

import {
  accionCita,
  cancelarCita,
  confirmarCita,
  obtenerCita,
  recordatoriosDeCita,
  type AccionSimple,
} from '../api/servicios'
import type { CanceladaPor, Cita, MedioConfirmacion } from '../api/tipos'
import { useSesion } from '../sesion/contexto'
import {
  CANAL,
  CANCELADA_POR,
  ESTADO_CITA,
  ESTADO_RECORDATORIO,
  MEDIO_CONFIRMACION,
} from '../util/etiquetas'
import { desdeIsoLocal, fechaHoraCorta, fechaHoraLarga, hora } from '../util/fechas'
import { AlertaError } from './AlertaError'
import { Boton, Campo, Insignia, Spinner, claseControl } from './ui'

type Panel = 'ninguno' | 'confirmar' | 'cancelar'

export function DetalleCita({ citaId, onCerrar }: { citaId: number; onCerrar: () => void }) {
  const { tieneRol } = useSesion()
  const cliente = useQueryClient()
  const consulta = useQuery({ queryKey: ['cita', citaId], queryFn: () => obtenerCita(citaId) })
  const [panel, setPanel] = useState<Panel>('ninguno')
  const [via, setVia] = useState<MedioConfirmacion>('TELEFONO')
  const [canceladaPor, setCanceladaPor] = useState<CanceladaPor>('PACIENTE')
  const [motivo, setMotivo] = useState('')
  const [abiertoEn] = useState(() => Date.now())

  const accion = useMutation({
    mutationFn: (fn: () => Promise<Cita>) => fn(),
    onSuccess: async (cita) => {
      cliente.setQueryData(['cita', citaId], cita)
      setPanel('ninguno')
      await cliente.invalidateQueries({ queryKey: ['citas'] })
    },
  })

  if (consulta.isPending) {
    return (
      <div className="flex justify-center py-8 text-teal-600">
        <Spinner className="size-6" />
      </div>
    )
  }
  if (consulta.isError) {
    return <AlertaError error={consulta.error} />
  }

  const cita = consulta.data
  const estado = ESTADO_CITA[cita.estado]
  const recepcion = tieneRol('ADMIN', 'RECEPCION')
  const yaEmpezo = desdeIsoLocal(cita.inicio).getTime() <= abiertoEn
  const ejecutar = (simple: AccionSimple) => accion.mutate(() => accionCita(cita.id, simple))

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-lg font-semibold text-slate-900">{cita.paciente.nombreCompleto}</p>
          <p className="text-sm text-slate-600 first-letter:uppercase">
            {fechaHoraLarga(cita.inicio)} a {hora(cita.fin)}
          </p>
        </div>
        <Insignia clase={estado.clase}>{estado.texto}</Insignia>
      </div>

      <dl className="grid grid-cols-1 gap-x-6 gap-y-2 text-sm sm:grid-cols-2">
        <Dato titulo="Doctor">{cita.doctor.nombreCompleto}</Dato>
        <Dato titulo="Servicio">{cita.servicio?.nombre ?? '—'}</Dato>
        <Dato titulo="Celular">{cita.paciente.telefono}</Dato>
        <Dato titulo="Motivo">{cita.motivo ?? '—'}</Dato>
        {cita.confirmadaVia && (
          <Dato titulo="Confirmada">
            {MEDIO_CONFIRMACION[cita.confirmadaVia]} · {fechaHoraCorta(cita.confirmadaEn)}
          </Dato>
        )}
        {cita.canceladaPorTipo && (
          <Dato titulo="Cancelada por">
            {CANCELADA_POR[cita.canceladaPorTipo]}
            {cita.motivoCancelacion ? ` · ${cita.motivoCancelacion}` : ''}
          </Dato>
        )}
        {cita.notas && (
          <div className="sm:col-span-2">
            <Dato titulo="Notas">{cita.notas}</Dato>
          </div>
        )}
      </dl>

      <Link to={`/pacientes/${cita.paciente.id}`} className="inline-block text-sm font-medium text-teal-700 hover:underline">
        Ver ficha del paciente →
      </Link>

      <AlertaError error={accion.error} />

      {panel === 'confirmar' && (
        <div className="flex flex-wrap items-end gap-2 rounded-lg bg-slate-50 p-3">
          <div className="min-w-48 flex-1">
            <Campo etiqueta="¿Cómo confirmó?">
              {(props) => (
                <select
                  {...props}
                  value={via}
                  onChange={(e) => setVia(e.target.value as MedioConfirmacion)}
                  className={claseControl}
                >
                  {Object.entries(MEDIO_CONFIRMACION).map(([valor, texto]) => (
                    <option key={valor} value={valor}>
                      {texto}
                    </option>
                  ))}
                </select>
              )}
            </Campo>
          </div>
          <Boton cargando={accion.isPending} onClick={() => accion.mutate(() => confirmarCita(cita.id, via))}>
            Confirmar
          </Boton>
          <Boton variante="fantasma" onClick={() => setPanel('ninguno')}>
            Volver
          </Boton>
        </div>
      )}

      {panel === 'cancelar' && (
        <div className="space-y-3 rounded-lg bg-rose-50 p-3">
          <div className="grid gap-3 sm:grid-cols-2">
            <Campo etiqueta="¿Quién cancela?">
              {(props) => (
                <select
                  {...props}
                  value={canceladaPor}
                  onChange={(e) => setCanceladaPor(e.target.value as CanceladaPor)}
                  className={claseControl}
                >
                  {(['PACIENTE', 'CONSULTORIO', 'DOCTOR'] as const).map((v) => (
                    <option key={v} value={v}>
                      {CANCELADA_POR[v]}
                    </option>
                  ))}
                </select>
              )}
            </Campo>
            <Campo etiqueta="Motivo (opcional)">
              {(props) => (
                <input
                  {...props}
                  value={motivo}
                  maxLength={255}
                  onChange={(e) => setMotivo(e.target.value)}
                  className={claseControl}
                />
              )}
            </Campo>
          </div>
          <div className="flex justify-end gap-2">
            <Boton variante="fantasma" onClick={() => setPanel('ninguno')}>
              Volver
            </Boton>
            <Boton
              variante="peligro"
              cargando={accion.isPending}
              onClick={() => accion.mutate(() => cancelarCita(cita.id, canceladaPor, motivo.trim()))}
            >
              Cancelar la cita
            </Boton>
          </div>
        </div>
      )}

      {panel === 'ninguno' && (
        <div className="flex flex-wrap gap-2">
          {recepcion && cita.estado === 'PENDIENTE' && <Boton onClick={() => setPanel('confirmar')}>Confirmar</Boton>}
          {recepcion && (cita.estado === 'PENDIENTE' || cita.estado === 'CONFIRMADA') && (
            <>
              <Boton variante="secundario" cargando={accion.isPending} onClick={() => ejecutar('llegada')}>
                Llegó a la sala
              </Boton>
              {yaEmpezo && (
                <Boton variante="secundario" onClick={() => ejecutar('no-asistio')}>
                  No asistió
                </Boton>
              )}
              <Boton variante="secundario" onClick={() => setPanel('cancelar')}>
                Cancelar…
              </Boton>
            </>
          )}
          {tieneRol('ADMIN', 'DOCTOR') && cita.estado === 'EN_ESPERA' && (
            <Boton cargando={accion.isPending} onClick={() => ejecutar('atender')}>
              Marcar como atendida
            </Boton>
          )}
          {tieneRol('ADMIN') && cita.estado !== 'REGISTRO_ERRONEO' && cita.estado !== 'ATENDIDA' && (
            <Boton variante="fantasma" onClick={() => ejecutar('registro-erroneo')}>
              Anular (registro erróneo)
            </Boton>
          )}
          <Boton variante="fantasma" className="ml-auto" onClick={onCerrar}>
            Cerrar
          </Boton>
        </div>
      )}

      {recepcion && <Recordatorios citaId={cita.id} />}
    </div>
  )
}

function Dato({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-medium tracking-wide text-slate-500 uppercase">{titulo}</dt>
      <dd className="text-slate-900">{children}</dd>
    </div>
  )
}

function Recordatorios({ citaId }: { citaId: number }) {
  const { data, isPending, error } = useQuery({
    queryKey: ['recordatorios', citaId],
    queryFn: () => recordatoriosDeCita(citaId),
  })
  return (
    <section className="border-t border-slate-200 pt-4">
      <h3 className="mb-2 text-sm font-semibold text-slate-900">Recordatorios</h3>
      {isPending && <Spinner />}
      <AlertaError error={error} />
      {data && data.length === 0 && (
        <p className="text-sm text-slate-500">
          Aún no hay recordatorios. Se programan 24 horas antes si el paciente dio su consentimiento.
        </p>
      )}
      <ul className="space-y-2">
        {data?.map((r) => {
          const estado = ESTADO_RECORDATORIO[r.estado]
          return (
            <li key={r.id} className="rounded-lg border border-slate-200 px-3 py-2 text-sm">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-medium text-slate-900">{CANAL[r.canal]}</span>
                <Insignia clase={estado.clase}>{estado.texto}</Insignia>
                {r.respuesta && (
                  <Insignia clase="bg-violet-100 text-violet-800">
                    {r.respuesta === 'CONFIRMA' ? 'Paciente confirmó' : 'Paciente canceló'}
                  </Insignia>
                )}
                <span className="ml-auto text-xs text-slate-500">
                  {r.intentos} {r.intentos === 1 ? 'intento' : 'intentos'}
                </span>
              </div>
              <p className="mt-1 text-xs text-slate-500">
                Enviado {fechaHoraCorta(r.fechaEnvio)}
                {r.leidoEn && ` · leído ${fechaHoraCorta(r.leidoEn)}`}
                {r.proximoIntentoEn && ` · reintento ${fechaHoraCorta(r.proximoIntentoEn)}`}
              </p>
              {r.ultimoError && <p className="mt-1 text-xs text-rose-600">{r.ultimoError}</p>}
            </li>
          )
        })}
      </ul>
    </section>
  )
}
