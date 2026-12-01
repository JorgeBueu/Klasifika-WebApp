import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { EntradaService } from '../../core/api/entrada.service';
import { extraerCodigos } from '../../core/api/errores';
import { PuntosIntegranteDto, ResultadosParticipanteDto } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraduccionService } from '../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { BotonesNivelComponent } from '../../shared/resultados/botones-nivel.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteService } from './directo-participante.service';
import { contarFeitas, navegarConAviso, resultadoDe, rutaPorError } from './resultados-participante.util';
import { ResumenProgresoComponent } from './resumen-progreso.component';

/**
 * Pantalla "Bloques" del participante (RF17, RF18): resumen con barra y una tarjeta por bloque con su
 * etiqueta de puntos ("+10 pts" / "Sen facer") y los botones de intentos.
 * Tocar un botón marcado envía un DELETE; tocar otro, un PUT (RF17 de la 005). El cambio se ve solo cuando el
 * servidor responde: con la respuesta se sustituye todo el estado (marcas, etiquetas y resumen).
 * Si falla (o no hay conexión) la tarjeta queda como estaba y se muestra el aviso, sin guardar nada.
 */
@Component({
  selector: 'app-bloques',
  imports: [
    TraducirPipe,
    MensajesErrorComponent,
    BotonesNivelComponent,
    ResumenProgresoComponent,
  ],
  template: `
    @if (aviso(); as clave) {
      <p class="aviso-atencion" role="alert">{{ clave | t }}</p>
    }
    @if (directo.sinConexion()) {
      <p class="sen-conexion" role="status">{{ 'participante.sen_conexion_datos' | t }}</p>
    }
    <app-mensajes-error [codigos]="errores()" [individual]="individual()" />

    @if (datos(); as d) {
      @if (d.bloques.length === 0) {
        <p class="aviso-atencion" role="status">{{ 'participante.sen_bloques' | t }}</p>
      } @else {
        <app-resumen-progreso
          [titulo]="'bloques.titulo' | t"
          [texto]="'bloques.feitos' | t: { n: feitos(), m: d.bloques.length }"
          [puntos]="propio()?.puntosBloques ?? 0"
          [feitas]="feitos()"
          [total]="d.bloques.length"
        />
        <p class="axuda">{{ 'bloques.axuda' | t }}</p>

        @for (b of d.bloques; track b.pruebaId) {
          <section class="tarjeta bloque" [attr.data-prueba]="b.pruebaId">
            <div class="cabeza">
              <h2>{{ 'prueba.bloque' | t: { n: b.numero } }}</h2>
              <span
                class="etiqueta"
                [class.hecha]="etiquetaBloque(b.pruebaId).hecha"
                [class.pendente]="!etiquetaBloque(b.pruebaId).hecha"
                >{{ etiquetaBloque(b.pruebaId).texto }}</span
              >
            </div>
            <p class="intentos" aria-hidden="true">{{ 'bloques.intentos' | t }}</p>
            <app-botones-nivel
              modo="intentos"
              [etiquetaGrupo]="'bloques.intentos_aria' | t: { n: b.numero }"
              [niveles]="nivelesBloque()"
              [numIntentos]="d.numIntentos"
              [marcado]="marcado(b.pruebaId)"
              [desactivado]="enviando() !== null"
              (elegido)="tocar(b.pruebaId, $event)"
            />
          </section>
        }
      }
    } @else if (errores().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }
  `,
  styleUrl: './bloques.component.css',
})
export class BloquesComponent implements OnInit {
  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);
  private readonly contexto = inject(ContextoParticipanteService);
  protected readonly directo = inject(DirectoParticipanteService);
  private readonly sesion = inject(SesionParticipanteService);
  private readonly traduccion = inject(TraduccionService);

  protected readonly datos = signal<ResultadosParticipanteDto | null>(null);
  protected readonly errores = signal<string[]>([]);
  /** Id del bloque cuya petición va en vuelo; mientras tanto, los botones quedan desactivados. */
  protected readonly enviando = signal<number | null>(null);
  /** Aviso que llega de otra pantalla (p. ej. EDICION_PARTICIPANTE_CERRADA desde la bienvenida); se ve una vez. */
  protected readonly aviso = signal<string | null>(null);
  /** P15: llegó una relectura mientras se enviaba una pulsación; se hace una sola cuando termine. */
  private relecturaPendiente = false;

  protected readonly individual = computed(() => this.sesion.sesion()?.individual === true);
  protected readonly nivelesBloque = computed(() =>
    (this.datos()?.niveles ?? []).filter((n) => n.tipoPrueba === 'BLOQUE'),
  );
  protected readonly propio = computed<PuntosIntegranteDto | undefined>(() =>
    this.datos()?.integrantes.find((i) => i.propio),
  );
  /** Bloques con resultado propio (el servidor solo manda pruebas con resultado). */
  protected readonly feitos = computed(() => contarFeitas(this.propio(), this.datos()?.bloques ?? []));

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
    this.aviso.set(this.avisos.tomar());
    this.cargar();
  }

  protected marcado(pruebaId: number): string | null {
    const p = this.propio();
    return (p ? resultadoDe(p, pruebaId)?.etiqueta : undefined) ?? null;
  }

  /** Etiqueta del bloque: "+N pts" si está hecho (también con 0, D38) o "Sen facer" (RF18). */
  protected etiquetaBloque(pruebaId: number): { hecha: boolean; texto: string } {
    const p = this.propio();
    const r = p ? resultadoDe(p, pruebaId) : undefined;
    return r
      ? { hecha: true, texto: this.traduccion.t('puntos.mais', { puntos: r.puntos }) }
      : { hecha: false, texto: this.traduccion.t('bloques.sen_facer') };
  }

  /** Tocar el nivel marcado deshace (DELETE); tocar otro lo registra o lo cambia (PUT). */
  protected tocar(pruebaId: number, etiqueta: string): void {
    if (this.enviando() !== null) {
      return;
    }
    this.errores.set([]);
    this.enviando.set(pruebaId);
    const peticion =
      etiqueta === this.marcado(pruebaId)
        ? this.entrada.borrarBloque(pruebaId)
        : this.entrada.registrarBloque(pruebaId, etiqueta);
    peticion.subscribe({
      next: (d) => {
        this.aplicar(d);
        this.enviando.set(null);
        this.hacerRelecturaPendiente();
      },
      error: (err) => {
        this.enviando.set(null);
        this.hacerRelecturaPendiente();
        const codigos = extraerCodigos(err);
        const ruta = rutaPorError(codigos);
        if (ruta) {
          navegarConAviso(ruta, codigos, this.router, this.avisos);
        } else if (codigos.includes('RESULTADO_NO_ENCONTRADO')) {
          // La pantalla estaba desactualizada (RF17): se recarga con los datos actuales y se avisa.
          this.cargar();
          this.errores.set(codigos);
        } else {
          this.errores.set(codigos);
        }
      },
    });
  }

  /** Si durante la pulsación llegó una relectura, se hace ahora, una sola vez (RF12, P15). */
  private hacerRelecturaPendiente(): void {
    if (this.relecturaPendiente) {
      this.relecturaPendiente = false;
      this.cargar(true);
    }
  }

  /**
   * `relectura` = la pide el canal: la vista no se vacía y un fallo de red no muestra error. Con una pulsación
   * en vuelo no se aplica nada (RF12): se anota y se hace cuando responda el servidor.
   */
  private cargar(relectura = false): void {
    if (relectura && this.enviando() !== null) {
      this.relecturaPendiente = true;
      return;
    }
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
