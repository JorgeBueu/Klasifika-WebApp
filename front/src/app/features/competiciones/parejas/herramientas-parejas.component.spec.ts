import { ComponentFixture, TestBed } from '@angular/core/testing';
import { token } from '../../../testing/estilos';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { FiltrosParejas, OpcionCategoria, ResumenCamisetas, SIN_FILTROS } from './filtros-parejas';
import { HerramientasParejasComponent } from './herramientas-parejas.component';

describe('HerramientasParejasComponent', () => {
  let fixture: ComponentFixture<HerramientasParejasComponent>;
  let el: HTMLElement;
  let filtrosEmitidos: FiltrosParejas[];
  let busquedas: string[];
  let quitados: number;

  beforeEach(() => parchearDialog());

  const OPCIONES: OpcionCategoria[] = [
    { id: null, nombre: '' },
    { id: 1, nombre: 'Mixta' },
    { id: 2, nombre: 'Feminina' },
    { id: 4, nombre: 'Veteranos' },
  ];
  const RESUMEN: ResumenCamisetas = {
    porTalla: { XS: 0, S: 1, M: 2, L: 1, XL: 1, XXL: 1 },
    senTalla: 2,
    total: 8,
  };

  function montar(
    cambios: {
      conFiltros?: boolean;
      hayEquipos?: boolean;
      categorias?: OpcionCategoria[];
      filtros?: FiltrosParejas;
      busqueda?: string;
      individual?: boolean;
    } = {},
  ) {
    fixture = TestBed.createComponent(HerramientasParejasComponent);
    const ref = fixture.componentRef;
    ref.setInput('conFiltros', cambios.conFiltros ?? false);
    ref.setInput('hayEquipos', cambios.hayEquipos ?? true);
    ref.setInput('categorias', cambios.categorias ?? OPCIONES);
    ref.setInput('filtros', cambios.filtros ?? SIN_FILTROS);
    ref.setInput('busqueda', cambios.busqueda ?? '');
    ref.setInput('individual', cambios.individual ?? false);
    ref.setInput('resumen', RESUMEN);
    filtrosEmitidos = [];
    busquedas = [];
    quitados = 0;
    fixture.componentInstance.filtrosCambiados.subscribe((f) => filtrosEmitidos.push(f));
    fixture.componentInstance.busquedaCambiada.subscribe((t) => busquedas.push(t));
    fixture.componentInstance.quitar.subscribe(() => quitados++);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const norm = (t: string | null | undefined) => (t ?? '').replace(/\s+/g, ' ').trim();
  const etiqueta = (texto: string) =>
    Array.from(el.querySelectorAll<HTMLLabelElement>('.selectores label')).find((l) =>
      norm(l.textContent).startsWith(texto),
    );
  const selector = (texto: string) => etiqueta(texto)?.querySelector<HTMLSelectElement>('select') ?? null;
  const opciones = (s: HTMLSelectElement | null) =>
    Array.from(s?.options ?? []).map((o) => norm(o.textContent));
  const elegir = (s: HTMLSelectElement, valor: string) => {
    s.value = valor;
    s.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  };
  // «Camisetas (n)»: se busca por su texto, porque la clase "camisetas" ya no existe (spec 013).
  const botonCamisetas = () =>
    Array.from(el.querySelectorAll<HTMLButtonElement>('app-resumen-camisetas button')).find((b) =>
      norm(b.textContent).startsWith('Camisetas'),
    )!;
  const css = () =>
    Array.from(document.querySelectorAll('style'))
      .map((s) => s.textContent ?? '')
      .join(' ');

  describe('contenido y orden', () => {
    it('selectores, "Quitar filtros", "Camisetas" y buscador, en ese orden, y sin contador (W1)', () => {
      montar({ conFiltros: true });
      const piezas = ['div.selectores', 'button.quitar', 'app-resumen-camisetas', 'input.filtro'];
      const hijos = Array.from(el.children).map((c) => piezas.find((p) => c.matches(p)));
      expect(hijos).toEqual(piezas);
      expect(el.querySelector('.contador')).toBeNull();
    });

    it('las etiquetas "Categoría:" y "Estado:" envuelven su <select>', () => {
      montar();
      expect(selector('Categoría:')).not.toBeNull();
      expect(selector('Estado:')).not.toBeNull();
    });

    it('en parejas, categorías sin números y estados con "Falta algunha talla"', () => {
      montar();
      expect(opciones(selector('Categoría:'))).toEqual(['Todas', 'Mixta', 'Feminina', 'Veteranos']);
      expect(opciones(selector('Estado:'))).toEqual([
        'Todos',
        'Completos',
        'Con prazas libres',
        'Falta algunha talla',
      ]);
    });

    it('en individual, el estado es "Todos · Entrou · Pendente · Falta algunha talla"', () => {
      montar({ individual: true });
      expect(opciones(selector('Estado:'))).toEqual(['Todos', 'Entrou', 'Pendente', 'Falta algunha talla']);
      expect(el.textContent).not.toContain('prazas');
    });

    it('con una sola categoría no hay selector de categoría, pero sí el de estado', () => {
      montar({
        categorias: [
          { id: null, nombre: '' },
          { id: 1, nombre: 'Única' },
        ],
      });
      expect(etiqueta('Categoría:')).toBeUndefined();
      expect(selector('Estado:')).not.toBeNull();
    });

    it('sin equipos no hay selectores, pero sí "Camisetas" y buscador', () => {
      montar({ hayEquipos: false });
      expect(el.querySelector('.selectores')).toBeNull();
      expect(norm(botonCamisetas().textContent)).toBe('Camisetas (8)');
      expect(botonCamisetas().classList).toContain('boton');
      expect(el.querySelector('input.filtro')).not.toBeNull();
    });

    it('"Quitar filtros" solo aparece con conFiltros', () => {
      montar();
      expect(el.querySelector('button.quitar')).toBeNull();
      montar({ conFiltros: true });
      expect(norm(el.querySelector('button.quitar')!.textContent)).toBe('Quitar filtros');
    });
  });

  describe('opción marcada', () => {
    it('refleja los filtros recibidos', () => {
      montar({ filtros: { categoriaId: 2, estado: 'FALTA_TALLA' } });
      expect(selector('Categoría:')!.value).toBe('2');
      expect(selector('Estado:')!.value).toBe('FALTA_TALLA');
    });

    it('sin filtros marca "Todas" y "Todos"', () => {
      montar();
      expect(selector('Categoría:')!.value).toBe('');
      expect(selector('Estado:')!.value).toBe('');
    });

    it('si el filtro recibido cambia (por ejemplo, a "Todas" tras una relectura), el selector lo muestra', () => {
      montar({ filtros: { categoriaId: 2, estado: null } });
      fixture.componentRef.setInput('filtros', SIN_FILTROS);
      fixture.detectChanges();
      expect(selector('Categoría:')!.value).toBe('');
    });
  });

  describe('eventos', () => {
    it('elegir una categoría emite el objeto completo y conserva el estado', () => {
      montar({ filtros: { categoriaId: null, estado: 'CON_PRAZAS' } });
      elegir(selector('Categoría:')!, '2');
      expect(filtrosEmitidos).toEqual([{ categoriaId: 2, estado: 'CON_PRAZAS' }]);
    });

    it('elegir "Todas" emite categoriaId null', () => {
      montar({ filtros: { categoriaId: 2, estado: null } });
      elegir(selector('Categoría:')!, '');
      expect(filtrosEmitidos).toEqual([SIN_FILTROS]);
    });

    it('elegir un estado emite el objeto completo y conserva la categoría; "Todos" lo quita', () => {
      montar({ filtros: { categoriaId: 1, estado: null } });
      elegir(selector('Estado:')!, 'FALTA_TALLA');
      expect(filtrosEmitidos.at(-1)).toEqual({ categoriaId: 1, estado: 'FALTA_TALLA' });
      elegir(selector('Estado:')!, '');
      expect(filtrosEmitidos.at(-1)).toEqual({ categoriaId: 1, estado: null });
    });

    it('en individual, "Entrou" y "Pendente" emiten COMPLETA y CON_PRAZAS', () => {
      montar({ individual: true });
      elegir(selector('Estado:')!, 'COMPLETA');
      elegir(selector('Estado:')!, 'CON_PRAZAS');
      expect(filtrosEmitidos.map((f) => f.estado)).toEqual(['COMPLETA', 'CON_PRAZAS']);
    });

    it('"Quitar filtros" emite quitar', () => {
      montar({ conFiltros: true });
      el.querySelector<HTMLButtonElement>('button.quitar')!.click();
      expect(quitados).toBe(1);
    });

    it('escribir en el buscador emite busquedaCambiada con el texto', () => {
      montar();
      const input = el.querySelector<HTMLInputElement>('input.filtro')!;
      input.value = 'Iria';
      input.dispatchEvent(new Event('input'));
      expect(busquedas).toEqual(['Iria']);
    });

    it('el buscador muestra el texto recibido', () => {
      montar({ busqueda: 'lucía' });
      expect(el.querySelector<HTMLInputElement>('input.filtro')!.value).toBe('lucía');
    });
  });

  describe('estilo (RF11)', () => {
    it('en 599 px la fila es una rejilla: desplegables a todo el ancho, luego buscador y "Camisetas", y "Quitar filtros" debajo (W1)', () => {
      montar();
      const media = css().match(/@media\s*\(max-width:\s*599px\)\s*\{[\s\S]*$/);
      expect(media).not.toBeNull();
      expect(media![0]).toMatch(/(?::host|\[_nghost[^\]]*\])\s*\{[^}]*display:\s*grid/);
      expect(media![0]).toMatch(/label[^{]*\{[^}]*flex-direction:\s*column/);
      expect(media![0]).toMatch(/select[^{]*\{[^}]*width:\s*100%/);
      // Los desplegables ocupan toda la línea 1 para que se lean en 375 px.
      expect(media![0]).toMatch(/\.selectores[^{]*\{[^}]*grid-row:\s*1;[^}]*grid-column:\s*1\s*\/\s*-1/);
      // Línea 2: buscador y "Camisetas".
      expect(media![0]).toMatch(/\.filtro[^{]*\{[^}]*grid-row:\s*2/);
      expect(media![0]).toMatch(/app-resumen-camisetas[^{]*\{[^}]*grid-row:\s*2/);
      // Línea 3: "Quitar filtros", solo cuando aparece.
      expect(media![0]).toMatch(/\.quitar[^{]*\{[^}]*grid-row:\s*3/);
    });

    it('selectores, buscador y "Quitar filtros" miden al menos 44 px', () => {
      montar();
      const reglas = css();
      // El alto es el token --alto-tactil, y ese token vale 44 px (styles.css).
      expect(token('alto-tactil')).toBe('44px');
      expect(reglas).toMatch(/select[^{]*\{[^}]*min-height:\s*var\(--alto-tactil\)/);
      expect(reglas).toMatch(/\.filtro[^{]*\{[^}]*min-height:\s*var\(--alto-tactil\)/);
      expect(reglas).toMatch(/\.quitar[^{]*\{[^}]*min-height:\s*var\(--alto-tactil\)/);
    });

    it('el host es flex con wrap y min-width 0 para que la página no se desplace en horizontal', () => {
      montar();
      expect(css()).toMatch(/(?::host|\[_nghost[^\]]*\])\s*\{[^}]*display:\s*flex[^}]*flex-wrap:\s*wrap[^}]*min-width:\s*0/);
    });
  });
});
