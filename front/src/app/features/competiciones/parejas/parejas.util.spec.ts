import { EquipoDto } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import {
  columnaIntegrantes,
  columnaTallas,
  entrou,
  filtrarEquipos,
  prazasLibres,
  tallaIndividual,
  textoCompartir,
  totalIndividual,
} from './parejas.util';

const equipo = (nombre: string, codigo: string, personas: [string, string | null][]): EquipoDto => ({
  id: 1,
  nombre,
  categoriaId: 10,
  categoriaNombre: 'Mixta',
  codigo,
  participantes: personas.map(([n, t], i) => ({ id: i + 1, nombre: n, tallaCamiseta: t })),
});

describe('parejas.util', () => {
  const rocas = equipo('Rocainómanas', 'K7M4XQ', [['Lucía', 'M']]);
  const croquis = equipo('Croquis', 'H3P9RT', []);

  it('columnaIntegrantes solo pone los nombres, sin relleno por las plazas libres', () => {
    expect(columnaIntegrantes(rocas)).toBe('Lucía');
    expect(columnaIntegrantes(croquis)).toBe('');
    expect(columnaIntegrantes(equipo('X', 'AAAAAA', [['Lucía', 'M'], ['Marta', null]]))).toBe('Lucía · Marta');
  });

  it('prazasLibres cuenta las plazas que faltan segun personas por equipo', () => {
    expect(prazasLibres(rocas, 2)).toBe(1);
    expect(prazasLibres(croquis, 2)).toBe(2);
    expect(prazasLibres(equipo('Solo', 'AAAAAA', [['Noa', null]]), 1)).toBe(0);
  });

  it('columnaTallas pone — si no hay talla o la plaza esta libre', () => {
    expect(columnaTallas(rocas, 2)).toBe('M · —');
    expect(columnaTallas(equipo('X', 'AAAAAA', [['A', null], ['B', 'S']]), 2)).toBe('— · S');
  });

  it('filtrarEquipos filtra por equipo, persona y codigo sin distinguir mayusculas', () => {
    const todos = [rocas, croquis];
    expect(filtrarEquipos(todos, '')).toEqual(todos);
    expect(filtrarEquipos(todos, 'LUCÍA')).toEqual([rocas]);
    expect(filtrarEquipos(todos, 'croq')).toEqual([croquis]);
    expect(filtrarEquipos(todos, 'k7m-4xq')).toEqual([rocas]);
    expect(filtrarEquipos(todos, 'h3p 9rt')).toEqual([croquis]);
    expect(filtrarEquipos(todos, 'zzz')).toEqual([]);
  });

  it('textoCompartir incluye equipo, competicion, codigo con guion y enlace', () => {
    const texto = textoCompartir(
      new TraduccionService(),
      'parellas.whatsapp',
      'San Granito 2027',
      'Rocainómanas',
      'K7M4XQ',
    );
    expect(texto).toContain('Rocainómanas');
    expect(texto).toContain('San Granito 2027');
    expect(texto).toContain('K7M-4XQ');
    expect(texto).toContain(`${location.origin}/c/K7M4XQ`);
    expect(texto).not.toContain('{');
    expect(GL['parellas.whatsapp']).toBeTruthy();
  });

  it('textoCompartir individual se dirige a la persona, con codigo, enlace y «Entrar»', () => {
    const texto = textoCompartir(new TraduccionService(), 'individual.whatsapp', 'San Granito 2027', 'Lucía', 'K7M4XQ');
    expect(texto).toContain('Lucía');
    expect(texto).toContain('San Granito 2027');
    expect(texto).toContain('K7M-4XQ');
    expect(texto).toContain(`${location.origin}/c/K7M4XQ`);
    expect(texto).toContain('«Entrar»');
    expect(texto.toLowerCase()).not.toContain('equipo');
    expect(texto).not.toContain('{');
  });

  it('totalIndividual usa plural y singular en inscritos y en entrados', () => {
    const t = new TraduccionService();
    expect(totalIndividual(t, 12, 9)).toBe('12 participantes · 9 entraron');
    expect(totalIndividual(t, 1, 0)).toBe('1 participante · 0 entraron');
    expect(totalIndividual(t, 1, 1)).toBe('1 participante · 1 entrou');
  });

  it('entrou y tallaIndividual miran a la unica persona de la inscripcion', () => {
    const lucia = equipo('Lucía', 'K7M4XQ', [['Lucía', 'M']]);
    const anton = equipo('Antón', 'H3P9RT', []);
    const sinTalla = equipo('Noa', 'AAAAAA', [['Noa', null]]);
    expect(entrou(lucia)).toBe(true);
    expect(entrou(anton)).toBe(false);
    expect(tallaIndividual(lucia)).toBe('M');
    expect(tallaIndividual(anton)).toBe('—');
    expect(tallaIndividual(sinTalla)).toBe('—');
  });
});
