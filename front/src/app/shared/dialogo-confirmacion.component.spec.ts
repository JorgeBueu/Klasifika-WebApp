import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GL } from '../core/i18n/gl';
import { parchearDialog } from '../testing/polyfill-dialog';
import { DialogoConfirmacionComponent } from './dialogo-confirmacion.component';

/** Un padre de prueba: el diálogo con contenido proyectado y, a veces, textos propios (spec 010, P18). */
@Component({
  imports: [DialogoConfirmacionComponent],
  template: `
    <app-dialogo-confirmacion
      [abierto]="abierto()"
      mensaje="Seguro?"
      [textoConfirmar]="confirmar()"
      [textoCancelar]="cancelar()"
      (confirmado)="confirmados = confirmados + 1"
      (cancelado)="cancelados = cancelados + 1"
    >
      <p class="proyectado">Contenido propio</p>
    </app-dialogo-confirmacion>
  `,
})
class PadreComponent {
  readonly abierto = signal(true);
  readonly confirmar = signal<string | undefined>(undefined);
  readonly cancelar = signal<string | undefined>(undefined);
  confirmados = 0;
  cancelados = 0;
}

describe('DialogoConfirmacionComponent (contenido y textos propios)', () => {
  let fixture: ComponentFixture<PadreComponent>;
  let el: HTMLElement;

  const botones = () => Array.from(el.querySelectorAll<HTMLButtonElement>('dialog button'));

  beforeEach(() => {
    parchearDialog();
    fixture = TestBed.createComponent(PadreComponent);
    fixture.detectChanges();
    el = fixture.nativeElement;
  });

  it('muestra el contenido proyectado debajo del mensaje', () => {
    const dialogo = el.querySelector('dialog')!;
    const mensaje = dialogo.querySelector('p')!;
    const proyectado = dialogo.querySelector('.proyectado')!;
    expect(mensaje.textContent).toBe('Seguro?');
    expect(proyectado.textContent).toBe('Contenido propio');
    expect(mensaje.compareDocumentPosition(proyectado) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('sin textos propios usa "Cancelar" y "Confirmar"', () => {
    expect(botones().map((b) => b.textContent!.trim())).toEqual([GL['comun.cancelar'], GL['comun.confirmar']]);
  });

  it('con textos propios (claves de gl.ts) los muestra, y los botones siguen emitiendo', () => {
    fixture.componentInstance.confirmar.set('publicacion.publicar');
    fixture.componentInstance.cancelar.set('comun.cancelar');
    fixture.detectChanges();
    expect(botones().map((b) => b.textContent!.trim())).toEqual([GL['comun.cancelar'], GL['publicacion.publicar']]);

    botones()[1].click();
    botones()[0].click();
    expect(fixture.componentInstance.confirmados).toBe(1);
    expect(fixture.componentInstance.cancelados).toBe(1);
  });
});
