import { Component, inject, input, output, signal } from '@angular/core';
import { CompeticionesService } from '../../../core/api/competiciones.service';
import { extraerCodigos } from '../../../core/api/errores';
import { VisibilidadDto } from '../../../core/api/modelos';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { clasificarRechazo } from './competicion.util';

/**
 * Interruptor "Mostrar clasificación" del organizador (spec 010, RF24). Es de "efecto inmediato", como
 * `CategoriasComponent`: no forma parte del formulario, hace su propia petición y emite el resultado.
 *
 * Solo cambia de posición cuando el servidor confirma (D36): `oculta` es un input, y el contenedor lo
 * actualiza con el `cambiado` que emitimos. Si la petición falla, el input no cambia y el interruptor
 * se queda donde estaba, con el error al lado.
 *
 * Los rechazos que no son de datos (la competición terminó o ya no existe) no se pintan aquí: se emiten
 * en `rechazado` y los resuelve el contenedor (aviso y recarga).
 */
@Component({
  selector: 'app-interruptor-clasificacion',
  imports: [TraducirPipe, MensajesErrorComponent],
  template: `
    <div class="interruptor">
      <button
        type="button"
        class="pista"
        role="switch"
        [attr.aria-checked]="!oculta()"
        [attr.aria-label]="'visibilidade.mostrar' | t"
        aria-describedby="estado-visibilidad axuda-visibilidade"
        [disabled]="enviando()"
        (click)="alternar()"
      >
        <span class="boton-interruptor"></span>
      </button>
      <span class="etiqueta-interruptor">{{ 'visibilidade.mostrar' | t }}</span>
      <span id="estado-visibilidad" class="estado">{{
        (oculta() ? 'visibilidade.oculta' : 'visibilidade.visible') | t
      }}</span>
    </div>
    <p class="axuda" id="axuda-visibilidade">{{ 'visibilidade.descricion' | t }}</p>
    <app-mensajes-error [codigos]="errores()" />
  `,
  styleUrl: './interruptor-clasificacion.component.css',
})
export class InterruptorClasificacionComponent {
  readonly competicionId = input.required<number>();
  /** Visibilidad actual (la del servidor): true = oculta. */
  readonly oculta = input.required<boolean>();
  /** El servidor confirmó el cambio. */
  readonly cambiado = output<VisibilidadDto>();
  /** Rechazo que no es de datos (COMPETICION_FINALIZADA, COMPETICION_NO_ENCONTRADA): lo resuelve el contenedor. */
  readonly rechazado = output<string[]>();

  private readonly servicio = inject(CompeticionesService);

  protected readonly enviando = signal(false);
  protected readonly errores = signal<string[]>([]);

  protected alternar(): void {
    this.errores.set([]);
    this.enviando.set(true);
    this.servicio.cambiarVisibilidad(this.competicionId(), !this.oculta()).subscribe({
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
