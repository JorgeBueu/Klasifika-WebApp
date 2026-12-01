import { UrlSegment } from '@angular/router';
import { coincidirCompeticion } from './competicion.routes';

describe('coincidirCompeticion', () => {
  const coincidir = (...paths: string[]) =>
    coincidirCompeticion(
      paths.map((p) => new UrlSegment(p, {})),
      null as never,
      null as never,
    );

  it('acepta competiciones/7 con el id y sin apartado', () => {
    const r = coincidir('competiciones', '7')!;
    expect(r.consumed.length).toBe(2);
    expect(r.posParams!['id'].path).toBe('7');
    expect(r.posParams!['apartado']).toBeUndefined();
  });

  it('acepta competiciones/7/parellas (tambien la direccion antigua) con el apartado', () => {
    const r = coincidir('competiciones', '7', 'parellas')!;
    expect(r.consumed.length).toBe(3);
    expect(r.posParams!['id'].path).toBe('7');
    expect(r.posParams!['apartado'].path).toBe('parellas');
  });

  it('rechaza la lista (competiciones) y las direcciones con 4 segmentos', () => {
    expect(coincidir('competiciones')).toBeNull();
    expect(coincidir('competiciones', '7', 'a', 'b')).toBeNull();
    expect(coincidir('competiciones', '7', 'resultados', 'equipos')).toBeNull();
  });

  it('acepta la ficha: competiciones/7/resultados/equipos/12 con apartado "resultados" y equipoId', () => {
    const r = coincidir('competiciones', '7', 'resultados', 'equipos', '12')!;
    expect(r.consumed.length).toBe(5);
    expect(r.posParams!['id'].path).toBe('7');
    expect(r.posParams!['apartado'].path).toBe('resultados');
    expect(r.posParams!['equipoId'].path).toBe('12');
    expect(r.posParams!['pruebaId']).toBeUndefined();
  });

  it('acepta la edicion: .../resultados/equipos/12/pruebas/5 con equipoId y pruebaId', () => {
    const r = coincidir('competiciones', '7', 'resultados', 'equipos', '12', 'pruebas', '5')!;
    expect(r.consumed.length).toBe(7);
    expect(r.posParams!['apartado'].path).toBe('resultados');
    expect(r.posParams!['equipoId'].path).toBe('12');
    expect(r.posParams!['pruebaId'].path).toBe('5');
  });

  it('rechaza las formas largas que no son de "resultados" ni tienen la forma exacta', () => {
    expect(coincidir('competiciones', '7', 'parellas', 'equipos', '1')).toBeNull();
    expect(coincidir('competiciones', '7', 'resultados', 'xxx', '12')).toBeNull();
    expect(coincidir('competiciones', '7', 'resultados', 'equipos', '12', 'xxx', '5')).toBeNull();
    expect(coincidir('competiciones', '7', 'resultados', 'equipos', '12', 'pruebas')).toBeNull();
    expect(coincidir('competiciones', '7', 'resultados', 'equipos', '12', 'pruebas', '5', 'mas')).toBeNull();
    expect(coincidir('competiciones', '7', 'resultados', 'equipos', '12', 'pruebas', '5', 'a', 'b')).toBeNull();
  });

  it('rechaza otras rutas', () => {
    expect(coincidir('monitor', '7')).toBeNull();
    expect(coincidir()).toBeNull();
  });
});
