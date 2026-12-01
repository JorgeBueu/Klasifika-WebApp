import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { Apartado } from './apartados';
import { px, textoEstilosGlobales, token } from '../../../testing/estilos';
import { AccionesFinalComponent } from './acciones-final.component';

/** El alto mínimo táctil de .boton está en styles.css (jsdom no lo carga): se lee de su texto y se resuelve el token. */
function reglaBoton(): string {
  return /^\.boton\s*\{[^}]*\}/m.exec(textoEstilosGlobales())![0];
}

function altoMinimoDeBoton(): number {
  expect(reglaBoton()).toMatch(/min-height:\s*var\(--alto-tactil\)/);
  return parseInt(token('alto-tactil'), 10);
}

describe('AccionesFinalComponent', () => {
  let fixture: ComponentFixture<AccionesFinalComponent>;
  let el: HTMLElement;

  function montar(estado: EstadoCompeticion, apartado: Apartado, extra: { enviando?: boolean } = {}) {
    fixture = TestBed.createComponent(AccionesFinalComponent);
    fixture.componentRef.setInput('estado', estado);
    fixture.componentRef.setInput('apartado', apartado);
    for (const [clave, valor] of Object.entries(extra)) {
      fixture.componentRef.setInput(clave, valor);
    }
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const botones = () => Array.from(el.querySelectorAll('button'));
  const textos = () => botones().map((b) => b.textContent!.trim());
  const boton = (texto: string) => botones().find((b) => b.textContent?.trim() === texto)!;

  // Tabla de V-3: izquierda -> derecha.
  const tabla: [EstadoCompeticion, Apartado, string[]][] = [
    ['BORRADOR', 'paso-1', [GL['competicion.gardar_borrador'], GL['competicion.seguinte']]],
    ['BORRADOR', 'paso-2', [GL['competicion.anterior']]],
    ['INSCRIPCION_ABIERTA', 'datos-basicos', [GL['competicion.gardar']]],
    ['INSCRIPCION_ABIERTA', 'vias-monitores', []],
    ['INSCRIPCION_ABIERTA', 'parellas', []],
    ['EN_CURSO', 'datos-basicos', []],
    ['EN_CURSO', 'vias-monitores', []],
    ['EN_CURSO', 'parellas', []],
    ['EN_CURSO', 'resultados', []],
    ['FINALIZADA', 'datos-basicos', []],
    ['FINALIZADA', 'vias-monitores', []],
    ['FINALIZADA', 'parellas', []],
  ];
  for (const [estado, apartado, esperados] of tabla) {
    it(`${estado} en ${apartado}: ${esperados.length ? esperados.join(' | ') : 'nada'}`, () => {
      montar(estado, apartado);
      expect(textos()).toEqual(esperados);
    });
  }

  it('en el paso 1 "Seguinte" (principal) va a la derecha de "Gardar borrador"', () => {
    montar('BORRADOR', 'paso-1');
    expect(el.querySelector('.izquierda')!.textContent).toContain(GL['competicion.gardar_borrador']);
    expect(el.querySelector('.derecha')!.textContent).toContain(GL['competicion.seguinte']);
  });

  it('"Gardar" de "Datos básicos" va a la derecha', () => {
    montar('INSCRIPCION_ABIERTA', 'datos-basicos');
    expect(el.querySelector('.derecha')!.textContent).toContain(GL['competicion.gardar']);
  });

  it('con enviando todos los botones estan desactivados', () => {
    for (const [estado, apartado] of [
      ['BORRADOR', 'paso-1'],
      ['BORRADOR', 'paso-2'],
      ['INSCRIPCION_ABIERTA', 'datos-basicos'],
    ] as [EstadoCompeticion, Apartado][]) {
      montar(estado, apartado, { enviando: true });
      expect(botones().length).toBeGreaterThan(0);
      expect(botones().every((b) => b.disabled)).toBe(true);
    }
  });

  it('cada boton emite su evento', () => {
    const emitidos: string[] = [];
    const pulsar = (estado: EstadoCompeticion, apartado: Apartado, texto: string) => {
      montar(estado, apartado);
      const c = fixture.componentInstance;
      c.gardarBorrador.subscribe(() => emitidos.push('gardarBorrador'));
      c.seguinte.subscribe(() => emitidos.push('seguinte'));
      c.anterior.subscribe(() => emitidos.push('anterior'));
      c.gardar.subscribe(() => emitidos.push('gardar'));
      boton(texto).click();
    };
    pulsar('BORRADOR', 'paso-1', GL['competicion.gardar_borrador']);
    pulsar('BORRADOR', 'paso-1', GL['competicion.seguinte']);
    pulsar('BORRADOR', 'paso-2', GL['competicion.anterior']);
    pulsar('INSCRIPCION_ABIERTA', 'datos-basicos', GL['competicion.gardar']);
    expect(emitidos).toEqual(['gardarBorrador', 'seguinte', 'anterior', 'gardar']);
  });

  it('es un bloque normal (ni sticky ni fixed) y sus botones miden al menos 44 px', () => {
    montar('BORRADOR', 'paso-1');
    const posicion = getComputedStyle(el).position;
    expect(posicion).not.toBe('sticky');
    expect(posicion).not.toBe('fixed');
    for (const b of botones()) {
      // El botón es la pieza común .boton, cuya regla no fija un alto en px (solo min-height con el token de 44 px).
      expect(b.classList.contains('boton')).toBe(true);
      expect(reglaBoton()).not.toMatch(/(?<![-\w])height:\s*\d+px/);
      expect(altoMinimoDeBoton()).toBeGreaterThanOrEqual(44);
      // px() resuelve var() con los tokens: si el CSS del componente fija un min-height o un height, no puede bajar de 44 px (NaN = sin fijar).
      const minLocal = px(b, 'min-height');
      const altoLocal = px(b, 'height');
      expect(Number.isNaN(minLocal) || minLocal >= 44).toBe(true);
      expect(Number.isNaN(altoLocal) || altoLocal >= 44).toBe(true);
    }
  });
});
