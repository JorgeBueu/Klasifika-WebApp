/**
 * RF13: reparte los botones en filas de como máximo `max`, equilibradas. Las primeras filas
 * llevan un botón más si no sale exacto: 4 -> [2,2], 5 -> [3,2], 6 -> [3,3]. Sin items, [].
 */
export function repartirEnFilas<T>(items: T[], max = 3): T[][] {
  if (items.length === 0) {
    return [];
  }
  const filas = Math.ceil(items.length / max);
  const base = Math.floor(items.length / filas);
  const conUnoMas = items.length % filas;
  const resultado: T[][] = [];
  let inicio = 0;
  for (let i = 0; i < filas; i++) {
    const tamano = base + (i < conUnoMas ? 1 : 0);
    resultado.push(items.slice(inicio, inicio + tamano));
    inicio += tamano;
  }
  return resultado;
}
