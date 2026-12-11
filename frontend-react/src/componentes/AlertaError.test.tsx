import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { ErrorApi } from '../api/cliente'
import { erroresPorCampo } from '../util/errores'
import { AlertaError } from './AlertaError'

describe('AlertaError', () => {
  it('muestra el detalle y los motivos del ProblemDetail', () => {
    const error = new ErrorApi({
      status: 422,
      title: 'Regla de negocio no cumplida',
      detail: 'El horario no está disponible.',
      codigo: 'FUERA_DE_DISPONIBILIDAD',
      motivos: ['El 08/12/2026 es feriado: Inmaculada Concepción.'],
    })
    render(<AlertaError error={error} />)

    expect(screen.getByRole('alert')).toHaveTextContent('Regla de negocio no cumplida')
    expect(screen.getByText('El horario no está disponible.')).toBeInTheDocument()
    expect(screen.getByText(/Inmaculada Concepción/)).toBeInTheDocument()
  })

  it('explica un fallo de red en lenguaje claro', () => {
    render(<AlertaError error={new TypeError('Failed to fetch')} />)
    expect(screen.getByRole('alert')).toHaveTextContent('No se pudo conectar con el servidor')
  })

  it('no muestra nada sin error', () => {
    const { container } = render(<AlertaError error={null} />)
    expect(container).toBeEmptyDOMElement()
  })

  it('reparte los errores de validación por campo', () => {
    const error = new ErrorApi({
      status: 400,
      errores: [{ campo: 'telefono', mensaje: 'el celular no es válido' }],
    })
    expect(erroresPorCampo(error)).toEqual({ telefono: 'el celular no es válido' })
  })
})
