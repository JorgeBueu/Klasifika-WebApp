import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { extraerCodigos } from '../../core/api/errores';
import { CompeticionMonitorDto } from '../../core/api/modelos';
import { MonitorService } from '../../core/api/monitor.service';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';

/**
 * Pantalla de entrada del monitor (RF24): las competiciones EN_CURSO en las que tiene alguna vía
 * asignada y, en cada una, sus vías. Sin ninguna, el aviso "Non tes vías asignadas". El servidor ya
 * devuelve solo lo que le corresponde; un monitor eliminado con token vigente recibe una lista vacía (RF9).
 * Cada vía es un enlace a su pantalla de registro (RF25). Si el monitor vuelve aquí por un error
 * (VIA_NO_ASIGNADA, RESULTADOS_CERRADOS, RF30), el aviso llega por `AvisoService` y la lista se lee de nuevo.
 */
@Component({
  selector: 'app-competiciones-monitor',
  imports: [RouterLink, TraducirPipe, MensajesErrorComponent],
  template: `
    <h1>{{ 'monitor.competicions' | t }}</h1>

    @if (aviso(); as a) {
      <p class="aviso-atencion" role="alert">{{ a | t }}</p>
    }
    <app-mensajes-error [codigos]="codigos()" />

    @if (competiciones(); as lista) {
      @if (lista.length === 0) {
        <p class="aviso-atencion" role="status">{{ 'monitor.sen_vias' | t }}</p>
      } @else {
        @for (c of lista; track c.id) {
          <section class="tarjeta competicion">
            <h2>{{ c.nombre }}</h2>
            <ul class="vias">
              @for (v of c.vias; track v.pruebaId) {
                <li class="via">
                  <a [routerLink]="['/monitor/competiciones', c.id, 'vias', v.pruebaId]">{{ 'monitor.via' | t: { n: v.numero } }}</a>
                </li>
              }
            </ul>
          </section>
        }
      }
    } @else if (codigos().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }
  `,
  styleUrl: './competiciones-monitor.component.css',
})
export class CompeticionesMonitorComponent {
  private readonly servicio = inject(MonitorService);
  private readonly avisos = inject(AvisoService);

  /** Clave del aviso que dejó la pantalla de una vía (por ejemplo, `erro.VIA_NO_ASIGNADA`). */
  protected readonly aviso = signal<string | null>(null);
  protected readonly competiciones = signal<CompeticionMonitorDto[] | null>(null);
  protected readonly codigos = signal<string[]>([]);

  constructor() {
    this.aviso.set(this.avisos.tomar());
    this.servicio.competiciones().subscribe({
      next: (lista) => this.competiciones.set(lista),
      error: (err) => this.codigos.set(extraerCodigos(err)),
    });
  }
}
