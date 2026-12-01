import { InjectionToken, signal, Signal } from '@angular/core';

/**
 * Cosas del navegador que jsdom no tiene (o que no se pueden probar sin pantalla) detrás de un token, para
 * sustituirlas en los tests (spec 011, plan P17, P18, P21). En producción, la implementación de verdad.
 */

/** `prefers-reduced-motion: reduce` como signal (RF23, C6, C9). Sin `matchMedia`, false. */
export const MENOS_MOVIMIENTO = new InjectionToken<Signal<boolean>>('MENOS_MOVIMIENTO', {
  providedIn: 'root',
  factory: () => {
    const valor = signal(false);
    if (typeof matchMedia === 'function') {
      const consulta = matchMedia('(prefers-reduced-motion: reduce)');
      valor.set(consulta.matches);
      consulta.addEventListener?.('change', (e) => valor.set(e.matches));
    }
    return valor.asReadonly();
  },
});

/** Avisa del alto (en px) de un elemento cada vez que cambia; devuelve la función que deja de observar (P17). */
export type ObservarTamano = (elemento: Element, alCambiar: (alto: number) => void) => () => void;

export const OBSERVAR_TAMANO = new InjectionToken<ObservarTamano>('OBSERVAR_TAMANO', {
  providedIn: 'root',
  factory: () => (elemento, alCambiar) => {
    if (typeof ResizeObserver === 'undefined') {
      return () => {};
    }
    const observador = new ResizeObserver((entradas) => {
      const ultima = entradas[entradas.length - 1];
      if (ultima) {
        alCambiar(ultima.contentRect.height);
      }
    });
    observador.observe(elemento);
    return () => observador.disconnect();
  },
});

/** Lo único que se usa del bloqueo de pantalla: soltarlo. */
export interface BloqueoActivo {
  release(): Promise<void>;
}

/** Pide al navegador que no apague la pantalla (D29, P21). Devuelve `undefined` si no puede. */
export type PedirBloqueo = () => Promise<BloqueoActivo> | undefined;

export const BLOQUEO_PANTALLA = new InjectionToken<PedirBloqueo>('BLOQUEO_PANTALLA', {
  providedIn: 'root',
  factory: () => () => (typeof navigator !== 'undefined' ? navigator.wakeLock?.request('screen') : undefined),
});
