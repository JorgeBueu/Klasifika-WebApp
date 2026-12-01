import { HttpErrorResponse } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { extraerCodigos } from '../../core/api/errores';
import { FETCH } from '../../core/directo/fetch.token';
import { parsearSse } from '../../core/directo/sse.util';
import { ALEATORIO } from '../participante/directo-participante.service';

/** Por qué el servidor dejó de ofrecer la clasificación (RF16): el seguimiento muestra el texto de D31. */
export type FinPublico = 'no_encontrada' | 'caducada';

/** Retardo máximo antes de releer, para que los móviles no pidan todos a la vez (RF33 de la 010). */
const RETARDO_MAXIMO_MS = 500;
/** Consulta periódica de reserva y último escalón de los reintentos. */
const SONDEO_MS = 10_000;
/** Esperas antes de reintentar abrir el canal; después, siempre `SONDEO_MS`. */
const REINTENTOS_MS = [2_000, 5_000, SONDEO_MS];
/** Con el canal lleno (DIRECTO_COMPLETO) se vuelve a intentar cada minuto (D67). */
const REINTENTO_COMPLETO_MS = 60_000;
/** Sin recibir nada (ni aviso ni latido de 25 s) durante este tiempo, el canal se da por caído (D50). */
const VIGILANTE_MS = 60_000;

/**
 * Canal en directo público (spec 011, plan P14, 3.3). Un ejemplar por página pública (móvil o pantalla).
 * Mismo esqueleto que `DirectoParticipanteService` (010): `fetch` + `parsearSse`, consulta de reserva cada 10 s,
 * reintentos a los 2, 5 y 10 s y retardo aleatorio de 0 a 500 ms antes de releer. Diferencias:
 *  - **sin `Authorization`**: lo público no usa ninguna sesión y el servidor ignoraría la cabecera (D54, RF32);
 *  - **vigilante de 60 s**: cualquier trozo recibido, también el latido, lo reinicia; si salta, se aborta el
 *    `fetch` y se trata como canal caído (D50);
 *  - **503 DIRECTO_COMPLETO**: consulta cada 10 s y reintento del canal cada 60 s, sin contar como "sin red" (D67);
 *  - **409 RESULTADOS_CERRADOS**: una relectura y sin reintento (D46);
 *  - **404 / 410**: `cierre` dice cuál, y el seguimiento lo para todo (RF16).
 * El seguimiento reacciona a `releer` y avisa del resultado de sus lecturas con `lecturaOk` / `lecturaFallida`.
 */
@Injectable()
export class DirectoPublicoService {
  private readonly fetchFn = inject(FETCH);
  private readonly aleatorio = inject(ALEATORIO);

  /** Sube cada vez que hay que volver a leer. */
  readonly releer = signal(0);
  /** Distinto de null cuando el servidor dice que la dirección no existe o caducó (RF16). */
  readonly cierre = signal<FinPublico | null>(null);
  /** true mientras el canal está abierto (desde `listo`). */
  readonly abierto = signal(false);
  /** Sube con cada trozo recibido (aviso o latido): el seguimiento lo usa para la "hora con conexión" (D41). */
  readonly recibido = signal(0);

  private readonly iniciado = signal(false);
  private readonly ultimaLecturaSinRed = signal(false);
  /** D50: true solo si el canal no está abierto y la última lectura falló por falta de red. */
  readonly sinConexion = computed(() => this.iniciado() && !this.abierto() && this.ultimaLecturaSinRed());

  private codigo = '';
  private abort: AbortController | null = null;
  private intentos = 0;
  private temporizadorAviso: ReturnType<typeof setTimeout> | null = null;
  private temporizadorReintento: ReturnType<typeof setTimeout> | null = null;
  private consulta: ReturnType<typeof setInterval> | null = null;
  private vigilante: ReturnType<typeof setTimeout> | null = null;

  /** Abre el canal. Idempotente: si ya está iniciado no hace nada. */
  iniciar(codigo: string): void {
    if (this.iniciado()) {
      return;
    }
    this.detener();
    this.codigo = codigo;
    this.iniciado.set(true);
    this.intentos = 0;
    void this.abrir();
  }

  /** Aborta el `fetch` y apaga temporizadores y consulta. Se puede volver a `iniciar` después. */
  detener(): void {
    this.abort?.abort();
    this.abort = null;
    this.iniciado.set(false);
    this.abierto.set(false);
    this.ultimaLecturaSinRed.set(false);
    if (this.temporizadorAviso !== null) {
      clearTimeout(this.temporizadorAviso);
      this.temporizadorAviso = null;
    }
    this.pararReintento();
    this.pararConsulta();
    this.pararVigilante();
  }

  /** El seguimiento informa de que su última lectura salió bien. */
  lecturaOk(): void {
    this.ultimaLecturaSinRed.set(false);
  }

  /** El seguimiento informa de que su última lectura falló; `sinRed` = el servidor no respondió. */
  lecturaFallida(sinRed: boolean): void {
    this.ultimaLecturaSinRed.set(sinRed);
  }

  private pedirReleer(): void {
    this.releer.update((n) => n + 1);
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

  private pararVigilante(): void {
    if (this.vigilante !== null) {
      clearTimeout(this.vigilante);
      this.vigilante = null;
    }
  }

  /** (Re)arma el vigilante: si pasan 60 s sin ningún trozo, se aborta este `fetch` y el canal se da por caído. */
  private vigilar(abort: AbortController): void {
    this.pararVigilante();
    this.vigilante = setTimeout(() => {
      this.vigilante = null;
      if (this.abort !== abort || abort.signal.aborted) {
        return;
      }
      abort.abort();
      this.canalCaido();
    }, VIGILANTE_MS);
  }

  private async abrir(): Promise<void> {
    const abort = new AbortController();
    this.abort = abort;
    let tratada = false;
    try {
      const respuesta = await this.fetchFn(`/api/publica/${encodeURIComponent(this.codigo)}/directo`, {
        // Sin Authorization a propósito (D54): el servidor ignora esa cabecera en las rutas públicas.
        headers: { Accept: 'text/event-stream, application/json' },
        signal: abort.signal,
      });
      if (abort.signal.aborted) {
        return;
      }
      if (!respuesta.ok || !respuesta.body) {
        tratada = await this.respuestaNoValida(respuesta, abort);
      } else {
        this.vigilar(abort);
        await this.leerFlujo(respuesta.body.getReader(), abort);
      }
    } catch {
      // Red caída o flujo cortado: se pasa al modo sondeo, salvo que lo hayamos abortado nosotros.
    }
    if (!abort.signal.aborted && !tratada) {
      this.canalCaido();
    }
  }

  /**
   * Respuesta que no es 200. Devuelve true si ya se ha decidido qué hacer (no hay que tratarlo como canal caído).
   * Un 5xx (servidor o proxy caído) devuelve false: `abrir()` lo trata como canal caído.
   */
  private async respuestaNoValida(respuesta: Response, abort: AbortController): Promise<boolean> {
    let cuerpo: unknown = null;
    try {
      cuerpo = await respuesta.json();
    } catch {
      // cuerpo vacío o que no es JSON: se queda sin códigos
    }
    if (abort.signal.aborted) {
      return true;
    }
    const codigos = extraerCodigos(new HttpErrorResponse({ status: respuesta.status, error: cuerpo }));
    if (respuesta.status === 404) {
      this.detener();
      this.cierre.set('no_encontrada');
    } else if (respuesta.status === 410) {
      this.detener();
      this.cierre.set('caducada');
    } else if (respuesta.status === 409 && codigos.includes('RESULTADOS_CERRADOS')) {
      // Sin reintentos (D46): una relectura para saber qué pasó (se publicó mientras estaba desconectado).
      this.detener();
      this.pedirReleer();
    } else if (respuesta.status === 503 && codigos.includes('DIRECTO_COMPLETO')) {
      this.canalCompleto();
    } else if (respuesta.status < 500) {
      this.detener();
    } else {
      return false;
    }
    return true;
  }

  /** 503 DIRECTO_COMPLETO (D67): consulta cada 10 s y reintento del canal cada 60 s, sin "sin conexión". */
  private canalCompleto(): void {
    this.abierto.set(false);
    this.pararVigilante();
    if (this.consulta === null) {
      this.consulta = setInterval(() => this.pedirReleer(), SONDEO_MS);
    }
    this.programarReintento(REINTENTO_COMPLETO_MS);
  }

  private programarReintento(espera: number): void {
    this.pararReintento();
    this.temporizadorReintento = setTimeout(() => {
      this.temporizadorReintento = null;
      void this.abrir();
    }, espera);
  }

  private async leerFlujo(lector: ReadableStreamDefaultReader<Uint8Array>, abort: AbortController): Promise<void> {
    const decodificador = new TextDecoder();
    let resto = '';
    for (;;) {
      const { done, value } = await lector.read();
      if (done || abort.signal.aborted) {
        return;
      }
      // Cualquier trozo (también el latido, que no es un evento) demuestra que el canal sigue vivo.
      this.recibido.update((n) => n + 1);
      this.vigilar(abort);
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
        this.abierto.set(true);
        this.intentos = 0;
        this.pararConsulta();
        this.pararReintento();
        // D71 de la 010: lo que cambió mientras el canal no estaba conectado no llega como aviso;
        // se relee una vez, con el retardo aleatorio.
        this.programarRelectura();
        break;
      case 'cambio':
        this.programarRelectura();
        break;
      case 'estado':
        if (this.leerJson(datos)?.['estado'] === 'FINALIZADA') {
          // El servidor cierra el canal justo después: se para sin reintentos y se relee ya. El seguimiento
          // verá FINALIZADA y decidirá (si sigue oculta, vuelve a abrir el canal solo para la publicación).
          this.detener();
          this.pedirReleer();
        }
        break;
    }
  }

  /** Si no hay una espera en marcha, programa la relectura con retardo aleatorio (RF33 de la 010). */
  private programarRelectura(): void {
    if (this.temporizadorAviso !== null) {
      return;
    }
    this.temporizadorAviso = setTimeout(
      () => {
        this.temporizadorAviso = null;
        this.pedirReleer();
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
    if (!this.iniciado()) {
      return;
    }
    this.abierto.set(false);
    this.pararVigilante();
    if (this.consulta === null) {
      this.pedirReleer();
      this.consulta = setInterval(() => this.pedirReleer(), SONDEO_MS);
    }
    const espera = REINTENTOS_MS[Math.min(this.intentos, REINTENTOS_MS.length - 1)];
    this.intentos++;
    this.programarReintento(espera);
  }
}
