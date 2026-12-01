import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  Injector,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { extraerCodigos } from '../../../core/api/errores';
import {
  Clasificacion,
  EstadoCompeticion,
  FichaEquipo,
  RegistroPrueba,
  ResultadoItem,
} from '../../../core/api/modelos';
import { ResultadosService } from '../../../core/api/resultados.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { reaccionResultados } from '../../../shared/resultados/reaccion-resultados';
import { RegistroViaComponent } from '../../../shared/resultados/registro-via.component';
import { ClasificacionComponent } from './clasificacion.component';
import { DirectoResultadosService } from './directo-resultados.service';
import { categoriaElegida } from './clasificacion.util';
import { EdicionBloqueComponent } from './edicion-bloque.component';
import { FichaEquipoComponent } from './ficha-equipo.component';

/** Los tres niveles de "Resultados", cada uno con su dirección (spec 009, RF24). */
type Nivel = 'clasificacion' | 'ficha' | 'edicion';

/**
 * Apartado "Resultados" de la pantalla de la competición, en EN_CURSO y FINALIZADA (spec 009).
 * Es el CONTENEDOR: hace todas las llamadas y decide qué se ve, según la dirección:
 *  1. clasificación (`.../resultados`): categorías, buscador y tabla;
 *  2. ficha del equipo (`.../resultados/equipos/:equipoId`);
 *  3. edición de una prueba (`.../resultados/equipos/:equipoId/pruebas/:pruebaId`): la pantalla de
 *     registro de vía del monitor o los botones de nivel de un bloque (solo en EN_CURSO).
 *
 * El nivel sale de los inputs `equipoId` y `pruebaId`, que llegan de la dirección. Como la ruta es la
 * misma, Angular reutiliza este componente al pasar de un nivel a otro y la categoría elegida y la
 * búsqueda (signals de aquí) se conservan sin ir en la dirección (D17).
 *
 * Reacciones a los errores (RF14, RF24, D29, D37): una dirección que no vale lleva a la clasificación
 * SUSTITUYENDO la entrada del historial; RESULTADOS_CERRADOS avisa al contenedor para que recargue la
 * competición; PARTICIPANTE_NO_ENCONTRADO y RESULTADO_NO_ENCONTRADO recargan la ficha.
 */
@Component({
  selector: 'app-resultados',
  imports: [
    TraducirPipe,
    MensajesErrorComponent,
    ClasificacionComponent,
    FichaEquipoComponent,
    RegistroViaComponent,
    EdicionBloqueComponent,
    RouterLink,
  ],
  providers: [DirectoResultadosService],
  host: { class: 'vista-resultados' },
  template: `
    <section class="resultados">
      <app-mensajes-error [codigos]="codigos()" [individual]="individual()" />
      @if (directo.sinConexion()) {
        <p class="sen-conexion" role="status">{{ 'directo.sen_conexion' | t }}</p>
      }

      @switch (nivel()) {
        @case ('edicion') {
          @if (edicion(); as r) {
            <div class="nivel-estrecho">
              <div>
                <button type="button" class="boton secundario" [disabled]="enviando()" (click)="volverAFicha()">
                  {{ 'resultados.volver_ficha' | t }}
                </button>
              </div>
              <h2 class="titulo-edicion">
                {{ ficha() ? ficha()!.equipoNombre + ' · ' : '' }}{{ (r.tipo === 'VIA' ? 'prueba.via' : 'prueba.bloque') | t: { n: r.numero } }}
              </h2>
              @if (r.tipo === 'VIA') {
                <app-registro-via
                  [registro]="r"
                  [enviando]="enviando()"
                  (confirmar)="confirmarVia($event)"
                  (borrar)="borrar($event)"
                />
              } @else {
                <app-edicion-bloque
                  [registro]="r"
                  [enviando]="enviando()"
                  (elegido)="registrarBloque($event)"
                  (borrar)="borrar($event)"
                />
              }
            </div>
          }
        }
        @case ('ficha') {
          @if (finalizada() && clasificacionOculta()) {
            <p class="aviso-atencion aviso-publicacion">
              {{ 'publicacion.pendente' | t }}
              <a [routerLink]="['/competiciones', competicionId(), 'publico']">{{ 'publicacion.ir_publico' | t }}</a>
            </p>
          }
          @if (ficha(); as f) {
            <div class="nivel-ficha" tabindex="-1">
              <div>
                <button type="button" class="boton secundario" (click)="irAClasificacion()">
                  {{ 'ficha.volver' | t }}
                </button>
              </div>
              <app-ficha-equipo
                [ficha]="f"
                [individual]="individual()"
                [editable]="estado() === 'EN_CURSO'"
                (elegida)="irAEdicion($event)"
              />
            </div>
          }
        }
        @default {
          @if (finalizada() && clasificacionOculta()) {
            <p class="aviso-atencion aviso-publicacion">
              {{ 'publicacion.pendente' | t }}
              <a [routerLink]="['/competiciones', competicionId(), 'publico']">{{ 'publicacion.ir_publico' | t }}</a>
            </p>
          }
          @if (categoria(); as c) {
            <app-clasificacion
              [competicionId]="competicionId()"
              [categoria]="c"
              [categorias]="categorias()"
              [texto]="texto()"
              [individual]="individual()"
              [finalizada]="finalizada()"
              (categoriaCambiada)="categoriaId.set($event)"
              (textoCambiado)="texto.set($event)"
              (elegido)="irAFicha($event)"
            />
          } @else if (clasificacion() === null && codigos().length === 0) {
            <p class="suave">{{ 'comun.cargando' | t }}</p>
          }
        }
      }
    </section>
  `,
  styleUrl: './resultados.component.css',
})
export class ResultadosComponent {
  readonly competicionId = input.required<number>();
  /** Competición individual: los textos no hablan de equipos (RF38). */
  readonly individual = input(false);
  /** Estado de la competición: en FINALIZADA la clasificación es la final y la edición no existe (RF6, D37). */
  readonly estado = input.required<EstadoCompeticion>();
  /** Id del equipo de la dirección (ficha y edición); sin él, estamos en la clasificación. */
  readonly equipoId = input<string>();
  /** Id de la prueba de la dirección (edición). */
  readonly pruebaId = input<string>();
  /** La clasificación final sigue oculta (spec 010): la da el contenedor y solo sirve para el aviso con "Ir a «Público»" (spec 011, D78). */
  readonly clasificacionOculta = input(false);
  /** La competición ya no existe (otro organizador la eliminó): lo resuelve el contenedor. */
  readonly competicionNoEncontrada = output<void>();
  /** RESULTADOS_CERRADOS: la competición ya no está en curso; el contenedor la recarga (D29). */
  readonly resultadosCerrados = output<void>();
  /** Una lectura dice que la competición está FINALIZADA y el contenedor aún la tiene en EN_CURSO (D28). */
  readonly competicionFinalizada = output<void>();

  private readonly servicio = inject(ResultadosService);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  private readonly anfitrion: HTMLElement = inject(ElementRef).nativeElement;
  /** Directo de esta pestaña (D26): se crea y se destruye con el componente. */
  protected readonly directo = inject(DirectoResultadosService);

  protected readonly nivel = computed<Nivel>(() =>
    this.pruebaId() !== undefined ? 'edicion' : this.equipoId() !== undefined ? 'ficha' : 'clasificacion',
  );
  protected readonly finalizada = computed(() => this.estado() === 'FINALIZADA');

  protected readonly clasificacion = signal<Clasificacion | null>(null);
  /** null = la primera categoría (D3). Se conserva al ir a la ficha y volver (D17). */
  protected readonly categoriaId = signal<number | null>(null);
  protected readonly texto = signal('');
  protected readonly ficha = signal<FichaEquipo | null>(null);
  protected readonly edicion = signal<RegistroPrueba | null>(null);
  protected readonly codigos = signal<string[]>([]);
  protected readonly enviando = signal(false);

  /** La categoría que se ve: la elegida si sigue existiendo y, si no, la primera (D3, D16). */
  protected readonly categoria = computed(() => {
    const c = this.clasificacion();
    return c ? categoriaElegida(c, this.categoriaId()) : null;
  });
  protected readonly categorias = computed(() =>
    (this.clasificacion()?.categorias ?? []).map((c) => ({ categoriaId: c.categoriaId, nombre: c.nombre })),
  );

  /** Sube con cada lectura: la respuesta de una lectura vieja se ignora si ya se pidió otra. */
  private lectura = 0;

  constructor() {
    // Carga lo del nivel actual al abrir y cada vez que cambia la competición, el estado o la dirección.
    effect(() => {
      this.competicionId();
      this.estado();
      this.nivel();
      this.equipoId();
      this.pruebaId();
      untracked(() => this.cargarNivel());
    });

    // Directo (D23, RF18): solo en EN_CURSO y en la clasificación o la ficha; la edición no cambia sola.
    effect(() => {
      const id = this.competicionId();
      const activo = this.estado() === 'EN_CURSO' && this.nivel() !== 'edicion';
      untracked(() => (activo ? this.directo.iniciar(id) : this.directo.detener()));
    });
    inject(DestroyRef).onDestroy(() => this.directo.detener());

    // Cada aviso del directo (o turno de la consulta periódica) vuelve a leer lo que se ve (T-12).
    let ultimoReleer = this.directo.releer();
    effect(() => {
      const n = this.directo.releer();
      untracked(() => {
        if (n === ultimoReleer) {
          return;
        }
        ultimoReleer = n;
        if (this.nivel() === 'clasificacion') {
          this.cargarClasificacion(true);
        } else if (this.nivel() === 'ficha') {
          this.cargarFicha(true);
        }
      });
    });

    effect(() => {
      if (this.directo.finalizada()) {
        untracked(() => this.competicionFinalizada.emit());
      }
    });
    effect(() => {
      if (this.directo.noEncontrada()) {
        untracked(() => this.competicionNoEncontrada.emit());
      }
    });
  }

  // ---- Navegación (cada nivel tiene su dirección, RF24) ----

  private base(): (string | number)[] {
    return ['/competiciones', this.competicionId(), 'resultados'];
  }

  private ir(comandos: (string | number)[], reemplazar: boolean): void {
    void this.router.navigate(comandos, reemplazar ? { replaceUrl: true } : {});
  }

  protected irAFicha(equipoId: number | string, reemplazar = false): void {
    if (!reemplazar) {
      this.codigos.set([]);
    }
    this.ir([...this.base(), 'equipos', equipoId], reemplazar);
  }

  protected irAEdicion(pruebaId: number): void {
    this.codigos.set([]);
    this.ir([...this.base(), 'equipos', this.equipoId()!, 'pruebas', pruebaId], false);
  }

  /** `reemplazar` = corrección de una dirección que no vale: sustituye la entrada del historial (D37). */
  protected irAClasificacion(reemplazar = false): void {
    if (!reemplazar) {
      this.codigos.set([]);
    }
    this.ir(this.base(), reemplazar);
  }

  protected volverAFicha(): void {
    this.irAFicha(this.equipoId()!);
  }

  // ---- Lecturas ----

  private cargarNivel(): void {
    switch (this.nivel()) {
      case 'clasificacion':
        this.ficha.set(null);
        this.edicion.set(null);
        this.cargarClasificacion();
        break;
      case 'ficha':
        this.edicion.set(null);
        this.cargarFicha();
        break;
      default:
        if (this.finalizada()) {
          // La edición no existe con la competición terminada: a la clasificación final, sin aviso (D37).
          this.irAClasificacion(true);
          return;
        }
        this.cargarEdicion();
    }
  }

  /**
   * `relectura` = la pide el directo: la vista no se vacía (la respuesta nueva sustituye a la vieja),
   * se conserva el foco (T-12) y un fallo de red no muestra error, solo lo anota el directo (D25).
   */
  private cargarClasificacion(relectura = false): void {
    const n = ++this.lectura;
    const restaurarFoco = relectura ? this.capturarFoco('.tabla', 'data-equipo', 'a.ver-ficha') : null;
    this.servicio.clasificacion(this.competicionId()).subscribe({
      next: (c) => {
        if (n === this.lectura) {
          this.clasificacion.set(c);
          this.directo.lecturaOk();
          restaurarFoco?.();
          this.avisarSiFinalizada(c.estadoCompeticion);
        }
      },
      error: (err) => {
        if (n === this.lectura) {
          this.errorDeLectura(err, relectura);
        }
      },
    });
  }

  /** Error al leer clasificación o ficha: informa al directo y, salvo caída de red en una relectura, lo muestra. */
  private errorDeLectura(err: unknown, relectura: boolean): void {
    const sinRed = err instanceof HttpErrorResponse && (err.status === 0 || err.status >= 500);
    this.directo.lecturaFallida(sinRed);
    if (relectura && sinRed) {
      return;
    }
    this.fallar(extraerCodigos(err), true);
  }

  /**
   * Antes de cambiar los datos, apunta qué elemento de `contenedor` tiene el foco (por su atributo
   * `atributo`) y devuelve la función que lo devuelve después de pintar (T-12, D34): al "Ver ficha" /
   * tarjeta del mismo elemento si sigue en pantalla o, si no, al contenedor. Null si el foco no estaba ahí.
   */
  private capturarFoco(contenedor: string, atributo: string, enfocable: string): (() => void) | null {
    const activo = document.activeElement;
    if (!activo || !this.anfitrion.contains(activo) || !activo.closest(contenedor)) {
      return null;
    }
    const id = activo.closest(`[${atributo}]`)?.getAttribute(atributo) ?? null;
    if (id === null && !activo.matches(contenedor)) {
      return null; // foco en otra cosa del contenedor (p. ej. "Volver"): no se toca
    }
    return () =>
      afterNextRender(
        () => {
          const destino =
            (id !== null
              ? this.anfitrion.querySelector<HTMLElement>(`[${atributo}="${id}"] ${enfocable}`) ??
                this.anfitrion.querySelector<HTMLElement>(`${enfocable}[${atributo}="${id}"]`)
              : null) ?? this.anfitrion.querySelector<HTMLElement>(contenedor);
          destino?.focus();
        },
        { injector: this.injector },
      );
  }

  private cargarFicha(relectura = false): void {
    const id = Number(this.equipoId());
    if (Number.isNaN(id)) {
      // Una dirección con un id que no es un número es una ficha que no existe (RF24).
      this.fallar(['EQUIPO_NO_ENCONTRADO'], true);
      return;
    }
    if (this.ficha()?.equipoId !== id) {
      this.ficha.set(null);
    }
    const n = ++this.lectura;
    const restaurarFoco = relectura ? this.capturarFoco('.nivel-ficha', 'data-prueba', 'button') : null;
    this.servicio.ficha(this.competicionId(), id).subscribe({
      next: (f) => {
        if (n === this.lectura) {
          this.ficha.set(f);
          this.directo.lecturaOk();
          restaurarFoco?.();
          this.avisarSiFinalizada(f.estadoCompeticion);
        }
      },
      error: (err) => {
        if (n === this.lectura) {
          this.errorDeLectura(err, relectura);
        }
      },
    });
  }

  private cargarEdicion(): void {
    const equipo = Number(this.equipoId());
    const prueba = Number(this.pruebaId());
    if (Number.isNaN(equipo)) {
      this.fallar(['EQUIPO_NO_ENCONTRADO'], true);
      return;
    }
    if (Number.isNaN(prueba)) {
      this.fallar(['PRUEBA_NO_ENCONTRADA'], true);
      return;
    }
    if (this.edicion()?.pruebaId !== prueba) {
      this.edicion.set(null);
    }
    if (this.ficha()?.equipoId !== equipo) {
      this.ficha.set(null);
    }
    const n = ++this.lectura;
    if (this.ficha() === null) {
      this.leerNombreDelEquipo(equipo, n);
    }
    this.servicio.prueba(this.competicionId(), prueba, equipo).subscribe({
      next: (r) => {
        if (n === this.lectura) {
          this.edicion.set(r);
        }
      },
      error: (err) => {
        if (n === this.lectura) {
          this.fallar(extraerCodigos(err), true);
        }
      },
    });
  }

  /**
   * Al entrar o recargar directamente en la edición, la ficha no está cargada y el título
   * "<equipo> · B3" no tendría el nombre: se lee también la ficha (decisión de Jorge, sin cambios en el
   * back). Un error aquí se ignora: la lectura de la prueba informa de lo que haga falta y el título
   * se queda sin el nombre.
   */
  private leerNombreDelEquipo(equipo: number, lectura: number): void {
    this.servicio.ficha(this.competicionId(), equipo).subscribe({
      next: (f) => {
        if (lectura === this.lectura) {
          this.ficha.set(f);
        }
      },
      error: () => undefined,
    });
  }

  /** D28: una lectura que dice FINALIZADA con el contenedor aún en EN_CURSO: que él relea la competición. */
  private avisarSiFinalizada(estadoLeido: EstadoCompeticion): void {
    if (estadoLeido === 'FINALIZADA' && this.estado() === 'EN_CURSO') {
      this.competicionFinalizada.emit();
    }
  }

  // ---- Escrituras ----

  /** Vía: confirmar envía solo las personas cambiadas, todo o nada; después, de vuelta a la ficha actualizada. */
  protected confirmarVia(items: ResultadoItem[]): void {
    this.enviar(items, () => this.volverAFicha());
  }

  /** Bloque: tocar un nivel lo registra o lo cambia y nunca borra (RF13 de la 005). */
  protected registrarBloque(item: ResultadoItem): void {
    this.enviar([item], () => this.cargarEdicion());
  }

  protected borrar(participanteId: number): void {
    const pruebaId = this.edicion()?.pruebaId;
    if (pruebaId === undefined) {
      return;
    }
    this.codigos.set([]);
    this.enviando.set(true);
    this.servicio.borrar(this.competicionId(), pruebaId, participanteId).subscribe({
      next: () => {
        this.enviando.set(false);
        this.cargarEdicion();
      },
      error: (err) => {
        this.enviando.set(false);
        this.fallar(extraerCodigos(err), false);
      },
    });
  }

  private enviar(items: ResultadoItem[], alExito: () => void): void {
    const pruebaId = this.edicion()?.pruebaId;
    if (pruebaId === undefined) {
      return;
    }
    this.codigos.set([]);
    this.enviando.set(true);
    this.servicio.registrar(this.competicionId(), pruebaId, items).subscribe({
      next: () => {
        this.enviando.set(false);
        alExito();
      },
      error: (err) => {
        this.enviando.set(false);
        this.fallar(extraerCodigos(err), false);
      },
    });
  }

  /**
   * Error de cualquier llamada (RF14, RF24, D29, D37). Se muestra traducido y, según el código, se
   * corrige la dirección o se avisa al contenedor. `deLectura` distingue una dirección que no vale
   * (al CARGAR) de un error al registrar o borrar.
   */
  private fallar(codigos: string[], deLectura: boolean): void {
    if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
      this.competicionNoEncontrada.emit();
      return;
    }
    if (codigos.includes('RESULTADOS_CERRADOS')) {
      // D29: siempre a la clasificación final; el contenedor recarga la competición con el aviso.
      if (this.nivel() !== 'clasificacion') {
        this.ir(this.base(), true);
      }
      this.resultadosCerrados.emit();
      return;
    }
    this.codigos.set(codigos);
    if (
      deLectura &&
      this.nivel() !== 'clasificacion' &&
      (codigos.includes('EQUIPO_NO_ENCONTRADO') || codigos.includes('PRUEBA_NO_ENCONTRADA'))
    ) {
      this.ir(this.base(), true);
      return;
    }
    if (reaccionResultados(codigos) === 'recargar' && this.nivel() === 'edicion') {
      // Se pierden las marcas no enviadas: vuelve la ficha con los datos actuales.
      this.ir([...this.base(), 'equipos', this.equipoId()!], false);
    }
  }
}
