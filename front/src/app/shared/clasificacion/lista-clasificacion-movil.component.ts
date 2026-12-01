import { Component, inject, input } from '@angular/core';
import { FilaParticipante } from '../../core/api/modelos';
import { TraduccionService } from '../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Lista de la clasificación del móvil (spec 010, RF7 y RF8; compartida con la página pública, spec 011, P15).
 * Ninguna fila es pulsable. `propioId` resalta la fila del propio equipo con "Vós" / "Ti"; la página pública
 * pasa `null` y no resalta ninguna (D3). Con la lista vacía, el texto de categoría vacía (RF10).
 * La lista se repinta con `track f.equipoId`: se conservan el desplazamiento y el foco entre relecturas.
 */
@Component({
  selector: 'app-lista-clasificacion-movil',
  imports: [TraducirPipe],
  template: `
    @if (filas().length === 0) {
      <p class="suave">{{ (individual() ? 'clasificacion.vacia_individual' : 'clasificacion.vacia') | t }}</p>
    } @else {
      <ol class="clasificacion-movil">
        @for (f of filas(); track f.equipoId) {
          <li
            class="tarjeta fila"
            [class.fila-propia]="esPropia(f)"
            [attr.aria-label]="esPropia(f) ? nombreAccesible(f) : null"
          >
            <span
              class="posicion"
              [attr.aria-label]="f.empate ? ('clasificacion.posicion_empate_accesible' | t: { n: f.posicion }) : null"
              >{{ 'clasificacion.posicion' | t: { n: f.posicion } }}</span
            >
            <span class="nombre">{{ f.nombre }}</span>
            @if (esPropia(f)) {
              <span class="suave propia">{{ (individual() ? 'participante.ti' : 'participante.vos') | t }}</span>
            }
            <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: f.puntos } }}</span>
          </li>
        }
      </ol>
    }
  `,
  styleUrl: './lista-clasificacion-movil.component.css',
})
export class ListaClasificacionMovilComponent {
  private readonly traduccion = inject(TraduccionService);

  readonly filas = input.required<FilaParticipante[]>();
  /** Id del equipo propio (participante) o `null` (página pública: ninguna fila resaltada). */
  readonly propioId = input<number | null>(null);
  readonly individual = input(false);

  protected esPropia(f: FilaParticipante): boolean {
    const propio = this.propioId();
    return propio !== null && f.equipoId === propio;
  }

  /** "Rocainómanas, Vós" (D24 de la 010): el nombre accesible de la fila propia. */
  protected nombreAccesible(f: FilaParticipante): string {
    return this.traduccion.t('participante.fila_propia', {
      nome: f.nombre,
      vos: this.traduccion.t(this.individual() ? 'participante.ti' : 'participante.vos'),
    });
  }
}
