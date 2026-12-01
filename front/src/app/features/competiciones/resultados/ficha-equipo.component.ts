import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, input, output } from '@angular/core';
import { FichaEquipo, PruebaResultados } from '../../../core/api/modelos';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { nombreNivel } from '../competicion/niveles';

/**
 * Ficha de un equipo (o persona, en individual) para el organizador (spec 009, RF10 a RF13).
 *  - Una sola cabecera: nombre, categoría, posición, "Empate", "Puntos totais" y, dentro, el resumen
 *    por persona en líneas (en una columna, para que no parezca el encabezado de las columnas de abajo).
 *  - Debajo, dos columnas "Bloques" y "Vías" con una tarjeta por prueba y una fila por integrante.
 *  - Con `editable` (EN_CURSO) la tarjeta entera es un botón; en FINALIZADA es un bloque sin rol ni foco.
 * Es de presentación: pulsar una tarjeta emite `elegida` y el contenedor abre su edición.
 */
@Component({
  selector: 'app-ficha-equipo',
  imports: [TraducirPipe, NgTemplateOutlet],
  template: `
    <section class="tarjeta cabecera-ficha">
      <div class="principal">
        <h2>{{ ficha().equipoNombre }}</h2>
        <span class="etiqueta categoria">{{ ficha().categoriaNombre }}</span>
        <div class="datos">
          <span class="posicion">
            {{ 'ficha.posicion' | t: { n: ficha().posicion } }}
          </span>
          <span class="total-fila">
            {{ 'ficha.puntos_totais' | t }}
            @if (ficha().empate) {
              <span class="empate">{{ 'clasificacion.empate' | t }}</span>
            }
            <span class="etiqueta total grande">{{ 'puntos.pts' | t: { puntos: ficha().puntos } }}</span>
          </span>
        </div>
      </div>
      <ul class="personas">
        @for (p of ficha().personas; track p.participanteId) {
          <li>
            @if (individual()) {
              <span>
                {{ 'ficha.bloques' | t: { n: p.bloquesHechos, m: p.totalBloques } }} ·
                {{ 'ficha.vias' | t: { n: p.viasHechas, m: p.totalVias } }}
              </span>
            } @else {
              <strong class="persona">{{ p.nombre }}</strong>
              <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: p.puntos } }}</span>
              <span>{{ 'ficha.bloques' | t: { n: p.bloquesHechos, m: p.totalBloques } }}</span>
              <span>{{ 'ficha.vias' | t: { n: p.viasHechas, m: p.totalVias } }}</span>
            }
          </li>
        }
      </ul>
    </section>

    <div class="columnas">
      <section>
        <h3>{{ 'puntos.bloques' | t }}</h3>
        @for (p of bloques(); track p.pruebaId) {
          <ng-container [ngTemplateOutlet]="tarjeta" [ngTemplateOutletContext]="{ $implicit: p }" />
        } @empty {
          <p class="suave">{{ 'participante.sen_bloques' | t }}</p>
        }
      </section>
      <section>
        <h3>{{ 'puntos.vias' | t }}</h3>
        @for (p of vias(); track p.pruebaId) {
          <ng-container [ngTemplateOutlet]="tarjeta" [ngTemplateOutletContext]="{ $implicit: p }" />
        } @empty {
          <p class="suave">{{ 'participante.sen_vias' | t }}</p>
        }
      </section>
    </div>

    <ng-template #tarjeta let-p>
      @if (editable()) {
        <button
          type="button"
          class="tarjeta prueba pulsable prueba-boton"
          [attr.data-prueba]="p.pruebaId"
          [attr.aria-label]="'ficha.editar_proba' | t: { proba: nombrePrueba(p) }"
          (click)="elegida.emit(p.pruebaId)"
        >
          <ng-container [ngTemplateOutlet]="contenido" [ngTemplateOutletContext]="{ $implicit: p }" />
        </button>
      } @else {
        <div class="tarjeta prueba" [attr.data-prueba]="p.pruebaId">
          <ng-container [ngTemplateOutlet]="contenido" [ngTemplateOutletContext]="{ $implicit: p }" />
        </div>
      }
    </ng-template>

    <ng-template #contenido let-p>
      <span class="numero">{{ nombrePrueba(p) }}</span>
      <span class="filas">
        @for (i of p.integrantes; track i.participanteId) {
          <span class="fila">
            @if (!individual()) {
              <span class="quien">{{ i.nombre }}</span>
            }
            @if (i.etiqueta === null) {
              <span class="nivel"></span>
              <span class="etiqueta pendente">{{ 'vias.sen_rexistrar' | t }}</span>
            } @else {
              <span class="nivel">{{ nombreDeNivel(i.etiqueta) }}</span>
              <span class="etiqueta hecha">{{ 'puntos.mais' | t: { puntos: i.puntos ?? 0 } }}</span>
            }
          </span>
        }
      </span>
    </ng-template>
  `,
  styleUrl: './ficha-equipo.component.css',
})
export class FichaEquipoComponent {
  readonly ficha = input.required<FichaEquipo>();
  /** Competición individual: sin nombres en las filas ni en el resumen (D19). */
  readonly individual = input(false);
  /** Solo en EN_CURSO las tarjetas se pueden pulsar para editar (RF13). */
  readonly editable = input(false);
  /** El id de la prueba tocada, para editarla. */
  readonly elegida = output<number>();

  private readonly traduccion = inject(TraduccionService);

  protected readonly bloques = computed(() => this.ficha().pruebas.filter((p) => p.tipo === 'BLOQUE'));
  protected readonly vias = computed(() => this.ficha().pruebas.filter((p) => p.tipo === 'VIA'));

  protected nombrePrueba(p: PruebaResultados): string {
    return this.traduccion.t(p.tipo === 'VIA' ? 'prueba.via' : 'prueba.bloque', { n: p.numero });
  }

  /** "1.º intento", "Zona 2", "Sen zona": los nombres completos de la 004 (RF37), en gris en la tarjeta. */
  protected nombreDeNivel(etiqueta: string): string {
    return nombreNivel(etiqueta, this.ficha().numIntentos, (c, params) => this.traduccion.t(c, params));
  }
}
