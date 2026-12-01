import { Component, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { CompeticionesService } from '../../../core/api/competiciones.service';
import { extraerCampos, extraerCodigos } from '../../../core/api/errores';
import {
  CompeticionDetalle,
  ConfiguracionRequest,
  EstadoCompeticion,
  ValoresConfiguracion,
  VisibilidadDto,
} from '../../../core/api/modelos';
import { AvisoService } from '../../../core/avisos/aviso.service';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { DialogoConfirmacionComponent } from '../../../shared/dialogo-confirmacion.component';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { ParejasComponent } from '../parejas/parejas.component';
import { ResultadosComponent } from '../resultados/resultados.component';
import { Apartado, apartadoTrasCambio, resolverApartado } from './apartados';
import { AccionesFinalComponent } from './acciones-final.component';
import { AvisoBorradoDatosComponent } from './aviso-borrado-datos.component';
import { BotonEstadoComponent } from './boton-estado.component';
import { CabeceraCompeticionComponent } from './cabecera-competicion.component';
import { CasillaFinalizarComponent } from './casilla-finalizar.component';
import { CategoriasComponent } from './categorias.component';
import {
  clasificarRechazo,
  configuracionGardada,
  ErroresFormulario,
  primerCodigoDesactualizado,
} from './competicion.util';
import { FormularioConfiguracionComponent } from './formulario-configuracion.component';
import { MonitoresComponent } from './monitores.component';
import { NavegacionCompeticionComponent } from './navegacion-competicion.component';
import { PublicoComponent } from './publico.component';
import { ResumenConfiguracionComponent } from './resumen-configuracion.component';

const SIN_ERRORES: ErroresFormulario = { codigos: [], campos: {} };

/**
 * Qué pregunta el diálogo: salir con cambios sin guardar (a otro apartado o a la lista), descartar
 * los cambios para poder empezar, o confirmar un cambio de estado (RF39 de la 001).
 */
type Confirmacion =
  | { tipo: 'SAIR'; destino: Apartado | 'lista' }
  | { tipo: 'DESCARTAR_EMPEZAR' }
  | { tipo: 'EN_CURSO' | 'FINALIZADA' }
  | null;

/**
 * Pantalla de la competición (specs 003 y 006). Es el componente CONTENEDOR: guarda `detalle` y
 * hace TODAS las peticiones de la competición (guardados, abrir inscripción, empezar, finalizar),
 * de modo que las reacciones a los errores (RF13 de la 003) están en un solo sitio. Los hijos son
 * de presentación.
 *
 * Es UNA ruta con el apartado en la dirección (`competiciones/:id/:apartado`): al cambiar de
 * pestaña Angular reutiliza este componente y no vuelve a leer la competición (D1). El apartado
 * que se muestra sale de `resolverApartado` (RF3, RF4); si la dirección no coincide con él, se
 * corrige con `replaceUrl`.
 *
 *  - BORRADOR: pasos `paso-1` (formulario + categorías) y `paso-2` (monitores).
 *  - INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA: pestañas "Datos básicos", "Vías e monitores",
 *    parejas/participantes, en EN_CURSO y FINALIZADA "Resultados" (con dirección propia por nivel) y, la última, "Público" (spec 011).
 */
@Component({
  selector: 'app-competicion',
  imports: [
    TraducirPipe,
    MensajesErrorComponent,
    DialogoConfirmacionComponent,
    CabeceraCompeticionComponent,
    NavegacionCompeticionComponent,
    BotonEstadoComponent,
    AccionesFinalComponent,
    FormularioConfiguracionComponent,
    ResumenConfiguracionComponent,
    CategoriasComponent,
    ParejasComponent,
    ResultadosComponent,
    MonitoresComponent,
    PublicoComponent,
    CasillaFinalizarComponent,
    AvisoBorradoDatosComponent,
  ],
  template: `
    <div class="linea-superior">
      <button type="button" class="boton secundario" (click)="volver()">{{ 'competicion.volver' | t }}</button>
      @if (detalle(); as d) {
        <!-- Botón del cambio de estado (V-2): arriba a la derecha, en todas las pestañas de su estado -->
        <app-boton-estado
          [estado]="d.estado"
          [apartado]="actual()!"
          [enviando]="enviando()"
          [sinCategorias]="sinCategorias()"
          (abrirInscricions)="abrirInscricions()"
          (empezar)="empezar()"
          (finalizar)="pedirEstado('FINALIZADA')"
        />
      }
    </div>

    <app-mensajes-error [codigos]="codigosCarga()" />

    @if (detalle(); as d) {
      <app-cabecera-competicion [detalle]="d" />
      <!-- Rechazos de "Empezar", "Finalizar" y "Abrir inscricións" (V-4): debajo de la cabecera, hasta la siguiente acción -->
      <app-mensajes-error [codigos]="codigosEstado()" />
      <app-navegacion-competicion
        [estado]="d.estado"
        [individual]="individual()"
        [activo]="actual()!"
        (elegido)="irA($event)"
      />

      @if (aviso(); as a) {
        <p class="aviso-atencion" role="status">{{ a | t }}</p>
      }
      <app-mensajes-error [codigos]="codigos()" />

      @switch (vista()) {
        @case ('paso-1') {
          <!-- Paso 1 (RF7): el formulario con las categorías dentro; sus botones van justo después (V-3). -->
          <app-formulario-configuracion modo="borrador" [detalle]="d" [errores]="errores()" [reinicio]="reinicio()">
            <app-categorias
              categorias
              [detalle]="d"
              [individual]="individual()"
              (actualizado)="categoriasActualizadas($event)"
              (rechazado)="categoriasRechazadas($event)"
            />
          </app-formulario-configuracion>
          <app-acciones-final
            [estado]="d.estado"
            [apartado]="actual()!"
            [enviando]="enviando()"
            (gardarBorrador)="gardarBorrador()"
            (seguinte)="seguinte()"
          />
        }
        @case ('datos') {
          @if (d.estado === 'INSCRIPCION_ABIERTA') {
            <!-- "Datos básicos" es directamente el formulario editable (RF13); "Gardar" va justo después (V-3) -->
            <app-aviso-borrado-datos [detalle]="d" lugar="datos" />
            <app-formulario-configuracion modo="edicion" [detalle]="d" [errores]="errores()" [reinicio]="reinicio()">
              <app-categorias
                categorias
                [detalle]="d"
                [individual]="individual()"
                (actualizado)="categoriasActualizadas($event)"
                (rechazado)="categoriasRechazadas($event)"
              />
            </app-formulario-configuracion>
            <app-acciones-final
              [estado]="d.estado"
              [apartado]="actual()!"
              [enviando]="enviando()"
              (gardar)="gardarEdicion()"
            />
          } @else {
            <!-- EN_CURSO y FINALIZADA: configuración bloqueada, solo resumen (RF13) -->
            <p class="aviso-atencion" role="status">{{ 'config.bloqueada.' + d.estado | t }}</p>
            <app-aviso-borrado-datos [detalle]="d" lugar="datos" />
            <app-resumen-configuracion [detalle]="d" />
          }
        }
        @case ('monitores') {
          <!-- Monitores y asignación de vías (spec 005, RF8): paso 2 y pestaña "Vías e monitores" -->
          <app-monitores
            [competicionId]="d.id"
            [estado]="d.estado"
            (competicionNoEncontrada)="noEncontrada()"
            (vistaDesactualizada)="vistaDesactualizada($event)"
          />
          @if (actual() === 'paso-2') {
            <app-acciones-final
              [estado]="d.estado"
              [apartado]="actual()!"
              [enviando]="enviando()"
              (anterior)="anterior()"
            />
          }
        }
        @case ('lista') {
          <app-aviso-borrado-datos [detalle]="d" lugar="lista" />
          <app-parejas
            [competicionId]="d.id"
            [estado]="d.estado"
            [refresco]="refrescoParejas()"
            (competicionNoEncontrada)="noEncontrada()"
            (vistaDesactualizada)="vistaDesactualizada($event)"
          />
        }
        @case ('resultados') {
          <!-- Resultados (specs 005 y 009): en EN_CURSO y FINALIZADA, con una dirección por nivel -->
          <app-resultados
            [competicionId]="d.id"
            [individual]="individual()"
            [estado]="d.estado"
            [equipoId]="equipoId()"
            [pruebaId]="pruebaId()"
            [clasificacionOculta]="d.clasificacionOculta"
            (competicionNoEncontrada)="noEncontrada()"
            (resultadosCerrados)="resultadosCerrados()"
            (competicionFinalizada)="releerDetalle()"
          />
        }
        @case ('publico') {
          <!-- Pestaña "Público" (spec 011, RF35, D72): interruptor o publicación, y la tarjeta de las ligazóns -->
          <app-publico
            [detalle]="d"
            (visibilidadCambiada)="visibilidadCambiada($event)"
            (visibilidadRechazada)="visibilidadRechazada($event)"
          />
        }
      }
    } @else if (codigosCarga().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }

    <app-dialogo-confirmacion
      [abierto]="confirmacion() !== null"
      [mensaje]="mensajeConfirmacion()"
      (confirmado)="confirmar()"
      (cancelado)="confirmacion.set(null)"
    >
      <!-- Casilla de "Finalizar" (spec 010, RF25): contenido del diálogo, debajo de la pregunta -->
      @if (confirmacion()?.tipo === 'FINALIZADA') {
        <app-casilla-finalizar [marcada]="ocultarAlFinalizar()" (cambiada)="ocultarAlFinalizar.set($event)" />
      }
    </app-dialogo-confirmacion>
  `,
  styleUrl: './competicion.component.css',
})
export class CompeticionComponent {
  /** Id de la URL (`competiciones/:id`): llega como input por `withComponentInputBinding()`. */
  readonly id = input.required<string>();
  /** Apartado de la URL (`competiciones/:id/:apartado`); puede faltar o no existir en el estado actual. */
  readonly apartado = input<string>();
  /** Equipo de la dirección de "Resultados" (ficha y edición): `.../resultados/equipos/:equipoId` (spec 009, RF24). */
  readonly equipoId = input<string>();
  /** Prueba de la dirección de la edición: `.../equipos/:equipoId/pruebas/:pruebaId`. */
  readonly pruebaId = input<string>();

  private readonly servicio = inject(CompeticionesService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);
  private readonly traduccion = inject(TraduccionService);

  protected readonly detalle = signal<CompeticionDetalle | null>(null);
  /** Error al cargar la pantalla. */
  protected readonly codigosCarga = signal<string[]>([]);
  /** Errores generales (empezar, finalizar, recarga fallida); los del formulario van en `errores`. */
  protected readonly codigos = signal<string[]>([]);
  /** Rechazos de "Empezar", "Finalizar" y "Abrir inscricións": se pintan debajo de la cabecera (V-4, RF12). */
  protected readonly codigosEstado = signal<string[]>([]);
  /** Errores del guardado: se pintan junto a su campo en el formulario (RF11, RF13). */
  protected readonly errores = signal<ErroresFormulario>(SIN_ERRORES);
  protected readonly enviando = signal(false);
  /**
   * True solo para el detalle que acaba de cargar la pantalla (dirección escrita, enlace o recarga
   * del navegador), no para el que devuelve "Seguinte" o una recarga por vista desactualizada (D3).
   */
  private readonly cargaInicial = signal(false);
  /** Sube para decir al formulario "vuelve a los valores guardados" (D9). */
  protected readonly reinicio = signal(0);
  /** Sube para decir a la lista de parejas "vuelve a leer" (categorías nuevas, recarga). */
  protected readonly refrescoParejas = signal(0);
  /** Clave de `gl.ts` de un aviso breve (vista desactualizada o "Gardáronse os cambios"). */
  protected readonly aviso = signal<string | null>(null);
  /** Qué espera confirmación en el diálogo; null = cerrado (T-8). */
  protected readonly confirmacion = signal<Confirmacion>(null);
  /** Casilla "Ocultar a clasificación ata publicala" del diálogo de "Finalizar" (spec 010, RF25). */
  protected readonly ocultarAlFinalizar = signal(false);

  /** Individual = una persona por inscripción (RF5): cambia el título de la lista y los textos de error. */
  protected readonly individual = computed(() => this.detalle()?.personasPorEquipo === 1);

  /** Sin categorías no se puede abrir la inscripción (RF3 de la 004): desactiva el botón y da el aviso del paso 2. */
  protected readonly sinCategorias = computed(() => (this.detalle()?.categorias.length ?? 0) === 0);

  /** El apartado que se muestra (RF3, RF4): el de la dirección si existe en el estado actual, o el de por defecto. */
  protected readonly actual = computed<Apartado | null>(() => {
    const d = this.detalle();
    return d ? resolverApartado(this.apartado() ?? null, d, { alCargar: this.cargaInicial() }) : null;
  });

  /** Qué se pinta: el paso 2 y "Vías e monitores" comparten contenido, como "Parellas" y "Participantes". */
  protected readonly vista = computed(() => {
    switch (this.actual()) {
      case 'paso-1':
        return 'paso-1';
      case 'datos-basicos':
        return 'datos';
      case 'paso-2':
      case 'vias-monitores':
        return 'monitores';
      case 'parellas':
      case 'participantes':
        return 'lista';
      case 'publico':
        return 'publico';
      default:
        return 'resultados';
    }
  });

  /** El formulario, si está en pantalla (paso 1 o "Datos básicos" de INSCRIPCION_ABIERTA); lo usan las preguntas de cambios sin guardar. */
  private readonly formulario = viewChild(FormularioConfiguracionComponent);

  protected readonly mensajeConfirmacion = computed(() => {
    const c = this.confirmacion();
    if (!c) {
      return '';
    }
    switch (c.tipo) {
      case 'SAIR':
        return this.traduccion.t('competicion.sair_sen_gardar');
      case 'DESCARTAR_EMPEZAR':
        return this.traduccion.t('competicion.descartar_continuar');
      default:
        return this.traduccion.t('config.confirmar.' + c.tipo);
    }
  });

  constructor() {
    effect(() => this.cargar(Number(this.id())));
    // La dirección se corrige sola (sin dejar rastro en el historial) si no coincide con el apartado
    // que corresponde: sin apartado, uno que no existe en el estado, o tras una recarga por vista
    // desactualizada. `resolverApartado` es idempotente, así que no hay bucle (T-2).
    effect(() => {
      const efectivo = this.actual();
      if (efectivo && efectivo !== this.apartado()) {
        untracked(() => this.navegarA(efectivo, true));
      }
    });
  }

  // ---- Navegación entre apartados (RF4, RF5) ----

  /** Navega a un apartado de esta competición. Con `corregir`, sustituye la entrada del historial. */
  private navegarA(apartado: Apartado, corregir = false): void {
    if (!corregir) {
      // Ya no es "al cargar": el paso 2 sin pruebas es alcanzable con "Seguinte" (D3).
      this.cargaInicial.set(false);
    }
    void this.router.navigate(['/competiciones', this.id(), apartado], corregir ? { replaceUrl: true } : {});
  }

  /**
   * Pulsación de una pestaña. Con cambios sin guardar en el formulario de "Datos básicos" pregunta
   * antes (RF10); solo ese formulario pregunta (I8): `formulario()` no existe en las demás pestañas.
   */
  protected irA(destino: Apartado): void {
    if (destino === this.actual()) {
      // En la ficha o la edición, "Resultados" vuelve a la clasificación (como "← Volver á clasificación").
      if (destino === 'resultados' && this.equipoId()) {
        void this.router.navigate(['/competiciones', this.id(), 'resultados']);
      }
      return;
    }
    if (this.formulario()?.haiCambios()) {
      this.confirmacion.set({ tipo: 'SAIR', destino });
      return;
    }
    this.cambiarDeApartado(destino);
  }

  /**
   * Cambia de apartado descartando lo que estaba a medias. En INSCRIPCION_ABIERTA, "Datos básicos"
   * primero vuelve a leer la competición y navega con la respuesta (T-6, RF13): así el formulario y
   * el selector de modalidad parten de los datos y las inscripciones actuales.
   */
  private cambiarDeApartado(destino: Apartado): void {
    this.limpiarMensajes();
    this.reinicio.update((n) => n + 1);
    if (destino !== 'datos-basicos' || this.detalle()?.estado !== 'INSCRIPCION_ABIERTA') {
      this.navegarA(destino);
      return;
    }
    this.enviando.set(true);
    this.servicio.obtener(Number(this.id())).subscribe({
      next: (d) => {
        this.enviando.set(false);
        this.detalle.set(d);
        this.navegarA(destino);
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        this.reaccionar(codigos, () => this.codigos.set(codigos));
      },
    });
  }

  /** Vacía el aviso y todos los errores en pantalla (también los de debajo de la cabecera). */
  private limpiarMensajes(): void {
    this.aviso.set(null);
    this.codigos.set([]);
    this.codigosEstado.set([]);
    this.errores.set(SIN_ERRORES);
  }

  /** Tras un cambio de estado propio (RF5): la pestaña del estado nuevo. */
  private irTrasCambio(nuevo: CompeticionDetalle): void {
    this.navegarA(apartadoTrasCambio(nuevo.estado, nuevo.personasPorEquipo === 1));
  }

  // ---- Carga y rechazos (RF13) ----

  private cargar(id: number): void {
    this.detalle.set(null);
    this.codigosCarga.set([]);
    this.servicio.obtener(id).subscribe({
      next: (d) => {
        this.cargaInicial.set(true);
        this.detalle.set(d);
      },
      error: (err) => {
        const codigos = extraerCodigos(err);
        if (clasificarRechazo(codigos) === 'noEncontrada') {
          this.noEncontrada();
        } else {
          this.codigosCarga.set(codigos);
        }
      },
    });
  }

  /** La competición ya no existe (otro organizador la eliminó): aviso y vuelta a la lista, sin preguntar nada. */
  protected noEncontrada(): void {
    this.avisos.poner('erro.COMPETICION_NO_ENCONTRADA');
    void this.router.navigate(['/competiciones']);
  }

  /** "Resultados" recibió RESULTADOS_CERRADOS (alguien finalizó la competición): se recarga con el estado actual (RF30). */
  protected resultadosCerrados(): void {
    this.recargar('aviso.RESULTADOS_CERRADOS');
  }

  /**
   * Una pestaña (parejas o asignación de vías) recibió un código de vista desactualizada (RF6):
   * INSCRIPCION_CERRADA, CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA. Mismo aviso y recarga que
   * en los guardados; el `effect` de la dirección deja la pestaña si existe en el estado nuevo.
   */
  protected vistaDesactualizada(codigo: string): void {
    this.recargar('aviso.' + codigo);
  }

  /**
   * Vista desactualizada: se muestra el aviso, se descarta lo escrito y se vuelve a leer la
   * competición con su estado, datos y versión actuales, sin preguntar por cambios sin guardar.
   */
  private recargar(claveAviso: string): void {
    this.limpiarMensajes();
    this.aviso.set(claveAviso);
    this.confirmacion.set(null);
    this.reinicio.update((n) => n + 1);
    // Una recarga por vista desactualizada no es "al cargar": un paso 2 sin pruebas se mantiene (B3).
    this.cargaInicial.set(false);
    this.servicio.obtener(Number(this.id())).subscribe({
      next: (d) => {
        this.detalle.set(d);
        // Con el detalle nuevo ya puesto: la lista de parejas se lee una sola vez, no una por cada cambio.
        this.refrescoParejas.update((n) => n + 1);
      },
      error: (err) => {
        const codigos = extraerCodigos(err);
        if (clasificarRechazo(codigos) === 'noEncontrada') {
          this.noEncontrada();
        } else {
          this.codigos.set(codigos);
        }
      },
    });
  }

  /**
   * Reacción común a un rechazo (RF13). La competición ya no existe -> lista; vista
   * desactualizada -> aviso y recarga; cualquier otra cosa son errores de datos y se
   * deja a quien llama (`alDatos`) mostrarlos sin tocar lo escrito.
   */
  private reaccionar(codigos: string[], alDatos: () => void): void {
    switch (clasificarRechazo(codigos)) {
      case 'noEncontrada':
        this.noEncontrada();
        break;
      case 'desactualizada':
        this.recargar('aviso.' + primerCodigoDesactualizado(codigos));
        break;
      default:
        alDatos();
    }
  }

  // ---- Guardados (RF11, RF12) ----

  /**
   * Común a los guardados: añade la versión cargada, envía y, si falla, aplica RF13. Un rechazo de
   * datos se muestra con `alDatos` (por defecto, junto al formulario sin tocar lo escrito).
   */
  private enviarConfiguracion(
    llamar: (id: number, datos: ConfiguracionRequest) => Observable<CompeticionDetalle>,
    valores: ValoresConfiguracion,
    alExito: (nuevo: CompeticionDetalle) => void,
    alDatos: (errores: ErroresFormulario) => void = (e) => this.errores.set(e),
  ): void {
    const d = this.detalle()!;
    this.enviando.set(true);
    this.limpiarMensajes();
    llamar(d.id, { ...valores, version: d.version }).subscribe({
      next: (nuevo) => {
        this.enviando.set(false);
        alExito(nuevo);
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        // Datos: no se toca `detalle`, así que el formulario conserva lo escrito.
        this.reaccionar(codigos, () => alDatos({ codigos, campos: extraerCampos(err) }));
      },
    });
  }

  /** "Gardar borrador" (RF7, V-5): éxito -> vuelve a la lista, sin aviso. Los rechazos, como siempre. */
  protected gardarBorrador(): void {
    this.enviarConfiguracion(
      (id, datos) => this.servicio.gardarBorrador(id, datos),
      this.formulario()!.valores(),
      (nuevo) => {
        this.detalle.set(nuevo);
        void this.router.navigate(['/competiciones']);
      },
    );
  }

  /** "Seguinte" (RF8): el mismo guardado que "Gardar borrador"; con éxito pasa al paso 2 con las vías ya creadas. */
  protected seguinte(): void {
    this.enviarConfiguracion(
      (id, datos) => this.servicio.gardarBorrador(id, datos),
      this.formulario()!.valores(),
      (nuevo) => {
        this.detalle.set(nuevo);
        this.navegarA('paso-2');
      },
    );
  }

  /** "Anterior" (RF9): vuelve al paso 1 sin enviar nada; el formulario se rellena con lo guardado. */
  protected anterior(): void {
    this.limpiarMensajes();
    this.navegarA('paso-1');
  }

  /**
   * "Abrir inscricións" desde el paso 2 (RF9, T-5): no hay formulario, así que envía los datos
   * guardados. Éxito -> INSCRIPCION_ABIERTA, en la lista (RF5). Rechazo por datos -> vuelve al paso 1
   * y relee la competición; los códigos con campo van junto al formulario y los generales
   * (SIN_CATEGORIAS) debajo de la cabecera (V-4).
   */
  protected abrirInscricions(): void {
    this.enviarConfiguracion(
      (id, datos) => this.servicio.abrirInscricions(id, datos),
      configuracionGardada(this.detalle()!),
      (nuevo) => {
        this.detalle.set(nuevo);
        this.irTrasCambio(nuevo);
      },
      (e) => {
        // Reparto (V-4): lo que tiene campo va junto al formulario del paso 1; lo general
        // (SIN_CATEGORIAS...) debajo de la cabecera.
        const conCampo = new Set(Object.values(e.campos));
        this.errores.set({ codigos: e.codigos.filter((c) => conCampo.has(c)), campos: e.campos });
        this.codigosEstado.set(e.codigos.filter((c) => !conCampo.has(c)));
        this.navegarA('paso-1');
        this.releerDetalle();
      },
    );
  }

  /** "Gardar" de "Datos básicos" (RF13): éxito -> sigue en el formulario con los datos guardados y el aviso. */
  protected gardarEdicion(): void {
    this.enviarConfiguracion(
      (id, datos) => this.servicio.gardarEdicion(id, datos),
      this.formulario()!.valores(),
      (nuevo) => {
        this.detalle.set(nuevo);
        this.aviso.set('competicion.gardado');
      },
    );
  }

  /** Vuelve a leer la competición sin tocar los errores en pantalla (para ver las categorías y la versión actuales). */
  protected releerDetalle(): void {
    this.servicio.obtener(Number(this.id())).subscribe({
      next: (d) => this.detalle.set(d),
      error: (err) => {
        const codigos = extraerCodigos(err);
        this.reaccionar(codigos, () => this.codigos.set(codigos));
      },
    });
  }

  // ---- Categorías (efecto inmediato, fuera de los botones del formulario) ----

  /** Mismo número de versión: el formulario no se pisa. Las categorías nuevas sí llegan a la lista de parejas. */
  protected categoriasActualizadas(nuevo: CompeticionDetalle): void {
    this.detalle.set(nuevo);
    this.refrescoParejas.update((n) => n + 1);
  }

  /** `CategoriasComponent` solo emite aquí los rechazos que no son de datos. */
  protected categoriasRechazadas(codigos: string[]): void {
    this.reaccionar(codigos, () => this.codigos.set(codigos));
  }

  // ---- Visibilidad de la clasificación (spec 010, RF24) ----

  /**
   * El servidor confirmó el interruptor. Solo cambia `clasificacionOculta` y NO se toca `version` (D43):
   * así el formulario (que depende de los valores guardados y de la versión) no se reinicia y lo que el
   * organizador estaba escribiendo se conserva.
   */
  protected visibilidadCambiada(v: VisibilidadDto): void {
    this.detalle.update((d) => (d ? { ...d, clasificacionOculta: v.clasificacionOculta } : d));
  }

  /** COMPETICION_FINALIZADA (vista desactualizada: aviso y recarga) o COMPETICION_NO_ENCONTRADA (a la lista). */
  protected visibilidadRechazada(codigos: string[]): void {
    this.reaccionar(codigos, () => this.codigos.set(codigos));
  }

  // ---- Empezar y finalizar (RF39 de la 001) ----

  /** "Empezar competición": con cambios sin guardar en "Datos básicos" pregunta antes si los descarta (RF12, M8b). */
  protected empezar(): void {
    this.codigosEstado.set([]);
    this.confirmacion.set(this.formulario()?.haiCambios() ? { tipo: 'DESCARTAR_EMPEZAR' } : { tipo: 'EN_CURSO' });
  }

  /**
   * "Finalizar" (spec 010, RF25, D47, D68): antes de abrir el diálogo vuelve a leer la competición, para
   * que la casilla parta de la visibilidad que hay AHORA en el servidor (otro organizador pudo cambiarla)
   * y para no preguntar por algo que ya no se puede hacer.
   */
  protected pedirEstado(destino: 'FINALIZADA'): void {
    this.codigosEstado.set([]);
    this.enviando.set(true);
    this.servicio.obtener(Number(this.id())).subscribe({
      next: (d) => {
        this.enviando.set(false);
        this.detalle.set(d);
        if (d.estado !== 'EN_CURSO') {
          // Alguien la finalizó antes: aviso y recarga, como cualquier vista desactualizada (RF6 de la 006).
          this.recargar('aviso.TRANSICION_NO_PERMITIDA');
          return;
        }
        this.ocultarAlFinalizar.set(d.clasificacionOculta);
        this.confirmacion.set({ tipo: destino });
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        // Debajo de la cabecera, como los demás rechazos del cambio de estado (RF12 de la 006).
        this.reaccionar(codigos, () => this.codigosEstado.set(codigos));
      },
    });
  }

  protected confirmar(): void {
    const c = this.confirmacion();
    this.confirmacion.set(null);
    if (!c) {
      return;
    }
    switch (c.tipo) {
      case 'SAIR':
        if (c.destino === 'lista') {
          void this.router.navigate(['/competiciones']);
        } else {
          this.cambiarDeApartado(c.destino);
        }
        break;
      case 'DESCARTAR_EMPEZAR':
        // El formulario vuelve a lo guardado ya: si luego se cancela "Empezar", no se recupera lo descartado.
        this.errores.set(SIN_ERRORES);
        this.reinicio.update((n) => n + 1);
        this.confirmacion.set({ tipo: 'EN_CURSO' });
        break;
      default:
        this.cambiarEstado(c.tipo);
    }
  }

  private cambiarEstado(destino: EstadoCompeticion): void {
    this.enviando.set(true);
    this.limpiarMensajes();
    // Solo "Finalizar" lleva la casilla (RF25); con EN_CURSO el servidor ignoraría el campo.
    const ocultar = destino === 'FINALIZADA' ? this.ocultarAlFinalizar() : undefined;
    this.servicio.cambiarEstado(this.detalle()!.id, destino, ocultar).subscribe({
      next: (nuevo) => {
        this.enviando.set(false);
        this.detalle.set(nuevo);
        this.irTrasCambio(nuevo);
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        // Aquí llegan todos los códigos de RF20 de la 001 juntos (SIN_CATEGORIAS, SIN_PRUEBAS…): se pintan todos, debajo de la cabecera.
        this.reaccionar(codigos, () => this.codigosEstado.set(codigos));
      },
    });
  }

  // ---- Volver (RF14) ----

  /** "← Volver": con cambios sin guardar en el formulario pregunta antes; las categorías no cuentan. */
  protected volver(): void {
    if (this.formulario()?.haiCambios()) {
      this.confirmacion.set({ tipo: 'SAIR', destino: 'lista' });
    } else {
      void this.router.navigate(['/competiciones']);
    }
  }
}
