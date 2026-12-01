import { ClasificacionParticipante } from '../../core/api/modelos';

/**
 * Categoría que se muestra (RF6, D3, D54). Por defecto la propia. Si la persona eligió otra a mano
 * (`elegida`) y sigue existiendo, esa. Si la categoría propia cambió desde la lectura anterior
 * (`propiaAnterior`), salta a la nueva aunque hubiera una elegida. Sin propia (o inexistente), la primera.
 * Sin categorías, null.
 */
export function categoriaVisible(
  c: ClasificacionParticipante,
  elegida: number | null,
  propiaAnterior: number | null,
): number | null {
  const ids = c.categorias.map((x) => x.categoriaId);
  if (ids.length === 0) {
    return null;
  }
  const propiaCambio = propiaAnterior !== null && c.categoriaId !== propiaAnterior;
  if (!propiaCambio && elegida !== null && ids.includes(elegida)) {
    return elegida;
  }
  if (c.categoriaId !== null && ids.includes(c.categoriaId)) {
    return c.categoriaId;
  }
  return ids[0];
}
