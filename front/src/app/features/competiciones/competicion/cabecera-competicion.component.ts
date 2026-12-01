import { Component, input } from '@angular/core';
import { CompeticionDetalle } from '../../../core/api/modelos';
import { formatearData } from '../../../core/fecha/fecha-madrid';
import { BarraEstadosComponent } from './barra-estados.component';

/** Cabecera de la pantalla de la competición: nombre, fecha del evento y barra de estados (RF10, RF15, RF16). */
@Component({
  selector: 'app-cabecera-competicion',
  imports: [BarraEstadosComponent],
  template: `
    <header>
      <h1>{{ detalle().nombre }}</h1>
      <p class="fecha">{{ fecha() }}</p>
      <app-barra-estados [estado]="detalle().estado" />
    </header>
  `,
  styleUrl: './cabecera-competicion.component.css',
})
export class CabeceraCompeticionComponent {
  readonly detalle = input.required<CompeticionDetalle>();
  protected fecha(): string {
    return formatearData(this.detalle().fechaEvento);
  }
}
