import { Component, computed, effect, ElementRef, inject, input, output, signal, viewChild } from '@angular/core';
import { CompeticionResumen } from '../../core/api/modelos';
import { TraduccionService } from '../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { totalIndividual } from './parejas/parejas.util';

/**
 * Diálogo para eliminar una competición, "estilo GitHub" (RF3): hay que escribir su nombre
 * exacto para habilitar el botón. Usa el <dialog> nativo como DialogoConfirmacionComponent.
 *
 *  - `competicion` (input): si no es null, el diálogo está abierto; si es null, cerrado.
 *  - `confirmado` / `cancelado` (output): lo que pulsó el usuario (Esc cuenta como cancelar).
 * La comprobación del nombre es solo del cliente: el servidor no pide el nombre.
 */
@Component({
  selector: 'app-dialogo-eliminar-competicion',
  imports: [TraducirPipe],
  template: `
    <dialog #dialogo class="dialogo" (cancel)="alPulsarEsc($event)">
      @if (competicion(); as c) {
        <h2>{{ 'eliminar.titulo' | t: { nome: c.nombre } }}</h2>
        <p>{{ 'eliminar.aviso' | t }}</p>
        @if (c.totalEquipos > 0) {
          <p class="cifras">{{ cifras() }}</p>
        }
        <label for="eliminar-nome">{{ 'eliminar.escribe' | t }}</label>
        <input
          id="eliminar-nome"
          type="text"
          autocomplete="off"
          [value]="texto()"
          (input)="texto.set($any($event.target).value)"
        />
        <div class="botones">
          <button type="button" class="boton secundario" (click)="cancelado.emit()">
            {{ 'comun.cancelar' | t }}
          </button>
          <button type="button" class="boton peligro" [disabled]="!coincide()" (click)="confirmar()">
            {{ 'eliminar.confirmar' | t }}
          </button>
        </div>
      }
    </dialog>
  `,
  styleUrl: './dialogo-eliminar-competicion.component.css',
})
export class DialogoEliminarCompeticionComponent {
  private readonly traduccion = inject(TraduccionService);

  readonly competicion = input<CompeticionResumen | null>(null);
  readonly confirmado = output<void>();
  readonly cancelado = output<void>();

  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dialogo');

  /** Lo que el organizador lleva escrito en el campo. */
  protected readonly texto = signal('');

  /**
   * Exacto (mayúsculas, tildes y espacios intermedios): solo se ignoran los espacios de los
   * extremos, porque el nombre guardado no los tiene (RF13 de la 001) y al pegar suelen colarse.
   */
  protected readonly coincide = computed(() => {
    const c = this.competicion();
    return c !== null && this.texto().trim() === c.nombre;
  });

  /** "2 equipos e 3 participantes" (con singular si es 1). */
  protected readonly cifras = computed(() => {
    const c = this.competicion();
    if (!c) {
      return '';
    }
    const t = this.traduccion;
    if (c.personasPorEquipo === 1) {
      // Individual (spec 004): cada inscripción es una persona; sin hablar de equipos.
      return t.t('eliminar.cifras_individual', {
        cifras: totalIndividual(t, c.totalEquipos, c.totalParticipantes),
      });
    }
    const equipos =
      c.totalEquipos === 1 ? t.t('eliminar.equipo_un') : t.t('eliminar.equipos_n', { n: c.totalEquipos });
    const persoas =
      c.totalParticipantes === 1
        ? t.t('eliminar.persoa_un')
        : t.t('eliminar.persoas_n', { n: c.totalParticipantes });
    return t.t('eliminar.cifras', { equipos, persoas });
  });

  constructor() {
    effect(() => {
      const el = this.dialogo().nativeElement;
      if (this.competicion() !== null) {
        // Cada vez que se abre, el campo empieza vacío.
        if (!el.open) {
          this.texto.set('');
          el.showModal();
        }
      } else if (el.open) {
        el.close();
      }
    });
  }

  protected confirmar(): void {
    // Defensa extra: el botón ya está desactivado si no coincide.
    if (this.coincide()) {
      this.confirmado.emit();
    }
  }

  /** Esc dispara `cancel`: se trata como "Cancelar" y el padre decide cerrar. */
  protected alPulsarEsc(evento: Event): void {
    evento.preventDefault();
    this.cancelado.emit();
  }
}
