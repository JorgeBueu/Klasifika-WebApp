import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FilaParticipante } from '../../core/api/modelos';
import { ListaClasificacionMovilComponent } from './lista-clasificacion-movil.component';

const FILAS: FilaParticipante[] = [
  { equipoId: 100, nombre: 'Rocainómanas', posicion: 1, empate: true, puntos: 23 },
  { equipoId: 101, nombre: 'As Xabarinas', posicion: 1, empate: true, puntos: 23 },
  { equipoId: 102, nombre: 'Os do Morrazo', posicion: 3, empate: false, puntos: 0 },
];

@Component({
  imports: [ListaClasificacionMovilComponent],
  template: `<app-lista-clasificacion-movil [filas]="filas()" [propioId]="propioId()" [individual]="individual()" />`,
})
class AnfitrionComponent {
  readonly filas = signal<FilaParticipante[]>(FILAS);
  readonly propioId = signal<number | null>(100);
  readonly individual = signal(false);
}

describe('ListaClasificacionMovilComponent (spec 011, P15; RF7 y RF8 de la 010, RF10)', () => {
  let fixture: ComponentFixture<AnfitrionComponent>;
  let el: HTMLElement;
  const filas = () => Array.from(el.querySelectorAll<HTMLElement>('li.fila'));

  beforeEach(() => {
    fixture = TestBed.createComponent(AnfitrionComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
  });

  it('una fila por equipo con posicion ("1.º", igual si empata) y puntos, sin la palabra "Empate"', () => {
    expect(filas().length).toBe(3);
    expect(filas()[0].textContent).toContain('1.º');
    expect(filas()[0].textContent).toContain('23 pts');
    expect(filas()[0].textContent).not.toContain('Empate');
    expect(filas()[2].textContent).toContain('3.º');
    expect(filas()[2].textContent).not.toContain('=');
    expect(filas()[2].textContent).toContain('0 pts');
  });

  it('la posicion empatada lleva aria-label "1.º, empate"; la no empatada, ninguno', () => {
    const pos = (i: number) => filas()[i].querySelector('.posicion')!;
    expect(pos(0).textContent!.trim()).toBe('1.º');
    expect(pos(0).getAttribute('aria-label')).toBe('1.º, empate');
    expect(pos(1).textContent!.trim()).toBe('1.º');
    expect(pos(1).getAttribute('aria-label')).toBe('1.º, empate');
    expect(pos(2).textContent!.trim()).toBe('3.º');
    expect(pos(2).hasAttribute('aria-label')).toBe(false);
  });

  it('el orden de la fila es posicion, nombre, ("Vós") y puntos, sin elemento de empate', () => {
    const clases = Array.from(filas()[0].children).map((c) => c.className.split(' ')[0]);
    expect(clases).toEqual(['posicion', 'nombre', 'suave', 'etiqueta']);
    const otros = Array.from(filas()[1].children).map((c) => c.textContent!.trim());
    expect(otros).toEqual(['1.º', 'As Xabarinas', '23 pts']);
  });

  it('la fila propia lleva fila-propia, "Vós" y nombre accesible; las demas, nada', () => {
    expect(filas()[0].classList.contains('fila-propia')).toBe(true);
    expect(filas()[0].textContent).toContain('Vós');
    expect(filas()[0].getAttribute('aria-label')).toBe('Rocainómanas, Vós');
    expect(filas()[1].classList.contains('fila-propia')).toBe(false);
    expect(filas()[1].getAttribute('aria-label')).toBeNull();
  });

  it('en individual la propia lleva "Ti"', () => {
    fixture.componentInstance.individual.set(true);
    fixture.detectChanges();
    expect(filas()[0].textContent).toContain('Ti');
    expect(filas()[0].textContent).not.toContain('Vós');
  });

  it('sin propioId (pagina publica) no hay fila resaltada ni "Vós" ni "Ti" (RF10, D3)', () => {
    fixture.componentInstance.propioId.set(null);
    fixture.detectChanges();
    expect(el.querySelector('.fila-propia')).toBeNull();
    expect(el.textContent).not.toContain('Vós');
    expect(el.textContent).not.toMatch(/\bTi\b/);
    expect(el.querySelector('li[aria-label]')).toBeNull();
  });

  it('ninguna fila es pulsable', () => {
    expect(el.querySelectorAll('li.fila button, li.fila a, li.fila [tabindex]').length).toBe(0);
  });

  it('sin filas, el texto de vacia (parejas e individual)', () => {
    fixture.componentInstance.filas.set([]);
    fixture.detectChanges();
    expect(el.textContent).toContain('Aínda non hai ningún equipo nesta categoría.');
    fixture.componentInstance.individual.set(true);
    fixture.detectChanges();
    expect(el.textContent).toContain('Aínda non hai ninguén nesta categoría.');
    expect(el.querySelector('li')).toBeNull();
  });

  it('una relectura conserva el elemento de la fila que sigue (track por id: sin repintar, D43)', () => {
    const antes = filas()[1];
    fixture.componentInstance.filas.set([{ ...FILAS[1], puntos: 30, empate: false }, FILAS[0], FILAS[2]]);
    fixture.detectChanges();
    expect(filas()[0]).toBe(antes);
    expect(filas()[0].textContent).toContain('30 pts');
  });
});
