import { CategoriaParticipante, FilaParticipante } from '../../core/api/modelos';

/**
 * Lógica pura del carrusel del modo pantalla (spec 011, plan P16): qué se ve y cuánto tiempo, sin DOM ni
 * temporizadores. El componente solo programa un `setTimeout(duracionMs(paso))` y aplica `siguiente`.
 * Una "categoría con equipos" es la que tiene al menos una fila (D49).
 */

/**
 * Un paso del carrusel: la cortinilla de una categoría, una de sus páginas (0 = la primera) o la pantalla del
 * logotipo de Klasifika, que cierra cada vuelta completa (D75).
 */
export type Paso =
  | { tipo: 'cortinilla'; categoriaId: number }
  | { tipo: 'pagina'; categoriaId: number; pagina: number }
  | { tipo: 'logo' };

/** Duración de la cortinilla (C7, D52) y de cada página (C1). */
export const CORTINILLA_MS = 2_000;
/** Transición de entrada de la cortinilla: el nombre se ve CORTINILLA_MS después de ella (D52); no existe con «reducir movimiento». */
export const ENTRADA_CORTINILLA_MS = 400;
export const PAGINA_MS = 10_000;

/**
 * Categoría con la que se abre la lista del móvil público (spec 011, D63): la primera con equipos, en el orden
 * de la configuración; si todas están vacías, la primera. Sin categorías, `null`.
 */
export function categoriaPorDefecto(categorias: CategoriaParticipante[]): number | null {
  if (categorias.length === 0) {
    return null;
  }
  return (categorias.find((c) => c.equipos.length > 0) ?? categorias[0]).categoriaId;
}

/** Las categorías con al menos un equipo, en el orden de la configuración (D49). */
export function conEquipos(categorias: CategoriaParticipante[]): CategoriaParticipante[] {
  return categorias.filter((c) => c.equipos.length > 0);
}

/** Páginas que ocupan `filas` filas con `porPagina` por página: siempre al menos una (C3, la última puede quedar parcial). */
export function paginas(filas: number, porPagina: number): number {
  return Math.max(1, Math.ceil(filas / Math.max(1, porPagina)));
}

/** Las filas de una página de una categoría (vacío si la categoría no existe). */
export function filasDePagina(
  categorias: CategoriaParticipante[],
  categoriaId: number,
  pagina: number,
  porPagina: number,
): FilaParticipante[] {
  const equipos = categorias.find((c) => c.categoriaId === categoriaId)?.equipos ?? [];
  return equipos.slice(pagina * porPagina, (pagina + 1) * porPagina);
}

/**
 * Paso con el que arranca el carrusel (D48): cortinilla de la primera categoría con equipos; con una sola
 * (C8), directamente su primera página; sin ninguna, `null` (no hay carrusel).
 */
export function arrancar(categorias: CategoriaParticipante[]): Paso | null {
  const con = conEquipos(categorias);
  if (con.length === 0) {
    return null;
  }
  return con.length === 1
    ? { tipo: 'pagina', categoriaId: con[0].categoriaId, pagina: 0 }
    : { tipo: 'cortinilla', categoriaId: con[0].categoriaId };
}

/**
 * Siguiente categoría con equipos después de `categoriaId`, en el orden de la configuración y en bucle.
 * Si `categoriaId` ya no existe, empieza por la primera. `null` si ninguna tiene equipos.
 */
function categoriaSiguiente(categorias: CategoriaParticipante[], categoriaId: number): number | null {
  const indice = categorias.findIndex((c) => c.categoriaId === categoriaId);
  for (let i = 1; i <= categorias.length; i++) {
    const c = categorias[(indice + i + categorias.length) % categorias.length];
    if (c.equipos.length > 0) {
      return c.categoriaId;
    }
  }
  return null;
}

/**
 * D75: true si pasar de la categoría `actualId` a `otraId` (en el orden de la configuración) vuelve al principio, es
 * decir, completa una vuelta. Si `actualId` ya no existe (índice -1) no cierra nada.
 */
function cierraVuelta(categorias: CategoriaParticipante[], actualId: number, otraId: number): boolean {
  const actual = categorias.findIndex((c) => c.categoriaId === actualId);
  const otra = categorias.findIndex((c) => c.categoriaId === otraId);
  return actual >= 0 && otra <= actual;
}

/** Hay vueltas que cerrar: más de una categoría con equipos o una sola con varias páginas (con una página no sale logotipo, D75). */
function hayVueltas(categorias: CategoriaParticipante[], porPagina: number): boolean {
  const con = conEquipos(categorias);
  return con.length > 1 || (con.length === 1 && paginas(con[0].equipos.length, porPagina) > 1);
}

/** Pasa a otra categoría: con cortinilla si hay más de una con equipos (C8) y directamente a su página 0 si solo hay una. */
function irACategoria(categorias: CategoriaParticipante[], categoriaId: number): Paso {
  return conEquipos(categorias).length > 1
    ? { tipo: 'cortinilla', categoriaId }
    : { tipo: 'pagina', categoriaId, pagina: 0 };
}

/**
 * Paso que sigue a `p` cuando vence su tiempo (C1, C3, RF20): tras la cortinilla, la página 0; tras una página, la
 * siguiente de la categoría; tras la última, la cortinilla de la siguiente categoría con equipos (en bucle). Con
 * una sola categoría con equipos no hay cortinilla: pasan sus páginas con el logotipo entre la última y la primera,
 * y con una sola página se devuelve el mismo paso (la pantalla se queda fija). Tras la última página de la última
 * categoría viene el logotipo (D75) y después `arrancar`. `null` si ya no hay nada que mostrar.
 */
export function siguiente(p: Paso, categorias: CategoriaParticipante[], porPagina: number): Paso | null {
  if (conEquipos(categorias).length === 0) {
    return null;
  }
  if (p.tipo === 'logo') {
    // Tras el logotipo se vuelve a empezar la vuelta, como al arrancar (D75).
    return arrancar(categorias);
  }
  if (p.tipo === 'cortinilla') {
    return { tipo: 'pagina', categoriaId: p.categoriaId, pagina: 0 };
  }
  const categoria = categorias.find((c) => c.categoriaId === p.categoriaId);
  const total = paginas(categoria?.equipos.length ?? 0, porPagina);
  const existe = !!categoria && categoria.equipos.length > 0;
  if (existe && p.pagina + 1 < total) {
    return { tipo: 'pagina', categoriaId: p.categoriaId, pagina: p.pagina + 1 };
  }
  const otra = categoriaSiguiente(categorias, p.categoriaId);
  if (otra === null) {
    return null;
  }
  if (otra === p.categoriaId) {
    // Una sola categoría con equipos: con una sola página, se queda como está; con varias, logotipo y su página 1.
    return total === 1 ? p : { tipo: 'logo' };
  }
  // La última categoría con equipos cierra la vuelta: logotipo antes de volver a la primera (D75).
  return cierraVuelta(categorias, p.categoriaId, otra) ? { tipo: 'logo' } : irACategoria(categorias, otra);
}

/**
 * Paso que corresponde tras una lectura nueva (D26, D49): si el paso sigue existiendo se devuelve **el mismo
 * objeto** (así la página conserva su número y su tiempo restante); si la página ya no existe o la categoría se
 * quedó vacía, se pasa a la siguiente categoría con equipos (o a la primera página si es la única). `null` si ya
 * no hay carrusel.
 */
export function trasLectura(p: Paso, categorias: CategoriaParticipante[], porPagina: number): Paso | null {
  const con = conEquipos(categorias);
  if (con.length === 0) {
    return null;
  }
  if (p.tipo === 'logo') {
    return p;
  }
  const categoria = categorias.find((c) => c.categoriaId === p.categoriaId);
  if (!categoria || categoria.equipos.length === 0) {
    const otra = categoriaSiguiente(categorias, p.categoriaId);
    if (otra === null) {
      return null;
    }
    // El salto desde una categoría vacía solo lleva logotipo si completa la vuelta (D75).
    return cierraVuelta(categorias, p.categoriaId, otra) && hayVueltas(categorias, porPagina)
      ? { tipo: 'logo' }
      : irACategoria(categorias, otra);
  }
  if (p.tipo === 'cortinilla') {
    // Una cortinilla con una sola categoría con equipos no tiene sentido (C8).
    return con.length === 1 ? { tipo: 'pagina', categoriaId: p.categoriaId, pagina: 0 } : p;
  }
  if (p.pagina < paginas(categoria.equipos.length, porPagina)) {
    return p;
  }
  // Hay menos páginas y la actual ya no existe.
  const otra = categoriaSiguiente(categorias, p.categoriaId);
  if (otra === null || otra === p.categoriaId) {
    return { tipo: 'pagina', categoriaId: p.categoriaId, pagina: 0 };
  }
  return cierraVuelta(categorias, p.categoriaId, otra) ? { tipo: 'logo' } : irACategoria(categorias, otra);
}

/** Cuánto tiempo se queda un paso en pantalla. */
export function duracionMs(p: Paso, animar = true): number {
  if (p.tipo === 'pagina') {
    return PAGINA_MS;
  }
  // La cortinilla y el logotipo duran lo mismo (D52, D75).
  return animar ? ENTRADA_CORTINILLA_MS + CORTINILLA_MS : CORTINILLA_MS;
}
