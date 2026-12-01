import { reaccionResultados } from './reaccion-resultados';

describe('reaccionResultados (RF30)', () => {
  it('VIA_NO_ASIGNADA vuelve a la lista de vías', () => {
    expect(reaccionResultados(['VIA_NO_ASIGNADA'])).toBe('listaVias');
  });

  it('RESULTADOS_CERRADOS vuelve a la lista de competiciones', () => {
    expect(reaccionResultados(['RESULTADOS_CERRADOS'])).toBe('listaCompeticiones');
  });

  it('PARTICIPANTE_NO_ENCONTRADO y RESULTADO_NO_ENCONTRADO recargan la pantalla', () => {
    expect(reaccionResultados(['PARTICIPANTE_NO_ENCONTRADO'])).toBe('recargar');
    expect(reaccionResultados(['RESULTADO_NO_ENCONTRADO'])).toBe('recargar');
  });

  it('el resto solo se muestra', () => {
    expect(reaccionResultados(['NIVEL_NO_VALIDO'])).toBe('mostrar');
    expect(reaccionResultados(['SEN_CONEXION'])).toBe('mostrar');
  });
});
