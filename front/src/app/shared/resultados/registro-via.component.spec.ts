import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RegistroPrueba, ResultadoItem } from '../../core/api/modelos';
import { GL } from '../../core/i18n/gl';
import { registroViaPrueba } from '../../testing/datos-prueba';
import { parchearDialog } from '../../testing/polyfill-dialog';
import { RegistroViaComponent } from './registro-via.component';

describe('RegistroViaComponent', () => {
  let fixture: ComponentFixture<RegistroViaComponent>;
  let el: HTMLElement;
  let enviados: ResultadoItem[][];
  let borrados: number[];

  function pintar(registro: RegistroPrueba = registroViaPrueba(), enviando = false) {
    fixture = TestBed.createComponent(RegistroViaComponent);
    fixture.componentRef.setInput('registro', registro);
    fixture.componentRef.setInput('enviando', enviando);
    enviados = [];
    borrados = [];
    fixture.componentInstance.confirmar.subscribe((i) => enviados.push(i));
    fixture.componentInstance.borrar.subscribe((id) => borrados.push(id));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const persona = (id: number) => el.querySelector(`[data-participante="${id}"]`)!;
  const boton = (ambito: ParentNode, texto: string) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto) as
      | HTMLButtonElement
      | undefined;
  // El bot�n final dice "Confirmar" o "Falta marcar": se busca por su texto, no por una clase.
  const confirmar = () =>
    Array.from(el.querySelectorAll('button')).find((b) =>
      [GL['via.confirmar'], GL['via.falta_marcar']].includes(b.textContent!.trim()),
    ) as HTMLButtonElement;
  const dialogo = () => el.querySelector('app-dialogo-confirmacion dialog')!;
  const refrescar = () => {
    fixture.detectChanges();
    fixture.detectChanges();
  };

  beforeEach(() => parchearDialog());

  it('pinta por persona un botón por nivel con su nombre corto y los puntos', () => {
    pintar();
    const textos = Array.from(persona(1001).querySelectorAll('app-botones-nivel button')).map((b) =>
      b.textContent?.trim(),
    );
    expect(textos).toEqual(['Zona 1', 'Zona 2', 'Zona 3', 'Sen zona']);
    expect(persona(1001).textContent).toContain(GL['vias.sen_rexistrar']);
  });

  it('"Non intentada" solo aparece sin resultado y "Borrar resultado" solo con resultado', () => {
    pintar(
      registroViaPrueba({
        integrantes: [
          { participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 },
          { participanteId: 1000, nombre: 'Lucía', etiqueta: null, puntos: null },
        ],
      }),
    );
    expect(boton(persona(1001), GL['via.non_intentada'])).toBeUndefined();
    expect(boton(persona(1001), GL['resultado.borrar'])).toBeTruthy();
    expect(boton(persona(1000), GL['via.non_intentada'])).toBeTruthy();
    expect(boton(persona(1000), GL['resultado.borrar'])).toBeUndefined();
    // la persona con resultado aparece con su nivel marcado y sin "Sen rexistrar"
    expect(persona(1001).querySelector('[aria-pressed="true"]')!.textContent!.trim()).toBe('Zona 2');
    expect(persona(1001).textContent).not.toContain(GL['vias.sen_rexistrar']);
  });

  it('el botón final empieza desactivado y, si falta marcar a alguien, lo explica con su texto', () => {
    pintar();
    expect(confirmar().disabled).toBe(true);
    expect(confirmar().textContent!.trim()).toBe(GL['via.falta_marcar']);

    boton(persona(1001), 'Zona 2')!.click();
    fixture.detectChanges();
    expect(confirmar().disabled).toBe(true);
    expect(confirmar().textContent!.trim()).toBe(GL['via.falta_marcar']);
  });

  it('con todos marcados se activa y dice "Confirmar"', () => {
    pintar();
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), 'Zona 1')!.click();
    fixture.detectChanges();
    expect(confirmar().disabled).toBe(false);
    expect(confirmar().textContent!.trim()).toBe(GL['via.confirmar']);
  });

  it('todo "Non intentada" sigue desactivado: no hay nada que enviar', () => {
    pintar();
    boton(persona(1001), GL['via.non_intentada'])!.click();
    expect(boton(persona(1001), GL['via.non_intentada'])!.getAttribute('aria-pressed')).toBe('false');
    boton(persona(1000), GL['via.non_intentada'])!.click();
    fixture.detectChanges();
    expect(boton(persona(1001), GL['via.non_intentada'])!.getAttribute('aria-pressed')).toBe('true');
    expect(boton(persona(1000), GL['via.non_intentada'])!.getAttribute('aria-pressed')).toBe('true');
    expect(confirmar().disabled).toBe(true);
    expect(confirmar().textContent!.trim()).toBe(GL['via.confirmar']);
  });

  it('un nivel y "Non intentada" para el otro: activo y envía solo al que tiene nivel', () => {
    pintar();
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), GL['via.non_intentada'])!.click();
    fixture.detectChanges();
    expect(confirmar().disabled).toBe(false);
    confirmar().click();
    expect(enviados).toEqual([[{ participanteId: 1001, etiqueta: 'VIA_ZONA_2' }]]);
  });

  it('marcar no envía nada y cambiar de idea sustituye la marca', () => {
    pintar();
    boton(persona(1001), 'Zona 1')!.click();
    boton(persona(1001), 'Zona 3')!.click();
    boton(persona(1000), 'Sen zona')!.click();
    fixture.detectChanges();
    expect(enviados).toEqual([]);
    expect(persona(1001).querySelectorAll('[aria-pressed="true"]').length).toBe(1);
    confirmar().click();
    expect(enviados[0]).toEqual([
      { participanteId: 1001, etiqueta: 'VIA_ZONA_3' },
      { participanteId: 1000, etiqueta: 'VIA_SIN_ZONA' },
    ]);
  });

  it('al corregir envía solo a la persona cambiada y sin tocar nada queda desactivado', () => {
    pintar(
      registroViaPrueba({
        integrantes: [
          { participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 },
          { participanteId: 1000, nombre: 'Lucía', etiqueta: 'VIA_ZONA_1', puntos: 5 },
        ],
      }),
    );
    expect(confirmar().disabled).toBe(true);
    expect(confirmar().textContent!.trim()).toBe(GL['via.confirmar']);

    boton(persona(1001), 'Zona 3')!.click();
    fixture.detectChanges();
    expect(confirmar().disabled).toBe(false);
    confirmar().click();
    expect(enviados).toEqual([[{ participanteId: 1001, etiqueta: 'VIA_ZONA_3' }]]);
  });

  it('volver a marcar el nivel ya registrado no cuenta como cambio', () => {
    pintar(
      registroViaPrueba({
        integrantes: [{ participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 }],
      }),
    );
    boton(persona(1001), 'Zona 2')!.click();
    fixture.detectChanges();
    expect(confirmar().disabled).toBe(true);
  });

  it('una sola persona (individual) se confirma sola', () => {
    pintar(
      registroViaPrueba({ integrantes: [{ participanteId: 1002, nombre: 'Hugo', etiqueta: null, puntos: null }] }),
    );
    expect(el.querySelectorAll('[data-participante]').length).toBe(1);
    boton(persona(1002), 'Zona 1')!.click();
    fixture.detectChanges();
    expect(confirmar().disabled).toBe(false);
    confirmar().click();
    expect(enviados).toEqual([[{ participanteId: 1002, etiqueta: 'VIA_ZONA_1' }]]);
  });

  it('con una petición en vuelo todo queda desactivado', () => {
    pintar(registroViaPrueba(), true);
    expect(Array.from(el.querySelectorAll('button:not(dialog button)')).every((b) => (b as HTMLButtonElement).disabled)).toBe(true);
  });

  it('"Borrar resultado" pide confirmación: cancelar no emite y confirmar emite el participante', () => {
    pintar(
      registroViaPrueba({
        integrantes: [{ participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 }],
      }),
    );
    boton(persona(1001), GL['resultado.borrar'])!.click();
    refrescar();
    expect(dialogo().hasAttribute('open')).toBe(true);
    expect(dialogo().textContent).toContain('Marta');
    expect(dialogo().textContent).toContain('V4');
    expect(borrados).toEqual([]);

    boton(dialogo(), GL['comun.cancelar'])!.click();
    refrescar();
    expect(dialogo().hasAttribute('open')).toBe(false);
    expect(borrados).toEqual([]);

    boton(persona(1001), GL['resultado.borrar'])!.click();
    refrescar();
    boton(dialogo(), GL['comun.confirmar'])!.click();
    expect(borrados).toEqual([1001]);
  });

  it('al llegar un registro nuevo se pierden las marcas no enviadas', () => {
    pintar();
    boton(persona(1001), 'Zona 2')!.click();
    fixture.componentRef.setInput('registro', registroViaPrueba());
    fixture.detectChanges();
    expect(persona(1001).querySelector('[aria-pressed="true"]')).toBeNull();
  });
});
