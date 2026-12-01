import { Component, computed, inject, input } from '@angular/core';
import { TraduccionService } from '../core/i18n/traduccion.service';

/**
 * Pinta una lista de mensajes de error traducidos (RF38). Recibe los códigos del servidor
 * y puede mostrar varios a la vez (RF20). No pinta nada si la lista está vacía.
 * Si el error trae una hora de reintento (`reintentarDesde`, ISO), se escribe en el marcador {hora}.
 */
@Component({
  selector: 'app-mensajes-error',
  template: `
    @if (codigos().length > 0) {
      <ul class="errores" role="alert">
        @for (codigo of codigos(); track codigo) {
          <li>{{ traduccion.traducirError(codigo, params(), individual()) }}</li>
        }
      </ul>
    }
  `,
  styleUrl: './mensajes-error.component.css',
})
export class MensajesErrorComponent {
  // input(): la forma moderna (signal) de recibir datos del componente padre.
  readonly codigos = input<string[]>([]);
  readonly reintentarDesde = input<string | null>(null);
  /** En una competición individual los textos no hablan de equipos (RF9, D13). */
  readonly individual = input(false);
  protected readonly traduccion = inject(TraduccionService);

  /** Hora local en gallego ("10:42") a partir de la fecha ISO; sin hora, sin parámetros. */
  protected readonly params = computed(() => {
    const iso = this.reintentarDesde();
    if (!iso) {
      return undefined;
    }
    const hora = new Intl.DateTimeFormat('gl', { hour: '2-digit', minute: '2-digit' }).format(
      new Date(iso),
    );
    return { hora };
  });
}
