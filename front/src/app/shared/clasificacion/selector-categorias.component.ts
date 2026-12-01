import { Component, input, output } from '@angular/core';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Selector de categorías del móvil (spec 010, RF6; compartido con la página pública, spec 011, P15).
 * Solo pinta y avisa: el padre guarda cuál está elegida. Con una sola categoría no se pinta nada.
 */
@Component({
  selector: 'app-selector-categorias',
  imports: [TraducirPipe],
  template: `
    @if (categorias().length > 1) {
      <div class="selector" role="group" [attr.aria-label]="'participante.categorias' | t">
        @for (c of categorias(); track c.categoriaId) {
          <button
            type="button"
            [class.elegida]="c.categoriaId === elegida()"
            [attr.aria-pressed]="c.categoriaId === elegida()"
            (click)="elegir.emit(c.categoriaId)"
          >
            {{ c.nombre }}
          </button>
        }
      </div>
    }
  `,
  styleUrl: './selector-categorias.component.css',
})
export class SelectorCategoriasComponent {
  readonly categorias = input.required<{ categoriaId: number; nombre: string }[]>();
  readonly elegida = input<number | null>(null);
  readonly elegir = output<number>();
}
