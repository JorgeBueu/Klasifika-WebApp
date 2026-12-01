import { enlacePantalla, enlacePublico } from './enlace-publico';

describe('enlacePantalla (spec 011, D73)', () => {
  it('es /p/<código>/pantalla sobre el servidor actual', () => {
    expect(enlacePantalla('K7M4XQ2ABCDE')).toBe(`${location.origin}/p/K7M4XQ2ABCDE/pantalla`);
  });
});

describe('enlacePublico (spec 011, P11, PA4)', () => {
  it('es la dirección corta /p/<código> sobre el servidor actual', () => {
    expect(enlacePublico('K7M4XQ2ABCDE')).toBe(`${location.origin}/p/K7M4XQ2ABCDE`);
  });

  it('no añade nada más (el modo pantalla lo pone cada pantalla, no esta función)', () => {
    expect(enlacePublico('ABC').endsWith('/p/ABC')).toBe(true);
  });
});
