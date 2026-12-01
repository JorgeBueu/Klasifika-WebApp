import { Injectable, signal } from '@angular/core';

/**
 * Aviso que tiene que sobrevivir a una navegación (D11): la pantalla de la competición lo deja
 * aquí ("la competición ya no existe") y la lista de competiciones lo toma al iniciarse.
 * Guarda una clave de `gl.ts`, no un texto.
 */
@Injectable({ providedIn: 'root' })
export class AvisoService {
  readonly pendiente = signal<string | null>(null);

  poner(clave: string): void {
    this.pendiente.set(clave);
  }

  /** Devuelve el aviso pendiente (o null) y lo borra: se muestra una sola vez. */
  tomar(): string | null {
    const clave = this.pendiente();
    this.pendiente.set(null);
    return clave;
  }
}
