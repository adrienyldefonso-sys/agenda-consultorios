import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'

import { actualizarPaciente, crearPaciente } from '../api/servicios'
import type { Canal, Paciente, PacienteFormulario, Sexo, TipoDocumento } from '../api/tipos'
import { CANAL } from '../util/etiquetas'
import { erroresPorCampo } from '../util/errores'
import { validarPaciente } from '../util/validacion'
import { AlertaError } from './AlertaError'
import { Boton, Campo, claseControl } from './ui'

const VACIO: PacienteFormulario = {
  nombres: '',
  apellidos: '',
  tipoDocumento: 'DNI',
  numeroDocumento: '',
  fechaNacimiento: null,
  sexo: null,
  telefono: '',
  email: null,
  telegramChatId: null,
  canalPreferido: 'WHATSAPP',
  notas: null,
}

function desdePaciente(p: Paciente): PacienteFormulario {
  return {
    nombres: p.nombres,
    apellidos: p.apellidos,
    tipoDocumento: p.tipoDocumento,
    numeroDocumento: p.numeroDocumento,
    fechaNacimiento: p.fechaNacimiento,
    sexo: p.sexo,
    telefono: p.telefono,
    email: p.email,
    telegramChatId: p.telegramChatId,
    canalPreferido: p.canalPreferido,
    notas: p.notas,
    version: p.version,
  }
}

export function FormularioPaciente({
  paciente,
  onListo,
  onCancelar,
}: {
  paciente?: Paciente
  onListo: (guardado: Paciente) => void
  onCancelar: () => void
}) {
  const cliente = useQueryClient()
  const [datos, setDatos] = useState<PacienteFormulario>(paciente ? desdePaciente(paciente) : VACIO)
  const [locales, setLocales] = useState<Record<string, string>>({})

  const guardar = useMutation({
    mutationFn: (cuerpo: PacienteFormulario) =>
      paciente ? actualizarPaciente(paciente.id, cuerpo) : crearPaciente(cuerpo),
    onSuccess: async (guardado) => {
      cliente.setQueryData(['paciente', guardado.id], guardado)
      await cliente.invalidateQueries({ queryKey: ['pacientes'] })
      onListo(guardado)
    },
  })

  const errores = { ...erroresPorCampo(guardar.error), ...locales }
  const cambiar = <K extends keyof PacienteFormulario>(clave: K, valor: PacienteFormulario[K]) =>
    setDatos((d) => ({ ...d, [clave]: valor }))
  const texto = (valor: string) => (valor.trim() === '' ? null : valor)

  function enviar(e: FormEvent) {
    e.preventDefault()
    const encontrados = validarPaciente(datos)
    setLocales(encontrados)
    if (Object.keys(encontrados).length === 0) {
      guardar.mutate({ ...datos, nombres: datos.nombres.trim(), apellidos: datos.apellidos.trim() })
    }
  }

  return (
    <form onSubmit={enviar} className="space-y-4" noValidate>
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta="Nombres" error={errores.nombres}>
          {(p) => (
            <input {...p} value={datos.nombres} onChange={(e) => cambiar('nombres', e.target.value)} className={claseControl} />
          )}
        </Campo>
        <Campo etiqueta="Apellidos" error={errores.apellidos}>
          {(p) => (
            <input
              {...p}
              value={datos.apellidos}
              onChange={(e) => cambiar('apellidos', e.target.value)}
              className={claseControl}
            />
          )}
        </Campo>
        <Campo etiqueta="Documento" error={errores.numeroDocumento}>
          {(p) => (
            <div className="flex gap-2">
              <select
                aria-label="Tipo de documento"
                value={datos.tipoDocumento}
                onChange={(e) => cambiar('tipoDocumento', e.target.value as TipoDocumento)}
                className={`${claseControl} w-32`}
              >
                <option value="DNI">DNI</option>
                <option value="CE">C. extranjería</option>
                <option value="PASAPORTE">Pasaporte</option>
              </select>
              <input
                {...p}
                inputMode={datos.tipoDocumento === 'DNI' ? 'numeric' : 'text'}
                value={datos.numeroDocumento}
                onChange={(e) => cambiar('numeroDocumento', e.target.value)}
                className={claseControl}
              />
            </div>
          )}
        </Campo>
        <Campo etiqueta="Celular" error={errores.telefono} ayuda="Ej. 987 654 321">
          {(p) => (
            <input
              {...p}
              type="tel"
              inputMode="tel"
              value={datos.telefono}
              onChange={(e) => cambiar('telefono', e.target.value)}
              className={claseControl}
            />
          )}
        </Campo>
        <Campo etiqueta="Fecha de nacimiento" error={errores.fechaNacimiento}>
          {(p) => (
            <input
              {...p}
              type="date"
              value={datos.fechaNacimiento ?? ''}
              onChange={(e) => cambiar('fechaNacimiento', texto(e.target.value))}
              className={claseControl}
            />
          )}
        </Campo>
        <Campo etiqueta="Sexo">
          {(p) => (
            <select
              {...p}
              value={datos.sexo ?? ''}
              onChange={(e) => cambiar('sexo', (e.target.value || null) as Sexo | null)}
              className={claseControl}
            >
              <option value="">Sin indicar</option>
              <option value="FEMENINO">Femenino</option>
              <option value="MASCULINO">Masculino</option>
              <option value="OTRO">Otro</option>
              <option value="NO_INDICA">Prefiere no indicar</option>
            </select>
          )}
        </Campo>
        <Campo etiqueta="Correo" error={errores.email}>
          {(p) => (
            <input
              {...p}
              type="email"
              value={datos.email ?? ''}
              onChange={(e) => cambiar('email', texto(e.target.value))}
              className={claseControl}
            />
          )}
        </Campo>
        <Campo etiqueta="Chat de Telegram" error={errores.telegramChatId} ayuda="Opcional, para el canal de respaldo">
          {(p) => (
            <input
              {...p}
              value={datos.telegramChatId ?? ''}
              onChange={(e) => cambiar('telegramChatId', texto(e.target.value))}
              className={claseControl}
            />
          )}
        </Campo>
        <Campo etiqueta="Canal preferido para recordatorios">
          {(p) => (
            <select
              {...p}
              value={datos.canalPreferido}
              onChange={(e) => cambiar('canalPreferido', e.target.value as Canal)}
              className={claseControl}
            >
              {(Object.keys(CANAL) as Canal[]).map((c) => (
                <option key={c} value={c}>
                  {CANAL[c]}
                </option>
              ))}
            </select>
          )}
        </Campo>
      </div>
      <Campo etiqueta="Notas">
        {(p) => (
          <textarea
            {...p}
            rows={2}
            value={datos.notas ?? ''}
            onChange={(e) => cambiar('notas', texto(e.target.value))}
            className={claseControl}
          />
        )}
      </Campo>

      <AlertaError error={guardar.error} />

      <div className="flex justify-end gap-2">
        <Boton variante="secundario" onClick={onCancelar}>
          Cancelar
        </Boton>
        <Boton type="submit" cargando={guardar.isPending}>
          {paciente ? 'Guardar cambios' : 'Registrar paciente'}
        </Boton>
      </div>
    </form>
  )
}
