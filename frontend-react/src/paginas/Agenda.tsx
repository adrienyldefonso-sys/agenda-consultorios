import type { DateSelectArg, EventClickArg, EventDropArg, EventInput } from '@fullcalendar/core'
import esLocale from '@fullcalendar/core/locales/es'
import dayGridPlugin from '@fullcalendar/daygrid'
import interactionPlugin, { type EventResizeDoneArg } from '@fullcalendar/interaction'
import listPlugin from '@fullcalendar/list'
import FullCalendar from '@fullcalendar/react'
import timeGridPlugin from '@fullcalendar/timegrid'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useState } from 'react'

import { ErrorApi } from '../api/cliente'
import { listarCitas, listarDoctores, reprogramarCita } from '../api/servicios'
import type { CanceladaPor, Cita } from '../api/tipos'
import { AlertaError } from '../componentes/AlertaError'
import { DetalleCita } from '../componentes/DetalleCita'
import { FormularioCita, type DatosIniciales } from '../componentes/FormularioCita'
import { Boton, Campo, Modal, Spinner, claseControl } from '../componentes/ui'
import { useSesion } from '../sesion/contexto'
import { CANCELADA_POR, ESTADO_CITA } from '../util/etiquetas'
import { aIsoLocal, desdeIsoLocal, fechaHoraLarga, hora } from '../util/fechas'

const EDITABLES = new Set(['PENDIENTE', 'CONFIRMADA'])
const INACTIVAS = new Set(['CANCELADA', 'NO_ASISTIO'])

interface Movimiento {
  cita: Cita
  inicio: Date
  fin: Date
  deshacer: () => void
}

export function PaginaAgenda() {
  const { usuario, tieneRol } = useSesion()
  const puedeAgendar = tieneRol('ADMIN', 'RECEPCION')
  const [rango, setRango] = useState<{ desde: string; hasta: string } | null>(null)
  const [doctorId, setDoctorId] = useState<number | null>(null)
  const [nueva, setNueva] = useState<DatosIniciales | null>(null)
  const [detalle, setDetalle] = useState<number | null>(null)
  const [movimiento, setMovimiento] = useState<Movimiento | null>(null)

  const doctores = useQuery({ queryKey: ['doctores'], queryFn: listarDoctores, staleTime: 300_000 })
  const citas = useQuery({
    queryKey: ['citas', rango?.desde, rango?.hasta, doctorId],
    queryFn: () => listarCitas(rango!.desde, rango!.hasta, doctorId),
    enabled: rango !== null,
    placeholderData: keepPreviousData,
  })

  const eventos = useMemo<EventInput[]>(
    () =>
      (citas.data ?? []).map((cita) => ({
        id: String(cita.id),
        title: cita.paciente.nombreCompleto + (cita.servicio ? ` · ${cita.servicio.nombre}` : ''),
        start: desdeIsoLocal(cita.inicio),
        end: desdeIsoLocal(cita.fin),
        backgroundColor: ESTADO_CITA[cita.estado].color,
        borderColor: cita.servicio?.color ?? ESTADO_CITA[cita.estado].color,
        classNames: INACTIVAS.has(cita.estado) ? ['cita-inactiva'] : [],
        editable: puedeAgendar && EDITABLES.has(cita.estado),
        extendedProps: { cita },
      })),
    [citas.data, puedeAgendar],
  )

  const movil = typeof window !== 'undefined' && window.innerWidth < 640

  function alMover(arg: EventDropArg | EventResizeDoneArg) {
    const { event } = arg
    if (!event.start || !event.end) {
      arg.revert()
      return
    }
    setMovimiento({
      cita: event.extendedProps.cita as Cita,
      inicio: event.start,
      fin: event.end,
      deshacer: arg.revert,
    })
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end gap-3">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">Agenda</h1>
          <p className="text-sm text-slate-500">
            {puedeAgendar ? 'Arrastra una cita para reprogramarla o selecciona un horario libre para agendar.' : 'Tus citas.'}
          </p>
        </div>
        <div className="ml-auto flex flex-wrap items-end gap-2">
          {usuario?.rol !== 'DOCTOR' && (
            <label className="flex flex-col gap-1 text-sm">
              <span className="font-medium text-slate-700">Doctor</span>
              <select
                value={doctorId ?? ''}
                onChange={(e) => setDoctorId(e.target.value ? Number(e.target.value) : null)}
                className={`${claseControl} min-w-52`}
              >
                <option value="">Todos los doctores</option>
                {doctores.data?.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.nombreCompleto}
                  </option>
                ))}
              </select>
            </label>
          )}
          {puedeAgendar && (
            <Boton onClick={() => setNueva({ inicio: siguienteMediaHora(), doctorId })}>+ Nueva cita</Boton>
          )}
        </div>
      </div>

      <AlertaError error={citas.error} titulo="No se pudo cargar la agenda" />

      <div className="relative rounded-2xl bg-white p-2 shadow-sm ring-1 ring-slate-200 sm:p-4">
        {citas.isFetching && (
          <div className="absolute top-3 right-3 z-10 text-teal-600">
            <Spinner />
          </div>
        )}
        <FullCalendar
          plugins={[timeGridPlugin, dayGridPlugin, listPlugin, interactionPlugin]}
          locale={esLocale}
          timeZone="local"
          initialView={movil ? 'timeGridDay' : 'timeGridWeek'}
          headerToolbar={
            movil
              ? { left: 'prev,next', center: 'title', right: 'timeGridDay,listWeek' }
              : { left: 'prev,next today', center: 'title', right: 'timeGridDay,timeGridWeek,dayGridMonth,listWeek' }
          }
          buttonText={{ today: 'Hoy', day: 'Día', week: 'Semana', month: 'Mes', list: 'Lista' }}
          height="auto"
          slotMinTime="07:00:00"
          slotMaxTime="21:00:00"
          slotDuration="00:15:00"
          slotLabelInterval="01:00"
          allDaySlot={false}
          nowIndicator
          weekends
          firstDay={1}
          eventTimeFormat={{ hour: '2-digit', minute: '2-digit', hour12: false }}
          slotLabelFormat={{ hour: '2-digit', minute: '2-digit', hour12: false }}
          events={eventos}
          selectable={puedeAgendar}
          selectMirror
          select={(arg: DateSelectArg) => {
            arg.view.calendar.unselect()
            setNueva({ inicio: arg.start, fin: arg.end, doctorId })
          }}
          eventClick={(arg: EventClickArg) => setDetalle(Number(arg.event.id))}
          eventDrop={alMover}
          eventResize={alMover}
          datesSet={(arg) => setRango({ desde: aIsoLocal(arg.start), hasta: aIsoLocal(arg.end) })}
        />
      </div>

      <Modal abierto={nueva !== null} titulo="Nueva cita" onCerrar={() => setNueva(null)}>
        {nueva && <FormularioCita iniciales={nueva} onListo={() => setNueva(null)} />}
      </Modal>

      <Modal abierto={detalle !== null} titulo="Detalle de la cita" onCerrar={() => setDetalle(null)}>
        {detalle !== null && <DetalleCita citaId={detalle} onCerrar={() => setDetalle(null)} />}
      </Modal>

      <Modal
        abierto={movimiento !== null}
        titulo="Reprogramar cita"
        onCerrar={() => {
          movimiento?.deshacer()
          setMovimiento(null)
        }}
      >
        {movimiento && <ConfirmarReprogramacion movimiento={movimiento} onListo={() => setMovimiento(null)} />}
      </Modal>
    </div>
  )
}

/** Confirma el arrastre: reprogramar cancela la cita original y crea una nueva enlazada (FHIR). */
function ConfirmarReprogramacion({ movimiento, onListo }: { movimiento: Movimiento; onListo: () => void }) {
  const cliente = useQueryClient()
  const [solicitadaPor, setSolicitadaPor] = useState<CanceladaPor>('PACIENTE')
  const [forzar, setForzar] = useState(false)
  const { cita, inicio, fin, deshacer } = movimiento

  const reprogramar = useMutation({
    mutationFn: () =>
      reprogramarCita(cita.id, {
        inicio: aIsoLocal(inicio),
        fin: aIsoLocal(fin),
        solicitadaPor,
        forzarFueraDeHorario: forzar,
      }),
    onSuccess: async () => {
      await cliente.invalidateQueries({ queryKey: ['citas'] })
      onListo()
    },
  })
  const fueraDeHorario =
    reprogramar.error instanceof ErrorApi && reprogramar.error.codigo === 'FUERA_DE_DISPONIBILIDAD'

  return (
    <div className="space-y-4">
      <p className="text-sm text-slate-700">
        <span className="font-medium">{cita.paciente.nombreCompleto}</span>
        <br />
        De <span className="first-letter:uppercase">{fechaHoraLarga(cita.inicio)}</span>
        <br />a <span className="font-medium">{fechaHoraLarga(aIsoLocal(inicio))}</span> – {hora(aIsoLocal(fin))}
      </p>
      <Campo etiqueta="¿Quién pidió el cambio?">
        {(props) => (
          <select
            {...props}
            value={solicitadaPor}
            onChange={(e) => setSolicitadaPor(e.target.value as CanceladaPor)}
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
      <AlertaError error={reprogramar.error} />
      {fueraDeHorario && (
        <label className="flex items-start gap-2 rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-900">
          <input type="checkbox" checked={forzar} onChange={(e) => setForzar(e.target.checked)} className="mt-0.5" />
          Registrar igual como sobrecupo autorizado
        </label>
      )}
      <div className="flex justify-end gap-2">
        <Boton
          variante="secundario"
          onClick={() => {
            deshacer()
            onListo()
          }}
        >
          Deshacer
        </Boton>
        <Boton cargando={reprogramar.isPending} onClick={() => reprogramar.mutate()}>
          Reprogramar
        </Boton>
      </div>
    </div>
  )
}

function siguienteMediaHora() {
  const fecha = new Date()
  fecha.setSeconds(0, 0)
  fecha.setMinutes(fecha.getMinutes() < 30 ? 30 : 60)
  return fecha
}
