import { HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { extraerCodigos } from '../../../core/api/errores';
import { AuthService } from '../../../core/auth/auth.service';
import { FETCH } from '../../../core/directo/fetch.token';
import { parsearSse } from '../../../core/directo/sse.util';

/** Espera para agrupar varios avisos seguidos en una sola lectura (D26). */
const AGRUPACION_MS = 300;
/** Consulta periódica de reserva y último escalón de los reintentos (D27). */
const SONDEO_MS = 10_000;
/** Esperas antes de reintentar abrir el canal; después, siempre `SONDEO_MS`. */
const REINTENTOS_MS = [2_000, 5_000, SONDEO_MS];

/**
 * Canal en directo de la clasificación (spec 009, RF16 a RF19). Una instancia por `ResultadosComponent`:
 * nace y muere con la pestaña "Resultados".
 *
 * Usa `fetch` y no `EventSource` porque `EventSource` no permite la cabecera `Authorization` y el back
 * no acepta el token en la dirección (D26). Por eso tampoco pasa por el interceptor de `HttpClient`:
 * pone él la cabecera y trata él el 401.
 *
 * Al abrirse o reabrirse el canal (`listo`) se vuelve a leer una vez, para no perder lo que cambió
 * mientras no estaba conectado. Si el canal está abierto, cada aviso `cambio` sube `releer` (agrupado). Si no, entra el modo sondeo:
 * una lectura enseguida y otra cada 10 s mientras se reintenta abrir el canal. El contenedor reacciona
 * a `releer` y avisa del resultado con `lecturaOk` / `lecturaFallida`.
 */
@Injectable()
export class DirectoResultadosService {
  private readonly auth = inject(AuthService);
  private readonly fetchFn = inject(FETCH);

  /** Sube cada vez que hay que volver a leer (aviso agrupado o turno de la consulta periódica). */
  readonly releer = signal(0);
  /** D25: true solo si el canal está caído y la última lectura falló por falta de red. */
  readonly sinConexion = signal(false);
  /** Avisos de cierre que el contenedor convierte en navegación. */
  readonly finalizada = signal(false);
  readonly noEncontrada = signal(false);

  private competicionId: number | null = null;
  private abort: AbortController | null = null;
  private canalAbierto = false;
  private ultimaLecturaSinRed = false;
  private intentos = 0;
  private temporizadorAgrupacion: ReturnType<typeof setTimeout> | null = null;
  private temporizadorReintento: ReturnType<typeof setTimeout> | null = null;
  private consulta: ReturnType<typeof setInterval> | null = null;

  /** Abre el canal. Idempotente: si ya está iniciado para esa competición no hace nada. */
  iniciar(competicionId: number): void {
    if (this.competicionId === competicionId && this.abort !== null) {
      return;
    }
    this.detener();
    this.competicionId = competicionId;
    this.finalizada.set(false);
    this.noEncontrada.set(false);
    this.intentos = 0;
    void this.abrir();
  }

  /** Aborta el `fetch` y apaga temporizadores y consulta. */
  detener(): void {
    this.abort?.abort();
    this.abort = null;
    this.competicionId = null;
    this.canalAbierto = false;
    this.ultimaLecturaSinRed = false;
    this.sinConexion.set(false);
    this.limpiarTemporizadores();
    this.pararConsulta();
  }

  /** El contenedor informa de que la última lectura salió bien. */
  lecturaOk(): void {
    this.ultimaLecturaSinRed = false;
    this.actualizarSinConexion();
  }

  /** El contenedor informa de que la última lectura falló; `sinRed` = el servidor no respondió. */
  lecturaFallida(sinRed: boolean): void {
    this.ultimaLecturaSinRed = sinRed;
    this.actualizarSinConexion();
  }

  private actualizarSinConexion(): void {
    this.sinConexion.set(this.competicionId !== null && !this.canalAbierto && this.ultimaLecturaSinRed);
  }

  private limpiarTemporizadores(): void {
    if (this.temporizadorAgrupacion !== null) {
      clearTimeout(this.temporizadorAgrupacion);
      this.temporizadorAgrupacion = null;
    }
    this.pararReintento();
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

  private async abrir(): Promise<void> {
    const id = this.competicionId;
    if (id === null) {
      return;
    }
    const abort = new AbortController();
    this.abort = abort;
    try {
      const respuesta = await this.fetchFn(`/api/competiciones/${id}/resultados/directo`, {
        headers: { Authorization: `Bearer ${this.auth.token()}`, Accept: 'text/event-stream, application/json' },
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

  /**
   * Respuesta que no es 200 (paso 2 del plan): el motivo sale de los códigos del cuerpo. Si el caso
   * cierra el canal para siempre, `detener()` aborta y `abrir()` no entra en el modo sondeo.
   */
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
      this.detener();
      this.auth.logout();
    } else if (respuesta.status === 409 && codigos.includes('RESULTADOS_CERRADOS')) {
      this.detener();
      this.finalizada.set(true);
    } else if (respuesta.status === 404) {
      this.detener();
      this.noEncontrada.set(true);
    } else if (respuesta.status < 500) {
      // 403 u otro: fin, sin reintentos.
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
        // Canal abierto: ya no hace falta la consulta periódica y el reintento vuelve a empezar.
        this.canalAbierto = true;
        this.intentos = 0;
        this.pararConsulta();
        this.pararReintento();
        this.actualizarSinConexion();
        // Una lectura al abrirse o reabrirse: lo que cambió mientras no estaba conectado no llega
        // como "cambio" (por ejemplo, un registro durante los 2 s antes de reconectar).
        this.releer.update((n) => n + 1);
        break;
      case 'cambio':
        if (this.temporizadorAgrupacion === null) {
          this.temporizadorAgrupacion = setTimeout(() => {
            this.temporizadorAgrupacion = null;
            this.releer.update((n) => n + 1);
          }, AGRUPACION_MS);
        }
        break;
      case 'estado':
        if (this.estadoDe(datos) === 'FINALIZADA') {
          this.detener();
          this.finalizada.set(true);
        }
        break;
    }
  }

  /** Lee el estado del evento "estado" (`{"estado":"FINALIZADA"}`); null si los datos no son un JSON válido. */
  private estadoDe(datos: string): string | null {
    try {
      const valor = JSON.parse(datos) as { estado?: unknown } | null;
      return typeof valor?.estado === 'string' ? valor.estado : null;
    } catch {
      return null;
    }
  }

  /** El flujo terminó o falló: modo sondeo (lectura inmediata y cada 10 s) y reintento del canal. */
  private canalCaido(): void {
    if (this.competicionId === null) {
      return;
    }
    this.canalAbierto = false;
    this.actualizarSinConexion();
    if (this.consulta === null) {
      this.releer.update((n) => n + 1);
      this.consulta = setInterval(() => this.releer.update((n) => n + 1), SONDEO_MS);
    }
    const espera = REINTENTOS_MS[Math.min(this.intentos, REINTENTOS_MS.length - 1)];
    this.intentos++;
    this.temporizadorReintento = setTimeout(() => {
      this.temporizadorReintento = null;
      void this.abrir();
    }, espera);
  }
}
