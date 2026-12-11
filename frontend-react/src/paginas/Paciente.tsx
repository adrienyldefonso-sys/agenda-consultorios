import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { eliminarPaciente, obtenerPaciente } from '../api/servicios'
import { AlertaError } from '../componentes/AlertaError'
import { FormularioPaciente } from '../componentes/FormularioPaciente'
import { PanelConsentimientos } from '../componentes/PanelConsentimientos'
import { Boton, Insignia, Modal, Spinner } from '../componentes/ui'
import { useSesion } from '../sesion/contexto'
import { CANAL } from '../util/etiquetas'

export function PaginaPaciente() {
  const { id } = useParams()
  const pacienteId = Number(id)
  const { tieneRol } = useSesion()
  const navegar = useNavigate()
  const cliente = useQueryClient()
  const [editando, setEditando] = useState(false)
  const [confirmarBorrado, setConfirmarBorrado] = useState(false)

  const { data: paciente, isPending, error } = useQuery({
    queryKey: ['paciente', pacienteId],
    queryFn: () => obtenerPaciente(pacienteId),
    enabled: Number.isFinite(pacienteId),
  })

  const borrar = useMutation({
    mutationFn: () => eliminarPaciente(pacienteId),
    onSuccess: async () => {
      await cliente.invalidateQueries({ queryKey: ['pacientes'] })
      navegar('/pacientes', { replace: true })
    },
  })

  if (isPending) {
    return (
      <div className="flex justify-center py-10 text-teal-600">
        <Spinner className="size-6" />
      </div>
    )
  }
  if (error || !paciente) {
    return (
      <div className="space-y-3">
        <AlertaError error={error} />
        <Link to="/pacientes" className="text-sm font-medium text-teal-700">
          ← Volver a pacientes
        </Link>
      </div>
    )
  }

  const recepcion = tieneRol('ADMIN', 'RECEPCION')

  return (
    <div className="space-y-5">
      <Link to="/pacientes" className="text-sm font-medium text-teal-700 hover:underline">
        ← Pacientes
      </Link>

      <div className="flex flex-wrap items-start gap-3">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">{paciente.nombreCompleto}</h1>
          <p className="text-sm text-slate-500">
            {paciente.tipoDocumento} {paciente.numeroDocumento}
          </p>
        </div>
        <div className="ml-auto flex gap-2">
          {recepcion && (
            <Boton variante="secundario" onClick={() => setEditando(true)}>
              Editar
            </Boton>
          )}
          {tieneRol('ADMIN') && (
            <Boton variante="peligro" onClick={() => setConfirmarBorrado(true)}>
              Eliminar
            </Boton>
          )}
        </div>
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        <section className="rounded-2xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
          <h2 className="mb-3 font-semibold text-slate-900">Datos de contacto</h2>
          <dl className="grid grid-cols-2 gap-3 text-sm">
            <Dato titulo="Celular">{paciente.telefono}</Dato>
            <Dato titulo="Correo">{paciente.email ?? '—'}</Dato>
            <Dato titulo="Fecha de nacimiento">{paciente.fechaNacimiento ?? '—'}</Dato>
            <Dato titulo="Canal preferido">{CANAL[paciente.canalPreferido]}</Dato>
            <Dato titulo="Recordatorios">
              {paciente.aceptaRecordatorios ? (
                <Insignia clase="bg-teal-100 text-teal-800">Activos</Insignia>
              ) : (
                <Insignia clase="bg-slate-100 text-slate-600">Sin consentimiento</Insignia>
              )}
            </Dato>
            {paciente.notas && (
              <div className="col-span-2">
                <Dato titulo="Notas">{paciente.notas}</Dato>
              </div>
            )}
          </dl>
        </section>

        {recepcion && (
          <section className="rounded-2xl bg-white p-5 shadow-sm ring-1 ring-slate-200">
            <h2 className="font-semibold text-slate-900">Consentimientos</h2>
            <p className="mb-3 text-sm text-slate-500">
              Sin consentimiento vigente no se envían recordatorios (Ley 29733 y política de WhatsApp).
            </p>
            <PanelConsentimientos pacienteId={paciente.id} editable={recepcion} />
          </section>
        )}
      </div>

      <Modal abierto={editando} titulo="Editar paciente" ancho="max-w-2xl" onCerrar={() => setEditando(false)}>
        {editando && (
          <FormularioPaciente paciente={paciente} onCancelar={() => setEditando(false)} onListo={() => setEditando(false)} />
        )}
      </Modal>

      <Modal abierto={confirmarBorrado} titulo="Eliminar paciente" onCerrar={() => setConfirmarBorrado(false)}>
        <div className="space-y-4">
          <p className="text-sm text-slate-700">
            {paciente.nombreCompleto} dejará de aparecer en las búsquedas. Su historial de citas se conserva y, si
            vuelve, se restaura al registrarlo con el mismo documento.
          </p>
          <AlertaError error={borrar.error} />
          <div className="flex justify-end gap-2">
            <Boton variante="secundario" onClick={() => setConfirmarBorrado(false)}>
              Cancelar
            </Boton>
            <Boton variante="peligro" cargando={borrar.isPending} onClick={() => borrar.mutate()}>
              Eliminar
            </Boton>
          </div>
        </div>
      </Modal>
    </div>
  )
}

function Dato({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-medium tracking-wide text-slate-500 uppercase">{titulo}</dt>
      <dd className="mt-0.5 text-slate-900">{children}</dd>
    </div>
  )
}
