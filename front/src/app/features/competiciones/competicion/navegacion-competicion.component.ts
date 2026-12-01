import { afterRenderEffect, Component, computed, ElementRef, inject, input, output } from '@angular/core';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { Apartado, apartadosDe } from './apartados';

/** Clave de `gl.ts` con el nombre de cada apartado. */
const NOMBRES: Record<Apartado, string> = {
  'paso-1': 'apartado.datos_basicos',
  'paso-2': 'apartado.vias_monitores',
  'datos-basicos': 'apartado.datos_basicos',
  'vias-monitores': 'apartado.vias_monitores',
  parellas: 'competicion.parellas',
  participantes: 'competicion.participantes',
  resultados: 'resultados.titulo',
  publico: 'apartado.publico',
};

/**
 * Navegación de la competición (RF2), de presentación. En BORRADOR son dos pestañas solo visuales
 * (`<li>`, sin botones: se avanza con "Seguinte" y "Anterior"; V-1). En el resto de estados son pestañas, que son
 * `<button>` y no enlaces para que el contenedor pueda preguntar por los cambios sin guardar antes
 * de navegar (D4).
 */
@Component({
  selector: 'app-navegacion-competicion',
  imports: [TraducirPipe],
  template: `
    @if (estado() === 'BORRADOR') {
      <ol class="pestanas pasos" [attr.aria-label]="'competicion.pasos' | t">
        @for (a of apartados(); track a) {
          <li
            class="pestana"
            [class.actual]="a === activo()"
            [class.inactiva]="a !== activo()"
            [attr.aria-current]="a === activo() ? 'step' : null"
          >
            {{ NOMBRES[a] | t }}
          </li>
        }
      </ol>
    } @else {
      <nav class="pestanas" [attr.aria-label]="'competicion.apartados' | t">
        @for (a of apartados(); track a) {
          <button
            type="button"
            class="pestana"
            [class.actual]="a === activo()"
            [attr.aria-current]="a === activo() ? 'page' : null"
            (click)="elegido.emit(a)"
          >
            {{ NOMBRES[a] | t }}
          </button>
        }
      </nav>
    }
  `,
  styleUrl: './navegacion-competicion.component.css',
})
export class NavegacionCompeticionComponent {
  readonly estado = input.required<EstadoCompeticion>();
  readonly individual = input(false);
  readonly activo = input.required<Apartado>();
  readonly elegido = output<Apartado>();

  protected readonly NOMBRES = NOMBRES;
  protected readonly apartados = computed(() => apartadosDe(this.estado(), this.individual()));

  private readonly anfitrion = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    // Tras pintar, la pestaña activa se lleva a la vista dentro de la fila con desplazamiento (D6).
    // `scrollIntoView` puede no existir (jsdom): por eso el `?.`.
    afterRenderEffect(() => {
      this.activo();
      this.estado();
      const activa = this.anfitrion.nativeElement.querySelector<HTMLElement>('nav [aria-current="page"]');
      activa?.scrollIntoView?.({ block: 'nearest', inline: 'nearest' });
    });
  }
}
