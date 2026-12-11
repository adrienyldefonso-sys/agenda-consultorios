// El backend trabaja con hora local de Lima sin zona ("2026-12-15T10:30:00").
// El navegador de la recepción está en Lima, así que se usa la hora local del equipo.

const dos = (n: number) => String(n).padStart(2, '0')

/** Date → "AAAA-MM-DDTHH:mm:ss" en hora local, como lo espera la API. */
export function aIsoLocal(fecha: Date): string {
  return (
    `${fecha.getFullYear()}-${dos(fecha.getMonth() + 1)}-${dos(fecha.getDate())}` +
    `T${dos(fecha.getHours())}:${dos(fecha.getMinutes())}:${dos(fecha.getSeconds())}`
  )
}

/** "AAAA-MM-DDTHH:mm:ss" (hora local) → Date. */
export function desdeIsoLocal(texto: string): Date {
  const [fecha, hora = '00:00:00'] = texto.split('T')
  const [a, m, d] = fecha.split('-').map(Number)
  const [h, min, s = 0] = hora.split(':').map(Number)
  return new Date(a, m - 1, d, h, min, s)
}

/** Valor para un <input type="datetime-local"> ("AAAA-MM-DDTHH:mm"). */
export const aValorInput = (fecha: Date) => aIsoLocal(fecha).slice(0, 16)

/** Valor de un <input type="datetime-local"> → texto de la API (con segundos). */
export const desdeValorInput = (valor: string) => (valor.length === 16 ? `${valor}:00` : valor)

const formatoFechaHora = new Intl.DateTimeFormat('es-PE', {
  weekday: 'long',
  day: 'numeric',
  month: 'long',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
})
const formatoHora = new Intl.DateTimeFormat('es-PE', { hour: '2-digit', minute: '2-digit', hour12: false })
const formatoCorto = new Intl.DateTimeFormat('es-PE', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
})

/** "lunes, 15 de diciembre, 10:30" */
export const fechaHoraLarga = (texto: string) => formatoFechaHora.format(desdeIsoLocal(texto))
/** "10:30" */
export const hora = (texto: string) => formatoHora.format(desdeIsoLocal(texto))
/** "15/12/2026, 10:30" */
export const fechaHoraCorta = (texto: string | null) => (texto ? formatoCorto.format(desdeIsoLocal(texto)) : '—')
