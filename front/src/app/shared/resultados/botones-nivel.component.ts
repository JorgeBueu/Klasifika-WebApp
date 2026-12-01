import { Component, computed, inject, input, output } from '@angular/core';
import { PuntuacionDto } from '../../core/api/modelos';
import { TraduccionService } from '../../core/i18n/traduccion.service';
import {
  ariaIntentos,
  nombreCortoNivel,
  textoIntentos,
} from '../../features/competiciones/competicion/niveles';
import { repartirEnFilas } from './botones-nivel.util';

/**
 * Botones de nivel (RF37, RF11): en píldoras, sin puntos y en filas de hasta 3 (RF13). En modo
 * `nivel` (organizador y monitor) dicen "1.º", "Zona 2", "Sen zona"; en modo `intentos` ("Bloques"
 * del participante) dicen "1", "2", "3+" y llevan `aria-label` ("3 ou máis intentos", RF14).
 * Es de presentación: no llama al servidor, solo pinta y emite la etiqueta del botón pulsado
 * (`elegido`). El nivel marcado lleva `aria-pressed="true"`. Los botones miden al menos 44 px.
 */
@Component({
  selector: 'app-botones-nivel',
  template: `
    <div class="niveles" role="group" [attr.aria-label]="etiquetaGrupo()">
      @for (fila of filas(); track $index) {
        <div class="fila">
          @for (n of fila; track n.etiqueta) {
            <button
              type="button"
              class="nivel"
              [attr.aria-label]="aria(n)"
              [class.marcado]="n.etiqueta === marcado()"
              [attr.aria-pressed]="n.etiqueta === marcado()"
              [disabled]="desactivado()"
              (click)="elegido.emit(n.etiqueta)"
            >
              {{ texto(n) }}
            </button>
          }
        </div>
      }
    </div>
  `,
  styleUrl: './botones-nivel.component.css',
})
export class BotonesNivelComponent {
  /** Niveles del tipo de prueba (bloque o vía) visibles en la competición, en su orden. */
  readonly niveles = input.required<PuntuacionDto[]>();
  /** Intentos que puntúan: decide el nombre corto del último nivel de un bloque ("3.º+"). */
  readonly numIntentos = input.required<number>();
  /** Etiqueta del nivel registrado, o null. */
  readonly marcado = input<string | null>(null);
  readonly desactivado = input(false);
  /** `nivel` (por defecto): "1.º", "Zona 2"... `intentos`: "1", "2", "3+" con etiqueta accesible. */
  readonly modo = input<'nivel' | 'intentos'>('nivel');
  /** Etiqueta accesible del grupo de botones (opcional). */
  readonly etiquetaGrupo = input<string | null>(null);
  /** Etiqueta del botón pulsado (`BLOQUE_INTENTO_2`, `VIA_SIN_ZONA`...). */
  readonly elegido = output<string>();

  private readonly traduccion = inject(TraduccionService);

  protected readonly filas = computed(() => repartirEnFilas(this.niveles()));

  private readonly t = (clave: string, params?: Record<string, string | number>) =>
    this.traduccion.t(clave, params);

  protected texto(nivel: PuntuacionDto): string {
    return this.modo() === 'intentos'
      ? textoIntentos(nivel.etiqueta, this.numIntentos(), this.t)
      : nombreCortoNivel(nivel.etiqueta, this.numIntentos(), this.t);
  }

  protected aria(nivel: PuntuacionDto): string | null {
    return this.modo() === 'intentos' ? ariaIntentos(nivel.etiqueta, this.numIntentos(), this.t) : null;
  }
}
