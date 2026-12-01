/** Qué hace el cliente del monitor o del organizador ante los errores de un envío o un borrado (RF30). */
export type Reaccion = 'listaVias' | 'listaCompeticiones' | 'recargar' | 'mostrar';

/**
 * Decide la reacción a los códigos que devuelve el servidor (RF30). El error se muestra siempre
 * traducido; esto solo dice, además, adónde se vuelve:
 *  - VIA_NO_ASIGNADA: a la lista de vías del monitor, recargada;
 *  - RESULTADOS_CERRADOS: a la lista de competiciones (monitor) o a la pantalla de la competición (organizador);
 *  - PARTICIPANTE_NO_ENCONTRADO o RESULTADO_NO_ENCONTRADO: se recarga la pantalla con los datos actuales;
 *  - cualquier otro: solo se muestra.
 */
export function reaccionResultados(codigos: string[]): Reaccion {
  if (codigos.includes('VIA_NO_ASIGNADA')) {
    return 'listaVias';
  }
  if (codigos.includes('RESULTADOS_CERRADOS')) {
    return 'listaCompeticiones';
  }
  if (codigos.includes('PARTICIPANTE_NO_ENCONTRADO') || codigos.includes('RESULTADO_NO_ENCONTRADO')) {
    return 'recargar';
  }
  return 'mostrar';
}
