import { Component, computed, inject, input, output, signal } from '@angular/core';
import { IntegranteResultado, RegistroPrueba, ResultadoItem } from '../../../core/api/modelos';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { DialogoConfirmacionComponent } from '../../../shared/dialogo-confirmacion.component';
import { BotonesNivelComponent } from '../../../shared/resultados/botones-nivel.component';

/**
 * Edición de un bloque por el organizador (RF32): para cada integrante, los botones de nivel como
 * en la pantalla "Bloques" del participante y "Borrar resultado" con confirmación. A diferencia de
 * la del participante, tocar un nivel SIEMPRE lo registra o lo cambia (RF13) y nunca borra: deshacer
 * se hace solo con "Borrar resultado". Es de presentación; el contenedor llama al servidor.
 */
@Component({
  selector: 'app-edicion-bloque',
  imports: [TraducirPipe, BotonesNivelComponent, DialogoConfirmacionComponent],
  template: `
    <p class="axuda">{{ 'resultados.bloque_axuda' | t }}</p>
    @for (i of registro().integrantes; track i.participanteId) {
      <section class="tarjeta integrante" [attr.data-participante]="i.participanteId">
        <h4>
          {{ i.nombre }}
          @if (i.etiqueta === null) {
            <span class="estado">{{ 'vias.sen_rexistrar' | t }}</span>
          }
        </h4>
        <app-botones-nivel
          [niveles]="registro().niveles"
          [numIntentos]="registro().numIntentos"
          [marcado]="i.etiqueta"
          [desactivado]="enviando()"
          (elegido)="elegido.emit({ participanteId: i.participanteId, etiqueta: $event })"
        />
        @if (i.etiqueta !== null) {
          <button
            type="button"
            class="boton secundario peligro sin-estirar"
            [disabled]="enviando()"
            (click)="porBorrar.set(i)"
          >
            {{ 'resultado.borrar' | t }}
          </button>
        }
      </section>
    }

    <app-dialogo-confirmacion
      [abierto]="porBorrar() !== null"
      [mensaje]="mensajeBorrar()"
      (confirmado)="confirmarBorrado()"
      (cancelado)="porBorrar.set(null)"
    />
  `,
  styleUrl: './edicion-bloque.component.css',
})
export class EdicionBloqueComponent {
  readonly registro = input.required<RegistroPrueba>();
  readonly enviando = input(false);
  /** Un nivel tocado: se registra o se cambia al momento. */
  readonly elegido = output<ResultadoItem>();
  readonly borrar = output<number>();

  private readonly traduccion = inject(TraduccionService);

  protected readonly porBorrar = signal<IntegranteResultado | null>(null);
  protected readonly mensajeBorrar = computed(() => {
    const i = this.porBorrar();
    if (!i) {
      return '';
    }
    const proba = this.traduccion.t('prueba.bloque', { n: this.registro().numero });
    return this.traduccion.t('resultado.confirmar_borrar', { nome: i.nombre, proba });
  });

  protected confirmarBorrado(): void {
    const i = this.porBorrar();
    this.porBorrar.set(null);
    if (i) {
      this.borrar.emit(i.participanteId);
    }
  }
}
