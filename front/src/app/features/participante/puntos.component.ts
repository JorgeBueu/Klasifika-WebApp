import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { EntradaService } from '../../core/api/entrada.service';
import { extraerCodigos } from '../../core/api/errores';
import { PuntosIntegranteDto, ResultadosParticipanteDto } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteService } from './directo-participante.service';
import { navegarConAviso, propioPrimero, resultadoDe, rutaPorError } from './resultados-participante.util';

/**
 * Pantalla "Puntos" del participante (RF20): una tarjeta por persona (la propia primero) con los puntos
 * de cada bloque y de cada vía ("+N pts" / "Sen facer" / "Sen rexistrar"), los subtotales y el total, y
 * en parejas "Total do equipo". Todo lo calcula el servidor: aquí solo se pinta. Con 0 bloques o 0 vías
 * se omite ese apartado (RF23 de la 005).
 */
@Component({
  selector: 'app-puntos',
  imports: [TraducirPipe, MensajesErrorComponent],
  template: `
    @if (directo.sinConexion()) {
      <p class="sen-conexion" role="status">{{ 'participante.sen_conexion_datos' | t }}</p>
    }
    <app-mensajes-error [codigos]="errores()" [individual]="individual()" />

    @if (datos(); as d) {
      @for (i of personas(); track i.participanteId) {
        <section class="tarjeta integrante" [attr.data-integrante]="i.participanteId">
          <h2>{{ i.nombre }}</h2>

          @if (d.bloques.length > 0) {
            <h3>{{ 'puntos.bloques' | t }}</h3>
            <ul>
              @for (b of d.bloques; track b.pruebaId) {
                @let r = resultadoDe(i, b.pruebaId);
                <li [attr.data-prueba]="b.pruebaId">
                  <span>{{ 'prueba.bloque' | t: { n: b.numero } }}</span>
                  @if (r) {
                    <span class="etiqueta hecha">{{ 'puntos.mais' | t: { puntos: r.puntos } }}</span>
                  } @else {
                    <span class="etiqueta pendente">{{ 'bloques.sen_facer' | t }}</span>
                  }
                </li>
              }
            </ul>
            <p class="subtotal subtotal-bloques">
              <span>{{ 'puntos.subtotal_bloques' | t }}</span>
              <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: i.puntosBloques } }}</span>
            </p>
          }

          @if (d.vias.length > 0) {
            <h3>{{ 'puntos.vias' | t }}</h3>
            <ul>
              @for (v of d.vias; track v.pruebaId) {
                @let r = resultadoDe(i, v.pruebaId);
                <li [attr.data-prueba]="v.pruebaId">
                  <span>{{ 'prueba.via' | t: { n: v.numero } }}</span>
                  @if (r) {
                    <span class="etiqueta hecha">{{ 'puntos.mais' | t: { puntos: r.puntos } }}</span>
                  } @else {
                    <span class="etiqueta pendente">{{ 'vias.sen_rexistrar' | t }}</span>
                  }
                </li>
              }
            </ul>
            <p class="subtotal subtotal-vias">
              <span>{{ 'puntos.subtotal_vias' | t }}</span>
              <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: i.puntosVias } }}</span>
            </p>
          }

          <p class="subtotal total">
            <span>{{ 'puntos.total' | t }}</span>
            <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: i.total } }}</span>
          </p>
        </section>
      }

      @if (!individual()) {
        <section class="tarjeta total-equipo">
          <span>{{ 'puntos.total_equipo' | t }}</span>
          <span class="etiqueta total">{{ 'puntos.pts' | t: { puntos: d.totalEquipo } }}</span>
        </section>
      }
    } @else if (errores().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }
  `,
  styleUrl: './puntos.component.css',
})
export class PuntosComponent implements OnInit {
  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);
  private readonly contexto = inject(ContextoParticipanteService);
  protected readonly directo = inject(DirectoParticipanteService);
  private readonly sesion = inject(SesionParticipanteService);

  protected readonly datos = signal<ResultadosParticipanteDto | null>(null);
  protected readonly errores = signal<string[]>([]);
  protected readonly individual = computed(() => this.sesion.sesion()?.individual === true);
  /** Una tarjeta por persona, la propia primero (D43). */
  protected readonly personas = computed<PuntosIntegranteDto[]>(() => propioPrimero(this.datos()?.integrantes ?? []));
  protected readonly resultadoDe = resultadoDe;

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

  /** Datos nuevos del servidor: se pintan y se anota el estado de la competición para el área (RF16). */
  private aplicar(d: ResultadosParticipanteDto): void {
    this.datos.set(d);
    this.contexto.informar(d.estadoCompeticion);
  }
}
