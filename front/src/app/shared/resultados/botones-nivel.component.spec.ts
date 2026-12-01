import { ComponentFixture, TestBed } from '@angular/core/testing';
import { detallePrueba } from '../../testing/datos-prueba';
import { BotonesNivelComponent } from './botones-nivel.component';

describe('BotonesNivelComponent (RF37)', () => {
  let fixture: ComponentFixture<BotonesNivelComponent>;
  const puntuaciones = detallePrueba().puntuaciones;
  const bloques = puntuaciones.filter((p) => p.tipoPrueba === 'BLOQUE');
  const vias = puntuaciones.filter((p) => p.tipoPrueba === 'VIA');

  function pintar(
    niveles = bloques,
    marcado: string | null = null,
    desactivado = false,
    intentos = 3,
    modo: 'nivel' | 'intentos' = 'nivel',
    etiquetaGrupo: string | null = null,
  ) {
    fixture = TestBed.createComponent(BotonesNivelComponent);
    fixture.componentRef.setInput('niveles', niveles);
    fixture.componentRef.setInput('numIntentos', intentos);
    fixture.componentRef.setInput('marcado', marcado);
    fixture.componentRef.setInput('desactivado', desactivado);
    fixture.componentRef.setInput('modo', modo);
    fixture.componentRef.setInput('etiquetaGrupo', etiquetaGrupo);
    fixture.detectChanges();
    return Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'));
  }
  const textos = (botones: HTMLButtonElement[]) => botones.map((b) => b.textContent!.trim());
  const grupo = () => (fixture.nativeElement as HTMLElement).querySelector('[role="group"]')!;
  /** Botones por fila: [3, 2] con 5 niveles. */
  const filas = () =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.fila')).map(
      (f) => f.querySelectorAll('button').length,
    );
  /** `n` niveles (el contenido da igual: solo importa su número). */
  const variosNiveles = (n: number) =>
    Array.from({ length: n }, (_, i) => ({ ...bloques[0], etiqueta: `VIA_ZONA_${i + 1}` }));

  it('modo nivel: un boton por nivel con el nombre corto, sin puntos ni aria-label', () => {
    const botones = pintar();
    expect(textos(botones)).toEqual(['1.º', '2.º', '3.º+']);
    expect(botones.every((b) => !b.textContent!.includes('pts') && !b.textContent!.includes('·'))).toBe(true);
    expect(botones.every((b) => !b.hasAttribute('aria-label'))).toBe(true);
    expect(grupo().hasAttribute('aria-label')).toBe(false);
  });

  it('las vias: "Zona k" y "Sen zona", sin puntos', () => {
    expect(textos(pintar(vias))).toEqual(['Zona 1', 'Zona 2', 'Zona 3', 'Sen zona']);
  });

  it('con un intento el nivel unico es "Top"', () => {
    expect(textos(pintar([bloques[0]], null, false, 1))).toEqual(['Top']);
  });

  it('modo intentos: "1", "2", "3+" con aria-label y el grupo con su etiqueta', () => {
    const botones = pintar(bloques, null, false, 3, 'intentos', 'Número de intentos, B1');
    expect(textos(botones)).toEqual(['1', '2', '3+']);
    expect(botones.map((b) => b.getAttribute('aria-label'))).toEqual(['1 intento', '2 intentos', '3 ou máis intentos']);
    expect(grupo().getAttribute('aria-label')).toBe('Número de intentos, B1');
  });

  it('reparte en filas de hasta 3: 1 a 6 niveles', () => {
    const esperado: Record<number, number[]> = { 1: [1], 2: [2], 3: [3], 4: [2, 2], 5: [3, 2], 6: [3, 3] };
    for (const n of [1, 2, 3, 4, 5, 6]) {
      pintar(variosNiveles(n));
      expect(filas()).toEqual(esperado[n]);
    }
  });

  it('el nivel marcado lleva aria-pressed="true" y los demas "false"', () => {
    const botones = pintar(bloques, 'BLOQUE_INTENTO_2');
    expect(botones.map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true', 'false']);
  });

  it('sin marcado, ninguno esta pulsado', () => {
    expect(pintar().every((b) => b.getAttribute('aria-pressed') === 'false')).toBe(true);
  });

  it('al pulsar emite la etiqueta del nivel', () => {
    const botones = pintar();
    const emitidas: string[] = [];
    fixture.componentInstance.elegido.subscribe((e) => emitidas.push(e));
    botones[2].click();
    botones[0].click();
    expect(emitidas).toEqual(['BLOQUE_INTENTO_3', 'BLOQUE_INTENTO_1']);
  });

  it('desactivado: los botones no se pueden pulsar', () => {
    expect(pintar(bloques, null, true).every((b) => b.disabled)).toBe(true);
  });
});
