import { CategoriaClasificacion, Clasificacion, FilaClasificacion } from '../../../core/api/modelos';

/**
 * D32: minúsculas, sin tildes ni diéresis ("Lucía" -> "lucia"); la ñ se conserva distinta de la n.
 * Truco: se aparta la ñ con un carácter marcador antes de descomponer (NFD la partiría en n + tilde)
 * y se devuelve después.
 */
export function normalizarBusqueda(texto: string): string {
  return texto
    .trim()
    .toLowerCase()
    .replace(/ñ/g, '\u0000')
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/\u0000/g, 'ñ');
}

/**
 * RF8: las filas cuyo nombre, o el de algún integrante, contiene el texto. Texto vacío = todas.
 * No toca la posición de nadie: un equipo que es 4.º sigue siéndolo aunque sea el único que se vea.
 */
export function filtrarFilas(filas: FilaClasificacion[], texto: string): FilaClasificacion[] {
  const buscado = normalizarBusqueda(texto);
  if (buscado === '') {
    return filas;
  }
  return filas.filter(
    (f) =>
      normalizarBusqueda(f.nombre).includes(buscado) ||
      f.integrantes.some((i) => normalizarBusqueda(i.nombre).includes(buscado)),
  );
}

/** D3, D16: la categoría elegida si existe; si no (null o ya no existe), la primera; sin categorías, null. */
export function categoriaElegida(c: Clasificacion, id: number | null): CategoriaClasificacion | null {
  return c.categorias.find((x) => x.categoriaId === id) ?? c.categorias[0] ?? null;
}
