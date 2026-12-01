import { ComponentFixture, TestBed } from '@angular/core/testing';
import { textoEstilosGlobales, token } from '../../../testing/estilos';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { ResumenCamisetas } from './filtros-parejas';
import { ResumenCamisetasComponent } from './resumen-camisetas.component';

describe('ResumenCamisetasComponent', () => {
  let fixture: ComponentFixture<ResumenCamisetasComponent>;
  let el: HTMLElement;

  beforeEach(() => parchearDialog());

  const RESUMEN: ResumenCamisetas = {
    porTalla: { XS: 0, S: 1, M: 2, L: 1, XL: 1, XXL: 1 },
    senTalla: 2,
    total: 8,
  };

  function montar(resumen: ResumenCamisetas = RESUMEN) {
    fixture = TestBed.createComponent(ResumenCamisetasComponent);
    fixture.componentRef.setInput('resumen', resumen);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  // El botón del resumen: el único de fuera de la ventana. Se busca por su texto (la clase "camisetas" ya no existe).
  const boton = () =>
    Array.from(el.querySelectorAll<HTMLButtonElement>('button')).find((b) => norm(b.textContent).startsWith('Camisetas'))!;
  const dialogo = () => el.querySelector<HTMLDialogElement>('dialog')!;
  const norm = (t: string | null | undefined) => (t ?? '').replace(/\s+/g, ' ').trim();
  const abrir = () => {
    boton().click();
    fixture.detectChanges();
  };
  const css = () =>
    Array.from(document.querySelectorAll('style'))
      .map((s) => s.textContent ?? '')
      .join(' ');

  describe('botón y ventana (RF8)', () => {
    it('el botón dice "Camisetas (8)" y la ventana empieza cerrada', () => {
      montar();
      expect(norm(boton().textContent)).toBe('Camisetas (8)');
      expect(boton().getAttribute('type')).toBe('button');
      expect(dialogo().hasAttribute('open')).toBe(false);
    });

    it('con 0 participantes el botón dice "Camisetas (0)"', () => {
      montar({ porTalla: { XS: 0, S: 0, M: 0, L: 0, XL: 0, XXL: 0 }, senTalla: 0, total: 0 });
      expect(norm(boton().textContent)).toBe('Camisetas (0)');
    });

    it('al pulsar se abre con el título "Resumo de camisetas" enlazado con aria-labelledby', () => {
      montar();
      abrir();
      expect(dialogo().hasAttribute('open')).toBe(true);
      const titulo = dialogo().querySelector('h2')!;
      expect(norm(titulo.textContent)).toBe('Resumo de camisetas');
      expect(dialogo().getAttribute('aria-labelledby')).toBe(titulo.id);
    });

    it('el botón es principal (clase "boton" y no "secundario", como "Crear equipo") (W3)', () => {
      montar();
      expect(boton().classList).toContain('boton');
      expect(boton().classList).not.toContain('secundario');
    });

    it('la ventana no tiene X: el único botón es "Pechar" (W3)', () => {
      montar();
      abrir();
      expect(dialogo().querySelector('button.cerrar')).toBeNull();
      expect(dialogo().querySelector('[aria-label="Pechar"]')).toBeNull();
      const botones = Array.from(dialogo().querySelectorAll('button')).map((b) => norm(b.textContent));
      expect(botones).toEqual(['Pechar']);
    });

    it('el botón "Pechar" del pie cierra y devuelve el foco', () => {
      montar();
      abrir();
      const pie = dialogo().querySelector<HTMLButtonElement>('.pie button')!;
      expect(norm(pie.textContent)).toBe('Pechar');
      pie.click();
      fixture.detectChanges();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(document.activeElement).toBe(boton());
    });

    it('Escape (evento cancel) cierra, no deja que el navegador lo cierre solo y devuelve el foco', () => {
      montar();
      abrir();
      const evento = new Event('cancel', { cancelable: true });
      dialogo().dispatchEvent(evento);
      fixture.detectChanges();
      expect(evento.defaultPrevented).toBe(true);
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(document.activeElement).toBe(boton());
    });

    it('se puede volver a abrir después de cerrar', () => {
      montar();
      abrir();
      dialogo().querySelector<HTMLButtonElement>('.pie button')!.click();
      fixture.detectChanges();
      abrir();
      expect(dialogo().hasAttribute('open')).toBe(true);
    });
  });

  describe('tabla horizontal (RF9, D10)', () => {
    it('fila de tallas y fila de números, en orden y con los ceros', () => {
      montar();
      abrir();
      const filas = Array.from(el.querySelectorAll('table.tabla-horizontal tr'));
      expect(filas.length).toBe(2);
      expect(Array.from(filas[0].children).map((c) => norm(c.textContent))).toEqual([
        'Talla', 'XS', 'S', 'M', 'L', 'XL', 'XXL', 'Sen talla', 'Total',
      ]);
      expect(Array.from(filas[1].children).map((c) => norm(c.textContent))).toEqual([
        'Participantes', '0', '1', '2', '1', '1', '1', '2', '8',
      ]);
    });

    it('las cabeceras llevan scope', () => {
      montar();
      abrir();
      const filas = el.querySelectorAll('table.tabla-horizontal tr');
      expect(filas[0].querySelector('th[scope="row"]')).not.toBeNull();
      expect(filas[0].querySelectorAll('th[scope="col"]').length).toBe(8);
      expect(filas[1].querySelector('th[scope="row"]')).not.toBeNull();
    });
  });

  describe('tabla vertical (RF9, D10)', () => {
    it('una fila por talla, "Sen talla" y "Total" al final, con los ceros', () => {
      montar();
      abrir();
      const tabla = el.querySelector('table.tabla-vertical')!;
      expect(Array.from(tabla.querySelectorAll('thead th')).map((c) => norm(c.textContent))).toEqual([
        'Talla', 'Participantes',
      ]);
      const filas = Array.from(tabla.querySelectorAll('tbody tr')).map((f) =>
        Array.from(f.children).map((c) => norm(c.textContent)),
      );
      expect(filas).toEqual([
        ['XS', '0'], ['S', '1'], ['M', '2'], ['L', '1'], ['XL', '1'], ['XXL', '1'], ['Sen talla', '2'], ['Total', '8'],
      ]);
    });

    it('la fila Total lleva la clase total', () => {
      montar();
      abrir();
      const ultima = el.querySelector('table.tabla-vertical tbody tr:last-child')!;
      expect(ultima.classList.contains('total')).toBe(true);
    });
  });

  describe('sin línea de plazas (X2)', () => {
    it('la ventana solo tiene título, tabla y "Pechar": ni "Ademais" ni párrafo', () => {
      montar();
      abrir();
      expect(el.querySelector('dialog p')).toBeNull();
      expect(el.querySelector('dialog')!.textContent).not.toContain('Ademais');
      expect(el.querySelector('dialog')!.textContent).not.toMatch(/praza|pendente/i);
    });
  });

  describe('actualización (RF10)', () => {
    it('un resumen nuevo cambia los números sin cerrar la ventana', () => {
      montar();
      abrir();
      fixture.componentRef.setInput('resumen', {
        porTalla: { XS: 0, S: 1, M: 3, L: 1, XL: 1, XXL: 1 },
        senTalla: 1,
        total: 8,
      });
      fixture.detectChanges();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(norm(boton().textContent)).toBe('Camisetas (8)');
      const numeros = Array.from(el.querySelectorAll('table.tabla-horizontal tr')[1].children).map((c) =>
        norm(c.textContent),
      );
      expect(numeros).toEqual(['Participantes', '0', '1', '3', '1', '1', '1', '1', '8']);
    });
  });

  describe('estilos (RF11, T-9)', () => {
    it('el botón mide al menos 44 px y no tiene colores propios (los da "boton")', () => {
      montar();
      // El alto lo da .boton con --alto-tactil (styles.css): jsdom no carga ese archivo, se lee su texto.
      const regla = /(?:^|\})\s*\.boton\s*\{([^}]*)\}/.exec(textoEstilosGlobales())![1];
      expect(regla).toMatch(/min-height:\s*var\(--alto-tactil\)/);
      expect(token('alto-tactil')).toBe('44px');
      // Y el botón no lleva fondo ni radio propios en el componente.
      expect(boton().classList).not.toContain('secundario');
      expect(css()).not.toMatch(/\.sin-salto[^{]*\{[^}]*(background|border-radius)/);
    });

    it('la ventana cabe en la pantalla y se desplaza si no cabe en alto', () => {
      montar();
      // Lo da dialog.dialogo (styles.css); la ventana lleva esa clase.
      expect(dialogo().classList).toContain('dialogo');
      const global = textoEstilosGlobales();
      expect(global).toMatch(/dialog\.dialogo\s*\{[^}]*calc\(100vw - 32px\)/);
      expect(global).toMatch(/dialog\.dialogo\s*\{[^}]*max-height:\s*90vh/);
      expect(global).toMatch(/dialog\.dialogo\s*\{[^}]*overflow:\s*auto/);
    });

    it('a menos de 600 px se oculta la tabla horizontal y se muestra la vertical', () => {
      montar();
      const c = css();
      expect(c).toMatch(/\.tabla-vertical[^{]*\{[^}]*display:\s*none/);
      expect(c).toMatch(/@media \(max-width:\s*599px\)\s*\{[^@]*\.tabla-horizontal[^{]*\{[^}]*display:\s*none/);
      expect(c).toMatch(/@media \(max-width:\s*599px\)\s*\{[^@]*\.tabla-vertical[^{]*\{[^}]*display:\s*table/);
    });

    it('el total va en negrita', () => {
      montar();
      expect(css()).toMatch(/\.total[^{]*\{[^}]*font-weight:\s*(700|bold)/);
    });
  });
});
