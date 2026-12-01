import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { EntradaService } from '../../core/api/entrada.service';
import { extraerCodigos } from '../../core/api/errores';
import { PuntosIntegranteDto, ResultadosParticipanteDto } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { ParamsTexto, TraduccionService } from '../../core/i18n/traduccion.service';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { nombreNivel } from '../competiciones/competicion/niveles';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteService } from './directo-participante.service';
import { contarFeitas, navegarConAviso, resultadoDe, rutaPorError } from './resultados-participante.util';
import { ResumenProgresoComponent } from './resumen-progreso.component';

/**
 * Pantalla "Vías" del participante (RF19): solo consulta. Resumen con barra y una tarjeta por vía con
 * solo el resultado de quien mira (nivel en gris + "+N pts", o "Sen rexistrar"); nunca el de la compañera (D33).
 */
@Component({
  selector: 'app-vias-participante',
  imports: [TraducirPipe, MensajesErrorComponent, ResumenProgresoComponent],
  template: `
    @if (directo.sinConexion()) {
      <p class="sen-conexion" role="status">{{ 'participante.sen_conexion_datos' | t }}</p>
    }
    <app-mensajes-error [codigos]="errores()" [individual]="individual()" />

    @if (datos(); as d) {
      @if (d.vias.length === 0) {
        <p class="aviso-atencion" role="status">{{ 'participante.sen_vias' | t }}</p>
      } @else {
        <app-resumen-progreso
          [titulo]="'vias.titulo' | t"
          [texto]="'vias.feitas' | t: { n: feitas(), m: d.vias.length }"
          [puntos]="propio()?.puntosVias ?? 0"
          [feitas]="feitas()"
          [total]="d.vias.length"
        />
        @for (v of d.vias; track v.pruebaId) {
          @let e = estadoVia(v.pruebaId, d.numIntentos);
          <section class="tarjeta via" [attr.data-prueba]="v.pruebaId">
            <h2>{{ 'prueba.via' | t: { n: v.numero } }}</h2>
            <div class="resultado">
              @if (e.nivel) {
                <span class="nivel-via">{{ e.nivel }}</span>
              }
              <span class="etiqueta" [class.hecha]="e.hecha" [class.pendente]="!e.hecha">{{ e.etiqueta }}</span>
            </div>
          </section>
        }
      }
    } @else if (errores().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }
  `,
  styleUrl: './vias-participante.component.css',
})
export class ViasParticipanteComponent implements OnInit {
  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);
  private readonly contexto = inject(ContextoParticipanteService);
  protected readonly directo = inject(DirectoParticipanteService);
  private readonly sesion = inject(SesionParticipanteService);
  private readonly traduccion = inject(TraduccionService);

  protected readonly datos = signal<ResultadosParticipanteDto | null>(null);
  protected readonly errores = signal<string[]>([]);
  protected readonly individual = computed(() => this.sesion.sesion()?.individual === true);
  protected readonly propio = computed<PuntosIntegranteDto | undefined>(() =>
    this.datos()?.integrantes.find((i) => i.propio),
  );
  /** Vías con resultado propio ("Sen zona" cuenta). */
  protected readonly feitas = computed(() => contarFeitas(this.propio(), this.datos()?.vias ?? []));

  constructor() {
    // Aviso del equipo o consulta periódica: vuelve a leer lo que se ve (RF11). Los de solo "competicion" o
    // "visibilidad" no cambian nada de esta pantalla.
    let ultimoReleer = this.directo.releer().n;
    effect(() => {
      const r = this.directo.releer();
      untracked(() => {
        if (r.n === ultimoReleer) {
          return;
        }
        ultimoReleer = r.n;
        if (r.tipos.has('equipo') || r.tipos.has('sondeo')) {
          this.cargar(true);
        }
      });
    });
  }

  ngOnInit(): void {
    this.cargar();
  }

  /** `relectura` = la pide el canal: la vista no se vacía y un fallo de red no muestra error. */
  private cargar(relectura = false): void {
    this.entrada.resultados().subscribe({
      next: (d) => {
        this.aplicar(d);
        this.directo.lecturaOk();
      },
      error: (err) => this.alFallar(err, relectura),
    });
  }

  /** Sin red en una relectura no se borra lo pintado: solo se avisa al canal para que muestre "Sen conexión" (D20). */
  private alFallar(err: unknown, relectura: boolean): void {
    const sinRed = err instanceof HttpErrorResponse && err.status === 0;
    this.directo.lecturaFallida(sinRed);
    if (relectura && sinRed) {
      return;
    }
    const codigos = extraerCodigos(err);
    const ruta = rutaPorError(codigos);
    if (ruta) {
      navegarConAviso(ruta, codigos, this.router, this.avisos);
    } else {
      this.errores.set(codigos);
    }
  }

  /** Resultado propio en una vía: nivel y "+N pts" (hecha, también "Sen zona" con "+0 pts") o "Sen rexistrar". */
  protected estadoVia(
    pruebaId: number,
    numIntentos: number,
  ): { nivel: string | null; etiqueta: string; hecha: boolean } {
    const p = this.propio();
    const r = p ? resultadoDe(p, pruebaId) : undefined;
    if (!r) {
      return { nivel: null, etiqueta: this.traduccion.t('vias.sen_rexistrar'), hecha: false };
    }
    const t = (clave: string, params?: ParamsTexto) => this.traduccion.t(clave, params);
    return {
      nivel: nombreNivel(r.etiqueta, numIntentos, t),
      etiqueta: t('puntos.mais', { puntos: r.puntos }),
      hecha: true,
    };
  }

  /** Datos nuevos del servidor: se pintan y se anota el estado de la competición para el área (RF16). */
  private aplicar(d: ResultadosParticipanteDto): void {
    this.datos.set(d);
    this.contexto.informar(d.estadoCompeticion);
  }
}
