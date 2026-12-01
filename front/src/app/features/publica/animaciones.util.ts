import { FilaParticipante } from '../../core/api/modelos';

/** Un equipo que cambió sus puntos: de qué valor a cuál (la cuenta del modo pantalla, D28). */
export interface CambioPuntos {
  equipoId: number;
  desde: number;
  hasta: number;
}

/** Lo que cambia entre dos lecturas de la página visible (spec 011, RF22, D53, plan P18). */
export interface CambiosAnimables {
  /** Los que cambiaron sus puntos: se deslizan (si cambian de sitio), cuentan y destellan. */
  puntos: CambioPuntos[];
  /** Ids que aparecen en la página (fundido de entrada). */
  entran: number[];
  /** Ids que dejan la página. */
  salen: number[];
}

/**
 * Compara las filas que se veían en la página con las que se verán tras la lectura. Los equipos que solo
 * cambian de posición porque otros suben no aparecen en `puntos`: solo se deslizan (D53). Las filas se
 * identifican por el id del equipo (D65), no por su nombre ni su sitio.
 */
export function cambiosAnimables(anteriores: FilaParticipante[], nuevas: FilaParticipante[]): CambiosAnimables {
  const antes = new Map(anteriores.map((f) => [f.equipoId, f]));
  const ahora = new Set(nuevas.map((f) => f.equipoId));
  const puntos: CambioPuntos[] = [];
  const entran: number[] = [];
  for (const f of nuevas) {
    const previa = antes.get(f.equipoId);
    if (!previa) {
      entran.push(f.equipoId);
    } else if (previa.puntos !== f.puntos) {
      puntos.push({ equipoId: f.equipoId, desde: previa.puntos, hasta: f.puntos });
    }
  }
  const salen = anteriores.filter((f) => !ahora.has(f.equipoId)).map((f) => f.equipoId);
  return { puntos, entran, salen };
}
