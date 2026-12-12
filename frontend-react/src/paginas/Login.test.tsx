import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { sesion } from '../api/cliente'
import { ProveedorSesion } from '../sesion/SesionContext'
import { PaginaLogin } from './Login'

const json = (cuerpo: unknown, status = 200) =>
  new Response(JSON.stringify(cuerpo), { status, headers: { 'Content-Type': 'application/json' } })

function montar() {
  return render(
    <ProveedorSesion>
      <MemoryRouter initialEntries={['/login']}>
        <Routes>
          <Route path="/login" element={<PaginaLogin />} />
          <Route path="/agenda" element={<p>Agenda del día</p>} />
        </Routes>
      </MemoryRouter>
    </ProveedorSesion>,
  )
}

describe('inicio de sesión', () => {
  const fetchFalso = vi.fn<typeof fetch>()

  beforeEach(() => {
    sesion.limpiar()
    fetchFalso.mockReset()
    vi.stubGlobal('fetch', fetchFalso)
  })

  it('entra con credenciales correctas y lleva a la agenda', async () => {
    fetchFalso.mockResolvedValueOnce(
      json({
        tokenAcceso: 'a',
        tipo: 'Bearer',
        expiraEn: 900,
        tokenRefresco: 'r',
        usuario: { id: 2, nombreCompleto: 'Recepción', email: 'r@x.pe', rol: 'RECEPCION', consultorioId: 1, doctorId: null },
      }),
    )
    montar()

    await userEvent.type(screen.getByLabelText('Correo'), 'recepcion@consultoriodemo.pe')
    await userEvent.type(screen.getByLabelText('Contraseña'), 'Demo1234!')
    await userEvent.click(screen.getByRole('button', { name: 'Ingresar' }))

    expect(await screen.findByText('Agenda del día')).toBeInTheDocument()
    expect(sesion.tokenRefresco()).toBe('r')
  })

  it('muestra el mensaje del backend si la contraseña es incorrecta', async () => {
    fetchFalso.mockResolvedValueOnce(
      json({ status: 401, detail: 'Correo o contraseña incorrectos.', codigo: 'CREDENCIALES_INVALIDAS' }, 401),
    )
    montar()

    await userEvent.type(screen.getByLabelText('Correo'), 'recepcion@consultoriodemo.pe')
    await userEvent.type(screen.getByLabelText('Contraseña'), 'mala')
    await userEvent.click(screen.getByRole('button', { name: 'Ingresar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Correo o contraseña incorrectos.')
    expect(fetchFalso).toHaveBeenCalledTimes(1) // el login no intenta refrescar con 401
  })

  it('avisa que el servidor está despertando si el login tarda', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    try {
      fetchFalso.mockReturnValueOnce(new Promise(() => {})) // el servidor no responde todavía
      montar()

      const usuario = userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
      await usuario.type(screen.getByLabelText('Correo'), 'recepcion@consultoriodemo.pe')
      await usuario.type(screen.getByLabelText('Contraseña'), 'Demo1234!')
      await usuario.click(screen.getByRole('button', { name: /Ingresar/ }))

      expect(screen.queryByText(/servidor está despertando/)).not.toBeInTheDocument()
      await act(() => vi.advanceTimersByTimeAsync(4100))
      expect(screen.getByText(/servidor está despertando/)).toBeInTheDocument()
    } finally {
      vi.useRealTimers()
    }
  })
})
