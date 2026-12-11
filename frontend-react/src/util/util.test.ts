import { describe, expect, it } from 'vitest'

import type { PacienteFormulario } from '../api/tipos'
import { aIsoLocal, desdeIsoLocal, desdeValorInput } from './fechas'
import { validarPaciente } from './validacion'

describe('fechas en hora local', () => {
  it('convierte ida y vuelta sin cambiar la hora', () => {
    const texto = '2026-12-15T10:30:00'
    expect(aIsoLocal(desdeIsoLocal(texto))).toBe(texto)
  })

  it('agrega los segundos al valor de un input datetime-local', () => {
    expect(desdeValorInput('2026-12-15T10:30')).toBe('2026-12-15T10:30:00')
  })
})

describe('validación de pacientes', () => {
  const base: PacienteFormulario = {
    nombres: 'Carlos',
    apellidos: 'Ramírez',
    tipoDocumento: 'DNI',
    numeroDocumento: '45678912',
    fechaNacimiento: null,
    sexo: null,
    telefono: '987 654 321',
    email: null,
    telegramChatId: null,
    canalPreferido: 'WHATSAPP',
    notas: null,
  }

  it('acepta un celular peruano con espacios o con +51', () => {
    expect(validarPaciente(base)).toEqual({})
    expect(validarPaciente({ ...base, telefono: '+51987654321' })).toEqual({})
  })

  it('rechaza DNI sin 8 dígitos y celulares que no empiezan en 9', () => {
    const errores = validarPaciente({ ...base, numeroDocumento: '123', telefono: '012345678' })
    expect(errores.numeroDocumento).toBeDefined()
    expect(errores.telefono).toBeDefined()
  })

  it('pide el dato del canal preferido', () => {
    expect(validarPaciente({ ...base, canalPreferido: 'EMAIL' }).email).toBeDefined()
    expect(validarPaciente({ ...base, canalPreferido: 'TELEGRAM' }).telegramChatId).toBeDefined()
  })
})
