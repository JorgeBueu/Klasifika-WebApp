import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GL } from '../../../core/i18n/gl';
import { CasillaFinalizarComponent } from './casilla-finalizar.component';

describe('CasillaFinalizarComponent', () => {
  let fixture: ComponentFixture<CasillaFinalizarComponent>;
  let el: HTMLElement;
  let emitidos: boolean[];

  function crear(marcada: boolean) {
    fixture = TestBed.createComponent(CasillaFinalizarComponent);
    fixture.componentRef.setInput('marcada', marcada);
    emitidos = [];
    fixture.componentInstance.cambiada.subscribe((v) => emitidos.push(v));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const casilla = () => el.querySelector<HTMLInputElement>('input[type="checkbox"]')!;
  const linea = () => el.querySelector('p')!;

  it('la casilla refleja el valor recibido y lleva su texto', () => {
    crear(true);
    expect(casilla().checked).toBe(true);
    expect(el.querySelector('label')!.textContent).toContain(GL['finalizar.ocultar']);
    fixture.componentRef.setInput('marcada', false);
    fixture.detectChanges();
    expect(casilla().checked).toBe(false);
  });

  it('marcada: la línea gris dice que se podrá publicar después', () => {
    crear(true);
    expect(linea().textContent!.trim()).toBe('Poderás publicala despois desde «Público».');
  });

  it('sin marcar: la línea gris dice que quedará publicada y no se podrá ocultar', () => {
    crear(false);
    expect(linea().textContent!.trim()).toBe(GL['finalizar.ocultar.non']);
  });

  it('la línea describe la casilla para los lectores de pantalla', () => {
    crear(false);
    expect(casilla().getAttribute('aria-describedby')).toBe(linea().id);
  });

  it('al cambiarla emite el valor nuevo', () => {
    crear(false);
    casilla().checked = true;
    casilla().dispatchEvent(new Event('change'));
    expect(emitidos).toEqual([true]);
  });
});
