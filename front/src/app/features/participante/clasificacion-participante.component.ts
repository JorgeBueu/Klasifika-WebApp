import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { EntradaService } from '../../core/api/entrada.service';
import { extraerCodigos } from '../../core/api/errores';
import { ClasificacionParticipante, FilaParticipante } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { ListaClasificacionMovilComponent } from '../../shared/clasificacion/lista-clasificacion-movil.component';
import { SelectorCategoriasComponent } from '../../shared/clasificacion/selector-categorias.component';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { categoriaVisible } from './clasificacion-participante.util';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteService } from './directo-participante.service';
import { navegarConAviso, rutaPorError } from './resultados-participante.util';

/**
 * Pantalla "Clasificación" del participante (spec 010, RF6 a RF9): todas las categorías, abierta la propia,
 * con selector para ver las otras sin pedir nada al servidor. La fila propia va resaltada ("Vós" / "Ti").
 * El selector y la lista son componentes compartidos con la página pública (spec 011, P15).
 * Ninguna fila es pulsable (RF8). Con la clasificación oculta solo se ve un texto (RF9).
 * Los puntos y las posiciones los calcula siempre el servidor; aquí solo se pintan.
 */
@Component({
  selector: 'app-clasificacion-participante',
  imports: [TraducirPipe, MensajesErrorComponent, SelectorCategoriasComponent, ListaClasificacionMovilComponent],
  template: `
    @if (directo.sinConexion()) {
      <p class="sen-conexion" role="status">{{ 'directo.sen_conexion' | t }}</p>
    }
    @if (aviso(); as clave) {
      <p class="aviso-atencion" role="alert">{{ clave | t }}</p>
    }
    <app-mensajes-error [codigos]="errores()" [individual]="individual()" />

    @if (datos(); as d) {
      @if (d.oculta) {
        <section class="tarjeta oculta">
          <p>{{ 'participante.clasificacion.oculta.' + d.estadoCompeticion | t }}</p>
        </section>
      } @else {
        <h1>
          {{ (d.estadoCompeticion === 'FINALIZADA' ? 'participante.clasificacion.final' : 'participante.clasificacion.directo') | t }}
        </h1>

        <app-selector-categorias [categorias]="d.categorias" [elegida]="visible()" (elegir)="elegir($event)" />
        <app-lista-clasificacion-movil [filas]="filas()" [propioId]="d.equipoId" [individual]="individual()" />
      }
    } @else if (errores().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }
  `,
  styleUrl: './clasificacion-participante.component.css',
})
export class ClasificacionParticipanteComponent implements OnInit {
  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);
  private readonly sesion = inject(SesionParticipanteService);
  private readonly contexto = inject(ContextoParticipanteService);
  protected readonly directo = inject(DirectoParticipanteService);

  protected readonly datos = signal<ClasificacionParticipante | null>(null);
  /** Categoría elegida a mano con el selector; null = la propia (RF6). */
  protected readonly elegida = signal<number | null>(null);
  protected readonly errores = signal<string[]>([]);
  /** Aviso que llega de otra pantalla (RESULTADOS_CERRADOS de "Bloques", RF16); se ve una vez. */
  protected readonly aviso = signal<string | null>(null);
  /** Categoría propia de la lectura anterior, para saltar si cambia (D54). */
  private propiaAnterior: number | null = null;

  protected readonly individual = computed(() => this.sesion.sesion()?.individual === true);
  /** Categoría que se muestra: la elegida, si sigue existiendo, o la propia. */
  protected readonly visible = computed(() => {
    const d = this.datos();
    return d ? categoriaVisible(d, this.elegida(), d.categoriaId) : null;
  });
  protected readonly filas = computed<FilaParticipante[]>(
    () => this.datos()?.categorias.find((c) => c.categoriaId === this.visible())?.equipos ?? [],
  );

  constructor() {
    // Cualquier aviso o turno de la consulta periódica relee la clasificación (RF11).
    let ultimoReleer = this.directo.releer().n;
    effect(() => {
      const n = this.directo.releer().n;
      untracked(() => {
        if (n !== ultimoReleer) {
          ultimoReleer = n;
          this.cargar(true);
        }
      });
    });
  }

  ngOnInit(): void {
    this.aviso.set(this.avisos.tomar());
    this.cargar();
  }

  protected elegir(categoriaId: number): void {
    this.elegida.set(categoriaId);
  }

  /** `relectura` = la pide el canal: la lista no se vacía y un fallo de red no muestra error (D20). */
  private cargar(relectura = false): void {
    this.entrada.clasificacion().subscribe({
      next: (c) => {
        this.aplicar(c);
        this.directo.lecturaOk();
      },
      error: (err) => {
        const sinRed = err instanceof HttpErrorResponse && err.status === 0;
        this.directo.lecturaFallida(sinRed);
        if (relectura && sinRed) {
          return;
        }
        const codigos = extraerCodigos(err);
        if (codigos.includes('RESULTADOS_CERRADOS')) {
          // La competición ya no está en un estado con clasificación: la bienvenida decide, sin aviso (D69).
          void this.router.navigate(['/participante'], { replaceUrl: true });
          return;
        }
        const ruta = rutaPorError(codigos);
        if (ruta) {
          navegarConAviso(ruta, codigos, this.router, this.avisos);
        } else {
          this.errores.set(codigos);
        }
      },
    });
  }

  /** Lectura correcta: si la categoría propia cambió, salta a ella (D54); informa al área del estado. */
  private aplicar(c: ClasificacionParticipante): void {
    // Oculta, el servidor no manda categoría propia (null): no cuenta como cambio y se conserva la elegida (RF11).
    if (c.categoriaId !== null) {
      if (this.propiaAnterior !== null && c.categoriaId !== this.propiaAnterior) {
        this.elegida.set(null);
      }
      this.propiaAnterior = c.categoriaId;
    }
    this.errores.set([]);
    this.datos.set(c);
    this.contexto.informar(c.estadoCompeticion, c.oculta);
    // La final ya publicada no cambia más: el canal sobra (D38).
    if (c.estadoCompeticion === 'FINALIZADA' && !c.oculta) {
      this.directo.detener();
    }
  }
}
