import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Marco de las pantallas del monitor (móvil, RF9, RF24): cabecera con su nombre y "Pechar sesión"
 * y, debajo, la pantalla de la ruta. Reutiliza los estilos de `.area-participante` (styles.css).
 * Cerrar sesión borra el token en el cliente y lleva a /acceso (RF12 de la 001).
 */
@Component({
  selector: 'app-marco-monitor',
  imports: [RouterOutlet, TraducirPipe],
  template: `
    <div class="area-participante">
      <header class="cabecera">
        <span class="nombre">{{ auth.nombreCompleto() }}</span>
        <button type="button" class="pechar" (click)="auth.logout()">{{ 'monitor.pechar_sesion' | t }}</button>
      </header>
      <main class="contenido">
        <router-outlet />
      </main>
      <footer class="marca pie">{{ 'marca.inicio' | t }}<span>{{ 'marca.fin' | t }}</span></footer>
    </div>
  `,
  styleUrl: './marco-monitor.component.css',
})
export class MarcoMonitorComponent {
  protected readonly auth = inject(AuthService);
}
