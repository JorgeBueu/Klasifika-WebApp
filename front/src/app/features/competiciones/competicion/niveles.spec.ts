import { GL } from '../../../core/i18n/gl';
import { ParamsTexto } from '../../../core/i18n/traduccion.service';
import {
  ariaIntentos,
  etiquetasBloque,
  etiquetasVia,
  nombreCortoNivel,
  nombreNivel,
  textoIntentos,
  TODAS_ETIQUETAS,
} from './niveles';

describe('niveles (RF15, RF21)', () => {
  // Traductor de prueba: el catálogo real con los marcadores rellenados.
  const t = (clave: string, params?: ParamsTexto) =>
    GL[clave].replace(/\{(\w+)\}/g, (_, k: string) => String(params?.[k]));
  const bloque = (k: number, n: number) => nombreNivel(`BLOQUE_INTENTO_${k}`, n, t);

  it('con 1 intento, el unico es "Top (calquera intento)"', () => {
    expect(bloque(1, 1)).toBe('Top (calquera intento)');
  });

  it('con 3 intentos, el 3.º es "ou máis" y los anteriores no', () => {
    expect([1, 2, 3].map((k) => bloque(k, 3))).toEqual(['1.º intento', '2.º intento', '3.º intento ou máis']);
  });

  it('con 5 intentos, el 3.º ya no lleva "ou máis" y el 5.º si', () => {
    expect([1, 2, 3, 4, 5].map((k) => bloque(k, 5))).toEqual([
      '1.º intento',
      '2.º intento',
      '3.º intento',
      '4.º intento',
      '5.º intento ou máis',
    ]);
  });

  it('con 2 y 4 intentos el ultimo es el que lleva "ou máis"', () => {
    expect(bloque(1, 2)).toBe('1.º intento');
    expect(bloque(2, 2)).toBe('2.º intento ou máis');
    expect(bloque(4, 4)).toBe('4.º intento ou máis');
    expect(bloque(3, 4)).toBe('3.º intento');
  });

  it('las zonas van de "Zona 1" a "Zona 5" y "Sen zona" tiene nombre propio', () => {
    expect([1, 2, 3, 4, 5].map((k) => nombreNivel(`VIA_ZONA_${k}`, 3, t))).toEqual([
      'Zona 1',
      'Zona 2',
      'Zona 3',
      'Zona 4',
      'Zona 5',
    ]);
    expect(nombreNivel('VIA_SIN_ZONA', 3, t)).toBe('Sen zona');
  });

  describe('nombres cortos de los botones (RF37)', () => {
    const corto = (etiqueta: string, n: number) => nombreCortoNivel(etiqueta, n, t);

    it('con 1 intento, "Top"', () => {
      expect(corto('BLOQUE_INTENTO_1', 1)).toBe('Top');
    });

    it('con 3 intentos: "1.º", "2.º" y "3.º+"', () => {
      expect([1, 2, 3].map((k) => corto(`BLOQUE_INTENTO_${k}`, 3))).toEqual(['1.º', '2.º', '3.º+']);
    });

    it('con 2 y 5 intentos el "+" solo va en el ultimo', () => {
      expect([1, 2].map((k) => corto(`BLOQUE_INTENTO_${k}`, 2))).toEqual(['1.º', '2.º+']);
      expect([1, 2, 3, 4, 5].map((k) => corto(`BLOQUE_INTENTO_${k}`, 5))).toEqual([
        '1.º',
        '2.º',
        '3.º',
        '4.º',
        '5.º+',
      ]);
    });

    it('las vias usan "Zona 2" y "Sen zona"', () => {
      expect(corto('VIA_ZONA_2', 3)).toBe('Zona 2');
      expect(corto('VIA_SIN_ZONA', 3)).toBe('Sen zona');
    });
  });

  describe('botones de "Bloques" del participante (RF11, RF14)', () => {
    const texto = (k: number, n: number) => textoIntentos(`BLOQUE_INTENTO_${k}`, n, t);
    const aria = (k: number, n: number) => ariaIntentos(`BLOQUE_INTENTO_${k}`, n, t);

    it('con 1 intento, "Top" en texto y en etiqueta accesible', () => {
      expect(texto(1, 1)).toBe('Top');
      expect(aria(1, 1)).toBe('Top');
    });

    it('con 2 intentos: "1", "2+" / "1 intento", "2 ou máis intentos"', () => {
      expect([1, 2].map((k) => texto(k, 2))).toEqual(['1', '2+']);
      expect([1, 2].map((k) => aria(k, 2))).toEqual(['1 intento', '2 ou máis intentos']);
    });

    it('con 3 intentos: "1", "2", "3+" / "1 intento", "2 intentos", "3 ou máis intentos"', () => {
      expect([1, 2, 3].map((k) => texto(k, 3))).toEqual(['1', '2', '3+']);
      expect([1, 2, 3].map((k) => aria(k, 3))).toEqual(['1 intento', '2 intentos', '3 ou máis intentos']);
    });

    it('con 5 intentos el "+" solo va en el 5', () => {
      expect([1, 2, 3, 4, 5].map((k) => texto(k, 5))).toEqual(['1', '2', '3', '4', '5+']);
      expect(aria(5, 5)).toBe('5 ou máis intentos');
    });
  });

  it('etiquetasBloque(n) y etiquetasVia(m) dan las claves visibles; "Sen zona" siempre al final', () => {
    expect(etiquetasBloque(2)).toEqual(['BLOQUE_INTENTO_1', 'BLOQUE_INTENTO_2']);
    expect(etiquetasVia(1)).toEqual(['VIA_ZONA_1', 'VIA_SIN_ZONA']);
    expect(etiquetasVia(5).at(-1)).toBe('VIA_SIN_ZONA');
    expect(etiquetasVia(5).length).toBe(6);
  });

  it('TODAS_ETIQUETAS son las 11 claves', () => {
    expect(TODAS_ETIQUETAS.length).toBe(11);
    expect(new Set(TODAS_ETIQUETAS).size).toBe(11);
  });
});
