import { DOCUMENT } from '@angular/common';
import {
  afterNextRender,
  AfterViewInit,
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  Injector,
  input,
  OnInit,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { Meta } from '@angular/platform-browser';
import { CategoriaParticipante } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { enlacePublico } from '../../core/publica/enlace-publico';
import { QrComponent } from '../../shared/qr.component';
import { cambiosAnimables, CambiosAnimables } from './animaciones.util';
import {
  arrancar,
  conEquipos,
  duracionMs,
  filasDePagina,
  paginas,
  Paso,
  siguiente,
  trasLectura,
} from './carrusel.util';
import { DirectoPublicoService } from './directo-publico.service';
import { BLOQUEO_PANTALLA, BloqueoActivo, MENOS_MOVIMIENTO, OBSERVAR_TAMANO } from './publica.tokens';
import { SeguimientoPublicoService } from './seguimiento-publico.service';

/** Alto de una fila en px (P19): las filas por página salen de dividir el alto de la zona entre este valor (C2). */
const ALTO_FILA = 64;
/** Filas por página mientras no se haya medido la zona (1920 x 1080). */
const POR_PAGINA_INICIAL = 12;
/** Los controles se ocultan, con el cursor, tras 3 s sin mover el ratón ni tocar la pantalla (D20, D64). */
const OCULTAR_CONTROLES_MS = 3_000;
/** Duración de la cuenta de los puntos y del deslizamiento (D28: 1 s como máximo). */
const CUENTA_MS = 800;
/** Duración del destello de la fila (D52). */
const DESTELLO_MS = 2_000;
/** Duración del fundido de las filas que entran en la página (P18). */
const ENTRADA_MS = 300;
/** Entrada de las filas de una página (D74): cada una sube y aparece en 300 ms, 60 ms después de la anterior. */
const ENTRADA_FILA_MS = 300;
const ENTRE_FILAS_MS = 60;
/** Lo que tarda en estar completa una página de `n` filas: la última espera (n - 1) * 60 ms y luego dura 300 ms (12 filas: 960 ms). */
const entradaFilasMs = (n: number): number => (n - 1) * ENTRE_FILAS_MS + ENTRADA_FILA_MS;

type Modo = 'cargando' | 'fin' | 'non_empezou' | 'oculta' | 'vacia' | 'carrusel';

/**
 * Modo pantalla para el televisor (spec 011, 3.5): la ruta `/p/:codigo/pantalla`. Fondo oscuro, cabecera con la
 * zona reservada del QR y, según el estado (misma prioridad que el móvil, D47), un texto en grande o el carrusel
 * de categorías con cortinilla, páginas de 10 s y animaciones de nivel 1 (deslizar, contar y destellar, D53).
 * Todo lo que cambia con el tiempo lo decide `SeguimientoPublicoService`; el carrusel, `carrusel.util.ts` (lógica
 * pura); aquí se programan los temporizadores y se pinta. Las medidas van en px fijos (P19, D52): 64 px por fila,
 * cabecera de 176 px, título de 72 px y 48 px de márgenes; 1080 - 176 - 72 - 48 = 784 px = 12 filas, y a 720 px, 6.
 * Nada de lo que depende del navegador (movimiento reducido, medir, pantalla encendida) se usa directamente: va
 * por tokens (`publica.tokens.ts`) para poder sustituirlo en los tests.
 */
@Component({
  selector: 'app-pantalla-publica',
  imports: [TraducirPipe, QrComponent],
  providers: [SeguimientoPublicoService, DirectoPublicoService],
  host: {
    class: 'pantalla-publica',
    '[class.sin-cursor]': '!controlesVisibles()',
    '(pointermove)': 'mostrarControles()',
    '(pointerdown)': 'mostrarControles()',
    '(touchstart)': 'mostrarControles()',
    '(keydown)': 'mostrarControles()',
  },
  template: `
    <header class="cabecera">
      @if (cabecera(); as d) {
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
      } @else {
        <div class="titulos"></div>
      }
      <div class="derecha">
        @if (mostrarQr()) {
          <div class="siguea">
            <span>{{ 'publica.siguea' | t }}</span>
            <app-qr class="qr" [texto]="enlace()" />
          </div>
        }
        <span class="marca"
          >{{ 'marca.inicio' | t }}<span>{{ 'marca.fin' | t }}</span></span
        >
      </div>
    </header>

    <main class="cuerpo">
      <div class="titulo">
        @if (vista(); as v) {
          <h2 [class.animada]="animaciones()" [class.alterna]="alterna()">
            {{ v.nombre }}
            @if (v.total > 1) {
              <span class="paxina">{{ 'publica.paxina' | t: { n: v.pagina + 1, total: v.total } }}</span>
            }
          </h2>
        }
      </div>
      <div class="zona" #zona>
        @if (textoCuerpo(); as texto) {
          <p class="texto-grande">{{ texto | t }}</p>
        } @else if (cortinilla(); as c) {
          <div class="cortinilla" [class.animada]="animaciones()">
            <p class="cortinilla-categoria">{{ c.nombre }}</p>
            <p class="cortinilla-competicion">{{ c.competicion }}</p>
          </div>
        } @else if (logo()) {
          <div class="pantalla-logo" role="img" [attr.aria-label]="'publica.logotipo' | t" [class.animada]="animaciones()">
            <span class="marca-grande" aria-hidden="true"
              >{{ 'marca.inicio' | t }}<span>{{ 'marca.fin' | t }}</span></span
            >
          </div>
        } @else if (vista(); as v) {
          <ol class="filas" [class.entrada]="enEntrada()">
            <!-- Cada entrada de página cambia la clave y recrea la lista: la animación CSS vuelve a empezar (P32). -->
            @for (k of [entradaPagina()]; track k) {
              @for (f of v.filas; track f.equipoId) {
                <li
                  class="fila"
                  [attr.data-equipo]="f.equipoId"
                  [style.--i]="$index"
                  [class.destella]="destellan().has(f.equipoId)"
                  [class.entra]="entrando().has(f.equipoId)"
                  [class.podio-1]="f.posicion === 1 && f.puntos > 0"
                  [class.podio-2]="f.posicion === 2 && f.puntos > 0"
                  [class.podio-3]="f.posicion === 3 && f.puntos > 0"
                >
                  <span
                    class="posicion"
                    [attr.aria-label]="f.empate ? ('clasificacion.posicion_empate_accesible' | t: { n: f.posicion }) : null"
                    >{{ 'clasificacion.posicion' | t: { n: f.posicion } }}</span
                  >
                  <span class="nombre">{{ f.nombre }}</span>
                  <span class="puntos"
                    ><span class="numero">{{ contando()[f.equipoId] ?? f.puntos }}</span
                    ><span class="pts"> {{ 'puntos.unidad' | t }}</span></span
                  >
                </li>
              }
            }
          </ol>
        }
      </div>
    </main>

    <div class="controles" [class.ocultos]="!controlesVisibles()">
      <button type="button" class="control" (click)="alternarPantallaCompleta()">
        {{ (pantallaCompleta() ? 'publica.sair_pantalla_completa' : 'publica.pantalla_completa') | t }}
      </button>
    </div>
  `,
  styleUrl: './pantalla-publica.component.css',
})
export class PantallaPublicaComponent implements OnInit, AfterViewInit {
  protected readonly seguimiento = inject(SeguimientoPublicoService);
  private readonly meta = inject(Meta);
  private readonly destroyRef = inject(DestroyRef);
  private readonly injector = inject(Injector);
  private readonly doc = inject(DOCUMENT);
  private readonly observarTamano = inject(OBSERVAR_TAMANO);
  private readonly pedirBloqueo = inject(BLOQUEO_PANTALLA);
  private readonly menosMovimiento = inject(MENOS_MOVIMIENTO);
  private readonly zona = viewChild.required<ElementRef<HTMLElement>>('zona');

  /** Código de la dirección `/p/:codigo/pantalla` (llega de la ruta). */
  readonly codigo = input.required<string>();

  protected readonly animaciones = computed(() => !this.menosMovimiento());
  protected readonly enlace = computed(() => enlacePublico(this.codigo()));

  // Carrusel (P16)
  protected readonly paso = signal<Paso | null>(null);
  private readonly porPagina = signal(POR_PAGINA_INICIAL);
  private medido = false;
  /** Qué arrancó el carrusel por última vez (el estado, o null sin carrusel): al cambiar, arranca con cortinilla (D48). */
  private claveArranque: string | null | undefined = undefined;
  private temporizadorPaso: ReturnType<typeof setTimeout> | null = null;

  // Controles (P22)
  protected readonly controlesVisibles = signal(true);
  protected readonly pantallaCompleta = signal(false);
  private temporizadorControles: ReturnType<typeof setTimeout> | null = null;

  // Animaciones (P18)
  /** Valor que se muestra mientras cuenta (equipoId -> puntos); sin entrada, el del servidor. */
  protected readonly contando = signal<Record<number, number>>({});
  protected readonly destellan = signal<ReadonlySet<number>>(new Set());
  protected readonly entrando = signal<ReadonlySet<number>>(new Set());
  /** Las categorías de la lectura anterior: con ellas se sabe qué se veía en la página antes de pintar la nueva. */
  private datosPrevios: CategoriaParticipante[] | null = null;
  private cuenta: number | null = null;
  private readonly temporizadoresDestello = new Map<number, ReturnType<typeof setTimeout>>();
  private temporizadorEntrada: ReturnType<typeof setTimeout> | null = null;

  // Entrada de las filas (P32, D74)
  /** Sube cada vez que se muestra una página: cambia la clave del `@for` exterior y las filas se recrean. */
  protected readonly entradaPagina = signal(0);
  /** Mientras las filas van entrando (dura `entradaFilasMs`). */
  protected readonly enEntrada = signal(false);
  private temporizadorFilas: ReturnType<typeof setTimeout> | null = null;
  /** Llegó una relectura durante la entrada: se aplica al terminar (solo la última, se vuelve a leer `datos()`). */
  private lecturaPendiente = false;

  private bloqueo: BloqueoActivo | null = null;
  private destruida = false;

  /**
   * Las categorías que se ven. Casi siempre son las de la última lectura, pero durante la entrada de las filas la
   * lectura nueva espera (D74) y aquí siguen las anteriores hasta que termina.
   */
  private readonly categoriasVisibles = signal<CategoriaParticipante[]>([]);
  protected readonly categorias = this.categoriasVisibles.asReadonly();

  /** La cabecera solo se pinta con una dirección válida: con D31 queda el logotipo y nada más. */
  protected readonly cabecera = computed(() => (this.seguimiento.fin() ? null : this.seguimiento.datos()));
  protected readonly mostrarQr = computed(() => this.cabecera() !== null);

  /** Qué se ve, con la prioridad de D47 (el estado prima sobre "oculta"). */
  private readonly modo = computed<Modo>(() => {
    const d = this.seguimiento.datos();
    if (this.seguimiento.fin()) {
      return 'fin';
    }
    if (!d) {
      return 'cargando';
    }
    if (d.estado === 'BORRADOR' || d.estado === 'INSCRIPCION_ABIERTA') {
      return 'non_empezou';
    }
    if (d.oculta) {
      return 'oculta';
    }
    return conEquipos(d.categorias).length === 0 ? 'vacia' : 'carrusel';
  });

  /** Clave del texto en grande, o null si lo que se ve es el carrusel (o nada, mientras carga). */
  protected readonly textoCuerpo = computed<string | null>(() => {
    switch (this.modo()) {
      case 'fin':
        return this.seguimiento.fin() === 'caducada' ? 'publica.caducada' : 'publica.non_atopada';
      case 'non_empezou':
        return 'publica.non_empezou';
      case 'oculta':
        return 'participante.clasificacion.oculta.' + this.seguimiento.datos()!.estado;
      case 'vacia':
        return 'publica.ninguen_inscrito';
      default:
        return null;
    }
  });

  protected readonly cortinilla = computed(() => {
    const p = this.paso();
    if (this.modo() !== 'carrusel' || p?.tipo !== 'cortinilla') {
      return null;
    }
    const c = this.categorias().find((x) => x.categoriaId === p.categoriaId);
    return c ? { nombre: c.nombre, competicion: this.seguimiento.datos()!.competicion } : null;
  });

  /** La pantalla del logotipo de Klasifika que cierra cada vuelta (D75). */
  protected readonly logo = computed(() => this.modo() === 'carrusel' && this.paso()?.tipo === 'logo');

  /** La página que se ve: categoría, número de página y filas. */
  protected readonly vista = computed(() => {
    const p = this.paso();
    if (this.modo() !== 'carrusel' || p?.tipo !== 'pagina') {
      return null;
    }
    const c = this.categorias().find((x) => x.categoriaId === p.categoriaId);
    if (!c) {
      return null;
    }
    const porPagina = this.porPagina();
    return {
      nombre: c.nombre,
      pagina: p.pagina,
      total: paginas(c.equipos.length, porPagina),
      filas: filasDePagina(this.categorias(), p.categoriaId, p.pagina, porPagina),
    };
  });

  /**
   * Cuenta los pasos del carrusel. Su paridad cambia con cada página nueva: la clase `alterna` cambia el nombre de
   * la animación CSS (mismos fotogramas, otro nombre) y así el fundido se repite sin volver a crear las filas.
   */
  private readonly numeroPaso = signal(0);
  protected readonly alterna = computed(() => this.numeroPaso() % 2 === 1);

  constructor() {
    // Una lectura nueva: arrancar el carrusel (con cortinilla) si cambió lo que lo arranca (D48), o ajustarlo a los
    // datos nuevos (D26, D49) y animar lo que cambió en la página visible (RF22).
    effect(() => {
      const modo = this.modo();
      const d = this.seguimiento.datos();
      untracked(() => this.alCambiarDatos(modo, d?.estado ?? null, d?.categorias ?? []));
    });
    // Cada paso se queda su tiempo (cortinilla 2 s, página 10 s) y pasa al siguiente (C1, C7).
    effect((onCleanup) => {
      const p = this.paso();
      untracked(() => {
        this.numeroPaso.update((n) => n + 1);
        this.alMostrarPaso(p);
      });
      if (!p) {
        return;
      }
      // Con la pantalla fija `siguiente` devuelve el mismo objeto y la signal no avisa: el temporizador se vuelve
      // a armar él solo (sin tocar `paso`, así no se repite el fundido) para notar si luego hay más páginas o categorías.
      let id: ReturnType<typeof setTimeout>;
      const armar = (): void => {
        id = setTimeout(
          () => {
            this.temporizadorPaso = null;
            const s = siguiente(p, this.categorias(), this.porPagina());
            if (s === p) {
              armar();
            } else {
              this.paso.set(s);
            }
          },
          duracionMs(p, untracked(this.animaciones)),
        );
        this.temporizadorPaso = id;
      };
      armar();
      onCleanup(() => clearTimeout(id));
    });
  }

  ngOnInit(): void {
    // D30, P23: que los buscadores no la indexen mientras la pantalla está abierta.
    const etiqueta = this.meta.addTag({ name: 'robots', content: 'noindex' }, true);
    this.destroyRef.onDestroy(() => {
      this.destruida = true;
      if (etiqueta) {
        this.meta.removeTagElement(etiqueta);
      }
      this.seguimiento.detener();
      this.limpiar();
    });
    this.seguimiento.iniciar(this.codigo());
    this.mostrarControles();
    void this.pedirBloqueoPantalla();
    this.doc.addEventListener('visibilitychange', this.alCambiarVisibilidad);
    this.doc.addEventListener('fullscreenchange', this.alCambiarPantallaCompleta);
  }

  ngAfterViewInit(): void {
    const desconectar = this.observarTamano(this.zona().nativeElement, (alto) => this.alMedir(alto));
    this.destroyRef.onDestroy(desconectar);
  }

  /** Muestra los controles y el cursor y reinicia los 3 s para ocultarlos (D20, D64). */
  protected mostrarControles(): void {
    this.controlesVisibles.set(true);
    if (this.temporizadorControles !== null) {
      clearTimeout(this.temporizadorControles);
    }
    this.temporizadorControles = setTimeout(() => {
      this.temporizadorControles = null;
      this.controlesVisibles.set(false);
    }, OCULTAR_CONTROLES_MS);
  }

  protected alternarPantallaCompleta(): void {
    const resultado = this.doc.fullscreenElement
      ? this.doc.exitFullscreen?.()
      : this.doc.documentElement.requestFullscreen?.();
    // El navegador puede negarla (por ejemplo, sin un gesto del usuario): no pasa nada.
    Promise.resolve(resultado).catch(() => {});
  }

  /** Entrar o salir de pantalla completa cambia el tamaño: vuelve a la primera página, sin cortinilla (RF24, D52). */
  private readonly alCambiarPantallaCompleta = (): void => {
    this.pantallaCompleta.set(!!this.doc.fullscreenElement);
    this.reiniciarPagina();
  };

  /** El navegador suelta el bloqueo al ocultar la pestaña: al volver a verla se pide otra vez (RF18). */
  private readonly alCambiarVisibilidad = (): void => {
    if (this.doc.visibilityState === 'visible') {
      void this.pedirBloqueoPantalla();
    }
  };

  private async pedirBloqueoPantalla(): Promise<void> {
    try {
      const bloqueo = await this.pedirBloqueo();
      if (!bloqueo) {
        return;
      }
      if (this.destruida) {
        await bloqueo.release();
      } else {
        this.bloqueo = bloqueo;
      }
    } catch {
      // Sin bloqueo disponible o denegado: la pantalla funciona igual (D29).
    }
  }

  /** Alto de la zona de las filas medido: calcula las filas por página (C2, D52). */
  private alMedir(alto: number): void {
    if (alto <= 0) {
      return;
    }
    const n = Math.max(1, Math.floor(alto / ALTO_FILA));
    const primera = !this.medido;
    this.medido = true;
    if (n === this.porPagina()) {
      return;
    }
    this.porPagina.set(n);
    if (primera) {
      // La primera medida ajusta lo que hubiera sin reiniciar nada (la cortinilla de arranque sigue).
      this.paso.update((p) => (p ? trasLectura(p, this.categorias(), n) : p));
    } else {
      this.reiniciarPagina();
    }
  }

  /** Primera página de la categoría actual, sin cortinilla y con los 10 s desde cero (RF24). */
  private reiniciarPagina(): void {
    const p = this.paso();
    // Durante el logotipo no hay categoría actual: sigue su curso y después viene la cortinilla de la primera.
    if (p && p.tipo !== 'logo') {
      this.paso.set({ tipo: 'pagina', categoriaId: p.categoriaId, pagina: 0 });
    }
  }

  /**
   * Se muestra un paso nuevo. Una página con filas arranca la entrada fila a fila (sin reducir movimiento); lo demás
   * (cortinilla, sin carrusel o reducir movimiento) la termina y aplica lo que hubiera esperando.
   */
  private alMostrarPaso(p: Paso | null): void {
    const n = p?.tipo === 'pagina' && this.animaciones() ? (this.vista()?.filas.length ?? 0) : 0;
    if (n === 0) {
      this.terminarEntrada();
      return;
    }
    this.entradaPagina.update((k) => k + 1);
    this.enEntrada.set(true);
    if (this.temporizadorFilas !== null) {
      clearTimeout(this.temporizadorFilas);
    }
    this.temporizadorFilas = setTimeout(() => this.terminarEntrada(), entradaFilasMs(n));
  }

  /** Fin de la entrada: se aplica la última relectura que llegó mientras tanto, con las animaciones de RF22. */
  private terminarEntrada(): void {
    if (this.temporizadorFilas !== null) {
      clearTimeout(this.temporizadorFilas);
      this.temporizadorFilas = null;
    }
    this.enEntrada.set(false);
    if (this.lecturaPendiente) {
      this.lecturaPendiente = false;
      const d = this.seguimiento.datos();
      this.alCambiarDatos(this.modo(), d?.estado ?? null, d?.categorias ?? []);
    }
  }

  private alCambiarDatos(modo: Modo, estado: string | null, categorias: CategoriaParticipante[]): void {
    const clave = modo === 'carrusel' ? estado : null;
    if (clave === this.claveArranque && this.enEntrada()) {
      // Recrear la lista en plena entrada rompería el deslizamiento de la fila que cambia: se espera al final.
      this.lecturaPendiente = true;
      return;
    }
    const previos = this.datosPrevios;
    this.datosPrevios = categorias;
    this.categoriasVisibles.set(categorias);

    if (clave !== this.claveArranque) {
      // Arranca el carrusel (al cargar, al volver a mostrar la clasificación, al pasar a "Clasificación final") o se para.
      this.claveArranque = clave;
      this.lecturaPendiente = false;
      this.enEntrada.set(false);
      this.paso.set(clave === null ? null : arrancar(categorias));
      this.cancelarAnimaciones();
      return;
    }
    const antes = this.paso();
    if (antes === null) {
      return;
    }
    const despues = trasLectura(antes, categorias, this.porPagina());
    this.paso.set(despues);
    // Solo se anima lo que cambia en la página que se está viendo, sin cortinilla ni cambio de página (D26, D27).
    if (despues === antes && antes.tipo === 'pagina' && previos !== null && this.animaciones()) {
      const porPagina = this.porPagina();
      const cambios = cambiosAnimables(
        filasDePagina(previos, antes.categoriaId, antes.pagina, porPagina),
        filasDePagina(categorias, antes.categoriaId, antes.pagina, porPagina),
      );
      if (cambios.puntos.length > 0 || cambios.entran.length > 0 || cambios.salen.length > 0) {
        this.animar(cambios);
      }
    }
  }

  /**
   * Animación de una lectura en la página visible (P18). Se llama antes de que Angular pinte los datos nuevos: se
   * guardan las posiciones de las filas, se pinta y, en `afterNextRender`, cada fila que se movió se anima desde
   * su sitio anterior (FLIP). Los puntos que cambiaron cuentan y destellan; los que solo se mueven, solo se deslizan.
   */
  private animar(cambios: CambiosAnimables): void {
    const antes = this.posiciones();
    afterNextRender(
      () => {
        this.zona()
          .nativeElement.querySelectorAll<HTMLElement>('[data-equipo]')
          .forEach((el) => {
            const anterior = antes.get(Number(el.dataset['equipo']));
            if (anterior === undefined || typeof el.animate !== 'function') {
              return;
            }
            const delta = anterior - el.getBoundingClientRect().top;
            if (delta !== 0) {
              el.animate([{ transform: `translateY(${delta}px)` }, { transform: 'none' }], {
                duration: CUENTA_MS,
                easing: 'ease',
              });
            }
          });
      },
      { injector: this.injector },
    );

    if (cambios.entran.length > 0) {
      this.entrando.set(new Set(cambios.entran));
      if (this.temporizadorEntrada !== null) {
        clearTimeout(this.temporizadorEntrada);
      }
      this.temporizadorEntrada = setTimeout(() => {
        this.temporizadorEntrada = null;
        this.entrando.set(new Set());
      }, ENTRADA_MS);
    }
    if (cambios.puntos.length > 0) {
      this.contarPuntos(cambios.puntos);
      this.destellar(cambios.puntos.map((c) => c.equipoId));
    }
  }

  private posiciones(): Map<number, number> {
    const mapa = new Map<number, number>();
    this.zona()
      .nativeElement.querySelectorAll<HTMLElement>('[data-equipo]')
      .forEach((el) => mapa.set(Number(el.dataset['equipo']), el.getBoundingClientRect().top));
    return mapa;
  }

  /**
   * Los puntos cuentan del valor viejo al nuevo en `CUENTA_MS` (D28). Si ya había una cuenta en marcha, la nueva
   * parte del valor que se estaba viendo. Al terminar se quita el valor intermedio: queda el del servidor (RF29).
   */
  private contarPuntos(cambios: { equipoId: number; desde: number; hasta: number }[]): void {
    const actual = this.contando();
    this.cancelarCuenta();
    const desde = new Map(cambios.map((c) => [c.equipoId, actual[c.equipoId] ?? c.desde]));
    this.contando.set(Object.fromEntries(desde));
    let inicio: number | null = null;
    const fotograma = (t: number) => {
      inicio ??= t;
      const k = Math.min(1, (t - inicio) / CUENTA_MS);
      if (k >= 1) {
        this.cuenta = null;
        this.contando.set({});
        return;
      }
      this.contando.set(
        Object.fromEntries(
          cambios.map((c) => [c.equipoId, Math.round(desde.get(c.equipoId)! + (c.hasta - desde.get(c.equipoId)!) * k)]),
        ),
      );
      this.cuenta = requestAnimationFrame(fotograma);
    };
    this.cuenta = requestAnimationFrame(fotograma);
  }

  private destellar(ids: number[]): void {
    this.destellan.update((s) => new Set([...s, ...ids]));
    for (const id of ids) {
      const previo = this.temporizadoresDestello.get(id);
      if (previo !== undefined) {
        clearTimeout(previo);
      }
      this.temporizadoresDestello.set(
        id,
        setTimeout(() => {
          this.temporizadoresDestello.delete(id);
          this.destellan.update((s) => new Set([...s].filter((x) => x !== id)));
        }, DESTELLO_MS),
      );
    }
  }

  private cancelarCuenta(): void {
    if (this.cuenta !== null) {
      cancelAnimationFrame(this.cuenta);
      this.cuenta = null;
    }
  }

  private cancelarAnimaciones(): void {
    this.cancelarCuenta();
    this.contando.set({});
    this.destellan.set(new Set());
    this.entrando.set(new Set());
  }

  private limpiar(): void {
    for (const t of [
      this.temporizadorPaso,
      this.temporizadorControles,
      this.temporizadorEntrada,
      this.temporizadorFilas,
    ]) {
      if (t !== null) {
        clearTimeout(t);
      }
    }
    this.temporizadoresDestello.forEach((t) => clearTimeout(t));
    this.temporizadoresDestello.clear();
    this.cancelarCuenta();
    this.doc.removeEventListener('visibilitychange', this.alCambiarVisibilidad);
    this.doc.removeEventListener('fullscreenchange', this.alCambiarPantallaCompleta);
    if (this.bloqueo) {
      void this.bloqueo.release().catch(() => {});
      this.bloqueo = null;
    }
  }
}
