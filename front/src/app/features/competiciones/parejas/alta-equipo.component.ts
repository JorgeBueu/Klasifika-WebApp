import { Component, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { extraerCodigos } from '../../../core/api/errores';
import { InscripcionService } from '../../../core/api/inscripcion.service';
import { CategoriaDto, EquipoDto } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';

/**
 * Formulario de alta de un equipo (RF1): nombre + categoría. Hace el POST y avisa al padre
 * con `creado`; si el servidor rechaza, muestra el error y conserva lo escrito.
 */
@Component({
  selector: 'app-alta-equipo',
  imports: [ReactiveFormsModule, TraducirPipe, MensajesErrorComponent],
  template: `
    <form class="alta tarjeta" [formGroup]="form" (ngSubmit)="crear()">
      <h2>{{ clave('alta.titulo') | t }}</h2>
      <div class="campos">
        <label class="campo">
          {{ clave('alta.nome') | t }}
          <input type="text" formControlName="nombre" autocomplete="off" />
        </label>
        <label class="campo">
          {{ clave('alta.categoria') | t }}
          <select formControlName="categoria">
            <option value="">{{ clave('alta.escolle') | t }}</option>
            @for (c of categorias(); track c.id) {
              <option [value]="c.id">{{ c.nombre }}</option>
            }
          </select>
        </label>
        <button type="submit" class="boton" [disabled]="enviando()">
          {{ (enviando() ? clave('alta.creando') : clave('alta.boton')) | t }}
        </button>
      </div>
      <app-mensajes-error [codigos]="codigos()" [individual]="individual()" />
    </form>
  `,
  styleUrl: './alta-equipo.component.css',
})
export class AltaEquipoComponent {
  readonly competicionId = input.required<number>();
  readonly categorias = input.required<CategoriaDto[]>();
  /** Competición individual (spec 004): textos de "persoa" en vez de "equipo". */
  readonly individual = input(false);
  readonly creado = output<EquipoDto>();
  /** La competición ya no existe: se avisa al contenedor y no se pinta el error (RF13). */
  readonly competicionNoEncontrada = output<void>();
  /** INSCRIPCION_CERRADA (otro organizador finalizó): vista desactualizada, no se pinta como error (RF6). */
  readonly vistaDesactualizada = output<string>();

  private readonly servicio = inject(InscripcionService);

  protected readonly clave = (base: string): string => (this.individual() ? 'individual.' : 'parellas.') + base;

  protected readonly codigos = signal<string[]>([]);
  protected readonly enviando = signal(false);

  // Un <form [formGroup]> para que (ngSubmit) funcione sin recargar la página.
  protected readonly form = new FormGroup({
    nombre: new FormControl('', { nonNullable: true }),
    categoria: new FormControl('', { nonNullable: true }),
  });

  protected crear(): void {
    const { nombre, categoria } = this.form.getRawValue();
    this.enviando.set(true);
    this.codigos.set([]);
    this.servicio
      .crearEquipo(this.competicionId(), {
        nombre,
        categoriaId: categoria ? Number(categoria) : null,
      })
      .subscribe({
        next: (equipo) => {
          this.enviando.set(false);
          this.form.reset({ nombre: '', categoria: '' });
          this.creado.emit(equipo);
        },
        error: (err) => {
          const codigos = extraerCodigos(err);
          this.enviando.set(false);
          if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
            this.competicionNoEncontrada.emit();
            return;
          }
          if (codigos.includes('INSCRIPCION_CERRADA')) {
            this.vistaDesactualizada.emit('INSCRIPCION_CERRADA');
            return;
          }
          // Los campos conservan lo escrito.
          this.codigos.set(codigos);
        },
      });
  }
}
