import { Injectable } from '@angular/core';
import { GL } from './gl';

/** Parámetros para los marcadores `{nombre}` de un texto. */
export type ParamsTexto = Record<string, string | number>;

/** Servicio de traducción propio (sin librerías): busca textos en el catálogo `GL`. */
@Injectable({ providedIn: 'root' })
export class TraduccionService {
  /**
   * Devuelve el texto de la clave o, si falta, la propia clave (así se nota en pantalla).
   * Si hay `params`, cada marcador `{clave}` del texto se sustituye por su valor.
   */
  t(clave: string, params?: ParamsTexto): string {
    return this.rellenar(GL[clave] ?? clave, params);
  }

  /**
   * Mensaje en gallego para un código de error del servidor (RF38); `params` p. ej. `{hora}`.
   * En una competición individual (`individual` true) se busca antes `erro.individual.<CODIGO>`
   * (sin hablar de equipos, RF9 de la 004) y, si no existe, el texto de siempre.
   */
  traducirError(codigo: string, params?: ParamsTexto, individual = false): string {
    const texto = (individual ? GL['erro.individual.' + codigo] : undefined) ?? GL['erro.' + codigo];
    // Código desconocido: mensaje genérico con el código al lado.
    return texto ? this.rellenar(texto, params) : `${GL['erro.XENERICO']} (${codigo})`;
  }

  private rellenar(texto: string, params?: ParamsTexto): string {
    if (!params) {
      return texto;
    }
    return texto.replace(/\{(\w+)\}/g, (marcador, clave: string) =>
      clave in params ? String(params[clave]) : marcador,
    );
  }
}
