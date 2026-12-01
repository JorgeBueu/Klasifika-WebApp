import { signal } from '@angular/core';
import { Relectura, TipoAviso } from '../features/participante/directo-participante.service';

/**
 * Sustituto de `DirectoParticipanteService` para los specs de las pantallas: el test sube `releer` o
 * `sinConexion` a mano y mira qué le han dicho las pantallas (`lecturaOk`, `lecturaFallida`, `detener`).
 */
export class DirectoParticipanteFalso {
  readonly releer = signal<Relectura>({ n: 0, tipos: new Set() });
  readonly sinConexion = signal(false);
  readonly cierre = signal(0);
  readonly iniciar = vi.fn();
  readonly detener = vi.fn();
  readonly lecturaOk = vi.fn();
  readonly lecturaFallida = vi.fn();

  /** Simula un aviso (o el turno de la consulta periódica) con esos tipos. */
  avisar(...tipos: TipoAviso[]): void {
    this.releer.update((r) => ({ n: r.n + 1, tipos: new Set(tipos) }));
  }
}
