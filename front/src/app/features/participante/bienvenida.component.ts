import { afterNextRender, Component, computed, ElementRef, inject, Injector, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { EntradaService } from '../../core/api/entrada.service';
import { extraerCodigos } from '../../core/api/errores';
import { BienvenidaDto, TALLAS } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { MarcaEstadoComponent } from './marca-estado.component';

/**
 * Bienvenida del participante (`/participante`, RF29, RF30, RF42). Carga sus datos con la
 * sesión; si el servidor dice que ya no vale, lleva a la pantalla que corresponda. Mientras la
 * inscripción esté abierta puede corregir sus datos con "Editar"; después, solo lectura.
 * Cada vez que llegan datos del servidor se refresca la cabecera (`actualizarDatos`).
 */
@Component({
  selector: 'app-bienvenida',
  imports: [TraducirPipe, MensajesErrorComponent, MarcaEstadoComponent],
  template: `
    @if (datos()?.estadoCompeticion === 'INSCRIPCION_ABIERTA') {
      <section class="tarjeta estado">
        <app-marca-estado estado="INSCRIPCION_ABIERTA" />
        <p class="texto-estado">
          {{ (individual() ? 'benvida.estado.individual' : 'benvida.estado.parellas') | t }}
        </p>
        @if (!editando()) {
          <button type="button" class="boton secundario" [disabled]="comprobando()" (click)="comprobar()">
            {{ (comprobando() ? 'benvida.comprobando' : 'benvida.comprobar') | t }}
          </button>
        }
        @if (comprobacion(); as c) {
          <p class="comprobacion" role="status">{{ c | t }}</p>
        }
      </section>
    }
    @if (aviso(); as a) {
      <p class="aviso-atencion" role="alert">{{ a | t }}</p>
    }
    @if (datos(); as d) {
      <div class="tarjeta">
        <h1>{{ 'benvida.titulo' | t }}</h1>
        <p class="competicion">{{ d.competicionNombre }} · {{ d.organizacionNombre }}</p>
        <dl>
          @if (!individual()) {
            <dt>{{ 'benvida.equipo' | t }}</dt>
            <dd>{{ d.equipoNombre }}</dd>
          }
          <dt>{{ 'benvida.categoria' | t }}</dt>
          <dd>{{ d.categoriaNombre }}</dd>
          @if (!individual()) {
            <dt>{{ 'benvida.integrantes' | t }}</dt>
            <dd>{{ nombresIntegrantes() }}</dd>
          }
        </dl>
      </div>

      <section class="tarjeta datos">
        <h2>{{ 'benvida.datos' | t }}</h2>
        @if (!editando()) {
          <dl>
            <dt>{{ 'benvida.nome' | t }}</dt>
            <dd>{{ d.nombre }}</dd>
            <dt>{{ 'benvida.talla' | t }}</dt>
            <dd>{{ d.tallaCamiseta ?? ('entrada.sen_talla' | t) }}</dd>
          </dl>
          @if (gardado()) {
            <p class="gardado" role="status">{{ 'benvida.gardado' | t }}</p>
          }
          @if (d.edicionPermitida) {
            <button type="button" class="boton" (click)="editar()">{{ 'benvida.editar' | t }}</button>
          }
        } @else {
          <form (submit)="guardar($event)">
            @if (individual()) {
              <p class="nome-fixo">{{ d.nombre }}</p>
              <p class="so-lectura">{{ 'benvida.nome_organizacion' | t }}</p>
            } @else {
              <label for="nome">{{ 'benvida.nome' | t }}</label>
              <input
                id="nome"
                type="text"
                autocomplete="off"
                [value]="nombre()"
                (input)="nombre.set(valor($event))"
              />
            }
            <label for="talla">{{ 'benvida.talla' | t }}</label>
            <select id="talla" (change)="talla.set(valor($event))">
              <option value="" [selected]="talla() === ''">{{ 'entrada.sen_talla' | t }}</option>
              @for (t of tallas; track t) {
                <option [value]="t" [selected]="talla() === t">{{ t }}</option>
              }
            </select>

            <app-mensajes-error [codigos]="errores()" [individual]="individual()" />

            <button type="submit" class="boton" [disabled]="enviando()">{{ 'comun.gardar' | t }}</button>
            <button type="button" class="boton secundario" [disabled]="enviando()" (click)="cancelar()">
              {{ 'comun.cancelar' | t }}
            </button>
          </form>
        }
      </section>
    } @else {
      <app-mensajes-error [codigos]="errores()" />
    }
  `,
  styleUrl: './bienvenida.component.css',
})
export class BienvenidaComponent implements OnInit {
  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly sesion = inject(SesionParticipanteService);
  private readonly avisos = inject(AvisoService);
  private readonly injector = inject(Injector);
  private readonly raiz = inject(ElementRef<HTMLElement>);

  protected readonly tallas = TALLAS;
  protected readonly datos = signal<BienvenidaDto | null>(null);
  protected readonly nombre = signal('');
  protected readonly talla = signal('');
  protected readonly errores = signal<string[]>([]);
  /** Aviso que dejó otra pantalla al mandar aquí (p. ej. `erro.RESULTADOS_CERRADOS`); se muestra una vez. */
  protected readonly aviso = signal<string | null>(null);
  protected readonly enviando = signal(false);
  protected readonly gardado = signal(false);
  /** Formulario abierto (RF2); si no, vista de solo lectura. */
  protected readonly editando = signal(false);
  /** Competición individual (spec 004): sin equipo ni integrantes y con el nombre en solo lectura. */
  protected readonly individual = computed(() => this.datos()?.personasPorEquipo === 1);

  /** Relectura en curso de "Comprobar de novo" (RF7): desactiva el botón y cambia su texto. */
  protected readonly comprobando = signal(false);
  /** Aviso breve del resultado de la comprobación (clave de `gl.ts`), o null. */
  protected readonly comprobacion = signal<string | null>(null);

  ngOnInit(): void {
    this.entrada.yo().subscribe({
      next: (b) => {
        // EN_CURSO -> "Bloques" y FINALIZADA -> "Clasificación" (spec 010, RF3, RF19). El aviso pendiente de otra
        // pantalla NO se toma aquí: se queda para la pantalla de destino (D49). Solo se toma si esta pantalla se queda.
        if (this.irAPantallaDeTrabajo(b)) {
          return;
        }
        this.aviso.set(this.avisos.tomar());
        this.aplicar(b);
      },
      error: (err) => {
        this.aviso.set(this.avisos.tomar());
        const codigos = extraerCodigos(err);
        // El interceptor ya borró la sesión; aquí solo se decide la pantalla (RF29).
        if (codigos.includes('SESION_FINALIZADA')) {
          this.router.navigate(['/participante/competicion-rematada']);
        } else if (codigos.includes('SESION_NO_VALIDA')) {
          this.router.navigate(['/participante/sesion-non-valida']);
        } else {
          this.errores.set(codigos);
        }
      },
    });
  }

  /** "Comprobar de novo" (RF7): vuelve a leer los datos; una segunda pulsación mientras lee no hace nada. */
  protected comprobar(): void {
    if (this.comprobando()) {
      return;
    }
    this.gardado.set(false);
    this.aviso.set(null);
    this.comprobacion.set(null);
    this.comprobando.set(true);
    this.releer();
  }

  /**
   * Lee de nuevo los datos y decide la pantalla (T-10). Si sigue abierta, refresca y avisa.
   * Si no hay navegación a Bloques, retira el aviso pendiente de otra pantalla (D19).
   */
  private releer(): void {
    this.entrada.yo().subscribe({
      next: (b) => {
        this.comprobando.set(false);
        if (this.irAPantallaDeTrabajo(b)) {
          return;
        }
        this.avisos.tomar();
        if (b.estadoCompeticion === 'INSCRIPCION_ABIERTA') {
          this.aplicar(b);
          this.comprobacion.set('benvida.non_empezou');
        } else {
          this.comprobacion.set('benvida.comprobar_erro');
        }
      },
      error: (err) => {
        this.comprobando.set(false);
        this.avisos.tomar();
        const codigos = extraerCodigos(err);
        if (codigos.includes('SESION_FINALIZADA')) {
          this.router.navigate(['/participante/competicion-rematada']);
        } else if (codigos.includes('SESION_NO_VALIDA')) {
          this.router.navigate(['/participante/sesion-non-valida']);
        } else {
          this.comprobacion.set('benvida.comprobar_erro');
        }
      },
    });
  }

  /**
   * Si la competición ya no está en inscripción, esta pantalla no es la de trabajo: EN_CURSO va a "Bloques" y
   * FINALIZADA a "Clasificación", con `replaceUrl` para que "atrás" no vuelva aquí. Devuelve true si navega.
   */
  private irAPantallaDeTrabajo(b: BienvenidaDto): boolean {
    if (b.estadoCompeticion === 'EN_CURSO') {
      this.router.navigate(['/participante/bloques'], { replaceUrl: true });
      return true;
    }
    if (b.estadoCompeticion === 'FINALIZADA') {
      this.router.navigate(['/participante/clasificacion'], { replaceUrl: true });
      return true;
    }
    return false;
  }

  protected nombresIntegrantes(): string {
    return (this.datos()?.integrantes ?? []).map((i) => i.nombre).join(' · ');
  }

  protected valor(evento: Event): string {
    return (evento.target as HTMLInputElement | HTMLSelectElement).value;
  }

  /** "Editar" (RF2): abre el formulario con los datos guardados y lleva el foco al primer campo. */
  protected editar(): void {
    const d = this.datos();
    if (!d?.edicionPermitida) {
      return;
    }
    this.nombre.set(d.nombre);
    this.talla.set(d.tallaCamiseta ?? '');
    this.errores.set([]);
    this.gardado.set(false);
    this.comprobacion.set(null);
    this.editando.set(true);
    afterNextRender(
      () => {
        const campo = (this.raiz.nativeElement as HTMLElement).querySelector<HTMLElement>('#nome, #talla');
        campo?.focus();
      },
      { injector: this.injector },
    );
  }

  /** "Cancelar" (RF5): descarta lo escrito y los errores; no envía nada. */
  protected cancelar(): void {
    if (this.enviando()) {
      return;
    }
    this.errores.set([]);
    this.editando.set(false);
  }

  protected guardar(evento: Event): void {
    evento.preventDefault();
    if (!this.datos()?.edicionPermitida || this.enviando()) {
      return;
    }
    this.errores.set([]);
    this.gardado.set(false);
    this.enviando.set(true);
    this.entrada.corregirYo({ nombre: this.nombre(), tallaCamiseta: this.talla() || null }).subscribe({
      next: (b) => {
        this.aplicar(b);
        this.editando.set(false);
        this.gardado.set(true);
        this.enviando.set(false);
      },
      error: (err) => {
        // Lo escrito se conserva (RF38 de la 001); un 401 ya lo gestiona el interceptor.
        const codigos = extraerCodigos(err);
        if (codigos.includes('SESION_NO_VALIDA')) {
          this.router.navigate(['/participante/sesion-non-valida']);
        } else if (codigos.includes('SESION_FINALIZADA')) {
          this.router.navigate(['/participante/competicion-rematada']);
        } else if (codigos.includes('EDICION_PARTICIPANTE_CERRADA')) {
          // La competición empezó con el formulario abierto: se cierra sin guardar y se relee (RF4, D19).
          this.editando.set(false);
          this.avisos.poner('erro.EDICION_PARTICIPANTE_CERRADA');
          this.comprobacion.set(null);
          this.comprobando.set(true);
          this.releer();
        } else {
          this.errores.set(codigos);
        }
        this.enviando.set(false);
      },
    });
  }

  /** Datos nuevos del servidor: formulario y cabecera al día (RF42). */
  private aplicar(b: BienvenidaDto): void {
    this.datos.set(b);
    this.nombre.set(b.nombre);
    this.talla.set(b.tallaCamiseta ?? '');
    this.sesion.actualizarDatos(b);
  }
}
