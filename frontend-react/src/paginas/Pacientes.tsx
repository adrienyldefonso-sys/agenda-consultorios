import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { buscarPacientes } from '../api/servicios'
import { AlertaError } from '../componentes/AlertaError'
import { FormularioPaciente } from '../componentes/FormularioPaciente'
import { Boton, Insignia, Modal, Spinner, Vacio, claseControl } from '../componentes/ui'
import { useSesion } from '../sesion/contexto'
import { CANAL } from '../util/etiquetas'
import { useRetrasado } from '../util/useRetrasado'

export function PaginaPacientes() {
  const { tieneRol } = useSesion()
  const navegar = useNavigate()
  const [texto, setTexto] = useState('')
  const [pagina, setPagina] = useState(0)
  const [nuevo, setNuevo] = useState(false)
  const busqueda = useRetrasado(texto.trim())

  const { data, isPending, isFetching, error } = useQuery({
    queryKey: ['pacientes', 'lista', busqueda, pagina],
    queryFn: () => buscarPacientes(busqueda, pagina),
    placeholderData: keepPreviousData,
  })

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end gap-3">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">Pacientes</h1>
          <p className="text-sm text-slate-500">{data ? `${data.totalElementos} registrados` : ' '}</p>
        </div>
        <div className="ml-auto flex w-full gap-2 sm:w-auto">
          <input
            type="search"
            aria-label="Buscar pacientes"
            placeholder="Buscar por nombre, DNI o celular"
            value={texto}
            onChange={(e) => {
              setTexto(e.target.value)
              setPagina(0)
            }}
            className={`${claseControl} sm:w-72`}
          />
          {tieneRol('ADMIN', 'RECEPCION') && <Boton onClick={() => setNuevo(true)}>+ Nuevo</Boton>}
        </div>
      </div>

      <AlertaError error={error} />

      {isPending ? (
        <div className="flex justify-center py-10 text-teal-600">
          <Spinner className="size-6" />
        </div>
      ) : data && data.contenido.length === 0 ? (
        <Vacio titulo={busqueda ? 'Nadie coincide con la búsqueda' : 'Aún no hay pacientes'}>
          {busqueda ? 'Prueba con el DNI o el celular.' : 'Registra el primero con el botón Nuevo.'}
        </Vacio>
      ) : (
        <div className={`overflow-hidden rounded-2xl bg-white shadow-sm ring-1 ring-slate-200 ${isFetching ? 'opacity-70' : ''}`}>
          <table className="w-full text-left text-sm">
            <thead className="hidden bg-slate-50 text-xs tracking-wide text-slate-500 uppercase sm:table-header-group">
              <tr>
                <th className="px-4 py-2 font-medium">Paciente</th>
                <th className="px-4 py-2 font-medium">Documento</th>
                <th className="px-4 py-2 font-medium">Celular</th>
                <th className="px-4 py-2 font-medium">Recordatorios</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {data?.contenido.map((p) => (
                <tr
                  key={p.id}
                  className="flex cursor-pointer flex-col px-4 py-3 hover:bg-slate-50 sm:table-row sm:p-0"
                  onClick={() => navegar(`/pacientes/${p.id}`)}
                >
                  <td className="sm:px-4 sm:py-3">
                    <Link to={`/pacientes/${p.id}`} className="font-medium text-slate-900 hover:text-teal-700">
                      {p.nombreCompleto}
                    </Link>
                  </td>
                  <td className="text-slate-600 sm:px-4 sm:py-3">
                    {p.tipoDocumento} {p.numeroDocumento}
                  </td>
                  <td className="text-slate-600 sm:px-4 sm:py-3">{p.telefono}</td>
                  <td className="pt-1 sm:px-4 sm:py-3">
                    {p.aceptaRecordatorios ? (
                      <Insignia clase="bg-teal-100 text-teal-800">Sí · {CANAL[p.canalPreferido]}</Insignia>
                    ) : (
                      <Insignia clase="bg-slate-100 text-slate-600">Sin consentimiento</Insignia>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {data && data.totalPaginas > 1 && (
        <div className="flex items-center justify-end gap-2 text-sm">
          <Boton variante="secundario" disabled={pagina === 0} onClick={() => setPagina((n) => n - 1)}>
            Anterior
          </Boton>
          <span className="text-slate-600">
            Página {pagina + 1} de {data.totalPaginas}
          </span>
          <Boton variante="secundario" disabled={data.esUltima} onClick={() => setPagina((n) => n + 1)}>
            Siguiente
          </Boton>
        </div>
      )}

      <Modal abierto={nuevo} titulo="Nuevo paciente" ancho="max-w-2xl" onCerrar={() => setNuevo(false)}>
        <FormularioPaciente
          onCancelar={() => setNuevo(false)}
          onListo={(p) => {
            setNuevo(false)
            navegar(`/pacientes/${p.id}`)
          }}
        />
      </Modal>
    </div>
  )
}
