import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/** La sesión ya no vale (p. ej. entró en otro móvil): explica y lleva a escribir el código (RF29). */
@Component({
  selector: 'app-sesion-non-valida',
  imports: [RouterLink, TraducirPipe],
  template: `
    <div class="tarjeta">
      <p class="texto">{{ 'sesion.non_valida' | t }}</p>
      <a class="boton" routerLink="/entrar">{{ 'sesion.non_valida.boton' | t }}</a>
    </div>
  `,
  styleUrl: './sesion-non-valida.component.css',
})
export class SesionNonValidaComponent {}
