import { Component, computed, input, output } from '@angular/core';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { Apartado } from './apartados';

/**
 * Botón del cambio de estado (V-2, RF12), de presentación: va arriba, en la línea de "← Volver",
 * y es el único botón que cambia el estado de la competición según dónde se esté:
 * "Abrir inscricións" (solo en el paso 2), "Empezar competición" (INSCRIPCION_ABIERTA) o
 * "Finalizar" (EN_CURSO). En el paso 1 y en FINALIZADA no pinta nada.
 *
 * Sin categorías, "Abrir inscricións" está desactivado y el aviso va debajo; en ese caso el host
 * lleva la clase `con-aviso`, que usa el diseño móvil del contenedor (V-6).
 */
@Component({
  selector: 'app-boton-estado',
  imports: [TraducirPipe],
  template: `
    @switch (estado()) {
      @case ('BORRADOR') {
        @if (apartado() === 'paso-2') {
          <button
            type="button"
            class="boton"
            [disabled]="enviando() || sinCategorias()"
            (click)="abrirInscricions.emit()"
          >
            {{ 'competicion.abrir_inscricions' | t }}
          </button>
          @if (sinCategorias()) {
            <p class="aviso-atencion" role="status">{{ 'config.categorias.aviso' | t }}</p>
          }
        }
      }
      @case ('INSCRIPCION_ABIERTA') {
        <button type="button" class="boton" [disabled]="enviando()" (click)="empezar.emit()">
          {{ 'competicion.empezar' | t }}
        </button>
      }
      @case ('EN_CURSO') {
        <button type="button" class="boton" [disabled]="enviando()" (click)="finalizar.emit()">
          {{ 'competicion.finalizar' | t }}
        </button>
      }
    }
  `,
  styleUrl: './boton-estado.component.css',
  host: { '[class.con-aviso]': 'conAviso()' },
})
export class BotonEstadoComponent {
  readonly estado = input.required<EstadoCompeticion>();
  readonly apartado = input.required<Apartado>();
  /** Mientras se envía una acción, el botón se desactiva. */
  readonly enviando = input(false);
  /** Sin categorías no se puede abrir la inscripción (RF3 de la 004). */
  readonly sinCategorias = input(false);

  readonly abrirInscricions = output<void>();
  readonly empezar = output<void>();
  readonly finalizar = output<void>();

  /** El aviso de categorías solo se ve junto a "Abrir inscricións" desactivado, en el paso 2. */
  protected readonly conAviso = computed(
    () => this.estado() === 'BORRADOR' && this.apartado() === 'paso-2' && this.sinCategorias(),
  );
}
