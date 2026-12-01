import { Component, computed, inject, input } from '@angular/core';
import { CompeticionDetalle } from '../../../core/api/modelos';
import { formatearData, formatearDataHora } from '../../../core/fecha/fecha-madrid';
import { ParamsTexto, TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { nivelesVisibles, textoPuntos } from './competicion.util';

/**
 * Resumen de la configuración en texto, sin campos de formulario (RF17). Se usa en
 * INSCRIPCION_ABIERTA (hasta que se pulsa "Editar competición"), EN_CURSO y FINALIZADA.
 */
@Component({
  selector: 'app-resumen-configuracion',
  imports: [TraducirPipe],
  template: `
    <dl class="tarjeta">
      <div>
        <dt>{{ 'resumo.nome' | t }}</dt>
        <dd>{{ detalle().nombre }}</dd>
      </div>
      <div>
        <dt>{{ 'resumo.data' | t }}</dt>
        <dd>{{ fecha() }}</dd>
      </div>
      <div>
        <dt>{{ 'resumo.modalidade' | t }}</dt>
        <dd>{{ 'modalidade.' + detalle().personasPorEquipo | t }}</dd>
      </div>
      <div>
        <dt>{{ 'resumo.bloques' | t }}</dt>
        <dd>{{ detalle().numBloques }}</dd>
      </div>
      <div>
        <dt>{{ 'resumo.vias' | t }}</dt>
        <dd>{{ detalle().numVias }}</dd>
      </div>
      @if (puntosBloques()) {
        <div>
          <dt>{{ 'resumo.puntos_bloques' | t }}</dt>
          <dd>{{ puntosBloques() }}</dd>
        </div>
      }
      @if (puntosVias()) {
        <div>
          <dt>{{ 'resumo.puntos_vias' | t }}</dt>
          <dd>{{ puntosVias() }}</dd>
        </div>
      }
      <div>
        <dt>{{ 'resumo.categorias' | t }}</dt>
        <dd>{{ categorias() }}</dd>
      </div>
      @if (inicio(); as i) {
        <div>
          <dt>{{ 'resumo.inicio' | t }}</dt>
          <dd>{{ i }}</dd>
        </div>
      }
      @if (fin(); as f) {
        <div>
          <dt>{{ 'resumo.fin' | t }}</dt>
          <dd>{{ f }}</dd>
        </div>
      }
    </dl>
  `,
  styleUrl: './resumen-configuracion.component.css',
})
export class ResumenConfiguracionComponent {
  readonly detalle = input.required<CompeticionDetalle>();
  private readonly traduccion = inject(TraduccionService);

  protected readonly fecha = computed(() => formatearData(this.detalle().fechaEvento));

  private readonly traducir = (clave: string, params?: ParamsTexto) => this.traduccion.t(clave, params);
  // Cada línea de puntos sale vacía si ese tipo de prueba tiene 0 pruebas (nivelesVisibles ya las quita).
  protected readonly puntosBloques = computed(() =>
    textoPuntos(
      nivelesVisibles(this.detalle()).filter((n) => n.tipoPrueba === 'BLOQUE'),
      this.detalle().numIntentos,
      this.traducir,
    ),
  );
  protected readonly puntosVias = computed(() =>
    textoPuntos(
      nivelesVisibles(this.detalle()).filter((n) => n.tipoPrueba === 'VIA'),
      this.detalle().numIntentos,
      this.traducir,
    ),
  );

  protected readonly categorias = computed(() => {
    const nombres = this.detalle().categorias.map((c) => c.nombre);
    return nombres.length > 0 ? nombres.join(', ') : this.traduccion.t('resumo.sen_categorias');
  });

  /** Inicio en EN_CURSO y FINALIZADA; fin solo en FINALIZADA (hora de Madrid). */
  protected readonly inicio = computed(() => {
    const d = this.detalle();
    return d.fechaInicio && (d.estado === 'EN_CURSO' || d.estado === 'FINALIZADA')
      ? formatearDataHora(d.fechaInicio)
      : null;
  });
  protected readonly fin = computed(() => {
    const d = this.detalle();
    return d.fechaFin && d.estado === 'FINALIZADA' ? formatearDataHora(d.fechaFin) : null;
  });
}
