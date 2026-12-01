import type { Mock } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CompeticionResumen } from '../../core/api/modelos';
import { GL } from '../../core/i18n/gl';
import { resumenPrueba } from '../../testing/datos-prueba';
import { parchearDialog } from '../../testing/polyfill-dialog';
import { DialogoEliminarCompeticionComponent } from './dialogo-eliminar-competicion.component';

describe('DialogoEliminarCompeticionComponent', () => {
  let fixture: ComponentFixture<DialogoEliminarCompeticionComponent>;
  let el: HTMLElement;
  let confirmado: Mock<() => void>;
  let cancelado: Mock<() => void>;

  const dialogo = () => el.querySelector('dialog')!;
  const campo = () => el.querySelector<HTMLInputElement>('input[type="text"]')!;
  const confirmar = () =>
    Array.from(el.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === GL['eliminar.confirmar'],
    )!;
  const cancelar = () =>
    Array.from(el.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === GL['comun.cancelar'],
    )!;

  function abrir(c: CompeticionResumen | null = resumenPrueba()) {
    fixture.componentRef.setInput('competicion', c);
    fixture.detectChanges();
    fixture.detectChanges();
  }
  function escribir(valor: string) {
    campo().value = valor;
    campo().dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    parchearDialog();
    fixture = TestBed.createComponent(DialogoEliminarCompeticionComponent);
    el = fixture.nativeElement;
    confirmado = vi.fn<() => void>();
    cancelado = vi.fn<() => void>();
    fixture.componentInstance.confirmado.subscribe(confirmado);
    fixture.componentInstance.cancelado.subscribe(cancelado);
  });

  it('esta cerrado sin competicion y abierto con ella', () => {
    abrir(null);
    expect(dialogo().hasAttribute('open')).toBe(false);
    abrir();
    expect(dialogo().hasAttribute('open')).toBe(true);
  });

  it('muestra el nombre y el aviso de que no se puede deshacer', () => {
    abrir();
    expect(dialogo().textContent).toContain('San Granito 2027');
    expect(dialogo().textContent).toContain(GL['eliminar.aviso']);
  });

  it('el boton de confirmar empieza desactivado', () => {
    abrir();
    expect(confirmar().disabled).toBe(true);
  });

  it('con "san granito 2027" (otras mayusculas) sigue desactivado', () => {
    abrir();
    escribir('san granito 2027');
    expect(confirmar().disabled).toBe(true);
  });

  it('con "San Granito 2027 " (espacio al final) se habilita', () => {
    abrir();
    escribir('San Granito 2027 ');
    expect(confirmar().disabled).toBe(false);
  });

  it('con "San  Granito 2027" (dos espacios en medio) no se habilita', () => {
    abrir();
    escribir('San  Granito 2027');
    expect(confirmar().disabled).toBe(true);
  });

  it('confirmar emite `confirmado` solo cuando el nombre coincide', () => {
    abrir();
    confirmar().click();
    expect(confirmado).not.toHaveBeenCalled();
    escribir('San Granito 2027');
    confirmar().click();
    expect(confirmado).toHaveBeenCalledTimes(1);
  });

  it('con equipos muestra "2 equipos e 3 participantes"', () => {
    abrir(resumenPrueba('INSCRIPCION_ABIERTA', { totalEquipos: 2, totalParticipantes: 3 }));
    expect(dialogo().textContent).toContain('2 equipos e 3 participantes');
  });

  it('con un equipo y un participante usa el singular', () => {
    abrir(resumenPrueba('INSCRIPCION_ABIERTA', { totalEquipos: 1, totalParticipantes: 1 }));
    expect(dialogo().textContent).toContain('1 equipo e 1 participante');
    expect(dialogo().textContent).not.toContain('1 equipos');
  });

  it('sin equipos no muestra las cifras', () => {
    abrir();
    expect(dialogo().textContent).not.toContain('equipo e');
    expect(dialogo().textContent).not.toContain('participantes');
  });

  it('cancelar y Esc emiten `cancelado`', () => {
    abrir();
    cancelar().click();
    expect(cancelado).toHaveBeenCalledTimes(1);
    dialogo().dispatchEvent(new Event('cancel', { cancelable: true }));
    expect(cancelado).toHaveBeenCalledTimes(2);
    expect(confirmado).not.toHaveBeenCalled();
  });

  it('al volver a abrirlo el campo esta vacio y el boton desactivado', () => {
    abrir();
    escribir('San Granito 2027');
    abrir(null);
    abrir();
    expect(campo().value).toBe('');
    expect(confirmar().disabled).toBe(true);
  });

  it('individual con 12 inscritos y 9 que entraron muestra "12 participantes · 9 entraron" sin "equipo"', () => {
    abrir(resumenPrueba('INSCRIPCION_ABIERTA', { personasPorEquipo: 1, totalEquipos: 12, totalParticipantes: 9 }));
    expect(dialogo().textContent).toContain('12 participantes · 9 entraron');
    expect(dialogo().textContent!.toLowerCase()).not.toContain('equipo');
  });

  it('individual sin inscripciones no muestra las cifras', () => {
    abrir(resumenPrueba('INSCRIPCION_ABIERTA', { personasPorEquipo: 1 }));
    expect(dialogo().textContent).not.toContain('participante');
    expect(dialogo().textContent).not.toContain('Eliminaranse');
  });
});
