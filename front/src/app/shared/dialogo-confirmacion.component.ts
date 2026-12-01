import { Component, effect, ElementRef, inject, input, output, viewChild } from '@angular/core';
import { TraducirPipe } from '../core/i18n/traducir.pipe';

/**
 * Diálogo de confirmación en gallego (RF39), basado en el elemento nativo <dialog>.
 *
 * Cómo se comunica con el padre:
 *  - `abierto` (input): el padre decide cuándo se ve. El componente no se abre ni se cierra solo.
 *  - `confirmado` y `cancelado` (output): avisan al padre de lo que pulsó el usuario.
 *  - `<ng-content />`: el padre puede poner contenido propio debajo del mensaje, y `textoConfirmar` /
 *    `textoCancelar` cambian los botones (spec 010).
 *
 * Por qué <dialog> y no window.confirm(): los botones de confirm() salen en el idioma del
 * navegador y RF39 exige gallego. Con <dialog> los textos son nuestros, y showModal() ya
 * da gratis el fondo oscurecido, el foco atrapado dentro y el cierre con Esc.
 */
@Component({
  selector: 'app-dialogo-confirmacion',
  imports: [TraducirPipe],
  template: `
    <dialog #dialogo class="dialogo" (cancel)="alPulsarEsc($event)">
      <p>{{ mensaje() }}</p>
      <!-- Contenido propio del que lo usa (p. ej. la casilla de "Finalizar"), debajo del mensaje -->
      <ng-content />
      <div class="botones">
        <button type="button" class="boton secundario" (click)="cancelado.emit()">
          {{ textoCancelar() | t }}
        </button>
        <button type="button" class="boton" (click)="confirmado.emit()">
          {{ textoConfirmar() | t }}
        </button>
      </div>
    </dialog>
  `,
  styleUrl: './dialogo-confirmacion.component.css',
})
export class DialogoConfirmacionComponent {
  readonly mensaje = input.required<string>();
  readonly abierto = input(false);
  /** Claves de `gl.ts` de los botones (spec 010, P18); por defecto "Confirmar" y "Cancelar". */
  readonly textoConfirmar = input<string, string | undefined>('comun.confirmar', {
    transform: (v) => v ?? 'comun.confirmar',
  });
  readonly textoCancelar = input<string, string | undefined>('comun.cancelar', {
    transform: (v) => v ?? 'comun.cancelar',
  });
  readonly confirmado = output<void>();
  readonly cancelado = output<void>();

  // Referencia al <dialog> de la plantilla (la marca `#dialogo`).
  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dialogo');

  constructor() {
    // Cada vez que cambia `abierto`, se sincroniza el <dialog> nativo con esa señal.
    effect(() => {
      const el = this.dialogo().nativeElement;
      if (this.abierto() && !el.open) {
        el.showModal();
      } else if (!this.abierto() && el.open) {
        el.close();
      }
    });
  }

  /** Esc dispara el evento `cancel`: lo tratamos como "Cancelar" y dejamos que el padre cierre. */
  protected alPulsarEsc(evento: Event): void {
    evento.preventDefault();
    this.cancelado.emit();
  }
}
