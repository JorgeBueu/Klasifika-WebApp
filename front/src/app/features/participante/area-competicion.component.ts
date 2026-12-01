import { Component, DestroyRef, effect, inject, OnInit, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { EntradaService } from '../../core/api/entrada.service';
import { extraerCodigos } from '../../core/api/errores';
import { EstadoCompeticion } from '../../core/api/modelos';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { BarraInferiorComponent } from './barra-inferior.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteService } from './directo-participante.service';
import { MarcaEstadoComponent } from './marca-estado.component';

/** Última parte de la dirección sin parámetros: `/participante/bloques?x=1` -> `bloques`. */
function ultimaParte(url: string): string {
  const limpia = url.split(/[?#]/)[0];
  return limpia.substring(limpia.lastIndexOf('/') + 1);
}

/**
 * Ruta padre de las cuatro pantallas de la competición del participante (spec 010, plan P12, P13): Bloques,
 * Vías, Puntos y Clasificación. Angular reutiliza este componente al cambiar de pestaña, así que la barra
 * inferior y la marca "Finalizada" no se vuelven a crear en cada cambio.
 *
 * Al iniciar lee `/yo` (estado y datos de la cabecera) y lo comparte con las pantallas a través de
 * `ContextoParticipanteService`. Según el estado decide dónde tiene que estar la persona:
 *  - INSCRIPCION_ABIERTA o BORRADOR: a la bienvenida, sin aviso (RF32, D69);
 *  - FINALIZADA estando en "Bloques" o "Vías": a "Clasificación" (RF2);
 *  - paso de EN_CURSO a FINALIZADA visto en directo: a "Clasificación" desde cualquier pantalla (RF16).
 *
 * También abre y cierra el canal en directo (D38): EN_CURSO, o FINALIZADA con la clasificación aún oculta.
 * Si el canal se cierra por un motivo del servidor (`cierre`) o llega un aviso del equipo, vuelve a leer `/yo`.
 */
@Component({
  selector: 'app-area-competicion',
  imports: [RouterOutlet, BarraInferiorComponent, MarcaEstadoComponent],
  providers: [ContextoParticipanteService, DirectoParticipanteService],
  template: `
    @if (contexto.estado() === 'FINALIZADA') {
      <app-marca-estado estado="FINALIZADA" class="marca-area" />
    }
    <router-outlet />
    @if (contexto.estado(); as e) {
      <app-barra-inferior [finalizada]="e === 'FINALIZADA'" />
    }
  `,
  styleUrl: './area-competicion.component.css',
})
export class AreaCompeticionComponent implements OnInit {
  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly sesion = inject(SesionParticipanteService);
  protected readonly contexto = inject(ContextoParticipanteService);
  private readonly directo = inject(DirectoParticipanteService);
  /** Estado de la lectura anterior, para detectar el paso de EN_CURSO a FINALIZADA (RF16). */
  private estadoAnterior: EstadoCompeticion | null = null;

  /** Pantalla hija actual (`bloques`, `vias`, `puntos` o `clasificacion`). */
  private readonly hija = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map((e) => ultimaParte(e.urlAfterRedirects)),
    ),
    { initialValue: ultimaParte(this.router.url) },
  );

  constructor() {
    effect(() => {
      const estado = this.contexto.estado();
      const hija = this.hija();
      untracked(() => {
        const transicion = this.estadoAnterior === 'EN_CURSO' && estado === 'FINALIZADA';
        this.estadoAnterior = estado;
        if (estado === 'INSCRIPCION_ABIERTA' || estado === 'BORRADOR') {
          void this.router.navigate(['/participante'], { replaceUrl: true });
        } else if (transicion && hija !== 'clasificacion') {
          void this.router.navigate(['/participante/clasificacion']);
        } else if (estado === 'FINALIZADA' && (hija === 'bloques' || hija === 'vias')) {
          void this.router.navigate(['/participante/clasificacion'], { replaceUrl: true });
        }
      });
    });

    // Canal en directo (D38): solo mientras hay algo que seguir.
    effect(() => {
      const estado = this.contexto.estado();
      const oculta = this.contexto.oculta();
      untracked(() => {
        if (estado === 'EN_CURSO' || (estado === 'FINALIZADA' && oculta === true)) {
          this.directo.iniciar();
        } else if (estado !== null) {
          this.directo.detener();
        }
      });
    });
    inject(DestroyRef).onDestroy(() => this.directo.detener());

    // El canal se cerró por un motivo del servidor (409, 401, estado FINALIZADA): se comprueba con /yo.
    let ultimoCierre = this.directo.cierre();
    effect(() => {
      const n = this.directo.cierre();
      untracked(() => {
        if (n !== ultimoCierre) {
          ultimoCierre = n;
          this.leerYo();
        }
      });
    });

    // Aviso del equipo (nombre, integrantes, categoría) o consulta periódica: cabecera al día (D55, RF11).
    let ultimoReleer = this.directo.releer().n;
    effect(() => {
      const r = this.directo.releer();
      untracked(() => {
        if (r.n !== ultimoReleer) {
          ultimoReleer = r.n;
          if (r.tipos.has('equipo') || r.tipos.has('sondeo')) {
            this.leerYo();
          }
        }
      });
    });
  }

  ngOnInit(): void {
    this.leerYo();
  }

  /** Lee `/yo`, refresca la cabecera y anota estado y visibilidad; un fallo de sesión lleva a su pantalla. */
  private leerYo(): void {
    this.entrada.yo().subscribe({
      next: (b) => {
        this.sesion.actualizarDatos(b);
        this.contexto.informar(b.estadoCompeticion, b.clasificacionOculta);
      },
      error: (err) => {
        const codigos = extraerCodigos(err);
        // El interceptor ya borró la sesión; aquí solo se decide la pantalla (RF29 de la 002).
        if (codigos.includes('SESION_FINALIZADA')) {
          void this.router.navigate(['/participante/competicion-rematada']);
        } else if (codigos.includes('SESION_NO_VALIDA')) {
          void this.router.navigate(['/participante/sesion-non-valida']);
        }
      },
    });
  }
}
