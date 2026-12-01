import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { extraerCodigos } from '../../../core/api/errores';
import { InscripcionService } from '../../../core/api/inscripcion.service';
import {
  EquipoDto,
  EstadoCompeticion,
  ListaEquiposDto,
  ParticipanteOrgDto,
  RecuentoResultados,
  TALLAS,
} from '../../../core/api/modelos';
import { ResultadosService } from '../../../core/api/resultados.service';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { formatearCodigo, urlWhatsApp } from '../../../core/participante/codigo-equipo';
import { DialogoConfirmacionComponent } from '../../../shared/dialogo-confirmacion.component';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';
import { AltaEquipoComponent } from './alta-equipo.component';
import {
  ajustarFiltros,
  aplicarFiltros,
  FiltrosParejas,
  hayFiltros,
  opcionesCategoria,
  ordenarPorCategoria,
  resumenCamisetas,
  SIN_FILTROS,
} from './filtros-parejas';
import { HerramientasParejasComponent } from './herramientas-parejas.component';
import { PinTemporalDialogoComponent } from './pin-temporal-dialogo.component';
import {
  columnaIntegrantes,
  columnaTallas,
  entrou,
  filtrarEquipos,
  prazasLibres,
  tallaIndividual,
  textoCompartir,
} from './parejas.util';

/**
 * Lista de parejas (RF5, RF8, RF22, RF23, RF31, RF35, RF40, RF41), integrada en la pantalla de
 * la competición (spec 003, RF18): ya no es una página, así que no repite el título, el nombre
 * ni el estado de la competición. Es un CONTENEDOR de lo suyo: guarda la lista (`lista`) y hace
 * todas las llamadas; el alta y el PIN temporal son hijos.
 * Es solo ayuda visual: quien decide si una operación vale es el servidor (409 INSCRIPCION_CERRADA).
 */
@Component({
  selector: 'app-parejas',
  imports: [
    ReactiveFormsModule,
    TraducirPipe,
    MensajesErrorComponent,
    DialogoConfirmacionComponent,
    AltaEquipoComponent,
    HerramientasParejasComponent,
    PinTemporalDialogoComponent,
  ],
  template: `
    <app-mensajes-error [codigos]="codigosCarga()" [individual]="individual()" />

    @if (lista(); as l) {
      @if (soloLectura()) {
        <p class="aviso-atencion" role="status">{{ clave('pechada') | t }}</p>
      } @else {
        <app-alta-equipo
          [competicionId]="l.competicionId"
          [categorias]="l.categorias"
          [individual]="individual()"
          (creado)="alCrear($event)"
          (competicionNoEncontrada)="competicionNoEncontrada.emit()"
          (vistaDesactualizada)="vistaDesactualizada.emit($event)"
        />
        @if (recienCreado(); as c) {
          <div class="creado" role="status">
            <span>{{ clave('creado') | t: { equipo: c.nombre, codigo: formatear(c.codigo) } }}</span>
            <button type="button" class="enlace" (click)="copiar(c)">
              {{ (copiadoId() === c.id ? 'parellas.copiado' : 'parellas.copiar') | t }}
            </button>
            <button type="button" class="enlace" (click)="whatsapp(c)">
              {{ 'parellas.whatsapp.boton' | t }}
            </button>
          </div>
        }
      }
      @if (ocultoPorFiltros()) {
        <div class="creado fuera-filtros" role="status">{{ clave('oculto_filtros') | t }}</div>
      }
      @if (resumen(); as r) {
        <app-herramientas-parejas
          [conFiltros]="conFiltros()"
          [hayEquipos]="l.equipos.length > 0"
          [categorias]="opciones()"
          [filtros]="filtros()"
          [busqueda]="filtro()"
          [individual]="individual()"
          [resumen]="r"
          (filtrosCambiados)="cambiarFiltros($event)"
          (busquedaCambiada)="cambiarBusqueda($event)"
          (quitar)="quitarFiltros()"
        />
      }

      <app-mensajes-error [codigos]="codigosAccion()" [individual]="individual()" />

      <div class="tabla-contenedor tabla">
        @if (l.equipos.length > 0) {
        @if (individual()) {
          <table>
            <thead>
              <tr>
                <th>{{ cabeceraNombre() }}</th>
                <th>{{ 'individual.col.categoria' | t }}</th>
                <th>{{ 'individual.col.codigo' | t }}</th>
                <th>{{ 'individual.col.talla' | t }}</th>
                <th>{{ 'individual.col.estado' | t }}</th>
                @if (!soloLectura()) {
                  <th>{{ 'individual.col.accions' | t }}</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (e of equiposVisibles(); track e.id) {
                <tr class="equipo">
                  <td>
                    @if (editandoEquipoId() === e.id) {
                      <form class="edicion" [formGroup]="formEquipo" (ngSubmit)="guardarEquipo(e)">
                        <input type="text" formControlName="nombre" [attr.aria-label]="'individual.alta.nome' | t" />
                        <select formControlName="categoria" [attr.aria-label]="'individual.alta.categoria' | t">
                          @for (c of l.categorias; track c.id) {
                            <option [value]="c.id">{{ c.nombre }}</option>
                          }
                        </select>
                        @if (entrou(e)) {
                          <select formControlName="talla" [attr.aria-label]="'individual.talla' | t">
                            <option value="">{{ 'parellas.sen_talla' | t }}</option>
                            @for (t of tallasDisponibles; track t) {
                              <option [value]="t">{{ t }}</option>
                            }
                          </select>
                        }
                        <button type="submit" class="boton" [disabled]="enviando()">{{ 'comun.gardar' | t }}</button>
                        <button type="button" class="boton secundario" (click)="editandoEquipoId.set(null)">
                          {{ 'comun.cancelar' | t }}
                        </button>
                      </form>
                    } @else {
                      <strong>{{ e.nombre }}</strong>
                    }
                  </td>
                  <td>{{ e.categoriaNombre }}</td>
                  <td class="codigo">{{ formatear(e.codigo) }}</td>
                  <td class="suave">{{ tallaPersona(e) }}</td>
                  <td>{{ (entrou(e) ? 'individual.estado.entrou' : 'individual.estado.pendente') | t }}</td>
                  @if (!soloLectura()) {
                    <td class="acciones">
                      <button type="button" class="enlace" (click)="copiar(e)">
                        {{ (copiadoId() === e.id ? 'parellas.copiado' : 'parellas.copiar') | t }}
                      </button>
                      <button type="button" class="enlace" (click)="whatsapp(e)">
                        {{ 'parellas.whatsapp.boton' | t }}
                      </button>
                      <button type="button" class="enlace aviso-color" [disabled]="enviando()" (click)="pedirCambioCodigo(e)">
                        {{ 'parellas.cambiar_codigo' | t }}
                      </button>
                      <button type="button" class="enlace" [disabled]="enviando()" (click)="empezarEdicionEquipo(e)">
                        {{ 'parellas.editar' | t }}
                      </button>
                      @if (entrou(e)) {
                        <button
                          type="button"
                          class="enlace aviso-color"
                          [disabled]="enviando()"
                          (click)="pedirRestablecerPin(e, e.participantes[0])"
                        >
                          {{ 'parellas.restablecer_pin' | t }}
                        </button>
                      }
                      <button type="button" class="enlace peligro" [disabled]="enviando()" (click)="pedirEliminarEquipo(e)">
                        {{ 'parellas.eliminar' | t }}
                      </button>
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        } @else {
        <table>
          <thead>
            <tr>
              <th>{{ cabeceraNombre() }}</th>
              <th>{{ 'parellas.col.categoria' | t }}</th>
              <th>{{ 'parellas.col.codigo' | t }}</th>
              <th>{{ 'parellas.col.integrantes' | t }}</th>
              <th>{{ 'parellas.col.talla' | t }}</th>
              @if (!soloLectura()) {
                <th>{{ 'parellas.col.accions' | t }}</th>
              }
            </tr>
          </thead>
          <tbody>
            @for (e of equiposVisibles(); track e.id) {
              <tr class="equipo">
                <td>
                  @if (editandoEquipoId() === e.id) {
                    <form class="edicion" [formGroup]="formEquipo" (ngSubmit)="guardarEquipo(e)">
                      <input type="text" formControlName="nombre" [attr.aria-label]="'parellas.alta.nome' | t" />
                      <select formControlName="categoria" [attr.aria-label]="'parellas.alta.categoria' | t">
                        @for (c of l.categorias; track c.id) {
                          <option [value]="c.id">{{ c.nombre }}</option>
                        }
                      </select>
                      <button type="submit" class="boton" [disabled]="enviando()">{{ 'comun.gardar' | t }}</button>
                      <button type="button" class="boton secundario" (click)="editandoEquipoId.set(null)">
                        {{ 'comun.cancelar' | t }}
                      </button>
                    </form>
                  } @else {
                    <strong>{{ e.nombre }}</strong>
                  }
                </td>
                <td>{{ e.categoriaNombre }}</td>
                <td class="codigo">{{ formatear(e.codigo) }}</td>
                <td>
                  {{ integrantes(e) }}
                  @if (libres(e, l.personasPorEquipo); as n) {
                    @if (e.participantes.length > 0) {
                      ·
                    }
                    <span class="libre">{{
                      n === 1 ? ('parellas.praza_libre' | t) : ('parellas.prazas_libres' | t: { n: n })
                    }}</span>
                  }
                </td>
                <td class="suave">{{ tallas(e, l.personasPorEquipo) }}</td>
                @if (!soloLectura()) {
                  <td class="acciones">
                    <button type="button" class="enlace" (click)="copiar(e)">
                      {{ (copiadoId() === e.id ? 'parellas.copiado' : 'parellas.copiar') | t }}
                    </button>
                    <button type="button" class="enlace" (click)="whatsapp(e)">
                      {{ 'parellas.whatsapp.boton' | t }}
                    </button>
                    <button type="button" class="enlace aviso-color" [disabled]="enviando()" (click)="pedirCambioCodigo(e)">
                      {{ 'parellas.cambiar_codigo' | t }}
                    </button>
                    <button type="button" class="enlace" [disabled]="enviando()" (click)="empezarEdicionEquipo(e)">
                      {{ 'parellas.editar' | t }}
                    </button>
                    <button type="button" class="enlace peligro" [disabled]="enviando()" (click)="pedirEliminarEquipo(e)">
                      {{ 'parellas.eliminar' | t }}
                    </button>
                  </td>
                }
              </tr>
              <tr class="personas">
                <td [attr.colspan]="soloLectura() ? 5 : 6">
                  <details>
                    <summary>{{ 'parellas.persoas' | t }} ({{ e.participantes.length }})</summary>
                    @if (e.participantes.length === 0) {
                      <p class="suave">{{ 'parellas.sen_persoas' | t }}</p>
                    }
                    <ul>
                      @for (p of e.participantes; track p.id) {
                        <li class="persona">
                          @if (editandoPersonaId() === p.id) {
                            <form class="edicion" [formGroup]="formPersona" (ngSubmit)="guardarPersona(e, p)">
                              <input type="text" formControlName="nombre" [attr.aria-label]="'parellas.persoa.nome' | t" />
                              <select formControlName="talla" [attr.aria-label]="'parellas.persoa.talla' | t">
                                <option value="">{{ 'parellas.sen_talla' | t }}</option>
                                @for (t of tallasDisponibles; track t) {
                                  <option [value]="t">{{ t }}</option>
                                }
                              </select>
                              <button type="submit" class="boton" [disabled]="enviando()">{{ 'comun.gardar' | t }}</button>
                              <button type="button" class="boton secundario" (click)="editandoPersonaId.set(null)">
                                {{ 'comun.cancelar' | t }}
                              </button>
                            </form>
                          } @else {
                            <span class="nombre-persona">{{ p.nombre }} · {{ p.tallaCamiseta ?? '—' }}</span>
                            @if (!soloLectura()) {
                              <button type="button" class="enlace" [disabled]="enviando()" (click)="empezarEdicionPersona(p)">
                                {{ 'parellas.editar' | t }}
                              </button>
                              <button type="button" class="enlace aviso-color" [disabled]="enviando()" (click)="pedirRestablecerPin(e, p)">
                                {{ 'parellas.restablecer_pin' | t }}
                              </button>
                              <button type="button" class="enlace peligro" [disabled]="enviando()" (click)="pedirEliminarPersona(e, p)">
                                {{ 'parellas.eliminar' | t }}
                              </button>
                            }
                          }
                        </li>
                      }
                    </ul>
                  </details>
                </td>
              </tr>
            }
          </tbody>
        </table>
        }
        }
        @if (equiposVisibles().length === 0) {
          <p class="suave vacio">
            {{ (l.equipos.length === 0 ? clave('baleira') : clave('sen_resultados')) | t }}
          </p>
        }
      </div>
    } @else if (codigosCarga().length === 0) {
      <p class="suave">{{ 'comun.cargando' | t }}</p>
    }

    <app-dialogo-confirmacion
      [abierto]="confirmacion() !== null"
      [mensaje]="confirmacion()?.mensaje ?? ''"
      (confirmado)="confirmar()"
      (cancelado)="confirmacion.set(null)"
    />
    <app-pin-temporal-dialogo
      [pin]="pinTemporal()?.pin ?? null"
      [nombre]="pinTemporal()?.nombre ?? ''"
      (cerrado)="pinTemporal.set(null)"
    />
  `,
  styleUrl: './parejas.component.css',
})
export class ParejasComponent {
  readonly competicionId = input.required<number>();
  /** Estado de la competición (lo conoce el contenedor): FINALIZADA = solo lectura (RF35 de la 002). */
  readonly estado = input.required<EstadoCompeticion>();
  /** El contenedor sube este contador para pedir que se vuelva a leer la lista (por ejemplo, tras tocar las categorías). */
  readonly refresco = input(0);
  /** La competición ya no existe (otro organizador la eliminó): lo resuelve el contenedor (RF13). */
  readonly competicionNoEncontrada = output<void>();
  /** INSCRIPCION_CERRADA (otro organizador finalizó): vista desactualizada; el contenedor recarga con aviso (RF6). */
  readonly vistaDesactualizada = output<string>();

  private readonly servicio = inject(InscripcionService);
  private readonly resultados = inject(ResultadosService);
  private readonly traduccion = inject(TraduccionService);

  protected readonly lista = signal<ListaEquiposDto | null>(null);
  protected readonly codigosCarga = signal<string[]>([]);
  protected readonly codigosAccion = signal<string[]>([]);
  protected readonly enviando = signal(false);
  protected readonly filtro = signal('');
  protected readonly recienCreado = signal<EquipoDto | null>(null);
  /** Id del equipo cuyo "Copiar" acaba de pulsarse (muestra "Copiado" un momento). */
  protected readonly copiadoId = signal<number | null>(null);
  protected readonly editandoEquipoId = signal<number | null>(null);
  protected readonly editandoPersonaId = signal<number | null>(null);
  /** Acción pendiente de confirmación; solo al confirmar se llama al servidor (RF23, RF40, RF41). */
  protected readonly confirmacion = signal<{ mensaje: string; accion: () => void } | null>(null);
  /** PIN temporal: solo vive aquí mientras el diálogo está abierto (RF40). */
  protected readonly pinTemporal = signal<{ pin: string; nombre: string } | null>(null);

  protected readonly tallasDisponibles = TALLAS;
  protected readonly formatear = formatearCodigo;
  protected readonly integrantes = (equipo: EquipoDto): string => columnaIntegrantes(equipo);
  protected readonly libres = (equipo: EquipoDto, personas: number): number => prazasLibres(equipo, personas);
  protected readonly tallas = columnaTallas;
  protected readonly entrou = entrou;
  protected readonly tallaPersona = tallaIndividual;

  /** Competición individual (spec 004): cada inscripción es una persona. */
  protected readonly individual = computed(() => this.lista()?.personasPorEquipo === 1);
  /** Prefijo de los textos según la modalidad: `individual.<base>` o `parellas.<base>` (D13). */
  protected readonly clave = (base: string): string => (this.individual() ? 'individual.' : 'parellas.') + base;

  /**
   * Primera cabecera de la tabla con el contador (X1, RF5): "Equipos (35)" o, con filtros o búsqueda,
   * "Equipos (2 de 35)"; en individual, "Participantes (12)" / "Participantes (3 de 12)".
   */
  protected readonly cabeceraNombre = computed(() => {
    const l = this.lista();
    if (!l) {
      return '';
    }
    const base = this.clave('col.nome');
    const total = l.equipos.length;
    if (this.conFiltros()) {
      return this.traduccion.t(base + '_filtrado', { n: this.equiposVisibles().length, total });
    }
    return this.traduccion.t(base, { total: l.totalEquipos });
  });

  protected readonly formEquipo = new FormGroup({
    nombre: new FormControl('', { nonNullable: true }),
    categoria: new FormControl('', { nonNullable: true }),
    /** Solo se usa en individual y si la persona ya entró. */
    talla: new FormControl('', { nonNullable: true }),
  });
  protected readonly formPersona = new FormGroup({
    nombre: new FormControl('', { nonNullable: true }),
    talla: new FormControl('', { nonNullable: true }),
  });

  /** Solo lectura en FINALIZADA (RF35 de la 002, que la 003 mantiene). */
  protected readonly soloLectura = computed(() => this.estado() === 'FINALIZADA');

  /** RF7: la lista ordenada por categoría (orden de la configuración) y, dentro, por orden de alta. */
  private readonly ordenados = computed(() => {
    const l = this.lista();
    return l ? ordenarPorCategoria(l.equipos, l.categorias) : [];
  });

  /** Filtros de los desplegables (RF1 a RF4): empiezan de cero cada vez que se abre la pestaña (D4). */
  protected readonly filtros = signal<FiltrosParejas>(SIN_FILTROS);
  /** RF6, D13: el equipo o la persona recién guardados ya no cumplen los filtros y desaparecieron de la lista. */
  protected readonly ocultoPorFiltros = signal(false);

  /** Opciones del filtro de categoría: "Todas" y una por categoría, sin números (W4). */
  protected readonly opciones = computed(() => {
    const l = this.lista();
    return l ? opcionesCategoria(l.categorias) : [];
  });

  /** Resumen de camisetas sobre TODOS los equipos, sin buscador ni filtros (RF10, D5). */
  protected readonly resumen = computed(() => {
    const l = this.lista();
    return l ? resumenCamisetas(l.equipos) : null;
  });

  /** Lo que se pinta: la lista ordenada, con el buscador y con los filtros de los desplegables. */
  protected readonly equiposVisibles = computed(() =>
    aplicarFiltros(
      filtrarEquipos(this.ordenados(), this.filtro()),
      this.filtros(),
      this.lista()?.personasPorEquipo ?? 2,
    ),
  );

  /** RF5: hay algún filtro o texto en el buscador, y al menos un equipo. */
  protected readonly conFiltros = computed(
    () => (this.lista()?.equipos.length ?? 0) > 0 && (hayFiltros(this.filtros()) || this.filtro().trim() !== ''),
  );

  constructor() {
    // Se vuelve a leer la lista al cambiar la competición, su estado (tras "Empezar" o "Finalizar")
    // o el contador `refresco`. Lo que se lee dentro de `cargar` no se vigila (untracked).
    effect(() => {
      const id = this.competicionId();
      this.estado();
      this.refresco();
      untracked(() => this.cargar(id));
    });
  }

  /**
   * Lee la lista. Solo se vacía la pantalla (y sale "Cargando…") si cambia de competición;
   * al recargar por un cambio de estado o de categorías se deja la lista vieja hasta que llega la nueva.
   */
  private cargar(id: number): void {
    if (this.lista()?.competicionId !== id) {
      this.lista.set(null);
    }
    this.codigosCarga.set([]);
    this.servicio.listar(id).subscribe({
      next: (l) => this.leida(l),
      error: (err) => this.fallarCarga(extraerCodigos(err), this.codigosCarga),
    });
  }

  private recargar(): void {
    this.servicio.listar(this.compId()).subscribe({
      next: (l) => this.leida(l),
      error: (err) => this.fallarCarga(extraerCodigos(err), this.codigosAccion),
    });
  }

  /** Tras cada lectura se guarda la lista y, si la categoría filtrada ya no existe, se vuelve a "Todas" (RF6). */
  private leida(l: ListaEquiposDto): void {
    this.lista.set(l);
    this.filtros.update((f) => ajustarFiltros(f, l));
  }

  /** Si la competición ya no existe se avisa al contenedor y no se pinta nada (RF13); si no, se muestra el error. */
  private fallarCarga(codigos: string[], destino: { set(v: string[]): void }): void {
    if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
      this.competicionNoEncontrada.emit();
    } else if (codigos.includes('INSCRIPCION_CERRADA')) {
      this.vistaDesactualizada.emit('INSCRIPCION_CERRADA');
    } else {
      destino.set(codigos);
    }
  }

  protected cambiarBusqueda(texto: string): void {
    this.filtro.set(texto);
    this.ocultoPorFiltros.set(false);
  }

  /** Cambiar un filtro cierra sin guardar la edición en línea abierta y quita el aviso "Gardouse…" (D13). */
  protected cambiarFiltros(f: FiltrosParejas): void {
    this.filtros.set(f);
    this.editandoEquipoId.set(null);
    this.editandoPersonaId.set(null);
    this.ocultoPorFiltros.set(false);
  }

  /** RF5: vuelve a "Todas", sin estado ("Todos") y con el buscador vacío. */
  protected quitarFiltros(): void {
    this.cambiarFiltros(SIN_FILTROS);
    this.filtro.set('');
  }

  // ---- Alta, copiar y WhatsApp (RF1, RF8) ----

  protected alCrear(equipo: EquipoDto): void {
    this.codigosAccion.set([]);
    this.ocultoPorFiltros.set(false);
    this.recienCreado.set(equipo);
    this.recargar();
  }

  private texto(equipo: EquipoDto): string {
    return textoCompartir(
      this.traduccion,
      this.clave('whatsapp'),
      this.lista()?.competicionNombre ?? '',
      equipo.nombre,
      equipo.codigo,
    );
  }

  protected copiar(equipo: EquipoDto): void {
    // Solo el código (K7M-4XQ): para un cartel o para dictarlo. El mensaje completo va por WhatsApp.
    void navigator.clipboard?.writeText(formatearCodigo(equipo.codigo));
    this.copiadoId.set(equipo.id);
    setTimeout(() => this.copiadoId.set(null), 2000);
  }

  protected whatsapp(equipo: EquipoDto): void {
    window.open(urlWhatsApp(this.texto(equipo)), '_blank', 'noopener');
  }

  // ---- Confirmaciones ----

  private pedir(mensaje: string, accion: () => void): void {
    this.confirmacion.set({ mensaje, accion });
  }

  /**
   * Eliminar (RF35, D6): con la competición en curso puede haber resultados, así que justo antes de
   * confirmar se pide el recuento al servidor (la cifra no es la de hace un rato) y se añade al
   * mensaje: "Borraranse tamén 17 resultados." Sin resultados no se menciona nada. En otros estados
   * no puede haberlos y no se hace la petición.
   */
  private pedirConRecuento(mensaje: string, recuento: () => Observable<RecuentoResultados>, accion: () => void): void {
    if (this.estado() !== 'EN_CURSO') {
      this.pedir(mensaje, accion);
      return;
    }
    this.codigosAccion.set([]);
    this.ocultoPorFiltros.set(false);
    recuento().subscribe({
      next: (r) => this.pedir(this.conRecuento(mensaje, r.total), accion),
      error: (err) => this.fallarCarga(extraerCodigos(err), this.codigosAccion),
    });
  }

  private conRecuento(mensaje: string, total: number): string {
    if (total <= 0) {
      return mensaje;
    }
    const aviso = total === 1 ? this.traduccion.t('eliminar.resultados_un') : this.traduccion.t('eliminar.resultados', { n: total });
    // El aviso va ANTES de la pregunta final ("… Seguro que queres continuar?"), para que se lea
    // antes de decidir. Si el mensaje no acaba en pregunta, se añade al final.
    const pregunta = mensaje.lastIndexOf('Seguro que ');
    if (pregunta < 0) {
      return `${mensaje} ${aviso}`;
    }
    return `${mensaje.slice(0, pregunta)}${aviso} ${mensaje.slice(pregunta)}`;
  }

  protected confirmar(): void {
    const pendiente = this.confirmacion();
    this.confirmacion.set(null);
    pendiente?.accion();
  }

  protected pedirCambioCodigo(e: EquipoDto): void {
    const clave = this.individual() ? 'confirmar.individual.cambiar_codigo' : 'confirmar.cambiar_codigo';
    this.pedir(this.traduccion.t(clave, { equipo: e.nombre }), () =>
      this.ejecutar(this.servicio.cambiarCodigo(this.compId(), e.id), (nuevo) => this.reemplazarEquipo(nuevo)),
    );
  }

  protected pedirEliminarEquipo(e: EquipoDto): void {
    const clave = this.individual() ? 'confirmar.individual.eliminar' : 'confirmar.eliminar_equipo';
    this.pedirConRecuento(
      this.traduccion.t(clave, { equipo: e.nombre }),
      () => this.resultados.recuentoEquipo(this.compId(), e.id),
      () =>
        this.ejecutar(this.servicio.eliminarEquipo(this.compId(), e.id), () =>
          this.cambiarLista((l) => ({
            ...l,
            totalEquipos: l.totalEquipos - 1,
            equipos: l.equipos.filter((x) => x.id !== e.id),
          })),
        ),
    );
  }

  protected pedirEliminarPersona(e: EquipoDto, p: ParticipanteOrgDto): void {
    this.pedirConRecuento(
      this.traduccion.t('confirmar.eliminar_persoa', { nome: p.nombre }),
      () => this.resultados.recuentoParticipante(this.compId(), e.id, p.id),
      () =>
        this.ejecutar(this.servicio.eliminarParticipante(this.compId(), e.id, p.id), () =>
          this.reemplazarEquipo({ ...e, participantes: e.participantes.filter((x) => x.id !== p.id) }),
        ),
    );
  }

  protected pedirRestablecerPin(e: EquipoDto, p: ParticipanteOrgDto): void {
    this.pedir(this.traduccion.t('confirmar.restablecer_pin', { nome: p.nombre }), () =>
      this.ejecutar(this.servicio.restablecerPin(this.compId(), e.id, p.id), (r) =>
        this.pinTemporal.set({ pin: r.pinTemporal, nombre: p.nombre }),
      ),
    );
  }

  // ---- Edición en línea (RF22, RF31) ----

  protected empezarEdicionEquipo(e: EquipoDto): void {
    this.formEquipo.setValue({
      nombre: e.nombre,
      categoria: String(e.categoriaId),
      talla: e.participantes[0]?.tallaCamiseta ?? '',
    });
    this.editandoEquipoId.set(e.id);
  }

  protected guardarEquipo(e: EquipoDto): void {
    const { nombre, categoria, talla } = this.formEquipo.getRawValue();
    // La talla solo viaja en individual y si la persona ya entró; si no, el campo ni se envía (RF8).
    const datos =
      this.individual() && entrou(e)
        ? { nombre, categoriaId: Number(categoria), tallaCamiseta: talla || null }
        : { nombre, categoriaId: Number(categoria) };
    this.ejecutar(
      this.servicio.editarEquipo(this.compId(), e.id, datos),
      (nuevo) => {
        this.editandoEquipoId.set(null);
        this.reemplazarEquipo(nuevo);
        this.avisarSiOculto(nuevo.id);
      },
    );
  }

  protected empezarEdicionPersona(p: ParticipanteOrgDto): void {
    this.formPersona.setValue({ nombre: p.nombre, talla: p.tallaCamiseta ?? '' });
    this.editandoPersonaId.set(p.id);
  }

  protected guardarPersona(e: EquipoDto, p: ParticipanteOrgDto): void {
    const { nombre, talla } = this.formPersona.getRawValue();
    this.ejecutar(
      this.servicio.editarParticipante(this.compId(), e.id, p.id, { nombre, tallaCamiseta: talla || null }),
      (nuevo) => {
        this.editandoPersonaId.set(null);
        this.reemplazarEquipo({
          ...e,
          participantes: e.participantes.map((x) => (x.id === nuevo.id ? nuevo : x)),
        });
        this.avisarSiOculto(e.id);
      },
    );
  }

  // ---- Apoyo ----

  private compId(): number {
    return this.competicionId();
  }

  private cambiarLista(cambio: (l: ListaEquiposDto) => ListaEquiposDto): void {
    this.lista.update((l) => (l ? cambio(l) : l));
  }

  private reemplazarEquipo(nuevo: EquipoDto): void {
    this.cambiarLista((l) => ({ ...l, equipos: l.equipos.map((x) => (x.id === nuevo.id ? nuevo : x)) }));
  }

  /**
   * D13: si al guardar la edición el equipo ya no cumple los filtros, desaparece de la lista; se
   * avisa (en el sitio del aviso de creado, que se quita) para que no parezca que se ha perdido.
   */
  private avisarSiOculto(equipoId: number): void {
    if (!this.equiposVisibles().some((x) => x.id === equipoId)) {
      this.recienCreado.set(null);
      this.ocultoPorFiltros.set(true);
    }
  }

  /** Llama al servidor; si va bien ejecuta `alExito`; si no, muestra el error sin tocar lo escrito. */
  private ejecutar<T>(peticion: Observable<T>, alExito: (r: T) => void): void {
    this.enviando.set(true);
    this.codigosAccion.set([]);
    this.ocultoPorFiltros.set(false);
    peticion.subscribe({
      next: (r) => {
        this.enviando.set(false);
        alExito(r);
      },
      error: (err) => {
        this.enviando.set(false);
        this.fallarCarga(extraerCodigos(err), this.codigosAccion);
      },
    });
  }
}
