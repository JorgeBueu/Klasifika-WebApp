import { ComponentFixture, TestBed } from '@angular/core/testing';
import { LigazonPublica } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { LigazonPublicaComponent } from './ligazon-publica.component';

describe('LigazonPublicaComponent (spec 011, RF26, D33, D59, D73, PA1)', () => {
  let fixture: ComponentFixture<LigazonPublicaComponent>;
  let el: HTMLElement;

  const VIGENTE: LigazonPublica = { codigo: 'K7M4XQ2ABCDE', caducaEn: null, ultimoDia: null, caducada: false };
  const URL_MOVIL = `${location.origin}/p/K7M4XQ2ABCDE`;
  const URL_PANTALLA = `${location.origin}/p/K7M4XQ2ABCDE/pantalla`;

  /** Los dos bloques de la tarjeta: [móvil, pantalla]. */
  const bloques = () => Array.from(el.querySelectorAll<HTMLElement>('.bloque-ligazon'));
  const boton = (bloque: HTMLElement, texto: string) =>
    Array.from(bloque.querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texto);
  const campo = (bloque: HTMLElement) => bloque.querySelector<HTMLInputElement>('input.direccion')!;
  const abrir = (bloque: HTMLElement) => bloque.querySelector<HTMLAnchorElement>('a')!;

  function crear(ligazon: LigazonPublica = VIGENTE) {
    fixture = TestBed.createComponent(LigazonPublicaComponent);
    fixture.componentRef.setInput('ligazon', ligazon);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const ponerPortapapeles = (valor: unknown) =>
    Object.defineProperty(navigator, 'clipboard', { value: valor, configurable: true });

  afterEach(() => {
    vi.useRealTimers();
    ponerPortapapeles(undefined);
  });

  it('muestra el título y dos bloques: móviles (/p/<código>) y pantalla (/p/<código>/pantalla)', () => {
    crear();
    expect(el.querySelector('h2')!.textContent).toContain(GL['ligazon.titulo']);
    const [movil, pantalla] = bloques();
    expect(bloques().length).toBe(2);
    expect(movil.querySelector('h3')!.textContent!.trim()).toBe(GL['ligazon.movil']);
    expect(pantalla.querySelector('h3')!.textContent!.trim()).toBe(GL['ligazon.pantalla']);
    expect(campo(movil).value).toBe(URL_MOVIL);
    expect(campo(pantalla).value).toBe(URL_PANTALLA);
    expect(campo(movil).readOnly).toBe(true);
    expect(campo(pantalla).readOnly).toBe(true);
  });

  it('cada campo se nombra con su ligazón (aria-label)', () => {
    crear();
    const [movil, pantalla] = bloques();
    expect(campo(movil).getAttribute('aria-label')).toBe(GL['ligazon.movil']);
    expect(campo(pantalla).getAttribute('aria-label')).toBe(GL['ligazon.pantalla']);
  });

  it('cada "Abrir" es un enlace a su dirección en una pestaña nueva y sin opener', () => {
    crear();
    const [movil, pantalla] = bloques();
    for (const [bloque, url] of [
      [movil, URL_MOVIL],
      [pantalla, URL_PANTALLA],
    ] as const) {
      const a = abrir(bloque);
      expect(a.textContent!.trim()).toBe(GL['ligazon.abrir']);
      expect(a.getAttribute('href')).toBe(url);
      expect(a.getAttribute('target')).toBe('_blank');
      expect(a.getAttribute('rel')).toContain('noopener');
    }
    expect(el.querySelectorAll('a').length).toBe(2);
  });

  it('copiar la de móviles copia /p/<código> y muestra "Ligazón copiada" solo en su bloque durante 3 s', async () => {
    vi.useFakeTimers();
    const escribir = vi.fn().mockResolvedValue(undefined);
    ponerPortapapeles({ writeText: escribir });
    crear();
    expect(el.textContent).not.toContain(GL['ligazon.copiada']);

    const [movil, pantalla] = bloques();
    boton(movil, GL['ligazon.copiar'])!.click();
    await vi.advanceTimersByTimeAsync(0);
    fixture.detectChanges();
    expect(escribir).toHaveBeenCalledWith(URL_MOVIL);
    expect(movil.textContent).toContain(GL['ligazon.copiada']);
    expect(pantalla.textContent).not.toContain(GL['ligazon.copiada']);

    await vi.advanceTimersByTimeAsync(3000);
    fixture.detectChanges();
    expect(el.textContent).not.toContain(GL['ligazon.copiada']);
  });

  it('copiar la de pantalla copia /p/<código>/pantalla y el aviso sale solo en su bloque', async () => {
    const escribir = vi.fn().mockResolvedValue(undefined);
    ponerPortapapeles({ writeText: escribir });
    crear();

    const [movil, pantalla] = bloques();
    boton(pantalla, GL['ligazon.copiar'])!.click();
    await Promise.resolve();
    await Promise.resolve();
    fixture.detectChanges();
    expect(escribir).toHaveBeenCalledWith(URL_PANTALLA);
    expect(pantalla.textContent).toContain(GL['ligazon.copiada']);
    expect(movil.textContent).not.toContain(GL['ligazon.copiada']);
  });

  it('si el navegador no tiene portapapeles, selecciona el campo de ese bloque y no dice "copiada"', async () => {
    ponerPortapapeles(undefined);
    crear();
    const [movil, pantalla] = bloques();
    const seleccionarMovil = vi.spyOn(campo(movil), 'select');
    const seleccionarPantalla = vi.spyOn(campo(pantalla), 'select');
    boton(pantalla, GL['ligazon.copiar'])!.click();
    await Promise.resolve();
    fixture.detectChanges();
    expect(seleccionarPantalla).toHaveBeenCalled();
    expect(seleccionarMovil).not.toHaveBeenCalled();
    expect(el.textContent).not.toContain(GL['ligazon.copiada']);
  });

  it('si el portapapeles rechaza la copia, también selecciona el campo de ese bloque', async () => {
    ponerPortapapeles({ writeText: vi.fn().mockRejectedValue(new Error('denegado')) });
    crear();
    const [movil] = bloques();
    const seleccionar = vi.spyOn(campo(movil), 'select');
    boton(movil, GL['ligazon.copiar'])!.click();
    await Promise.resolve();
    await Promise.resolve();
    fixture.detectChanges();
    expect(seleccionar).toHaveBeenCalled();
    expect(el.textContent).not.toContain(GL['ligazon.copiada']);
  });

  it('caducada con fecha: "A ligazón pública caducou o DD/MM/AAAA", sin bloques ni botones (D59)', () => {
    crear({ codigo: 'K7M4XQ2ABCDE', caducaEn: '2027-06-27T22:00:00Z', ultimoDia: '2027-06-27', caducada: true });
    expect(el.textContent).toContain('A ligazón pública caducou o 27/06/2027');
    expect(bloques().length).toBe(0);
    expect(el.querySelector('input')).toBeNull();
    expect(el.querySelector('button')).toBeNull();
    expect(el.querySelector('a')).toBeNull();
    expect(el.textContent).not.toContain('K7M4XQ2ABCDE');
  });

  it('caducada sin fecha (fecha_fin vacía): "A ligazón pública caducou.", sin bloques ni botones (PA1)', () => {
    crear({ codigo: 'K7M4XQ2ABCDE', caducaEn: null, ultimoDia: null, caducada: true });
    expect(el.textContent).toContain('A ligazón pública caducou.');
    expect(el.textContent).not.toContain(' o ');
    expect(bloques().length).toBe(0);
    expect(el.querySelector('input')).toBeNull();
    expect(el.querySelector('button')).toBeNull();
    expect(el.querySelector('a')).toBeNull();
  });

  it('los botones miden al menos 44 px de alto (clase boton) y no son del formulario', () => {
    crear();
    for (const bloque of bloques()) {
      expect(boton(bloque, GL['ligazon.copiar'])!.classList.contains('boton')).toBe(true);
      expect(boton(bloque, GL['ligazon.copiar'])!.getAttribute('type')).toBe('button');
    }
  });
});
