import { signal } from '@angular/core';
import { FinPublico } from '../features/publica/directo-publico.service';

/**
 * Sustituto de `DirectoPublicoService` para los specs del seguimiento y de las páginas públicas: el test sube
 * `releer`, `recibido`, `cierre` o `sinConexion` a mano y mira qué le han dicho (`iniciar`, `detener`,
 * `lecturaOk`, `lecturaFallida`).
 */
export class DirectoPublicoFalso {
  readonly releer = signal(0);
  readonly cierre = signal<FinPublico | null>(null);
  readonly abierto = signal(false);
  readonly recibido = signal(0);
  readonly sinConexion = signal(false);
  readonly iniciar = vi.fn();
  readonly detener = vi.fn();
  readonly lecturaOk = vi.fn();
  readonly lecturaFallida = vi.fn();

  /** Simula un aviso del canal o un turno de la consulta de reserva. */
  avisar(): void {
    this.releer.update((n) => n + 1);
  }
}
