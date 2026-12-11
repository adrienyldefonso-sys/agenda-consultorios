import { beforeEach, describe, expect, it, vi } from 'vitest'

import { api, ErrorApi, sesion } from './cliente'
import type { Tokens } from './tipos'

const json = (cuerpo: unknown, status = 200) =>
  new Response(JSON.stringify(cuerpo), { status, headers: { 'Content-Type': 'application/json' } })

const tokens = (n: number): Tokens => ({
  tokenAcceso: `acceso-${n}`,
  tipo: 'Bearer',
  expiraEn: 900,
  tokenRefresco: `refresco-${n}`,
  usuario: { id: 2, nombreCompleto: 'Recepción', email: 'r@x.pe', rol: 'RECEPCION', consultorioId: 1, doctorId: null },
})

const autorizacion = (llamada: unknown[]) => (llamada[1] as RequestInit).headers as Record<string, string>

describe('cliente de la API', () => {
  const fetchFalso = vi.fn<typeof fetch>()

  beforeEach(() => {
    sesion.limpiar()
    fetchFalso.mockReset()
    vi.stubGlobal('fetch', fetchFalso)
  })

  it('envía el token de acceso y devuelve el JSON', async () => {
    sesion.guardar(tokens(1))
    fetchFalso.mockResolvedValueOnce(json([{ id: 1 }]))

    await expect(api('/doctores')).resolves.toEqual([{ id: 1 }])
    expect(fetchFalso.mock.calls[0][0]).toBe('/api/v1/doctores')
    expect(autorizacion(fetchFalso.mock.calls[0]).Authorization).toBe('Bearer acceso-1')
  })

  it('convierte un ProblemDetail en ErrorApi con su código', async () => {
    sesion.guardar(tokens(1))
    fetchFalso.mockResolvedValueOnce(
      json({ status: 409, title: 'Conflicto', detail: 'El doctor ya tiene una cita', codigo: 'CITA_CRUZADA' }, 409),
    )

    const error = await api('/citas', { metodo: 'POST', cuerpo: {} }).catch((e: unknown) => e)
    expect(error).toBeInstanceOf(ErrorApi)
    expect((error as ErrorApi).codigo).toBe('CITA_CRUZADA')
    expect((error as ErrorApi).message).toBe('El doctor ya tiene una cita')
  })

  it('con 401 renueva los tokens una vez y repite la llamada', async () => {
    sesion.guardar(tokens(1))
    fetchFalso
      .mockResolvedValueOnce(json({ status: 401 }, 401))
      .mockResolvedValueOnce(json(tokens(2)))
      .mockResolvedValueOnce(json({ ok: true }))

    await expect(api('/auth/me')).resolves.toEqual({ ok: true })
    expect(fetchFalso.mock.calls[1][0]).toBe('/api/v1/auth/refresh')
    expect(JSON.parse(String((fetchFalso.mock.calls[1][1] as RequestInit).body))).toEqual({
      tokenRefresco: 'refresco-1',
    })
    expect(autorizacion(fetchFalso.mock.calls[2]).Authorization).toBe('Bearer acceso-2')
    expect(sesion.tokenRefresco()).toBe('refresco-2')
  })

  it('varias llamadas con 401 a la vez comparten un solo refresco (el backend detecta reutilización)', async () => {
    sesion.guardar(tokens(1))
    let refrescos = 0
    fetchFalso.mockImplementation(async (url, init) => {
      if (String(url).endsWith('/auth/refresh')) {
        refrescos++
        await new Promise((r) => setTimeout(r, 10))
        return json(tokens(2))
      }
      const cabeceras = (init as RequestInit).headers as Record<string, string>
      return cabeceras.Authorization === 'Bearer acceso-2' ? json({ ok: true }) : json({ status: 401 }, 401)
    })

    await Promise.all([api('/citas'), api('/doctores'), api('/servicios')])
    expect(refrescos).toBe(1)
  })

  it('si el refresco falla, cierra la sesión local', async () => {
    sesion.guardar(tokens(1))
    const oyente = vi.fn()
    sesion.suscribir(oyente)
    fetchFalso
      .mockResolvedValueOnce(json({ status: 401 }, 401))
      .mockResolvedValueOnce(json({ status: 401, codigo: 'TOKEN_REUTILIZADO' }, 401))

    await expect(api('/citas')).rejects.toMatchObject({ codigo: 'TOKEN_REUTILIZADO' })
    expect(sesion.tokenRefresco()).toBeNull()
    expect(oyente).toHaveBeenLastCalledWith(null)
  })

  it('arma la consulta sin valores vacíos y con listas repetidas', async () => {
    sesion.guardar(tokens(1))
    fetchFalso.mockResolvedValueOnce(json({}))

    await api('/citas', { parametros: { desde: '2026-12-01T00:00:00', doctorId: null, q: '', estado: ['PENDIENTE', 'CONFIRMADA'] } })
    expect(fetchFalso.mock.calls[0][0]).toBe(
      '/api/v1/citas?desde=2026-12-01T00%3A00%3A00&estado=PENDIENTE&estado=CONFIRMADA',
    )
  })
})
