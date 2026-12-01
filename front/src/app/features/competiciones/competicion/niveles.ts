import { ParamsTexto } from '../../../core/i18n/traduccion.service';

/** Intentos que puntúan y zonas por vía: de 1 a 5 (RF15). */
export const MAX_NIVELES = 5;
export const OPCIONES_NIVELES = [1, 2, 3, 4, 5];

/** Claves de los niveles de bloque visibles con `n` intentos: `BLOQUE_INTENTO_1..n`. */
export function etiquetasBloque(n: number): string[] {
  return Array.from({ length: n }, (_, i) => `BLOQUE_INTENTO_${i + 1}`);
}

/** Claves de los niveles de vía visibles con `m` zonas: `VIA_ZONA_1..m` y, siempre al final, `VIA_SIN_ZONA`. */
export function etiquetasVia(m: number): string[] {
  return [...Array.from({ length: m }, (_, i) => `VIA_ZONA_${i + 1}`), 'VIA_SIN_ZONA'];
}

/** Los 11 niveles posibles, en orden de pantalla. */
export const TODAS_ETIQUETAS: string[] = [...etiquetasBloque(MAX_NIVELES), ...etiquetasVia(MAX_NIVELES)];

/**
 * Nombre CORTO de un nivel para los botones (RF37): "1.º", "2.º", "3.º+" (el último, con 2 a 5
 * intentos), "Top" (con 1 intento), "Zona 2" y "Sen zona". Fuera de los botones se usa `nombreNivel`.
 */
export function nombreCortoNivel(
  etiqueta: string,
  numIntentos: number,
  t: (clave: string, params?: ParamsTexto) => string,
): string {
  const intento = /^BLOQUE_INTENTO_(\d)$/.exec(etiqueta);
  if (intento) {
    if (numIntentos === 1) {
      return t('nivel.corto.unico');
    }
    const n = Number(intento[1]);
    return t(n === numIntentos ? 'nivel.corto.ultimo' : 'nivel.corto.intento', { n });
  }
  // Las vías ya tienen nombre corto: "Zona k" y "Sen zona".
  return nombreNivel(etiqueta, numIntentos, t);
}

/**
 * Texto del botón en "Bloques" del participante (RF11): "1", "2", "3+" (el último, "N+") y "Top"
 * con un solo intento. Las vías no se usan aquí.
 */
export function textoIntentos(
  etiqueta: string,
  numIntentos: number,
  t: (clave: string, params?: ParamsTexto) => string,
): string {
  const intento = /^BLOQUE_INTENTO_(\d)$/.exec(etiqueta);
  if (!intento) {
    return nombreCortoNivel(etiqueta, numIntentos, t);
  }
  if (numIntentos === 1) {
    return t('nivel.corto.unico');
  }
  const n = Number(intento[1]);
  return t(n === numIntentos ? 'nivel.intentos.ultimo' : 'nivel.intentos.n', { n });
}

/**
 * Etiqueta accesible del botón de "Bloques" (RF14): "1 intento", "2 intentos", "3 ou máis
 * intentos" y "Top" con un solo intento.
 */
export function ariaIntentos(
  etiqueta: string,
  numIntentos: number,
  t: (clave: string, params?: ParamsTexto) => string,
): string {
  const intento = /^BLOQUE_INTENTO_(\d)$/.exec(etiqueta);
  if (!intento) {
    return nombreCortoNivel(etiqueta, numIntentos, t);
  }
  if (numIntentos === 1) {
    return t('nivel.corto.unico');
  }
  const n = Number(intento[1]);
  if (n === numIntentos) {
    return t('nivel.intentos.aria_ultimo', { n });
  }
  return t(n === 1 ? 'nivel.intentos.aria_un' : 'nivel.intentos.aria', { n });
}

/**
 * Nombre en gallego de un nivel, generado a partir de su clave (RF15, RF21). El último intento
 * lleva "ou máis" y eso depende de cuántos intentos hay, por eso se pasa `numIntentos`. Con un solo
 * intento el nivel único se llama "Top (calquera intento)".
 */
export function nombreNivel(
  etiqueta: string,
  numIntentos: number,
  t: (clave: string, params?: ParamsTexto) => string,
): string {
  const intento = /^BLOQUE_INTENTO_(\d)$/.exec(etiqueta);
  if (intento) {
    if (numIntentos === 1) {
      return t('nivel.bloque.unico');
    }
    const n = Number(intento[1]);
    return t(n === numIntentos ? 'nivel.bloque.ultimo' : 'nivel.bloque.intento', { n });
  }
  const zona = /^VIA_ZONA_(\d)$/.exec(etiqueta);
  if (zona) {
    return t('nivel.via.zona', { n: Number(zona[1]) });
  }
  return t('nivel.via.sen_zona');
}
