import { readFileSync } from 'node:fs';

/**
 * Ayudas para que los tests lean los estilos con tokens (spec 013, F5).
 *
 * jsdom no carga `src/styles.css` (el constructor de tests no aplica las `styles` de angular.json) y
 * tampoco resuelve `var()` en `getComputedStyle`. Por eso aquí se lee el archivo con `readFileSync`
 * (los tests corren en Node, desde la carpeta `front/`) y los tokens se resuelven con su texto.
 */

/** Texto completo de `src/styles.css`. */
export function textoEstilosGlobales(): string {
  return readFileSync('src/styles.css', 'utf8');
}

/** Texto de los `<style>` que Angular inyecta en el documento con los estilos de los componentes. */
export function textoEstilosComponente(): string {
  return Array.from(document.querySelectorAll('style'))
    .map((estilo) => estilo.textContent ?? '')
    .join('\n');
}

/** Valor tal cual escrito de `--nombre` en el primer bloque `:root` de `styles.css` ('' si no existe). */
export function token(nombre: string): string {
  const css = textoEstilosGlobales();
  const inicio = css.indexOf(':root {');
  if (inicio < 0) return '';
  const fin = css.indexOf('}', inicio);
  const bloque = css.slice(inicio, fin);
  const inicioToken = bloque.indexOf(`--${nombre}:`);
  if (inicioToken < 0) return '';
  const finToken = bloque.indexOf(';', inicioToken);
  return bloque.slice(inicioToken + nombre.length + 3, finToken).trim();
}

/** Resuelve `var(--x)` y `var(--x, respaldo)` con los tokens de `styles.css`, de forma recursiva. */
function resolver(valor: string, profundidad = 0): string {
  const texto = valor.trim();
  const variable = /^var\(\s*--([\w-]+)\s*(?:,\s*(.+))?\)$/.exec(texto);
  if (!variable || profundidad > 10) return texto;
  const valorToken = token(variable[1]);
  return resolver(valorToken !== '' ? valorToken : (variable[2] ?? ''), profundidad + 1);
}

/** Valor numérico (en px) de una propiedad calculada, resolviendo los tokens. NaN si no hay número. */
export function px(el: Element, propiedad: string): number {
  return parseFloat(resolver(getComputedStyle(el).getPropertyValue(propiedad)));
}
