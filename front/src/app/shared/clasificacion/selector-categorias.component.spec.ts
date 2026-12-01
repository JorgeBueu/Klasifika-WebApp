import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SelectorCategoriasComponent } from './selector-categorias.component';

@Component({
  imports: [SelectorCategoriasComponent],
  template: `<app-selector-categorias [categorias]="categorias()" [elegida]="elegida()" (elegir)="elegidas.push($event)" />`,
})
class AnfitrionComponent {
  readonly categorias = signal([
    { categoriaId: 1, nombre: 'Mixta' },
    { categoriaId: 2, nombre: 'Feminina' },
  ]);
  readonly elegida = signal<number | null>(1);
  readonly elegidas: number[] = [];
}

describe('SelectorCategoriasComponent (spec 011, P15; RF6 de la 010, RF10)', () => {
  let fixture: ComponentFixture<AnfitrionComponent>;
  let el: HTMLElement;
  const botones = () => Array.from(el.querySelectorAll<HTMLButtonElement>('[role="group"] button'));

  beforeEach(() => {
    fixture = TestBed.createComponent(AnfitrionComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
  });

  it('un boton por categoria, con aria-pressed en la elegida y grupo con nombre accesible', () => {
    expect(botones().map((b) => b.textContent!.trim())).toEqual(['Mixta', 'Feminina']);
    expect(botones().map((b) => b.getAttribute('aria-pressed'))).toEqual(['true', 'false']);
    expect(el.querySelector('[role="group"]')!.getAttribute('aria-label')).toBe('Categorías');
  });

  it('pulsar una categoria emite su id', () => {
    botones()[1].click();
    expect(fixture.componentInstance.elegidas).toEqual([2]);
  });

  it('refleja la elegida que le pasa el padre', () => {
    fixture.componentInstance.elegida.set(2);
    fixture.detectChanges();
    expect(botones().map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true']);
  });

  it('con una sola categoria no se pinta nada', () => {
    fixture.componentInstance.categorias.set([{ categoriaId: 1, nombre: 'Mixta' }]);
    fixture.detectChanges();
    expect(el.querySelector('[role="group"]')).toBeNull();
  });
});
