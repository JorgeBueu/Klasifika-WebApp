import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { extraerCodigos, extraerReintento } from '../../core/api/errores';
import { EntradaService } from '../../core/api/entrada.service';
import { EntradaDto, EquipoPublicoDto } from '../../core/api/modelos';
import { TraduccionService } from '../../core/i18n/traduccion.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { normalizarCodigo } from '../../core/participante/codigo-equipo';
import {
  SesionParticipante,
  SesionParticipanteService,
} from '../../core/participante/sesion-participante.service';
import { DialogoConfirmacionComponent } from '../../shared/dialogo-confirmacion.component';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { PinNovoComponent } from './pin-novo.component';
import { DatosUnirse, UnirseComponent } from './unirse.component';
import { XaEstouComponent } from './xa-estou.component';

/** Botones que puede ofrecer la pantalla del equipo (RF14, RF28). */
export type OpcionEquipo = 'continuar' | 'outraPersoa' | 'unirse' | 'xaEstou';

type Paso = 'codigo' | 'equipo' | 'unirse' | 'xaEstou' | 'pinNovo';

/**
 * Qué botones se ofrecen según el equipo y la sesión guardada en el dispositivo (RF14, RF28).
 * Función pura para poder probar todos los casos sin pintar nada.
 *  - Sin sesión: "Unirme" si hay plaza y "Xa estou" si ya hay alguien dentro.
 *  - Sesión de este mismo equipo: "Continuar" siempre; "Entrar como outra persoa" si hay otro
 *    integrante; "Unirme" si hay plaza.
 *  - Sesión de otro equipo: "Continuar" y las opciones sin sesión.
 *  - En FINALIZADA (periodo de solo lectura, spec 010, RF18) nunca "Unirme" ni "Entrar": ya no puede entrar nadie nuevo.
 */
export function opcionesEquipo(
  info: Pick<EquipoPublicoDto, 'equipoId' | 'integrantes' | 'plazasLibres'> &
    Partial<Pick<EquipoPublicoDto, 'estadoCompeticion'>>,
  sesion: Pick<SesionParticipante, 'equipoId' | 'participanteId'> | null,
): OpcionEquipo[] {
  const hayPlaza = info.plazasLibres > 0 && info.estadoCompeticion !== 'FINALIZADA';
  const opciones: OpcionEquipo[] = [];
  if (sesion && sesion.equipoId === info.equipoId) {
    opciones.push('continuar');
    if (info.integrantes.some((i) => i.id !== sesion.participanteId)) {
      opciones.push('outraPersoa');
    }
    if (hayPlaza) {
      opciones.push('unirse');
    }
    return opciones;
  }
  if (sesion) {
    opciones.push('continuar');
  }
  if (hayPlaza) {
    opciones.push('unirse');
  }
  if (info.integrantes.length > 0) {
    opciones.push('xaEstou');
  }
  return opciones;
}

/**
 * Pantalla de entrada del participante (`/entrar` y `/c/:codigo`): componente CONTENEDOR.
 * Lleva el paso (código → equipo → unirse / xa estou / PIN nuevo), hace todas las llamadas y
 * decide cuándo pedir confirmación (RF28). Los formularios son hijos de presentación.
 *
 * Reglas que cumple:
 *  - El enlace `/c/:codigo` solo rellena y consulta; no envía ninguna entrada (RF9).
 *  - Una entrada fallida o cancelada NO toca la sesión guardada (RF28).
 *  - El PIN temporal vive solo en un signal de este componente, nunca en localStorage (RF27).
 */
@Component({
  selector: 'app-entrada',
  imports: [
    NgTemplateOutlet,
    RouterLink,
    TraducirPipe,
    MensajesErrorComponent,
    DialogoConfirmacionComponent,
    UnirseComponent,
    XaEstouComponent,
    PinNovoComponent,
  ],
  templateUrl: './entrada.component.html',
  styleUrl: './entrada.component.css',
})
export class EntradaComponent implements OnInit {
  /** Parámetro `:codigo` de la ruta `/c/:codigo` (llega como input por `withComponentInputBinding`). */
  readonly codigo = input<string>();

  private readonly entrada = inject(EntradaService);
  private readonly router = inject(Router);
  private readonly traduccion = inject(TraduccionService);
  protected readonly sesion = inject(SesionParticipanteService);

  protected readonly paso = signal<Paso>('codigo');
  protected readonly texto = signal('');
  protected readonly info = signal<EquipoPublicoDto | null>(null);
  protected readonly errores = signal<string[]>([]);
  protected readonly reintento = signal<string | null>(null);
  protected readonly aviso = signal<'sesion.non_valida' | 'sesion.rematada' | null>(null);
  protected readonly enviando = signal(false);
  /** Entrada pendiente de confirmar porque el dispositivo ya tiene una sesión (RF28). */
  protected readonly confirmacion = signal<(() => void) | null>(null);
  /** Participante que no debe salir en "Xa estou no equipo" ("Entrar como outra persoa"). */
  private readonly excluirId = signal<number | null>(null);
  /** Datos del paso 2 de RF38: solo en memoria. */
  private readonly pinNovoDatos = signal<{ participanteId: number; pinActual: string } | null>(null);
  /** Código ya normalizado de la última consulta correcta. */
  private codigoActual = '';

  /** Competición individual; antes de consultar el código es false y los textos son neutros (RF23). */
  protected readonly individual = computed(() => this.info()?.personasPorEquipo === 1);

  protected readonly opciones = computed(() => {
    const i = this.info();
    return i ? opcionesEquipo(i, this.sesion.sesion()) : [];
  });

  /**
   * PA1: en FINALIZADA, si no hay a quién elegir ("Xa estou" / "Entrar como outra persoa"), no queda ninguna
   * entrada posible y se explica con el texto gris de "competición rematada".
   */
  protected readonly sinEntradaPosible = computed(
    () =>
      this.info()?.estadoCompeticion === 'FINALIZADA' &&
      !this.opciones().includes('xaEstou') &&
      !this.opciones().includes('outraPersoa'),
  );

  protected readonly candidatos = computed(() =>
    (this.info()?.integrantes ?? []).filter((i) => i.id !== this.excluirId()),
  );

  /** "Lucía xa entrou · queda 1 praza" (RF14). */
  protected readonly resumen = computed(() => {
    const i = this.info();
    if (!i) {
      return '';
    }
    const t = (clave: string, params?: Record<string, string | number>) => this.traduccion.t(clave, params);
    const nomes = i.integrantes.map((n) => n.nombre).join(', ');
    const dentro =
      i.integrantes.length === 0
        ? t('entrada.ninguen')
        : t(i.integrantes.length === 1 ? 'entrada.xa_entrou' : 'entrada.xa_entraron', { nomes });
    if (i.estadoCompeticion === 'FINALIZADA') {
      // Sin plazas: nadie nuevo puede entrar (RF18).
      return dentro;
    }
    const prazas =
      i.plazasLibres <= 0
        ? t('entrada.completo')
        : i.plazasLibres === 1
          ? t('entrada.praza.unha')
          : t('entrada.praza.varias', { n: i.plazasLibres });
    return `${dentro} · ${prazas}`;
  });

  protected readonly mensajeConfirmacion = computed(() =>
    this.traduccion.t('entrada.confirmar_cambio', { nome: this.sesion.sesion()?.nombre ?? '' }),
  );

  ngOnInit(): void {
    // 1. Con sesión guardada, se refrescan los nombres (RF42). Si ya no vale, el interceptor la
    //    borra y aquí solo se avisa; se sigue sin sesión.
    if (this.sesion.tieneSesion()) {
      this.entrada.yo().subscribe({
        next: (b) => this.sesion.actualizarDatos(b),
        error: (err) => {
          const codigos = extraerCodigos(err);
          if (codigos.includes('SESION_FINALIZADA')) {
            this.aviso.set('sesion.rematada');
          } else if (codigos.includes('SESION_NO_VALIDA')) {
            this.aviso.set('sesion.non_valida');
          }
        },
      });
    }
    // 2. Enlace /c/:codigo: se rellena y se consulta como si lo hubiera escrito (RF9).
    const delEnlace = this.codigo();
    if (delEnlace) {
      this.texto.set(delEnlace);
      this.consultar();
    }
  }

  protected valor(evento: Event): string {
    return (evento.target as HTMLInputElement).value;
  }

  protected alEnviarCodigo(evento: Event): void {
    evento.preventDefault();
    this.consultar();
  }

  protected consultar(): void {
    const codigo = normalizarCodigo(this.texto());
    if (!codigo || this.enviando()) {
      return;
    }
    this.limpiarErrores();
    this.enviando.set(true);
    this.entrada.consultar({ codigo }).subscribe({
      next: (info) => {
        this.codigoActual = codigo;
        this.info.set(info);
        this.paso.set('equipo');
        this.enviando.set(false);
      },
      error: (err) => this.mostrarError(err),
    });
  }

  protected textoOpcion(opcion: OpcionEquipo): string {
    const nome = this.sesion.sesion()?.nombre ?? '';
    switch (opcion) {
      case 'continuar':
        return this.traduccion.t('entrada.continuar_como', { nome });
      case 'outraPersoa':
        return this.traduccion.t('entrada.outra_persoa');
      case 'unirse':
        return this.traduccion.t(this.individual() ? 'entrada.individual.entrar' : 'entrada.unirme');
      case 'xaEstou':
        return this.traduccion.t(this.individual() ? 'entrada.individual.xa_entrei' : 'entrada.xa_estou');
    }
  }

  /** "Neste móbil estás como Lucía" (o "… como Lucía (Rocainómanas)" si es de otro equipo). */
  protected textoEstasComo(s: SesionParticipante, info: EquipoPublicoDto): string {
    return this.individual() || s.equipoId === info.equipoId
      ? this.traduccion.t('entrada.estas_como', { nome: s.nombre })
      : this.traduccion.t('entrada.estas_como_outro', { nome: s.nombre, equipo: s.equipoNombre });
  }

  protected elegir(opcion: OpcionEquipo): void {
    this.limpiarErrores();
    switch (opcion) {
      case 'continuar':
        // Sin ninguna entrada: va directo a su bienvenida (RF28).
        this.irABenvida();
        break;
      case 'outraPersoa':
        this.excluirId.set(this.sesion.sesion()?.participanteId ?? null);
        this.paso.set('xaEstou');
        break;
      case 'unirse':
        this.paso.set('unirse');
        break;
      case 'xaEstou':
        this.excluirId.set(null);
        this.paso.set('xaEstou');
        break;
    }
  }

  protected irABenvida(): void {
    this.router.navigate(['/participante']);
  }

  /** Vuelve a la pantalla del equipo (o a la del código si aún no hay equipo). */
  protected volver(): void {
    this.limpiarErrores();
    this.pinNovoDatos.set(null);
    this.paso.set(this.info() ? 'equipo' : 'codigo');
  }

  protected outroCodigo(): void {
    this.limpiarErrores();
    this.info.set(null);
    this.paso.set('codigo');
  }

  /** Repite la consulta tras PARTICIPANTE_NO_ENCONTRADO (RF36): trae la lista al día. */
  protected recargar(): void {
    this.consultar();
  }

  protected alUnirse(datos: DatosUnirse): void {
    this.conConfirmacion(() =>
      this.enviar(
        this.entrada.unirse({
          codigo: this.codigoActual,
          nombre: this.individual() ? null : datos.nombre,
          tallaCamiseta: datos.tallaCamiseta,
          pin: datos.pin,
        }),
        null,
      ),
    );
  }

  protected alEntrarXaEstou(datos: { participanteId: number; pin: string }): void {
    this.conConfirmacion(() =>
      this.enviar(
        this.entrada.xaEstou({ codigo: this.codigoActual, participanteId: datos.participanteId, pin: datos.pin }),
        { participanteId: datos.participanteId, pin: datos.pin },
      ),
    );
  }

  /** Paso 2 de RF38. Sin segunda confirmación: ya se pidió antes del paso 1. */
  protected alElegirPinNovo(pinNovo: string): void {
    const datos = this.pinNovoDatos();
    if (!datos) {
      return;
    }
    this.enviar(
      this.entrada.pinNovo({
        codigo: this.codigoActual,
        participanteId: datos.participanteId,
        pinActual: datos.pinActual,
        pinNovo,
      }),
      null,
    );
  }

  protected confirmar(): void {
    const accion = this.confirmacion();
    this.confirmacion.set(null);
    accion?.();
  }

  protected cancelarConfirmacion(): void {
    this.confirmacion.set(null);
  }

  /** Si ya hay una sesión en el dispositivo, antes de enviar se avisa de que se cerrará (RF28). */
  private conConfirmacion(accion: () => void): void {
    if (this.sesion.tieneSesion()) {
      this.confirmacion.set(accion);
    } else {
      accion();
    }
  }

  /**
   * Envía una entrada. Con éxito, guarda la sesión nueva (sustituye a la anterior) y va a la
   * bienvenida; con PIN temporal correcto pasa al PIN nuevo; con error no toca la sesión (RF28).
   */
  private enviar(
    peticion: ReturnType<EntradaService['unirse']>,
    paraPinNovo: { participanteId: number; pin: string } | null,
  ): void {
    this.limpiarErrores();
    this.enviando.set(true);
    peticion.subscribe({
      next: (r: EntradaDto) => {
        this.enviando.set(false);
        if (r.debeElegirPin && paraPinNovo) {
          this.pinNovoDatos.set({ participanteId: paraPinNovo.participanteId, pinActual: paraPinNovo.pin });
          this.paso.set('pinNovo');
          return;
        }
        this.pinNovoDatos.set(null);
        this.sesion.guardar(r);
        this.router.navigate(['/participante']);
      },
      error: (err) => this.mostrarError(err),
    });
  }

  private mostrarError(err: unknown): void {
    this.errores.set(extraerCodigos(err));
    this.reintento.set(extraerReintento(err));
    this.enviando.set(false);
  }

  private limpiarErrores(): void {
    this.errores.set([]);
    this.reintento.set(null);
  }
}
