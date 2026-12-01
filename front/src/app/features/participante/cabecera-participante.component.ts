import { Component, inject } from '@angular/core';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';

/**
 * Cabecera fija: nombre grande a la izquierda y, a la derecha, etiqueta con el equipo (o la competición en individual)
 * (RF8, RF42). Sin marca de estado. Lee el signal de la sesión, así que cambia sola; sin sesión no pinta nada.
 * `position: sticky` en el propio elemento: se queda arriba al desplazarse.
 */
@Component({
  selector: 'app-cabecera-participante',
  imports: [TraducirPipe],
  template: `
    @if (sesion.sesion(); as s) {
      <header class="cabecera" [attr.aria-label]="'cabeceira.aria' | t">
        <p class="nome">{{ s.nombre }}</p>
        <span class="equipo">{{ s.individual ? s.competicionNombre : s.equipoNombre }}</span>
      </header>
    }
  `,
  styleUrl: './cabecera-participante.component.css',
})
export class CabeceraParticipanteComponent {
  protected readonly sesion = inject(SesionParticipanteService);
}
