import { Component, computed, input, output, signal } from '@angular/core';
import { IntegranteDto } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Formulario "Xa estou no equipo" (RF36): se elige el nombre de la lista (se envía el id, no
 * el texto), se escribe el PIN y se entra. Sin texto de protección de datos (RF18).
 * Presentación pura; los errores los pone el padre con `<ng-content>`.
 */
@Component({
  selector: 'app-xa-estou',
  imports: [TraducirPipe],
  template: `
    <form class="tarjeta" (submit)="alEnviar($event)">
      <h2>{{ (individual() ? 'entrada.individual.pin_titulo' : 'entrada.quen_es') | t }}</h2>

      @if (!individual()) {
      <div class="lista" role="radiogroup">
        @for (i of integrantes(); track i.id) {
          <label class="persoa">
            <input
              type="radio"
              name="persoa"
              [value]="i.id"
              [checked]="seleccionado() === i.id"
              (change)="elegido.set(i.id)"
            />
            <span>{{ i.nombre }}</span>
          </label>
        }
      </div>
      }

      <label for="pin">{{ 'entrada.pin' | t }}</label>
      <input
        id="pin"
        type="password"
        inputmode="numeric"
        pattern="[0-9]*"
        maxlength="4"
        autocomplete="off"
        [value]="pin()"
        (input)="pin.set(valor($event))"
      />

      <ng-content />

      <button type="submit" class="boton" [disabled]="enviando() || seleccionado() === null">
        {{ (enviando() ? 'entrada.entrando' : 'entrada.entrar') | t }}
      </button>
      <button type="button" class="boton secundario" (click)="volver.emit()">
        {{ 'entrada.volver' | t }}
      </button>
    </form>
  `,
  styleUrl: './xa-estou.component.css',
})
export class XaEstouComponent {
  /** Integrantes entre los que elegir (el padre ya quitó al propio participante si procede). */
  readonly integrantes = input.required<IntegranteDto[]>();
  /** Competición individual: la única persona va elegida y no se muestra la lista. */
  readonly individual = input(false);
  readonly enviando = input(false);
  readonly enviar = output<{ participanteId: number; pin: string }>();
  readonly volver = output<void>();

  protected readonly elegido = signal<number | null>(null);
  protected readonly pin = signal('');
  /** Lo elegido; si solo hay una persona, ya viene marcada. */
  protected readonly seleccionado = computed(() => {
    const lista = this.integrantes();
    return this.elegido() ?? (lista.length === 1 ? lista[0].id : null);
  });

  protected valor(evento: Event): string {
    return (evento.target as HTMLInputElement).value;
  }

  protected alEnviar(evento: Event): void {
    evento.preventDefault();
    const participanteId = this.seleccionado();
    if (participanteId !== null) {
      this.enviar.emit({ participanteId, pin: this.pin() });
    }
  }
}
