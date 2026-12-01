import { Component, input, output } from '@angular/core';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';

/**
 * Casilla "Ocultar a clasificación ata publicala" del diálogo de "Finalizar" (spec 010, RF25), con la
 * línea gris que explica qué pasará según esté marcada o no (D40). Es de presentación: no envía nada
 * al servidor; el contenedor guarda el valor y lo manda al confirmar.
 */
@Component({
  selector: 'app-casilla-finalizar',
  imports: [TraducirPipe],
  template: `
    <label class="casilla">
      <input
        type="checkbox"
        [checked]="marcada()"
        aria-describedby="axuda-ocultar"
        (change)="cambiada.emit($any($event.target).checked)"
      />
      {{ 'finalizar.ocultar' | t }}
    </label>
    <p class="axuda" id="axuda-ocultar">
      {{ (marcada() ? 'finalizar.ocultar.si' : 'finalizar.ocultar.non') | t }}
    </p>
  `,
  styleUrl: './casilla-finalizar.component.css',
})
export class CasillaFinalizarComponent {
  /** true = "ocultar hasta publicarla". */
  readonly marcada = input.required<boolean>();
  readonly cambiada = output<boolean>();
}
