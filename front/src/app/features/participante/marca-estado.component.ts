import { Component, input } from '@angular/core';
import { EstadoCompeticion } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Marca de estado de la competición para el participante (RF10, D22): solo "Inscrición aberta" (azul) y
 * "Finalizada" (gris). Con cualquier otro estado no pinta nada: en EN_CURSO no hay marca y BORRADOR no se muestra.
 * La clase no es `.marca`, que ya usa el logotipo.
 */
@Component({
  selector: 'app-marca-estado',
  imports: [TraducirPipe],
  template: `
    @if (estado() === 'INSCRIPCION_ABIERTA') {
      <span class="estado-competicion inscricion">{{ 'estado.INSCRIPCION_ABIERTA' | t }}</span>
    } @else if (estado() === 'FINALIZADA') {
      <span class="estado-competicion finalizada">{{ 'estado.FINALIZADA' | t }}</span>
    }
  `,
  styleUrl: './marca-estado.component.css',
})
export class MarcaEstadoComponent {
  readonly estado = input.required<EstadoCompeticion>();
}
