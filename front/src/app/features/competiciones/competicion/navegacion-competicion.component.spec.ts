import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { Apartado } from './apartados';
import { px, textoEstilosGlobales, token } from '../../../testing/estilos';
import { NavegacionCompeticionComponent } from './navegacion-competicion.component';

describe('NavegacionCompeticionComponent', () => {
  let fixture: ComponentFixture<NavegacionCompeticionComponent>;
  let el: HTMLElement;
  let elegidos: Apartado[];

  function montar(estado: EstadoCompeticion, activo: Apartado, individual = false) {
    fixture = TestBed.createComponent(NavegacionCompeticionComponent);
    fixture.componentRef.setInput('estado', estado);
    fixture.componentRef.setInput('activo', activo);
    fixture.componentRef.setInput('individual', individual);
    elegidos = [];
    fixture.componentInstance.elegido.subscribe((a) => elegidos.push(a));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }
  const textos = () => Array.from(el.querySelectorAll('nav button')).map((b) => b.textContent!.trim());

  describe('en BORRADOR (pestanas solo visuales, V-1)', () => {
    const items = () => Array.from(el.querySelectorAll<HTMLElement>('ol.pestanas.pasos > li'));

    it('es una ol con dos li sin numeros y sin ningun button', () => {
      montar('BORRADOR', 'paso-1');
      expect(el.querySelector('button')).toBeNull();
      expect(el.querySelector('nav')).toBeNull();
      expect(items().map((p) => p.textContent!.trim())).toEqual([
        GL['apartado.datos_basicos'],
        GL['apartado.vias_monitores'],
      ]);
      expect(el.querySelector('ol')!.getAttribute('aria-label')).toBe(GL['competicion.pasos']);
    });

    it('en paso-1 la primera es la actual (step) y la segunda inactiva', () => {
      montar('BORRADOR', 'paso-1');
      const [a, b] = items();
      expect(a.getAttribute('aria-current')).toBe('step');
      expect(a.classList.contains('actual')).toBe(true);
      expect(a.classList.contains('inactiva')).toBe(false);
      expect(b.getAttribute('aria-current')).toBeNull();
      expect(b.classList.contains('inactiva')).toBe(true);
      expect(getComputedStyle(b).cursor).toBe('default');
    });

    it('en paso-2 la segunda es la actual y la primera inactiva', () => {
      montar('BORRADOR', 'paso-2');
      const [a, b] = items();
      expect(b.getAttribute('aria-current')).toBe('step');
      expect(b.classList.contains('actual')).toBe(true);
      expect(a.classList.contains('inactiva')).toBe(true);
      expect(a.getAttribute('aria-current')).toBeNull();
      expect(el.querySelectorAll('[aria-current="step"]').length).toBe(1);
      expect(getComputedStyle(a).cursor).toBe('default');
    });

    it('pulsarlas no emite elegido', () => {
      montar('BORRADOR', 'paso-1');
      for (const li of items()) li.click();
      expect(elegidos).toEqual([]);
    });

    it('miden al menos 44 px de alto', () => {
      montar('BORRADOR', 'paso-1');
      for (const li of items()) expect(px(li, 'min-height')).toBeGreaterThanOrEqual(44);
    });
  });

  it('en INSCRIPCION_ABIERTA hay tres pestanas en orden', () => {
    montar('INSCRIPCION_ABIERTA', 'parellas');
    expect(textos()).toEqual([GL['apartado.datos_basicos'], GL['apartado.vias_monitores'], 'Parellas', 'Público']);
  });

  it('en EN_CURSO y en FINALIZADA hay cinco pestanas, "Público" la ultima (RF6 de la 009, RF35)', () => {
    montar('EN_CURSO', 'resultados');
    expect(textos()).toEqual([GL['apartado.datos_basicos'], GL['apartado.vias_monitores'], 'Parellas', 'Resultados', 'Público']);
    montar('FINALIZADA', 'resultados');
    expect(textos()).toEqual([GL['apartado.datos_basicos'], GL['apartado.vias_monitores'], 'Parellas', 'Resultados', 'Público']);
  });

  it('la pestana "Público" se marca como activa y emite "publico"', () => {
    montar('INSCRIPCION_ABIERTA', 'publico');
    const actual = el.querySelector('[aria-current="page"]')!;
    expect(actual.textContent!.trim()).toBe(GL['apartado.publico']);
    (el.querySelector('nav button:last-child') as HTMLButtonElement).click();
    expect(elegidos).toEqual(['publico']);
  });

  it('en individual la tercera pestana es "Participantes"', () => {
    montar('EN_CURSO', 'participantes', true);
    expect(textos()).toEqual([
      GL['apartado.datos_basicos'],
      GL['apartado.vias_monitores'],
      'Participantes',
      'Resultados',
      'Público',
    ]);
  });

  it('la pestana activa lleva aria-current="page" y solo ella', () => {
    montar('EN_CURSO', 'vias-monitores');
    const actuales = el.querySelectorAll('[aria-current="page"]');
    expect(actuales.length).toBe(1);
    expect(actuales[0].textContent!.trim()).toBe(GL['apartado.vias_monitores']);
  });

  it('el clic en una pestana emite su apartado', () => {
    montar('EN_CURSO', 'resultados');
    const botones = Array.from(el.querySelectorAll<HTMLButtonElement>('nav button'));
    botones[0].click();
    botones[2].click();
    expect(elegidos).toEqual(['datos-basicos', 'parellas']);
  });

  it('el nav tiene nombre accesible', () => {
    montar('INSCRIPCION_ABIERTA', 'parellas');
    expect(el.querySelector('nav')!.getAttribute('aria-label')).toBe(GL['competicion.apartados']);
  });

  it('las pestanas van en una sola fila con desplazamiento horizontal (D6, RF17)', () => {
    montar('EN_CURSO', 'resultados');
    const nav = el.querySelector('nav')!;
    const e = getComputedStyle(nav);
    expect(e.overflowX).toBe('auto');
    expect(e.flexWrap).not.toBe('wrap');
    for (const b of Array.from(nav.querySelectorAll('button'))) {
      expect(getComputedStyle(b).whiteSpace).toBe('nowrap');
      expect(getComputedStyle(b).flexShrink).toBe('0');
    }
  });

  it('cada pestana mide al menos 44 px de alto (RF17)', () => {
    montar('EN_CURSO', 'resultados');
    for (const b of Array.from(el.querySelectorAll('nav button'))) {
      expect(px(b, 'min-height')).toBeGreaterThanOrEqual(44);
    }
  });

  it('lleva la pestana activa a la vista con scrollIntoView, al montar y al cambiar', () => {
    const llamadas: string[] = [];
    const original = HTMLElement.prototype.scrollIntoView;
    HTMLElement.prototype.scrollIntoView = function (this: HTMLElement) {
      llamadas.push(this.textContent!.trim());
    };
    try {
      montar('EN_CURSO', 'resultados');
      fixture.detectChanges();
      expect(llamadas.at(-1)).toBe('Resultados');
      fixture.componentRef.setInput('activo', 'vias-monitores');
      fixture.detectChanges();
      expect(llamadas.at(-1)).toBe(GL['apartado.vias_monitores']);
    } finally {
      HTMLElement.prototype.scrollIntoView = original;
    }
  });
});
