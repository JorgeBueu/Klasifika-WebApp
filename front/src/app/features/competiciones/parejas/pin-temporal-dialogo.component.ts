import { Component, effect, ElementRef, input, output, viewChild } from '@angular/core';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';

/**
 * Muestra el PIN temporal tras "Restablecer PIN" (RF40), en un <dialog> nativo como el de
 * confirmación. El PIN solo existe mientras el padre lo pasa en `pin`: al cerrar, el padre
 * lo pone a null y desaparece del DOM; no se guarda en ningún otro sitio.
 */
@Component({
  selector: 'app-pin-temporal-dialogo',
  imports: [TraducirPipe],
  template: `
    <dialog #dialogo class="dialogo" (cancel)="alPulsarEsc($event)">
      @if (pin(); as p) {
        <h2>{{ 'pin_temporal.titulo' | t: { nome: nombre() } }}</h2>
        <p class="pin" aria-live="polite">{{ p }}</p>
        <p class="aviso">{{ 'pin_temporal.aviso' | t }}</p>
        <div class="botones">
          <button type="button" class="boton" (click)="cerrado.emit()">
            {{ 'pin_temporal.pechar' | t }}
          </button>
        </div>
      }
    </dialog>
  `,
  styleUrl: './pin-temporal-dialogo.component.css',
})
export class PinTemporalDialogoComponent {
  /** PIN a mostrar; null = diálogo cerrado. */
  readonly pin = input<string | null>(null);
  readonly nombre = input('');
  readonly cerrado = output<void>();

  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dialogo');

  constructor() {
    effect(() => {
      const el = this.dialogo().nativeElement;
      if (this.pin() && !el.open) {
        el.showModal();
      } else if (!this.pin() && el.open) {
        el.close();
      }
    });
  }

  protected alPulsarEsc(evento: Event): void {
    evento.preventDefault();
    this.cerrado.emit();
  }
}
