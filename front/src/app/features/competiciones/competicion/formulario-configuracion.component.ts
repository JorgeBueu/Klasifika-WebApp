import { Component, computed, DestroyRef, effect, inject, input, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { CompeticionDetalle, ValoresConfiguracion } from '../../../core/api/modelos';
import { hoyEnMadrid } from '../../../core/fecha/fecha-madrid';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { ErroresFormulario, haiCambios, ValoresFormulario, valoresGardados } from './competicion.util';
import { etiquetasBloque, etiquetasVia, nombreNivel, OPCIONES_NIVELES, TODAS_ETIQUETAS } from './niveles';

/**
 * Formulario ÚNICO de configuración (RF10, RF11, RF15): nombre, fecha, modalidad, número de
 * bloques y vías, el número de intentos y de zonas y los puntos de los niveles visibles (RF15, RF17). No tiene botones ni
 * guarda nada: los botones los pinta `AccionesFinalComponent`, justo después del formulario (V-3),
 * y el contenedor (`CompeticionComponent`) lee `valores()` cuando se pulsan y hace la petición (T-3).
 *
 * No valida nada en el cliente: las reglas las aplica el servidor y devuelve TODOS los códigos
 * a la vez, que aquí se pintan junto a su campo (`errores.campos`).
 */
@Component({
  selector: 'app-formulario-configuracion',
  imports: [ReactiveFormsModule, TraducirPipe, MensajesErrorComponent],
  template: `
    <!-- <section> y no <form>: dentro van las categorías, que tienen sus propios <form> (D10). -->
    <section class="tarjeta" [formGroup]="form">
      <h2>{{ 'config.datos.titulo' | t }}</h2>

      <label for="f-nombre">{{ 'config.datos.nome' | t }}</label>
      <input id="f-nombre" type="text" formControlName="nombre" autocomplete="off" />
      @if (mensaje('nombre'); as m) {
        <p class="error-campo" data-campo="nombre" role="alert">{{ m }}</p>
      }

      <label for="f-fecha">{{ 'config.datos.data' | t }}</label>
      <!-- El min es solo una ayuda (RF9): una fecha guardada ya pasada se sigue mostrando. -->
      <input id="f-fecha" type="date" formControlName="fechaEvento" [min]="hoy()" (focus)="actualizarHoy()" />
      @if (mensaje('fechaEvento'); as m) {
        <p class="error-campo" data-campo="fechaEvento" role="alert">{{ m }}</p>
      }

      <label for="f-modalidad">{{ 'config.datos.modalidade' | t }}</label>
      <select id="f-modalidad" formControlName="personasPorEquipo">
        <option [ngValue]="2">{{ 'modalidade.2' | t }}</option>
        <option [ngValue]="1">{{ 'modalidade.1' | t }}</option>
      </select>
      @if (modalidadeBloqueada()) {
        <p class="aviso-atencion" data-aviso="modalidade-bloqueada">{{ 'config.modalidade.bloqueada' | t }}</p>
      }
      @if (mensaje('personasPorEquipo'); as m) {
        <p class="error-campo" data-campo="personasPorEquipo" role="alert">{{ m }}</p>
      }

      <h2>{{ 'config.pruebas.titulo' | t }}</h2>
      <div class="numeros">
        <div class="campo">
          <label for="f-bloques">{{ 'config.pruebas.bloques' | t }}</label>
          <input id="f-bloques" type="number" min="0" max="50" formControlName="numBloques" />
          @if (mensaje('numBloques'); as m) {
            <p class="error-campo" data-campo="numBloques" role="alert">{{ m }}</p>
          }
        </div>
        <div class="campo">
          <label for="f-vias">{{ 'config.pruebas.vias' | t }}</label>
          <input id="f-vias" type="number" min="0" max="50" formControlName="numVias" />
          @if (mensaje('numVias'); as m) {
            <p class="error-campo" data-campo="numVias" role="alert">{{ m }}</p>
          }
        </div>
      </div>

      <div class="numeros">
        <div class="campo">
          <label for="f-intentos">{{ 'config.niveis.intentos' | t }}</label>
          <select id="f-intentos" formControlName="numIntentos" aria-describedby="axuda-intentos">
            @for (n of opcionesNiveles; track n) {
              <option [ngValue]="n">{{ n }}</option>
            }
          </select>
          <p class="axuda" id="axuda-intentos" data-axuda="intentos">{{ 'config.niveis.intentos.axuda' | t }}</p>
          @if (mensaje('numIntentos'); as m) {
            <p class="error-campo" data-campo="numIntentos" role="alert">{{ m }}</p>
          }
        </div>
        <div class="campo">
          <label for="f-zonas">{{ 'config.niveis.zonas' | t }}</label>
          <select id="f-zonas" formControlName="numZonas">
            @for (n of opcionesNiveles; track n) {
              <option [ngValue]="n">{{ n }}</option>
            }
          </select>
          @if (mensaje('numZonas'); as m) {
            <p class="error-campo" data-campo="numZonas" role="alert">{{ m }}</p>
          }
        </div>
      </div>

      <div class="subtitulo">{{ 'config.puntos.bloque' | t }}</div>
      <div class="niveles" formGroupName="puntos">
        @for (e of visiblesBloque(); track e) {
          <div class="nivel bloque">
            <label [for]="'puntos-' + e">{{ nombre(e) }}</label>
            <input class="puntos" type="number" [id]="'puntos-' + e" [formControlName]="e" />
          </div>
        }
      </div>
      <div class="subtitulo">{{ 'config.puntos.via' | t }}</div>
      <div class="niveles" formGroupName="puntos">
        @for (e of visiblesVia(); track e) {
          <div class="nivel via">
            <label [for]="'puntos-' + e">{{ nombre(e) }}</label>
            <input class="puntos" type="number" [id]="'puntos-' + e" [formControlName]="e" />
          </div>
        }
      </div>
      @if (mensaje('puntos'); as m) {
        <p class="error-campo" data-campo="puntos" role="alert">{{ m }}</p>
      }

      <!-- Las categorías las pone el contenedor aquí (RF3, RF4), al final del formulario. -->
      <ng-content select="[categorias]" />

      <app-mensajes-error [codigos]="sinCampo()" />
    </section>
  `,
  styleUrl: './formulario-configuracion.component.css',
})
export class FormularioConfiguracionComponent {
  readonly detalle = input.required<CompeticionDetalle>();
  readonly modo = input<'borrador' | 'edicion'>('borrador');
  readonly errores = input<ErroresFormulario>({ codigos: [], campos: {} });
  /** Contador que sube el contenedor para pedir "vuelve a los valores guardados" (D9). */
  readonly reinicio = input(0);

  private readonly traduccion = inject(TraduccionService);

  private readonly destroyRef = inject(DestroyRef);

  protected readonly opcionesNiveles = OPCIONES_NIVELES;
  /**
   * Mínimo del selector de fecha: "hoy" en Madrid (RF9). Es solo una ayuda; quien manda es el servidor.
   * Es una signal que se recalcula al poner el foco en el campo: si la pantalla queda abierta pasada
   * la medianoche de Madrid, al abrir el selector ya es el día nuevo.
   */
  protected readonly hoy = signal(hoyEnMadrid());

  protected actualizarHoy(): void {
    this.hoy.set(hoyEnMadrid());
  }

  protected readonly form = new FormGroup({
    nombre: new FormControl('', { nonNullable: true }),
    fechaEvento: new FormControl('', { nonNullable: true }),
    personasPorEquipo: new FormControl<number | null>(2),
    numBloques: new FormControl<number | null>(0),
    numVias: new FormControl<number | null>(0),
    numIntentos: new FormControl<number | null>(3),
    numZonas: new FormControl<number | null>(3),
    // Siempre los 11 controles: un nivel oculto conserva su valor, que es "recordar" (D11).
    puntos: new FormGroup(
      Object.fromEntries(TODAS_ETIQUETAS.map((e) => [e, new FormControl<number | null>(null)])),
    ),
  });

  // Números de niveles del formulario como signals, para pintar solo los niveles visibles.
  private readonly nIntentos = signal(3);
  private readonly nZonas = signal(3);
  protected readonly visiblesBloque = computed(() => etiquetasBloque(this.nIntentos()));
  protected readonly visiblesVia = computed(() => etiquetasVia(this.nZonas()));

  /** Con inscripciones dadas de alta, la modalidad no se puede cambiar (RF14): en "Datos básicos" de INSCRIPCION_ABIERTA. */
  protected readonly modalidadeBloqueada = computed(
    () => this.modo() === 'edicion' && this.detalle().hayInscripciones,
  );

  /**
   * "Clave" de lo guardado (D9): los valores + la versión + el contador `reinicio`. Con `equal`,
   * si el detalle cambia pero la clave sigue igual (por ejemplo, solo cambian las categorías), el
   * `effect` de abajo NO se repite y no se pisa lo que el organizador está escribiendo.
   * Un error de datos no cambia `detalle`, así que lo escrito también se conserva (RF13).
   */
  private readonly clave = computed(
    () => ({ valores: valoresGardados(this.detalle()), version: this.detalle().version, reinicio: this.reinicio() }),
    { equal: (a, b) => JSON.stringify(a) === JSON.stringify(b) },
  );

  /** Códigos que no corresponden a ningún campo (por ejemplo PETICION_INVALIDA): se pintan debajo. */
  protected readonly sinCampo = computed(() => {
    const e = this.errores();
    const conCampo = new Set(Object.values(e.campos));
    return e.codigos.filter((c) => !conCampo.has(c));
  });

  constructor() {
    effect(() => {
      const { valores } = this.clave();
      untracked(() => this.form.reset(valores));
    });
    effect(() => {
      const bloqueada = this.modalidadeBloqueada();
      const control = this.form.controls.personasPorEquipo;
      untracked(() => (bloqueada ? control.disable({ emitEvent: false }) : control.enable({ emitEvent: false })));
    });
    this.form.controls.numIntentos.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((n) => this.nIntentos.set(n ?? 3));
    this.form.controls.numZonas.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((n) => this.nZonas.set(n ?? 3));
  }

  /** Nombre generado del nivel (RF15): el último intento lleva "ou máis". */
  protected nombre(etiqueta: string): string {
    return nombreNivel(etiqueta, this.nIntentos(), (c, p) => this.traduccion.t(c, p));
  }

  /** Mensaje traducido del error de un dato, o null si ese dato no tiene error. */
  protected mensaje(campo: string): string | null {
    const codigo = this.errores().campos[campo];
    return codigo ? this.traduccion.traducirError(codigo) : null;
  }

  /** ¿Hay algo escrito distinto de lo guardado? Lo usa el contenedor para "← Volver" (RF14). */
  haiCambios(): boolean {
    return haiCambios(this.form.getRawValue() as ValoresFormulario, this.detalle());
  }

  /** Los valores a enviar: lo vacío viaja como `null` y el servidor responde con el código de ese dato (RF11). */
  valores(): ValoresConfiguracion {
    // getRawValue incluye la modalidad aunque esté desactivada: se envía la actual (RF14).
    const v = this.form.getRawValue();
    const visibles = [...this.visiblesBloque(), ...this.visiblesVia()];
    return {
      nombre: v.nombre === '' ? null : v.nombre,
      fechaEvento: v.fechaEvento === '' ? null : v.fechaEvento,
      personasPorEquipo: v.personasPorEquipo,
      numBloques: v.numBloques,
      numVias: v.numVias,
      numIntentos: v.numIntentos,
      numZonas: v.numZonas,
      // Solo las claves visibles: los niveles ocultos no se envían (D11).
      puntos: Object.fromEntries(visibles.map((e) => [e, (v.puntos as Record<string, number | null>)[e]])),
    };
  }
}
