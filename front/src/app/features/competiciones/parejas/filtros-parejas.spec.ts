import { EquipoDto } from '../../../core/api/modelos';
import { listaFiltrosPrueba, listaIndividualFiltrosPrueba } from '../../../testing/datos-prueba';
import {
  FiltrosParejas,
  SIN_FILTROS,
  ajustarFiltros,
  aplicarFiltros,
  estadoInscripcion,
  faltaTalla,
  hayFiltros,
  opcionesCategoria,
  ordenarPorCategoria,
  resumenCamisetas,
} from './filtros-parejas';

const lista = listaFiltrosPrueba();
const ids = (equipos: EquipoDto[]) => equipos.map((e) => e.id);
const equipo = (id: number) => lista.equipos.find((e) => e.id === id)!;

describe('filtros-parejas', () => {
  describe('estadoInscripcion', () => {
    it('con 0, 1 y 2 personas en un equipo de 2 (el vacío también tiene plazas libres)', () => {
      expect(estadoInscripcion(equipo(202), 2)).toBe('CON_PRAZAS');
      expect(estadoInscripcion(equipo(204), 2)).toBe('CON_PRAZAS');
      expect(estadoInscripcion(equipo(201), 2)).toBe('COMPLETA');
    });

    it('en individual (1 persona por inscripción): 0 es CON_PRAZAS y 1 es COMPLETA', () => {
      const [lucia, anton] = listaIndividualFiltrosPrueba().equipos;
      expect(estadoInscripcion(anton, 1)).toBe('CON_PRAZAS');
      expect(estadoInscripcion(lucia, 1)).toBe('COMPLETA');
    });
  });

  describe('faltaTalla', () => {
    it('es cierto con una persona sin talla, con plazas libres y con el equipo vacío', () => {
      expect(faltaTalla(equipo(201), 2)).toBe(true); // Lucía sin talla
      expect(faltaTalla(equipo(205), 2)).toBe(true); // Iria sin talla y una plaza libre
      expect(faltaTalla(equipo(204), 2)).toBe(true); // Brais con talla pero una plaza libre
      expect(faltaTalla(equipo(202), 2)).toBe(true); // vacío
    });

    it('es falso con el equipo completo y con todas las tallas', () => {
      expect(faltaTalla(equipo(203), 2)).toBe(false);
      expect(faltaTalla(equipo(206), 2)).toBe(false);
    });

    it('en individual: la inscripción pendiente y la persona sin talla', () => {
      const [lucia, anton, iria] = listaIndividualFiltrosPrueba().equipos;
      expect(faltaTalla(lucia, 1)).toBe(false);
      expect(faltaTalla(anton, 1)).toBe(true); // pendiente
      expect(faltaTalla(iria, 1)).toBe(true); // sin talla
    });
  });

  describe('ordenarPorCategoria', () => {
    it('ordena por la posición de la categoría y, dentro, por id', () => {
      expect(ids(ordenarPorCategoria(lista.equipos, lista.categorias))).toEqual([201, 204, 203, 205, 202, 206]);
    });

    it('devuelve un array nuevo y no toca el original', () => {
      const original = [...lista.equipos];
      const orden = ordenarPorCategoria(lista.equipos, lista.categorias);
      expect(orden).not.toBe(lista.equipos);
      expect(lista.equipos).toEqual(original);
    });

    it('una categoría desconocida va al final', () => {
      const raro = { ...equipo(201), id: 200, categoriaId: 99 };
      const orden = ordenarPorCategoria([raro, ...lista.equipos], lista.categorias);
      expect(ids(orden)).toEqual([201, 204, 203, 205, 202, 206, 200]);
    });
  });

  describe('opcionesCategoria', () => {
    it('"Todas" primero y una opción por categoría en el orden de la configuración, sin números', () => {
      expect(opcionesCategoria(lista.categorias)).toEqual([
        { id: null, nombre: '' },
        { id: 1, nombre: 'Mixta' },
        { id: 2, nombre: 'Feminina' },
        { id: 3, nombre: 'Masculina' },
        { id: 4, nombre: 'Veteranos' },
      ]);
    });
  });

  describe('aplicarFiltros', () => {
    const filtrar = (f: Partial<FiltrosParejas>) => ids(aplicarFiltros(lista.equipos, { ...SIN_FILTROS, ...f }, 2));

    it('sin filtros deja todo', () => {
      expect(filtrar({})).toEqual([201, 202, 203, 204, 205, 206]);
    });

    it('por categoría (por id)', () => {
      expect(filtrar({ categoriaId: 2 })).toEqual([203, 205]);
      expect(filtrar({ categoriaId: 4 })).toEqual([]);
    });

    it('por estado', () => {
      expect(filtrar({ estado: 'COMPLETA' })).toEqual([201, 203, 206]);
      expect(filtrar({ estado: 'CON_PRAZAS' })).toEqual([202, 204, 205]); // incluye el vacío
    });

    it('"Falta algunha talla"', () => {
      expect(filtrar({ estado: 'FALTA_TALLA' })).toEqual([201, 202, 204, 205]);
    });

    it('combinados: categoría + estado', () => {
      expect(filtrar({ categoriaId: 2, estado: 'FALTA_TALLA' })).toEqual([205]);
      expect(filtrar({ categoriaId: 1, estado: 'FALTA_TALLA' })).toEqual([201, 204]);
      expect(filtrar({ categoriaId: 1, estado: 'COMPLETA' })).toEqual([201]);
    });

    it('en individual: Entrou, Pendente y Falta algunha talla', () => {
      const ind = listaIndividualFiltrosPrueba();
      const f = (x: Partial<FiltrosParejas>) => ids(aplicarFiltros(ind.equipos, { ...SIN_FILTROS, ...x }, 1));
      expect(f({ estado: 'COMPLETA' })).toEqual([301, 303]);
      expect(f({ estado: 'CON_PRAZAS' })).toEqual([302]);
      expect(f({ estado: 'FALTA_TALLA' })).toEqual([302, 303]);
    });
  });

  describe('hayFiltros', () => {
    it('detecta cualquier filtro distinto del inicial', () => {
      expect(hayFiltros(SIN_FILTROS)).toBe(false);
      expect(hayFiltros({ ...SIN_FILTROS, categoriaId: 1 })).toBe(true);
      expect(hayFiltros({ ...SIN_FILTROS, estado: 'CON_PRAZAS' })).toBe(true);
      expect(hayFiltros({ ...SIN_FILTROS, estado: 'FALTA_TALLA' })).toBe(true);
    });
  });

  describe('ajustarFiltros', () => {
    it('si la categoría ya no existe, vuelve a "Todas" conservando el resto', () => {
      const f: FiltrosParejas = { categoriaId: 99, estado: 'COMPLETA' };
      expect(ajustarFiltros(f, lista)).toEqual({ categoriaId: null, estado: 'COMPLETA' });
    });

    it('si no cambia, devuelve el mismo objeto', () => {
      const f = { ...SIN_FILTROS, categoriaId: 2 };
      expect(ajustarFiltros(f, lista)).toBe(f);
      expect(ajustarFiltros(SIN_FILTROS, lista)).toBe(SIN_FILTROS);
    });
  });

  describe('resumenCamisetas', () => {
    it('parejas: las 6 tallas (con 0), sen talla y total', () => {
      expect(resumenCamisetas(lista.equipos)).toEqual({
        porTalla: { XS: 0, S: 1, M: 2, L: 1, XL: 1, XXL: 1 },
        senTalla: 2,
        total: 8,
      });
    });

    it('individual: solo cuenta a quien entró', () => {
      const r = resumenCamisetas(listaIndividualFiltrosPrueba().equipos);
      expect(r.porTalla).toEqual({ XS: 0, S: 0, M: 1, L: 0, XL: 0, XXL: 0 });
      expect(r.senTalla).toBe(1);
      expect(r.total).toBe(2);
    });

    it('sin equipos: todo a 0', () => {
      expect(resumenCamisetas([])).toEqual({
        porTalla: { XS: 0, S: 0, M: 0, L: 0, XL: 0, XXL: 0 },
        senTalla: 0,
        total: 0,
      });
    });

    it('una talla fuera de TALLAS se cuenta como "Sen talla" para que el total cuadre', () => {
      const raro: EquipoDto = { ...equipo(204), participantes: [{ id: 1, nombre: 'X', tallaCamiseta: 'XXXL' }] };
      const r = resumenCamisetas([raro]);
      expect(r.senTalla).toBe(1);
      expect(r.total).toBe(1);
    });
  });
});
