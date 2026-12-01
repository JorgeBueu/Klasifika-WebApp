import { parsearSse } from './sse.util';

describe('parsearSse (spec 009, T-11)', () => {
  it('lee un evento completo', () => {
    const r = parsearSse('event: cambio\ndata: 1\n\n');
    expect(r.eventos).toEqual([{ evento: 'cambio', datos: '1' }]);
    expect(r.resto).toBe('');
  });

  it('lee dos eventos que llegan en el mismo trozo', () => {
    const r = parsearSse('event: listo\ndata: ok\n\nevent: cambio\ndata: 2\n\n');
    expect(r.eventos.map((e) => e.evento)).toEqual(['listo', 'cambio']);
    expect(r.resto).toBe('');
  });

  it('deja en `resto` el evento partido entre dos trozos y lo completa con el siguiente', () => {
    const a = parsearSse('event: cambio\nda');
    expect(a.eventos).toEqual([]);
    expect(a.resto).toBe('event: cambio\nda');
    const b = parsearSse(a.resto + 'ta: 3\n\n');
    expect(b.eventos).toEqual([{ evento: 'cambio', datos: '3' }]);
    expect(b.resto).toBe('');
  });

  it('ignora los comentarios (latido) ', () => {
    const r = parsearSse(': latido\n\nevent: estado\ndata: FINALIZADA\n\n');
    expect(r.eventos).toEqual([{ evento: 'estado', datos: 'FINALIZADA' }]);
  });

  it('acepta saltos de línea \r\n', () => {
    const r = parsearSse('event: cambio\r\ndata: 4\r\n\r\nevent: listo\r\n');
    expect(r.eventos).toEqual([{ evento: 'cambio', datos: '4' }]);
    expect(r.resto).toBe('event: listo\r\n');
  });

  it('un evento sin nombre es "message" y varias líneas data se unen con salto de línea', () => {
    const r = parsearSse('data: a\ndata: b\n\n');
    expect(r.eventos).toEqual([{ evento: 'message', datos: 'a\nb' }]);
  });
});
