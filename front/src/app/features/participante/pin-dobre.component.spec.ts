import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GL } from '../../core/i18n/gl';
import { PinDobreComponent } from './pin-dobre.component';

describe('PinDobreComponent (RF10)', () => {
  let fixture: ComponentFixture<PinDobreComponent>;
  let el: HTMLElement;
  let emitidos: string[];

  const campo = (clase: string) => el.querySelector<HTMLInputElement>(`input.${clase}`)!;
  const escribir = (input: HTMLInputElement, valor: string) => {
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  };

  beforeEach(() => {
    fixture = TestBed.createComponent(PinDobreComponent);
    el = fixture.nativeElement;
    emitidos = [];
    fixture.componentInstance.pinConfirmado.subscribe((p) => emitidos.push(p));
    fixture.detectChanges();
  });

  it('pinta dos campos de PIN con teclado numerico y sin autocompletar (RF26, RF27)', () => {
    for (const clase of ['pin-a', 'pin-b']) {
      const c = campo(clase);
      expect(c.type).toBe('password');
      expect(c.getAttribute('inputmode')).toBe('numeric');
      expect(c.maxLength).toBe(4);
      expect(c.getAttribute('autocomplete')).toBe('off');
    }
  });

  it('si los dos PIN no coinciden, muestra el mensaje y no emite nada', () => {
    escribir(campo('pin-a'), '4827');
    escribir(campo('pin-b'), '4828');
    fixture.componentInstance.enviar();
    fixture.detectChanges();
    expect(emitidos).toEqual([]);
    expect(el.textContent).toContain(GL['pin.non_coinciden']);
  });

  it('si coinciden, emite el PIN y no muestra el mensaje', () => {
    escribir(campo('pin-a'), '4827');
    escribir(campo('pin-b'), '4827');
    fixture.componentInstance.enviar();
    fixture.detectChanges();
    expect(emitidos).toEqual(['4827']);
    expect(el.textContent).not.toContain(GL['pin.non_coinciden']);
  });

  it('el mensaje de no coinciden desaparece al volver a escribir', () => {
    escribir(campo('pin-a'), '1111');
    fixture.componentInstance.enviar();
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['pin.non_coinciden']);
    escribir(campo('pin-b'), '1111');
    fixture.detectChanges();
    expect(el.textContent).not.toContain(GL['pin.non_coinciden']);
  });
});
