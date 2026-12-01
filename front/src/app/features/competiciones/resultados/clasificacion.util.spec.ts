import { clasificacionPrueba } from '../../../testing/datos-prueba';
import { categoriaElegida, filtrarFilas, normalizarBusqueda } from './clasificacion.util';

describe('normalizarBusqueda (D32)', () => {
  it('pasa a minusculas y quita tildes y dieresis', () => {
    expect(normalizarBusqueda('Lucía')).toBe('lucia');
    expect(normalizarBusqueda('PINGÜINO')).toBe('pinguino');
    expect(normalizarBusqueda('  Ánima ')).toBe('anima');
  });

  it('conserva la ñ distinta de la n', () => {
    expect(normalizarBusqueda('ÑANDÚ')).toBe('ñandu');
    expect(normalizarBusqueda('ñ')).not.toBe(normalizarBusqueda('n'));
    expect(normalizarBusqueda('niño')).toBe('niño');
  });
});

describe('filtrarFilas (RF8)', () => {
  const mixta = clasificacionPrueba().categorias[0].equipos;

  it('texto vacio devuelve todas, en el mismo orden', () => {
    expect(filtrarFilas(mixta, '')).toEqual(mixta);
    expect(filtrarFilas(mixta, '   ')).toEqual(mixta);
  });

  it('filtra por el nombre del equipo', () => {
    expect(filtrarFilas(mixta, 'roca').map((f) => f.equipoId)).toEqual([100]);
    expect(filtrarFilas(mixta, 'MORRAZO').map((f) => f.equipoId)).toEqual([102]);
  });

  it('filtra por el nombre de un integrante, sin tildes', () => {
    expect(filtrarFilas(mixta, 'lucia').map((f) => f.equipoId)).toEqual([100]);
    expect(filtrarFilas(mixta, 'hugo').map((f) => f.equipoId)).toEqual([101]);
  });

  it('no cambia la posicion de nadie ni busca en otras categorias', () => {
    const r = filtrarFilas(mixta, 'desplome');
    expect(r.length).toBe(1);
    expect(r[0].posicion).toBe(2);
    expect(filtrarFilas(mixta, 'clara')).toEqual([]);
  });

  it('sin coincidencias devuelve una lista vacia', () => {
    expect(filtrarFilas(mixta, 'zzz')).toEqual([]);
  });
});

describe('categoriaElegida (D3, D16)', () => {
  const c = clasificacionPrueba();

  it('null devuelve la primera', () => {
    expect(categoriaElegida(c, null)!.nombre).toBe('Mixta');
  });

  it('un id que existe devuelve esa categoria', () => {
    expect(categoriaElegida(c, 2)!.nombre).toBe('Feminina');
  });

  it('un id que ya no existe devuelve la primera', () => {
    expect(categoriaElegida(c, 99)!.nombre).toBe('Mixta');
  });

  it('sin categorias devuelve null', () => {
    expect(categoriaElegida({ ...c, categorias: [] }, null)).toBeNull();
    expect(categoriaElegida({ ...c, categorias: [] }, 2)).toBeNull();
  });
});
