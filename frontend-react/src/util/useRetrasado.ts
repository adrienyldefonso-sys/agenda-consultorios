import { useEffect, useState } from 'react'

/** Retrasa un valor para no consultar la API en cada tecla. */
export function useRetrasado<T>(valor: T, ms = 300) {
  const [retrasado, setRetrasado] = useState(valor)
  useEffect(() => {
    const temporizador = setTimeout(() => setRetrasado(valor), ms)
    return () => clearTimeout(temporizador)
  }, [valor, ms])
  return retrasado
}
