import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GL } from '../../core/i18n/gl';
import { XaEstouComponent } from './xa-estou.component';

describe('XaEstouComponent', () => {
  let fixture: ComponentFixture<XaEstouComponent>;
  let el: HTMLElement;

  function abrir(individual?: boolean) {
    fixture = TestBed.createComponent(XaEstouComponent);
    fixture.componentRef.setInput('integrantes', [{ id: 1000, nombre: 'Lucía' }]);
    if (individual !== undefined) {
      fixture.componentRef.setInput('individual', individual);
    }
    el = fixture.nativeElement;
    fixture.detectChanges();
  }

  it('con individual no hay lista de nombres y emite el id de la unica persona con el PIN', () => {
    abrir(true);
    expect(el.querySelector('input[type=radio]')).toBeNull();
    expect(el.querySelector('h2')!.textContent).toContain(GL['entrada.individual.pin_titulo']);
    const enviados: { participanteId: number; pin: string }[] = [];
    fixture.componentInstance.enviar.subscribe((d) => enviados.push(d));
    const pin = el.querySelector<HTMLInputElement>('#pin')!;
    pin.value = '4827';
    pin.dispatchEvent(new Event('input'));
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect(enviados).toEqual([{ participanteId: 1000, pin: '4827' }]);
  });

  it('sin individual, la lista de nombres de siempre', () => {
    abrir();
    expect(el.querySelectorAll('input[type=radio]').length).toBe(1);
    expect(el.querySelector('h2')!.textContent).toContain(GL['entrada.quen_es']);
  });
});
