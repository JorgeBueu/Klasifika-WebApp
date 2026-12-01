import { Component, computed, input, output } from '@angular/core';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { EstadoFiltro, FiltrosParejas, OpcionCategoria, ResumenCamisetas } from './filtros-parejas';
import { ResumenCamisetasComponent } from './resumen-camisetas.component';

/** Una opción del desplegable "Estado:": el valor del `<option>` y la clave de su texto. */
interface OpcionEstado {
  valor: EstadoFiltro | '';
  texto: string;
}

/**
 * Fila de herramientas de la lista de parejas (spec 007 v2 y v3, V2 a V4, W1 a W4, RF1 a RF5, RF11):
 * desplegables "Categoría:" y "Estado:", "Quitar filtros", botón "Camisetas" y buscador.
 * Es de PRESENTACIÓN: recibe todo hecho y emite los cambios; su estado vive en ParejasComponent.
 * Todas las piezas son hijos directos del host, para poder recolocarlas con `grid-row`/`grid-column` en el móvil.
 */
@Component({
  selector: 'app-herramientas-parejas',
  imports: [TraducirPipe, ResumenCamisetasComponent],
  template: `
    @if (hayEquipos()) {
      <div class="selectores">
        @if (categorias().length > 2) {
          <label>
            {{ 'filtros.categoria' | t }}
            <select (change)="elegirCategoria($event)">
              @for (op of categorias(); track op.id) {
                <option [value]="op.id === null ? '' : op.id" [selected]="filtros().categoriaId === op.id">
                  {{ op.id === null ? ('filtros.todas' | t) : op.nombre }}
                </option>
              }
            </select>
          </label>
        }
        <label>
          {{ 'filtros.estado' | t }}
          <select (change)="elegirEstado($event)">
            @for (op of opcionesEstado(); track op.valor) {
              <option [value]="op.valor" [selected]="(filtros().estado ?? '') === op.valor">{{ op.texto | t }}</option>
            }
          </select>
        </label>
      </div>
    }
    @if (conFiltros()) {
      <button type="button" class="enlace quitar" (click)="quitar.emit()">{{ 'filtros.quitar' | t }}</button>
    }
    <app-resumen-camisetas [resumen]="resumen()" />
    <input
      class="filtro"
      type="text"
      autocomplete="off"
      [placeholder]="(individual() ? 'individual.filtro' : 'parellas.filtro') | t"
      [attr.aria-label]="(individual() ? 'individual.filtro' : 'parellas.filtro') | t"
      [value]="busqueda()"
      (input)="alEscribir($event)"
    />
  `,
  styleUrl: './herramientas-parejas.component.css',
})
export class HerramientasParejasComponent {
  /** Hay algún filtro o texto en el buscador (y al menos un equipo): sale "Quitar filtros". */
  readonly conFiltros = input.required<boolean>();
  /** Sin equipos no se pintan los desplegables (V11). */
  readonly hayEquipos = input.required<boolean>();
  /** "Todas" (id null) y una opción por categoría, sin números (`opcionesCategoria`). */
  readonly categorias = input.required<OpcionCategoria[]>();
  readonly filtros = input.required<FiltrosParejas>();
  readonly busqueda = input.required<string>();
  /** En individual no hay "Con prazas libres" y el estado se llama "Entrou · Pendente". */
  readonly individual = input.required<boolean>();
  readonly resumen = input.required<ResumenCamisetas>();

  /** Siempre emite el objeto de filtros completo. */
  readonly filtrosCambiados = output<FiltrosParejas>();
  readonly busquedaCambiada = output<string>();
  readonly quitar = output<void>();

  protected readonly opcionesEstado = computed<OpcionEstado[]>(() =>
    this.individual()
      ? [
          { valor: '', texto: 'filtros.todos' },
          { valor: 'COMPLETA', texto: 'individual.estado.entrou' },
          { valor: 'CON_PRAZAS', texto: 'individual.estado.pendente' },
          { valor: 'FALTA_TALLA', texto: 'filtros.falta_talla' },
        ]
      : [
          { valor: '', texto: 'filtros.todos' },
          { valor: 'COMPLETA', texto: 'parellas.filtro.completas' },
          { valor: 'CON_PRAZAS', texto: 'parellas.filtro.con_prazas' },
          { valor: 'FALTA_TALLA', texto: 'filtros.falta_talla' },
        ],
  );

  /** Valor '' = "Todas"; si no, el id de la categoría. */
  protected elegirCategoria(evento: Event): void {
    const valor = (evento.target as HTMLSelectElement).value;
    this.filtrosCambiados.emit({ ...this.filtros(), categoriaId: valor === '' ? null : Number(valor) });
  }

  /** Valor '' = "Todos"; si no, el estado. */
  protected elegirEstado(evento: Event): void {
    const valor = (evento.target as HTMLSelectElement).value;
    this.filtrosCambiados.emit({ ...this.filtros(), estado: valor === '' ? null : (valor as EstadoFiltro) });
  }

  protected alEscribir(evento: Event): void {
    this.busquedaCambiada.emit((evento.target as HTMLInputElement).value);
  }
}
