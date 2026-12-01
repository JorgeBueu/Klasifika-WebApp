import { UrlMatcher, UrlSegment } from '@angular/router';

/**
 * `competiciones/:id` y `competiciones/:id/:apartado` en UNA sola ruta: así Angular reutiliza el
 * componente al cambiar de pestaña y no vuelve a leer la competición en cada clic (D1). También
 * recoge la dirección antigua `competiciones/:id/parellas` (RF4). La lista (`competiciones`, un
 * solo segmento) no coincide.
 *
 * Los tres niveles de "Resultados" tienen dirección propia (spec 009, RF24, T-8), siempre dentro de
 * la misma ruta para que Angular reutilice la pantalla y conserve la categoría y la búsqueda:
 *  - `competiciones/:id/resultados` (clasificación, ya cubierta por el caso de 3 segmentos);
 *  - `competiciones/:id/resultados/equipos/:equipoId` (ficha);
 *  - `competiciones/:id/resultados/equipos/:equipoId/pruebas/:pruebaId` (edición).
 * Cualquier otra forma larga no coincide y cae en `**`. Con `withComponentInputBinding()`, `id`,
 * `apartado`, `equipoId` y `pruebaId` llegan como inputs.
 */
export const coincidirCompeticion: UrlMatcher = (segmentos) => {
  if (segmentos[0]?.path !== 'competiciones' || segmentos.length < 2) {
    return null;
  }
  const posParams: Record<string, UrlSegment> = { id: segmentos[1] };
  if (segmentos.length <= 3) {
    if (segmentos[2]) {
      posParams['apartado'] = segmentos[2];
    }
    return { consumed: segmentos, posParams };
  }
  // 5 segmentos = ficha; 7 = edicion. Cualquier otro numero o forma no coincide.
  const esFicha = segmentos.length === 5 || segmentos.length === 7;
  if (!esFicha || segmentos[2].path !== 'resultados' || segmentos[3].path !== 'equipos') {
    return null;
  }
  posParams['apartado'] = segmentos[2];
  posParams['equipoId'] = segmentos[4];
  if (segmentos.length === 7) {
    if (segmentos[5].path !== 'pruebas') {
      return null;
    }
    posParams['pruebaId'] = segmentos[6];
  }
  return { consumed: segmentos, posParams };
};
