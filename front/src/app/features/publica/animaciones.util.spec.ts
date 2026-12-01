import { FilaParticipante } from '../../core/api/modelos';
import { cambiosAnimables } from './animaciones.util';

const f = (equipoId: number, puntos: number, posicion = 1): FilaParticipante => ({
  equipoId,
  nombre: `Equipo ${equipoId}`,
  posicion,
  empate: false,
  puntos,
});

describe('animaciones.util: cambiosAnimables (spec 011, RF22, D53)', () => {
  it('sin cambios, nada', () => {
    const filas = [f(1, 50), f(2, 40, 2)];
    expect(cambiosAnimables(filas, filas)).toEqual({ puntos: [], entran: [], salen: [] });
  });

  it('el que suma puntos cuenta de su valor anterior al nuevo', () => {
    const antes = [f(1, 61), f(2, 58, 2), f(3, 48, 3)];
    const despues = [f(3, 58), f(1, 61), f(2, 58, 2)];
    expect(cambiosAnimables(antes, despues).puntos).toEqual([{ equipoId: 3, desde: 48, hasta: 58 }]);
  });

  it('los que solo se mueven porque otro les adelanta no cuentan (solo se deslizan)', () => {
    const antes = [f(1, 61), f(2, 58, 2), f(3, 48, 3)];
    const despues = [f(3, 70), f(1, 61, 2), f(2, 58, 3)];
    const cambios = cambiosAnimables(antes, despues);
    expect(cambios.puntos.map((c) => c.equipoId)).toEqual([3]);
    expect(cambios.entran).toEqual([]);
    expect(cambios.salen).toEqual([]);
  });

  it('entran y salen de la pagina por id, aunque tengan los mismos puntos', () => {
    const antes = [f(1, 50), f(2, 40, 2), f(3, 30, 3)];
    const despues = [f(1, 50), f(4, 45, 2), f(2, 40, 3)];
    const cambios = cambiosAnimables(antes, despues);
    expect(cambios.entran).toEqual([4]);
    expect(cambios.salen).toEqual([3]);
    expect(cambios.puntos).toEqual([]);
  });

  it('un cambio de nombre sin cambio de puntos no anima (se identifica por id)', () => {
    const antes = [f(1, 50)];
    const despues = [{ ...f(1, 50), nombre: 'Otro nombre' }];
    expect(cambiosAnimables(antes, despues)).toEqual({ puntos: [], entran: [], salen: [] });
  });
});
