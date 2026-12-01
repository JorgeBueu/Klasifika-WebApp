import { GL } from '../../../core/i18n/gl';
import { ParamsTexto } from '../../../core/i18n/traduccion.service';
import { detallePrueba } from '../../../testing/datos-prueba';
import {
  clasificarRechazo,
  configuracionGardada,
  haiCambios,
  nivelesVisibles,
  primerCodigoDesactualizado,
  textoPuntos,
  valoresGardados,
} from './competicion.util';

describe('clasificarRechazo (RF13)', () => {
  it('los ocho codigos de vista desactualizada (RF6)', () => {
    for (const c of [
      'COMPETICION_NO_EN_BORRADOR',
      'TRANSICION_NO_PERMITIDA',
      'COMPETICION_MODIFICADA',
      'CONFIGURACION_BLOQUEADA',
      'INSCRIPCION_CERRADA',
      'RESULTADOS_CERRADOS',
      'PRUEBA_NO_ENCONTRADA',
      'COMPETICION_FINALIZADA', // spec 010, D62: el interruptor de una competición ya finalizada
    ]) {
      expect(clasificarRechazo([c])).toBe('desactualizada');
      expect(primerCodigoDesactualizado(['PUNTOS_INVALIDOS', c])).toBe(c);
    }
  });

  it('SIN_CATEGORIAS, MONITOR_NO_ENCONTRADO y los de datos no son de vista desactualizada', () => {
    for (const c of ['SIN_CATEGORIAS', 'MONITOR_NO_ENCONTRADO', 'PUNTOS_INVALIDOS', 'SIN_PRUEBAS']) {
      expect(clasificarRechazo([c])).toBe('datos');
      expect(primerCodigoDesactualizado([c])).toBeNull();
    }
  });

  it('COMPETICION_NO_ENCONTRADA gana a cualquier otro codigo', () => {
    expect(clasificarRechazo(['COMPETICION_NO_ENCONTRADA'])).toBe('noEncontrada');
    expect(clasificarRechazo(['COMPETICION_MODIFICADA', 'COMPETICION_NO_ENCONTRADA'])).toBe('noEncontrada');
  });

  it('CATEGORIA_CON_EQUIPOS y los codigos de datos son "datos"', () => {
    expect(clasificarRechazo(['CATEGORIA_CON_EQUIPOS'])).toBe('datos');
    expect(clasificarRechazo(['PUNTOS_INVALIDOS', 'FECHA_EVENTO_PASADA'])).toBe('datos');
    expect(clasificarRechazo(['SIN_CATEGORIAS'])).toBe('datos');
  });
});

describe('valoresGardados y haiCambios (RF14)', () => {
  it('valoresGardados copia los datos y las 11 claves de puntos', () => {
    const v = valoresGardados(detallePrueba());
    expect(v.nombre).toBe('San Granito 2027');
    expect(v.fechaEvento).toBe('2027-06-19');
    expect(v.personasPorEquipo).toBe(2);
    expect(v.numBloques).toBe(16);
    expect(v.numVias).toBe(10);
    expect(v.numIntentos).toBe(3);
    expect(v.numZonas).toBe(3);
    expect(Object.keys(v.puntos).length).toBe(11);
    expect(v.puntos['BLOQUE_INTENTO_1']).toBe(10);
    expect(v.puntos['VIA_ZONA_3']).toBe(20);
  });

  it('valoresGardados pone 0 en los 8 niveles que no existen (1 intento y 1 zona)', () => {
    const d = detallePrueba('BORRADOR', {
      numIntentos: 1,
      numZonas: 1,
      puntuaciones: [
        { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10, orden: 1 },
        { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_1', puntos: 5, orden: 1 },
        { tipoPrueba: 'VIA', etiqueta: 'VIA_SIN_ZONA', puntos: 2, orden: 2 },
      ],
    });
    const v = valoresGardados(d);
    const existentes = ['BLOQUE_INTENTO_1', 'VIA_ZONA_1', 'VIA_SIN_ZONA'];
    const ceros = Object.entries(v.puntos).filter(([e]) => !existentes.includes(e));
    expect(ceros.length).toBe(8);
    expect(ceros.every(([, p]) => p === 0)).toBe(true);
    expect(v.puntos['VIA_SIN_ZONA']).toBe(2);
  });

  it('cambiar numIntentos o numZonas es un cambio; lo que valgan los niveles ocultos, no', () => {
    const d = detallePrueba();
    expect(haiCambios({ ...valoresGardados(d), numIntentos: 5 }, d)).toBe(true);
    expect(haiCambios({ ...valoresGardados(d), numZonas: 4 }, d)).toBe(true);
    // Con 3 intentos los niveles 4.º y 5.º están ocultos (se subió a 5, se escribió y se bajó a 3).
    const v = valoresGardados(d);
    v.puntos['BLOQUE_INTENTO_4'] = 40;
    v.puntos['BLOQUE_INTENTO_5'] = 20;
    expect(haiCambios(v, d)).toBe(false);
  });

  it('sin tocar nada no hay cambios; un punto distinto si', () => {
    const d = detallePrueba();
    expect(haiCambios(valoresGardados(d), d)).toBe(false);
    const v = valoresGardados(d);
    v.puntos['BLOQUE_INTENTO_1'] = 12;
    expect(haiCambios(v, d)).toBe(true);
  });

  it('un nombre, una fecha o un numero de bloques distintos tambien son cambios', () => {
    const d = detallePrueba();
    expect(haiCambios({ ...valoresGardados(d), nombre: 'Otra' }, d)).toBe(true);
    expect(haiCambios({ ...valoresGardados(d), fechaEvento: '2027-06-20' }, d)).toBe(true);
    expect(haiCambios({ ...valoresGardados(d), numBloques: null }, d)).toBe(true);
  });

  it('solo las categorias no cuentan: el mismo formulario con otras categorias no es un cambio', () => {
    const d = detallePrueba();
    const v = valoresGardados(d);
    const conMasCategorias = { ...d, categorias: [...d.categorias, { id: 12, nombre: 'Mixta' }] };
    expect(haiCambios(v, conMasCategorias)).toBe(false);
  });
});

describe('nivelesVisibles (RF17)', () => {
  it('con bloques y vias salen los 7 niveles ordenados por tipo y orden', () => {
    const n = nivelesVisibles(detallePrueba());
    expect(n.map((x) => x.etiqueta)).toEqual([
      'BLOQUE_INTENTO_1',
      'BLOQUE_INTENTO_2',
      'BLOQUE_INTENTO_3',
      'VIA_ZONA_1',
      'VIA_ZONA_2',
      'VIA_ZONA_3',
      'VIA_SIN_ZONA',
    ]);
  });

  it('con 0 vias no salen los 4 niveles de vias', () => {
    const n = nivelesVisibles(detallePrueba('BORRADOR', { numVias: 0 }));
    expect(n.length).toBe(3);
    expect(n.every((x) => x.tipoPrueba === 'BLOQUE')).toBe(true);
  });

  it('con 0 bloques no salen los 3 niveles de bloques', () => {
    const n = nivelesVisibles(detallePrueba('BORRADOR', { numBloques: 0 }));
    expect(n.length).toBe(4);
    expect(n.every((x) => x.tipoPrueba === 'VIA')).toBe(true);
  });
});

describe('textoPuntos', () => {
  const t = (clave: string, params?: ParamsTexto) =>
    GL[clave].replace(/\{(\w+)\}/g, (_, k: string) => String(params?.[k]));

  it('une "nivel: puntos" con " · " usando el nombre generado ("ou máis" en el último intento)', () => {
    const bloques = nivelesVisibles(detallePrueba()).slice(0, 3);
    expect(textoPuntos(bloques, 3, t)).toBe('1.º intento: 10 · 2.º intento: 8 · 3.º intento ou máis: 5');
  });

  it('con 5 intentos el 3.º ya no lleva "ou máis"', () => {
    const bloques = nivelesVisibles(detallePrueba()).slice(0, 3);
    expect(textoPuntos(bloques, 5, t)).toBe('1.º intento: 10 · 2.º intento: 8 · 3.º intento: 5');
  });
});

describe('configuracionGardada (T-5)', () => {
  it('con 3 intentos y 3 zonas solo envia los 3 + 4 niveles visibles y no la version', () => {
    const v = configuracionGardada(detallePrueba('BORRADOR'));
    expect(Object.keys(v.puntos)).toEqual([
      'BLOQUE_INTENTO_1',
      'BLOQUE_INTENTO_2',
      'BLOQUE_INTENTO_3',
      'VIA_ZONA_1',
      'VIA_ZONA_2',
      'VIA_ZONA_3',
      'VIA_SIN_ZONA',
    ]);
    expect(v.puntos['BLOQUE_INTENTO_1']).toBe(10);
    expect(v.nombre).toBe('San Granito 2027');
    expect(v.fechaEvento).toBe('2027-06-19');
    expect(v.numBloques).toBe(16);
    expect(v.numVias).toBe(10);
    expect(v.numIntentos).toBe(3);
    expect(v.numZonas).toBe(3);
    expect(v.personasPorEquipo).toBe(2);
    expect('version' in v).toBe(false);
  });

  it('con 5 intentos y 2 zonas solo envia los niveles visibles', () => {
    const base = detallePrueba('BORRADOR');
    const d = {
      ...base,
      numIntentos: 5,
      numZonas: 2,
      puntuaciones: [
        ...[1, 2, 3, 4, 5].map((n) => ({
          tipoPrueba: 'BLOQUE',
          etiqueta: `BLOQUE_INTENTO_${n}`,
          puntos: 10 - n,
          orden: n,
        })),
        ...['VIA_ZONA_1', 'VIA_ZONA_2', 'VIA_SIN_ZONA'].map((e, i) => ({
          tipoPrueba: 'VIA',
          etiqueta: e,
          puntos: 5 * i,
          orden: i + 1,
        })),
      ],
    };
    const v = configuracionGardada(d);
    expect(Object.keys(v.puntos)).toEqual([
      'BLOQUE_INTENTO_1',
      'BLOQUE_INTENTO_2',
      'BLOQUE_INTENTO_3',
      'BLOQUE_INTENTO_4',
      'BLOQUE_INTENTO_5',
      'VIA_ZONA_1',
      'VIA_ZONA_2',
      'VIA_SIN_ZONA',
    ]);
    expect(v.puntos['BLOQUE_INTENTO_5']).toBe(5);
  });
});
