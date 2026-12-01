import { enlaceCodigo, formatearCodigo, normalizarCodigo, urlWhatsApp } from './codigo-equipo';

describe('codigo-equipo', () => {
  it('normalizarCodigo quita espacios y guiones y pasa a mayusculas', () => {
    expect(normalizarCodigo('k7m 4xq')).toBe('K7M4XQ');
    expect(normalizarCodigo('K7M-4XQ')).toBe('K7M4XQ');
    expect(normalizarCodigo(' k7m4xq ')).toBe('K7M4XQ');
  });

  it('formatearCodigo pone el guion en medio', () => {
    expect(formatearCodigo('K7M4XQ')).toBe('K7M-4XQ');
  });

  it('enlaceCodigo usa el origen actual y el codigo sin guion', () => {
    expect(enlaceCodigo('K7M4XQ')).toBe(`${location.origin}/c/K7M4XQ`);
  });

  it('urlWhatsApp abre WhatsApp sin destinatario y codifica el texto', () => {
    const url = urlWhatsApp('Código K7M-4XQ & más');
    expect(url.startsWith('https://wa.me/?text=')).toBe(true);
    expect(url).not.toContain(' ');
    expect(url).toContain(encodeURIComponent('Código K7M-4XQ & más'));
  });
});
