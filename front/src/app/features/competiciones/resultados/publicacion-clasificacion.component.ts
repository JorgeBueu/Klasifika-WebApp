import { Component, inject, input, output, signal } from '@angular/core';
import { CompeticionesService } from '../../../core/api/competiciones.service';
import { extraerCodigos } from '../../../core/api/errores';
import { VisibilidadDto } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { DialogoConfirmacionComponent } from '../../../shared/dialogo-confirmacion.component';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { clasificarRechazo } from '../competicion/competicion.util';

/**
 * "Publicar clasificación" del organizador (spec 010, RF26), en "Resultados" de una competición FINALIZADA.
 * De efecto inmediato, como el interruptor: pide confirmación, hace su propia petición y emite el resultado.
 *
 *  - Con la clasificación oculta: aviso naranja y botón "Publicar clasificación".
 *  - Ya publicada: solo el texto "Clasificación publicada", sin control (no se puede volver a ocultar).
 *
 * Llama siempre a `publicarClasificacion` y nunca al interruptor (D41): en FINALIZADA el interruptor
 * responde COMPETICION_FINALIZADA.
 */
@Component({
  selector: 'app-publicacion-clasificacion',
  imports: [TraducirPipe, DialogoConfirmacionComponent, MensajesErrorComponent],
  template: `
    @if (oculta()) {
      <section class="aviso-atencion publicacion">
        <p>{{ 'publicacion.pendente' | t }}</p>
        <button type="button" class="boton" [disabled]="enviando()" (click)="confirmando.set(true)">
          {{ 'publicacion.boton' | t }}
        </button>
        <app-mensajes-error [codigos]="errores()" />
      </section>
    } @else {
      <p class="suave">{{ 'publicacion.feita' | t }}</p>
    }
    <p class="axuda">
      {{ (oculta() ? 'publicacion.descricion_oculta' : 'publicacion.descricion_publicada') | t }}
    </p>
    <app-dialogo-confirmacion
      [abierto]="confirmando()"
      [mensaje]="'publicacion.confirmar' | t"
      textoConfirmar="publicacion.publicar"
      (confirmado)="publicar()"
      (cancelado)="confirmando.set(false)"
    />
  `,
  styleUrl: './publicacion-clasificacion.component.css',
})
export class PublicacionClasificacionComponent {
  readonly competicionId = input.required<number>();
  /** La clasificación final sigue oculta (el servidor: `clasificacionOculta`). */
  readonly oculta = input.required<boolean>();
  readonly cambiado = output<VisibilidadDto>();
  /** Rechazo que no es de datos (vista desactualizada o competición borrada): lo resuelve el contenedor. */
  readonly rechazado = output<string[]>();

  private readonly servicio = inject(CompeticionesService);

  protected readonly confirmando = signal(false);
  protected readonly enviando = signal(false);
  protected readonly errores = signal<string[]>([]);

  protected publicar(): void {
    this.confirmando.set(false);
    this.errores.set([]);
    this.enviando.set(true);
    this.servicio.publicarClasificacion(this.competicionId()).subscribe({
      next: (v) => {
        this.enviando.set(false);
        this.cambiado.emit(v);
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        if (clasificarRechazo(codigos) === 'datos') {
          this.errores.set(codigos);
        } else {
          this.rechazado.emit(codigos);
        }
      },
    });
  }
}
