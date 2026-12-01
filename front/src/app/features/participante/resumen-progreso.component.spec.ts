import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ResumenProgresoComponent } from './resumen-progreso.component';

describe('ResumenProgresoComponent', () => {
  let fixture: ComponentFixture<ResumenProgresoComponent>;
  let el: HTMLElement;

  beforeEach(() => {
    fixture = TestBed.createComponent(ResumenProgresoComponent);
    el = fixture.nativeElement;
    fixture.componentRef.setInput('titulo', 'Progresión en bloques');
    fixture.componentRef.setInput('texto', '2 de 10 bloques feitos');
    fixture.componentRef.setInput('puntos', 18);
    fixture.componentRef.setInput('feitas', 2);
    fixture.componentRef.setInput('total', 10);
    fixture.detectChanges();
  });

  it('pinta el título, el texto y los puntos sin signo en la etiqueta total', () => {
    expect(el.querySelector('h2')!.textContent).toBe('Progresión en bloques');
    expect(el.querySelector('.feitas')!.textContent).toBe('2 de 10 bloques feitos');
    expect(el.querySelector('.etiqueta.total')!.textContent!.trim()).toBe('18 pts');
  });

  it('la barra es un progressbar con valores y texto accesible', () => {
    const barra = el.querySelector('[role="progressbar"]')!;
    expect(barra.getAttribute('aria-valuemin')).toBe('0');
    expect(barra.getAttribute('aria-valuemax')).toBe('10');
    expect(barra.getAttribute('aria-valuenow')).toBe('2');
    expect(barra.getAttribute('aria-valuetext')).toBe('2 de 10 bloques feitos');
  });

  it('el relleno ocupa el porcentaje hecho (y 0 con total 0)', () => {
    const relleno = () => el.querySelector<HTMLElement>('.relleno')!;
    expect(relleno().style.width).toBe('20%');
    fixture.componentRef.setInput('feitas', 0);
    fixture.componentRef.setInput('total', 0);
    fixture.detectChanges();
    expect(relleno().style.width).toBe('0%');
  });
});
