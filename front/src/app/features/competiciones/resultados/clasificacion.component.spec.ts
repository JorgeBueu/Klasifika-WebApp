import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { CategoriaClasificacion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { clasificacionPrueba } from '../../../testing/datos-prueba';
import { ClasificacionComponent } from './clasificacion.component';

describe('ClasificacionComponent (RF6 a RF9)', () => {
  let fixture: ComponentFixture<ClasificacionComponent>;
  let el: HTMLElement;

  const C = clasificacionPrueba();
  const MIXTA = C.categorias[0];
  const CATEGORIAS = C.categorias.map((c) => ({ categoriaId: c.categoriaId, nombre: c.nombre }));

  function pintar(
    ajustes: {
      categoria?: CategoriaClasificacion;
      categorias?: { categoriaId: number; nombre: string }[];
      texto?: string;
      individual?: boolean;
      finalizada?: boolean;
    } = {},
  ) {
    fixture = TestBed.createComponent(ClasificacionComponent);
    fixture.componentRef.setInput('competicionId', 7);
    fixture.componentRef.setInput('categoria', ajustes.categoria ?? MIXTA);
    fixture.componentRef.setInput('categorias', ajustes.categorias ?? CATEGORIAS);
    fixture.componentRef.setInput('texto', ajustes.texto ?? '');
    fixture.componentRef.setInput('individual', ajustes.individual ?? false);
    fixture.componentRef.setInput('finalizada', ajustes.finalizada ?? false);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const fila = (id: number) => el.querySelector(`tr[data-equipo="${id}"]`) as HTMLElement;
  const celdas = (id: number) =>
    Array.from(fila(id).querySelectorAll('td')).map((c) => c.textContent!.replace(/\s+/g, ' ').trim());
  const cabeceras = () =>
    Array.from(el.querySelectorAll('thead th')).map((c) => c.textContent!.replace(/\s+/g, ' ').trim());
  const INICIACION = [{ categoriaId: 5, nombre: 'Iniciación' }];

  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));

  it('el titulo dice "Clasificación en directo · Mixta" y, finalizada, "Clasificación final · Mixta"', () => {
    pintar();
    expect(el.querySelector('h2')!.textContent!.trim()).toBe('Clasificación en directo · Mixta');
    pintar({ finalizada: true });
    expect(el.querySelector('h2')!.textContent!.trim()).toBe('Clasificación final · Mixta');
  });

  describe('selector de categoria (RF7, D16)', () => {
    it('un boton por categoria, en orden, sin "Todas", con la elegida con aria-pressed', () => {
      pintar();
      const botones = Array.from(el.querySelectorAll('[role="group"] button'));
      expect(botones.map((b) => b.textContent!.trim())).toEqual(['Mixta', 'Feminina', 'Masculina']);
      expect(botones.map((b) => b.getAttribute('aria-pressed'))).toEqual(['true', 'false', 'false']);
      expect(el.querySelector('[role="group"]')!.getAttribute('aria-label')).toBe(GL['clasificacion.categorias']);
    });

    it('pulsar una categoria emite su id', () => {
      pintar();
      const emitido: number[] = [];
      fixture.componentInstance.categoriaCambiada.subscribe((id) => emitido.push(id));
      (el.querySelectorAll('[role="group"] button')[1] as HTMLButtonElement).click();
      expect(emitido).toEqual([2]);
    });

    it('con una sola categoria no se muestra', () => {
      pintar({ categorias: [CATEGORIAS[0]] });
      expect(el.querySelector('[role="group"]')).toBeNull();
    });
  });

  describe('buscador y contador (RF8, RF9)', () => {
    it('el placeholder y el nombre accesible son los de equipo o persona', () => {
      pintar();
      const campo = el.querySelector('input[type="search"]') as HTMLInputElement;
      expect(campo.placeholder).toBe('Buscar equipo ou persoa');
      expect(campo.getAttribute('aria-label')).toBe('Buscar equipo ou persoa');
      pintar({ individual: true });
      expect((el.querySelector('input[type="search"]') as HTMLInputElement).placeholder).toBe('Buscar persoa');
    });

    it('escribir emite el texto', () => {
      pintar();
      const emitido: string[] = [];
      fixture.componentInstance.textoCambiado.subscribe((t) => emitido.push(t));
      const campo = el.querySelector('input[type="search"]') as HTMLInputElement;
      campo.value = 'lucia';
      campo.dispatchEvent(new Event('input'));
      expect(emitido).toEqual(['lucia']);
    });

    it('la cabecera dice "Equipos (3)" y con texto "Equipos (1 de 3)"', () => {
      pintar();
      expect(cabeceras()[1]).toBe('Equipos (3)');
      pintar({ texto: 'lucia' });
      expect(cabeceras()[1]).toBe('Equipos (1 de 3)');
      expect(el.querySelectorAll('tbody tr').length).toBe(1);
    });

    it('filtrar no cambia la posicion: Desplome sigue siendo 2.º', () => {
      pintar({ texto: 'desplome' });
      expect(celdas(101)[0]).toContain('2.º');
    });

    it('sin coincidencias: "Equipos (0 de 3)" y el mensaje', () => {
      pintar({ texto: 'zzz' });
      expect(cabeceras()[1]).toBe('Equipos (0 de 3)');
      expect(el.textContent).toContain('Ningún equipo coincide coa busca.');
      expect(el.querySelectorAll('tbody tr').length).toBe(0);
    });

    it('categoria sin equipos: el mensaje de vacia, sin tabla', () => {
      pintar({ categoria: C.categorias[2] });
      expect(el.textContent).toContain('Aínda non hai ningún equipo nesta categoría.');
      expect(el.querySelector('table')).toBeNull();
    });
  });

  describe('tabla (RF9)', () => {
    it('columnas Pos., Equipos (N), Integrantes, Puntos y una ultima con nombre accesible "Accións"', () => {
      pintar();
      expect(cabeceras().slice(0, 4)).toEqual(['Pos.', 'Equipos (3)', 'Integrantes', 'Puntos']);
      const ultima = el.querySelectorAll('thead th')[4];
      expect(ultima.textContent!.trim()).toBe('Accións');
      expect(ultima.querySelector('.oculto')).not.toBeNull();
    });

    it('posicion, nombre, integrantes con " · " y puntos con "pts"', () => {
      pintar();
      expect(celdas(100).slice(0, 4)).toEqual(['1.º', 'Rocainómanas', 'Marta · Lucía', '61 pts']);
      expect(celdas(101).slice(0, 4)).toEqual(['2.º', 'Desplome', 'Hugo', '48 pts']);
    });

    it('los empatados con puntos llevan "1.º" repetido con aria-label "1.º, empate", sin la palabra "Empate"', () => {
      pintar({ categoria: C.categorias[1] });
      expect(celdas(110)[0]).toBe('1.º');
      expect(celdas(111)[0]).toBe('1.º');
      expect(fila(110).querySelector('td.pos')!.getAttribute('aria-label')).toBe('1.º, empate');
      expect(fila(111).querySelector('td.pos')!.getAttribute('aria-label')).toBe('1.º, empate');
      expect(fila(110).textContent).not.toContain('Empate');
      expect(fila(110).querySelector('.empate')).toBeNull();
    });

    it('los no empatados, incluido el de 0 puntos, llevan "3.º" sin aria-label', () => {
      pintar();
      expect(el.querySelector('.empate')).toBeNull();
      expect(el.textContent).not.toContain('Empate');
      expect(celdas(102)[0]).toBe('3.º');
      expect(fila(102).querySelector('td.pos')!.hasAttribute('aria-label')).toBe(false);
    });

    it('sin nadie dentro: "Sen ninguén dentro", sin enlace, sin "pulsable" y sin emitir al pulsar', () => {
      pintar();
      expect(celdas(102)[2]).toBe('Sen ninguén dentro');
      expect(fila(102).querySelector('.suave')).not.toBeNull();
      expect(fila(102).querySelector('a')).toBeNull();
      expect(fila(102).classList.contains('pulsable')).toBe(false);
      const emitido: number[] = [];
      fixture.componentInstance.elegido.subscribe((id) => emitido.push(id));
      fila(102).click();
      expect(emitido).toEqual([]);
    });

    it('el clic en la fila emite el equipoId', () => {
      pintar();
      expect(fila(100).classList.contains('pulsable')).toBe(true);
      const emitido: number[] = [];
      fixture.componentInstance.elegido.subscribe((id) => emitido.push(id));
      fila(100).click();
      expect(emitido).toEqual([100]);
    });

    it('"Ver ficha" es un enlace a la ficha y su clic no emite otra vez', () => {
      pintar();
      // el enlace es un RouterLink de verdad: se intercepta la navegación para que no salga de la prueba
      const ir = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      const enlace = fila(100).querySelector('a.ver-ficha') as HTMLAnchorElement;
      expect(enlace.textContent!.trim()).toBe('Ver ficha');
      expect(enlace.getAttribute('href')).toBe('/competiciones/7/resultados/equipos/100');
      const emitido: number[] = [];
      fixture.componentInstance.elegido.subscribe((id) => emitido.push(id));
      enlace.click();
      expect(emitido).toEqual([]);
      expect(ir).toHaveBeenCalledTimes(1);
    });

    it('la fila no es enfocable por si misma (solo el enlace)', () => {
      pintar();
      expect(fila(100).hasAttribute('tabindex')).toBe(false);
    });

    it('el contenedor de la tabla admite el foco por programa (T-12)', () => {
      pintar();
      expect(el.querySelector('.tabla')!.getAttribute('tabindex')).toBe('-1');
    });
  });

  describe('individual (RF9 de la 004)', () => {
    const individual = (): CategoriaClasificacion => ({
      categoriaId: 5,
      nombre: 'Iniciación',
      equipos: [
        {
          equipoId: 200,
          nombre: 'Marta',
          posicion: 1,
          empate: false,
          sinNadieDentro: false,
          integrantes: [{ id: 2000, nombre: 'Marta' }],
          puntos: 30,
        },
        { equipoId: 201, nombre: 'Antón', posicion: 2, empate: false, sinNadieDentro: true, integrantes: [], puntos: 0 },
      ],
    });

    it('sin "Integrantes", con "Persoas (N)" y la etiqueta "Pendente" en quien no ha entrado', () => {
      pintar({ individual: true, categoria: individual(), categorias: INICIACION });
      expect(cabeceras().slice(0, 3)).toEqual(['Pos.', 'Persoas (2)', 'Puntos']);
      expect(el.textContent).not.toContain('Integrantes');
      expect(el.textContent).not.toContain('Sen ninguén dentro');
      expect(fila(201).querySelector('.etiqueta.pendente')!.textContent!.trim()).toBe('Pendente');
      expect(fila(200).querySelector('.pendente')).toBeNull();
      expect(fila(201).querySelector('a')).toBeNull();
      expect(fila(201).classList.contains('pulsable')).toBe(false);
      expect(fila(200).querySelector('a.ver-ficha')).not.toBeNull();
    });

    it('con texto, "Persoas (1 de 2)"; sin coincidencias y vacia, los mensajes de persona', () => {
      pintar({ individual: true, categoria: individual(), texto: 'anton', categorias: INICIACION });
      expect(cabeceras()[1]).toBe('Persoas (1 de 2)');
      pintar({ individual: true, categoria: individual(), texto: 'zzz', categorias: INICIACION });
      expect(el.textContent).toContain('Ningunha persoa coincide coa busca.');
      pintar({ individual: true, categoria: { ...individual(), equipos: [] }, categorias: INICIACION });
      expect(el.textContent).toContain('Aínda non hai ninguén nesta categoría.');
    });
  });
});
