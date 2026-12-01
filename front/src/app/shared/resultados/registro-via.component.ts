import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { IntegranteResultado, RegistroPrueba, ResultadoItem } from '../../core/api/modelos';
import { TraduccionService } from '../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { DialogoConfirmacionComponent } from '../dialogo-confirmacion.component';
import { BotonesNivelComponent } from './botones-nivel.component';

/** Marca solo de pantalla: nunca se envía ni se guarda (D3 de la spec). */
const NON_INTENTADA = 'NON_INTENTADA';

/**
 * Pantalla de registro de una vía para un equipo (RF25, RF26, RF28), compartida por el monitor y el
 * organizador. Es de presentación: no llama al servidor; avisa con `confirmar` (solo las personas
 * cambiadas) y `borrar`. Para cada integrante: un botón por nivel, "Non intentada" solo si no tiene
 * resultado y "Borrar resultado" solo si lo tiene. El botón final solo se activa con todos marcados
 * y algo que enviar; si falta alguien, el propio botón lo explica.
 */
@Component({
  selector: 'app-registro-via',
  imports: [TraducirPipe, BotonesNivelComponent, DialogoConfirmacionComponent],
  template: `
    @for (i of registro().integrantes; track i.participanteId) {
      <section class="tarjeta integrante" [attr.data-participante]="i.participanteId">
        <h3>
          {{ i.nombre }}
          @if (i.etiqueta === null) {
            <span class="estado">{{ 'vias.sen_rexistrar' | t }}</span>
          }
        </h3>
        <app-botones-nivel
          [niveles]="registro().niveles"
          [numIntentos]="registro().numIntentos"
          [marcado]="nivelMarcado(i)"
          [desactivado]="enviando()"
          (elegido)="marcar(i, $event)"
        />
        @if (i.etiqueta === null) {
          <button
            type="button"
            class="boton secundario"
            [attr.aria-pressed]="marcas()[i.participanteId] === NON_INTENTADA"
            [disabled]="enviando()"
            (click)="marcar(i, NON_INTENTADA)"
          >
            {{ 'via.non_intentada' | t }}
          </button>
        } @else {
          <button
            type="button"
            class="boton secundario peligro"
            [disabled]="enviando()"
            (click)="porBorrar.set(i)"
          >
            {{ 'resultado.borrar' | t }}
          </button>
        }
      </section>
    }

    <button type="button" class="boton grande ancho" [disabled]="!puedeConfirmar()" (click)="enviar()">
      {{ (todasMarcadas() ? 'via.confirmar' : 'via.falta_marcar') | t }}
    </button>

    <app-dialogo-confirmacion
      [abierto]="porBorrar() !== null"
      [mensaje]="mensajeBorrar()"
      (confirmado)="confirmarBorrado()"
      (cancelado)="porBorrar.set(null)"
    />
  `,
  styleUrl: './registro-via.component.css',
})
export class RegistroViaComponent {
  readonly registro = input.required<RegistroPrueba>();
  /** Hay una petición en vuelo: todo queda desactivado. */
  readonly enviando = input(false);
  /** Solo las personas cuyo nivel marcado cambia respecto de lo registrado (RF26). */
  readonly confirmar = output<ResultadoItem[]>();
  readonly borrar = output<number>();

  private readonly traduccion = inject(TraduccionService);

  protected readonly NON_INTENTADA = NON_INTENTADA;

  /**
   * Lo marcado en pantalla por persona. Se reinicia con lo registrado cada vez que llega un
   * `registro` nuevo (recarga), por eso es un `linkedSignal` y no un `signal` normal.
   */
  protected readonly marcas = linkedSignal<RegistroPrueba, Record<number, string>>({
    source: this.registro,
    computation: (r) =>
      Object.fromEntries(r.integrantes.filter((i) => i.etiqueta !== null).map((i) => [i.participanteId, i.etiqueta!])),
  });
  protected readonly porBorrar = signal<IntegranteResultado | null>(null);

  protected readonly todasMarcadas = computed(() =>
    this.registro().integrantes.every((i) => this.marcas()[i.participanteId] !== undefined),
  );
  /** Integrantes con un nivel marcado distinto del registrado ("Non intentada" nunca cuenta). */
  protected readonly cambiadas = computed(() =>
    this.registro().integrantes.filter((i) => {
      const m = this.marcas()[i.participanteId];
      return m !== undefined && m !== NON_INTENTADA && m !== i.etiqueta;
    }),
  );
  protected readonly puedeConfirmar = computed(
    () => !this.enviando() && this.todasMarcadas() && this.cambiadas().length > 0,
  );
  protected readonly mensajeBorrar = computed(() => {
    const i = this.porBorrar();
    const r = this.registro();
    if (!i) {
      return '';
    }
    const proba = this.traduccion.t(r.tipo === 'VIA' ? 'prueba.via' : 'prueba.bloque', { n: r.numero });
    return this.traduccion.t('resultado.confirmar_borrar', { nome: i.nombre, proba });
  });

  /** El nivel que se pinta marcado (nunca "Non intentada": esa tiene su propio botón). */
  protected nivelMarcado(i: IntegranteResultado): string | null {
    const m = this.marcas()[i.participanteId];
    return m === undefined || m === NON_INTENTADA ? null : m;
  }

  /** Marcar solo cambia la pantalla: no envía nada (RF26). */
  protected marcar(i: IntegranteResultado, valor: string): void {
    this.marcas.update((m) => ({ ...m, [i.participanteId]: valor }));
  }

  protected enviar(): void {
    if (!this.puedeConfirmar()) {
      return;
    }
    this.confirmar.emit(
      this.cambiadas().map((i) => ({ participanteId: i.participanteId, etiqueta: this.marcas()[i.participanteId] })),
    );
  }

  protected confirmarBorrado(): void {
    const i = this.porBorrar();
    this.porBorrar.set(null);
    if (i) {
      this.borrar.emit(i.participanteId);
    }
  }
}
