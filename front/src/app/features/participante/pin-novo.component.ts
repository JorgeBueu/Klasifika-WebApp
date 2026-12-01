import { Component, input, output, viewChild } from '@angular/core';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { PinDobreComponent } from './pin-dobre.component';

/**
 * Elegir el PIN nuevo tras entrar con uno temporal (RF38, paso 2): aviso de recordarlo (RF18)
 * y el PIN dos veces. Presentación pura: el padre guarda el PIN temporal solo en memoria.
 */
@Component({
  selector: 'app-pin-novo',
  imports: [TraducirPipe, PinDobreComponent],
  template: `
    <form class="tarjeta" (submit)="alEnviar($event)">
      <h2>{{ 'entrada.pin_novo.titulo' | t }}</h2>
      <p class="explicacion">{{ 'entrada.pin_novo.explicacion' | t }}</p>

      <app-pin-dobre etiqueta="pin.novo" (pinConfirmado)="enviar.emit($event)" />

      <p class="lembra-pin">{{ 'entrada.lembra_pin' | t }}</p>

      <ng-content />

      <button type="submit" class="boton" [disabled]="enviando()">
        {{ (enviando() ? 'entrada.entrando' : 'entrada.pin_novo.boton') | t }}
      </button>
    </form>
  `,
  styleUrl: './pin-novo.component.css',
})
export class PinNovoComponent {
  readonly enviando = input(false);
  /** El PIN nuevo, ya comprobado que se escribió igual dos veces. */
  readonly enviar = output<string>();

  private readonly pinDobre = viewChild.required(PinDobreComponent);

  protected alEnviar(evento: Event): void {
    evento.preventDefault();
    this.pinDobre().enviar();
  }
}
