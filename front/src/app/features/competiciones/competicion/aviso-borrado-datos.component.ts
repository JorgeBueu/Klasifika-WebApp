import { Component, computed, input } from '@angular/core';
import { CompeticionDetalle } from '../../../core/api/modelos';
import { formatearData } from '../../../core/fecha/fecha-madrid';
import { ParamsTexto } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';

interface TextoBorrado {
  clave: string;
  params?: ParamsTexto;
  /** true = estilo de aviso (naranja); false = texto gris informativo. */
  aviso: boolean;
}

/**
 * Texto del borrado de los datos personales para el organizador (spec 012, RF12, RF13, RF19; D31, D35, D41, D43, D44).
 * No decide nada: usa los datos que calcula el servidor (`detalle.borradoDatos`) y no cuenta días.
 *
 * - FINALIZADA: «Datos persoais eliminados…» (ya borrado), «…atrasada» (aviso), «…ao rematar o DD/MM/AAAA»
 *   (con último día) o «…en breve» (sin `fecha_fin`). Sale en "Datos básicos" y en "Parellas"/"Participantes".
 * - INSCRIPCION_ABIERTA y EN_CURSO con el indicador `sinFinalizar`: aviso solo en "Datos básicos" (`lugar === 'datos'`).
 * - Con `lugar === 'lista'` ("Parellas"/"Participantes") nunca sale el aviso de sin finalizar (D44).
 */
@Component({
  selector: 'app-aviso-borrado-datos',
  imports: [TraducirPipe],
  template: `
    @if (texto(); as t) {
      <p [class.aviso-atencion]="t.aviso" [class.suave]="!t.aviso" role="status">{{ t.clave | t: t.params }}</p>
    }
  `,
  styleUrl: './aviso-borrado-datos.component.css',
})
export class AvisoBorradoDatosComponent {
  readonly detalle = input.required<CompeticionDetalle>();
  readonly lugar = input.required<'datos' | 'lista'>();

  protected readonly texto = computed<TextoBorrado | null>(() => {
    const d = this.detalle();
    const b = d.borradoDatos;
    switch (d.estado) {
      case 'FINALIZADA':
        if (b.diaBorrado) {
          return { clave: 'borrado.feito', params: { dia: formatearData(b.diaBorrado) }, aviso: false };
        }
        if (b.atrasado) {
          return { clave: 'borrado.atrasado', aviso: true };
        }
        if (b.ultimoDia) {
          return { clave: 'borrado.previsto', params: { dia: formatearData(b.ultimoDia) }, aviso: false };
        }
        return { clave: 'borrado.en_breve', aviso: false };
      case 'INSCRIPCION_ABIERTA':
      case 'EN_CURSO':
        return b.sinFinalizar && this.lugar() === 'datos'
          ? { clave: 'borrado.sen_finalizar.' + d.estado, aviso: true }
          : null;
      default:
        return null;
    }
  });
}
