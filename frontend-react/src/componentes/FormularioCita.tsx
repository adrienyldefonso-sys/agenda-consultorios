import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'

import { ErrorApi } from '../api/cliente'
import { crearCita, listarDoctores, listarServicios } from '../api/servicios'
import type { Paciente } from '../api/tipos'
import { aValorInput, desdeIsoLocal, aIsoLocal, desdeValorInput } from '../util/fechas'
import { erroresPorCampo } from '../util/errores'
import { AlertaError } from './AlertaError'
import { BuscadorPaciente } from './BuscadorPaciente'
import { Boton, Campo, claseControl } from './ui'

export interface DatosIniciales {
  inicio: Date
  fin?: Date
  doctorId?: number | null
}

export function FormularioCita({ iniciales, onListo }: { iniciales: DatosIniciales; onListo: () => void }) {
  const cliente = useQueryClient()
  const doctores = useQuery({ queryKey: ['doctores'], queryFn: listarDoctores, staleTime: 300_000 })
  const servicios = useQuery({ queryKey: ['servicios'], queryFn: listarServicios, staleTime: 300_000 })

  const [paciente, setPaciente] = useState<Paciente | null>(null)
  const [doctorId, setDoctorId] = useState<string>(iniciales.doctorId ? String(iniciales.doctorId) : '')
  const [servicioId, setServicioId] = useState('')
  const [inicio, setInicio] = useState(aValorInput(iniciales.inicio))
  const minutosIniciales = iniciales.fin
    ? Math.round((iniciales.fin.getTime() - iniciales.inicio.getTime()) / 60_000)
    : 0
  // 0 = usar la duración del servicio o del doctor (la calcula el backend)
  const [duracion, setDuracion] = useState(minutosIniciales > 15 ? minutosIniciales : 0)
  const [motivo, setMotivo] = useState('')
  const [notas, setNotas] = useState('')
  const [forzar, setForzar] = useState(false)
  const [faltantes, setFaltantes] = useState<Record<string, string>>({})

  const guardar = useMutation({
    mutationFn: () => {
      const inicioTexto = desdeValorInput(inicio)
      const fin = duracion > 0 ? aIsoLocal(new Date(desdeIsoLocal(inicioTexto).getTime() + duracion * 60_000)) : null
      return crearCita({
        pacienteId: paciente!.id,
        doctorId: Number(doctorId),
        servicioId: servicioId ? Number(servicioId) : null,
        inicio: inicioTexto,
        fin,
        motivo: motivo.trim() || null,
        notas: notas.trim() || null,
        forzarFueraDeHorario: forzar,
      })
    },
    onSuccess: async () => {
      await cliente.invalidateQueries({ queryKey: ['citas'] })
      onListo()
    },
  })

  const fueraDeHorario = guardar.error instanceof ErrorApi && guardar.error.codigo === 'FUERA_DE_DISPONIBILIDAD'
  const errores = { ...erroresPorCampo(guardar.error), ...faltantes }

  function enviar(e: FormEvent) {
    e.preventDefault()
    const nuevos: Record<string, string> = {}
    if (!paciente) nuevos.pacienteId = 'Elige un paciente'
    if (!doctorId) nuevos.doctorId = 'Elige un doctor'
    if (!inicio) nuevos.inicio = 'Indica la fecha y hora'
    setFaltantes(nuevos)
    if (Object.keys(nuevos).length === 0) guardar.mutate()
  }

  return (
    <form onSubmit={enviar} className="space-y-4" noValidate>
      <Campo etiqueta="Paciente" error={errores.pacienteId}>
        {({ id }) => (
          <BuscadorPaciente
            id={id}
            seleccionado={paciente}
            onSeleccionar={setPaciente}
            invalido={Boolean(errores.pacienteId)}
          />
        )}
      </Campo>

      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="Doctor" error={errores.doctorId}>
          {(props) => (
            <select {...props} value={doctorId} onChange={(e) => setDoctorId(e.target.value)} className={claseControl}>
              <option value="">Elige…</option>
              {doctores.data?.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.nombreCompleto}
                  {d.especialidad ? ` · ${d.especialidad}` : ''}
                </option>
              ))}
            </select>
          )}
        </Campo>
        <Campo etiqueta="Servicio" ayuda="Define la duración por defecto">
          {(props) => (
            <select
              {...props}
              value={servicioId}
              onChange={(e) => {
                setServicioId(e.target.value)
                setDuracion(0)
              }}
              className={claseControl}
            >
              <option value="">Sin servicio</option>
              {servicios.data?.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.nombre} ({s.duracionMin} min)
                </option>
              ))}
            </select>
          )}
        </Campo>
        <Campo etiqueta="Fecha y hora" error={errores.inicio}>
          {(props) => (
            <input
              {...props}
              type="datetime-local"
              step={300}
              value={inicio}
              onChange={(e) => setInicio(e.target.value)}
              className={claseControl}
            />
          )}
        </Campo>
        <Campo etiqueta="Duración" error={errores.fin}>
          {(props) => (
            <select
              {...props}
              value={duracion}
              onChange={(e) => setDuracion(Number(e.target.value))}
              className={claseControl}
            >
              <option value={0}>Según el servicio o doctor</option>
              {[15, 20, 30, 45, 60, 90, 120].map((m) => (
                <option key={m} value={m}>
                  {m} minutos
                </option>
              ))}
            </select>
          )}
        </Campo>
      </div>

      <Campo etiqueta="Motivo" error={errores.motivo}>
        {(props) => (
          <input
            {...props}
            value={motivo}
            maxLength={255}
            onChange={(e) => setMotivo(e.target.value)}
            className={claseControl}
            placeholder="Control, dolor de muela…"
          />
        )}
      </Campo>
      <Campo etiqueta="Notas internas" error={errores.notas}>
        {(props) => (
          <textarea
            {...props}
            rows={2}
            value={notas}
            maxLength={2000}
            onChange={(e) => setNotas(e.target.value)}
            className={claseControl}
          />
        )}
      </Campo>

      <AlertaError error={guardar.error} />
      {fueraDeHorario && (
        <label className="flex items-start gap-2 rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-900">
          <input type="checkbox" checked={forzar} onChange={(e) => setForzar(e.target.checked)} className="mt-0.5" />
          Registrar igual como sobrecupo autorizado
        </label>
      )}

      <div className="flex justify-end gap-2 pt-1">
        <Boton variante="secundario" onClick={onListo}>
          Cancelar
        </Boton>
        <Boton type="submit" cargando={guardar.isPending}>
          Agendar cita
        </Boton>
      </div>
    </form>
  )
}
