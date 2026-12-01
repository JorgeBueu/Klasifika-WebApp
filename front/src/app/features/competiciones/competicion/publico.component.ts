import { Component, input, output } from '@angular/core';
import { CompeticionDetalle, VisibilidadDto } from '../../../core/api/modelos';
import { PublicacionClasificacionComponent } from '../resultados/publicacion-clasificacion.component';
import { InterruptorClasificacionComponent } from './interruptor-clasificacion.component';
import { LigazonPublicaComponent } from './ligazon-publica.component';

/**
 * Pestaña "Público" del organizador (spec 011, RF35, D72, P26): la visibilidad de la clasificación
 * y las ligazóns públicas, en un solo sitio. Es de presentación: el padre (`CompeticionComponent`)
 * actualiza `detalle` con lo que reenviamos, sin tocar la versión (D43).
 *
 *  - INSCRIPCION_ABIERTA y EN_CURSO: el interruptor "Mostrar clasificación".
 *  - FINALIZADA: "Publicar clasificación" (o "Clasificación publicada"), nunca el interruptor.
 *
 * No existe en BORRADOR (P25), así que no se comprueba aquí.
 */
@Component({
  selector: 'app-publico',
  imports: [InterruptorClasificacionComponent, PublicacionClasificacionComponent, LigazonPublicaComponent],
  template: `
    <section class="tarjeta tarjeta-visibilidade">
      @if (detalle().estado === 'FINALIZADA') {
        <app-publicacion-clasificacion
          [competicionId]="detalle().id"
          [oculta]="detalle().clasificacionOculta"
          (cambiado)="visibilidadCambiada.emit($event)"
          (rechazado)="visibilidadRechazada.emit($event)"
        />
      } @else {
        <app-interruptor-clasificacion
          [competicionId]="detalle().id"
          [oculta]="detalle().clasificacionOculta"
          (cambiado)="visibilidadCambiada.emit($event)"
          (rechazado)="visibilidadRechazada.emit($event)"
        />
      }
    </section>
    <app-ligazon-publica [ligazon]="detalle().ligazonPublica" />
  `,
})
export class PublicoComponent {
  readonly detalle = input.required<CompeticionDetalle>();
  /** El servidor confirmó el interruptor o la publicación: el padre actualiza `clasificacionOculta`. */
  readonly visibilidadCambiada = output<VisibilidadDto>();
  /** Rechazo que no es de datos (competición finalizada o borrada): lo resuelve el padre. */
  readonly visibilidadRechazada = output<string[]>();
}
