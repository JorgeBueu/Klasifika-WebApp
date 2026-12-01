import { repartirEnFilas } from './botones-nivel.util';

describe('repartirEnFilas (RF13)', () => {
  const lista = (n: number) => Array.from({ length: n }, (_, i) => i + 1);

  it('sin elementos, ninguna fila', () => {
    expect(repartirEnFilas([])).toEqual([]);
  });

  it('1 a 3 elementos caben en una fila', () => {
    expect(repartirEnFilas(lista(1))).toEqual([[1]]);
    expect(repartirEnFilas(lista(2))).toEqual([[1, 2]]);
    expect(repartirEnFilas(lista(3))).toEqual([[1, 2, 3]]);
  });

  it('4 -> 2 + 2, 5 -> 3 + 2 y 6 -> 3 + 3, conservando el orden', () => {
    expect(repartirEnFilas(lista(4))).toEqual([[1, 2], [3, 4]]);
    expect(repartirEnFilas(lista(5))).toEqual([[1, 2, 3], [4, 5]]);
    expect(repartirEnFilas(lista(6))).toEqual([[1, 2, 3], [4, 5, 6]]);
  });
});
