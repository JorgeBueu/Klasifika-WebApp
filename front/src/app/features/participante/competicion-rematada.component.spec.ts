import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CompeticionRematadaComponent } from './competicion-rematada.component';

describe('CompeticionRematadaComponent (RF9)', () => {
  let fixture: ComponentFixture<CompeticionRematadaComponent>;
  let el: HTMLElement;

  beforeEach(() => {
    fixture = TestBed.createComponent(CompeticionRematadaComponent);
    fixture.detectChanges();
    el = fixture.nativeElement;
  });

  it('muestra la marca "Finalizada" antes del texto nuevo', () => {
    const marca = el.querySelector('.estado-competicion')!;
    const texto = el.querySelector('.texto')!;
    expect(marca.textContent!.trim()).toBe('Finalizada');
    expect(texto.textContent!.trim()).toBe(
      'A competición rematou. Xa non se poden rexistrar resultados nin entrar con este código. Grazas por participar!',
    );
    expect(marca.compareDocumentPosition(texto) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('no usa el aviso de la pantalla del codigo ni tiene botones', () => {
    expect(el.textContent).not.toContain('xa non se pode entrar');
    expect(el.querySelector('button, a')).toBeNull();
  });
});
