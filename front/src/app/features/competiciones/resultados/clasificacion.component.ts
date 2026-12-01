import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CategoriaClasificacion, FilaClasificacion } from '../../../core/api/modelos';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { filtrarFilas } from './clasificacion.util';

/**
 * Clasificación de una categoría para el organizador (spec 009, RF6 a RF9): título, selector de
 * categoría, buscador y tabla. Es de presentación: no hace llamadas; el contenedor le pasa la
 * categoría elegida y el texto, y recoge lo que el organizador hace (cambiar de categoría, escribir,
 * elegir un equipo). Deja una ranura `[accion-titulo]` a la derecha del título. Los puntos y las posiciones vienen del servidor; solo el filtro es del cliente (RF21).
 */
@Component({
  selector: 'app-clasificacion',
  imports: [TraducirPipe, RouterLink],
  template: `
    <!-- El título y, a su derecha, lo que ponga el contenedor (el interruptor de visibilidad, spec 010, PA2) -->
    <div class="titulo-fila">
      <h2>
        {{ (finalizada() ? 'clasificacion.final' : 'clasificacion.directo') | t: { categoria: categoria().nombre } }}
      </h2>
      <ng-content select="[accion-titulo]" />
    </div>

    <div class="barra">
      @if (categorias().length > 1) {
        <div class="selector" role="group" [attr.aria-label]="'clasificacion.categorias' | t">
          @for (c of categorias(); track c.categoriaId) {
            <button
              type="button"
              [attr.aria-pressed]="c.categoriaId === categoria().categoriaId"
              (click)="categoriaCambiada.emit(c.categoriaId)"
            >
              {{ c.nombre }}
            </button>
          }
        </div>
      }
      <input
        type="search"
        class="buscador"
        [value]="texto()"
        [placeholder]="textoBuscar() | t"
        [attr.aria-label]="textoBuscar() | t"
        (input)="textoCambiado.emit($any($event.target).value)"
      />
    </div>

    <div class="tabla" tabindex="-1">
      @if (categoria().equipos.length === 0) {
        <p class="suave mensaje">{{ (individual() ? 'clasificacion.vacia_individual' : 'clasificacion.vacia') | t }}</p>
      } @else {
        <table class="clasificacion tabla-datos">
          <thead>
            <tr>
              <th class="pos">{{ 'clasificacion.pos' | t }}</th>
              <th>{{ cabeceraNombres() }}</th>
              @if (!individual()) {
                <th>{{ 'clasificacion.integrantes' | t }}</th>
              }
              <th class="puntos">{{ 'clasificacion.puntos' | t }}</th>
              <th class="accion"
                ><span class="oculto">{{ 'clasificacion.accions' | t }}</span></th
              >
            </tr>
          </thead>
          <tbody>
            @for (f of filas(); track f.equipoId) {
              <tr [attr.data-equipo]="f.equipoId" [class.pulsable]="!f.sinNadieDentro" (click)="elegir(f)">
                <td class="pos" [attr.aria-label]="f.empate ? ('clasificacion.posicion_empate_accesible' | t: { n: f.posicion }) : null">
                  {{ 'clasificacion.posicion' | t: { n: f.posicion } }}
                </td>
                <td class="nombre">
                  {{ f.nombre }}
                  @if (individual() && f.sinNadieDentro) {
                    <span class="etiqueta pendente">{{ 'individual.estado.pendente' | t }}</span>
                  }
                </td>
                @if (!individual()) {
                  <td>
                    @if (f.sinNadieDentro) {
                      <span class="suave">{{ 'clasificacion.sen_ninguen' | t }}</span>
                    } @else {
                      {{ nombres(f) }}
                    }
                  </td>
                }
                <td class="puntos">
                  <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: f.puntos } }}</span>
                </td>
                <td class="accion">
                  @if (!f.sinNadieDentro) {
                    <a
                      class="ver-ficha"
                      [routerLink]="['/competiciones', competicionId(), 'resultados', 'equipos', f.equipoId]"
                      (click)="$event.stopPropagation()"
                      >{{ 'clasificacion.ver_ficha' | t }}</a
                    >
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
        @if (filas().length === 0) {
          <p class="suave mensaje">
            {{ (individual() ? 'clasificacion.sen_coincidencias_individual' : 'clasificacion.sen_coincidencias') | t }}
          </p>
        }
      }
    </div>
  `,
  styleUrl: './clasificacion.component.css',
})
export class ClasificacionComponent {
  readonly competicionId = input.required<number>();
  readonly categoria = input.required<CategoriaClasificacion>();
  /** Todas las categorías en el orden de la configuración, para el selector. */
  readonly categorias = input.required<{ categoriaId: number; nombre: string }[]>();
  readonly texto = input('');
  readonly individual = input(false);
  /** Competición FINALIZADA: el título dice "Clasificación final". */
  readonly finalizada = input(false);

  readonly categoriaCambiada = output<number>();
  readonly textoCambiado = output<string>();
  /** Fila pulsada (el clic en "Ver ficha" navega por su enlace y no pasa por aquí). */
  readonly elegido = output<number>();

  private readonly traduccion = inject(TraduccionService);

  /** Las filas de la categoría que cumplen la búsqueda (RF8). */
  protected readonly filas = computed(() => filtrarFilas(this.categoria().equipos, this.texto()));

  protected readonly textoBuscar = computed(() =>
    this.individual() ? 'clasificacion.buscar_individual' : 'clasificacion.buscar',
  );

  /** "Equipos (3)" o, con búsqueda, "Equipos (1 de 3)"; en individual, "Persoas…" (RF9). */
  protected readonly cabeceraNombres = computed(() => {
    const total = this.categoria().equipos.length;
    const n = this.filas().length;
    const base = this.individual() ? 'clasificacion.persoas' : 'clasificacion.equipos';
    // Con la lista filtrada distinta de la completa se usa la forma "N de M"; sin búsqueda, solo "N".
    return n === total && this.texto().trim() === ''
      ? this.traducir(base, { n })
      : this.traducir(base + '_de', { n, m: total });
  });

  private traducir(clave: string, params: Record<string, number>): string {
    return this.traduccion.t(clave, params);
  }

  protected nombres(f: FilaClasificacion): string {
    return f.integrantes.map((i) => i.nombre).join(' · ');
  }

  protected elegir(f: FilaClasificacion): void {
    if (!f.sinNadieDentro) {
      this.elegido.emit(f.equipoId);
    }
  }
}
