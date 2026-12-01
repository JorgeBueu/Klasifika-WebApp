import { CategoriaDto, EquipoDto, ListaEquiposDto, TALLAS } from '../../../core/api/modelos';

/**
 * Funciones puras de la lista de parejas (spec 007): filtros, orden por categoría y resumen de
 * camisetas. No dependen de la pantalla, así que se prueban sin ella.
 */

export type EstadoInscripcion = 'COMPLETA' | 'CON_PRAZAS';
/** Estados del desplegable "Estado:": los dos de inscripción y "Falta algunha talla" (V4, W2). */
export type EstadoFiltro = EstadoInscripcion | 'FALTA_TALLA';
export type Talla = (typeof TALLAS)[number];

export interface FiltrosParejas {
  /** null = "Todas" (siempre hay una opción de categoría activa). */
  categoriaId: number | null;
  /** null = ningún estado activo. */
  estado: EstadoFiltro | null;
}

export const SIN_FILTROS: FiltrosParejas = { categoriaId: null, estado: null };

/** Una opción del filtro de categoría; `id` null es "Todas" (su nombre lo pone el catálogo). */
export interface OpcionCategoria {
  id: number | null;
  nombre: string;
}

export interface ResumenCamisetas {
  /** Las 6 tallas siempre presentes, con 0 si no hay nadie. */
  porTalla: Record<Talla, number>;
  senTalla: number;
  /** Suma de todo: es el número de participantes. */
  total: number;
}

/** RF3 (W2): todas las plazas ocupadas, COMPLETA; si no, CON_PRAZAS (también el equipo vacío). */
export function estadoInscripcion(e: EquipoDto, personas: number): EstadoInscripcion {
  return e.participantes.length >= personas ? 'COMPLETA' : 'CON_PRAZAS';
}

/**
 * RF4 (V4): al equipo le falta algo para tener todas las tallas: alguna persona sin talla o alguna
 * plaza libre (también el equipo vacío). En individual: inscripción pendiente o persona sin talla.
 */
export function faltaTalla(e: EquipoDto, personas: number): boolean {
  return e.participantes.length < personas || e.participantes.some((p) => p.tallaCamiseta === null);
}

/** RF7: por posición de la categoría en `categorias` y, dentro, por id (orden de alta). Devuelve un array nuevo. */
export function ordenarPorCategoria(equipos: EquipoDto[], categorias: CategoriaDto[]): EquipoDto[] {
  const posicion = (e: EquipoDto): number => {
    const i = categorias.findIndex((c) => c.id === e.categoriaId);
    return i < 0 ? categorias.length : i; // desconocida: al final
  };
  return [...equipos].sort((a, b) => posicion(a) - posicion(b) || a.id - b.id);
}

/** RF2 (W4): "Todas" y una opción por categoría, en su orden, sin números. */
export function opcionesCategoria(categorias: CategoriaDto[]): OpcionCategoria[] {
  return [{ id: null, nombre: '' }, ...categorias.map((c) => ({ id: c.id, nombre: c.nombre }))];
}

/** RF1 a RF4: aplica categoría y estado (el texto del buscador se aplica aparte, con filtrarEquipos). */
export function aplicarFiltros(equipos: EquipoDto[], f: FiltrosParejas, personas: number): EquipoDto[] {
  return equipos.filter(
    (e) =>
      (f.categoriaId === null || e.categoriaId === f.categoriaId) &&
      (f.estado === null ||
        (f.estado === 'FALTA_TALLA' ? faltaTalla(e, personas) : estadoInscripcion(e, personas) === f.estado)),
  );
}

/** RF5: algún filtro distinto del inicial. */
export function hayFiltros(f: FiltrosParejas): boolean {
  return f.categoriaId !== null || f.estado !== null;
}

/** RF6: si la categoría filtrada ya no existe, vuelve a "Todas". Si nada cambia, devuelve el mismo objeto. */
export function ajustarFiltros(f: FiltrosParejas, lista: ListaEquiposDto): FiltrosParejas {
  if (f.categoriaId !== null && !lista.categorias.some((c) => c.id === f.categoriaId)) {
    return { ...f, categoriaId: null };
  }
  return f;
}

/** RF9, RF10: cuenta sobre TODOS los equipos (nunca la lista filtrada). */
export function resumenCamisetas(equipos: EquipoDto[]): ResumenCamisetas {
  const porTalla = Object.fromEntries(TALLAS.map((t) => [t, 0])) as Record<Talla, number>;
  let senTalla = 0;
  let total = 0;
  for (const e of equipos) {
    for (const p of e.participantes) {
      total++;
      const talla = TALLAS.find((t) => t === p.tallaCamiseta);
      if (talla) {
        porTalla[talla]++;
      } else {
        senTalla++; // sin talla, o una talla desconocida: así Total siempre cuadra
      }
    }
  }
  return { porTalla, senTalla, total };
}
