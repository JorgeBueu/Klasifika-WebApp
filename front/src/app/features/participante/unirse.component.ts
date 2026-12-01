import { Component, input, output, signal, viewChild } from '@angular/core';
import { TALLAS } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { PinDobreComponent } from './pin-dobre.component';

/** Lo que el formulario entrega al contenedor al enviar. */
export interface DatosUnirse {
  /** null en una competición individual: el nombre lo puso la organización (RF10). */
  nombre: string | null;
  tallaCamiseta: string | null;
  pin: string;
}

/**
 * Formulario "Unirme ao equipo" (RF14-RF18): nombre, talla opcional y PIN dos veces. Antes de
 * "Entrar" van el aviso de recordar el PIN y el texto de protección de datos (RF18).
 * Presentación pura: no llama al servidor. Los errores los pone el padre con `<ng-content>`.
 */
@Component({
  selector: 'app-unirse',
  imports: [TraducirPipe, PinDobreComponent],
  template: `
    <form class="tarjeta" (submit)="alEnviar($event)">
      <h2>{{ (individual() ? 'entrada.individual.entrar' : 'entrada.unirme') | t }}</h2>

      @if (!individual()) {
      <label for="nome">{{ 'entrada.nome' | t }}</label>
      <input
        id="nome"
        type="text"
        autocomplete="off"
        [placeholder]="'entrada.nome.exemplo' | t"
        [value]="nombre()"
        (input)="nombre.set(valor($event))"
      />
      }

      <label for="talla">{{ 'entrada.talla' | t }}</label>
      <select id="talla" (change)="talla.set(valor($event))">
        <option value="" [selected]="talla() === ''">{{ 'entrada.sen_talla' | t }}</option>
        @for (t of tallas; track t) {
          <option [value]="t" [selected]="talla() === t">{{ t }}</option>
        }
      </select>

      <app-pin-dobre (pinConfirmado)="alConfirmarPin($event)" />

      <p class="lembra-pin">{{ 'entrada.lembra_pin' | t }}</p>
      <p class="privacidade">
        {{ (individual() ? 'entrada.privacidade.individual' : 'entrada.privacidade') | t: { organizacion: organizacion() } }}
      </p>
      <p class="privacidade">
        {{ (individual() ? 'entrada.clasificacion_publica.individual' : 'entrada.clasificacion_publica') | t }}
      </p>

      <ng-content />

      <button type="submit" class="boton" [disabled]="enviando()">
        {{ (enviando() ? 'entrada.entrando' : 'entrada.entrar') | t }}
      </button>
      <button type="button" class="boton secundario" (click)="volver.emit()">
        {{ 'entrada.volver' | t }}
      </button>
    </form>
  `,
  styleUrl: './unirse.component.css',
})
export class UnirseComponent {
  readonly organizacion = input.required<string>();
  /** Competición individual: sin campo de nombre y con textos propios. */
  readonly individual = input(false);
  readonly enviando = input(false);
  readonly enviar = output<DatosUnirse>();
  readonly volver = output<void>();

  protected readonly tallas = TALLAS;
  protected readonly nombre = signal('');
  protected readonly talla = signal('');
  private readonly pinDobre = viewChild.required(PinDobreComponent);

  protected valor(evento: Event): string {
    return (evento.target as HTMLInputElement | HTMLSelectElement).value;
  }

  /** El formulario no envía nada por sí solo: primero comprueba que los dos PIN coinciden. */
  protected alEnviar(evento: Event): void {
    evento.preventDefault();
    this.pinDobre().enviar();
  }

  protected alConfirmarPin(pin: string): void {
    this.enviar.emit({ nombre: this.individual() ? null : this.nombre().trim(), tallaCamiseta: this.talla() || null, pin });
  }
}
