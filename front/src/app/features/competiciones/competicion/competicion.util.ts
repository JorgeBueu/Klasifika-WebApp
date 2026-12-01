import { CompeticionDetalle, PuntuacionDto, ValoresConfiguracion } from '../../../core/api/modelos';
import { ParamsTexto } from '../../../core/i18n/traduccion.service';
import { etiquetasBloque, etiquetasVia, nombreNivel, TODAS_ETIQUETAS } from './niveles';

/** Qué hacer con un rechazo del servidor (RF13). */
export type Rechazo = 'noEncontrada' | 'desactualizada' | 'datos';

/** Errores del formulario: todos los códigos y, de los que tienen dato, el campo al que pertenecen. */
export interface ErroresFormulario {
  codigos: string[];
  campos: Record<string, string>;
}

/** Lo que hay (o hubo) escrito en el formulario, tal como lo guarda el formulario (antes de convertir los vacíos a null). */
export interface ValoresFormulario {
  nombre: string;
  fechaEvento: string;
  personasPorEquipo: number | null;
  numBloques: number | null;
  numVias: number | null;
  numIntentos: number | null;
  numZonas: number | null;
  /** Siempre las 11 claves: los niveles ocultos conservan lo que había ("recordar", RF17). */
  puntos: Record<string, number | null>;
}

/**
 * Los 8 códigos que significan "tu vista está desactualizada": se avisa, se descarta lo escrito y se
 * recarga (RF6). Los cuatro primeros llegan de los guardados y las categorías; los otros tres, de las
 * pestañas: INSCRIPCION_CERRADA (parejas), RESULTADOS_CERRADOS (resultados) y PRUEBA_NO_ENCONTRADA
 * (asignación de vías; CONFIGURACION_BLOQUEADA también llega de ahí). El octavo, COMPETICION_FINALIZADA,
 * llega del interruptor "Mostrar clasificación" cuando otro organizador ya finalizó la competición (spec 010, D62).
 */
const DESACTUALIZADOS = [
  'COMPETICION_NO_EN_BORRADOR',
  'TRANSICION_NO_PERMITIDA',
  'COMPETICION_MODIFICADA',
  'CONFIGURACION_BLOQUEADA',
  'INSCRIPCION_CERRADA',
  'RESULTADOS_CERRADOS',
  'PRUEBA_NO_ENCONTRADA',
  'COMPETICION_FINALIZADA',
];

/**
 * Clasifica los códigos de un rechazo (RF13):
 *  - la competición ya no existe -> volver a la lista;
 *  - vista desactualizada -> avisar y recargar;
 *  - cualquier otro (códigos de datos, CATEGORIA_CON_EQUIPOS, SIN_CATEGORIAS…) -> mostrarlos y conservar lo escrito.
 */
export function clasificarRechazo(codigos: string[]): Rechazo {
  if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
    return 'noEncontrada';
  }
  if (codigos.some((c) => DESACTUALIZADOS.includes(c))) {
    return 'desactualizada';
  }
  return 'datos';
}

/** El primer código de la lista que es de vista desactualizada (el que da el texto del aviso), o null. */
export function primerCodigoDesactualizado(codigos: string[]): string | null {
  return codigos.find((c) => DESACTUALIZADOS.includes(c)) ?? null;
}

/** Los niveles existentes ordenados: primero los de bloques y luego los de vías, cada uno por su `orden`. */
function ordenados(d: CompeticionDetalle): PuntuacionDto[] {
  const rango = (p: PuntuacionDto) => (p.tipoPrueba === 'BLOQUE' ? 0 : 1);
  return [...d.puntuaciones].sort((a, b) => rango(a) - rango(b) || a.orden - b.orden);
}

/** Los valores guardados de la competición, con la forma del formulario. */
export function valoresGardados(d: CompeticionDetalle): ValoresFormulario {
  // Los niveles que no existen (p. ej. el 4.º y el 5.º con 3 intentos) valen 0 (D11).
  const puntos: Record<string, number | null> = Object.fromEntries(TODAS_ETIQUETAS.map((e) => [e, 0]));
  for (const n of ordenados(d)) {
    puntos[n.etiqueta] = n.puntos;
  }
  return {
    nombre: d.nombre,
    fechaEvento: d.fechaEvento,
    personasPorEquipo: d.personasPorEquipo,
    numBloques: d.numBloques,
    numVias: d.numVias,
    numIntentos: d.numIntentos,
    numZonas: d.numZonas,
    puntos,
  };
}

/**
 * Los datos guardados de la competición en la forma que se envía al servidor (T-5): "Abrir
 * inscricións" desde el paso 2 no tiene formulario y manda lo que ya está guardado. Solo viajan los
 * niveles visibles (los ocultos valen 0 y no se envían, D11), igual que hace el formulario.
 */
export function configuracionGardada(d: CompeticionDetalle): ValoresConfiguracion {
  const g = valoresGardados(d);
  const visibles = [...etiquetasBloque(d.numIntentos), ...etiquetasVia(d.numZonas)];
  return {
    nombre: g.nombre,
    fechaEvento: g.fechaEvento,
    personasPorEquipo: g.personasPorEquipo,
    numBloques: g.numBloques,
    numVias: g.numVias,
    numIntentos: g.numIntentos,
    numZonas: g.numZonas,
    puntos: Object.fromEntries(visibles.map((e) => [e, g.puntos[e]])),
  };
}

/**
 * ¿Hay algo escrito distinto de lo guardado? (RF14). Las categorías no cuentan: se guardan al
 * momento, y por eso ni siquiera forman parte de `ValoresFormulario`.
 */
export function haiCambios(formulario: ValoresFormulario, d: CompeticionDetalle): boolean {
  const g = valoresGardados(d);
  if (
    formulario.nombre !== g.nombre ||
    formulario.fechaEvento !== g.fechaEvento ||
    formulario.personasPorEquipo !== g.personasPorEquipo ||
    formulario.numBloques !== g.numBloques ||
    formulario.numVias !== g.numVias ||
    formulario.numIntentos !== g.numIntentos ||
    formulario.numZonas !== g.numZonas
  ) {
    return true;
  }
  // Solo cuentan los puntos de los niveles visibles: los ocultos no se guardan (RF17).
  const visibles = [...etiquetasBloque(d.numIntentos), ...etiquetasVia(d.numZonas)];
  return visibles.some((e) => (formulario.puntos[e] ?? null) !== (g.puntos[e] ?? null));
}

/** Niveles que se enseñan en el resumen: sin los de bloques si no hay bloques y sin los de vías si no hay vías (RF17). */
export function nivelesVisibles(d: CompeticionDetalle): PuntuacionDto[] {
  return ordenados(d).filter((n) => (n.tipoPrueba === 'BLOQUE' ? d.numBloques > 0 : d.numVias > 0));
}

/** `"1.º intento: 10 · 2.º intento: 8 · 3.º intento ou máis: 5"`; los nombres salen de `nombreNivel` (RF21). */
export function textoPuntos(
  niveles: PuntuacionDto[],
  numIntentos: number,
  t: (clave: string, params?: ParamsTexto) => string,
): string {
  return niveles.map((n) => `${nombreNivel(n.etiqueta, numIntentos, t)}: ${n.puntos}`).join(' · ');
}
