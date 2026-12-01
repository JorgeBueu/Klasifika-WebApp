import { CompeticionDetalle, EstadoCompeticion } from '../../../core/api/modelos';

/**
 * Cada paso del asistente (BORRADOR) y cada pestaña (resto de estados) es un "apartado" con
 * dirección propia: `competiciones/:id/<apartado>`.
 */
export type Apartado =
  | 'paso-1'
  | 'paso-2'
  | 'datos-basicos'
  | 'vias-monitores'
  | 'parellas'
  | 'participantes'
  | 'resultados'
  | 'publico';

/** Los apartados de cada estado, en el orden fijo de RF2. La lista se llama "participantes" en individual. */
export function apartadosDe(estado: EstadoCompeticion, individual: boolean): Apartado[] {
  const lista: Apartado = individual ? 'participantes' : 'parellas';
  switch (estado) {
    case 'BORRADOR':
      return ['paso-1', 'paso-2'];
    case 'EN_CURSO':
    case 'FINALIZADA':
      // "Resultados" también en FINALIZADA: la clasificación final y las fichas en solo lectura (spec 009, RF6)
      // "Público" siempre la última, desde INSCRIPCION_ABIERTA (spec 011, P25); en BORRADOR no existe (D76)
      return ['datos-basicos', 'vias-monitores', lista, 'resultados', 'publico'];
    default:
      return ['datos-basicos', 'vias-monitores', lista, 'publico'];
  }
}

/** El apartado que se abre al entrar en una competición (RF3). */
export function apartadoPorDefecto(estado: EstadoCompeticion, individual: boolean): Apartado {
  switch (estado) {
    case 'BORRADOR':
      return 'paso-1';
    case 'INSCRIPCION_ABIERTA':
      return individual ? 'participantes' : 'parellas';
    default:
      // EN_CURSO y FINALIZADA (D24): la clasificación, en directo o final
      return 'resultados';
  }
}

/**
 * El apartado que realmente se muestra para el segmento que viene en la dirección (RF4, B3, I1).
 * `pedido` es ese segmento (o null si la dirección no lo trae). Es idempotente: resolver el
 * resultado devuelve el mismo resultado, así que la dirección corregida no vuelve a corregirse.
 *
 * `alCargar` es true solo al abrir la pantalla (dirección escrita, enlace o recarga) y no tras
 * "Seguinte": si no, una competición guardada con 0 bloques y 0 vías no llegaría nunca al paso 2 (D3).
 */
export function resolverApartado(
  pedido: string | null,
  d: CompeticionDetalle,
  opciones: { alCargar: boolean },
): Apartado {
  const individual = d.personasPorEquipo === 1;
  // "parellas" y "participantes" son la misma pestaña: la dirección antigua vale en las dos modalidades.
  const buscado = pedido === 'parellas' || pedido === 'participantes' ? (individual ? 'participantes' : 'parellas') : pedido;
  const validos = apartadosDe(d.estado, individual);
  if (buscado === null || !validos.includes(buscado as Apartado)) {
    return apartadoPorDefecto(d.estado, individual);
  }
  if (buscado === 'paso-2' && opciones.alCargar && d.numBloques === 0 && d.numVias === 0) {
    return 'paso-1';
  }
  return buscado as Apartado;
}

/** A dónde ir tras un cambio de estado hecho por el propio organizador (RF5). */
export function apartadoTrasCambio(estadoNuevo: EstadoCompeticion, individual: boolean): Apartado {
  return apartadoPorDefecto(estadoNuevo, individual);
}
