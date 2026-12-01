import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { Apartado } from './apartados';
import { px, textoEstilosGlobales, token } from '../../../testing/estilos';
import { BotonEstadoComponent } from './boton-estado.component';

/** El alto mínimo táctil de .boton está en styles.css (jsdom no lo carga): se lee de su texto y se resuelve el token. */
function reglaBoton(): string {
  return /^\.boton\s*\{[^}]*\}/m.exec(textoEstilosGlobales())![0];
}

function altoMinimoDeBoton(): number {
  expect(reglaBoton()).toMatch(/min-height:\s*var\(--alto-tactil\)/);
  return parseInt(token('alto-tactil'), 10);
}

describe('BotonEstadoComponent', () => {
  let fixture: ComponentFixture<BotonEstadoComponent>;
  let el: HTMLElement;

  function montar(
    estado: EstadoCompeticion,
    apartado: Apartado,
    extra: { enviando?: boolean; sinCategorias?: boolean } = {},
  ) {
    fixture = TestBed.createComponent(BotonEstadoComponent);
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

  // Tabla de V-2: un solo boton (o ninguno).
  const tabla: [EstadoCompeticion, Apartado, string[]][] = [
    ['BORRADOR', 'paso-1', []],
    ['BORRADOR', 'paso-2', [GL['competicion.abrir_inscricions']]],
    ['INSCRIPCION_ABIERTA', 'datos-basicos', [GL['competicion.empezar']]],
    ['INSCRIPCION_ABIERTA', 'vias-monitores', [GL['competicion.empezar']]],
    ['INSCRIPCION_ABIERTA', 'parellas', [GL['competicion.empezar']]],
    ['EN_CURSO', 'datos-basicos', [GL['competicion.finalizar']]],
    ['EN_CURSO', 'vias-monitores', [GL['competicion.finalizar']]],
    ['EN_CURSO', 'parellas', [GL['competicion.finalizar']]],
    ['EN_CURSO', 'resultados', [GL['competicion.finalizar']]],
    ['FINALIZADA', 'datos-basicos', []],
    ['FINALIZADA', 'vias-monitores', []],
    ['FINALIZADA', 'parellas', []],
  ];
  for (const [estado, apartado, esperados] of tabla) {
    it(`${estado} en ${apartado}: ${esperados.length ? esperados[0] : 'nada'}`, () => {
      montar(estado, apartado);
      expect(textos()).toEqual(esperados);
    });
  }

  it('"Abrir inscricións" esta desactivado con sinCategorias, con el aviso debajo y la clase con-aviso', () => {
    montar('BORRADOR', 'paso-2', { sinCategorias: true });
    expect(botones()[0].disabled).toBe(true);
    const aviso = el.querySelector('.aviso-atencion')!;
    expect(aviso.textContent).toContain(GL['config.categorias.aviso']);
    // el aviso va debajo del boton
    expect(botones()[0].compareDocumentPosition(aviso) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(el.classList.contains('con-aviso')).toBe(true);
  });

  it('con categorias no hay aviso, ni clase con-aviso, y "Abrir inscricións" esta activo', () => {
    montar('BORRADOR', 'paso-2');
    expect(botones()[0].disabled).toBe(false);
    expect(el.querySelector('.aviso-atencion')).toBeNull();
    expect(el.classList.contains('con-aviso')).toBe(false);
  });

  it('en movil estrecho (max-width 480px) el boton ocupa el 100% del host (RF17)', () => {
    montar('BORRADOR', 'paso-2');
    const css = Array.from(document.querySelectorAll('style'))
      .map((s) => s.textContent ?? '')
      .join(' ');
    const bloque = css.match(/@media\s*\(max-width:\s*480px\)\s*\{[^]*?\.boton[^{]*\{[^}]*\}/);
    expect(bloque).not.toBeNull();
    expect(bloque![0]).toMatch(/width:\s*100%/);
  });

  it('sinCategorias no pinta el aviso fuera del paso 2', () => {
    montar('INSCRIPCION_ABIERTA', 'parellas', { sinCategorias: true });
    expect(el.querySelector('.aviso-atencion')).toBeNull();
    expect(el.classList.contains('con-aviso')).toBe(false);
    expect(botones()[0].disabled).toBe(false);
  });

  it('con enviando todos los botones estan desactivados', () => {
    for (const [estado, apartado] of [
      ['BORRADOR', 'paso-2'],
      ['INSCRIPCION_ABIERTA', 'parellas'],
      ['EN_CURSO', 'resultados'],
    ] as [EstadoCompeticion, Apartado][]) {
      montar(estado, apartado, { enviando: true });
      expect(botones().length).toBeGreaterThan(0);
      expect(botones().every((b) => b.disabled)).toBe(true);
    }
  });

  it('cada boton emite su evento', () => {
    const emitidos: string[] = [];
    const pulsar = (estado: EstadoCompeticion, apartado: Apartado) => {
      montar(estado, apartado);
      const c = fixture.componentInstance;
      c.abrirInscricions.subscribe(() => emitidos.push('abrirInscricions'));
      c.empezar.subscribe(() => emitidos.push('empezar'));
      c.finalizar.subscribe(() => emitidos.push('finalizar'));
      botones()[0].click();
    };
    pulsar('BORRADOR', 'paso-2');
    pulsar('INSCRIPCION_ABIERTA', 'parellas');
    pulsar('EN_CURSO', 'resultados');
    expect(emitidos).toEqual(['abrirInscricions', 'empezar', 'finalizar']);
  });

  it('el boton mide al menos 44 px sin altura fija', () => {
    montar('INSCRIPCION_ABIERTA', 'parellas');
    const b = botones()[0];
    // El botón es la pieza común .boton, cuya regla no fija un alto en px (solo min-height con el token de 44 px).
    expect(b.classList.contains('boton')).toBe(true);
    expect(reglaBoton()).not.toMatch(/(?<![-\w])height:\s*\d+px/);
    expect(altoMinimoDeBoton()).toBeGreaterThanOrEqual(44);
    // px() resuelve var() con los tokens: si el CSS del componente fija un min-height o un height, no puede bajar de 44 px (NaN = sin fijar).
    const minLocal = px(b, 'min-height');
    const altoLocal = px(b, 'height');
    expect(Number.isNaN(minLocal) || minLocal >= 44).toBe(true);
    expect(Number.isNaN(altoLocal) || altoLocal >= 44).toBe(true);
  });
});
