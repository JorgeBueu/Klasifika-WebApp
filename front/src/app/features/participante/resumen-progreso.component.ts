import { Component, computed, input } from '@angular/core';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { porcentaje } from './resultados-participante.util';

/**
 * Tarjeta de resumen de "Bloques" y "Vías" (T-6, D39): título, texto "N de M ... feitos", los puntos
 * propios en una etiqueta y una barra de progreso. Es de presentación: recibe los textos ya traducidos.
 * La barra nunca va sola: el texto va al lado y el lector de pantalla lee el mismo valor.
 */
@Component({
  selector: 'app-resumen-progreso',
  imports: [TraducirPipe],
  template: `
    <section class="tarjeta resumen">
      <h2>{{ titulo() }}</h2>
      <div class="fila">
        <p class="feitas">{{ texto() }}</p>
        <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: puntos() } }}</span>
      </div>
      <div
        class="barra"
        role="progressbar"
        aria-valuemin="0"
        [attr.aria-valuemax]="total()"
        [attr.aria-valuenow]="feitas()"
        [attr.aria-valuetext]="texto()"
      >
        <div class="relleno" [style.width.%]="ancho()"></div>
      </div>
    </section>
  `,
  styleUrl: './resumen-progreso.component.css',
})
export class ResumenProgresoComponent {
  readonly titulo = input.required<string>();
  readonly texto = input.required<string>();
  readonly puntos = input.required<number>();
  readonly feitas = input.required<number>();
  readonly total = input.required<number>();

  protected readonly ancho = computed(() => porcentaje(this.feitas(), this.total()));
}
