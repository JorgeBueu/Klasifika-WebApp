import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { CabeceraParticipanteComponent } from './cabecera-participante.component';

/**
 * Marco de todas las pantallas del participante (móvil): cabecera fija (RF42) y, debajo, la
 * pantalla de la ruta. Los estilos de `.area-participante` están en styles.css.
 */
@Component({
  selector: 'app-marco-participante',
  imports: [RouterOutlet, CabeceraParticipanteComponent, TraducirPipe],
  template: `
    <div class="area-participante">
      <app-cabecera-participante />
      <main class="contenido">
        <router-outlet />
      </main>
      <footer class="marca pie">{{ 'marca.inicio' | t }}<span>{{ 'marca.fin' | t }}</span></footer>
    </div>
  `,
})
export class MarcoParticipanteComponent {}
