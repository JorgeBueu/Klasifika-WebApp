import { Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { extraerCampos, extraerCodigos } from '../../../core/api/errores';
import { EstadoCompeticion, MonitorDto, ViaMonitorDto } from '../../../core/api/modelos';
import { MonitoresService } from '../../../core/api/monitores.service';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../../core/i18n/traducir.pipe';
import { DialogoConfirmacionComponent } from '../../../shared/dialogo-confirmacion.component';
import { MensajesErrorComponent } from '../../../shared/mensajes-error.component';

/** Errores del alta: uno por campo (si el servidor lo indica) y el resto, generales. */
interface ErroresAlta {
  campos: Record<string, string>;
  generales: string[];
}
const SIN_ERRORES: ErroresAlta = { campos: {}, generales: [] };

/**
 * Apartado "Monitores" de la pantalla de la competición (spec 005, RF8). Se ve en todos los estados:
 *  - alta de monitores (Usuario, Nome completo, Contrasinal), con el error junto a cada campo;
 *  - lista de los monitores de la organización con "Cambiar contrasinal" y "Eliminar";
 *  - una fila por vía con un selector del monitor ("Sen monitor" si no tiene).
 * En pantallas anchas va en dos columnas (monitores a la izquierda, "Asignación de vías" a la derecha,
 * solo vías) y en el móvil se apilan (spec 006, RF14).
 * Todo guarda al momento (no pasa por el guardado único con versión de la 003). En FINALIZADA los
 * selectores de las vías quedan desactivados (solo lectura); el alta, el cambio de contrasinal y
 * "Eliminar" siguen disponibles. Es solo ayuda visual: quien decide es el servidor.
 */
@Component({
  selector: 'app-monitores',
  imports: [
    ReactiveFormsModule,
    TraducirPipe,
    MensajesErrorComponent,
    DialogoConfirmacionComponent,
  ],
  template: `
    <app-mensajes-error [codigos]="codigosCarga()" />

    <div class="columnas">
      <!-- Izquierda: monitores de la organización (RF14). -->
      <section class="columna">
        <h2>{{ 'monitores.titulo' | t }}</h2>

        <form class="alta tarjeta" [formGroup]="form" (ngSubmit)="crear()">
          <div class="campos">
            <label class="campo">
              {{ 'monitores.usuario' | t }}
              <input
                id="monitor-usuario"
                type="text"
                formControlName="nombreUsuario"
                autocomplete="off"
              />
              @if (errorCampo('nombreUsuario'); as e) {
                <span class="error-campo" role="alert">{{ traducir(e) }}</span>
              }
            </label>
            <label class="campo">
              {{ 'monitores.nome' | t }}
              <input
                id="monitor-nome"
                type="text"
                formControlName="nombreCompleto"
                autocomplete="off"
              />
              @if (errorCampo('nombreCompleto'); as e) {
                <span class="error-campo" role="alert">{{ traducir(e) }}</span>
              }
            </label>
            <label class="campo">
              {{ 'monitores.contrasinal' | t }}
              <input
                id="monitor-contrasinal"
                type="password"
                formControlName="contrasena"
                autocomplete="new-password"
              />
              @if (errorCampo('contrasena'); as e) {
                <span class="error-campo" role="alert">{{ traducir(e) }}</span>
              }
            </label>
            <button type="submit" class="boton" [disabled]="enviando()">
              {{ 'monitores.engadir' | t }}
            </button>
          </div>
          <app-mensajes-error [codigos]="erroresAlta().generales" />
        </form>

        <app-mensajes-error [codigos]="codigosAccion()" />

        @if (monitores(); as lista) {
          @if (lista.length === 0) {
            <p class="suave">{{ 'monitores.baleiro' | t }}</p>
          } @else {
            <ul class="lista">
              @for (m of lista; track m.id) {
                <li class="monitor">
                  <span class="nombre"
                    >{{ m.nombreCompleto }} <span class="suave">· {{ m.nombreUsuario }}</span></span
                  >
                  <button
                    type="button"
                    class="boton secundario"
                    [disabled]="enviando()"
                    (click)="abrirContrasena(m)"
                  >
                    {{ 'monitores.cambiar_contrasinal' | t }}
                  </button>
                  <button
                    type="button"
                    class="boton secundario peligro"
                    [disabled]="enviando()"
                    (click)="pedirEliminar(m)"
                  >
                    {{ 'monitores.eliminar' | t }}
                  </button>
                  @if (editandoId() === m.id) {
                    <form
                      class="contrasena"
                      (ngSubmit)="guardarContrasena(m)"
                      [formGroup]="formContrasena"
                    >
                      <label class="campo">
                        {{ 'monitores.contrasinal_nova' | t }}
                        <input
                          type="password"
                          formControlName="contrasena"
                          autocomplete="new-password"
                        />
                      </label>
                      <button type="submit" class="boton" [disabled]="enviando()">
                        {{ 'comun.gardar' | t }}
                      </button>
                      <button type="button" class="boton secundario" (click)="editandoId.set(null)">
                        {{ 'comun.cancelar' | t }}
                      </button>
                      <app-mensajes-error [codigos]="codigosContrasena()" />
                    </form>
                  }
                </li>
              }
            </ul>
          }
          @if (avisoGardado()) {
            <p class="aviso-atencion" role="status">{{ 'monitores.contrasinal_gardado' | t }}</p>
          }
        } @else if (codigosCarga().length === 0) {
          <p class="suave">{{ 'comun.cargando' | t }}</p>
        }
      </section>

      <!-- Derecha: asignación de vías; solo vías, los bloques los registra cada participante (RF14). -->
      <section class="columna">
        <h2>{{ 'monitores.asignacion' | t }}</h2>
        @let lista = monitores() ?? [];
        @if (vias(); as filas) {
          @if (filas.length === 0) {
            <p class="suave">{{ 'monitores.sen_vias_competicion' | t }}</p>
          } @else {
            <table>
              <tbody>
                @for (v of filas; track v.pruebaId) {
                  <tr>
                    <td>{{ 'monitor.via' | t: { n: v.numero } }}</td>
                    <td>
                      <select
                        [attr.aria-label]="'monitor.via' | t: { n: v.numero }"
                        [disabled]="estado() === 'FINALIZADA' || enviando()"
                        (change)="asignar(v, $event)"
                      >
                        <option value="" [selected]="v.monitorId === null">
                          {{ 'monitores.sen_monitor' | t }}
                        </option>
                        @for (m of lista; track m.id) {
                          <option [value]="m.id" [selected]="m.id === v.monitorId">
                            {{ m.nombreCompleto }}
                          </option>
                        }
                        @if (v.monitorId !== null && !esta(lista, v.monitorId)) {
                          <option [value]="v.monitorId" selected>{{ v.monitorNombre }}</option>
                        }
                      </select>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          }
        } @else if (codigosCarga().length === 0) {
          <p class="suave">{{ 'comun.cargando' | t }}</p>
        }
      </section>
    </div>

    <app-dialogo-confirmacion
      [abierto]="porEliminar() !== null"
      [mensaje]="mensajeEliminar()"
      (confirmado)="eliminar()"
      (cancelado)="porEliminar.set(null)"
    />
  `,
  styleUrl: './monitores.component.css',
})
export class MonitoresComponent {
  readonly competicionId = input.required<number>();
  /** Estado de la competición: en FINALIZADA la asignación de vías es de solo lectura (RF8). */
  readonly estado = input.required<EstadoCompeticion>();
  /** La competición ya no existe (otro organizador la eliminó): lo resuelve el contenedor (RF13 de la 003). */
  readonly competicionNoEncontrada = output<void>();
  /** CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA al asignar: vista desactualizada; el contenedor recarga con aviso (RF6). */
  readonly vistaDesactualizada = output<string>();

  private readonly servicio = inject(MonitoresService);
  private readonly traduccion = inject(TraduccionService);

  protected readonly monitores = signal<MonitorDto[] | null>(null);
  protected readonly vias = signal<ViaMonitorDto[] | null>(null);
  protected readonly codigosCarga = signal<string[]>([]);
  /** Errores de eliminar y de asignar (el alta y la contraseña tienen los suyos). */
  protected readonly codigosAccion = signal<string[]>([]);
  protected readonly erroresAlta = signal<ErroresAlta>(SIN_ERRORES);
  protected readonly codigosContrasena = signal<string[]>([]);
  protected readonly enviando = signal(false);
  /** Monitor cuyo formulario de "Cambiar contrasinal" está abierto. */
  protected readonly editandoId = signal<number | null>(null);
  protected readonly avisoGardado = signal(false);
  /** Monitor pendiente de confirmar la eliminación; null = diálogo cerrado. */
  protected readonly porEliminar = signal<MonitorDto | null>(null);

  protected readonly form = new FormGroup({
    nombreUsuario: new FormControl('', { nonNullable: true }),
    nombreCompleto: new FormControl('', { nonNullable: true }),
    contrasena: new FormControl('', { nonNullable: true }),
  });
  protected readonly formContrasena = new FormGroup({
    contrasena: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    // Cada vez que cambia la competición se vuelve a leer todo (monitores y vías).
    effect(() => {
      const id = this.competicionId();
      untracked(() => this.cargar(id));
    });
  }

  protected mensajeEliminar(): string {
    const m = this.porEliminar();
    return m ? this.traduccion.t('monitores.confirmar_eliminar', { nome: m.nombreCompleto }) : '';
  }

  protected traducir(codigo: string): string {
    return this.traduccion.traducirError(codigo);
  }

  protected errorCampo(campo: string): string | null {
    return this.erroresAlta().campos[campo] ?? null;
  }

  protected esta(lista: MonitorDto[], id: number): boolean {
    return lista.some((m) => m.id === id);
  }

  // ---- Carga ----

  private cargar(compId: number): void {
    this.codigosCarga.set([]);
    this.cargarMonitores();
    this.cargarVias(compId);
  }

  private cargarMonitores(): void {
    this.servicio.listar().subscribe({
      next: (lista) => this.monitores.set(lista),
      error: (err) => this.codigosCarga.set(extraerCodigos(err)),
    });
  }

  private cargarVias(compId: number): void {
    this.servicio.vias(compId).subscribe({
      next: (filas) => this.vias.set(filas),
      error: (err) => {
        const codigos = extraerCodigos(err);
        if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
          this.competicionNoEncontrada.emit();
        } else {
          this.codigosCarga.set(codigos);
        }
      },
    });
  }

  // ---- Alta (RF2) ----

  protected crear(): void {
    this.enviando.set(true);
    this.erroresAlta.set(SIN_ERRORES);
    this.avisoGardado.set(false);
    this.servicio.crear(this.form.getRawValue()).subscribe({
      next: () => {
        this.enviando.set(false);
        this.form.reset({ nombreUsuario: '', nombreCompleto: '', contrasena: '' });
        // La lista la ordena el servidor: se vuelve a leer.
        this.cargarMonitores();
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        const campos = { ...extraerCampos(err) };
        // USUARIO_DUPLICADO (409) no trae `campos`: se pinta junto al campo Usuario igualmente.
        if (codigos.includes('USUARIO_DUPLICADO') && !campos['nombreUsuario']) {
          campos['nombreUsuario'] = 'USUARIO_DUPLICADO';
        }
        const deCampo = Object.values(campos);
        // Los campos conservan lo escrito.
        this.erroresAlta.set({ campos, generales: codigos.filter((c) => !deCampo.includes(c)) });
      },
    });
  }

  // ---- Cambiar contraseña (RF3) ----

  protected abrirContrasena(m: MonitorDto): void {
    this.formContrasena.reset({ contrasena: '' });
    this.codigosContrasena.set([]);
    this.avisoGardado.set(false);
    this.editandoId.set(m.id);
  }

  protected guardarContrasena(m: MonitorDto): void {
    this.enviando.set(true);
    this.codigosContrasena.set([]);
    this.servicio.cambiarContrasena(m.id, this.formContrasena.getRawValue()).subscribe({
      next: () => {
        this.enviando.set(false);
        this.editandoId.set(null);
        this.avisoGardado.set(true);
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        if (codigos.includes('MONITOR_NO_ENCONTRADO')) {
          // Otra persona lo eliminó mientras tanto: se cierra el formulario y se actualiza todo.
          this.editandoId.set(null);
          this.codigosAccion.set(codigos);
          this.cargar(this.competicionId());
        } else {
          this.codigosContrasena.set(codigos);
        }
      },
    });
  }

  // ---- Eliminar (RF4) ----

  protected pedirEliminar(m: MonitorDto): void {
    this.codigosAccion.set([]);
    this.avisoGardado.set(false);
    this.porEliminar.set(m);
  }

  protected eliminar(): void {
    const m = this.porEliminar();
    this.porEliminar.set(null);
    if (!m) {
      return;
    }
    this.enviando.set(true);
    this.codigosAccion.set([]);
    this.servicio.eliminar(m.id).subscribe({
      next: () => {
        this.enviando.set(false);
        if (this.editandoId() === m.id) {
          this.editandoId.set(null);
        }
        // Sus vías han quedado sin monitor: se leen de nuevo.
        this.cargar(this.competicionId());
      },
      error: (err) => {
        this.enviando.set(false);
        const codigos = extraerCodigos(err);
        this.codigosAccion.set(codigos);
        // MONITOR_CON_RESULTADOS no cambia nada; MONITOR_NO_ENCONTRADO sí: ya no está.
        if (codigos.includes('MONITOR_NO_ENCONTRADO')) {
          this.cargar(this.competicionId());
        }
      },
    });
  }

  // ---- Asignar vías (RF5, RF6) ----

  protected asignar(via: ViaMonitorDto, evento: Event): void {
    const select = evento.target as HTMLSelectElement;
    const monitorId = select.value === '' ? null : Number(select.value);
    this.enviando.set(true);
    this.codigosAccion.set([]);
    this.servicio.asignar(this.competicionId(), via.pruebaId, { monitorId }).subscribe({
      next: (filas) => {
        this.enviando.set(false);
        this.vias.set(filas);
      },
      error: (err) => {
        this.enviando.set(false);
        // El selector vuelve a lo que había: el cambio no se guardó.
        select.value = via.monitorId === null ? '' : String(via.monitorId);
        const codigos = extraerCodigos(err);
        if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
          this.competicionNoEncontrada.emit();
          return;
        }
        // Vista desactualizada (RF6): otro organizador finalizó (CONFIGURACION_BLOQUEADA) o redujo las
        // vías (PRUEBA_NO_ENCONTRADA). Lo avisamos al contenedor, que recarga la competición, y aquí
        // se vuelven a leer monitores y vías. No se pinta como error.
        const desactualizado = ['CONFIGURACION_BLOQUEADA', 'PRUEBA_NO_ENCONTRADA'].find((c) =>
          codigos.includes(c),
        );
        if (desactualizado) {
          this.vistaDesactualizada.emit(desactualizado);
          this.cargar(this.competicionId());
          return;
        }
        this.codigosAccion.set(codigos);
        if (codigos.includes('MONITOR_NO_ENCONTRADO')) {
          this.cargar(this.competicionId());
        }
      },
    });
  }
}
