import { Component } from '@angular/core';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { MarcaEstadoComponent } from './marca-estado.component';

/** La competición terminó: marca "Finalizada" y texto, sin botón para volver a entrar (RF9, RF29 de la 002). */
@Component({
  selector: 'app-competicion-rematada',
  imports: [TraducirPipe, MarcaEstadoComponent],
  template: `
    <div class="tarjeta alinear-inicio">
      <app-marca-estado estado="FINALIZADA" />
      <p class="texto">{{ 'rematada.texto' | t }}</p>
    </div>
  `,
  styleUrl: './competicion-rematada.component.css',
})
export class CompeticionRematadaComponent {}
