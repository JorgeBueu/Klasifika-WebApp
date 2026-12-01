import { EstadoCompeticion } from '../../../core/api/modelos';
import { detallePrueba } from '../../../testing/datos-prueba';
import { Apartado, apartadoPorDefecto, apartadosDe, apartadoTrasCambio, resolverApartado } from './apartados';

const ESTADOS: EstadoCompeticion[] = ['BORRADOR', 'INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'];
const TODOS: Apartado[] = ['paso-1', 'paso-2', 'datos-basicos', 'vias-monitores', 'parellas', 'participantes', 'resultados', 'publico'];

describe('apartadosDe (RF2)', () => {
  it('BORRADOR tiene los dos pasos del asistente', () => {
    expect(apartadosDe('BORRADOR', false)).toEqual(['paso-1', 'paso-2']);
    expect(apartadosDe('BORRADOR', true)).toEqual(['paso-1', 'paso-2']);
  });

  it('INSCRIPCION_ABIERTA tiene cuatro pestanas, "publico" la ultima (spec 011, P25)', () => {
    expect(apartadosDe('INSCRIPCION_ABIERTA', false)).toEqual(['datos-basicos', 'vias-monitores', 'parellas', 'publico']);
    expect(apartadosDe('INSCRIPCION_ABIERTA', true)).toEqual(['datos-basicos', 'vias-monitores', 'participantes', 'publico']);
  });

  it('EN_CURSO y FINALIZADA anaden "resultados" (RF6) y "publico" la ultima (spec 011, P25)', () => {
    for (const e of ['EN_CURSO', 'FINALIZADA'] as const) {
      expect(apartadosDe(e, false)).toEqual(['datos-basicos', 'vias-monitores', 'parellas', 'resultados', 'publico']);
      expect(apartadosDe(e, true)).toEqual(['datos-basicos', 'vias-monitores', 'participantes', 'resultados', 'publico']);
    }
  });

  it('BORRADOR no tiene "publico" (D76)', () => {
    expect(apartadosDe('BORRADOR', false)).not.toContain('publico');
  });
});

describe('apartadoPorDefecto (RF3)', () => {
  it('uno por estado, con "participantes" en individual', () => {
    expect(apartadoPorDefecto('BORRADOR', false)).toBe('paso-1');
    expect(apartadoPorDefecto('INSCRIPCION_ABIERTA', false)).toBe('parellas');
    expect(apartadoPorDefecto('INSCRIPCION_ABIERTA', true)).toBe('participantes');
    expect(apartadoPorDefecto('EN_CURSO', false)).toBe('resultados');
    expect(apartadoPorDefecto('EN_CURSO', true)).toBe('resultados');
    expect(apartadoPorDefecto('FINALIZADA', false)).toBe('resultados');
    expect(apartadoPorDefecto('FINALIZADA', true)).toBe('resultados');
  });
});

describe('resolverApartado (RF4, B3, I1)', () => {
  const alCargar = { alCargar: true };
  const despues = { alCargar: false };

  it('"parellas" y "participantes" se corrigen segun la modalidad', () => {
    const parejas = detallePrueba('INSCRIPCION_ABIERTA');
    const individual = detallePrueba('INSCRIPCION_ABIERTA', { personasPorEquipo: 1 });
    expect(resolverApartado('participantes', parejas, alCargar)).toBe('parellas');
    expect(resolverApartado('parellas', parejas, alCargar)).toBe('parellas');
    expect(resolverApartado('parellas', individual, alCargar)).toBe('participantes');
    expect(resolverApartado('participantes', individual, alCargar)).toBe('participantes');
  });

  it('un apartado que no existe en el estado lleva al de por defecto', () => {
    expect(resolverApartado('resultados', detallePrueba('INSCRIPCION_ABIERTA'), alCargar)).toBe('parellas');
    expect(resolverApartado('paso-1', detallePrueba('EN_CURSO'), alCargar)).toBe('resultados');
    expect(resolverApartado('paso-2', detallePrueba('FINALIZADA'), alCargar)).toBe('resultados');
    expect(resolverApartado('datos-basicos', detallePrueba('BORRADOR'), alCargar)).toBe('paso-1');
    expect(resolverApartado('parellas', detallePrueba('BORRADOR'), alCargar)).toBe('paso-1');
    expect(resolverApartado('inventado', detallePrueba('EN_CURSO'), alCargar)).toBe('resultados');
  });

  it('"publico" vale desde INSCRIPCION_ABIERTA y en BORRADOR lleva al paso 1 (spec 011, P25, D76)', () => {
    for (const e of ['INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'] as const) {
      expect(resolverApartado('publico', detallePrueba(e), alCargar)).toBe('publico');
    }
    expect(resolverApartado('publico', detallePrueba('BORRADOR'), alCargar)).toBe('paso-1');
  });

  it('un apartado valido se respeta', () => {
    expect(resolverApartado('vias-monitores', detallePrueba('EN_CURSO'), alCargar)).toBe('vias-monitores');
    expect(resolverApartado('paso-2', detallePrueba('BORRADOR'), alCargar)).toBe('paso-2');
  });

  it('paso-2 sin bloques ni vias, al cargar, lleva a paso-1', () => {
    const vacia = detallePrueba('BORRADOR', { numBloques: 0, numVias: 0 });
    expect(resolverApartado('paso-2', vacia, alCargar)).toBe('paso-1');
  });

  it('paso-2 sin bloques ni vias, sin "alCargar" (despues de "Seguinte"), se queda en paso-2 (D3)', () => {
    const vacia = detallePrueba('BORRADOR', { numBloques: 0, numVias: 0 });
    expect(resolverApartado('paso-2', vacia, despues)).toBe('paso-2');
  });

  it('paso-2 con solo bloques o solo vias, al cargar, se queda en paso-2', () => {
    expect(resolverApartado('paso-2', detallePrueba('BORRADOR', { numBloques: 0 }), alCargar)).toBe('paso-2');
    expect(resolverApartado('paso-2', detallePrueba('BORRADOR', { numVias: 0 }), alCargar)).toBe('paso-2');
  });

  it('sin apartado en la direccion (null) lleva al de por defecto', () => {
    for (const e of ESTADOS) {
      expect(resolverApartado(null, detallePrueba(e), alCargar)).toBe(apartadoPorDefecto(e, false));
    }
    expect(resolverApartado(null, detallePrueba('INSCRIPCION_ABIERTA', { personasPorEquipo: 1 }), alCargar)).toBe(
      'participantes',
    );
  });

  it('es idempotente para todos los apartados, estados, modalidades y valores de alCargar', () => {
    for (const e of ESTADOS) {
      for (const personas of [1, 2]) {
        for (const vacia of [true, false]) {
          const d = detallePrueba(
            e,
            vacia ? { personasPorEquipo: personas, numBloques: 0, numVias: 0 } : { personasPorEquipo: personas },
          );
          for (const modo of [alCargar, despues]) {
            for (const pedido of [...TODOS, null, 'otro']) {
              const una = resolverApartado(pedido, d, modo);
              expect(resolverApartado(una, d, modo)).toBe(una);
              // y el resultado siempre existe en el estado
              expect(apartadosDe(e, personas === 1)).toContain(una);
            }
          }
        }
      }
    }
  });
});

describe('apartadoTrasCambio (RF5)', () => {
  it('abrir inscripcion -> la lista; empezar -> resultados; finalizar -> resultados (RF6, D24)', () => {
    expect(apartadoTrasCambio('INSCRIPCION_ABIERTA', false)).toBe('parellas');
    expect(apartadoTrasCambio('INSCRIPCION_ABIERTA', true)).toBe('participantes');
    expect(apartadoTrasCambio('EN_CURSO', false)).toBe('resultados');
    expect(apartadoTrasCambio('FINALIZADA', false)).toBe('resultados');
  });
});
