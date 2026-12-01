import { Component, computed, DestroyRef, inject, input, signal } from '@angular/core';
import { LigazonPublica } from '../../../core/api/modelos';
import { formatearData } from '../../../core/fecha/fecha-madrid';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { enlacePantalla, enlacePublico } from '../../../core/publica/enlace-publico';

type TipoLigazon = 'movil' | 'pantalla';
interface BloqueLigazon {
  tipo: TipoLigazon;
  /** Clave de `gl.ts` con el nombre de la ligazón. */
  titulo: 'ligazon.movil' | 'ligazon.pantalla';
  url: string;
}

/**
 * Tarjeta "Clasificación pública" del organizador (spec 011, RF26, D33, D59, PA1): la dirección que
 * cualquiera puede abrir sin sesión, con "Copiar ligazón" y "Abrir" (pestaña nueva, para arrastrarla
 * al televisor). Es de solo lectura: no cambia nada en el servidor y no hay "Cambiar ligazón" (D38).
 *
 * Pasado el plazo, solo dice que caducó: con la fecha si la hay (D59) y sin ella si `fecha_fin` falta (PA1).
 * No es un control del formulario de configuración, así que tocarla no cuenta como cambio sin guardar.
 */
@Component({
  selector: 'app-ligazon-publica',
  imports: [TraducirPipe],
  template: `
    <section class="tarjeta ligazon-publica">
      <h2>{{ 'ligazon.titulo' | t }}</h2>
      @if (ligazon().caducada) {
        <p class="suave">
          {{
            ligazon().ultimoDia
              ? ('ligazon.caducada' | t: { data: formatear(ligazon().ultimoDia!) })
              : ('ligazon.caducada_sen_data' | t)
          }}
        </p>
      } @else {
        @for (b of bloques(); track b.tipo) {
          <div class="bloque-ligazon">
            <h3>{{ b.titulo | t }}</h3>
            <input
              #campo
              class="direccion"
              type="text"
              readonly
              [value]="b.url"
              [attr.aria-label]="b.titulo | t"
            />
            <div class="acciones">
              <button type="button" class="boton" (click)="copiar(b.tipo, b.url, campo)">
                {{ 'ligazon.copiar' | t }}
              </button>
              <a class="boton secundario" [href]="b.url" target="_blank" rel="noopener">{{ 'ligazon.abrir' | t }}</a>
            </div>
            @if (copiada() === b.tipo) {
              <p class="aviso-exito" role="status">{{ 'ligazon.copiada' | t }}</p>
            }
          </div>
        }
      }
    </section>
  `,
  styleUrl: './ligazon-publica.component.css',
})
export class LigazonPublicaComponent {
  readonly ligazon = input.required<LigazonPublica>();

  /** Los dos bloques de la tarjeta (D73): la ligazón de los móviles y la de la pantalla. */
  protected readonly bloques = computed<BloqueLigazon[]>(() => [
    { tipo: 'movil', titulo: 'ligazon.movil', url: enlacePublico(this.ligazon().codigo) },
    { tipo: 'pantalla', titulo: 'ligazon.pantalla', url: enlacePantalla(this.ligazon().codigo) },
  ]);
  /** Bloque donde se ve "Ligazón copiada" (3 s tras una copia correcta); ninguno si es null. */
  protected readonly copiada = signal<TipoLigazon | null>(null);
  protected readonly formatear = formatearData;

  private temporizador: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.temporizador));
  }

  /**
   * Copia la dirección. Si el navegador no tiene portapapeles o la copia se rechaza (sin permiso,
   * página sin HTTPS), deja el texto seleccionado para que se copie a mano (D33).
   */
  protected async copiar(tipo: TipoLigazon, url: string, campo: HTMLInputElement): Promise<void> {
    try {
      if (!navigator.clipboard) {
        throw new Error('sin portapapeles');
      }
      await navigator.clipboard.writeText(url);
      this.copiada.set(tipo);
      clearTimeout(this.temporizador);
      this.temporizador = setTimeout(() => this.copiada.set(null), 3000);
    } catch {
      campo.select();
    }
  }
}
