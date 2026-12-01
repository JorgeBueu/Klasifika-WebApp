import { InjectionToken } from '@angular/core';

/** `fetch` inyectable: en los tests se sustituye por uno falso (spec 009, T-11). Lo usan los dos canales en directo. */
export const FETCH = new InjectionToken<typeof fetch>('FETCH', {
  providedIn: 'root',
  factory: () => globalThis.fetch.bind(globalThis),
});
