import type { PacienteFormulario } from '../api/tipos'

/** Validación en el navegador; el backend vuelve a validar todo. */
export function validarPaciente(datos: PacienteFormulario): Record<string, string> {
  const errores: Record<string, string> = {}
  if (!datos.nombres.trim()) errores.nombres = 'Los nombres son obligatorios'
  if (!datos.apellidos.trim()) errores.apellidos = 'Los apellidos son obligatorios'
  const documento = datos.numeroDocumento.trim()
  if (!documento) errores.numeroDocumento = 'El número de documento es obligatorio'
  else if (datos.tipoDocumento === 'DNI' && !/^\d{8}$/.test(documento))
    errores.numeroDocumento = 'El DNI tiene 8 dígitos'
  const celular = datos.telefono.replace(/[\s-]/g, '').replace(/^\+?51/, '')
  if (!/^9\d{8}$/.test(celular)) errores.telefono = 'Celular peruano de 9 dígitos que empieza en 9'
  if (datos.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(datos.email)) errores.email = 'El correo no es válido'
  if (datos.canalPreferido === 'EMAIL' && !datos.email) errores.email = 'Indica el correo si es su canal preferido'
  if (datos.canalPreferido === 'TELEGRAM' && !datos.telegramChatId)
    errores.telegramChatId = 'Indica el chat de Telegram si es su canal preferido'
  return errores
}
