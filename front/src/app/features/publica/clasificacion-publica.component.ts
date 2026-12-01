import { Component, computed, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { Meta } from '@angular/platform-browser';
import { FilaParticipante } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { ListaClasificacionMovilComponent } from '../../shared/clasificacion/lista-clasificacion-movil.component';
import { SelectorCategoriasComponent } from '../../shared/clasificacion/selector-categorias.component';
import { categoriaPorDefecto } from './carrusel.util';
import { DirectoPublicoService } from './directo-publico.service';
import { SeguimientoPublicoService } from './seguimiento-publico.service';

/**
 * Clasificación pública en el móvil (spec 011, 3.4): la dirección `/p/<código>`, sin sesión ni código de equipo.
 * Cabecera con la competición, el estado (punto y hora solo en EN_CURSO visible, D50), sin enlace al modo pantalla (D73); debajo,
 * por prioridad (D47): dirección no válida o caducada (D31), antes de empezar, oculta o selector y lista.
 * Como la "Clasificación" del participante pero sin fila resaltada ("Vós") y sin animación (RF10, D3, D43).
 * Todo lo que cambia con el tiempo lo decide `SeguimientoPublicoService`; aquí solo se pinta.
 */
@Component({
  selector: 'app-clasificacion-publica',
  imports: [TraducirPipe, SelectorCategoriasComponent, ListaClasificacionMovilComponent],
  providers: [SeguimientoPublicoService, DirectoPublicoService],
  template: `
    <div class="area-participante">
      <main class="contenido">
        @if (seguimiento.fin(); as fin) {
          <section class="tarjeta">
            <p class="texto-fin">{{ (fin === 'caducada' ? 'publica.caducada' : 'publica.non_atopada') | t }}</p>
          </section>
        } @else if (seguimiento.datos(); as d) {
          <header class="cabecera">
            <div class="titulos">
              <p class="organizacion">{{ d.organizacion }}</p>
              <h1>{{ d.competicion }}</h1>
              @if (seguimiento.conPunto()) {
                <p class="estado">
                  <span class="punto" [class.gris]="seguimiento.sinConexion()" aria-hidden="true">●</span>
                  {{ 'publica.directo' | t: { hora: seguimiento.hora() } }}
                </p>
              } @else if (d.estado === 'FINALIZADA' && !d.oculta) {
                <p class="estado">{{ 'publica.final' | t }}</p>
              }
            </div>
          </header>

          @if (d.estado === 'BORRADOR' || d.estado === 'INSCRIPCION_ABIERTA') {
            <section class="tarjeta">
              <p class="texto-estado">{{ 'publica.non_empezou' | t }}</p>
            </section>
          } @else if (d.oculta) {
            <section class="tarjeta">
              <p class="texto-estado">{{ 'participante.clasificacion.oculta.' + d.estado | t }}</p>
            </section>
          } @else {
            <app-selector-categorias [categorias]="d.categorias" [elegida]="visible()" (elegir)="elegida.set($event)" />
            <app-lista-clasificacion-movil [filas]="filas()" [propioId]="null" [individual]="d.individual" />
          }
        } @else {
          <p class="suave">{{ 'comun.cargando' | t }}</p>
        }
      </main>
      <footer class="marca pie">{{ 'marca.inicio' | t }}<span>{{ 'marca.fin' | t }}</span></footer>
    </div>
  `,
  styleUrl: './clasificacion-publica.component.css',
})
export class ClasificacionPublicaComponent implements OnInit {
  protected readonly seguimiento = inject(SeguimientoPublicoService);
  private readonly meta = inject(Meta);
  private readonly destroyRef = inject(DestroyRef);

  /** Código de la dirección `/p/:codigo` (llega de la ruta). */
  readonly codigo = input.required<string>();

  /** Categoría elegida a mano; null = la de por defecto (D63). */
  protected readonly elegida = signal<number | null>(null);
  /** La elegida si sigue existiendo; si no, la primera con equipos (D63). */
  protected readonly visible = computed(() => {
    const categorias = this.seguimiento.datos()?.categorias ?? [];
    const elegida = this.elegida();
    return elegida !== null && categorias.some((c) => c.categoriaId === elegida)
      ? elegida
      : categoriaPorDefecto(categorias);
  });
  protected readonly filas = computed<FilaParticipante[]>(
    () => this.seguimiento.datos()?.categorias.find((c) => c.categoriaId === this.visible())?.equipos ?? [],
  );

  ngOnInit(): void {
    // D30, P23: que los buscadores no la indexen. La etiqueta solo vive mientras la página está abierta.
    const etiqueta = this.meta.addTag({ name: 'robots', content: 'noindex' }, true);
    this.destroyRef.onDestroy(() => {
      if (etiqueta) {
        this.meta.removeTagElement(etiqueta);
      }
      this.seguimiento.detener();
    });
    this.seguimiento.iniciar(this.codigo());
  }
}
