import { Component, input } from '@angular/core';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';

/** Secuencia de estados (RF17 de la 001). Solo se avanza hacia la derecha. */
const SECUENCIA: EstadoCompeticion[] = ['BORRADOR', 'INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'];

/**
 * Los 4 pasos con el actual resaltado. Es solo presentación: no tiene botones ni hace
 * peticiones (RF10, RF15, RF16). "Empezar" y "Finalizar" son botones de la pantalla.
 */
@Component({
  selector: 'app-barra-estados',
  imports: [TraducirPipe],
  template: `
    <div class="pasos">
      @for (e of secuencia; track e; let i = $index) {
        <div class="paso" [class.actual]="e === estado()">{{ i + 1 }} · {{ 'estado.' + e | t }}</div>
      }
    </div>
  `,
  styleUrl: './barra-estados.component.css',
})
export class BarraEstadosComponent {
  readonly estado = input.required<EstadoCompeticion>();
  protected readonly secuencia = SECUENCIA;
}
