import { Component, input, output } from '@angular/core';
import { EquipoBuscado } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Buscador de equipos o personas del monitor y del organizador (RF25, RF32). Es de presentación:
 * no llama al servidor. Avisa de lo que se escribe (`buscar`) y del resultado elegido (`elegido`);
 * quien lo usa hace la petición y le devuelve la lista en `equipos` (null = cargando). Solo llegan
 * personas que han entrado (RF15): el servidor ya filtra.
 */
@Component({
  selector: 'app-buscador-equipos',
  imports: [TraducirPipe],
  template: `
    <input
      type="search"
      autocomplete="off"
      [placeholder]="placeholder()"
      [attr.aria-label]="placeholder()"
      (input)="alEscribir($event)"
    />
    @if (equipos(); as lista) {
      @if (lista.length === 0) {
        <p class="suave" role="status">{{ 'buscador.sen_resultados' | t }}</p>
      } @else {
        <ul class="resultados">
          @for (e of lista; track e.equipoId) {
            <li>
              <button type="button" class="equipo" (click)="elegido.emit(e)">
                <strong>{{ e.equipoNombre }}</strong>
                <span class="categoria">{{ e.categoriaNombre }}</span>
                @if (nombres(e); as n) {
                  <span class="integrantes">{{ n }}</span>
                }
              </button>
            </li>
          }
        </ul>
      }
    } @else {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }
  `,
  styleUrl: './buscador-equipos.component.css',
})
export class BuscadorEquiposComponent {
  /** Resultado de la última búsqueda; null mientras carga. */
  readonly equipos = input<EquipoBuscado[] | null>(null);
  /** Texto de ayuda del campo (ya traducido: el buscador no sabe si la competición es individual). */
  readonly placeholder = input('');
  /** El texto escrito, cada vez que cambia. */
  readonly buscar = output<string>();
  readonly elegido = output<EquipoBuscado>();

  protected alEscribir(evento: Event): void {
    this.buscar.emit((evento.target as HTMLInputElement).value);
  }

  /** Nombres de los integrantes; nada si es una persona sola con el mismo nombre que el equipo (individual). */
  protected nombres(e: EquipoBuscado): string {
    if (e.integrantes.length === 1 && e.integrantes[0].nombre === e.equipoNombre) {
      return '';
    }
    return e.integrantes.map((i) => i.nombre).join(', ');
  }
}
