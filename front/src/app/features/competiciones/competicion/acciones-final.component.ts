import { Component, input, output } from '@angular/core';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { Apartado } from './apartados';

/**
 * Botones del final del formulario o de los monitores (V-3, RF7, RF9, RF13), de presentación.
 * El contenedor la pone justo después de `<app-formulario-configuracion>` (así quedan después de
 * las categorías) o de `<app-monitores>`. Es un bloque normal, sin `position`: no flota ni tapa nada.
 *
 *  - BORRADOR, paso 1: "Gardar borrador" (izquierda) y "Seguinte" (derecha, principal).
 *  - BORRADOR, paso 2: "Anterior".
 *  - INSCRIPCION_ABIERTA, "Datos básicos": "Gardar" (derecha, principal).
 *  - En el resto no pinta nada.
 */
@Component({
  selector: 'app-acciones-final',
  imports: [TraducirPipe],
  template: `
    @if (estado() === 'BORRADOR' || (estado() === 'INSCRIPCION_ABIERTA' && apartado() === 'datos-basicos')) {
      <div class="acciones">
        <div class="izquierda">
          @if (estado() === 'BORRADOR') {
            @if (apartado() === 'paso-1') {
              <button type="button" class="boton secundario" [disabled]="enviando()" (click)="gardarBorrador.emit()">
                {{ 'competicion.gardar_borrador' | t }}
              </button>
            } @else {
              <button type="button" class="boton secundario" [disabled]="enviando()" (click)="anterior.emit()">
                {{ 'competicion.anterior' | t }}
              </button>
            }
          }
        </div>
        <div class="derecha">
          @if (estado() === 'BORRADOR') {
            @if (apartado() === 'paso-1') {
              <button type="button" class="boton" [disabled]="enviando()" (click)="seguinte.emit()">
                {{ 'competicion.seguinte' | t }}
              </button>
            }
          } @else {
            <button type="button" class="boton" [disabled]="enviando()" (click)="gardar.emit()">
              {{ 'competicion.gardar' | t }}
            </button>
          }
        </div>
      </div>
    }
  `,
  styleUrl: './acciones-final.component.css',
})
export class AccionesFinalComponent {
  readonly estado = input.required<EstadoCompeticion>();
  readonly apartado = input.required<Apartado>();
  /** Mientras se envía una acción, todos los botones se desactivan. */
  readonly enviando = input(false);

  readonly gardarBorrador = output<void>();
  readonly seguinte = output<void>();
  readonly anterior = output<void>();
  readonly gardar = output<void>();
}
