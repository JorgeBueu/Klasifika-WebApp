import { Component, computed, effect, ElementRef, input, signal, viewChild } from '@angular/core';
import { TALLAS } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { ResumenCamisetas } from './filtros-parejas';

/**
 * Botón "Camisetas (N)" y su ventana modal (spec 007, V5, RF8 a RF11): cuántas camisetas hay de
 * cada talla. Es de PRESENTACIÓN: recibe el resumen ya calculado y solo guarda si la ventana está
 * abierta. El contenido solo existe mientras está abierta. Pinta dos tablas (horizontal y vertical) y el CSS enseña solo una (corte en 600 px).
 * Usa el <dialog> nativo como DialogoConfirmacionComponent: showModal() da el fondo oscurecido y
 * el foco atrapado dentro.
 */
@Component({
  selector: 'app-resumen-camisetas',
  imports: [TraducirPipe],
  template: `
    <button #apertura type="button" class="boton sin-salto" (click)="abierto.set(true)">
      {{ 'camisetas.boton' | t: { n: resumen().total } }}
    </button>
    <dialog #dialogo class="dialogo" aria-labelledby="titulo-camisetas" (cancel)="alPulsarEsc($event)">
      @if (abierto()) {
        <header class="cabecera-dialogo">
          <h2 id="titulo-camisetas">{{ 'camisetas.titulo' | t }}</h2>
        </header>
        <table class="tabla-horizontal">
          <tbody>
            <tr>
              <th scope="row">{{ 'camisetas.col.talla' | t }}</th>
              @for (f of filas(); track f.etiqueta) {
                <th scope="col">{{ f.texto ? (f.etiqueta | t) : f.etiqueta }}</th>
              }
            </tr>
            <tr>
              <th scope="row">{{ 'camisetas.col.participantes' | t }}</th>
              @for (f of filas(); track f.etiqueta) {
                <td [class.total]="f.total">{{ f.cantidad }}</td>
              }
            </tr>
          </tbody>
        </table>
        <table class="tabla-vertical">
          <thead>
            <tr>
              <th scope="col">{{ 'camisetas.col.talla' | t }}</th>
              <th scope="col">{{ 'camisetas.col.participantes' | t }}</th>
            </tr>
          </thead>
          <tbody>
            @for (f of filas(); track f.etiqueta) {
              <tr [class.total]="f.total">
                <th scope="row">{{ f.texto ? (f.etiqueta | t) : f.etiqueta }}</th>
                <td>{{ f.cantidad }}</td>
              </tr>
            }
          </tbody>
        </table>
        <div class="botones pie">
          <button type="button" class="boton secundario" (click)="pechar()">{{ 'camisetas.pechar' | t }}</button>
        </div>
      }
    </dialog>
  `,
  styleUrl: './resumen-camisetas.component.css',
})
export class ResumenCamisetasComponent {
  readonly resumen = input.required<ResumenCamisetas>();
  /** Empieza cerrada; que cambie el resumen no la cierra (RF10). */
  protected readonly abierto = signal(false);

  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dialogo');
  private readonly apertura = viewChild.required<ElementRef<HTMLButtonElement>>('apertura');

  constructor() {
    // Sincroniza el <dialog> nativo con la señal `abierto`.
    effect(() => {
      const el = this.dialogo().nativeElement;
      if (this.abierto() && !el.open) {
        el.showModal();
      } else if (!this.abierto() && el.open) {
        el.close();
      }
    });
  }

  /** Cierra la ventana y devuelve el foco al botón "Camisetas" (RF8). */
  protected pechar(): void {
    this.abierto.set(false);
    this.dialogo().nativeElement.close();
    this.apertura().nativeElement.focus();
  }

  /** Escape dispara `cancel`: se cierra con nuestra lógica para devolver el foco. */
  protected alPulsarEsc(evento: Event): void {
    evento.preventDefault();
    this.pechar();
  }

  /**
   * Las filas de la tabla, en orden: XS a XXL, "Sen talla" y "Total". `texto` indica que la
   * etiqueta es una clave del catálogo; las tallas son códigos y se pintan tal cual.
   */
  protected readonly filas = computed(() => {
    const r = this.resumen();
    return [
      ...TALLAS.map((t) => ({ etiqueta: t as string, texto: false, cantidad: r.porTalla[t], total: false })),
      { etiqueta: 'camisetas.sen_talla', texto: true, cantidad: r.senTalla, total: false },
      { etiqueta: 'camisetas.total', texto: true, cantidad: r.total, total: true },
    ];
  });
}
