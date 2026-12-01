import { Component, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { CompeticionesService } from '../../../core/api/competiciones.service';
import { extraerCodigos } from '../../../core/api/errores';
import { CategoriaDto, CompeticionDetalle } from '../../../core/api/modelos';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { clasificarRechazo } from './competicion.util';

/**
 * Categorías como "chips" (RF22): añadir, renombrar en línea y eliminar.
 * Las operaciones de categoría devuelven la categoría (o nada), no la competición entera,
 * así que aquí se construye el detalle nuevo y se emite hacia el padre.
 *
 * Solo se muestra donde se puede configurar (BORRADOR y "Editar competición"), así que ya no
 * tiene modo de solo lectura. Los rechazos que no son "de datos" (la competición ya empezó o
 * ya no existe, RF13) no se pintan aquí: se emiten en `rechazado` y los resuelve el contenedor.
 */
@Component({
  selector: 'app-categorias',
  imports: [ReactiveFormsModule, TraducirPipe, MensajesErrorComponent],
  template: `
    <section class="tarjeta">
      <h2>{{ 'config.categorias.titulo' | t }}</h2>
      <div class="chips">
        @for (c of detalle().categorias; track c.id) {
          @if (editandoId() === c.id) {
            <form class="edicion" [formGroup]="formEdicion" (ngSubmit)="guardarNombre(c)">
              <input type="text" formControlName="nombre" [attr.aria-label]="'config.categorias.renomear' | t" />
              <button type="submit" class="mini" [disabled]="enviando()">
                {{ 'comun.gardar' | t }}
              </button>
              <button type="button" class="mini" (click)="editandoId.set(null)">
                {{ 'comun.cancelar' | t }}
              </button>
            </form>
          } @else {
            <span class="chip">
              {{ c.nombre }}
              <button
                type="button"
                class="icono"
                [disabled]="enviando()"
                [attr.aria-label]="traduccion.t('config.categorias.renomear') + ' ' + c.nombre"
                (click)="empezarEdicion(c)"
              >
                {{ 'config.categorias.simbolo.renomear' | t }}
              </button>
              <button
                type="button"
                class="icono"
                [disabled]="enviando()"
                [attr.aria-label]="traduccion.t('config.categorias.eliminar') + ' ' + c.nombre"
                (click)="eliminar(c)"
              >
                {{ 'config.categorias.simbolo.eliminar' | t }}
              </button>
            </span>
          }
        }
      </div>
      <form class="nueva" [formGroup]="formNueva" (ngSubmit)="anadir()">
        <input type="text" formControlName="nombre" [placeholder]="'config.categorias.nova' | t" />
        <button type="submit" class="engadir" [disabled]="enviando()">
          {{ 'config.categorias.engadir' | t }}
        </button>
      </form>
      <app-mensajes-error [codigos]="codigos()" [individual]="individual()" />
    </section>
  `,
  styleUrl: './categorias.component.css',
})
export class CategoriasComponent {
  readonly detalle = input.required<CompeticionDetalle>();
  /** En individual, CATEGORIA_CON_EQUIPOS dice "participantes" (D13). */
  readonly individual = input(false);
  readonly actualizado = output<CompeticionDetalle>();
  readonly rechazado = output<string[]>();

  private readonly servicio = inject(CompeticionesService);
  protected readonly traduccion = inject(TraduccionService);

  protected readonly codigos = signal<string[]>([]);
  protected readonly enviando = signal(false);
  /** Id de la categoría que se está renombrando; null si ninguna. */
  protected readonly editandoId = signal<number | null>(null);

  // OJO: (ngSubmit) solo lo emite FormGroupDirective, es decir, un <form [formGroup]>.
  // Sin [formGroup] el navegador haría su submit nativo y recargaría la página.
  protected readonly formNueva = new FormGroup({
    nombre: new FormControl('', { nonNullable: true }),
  });
  protected readonly formEdicion = new FormGroup({
    nombre: new FormControl('', { nonNullable: true }),
  });

  protected empezarEdicion(c: CategoriaDto): void {
    this.formEdicion.setValue({ nombre: c.nombre });
    this.editandoId.set(c.id);
  }

  protected anadir(): void {
    this.ejecutar(this.servicio.crearCategoria(this.detalle().id, this.formNueva.getRawValue().nombre), (cat) => {
      this.formNueva.reset({ nombre: '' });
      return [...this.detalle().categorias, cat];
    });
  }

  protected guardarNombre(c: CategoriaDto): void {
    this.ejecutar(
      this.servicio.renombrarCategoria(this.detalle().id, c.id, this.formEdicion.getRawValue().nombre),
      (cat) => {
        this.editandoId.set(null);
        return this.detalle().categorias.map((x) => (x.id === cat.id ? cat : x));
      },
    );
  }

  protected eliminar(c: CategoriaDto): void {
    this.ejecutar(this.servicio.eliminarCategoria(this.detalle().id, c.id), () =>
      this.detalle().categorias.filter((x) => x.id !== c.id),
    );
  }

  /** Lógica común: llama al servidor y, si va bien, emite el detalle con la lista nueva. */
  private ejecutar<T>(
    peticion: Observable<T>,
    nuevaLista: (respuesta: T) => CategoriaDto[],
  ): void {
    this.enviando.set(true);
    this.codigos.set([]);
    peticion.subscribe({
      next: (respuesta) => {
        this.enviando.set(false);
        this.actualizado.emit({ ...this.detalle(), categorias: nuevaLista(respuesta) });
      },
      error: (err) => {
        const codigos = extraerCodigos(err);
        this.enviando.set(false);
        if (clasificarRechazo(codigos) !== 'datos') {
          this.rechazado.emit(codigos);
          return;
        }
        // Los campos conservan lo escrito (RF38).
        this.codigos.set(codigos);
      },
    });
  }
}
