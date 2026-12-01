import { PruebaCortaDto, PuntosIntegranteDto } from '../../core/api/modelos';
import { contarFeitas, porcentaje, propioPrimero, resultadoDe } from './resultados-participante.util';

const persona = (id: number, propio: boolean, pruebas: number[] = []): PuntosIntegranteDto => ({
  participanteId: id,
  nombre: `P${id}`,
  propio,
  resultados: pruebas.map((pruebaId) => ({ pruebaId, etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 })),
  puntosBloques: 0,
  puntosVias: 0,
  total: 0,
});

const bloques: PruebaCortaDto[] = [
  { pruebaId: 11, numero: 1 },
  { pruebaId: 12, numero: 2 },
  { pruebaId: 13, numero: 3 },
];

describe('resultados-participante.util', () => {
  describe('resultadoDe', () => {
    it('devuelve el resultado de la prueba o undefined', () => {
      const p = persona(1, true, [11]);
      expect(resultadoDe(p, 11)?.puntos).toBe(10);
      expect(resultadoDe(p, 12)).toBeUndefined();
    });
  });

  describe('contarFeitas', () => {
    it('cuenta solo las pruebas de la lista con resultado', () => {
      // 21 es una vía: no está en la lista de bloques y no cuenta
      expect(contarFeitas(persona(1, true, [11, 13, 21]), bloques)).toBe(2);
    });

    it('cuenta "Sen zona" como hecha', () => {
      const p = persona(1, true);
      p.resultados = [{ pruebaId: 21, etiqueta: 'VIA_SIN_ZONA', puntos: 0 }];
      expect(contarFeitas(p, [{ pruebaId: 21, numero: 1 }])).toBe(1);
    });

    it('sin persona o sin resultados, 0', () => {
      expect(contarFeitas(undefined, bloques)).toBe(0);
      expect(contarFeitas(persona(1, true), bloques)).toBe(0);
    });
  });

  describe('porcentaje', () => {
    it('entero de 0 a 100 y 0 con total 0', () => {
      expect(porcentaje(0, 10)).toBe(0);
      expect(porcentaje(2, 10)).toBe(20);
      expect(porcentaje(10, 10)).toBe(100);
      expect(porcentaje(0, 0)).toBe(0);
    });
  });

  describe('propioPrimero', () => {
    it('pone la persona propia primero y conserva el orden del resto', () => {
      const r = propioPrimero([persona(1, false), persona(2, true), persona(3, false)]);
      expect(r.map((i) => i.participanteId)).toEqual([2, 1, 3]);
    });

    it('si ya es la primera, no cambia el orden', () => {
      expect(propioPrimero([persona(1, true), persona(2, false)]).map((i) => i.participanteId)).toEqual([1, 2]);
    });
  });
});
