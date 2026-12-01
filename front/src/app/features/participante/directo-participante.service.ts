import { HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable, InjectionToken, signal } from '@angular/core';
import { extraerCodigos } from '../../core/api/errores';
import { FETCH } from '../../core/directo/fetch.token';
import { parsearSse } from '../../core/directo/sse.util';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';

/** Qué ha cambiado (los tres primeros vienen del servidor) o "sondeo" (turno de la consulta de reserva). */
export type TipoAviso = 'equipo' | 'competicion' | 'visibilidad' | 'sondeo';

/** Una petición de relectura: `n` sube cada vez y `tipos` dice por qué. */
export interface Relectura {
  n: number;
  tipos: ReadonlySet<TipoAviso>;
}

/** Número entre 0 y 1; inyectable para que los tests controlen el retardo (RF33, D67). */
export const ALEATORIO = new InjectionToken<() => number>('ALEATORIO', {
  providedIn: 'root',
  factory: () => Math.random,
});

/** Retardo máximo antes de releer, para que los móviles no pidan todos a la vez (RF33). */
const RETARDO_MAXIMO_MS = 500;
/** Consulta periódica de reserva y último escalón de los reintentos. */
const SONDEO_MS = 10_000;
/** Esperas antes de reintentar abrir el canal; después, siempre `SONDEO_MS`. */
const REINTENTOS_MS = [2_000, 5_000, SONDEO_MS];
const TIPOS_SERVIDOR: readonly string[] = ['equipo', 'competicion', 'visibilidad'];

/**
 * Canal en directo del participante (spec 010, plan P14, 3.4). Una instancia por `AreaCompeticionComponent`.
 * Mismo esqueleto que `DirectoResultadosService` (spec 009): `fetch` con la cabecera `Authorization`
 * (`EventSource` no la admite y el back no acepta el token en la dirección), consulta de reserva cada 10 s
 * y reintentos a los 2, 5 y 10 s. Diferencias:
 *  - los avisos traen tipos (`equipo`, `competicion`, `visibilidad`) y se juntan con un retardo aleatorio
 *    de 0 a 500 ms (RF33, D67);
 *  - la respuesta del servidor dice por qué se cierra el canal (sesión sustituida, resultados cerrados,
 *    clasificación publicada) y se avisa al área con `cierre`;
 *  - al abrirse o reabrirse el canal (`listo`) se relee una vez todo (`sondeo`), con el mismo retardo
 *    aleatorio, para no perder lo que cambió mientras no estaba conectado (D71).
 * Las pantallas reaccionan a `releer` y avisan del resultado de su lectura con `lecturaOk` / `lecturaFallida`.
 */
@Injectable()
export class DirectoParticipanteService {
  private readonly sesion = inject(SesionParticipanteService);
  private readonly fetchFn = inject(FETCH);
  private readonly aleatorio = inject(ALEATORIO);

  /** Sube cuando hay que volver a leer; `tipos` dice qué cambió (o "sondeo"). */
  readonly releer = signal<Relectura>({ n: 0, tipos: new Set() });
  /** D20: true solo si el canal está caído y la última lectura falló por falta de red. */
  readonly sinConexion = signal(false);
  /** Sube cuando el canal se cierra por un motivo que el área debe comprobar releyendo /yo (409, 401, estado). */
  readonly cierre = signal(0);

  private activo = false;
  private abort: AbortController | null = null;
  private canalAbierto = false;
  private ultimaLecturaSinRed = false;
  private intentos = 0;
  private pendientes = new Set<TipoAviso>();
  private temporizadorAviso: ReturnType<typeof setTimeout> | null = null;
  private temporizadorReintento: ReturnType<typeof setTimeout> | null = null;
  private consulta: ReturnType<typeof setInterval> | null = null;

  /** Abre el canal. Idempotente: si ya está iniciado no hace nada. */
  iniciar(): void {
    if (this.activo) {
      return;
    }
    this.detener();
    this.activo = true;
    this.intentos = 0;
    void this.abrir();
  }

  /** Aborta el `fetch` y apaga temporizadores y consulta. */
  detener(): void {
    this.abort?.abort();
    this.abort = null;
    this.activo = false;
    this.canalAbierto = false;
    this.ultimaLecturaSinRed = false;
    this.pendientes.clear();
    this.sinConexion.set(false);
    if (this.temporizadorAviso !== null) {
      clearTimeout(this.temporizadorAviso);
      this.temporizadorAviso = null;
    }
    this.pararReintento();
    this.pararConsulta();
  }

  /** La pantalla informa de que su última lectura salió bien. */
  lecturaOk(): void {
    this.ultimaLecturaSinRed = false;
    this.actualizarSinConexion();
  }

  /** La pantalla informa de que su última lectura falló; `sinRed` = el servidor no respondió. */
  lecturaFallida(sinRed: boolean): void {
    this.ultimaLecturaSinRed = sinRed;
    this.actualizarSinConexion();
  }

  private actualizarSinConexion(): void {
    this.sinConexion.set(this.activo && !this.canalAbierto && this.ultimaLecturaSinRed);
  }

  private pararReintento(): void {
    if (this.temporizadorReintento !== null) {
      clearTimeout(this.temporizadorReintento);
      this.temporizadorReintento = null;
    }
  }

  private pararConsulta(): void {
    if (this.consulta !== null) {
      clearInterval(this.consulta);
      this.consulta = null;
    }
  }

  private pedirSondeo(): void {
    this.releer.update((r) => ({ n: r.n + 1, tipos: new Set<TipoAviso>(['sondeo']) }));
  }

  private async abrir(): Promise<void> {
    const abort = new AbortController();
    this.abort = abort;
    try {
      const respuesta = await this.fetchFn('/api/participante/directo', {
        headers: {
          Authorization: `Bearer ${this.sesion.sesion()?.token ?? ''}`,
          Accept: 'text/event-stream, application/json',
        },
        signal: abort.signal,
      });
      if (abort.signal.aborted) {
        return;
      }
      if (!respuesta.ok || !respuesta.body) {
        await this.respuestaNoValida(respuesta, abort);
      } else {
        await this.leerFlujo(respuesta.body.getReader(), abort);
      }
    } catch {
      // Red caída o flujo cortado: se pasa al modo sondeo, salvo que lo hayamos abortado nosotros.
    }
    if (!abort.signal.aborted) {
      this.canalCaido();
    }
  }

  /** Respuesta que no es 200 (paso 2 del plan): el motivo sale del código y del cuerpo. */
  private async respuestaNoValida(respuesta: Response, abort: AbortController): Promise<void> {
    let cuerpo: unknown = null;
    try {
      cuerpo = await respuesta.json();
    } catch {
      // cuerpo vacío o que no es JSON: se queda sin códigos
    }
    if (abort.signal.aborted) {
      return;
    }
    const codigos = extraerCodigos(new HttpErrorResponse({ status: respuesta.status, error: cuerpo }));
    if (respuesta.status === 401) {
      // La sesión NO se borra aquí: el área relee /yo con el mismo token y el interceptor la borra según el
      // código (SESION_FINALIZADA o SESION_NO_VALIDA), de modo que cada uno lleva a su pantalla.
      this.detener();
      this.cierre.update((n) => n + 1);
    } else if (respuesta.status === 409 && codigos.includes('RESULTADOS_CERRADOS')) {
      // Sin reintentos (D66): el área relee /yo para saber qué pasó y la pantalla decide.
      this.detener();
      this.cierre.update((n) => n + 1);
      this.pedirSondeo();
    } else if (respuesta.status < 500) {
      this.detener();
    }
    // 5xx (servidor o proxy caído): se deja seguir y `abrir()` lo trata como canal caído.
  }

  private async leerFlujo(lector: ReadableStreamDefaultReader<Uint8Array>, abort: AbortController): Promise<void> {
    const decodificador = new TextDecoder();
    let resto = '';
    for (;;) {
      const { done, value } = await lector.read();
      if (done || abort.signal.aborted) {
        return;
      }
      const r = parsearSse(resto + decodificador.decode(value, { stream: true }));
      resto = r.resto;
      for (const e of r.eventos) {
        this.alEvento(e.evento, e.datos);
      }
    }
  }

  private alEvento(evento: string, datos: string): void {
    switch (evento) {
      case 'listo':
        this.canalAbierto = true;
        this.intentos = 0;
        this.pararConsulta();
        this.pararReintento();
        this.actualizarSinConexion();
        // D71: lo que cambió mientras el canal no estaba conectado no llega como aviso; se relee todo
        // una vez, con el retardo de RF33 (y junto con los avisos que lleguen durante la espera).
        this.pendientes.add('sondeo');
        this.programarRelectura();
        break;
      case 'cambio':
        this.alCambio(datos);
        break;
      case 'estado':
        if (this.leerJson(datos)?.['estado'] === 'FINALIZADA') {
          // El área relee /yo y las pantallas releen lo suyo (con "sondeo"): así "Clasificación" pasa de
          // "en directo" a "final" u oculta sin salir de ella (RF16). Si sigue oculta, el área reabre el canal.
          this.detener();
          this.cierre.update((n) => n + 1);
          this.pedirSondeo();
        }
        break;
    }
  }

  /** Junta los tipos y, si no hay una espera en marcha, programa la relectura con retardo aleatorio (RF33). */
  private alCambio(datos: string): void {
    const tipos = this.leerJson(datos)?.['tipos'];
    if (!Array.isArray(tipos)) {
      return;
    }
    for (const t of tipos) {
      if (typeof t === 'string' && TIPOS_SERVIDOR.includes(t)) {
        this.pendientes.add(t as TipoAviso);
      }
    }
    this.programarRelectura();
  }

  /** Si hay tipos pendientes y no hay una espera en marcha, programa la relectura con retardo aleatorio (RF33). */
  private programarRelectura(): void {
    if (this.pendientes.size === 0 || this.temporizadorAviso !== null) {
      return;
    }
    this.temporizadorAviso = setTimeout(
      () => {
        this.temporizadorAviso = null;
        const juntados = new Set(this.pendientes);
        this.pendientes.clear();
        this.releer.update((r) => ({ n: r.n + 1, tipos: juntados }));
      },
      Math.floor(this.aleatorio() * RETARDO_MAXIMO_MS),
    );
  }

  private leerJson(datos: string): Record<string, unknown> | null {
    try {
      const valor = JSON.parse(datos) as unknown;
      return valor !== null && typeof valor === 'object' ? (valor as Record<string, unknown>) : null;
    } catch {
      return null;
    }
  }

  /** El flujo terminó o falló: modo sondeo (lectura inmediata y cada 10 s) y reintento del canal. */
  private canalCaido(): void {
    if (!this.activo) {
      return;
    }
    this.canalAbierto = false;
    this.actualizarSinConexion();
    if (this.consulta === null) {
      this.pedirSondeo();
      this.consulta = setInterval(() => this.pedirSondeo(), SONDEO_MS);
    }
    const espera = REINTENTOS_MS[Math.min(this.intentos, REINTENTOS_MS.length - 1)];
    this.intentos++;
    this.temporizadorReintento = setTimeout(() => {
      this.temporizadorReintento = null;
      void this.abrir();
    }, espera);
  }
}
