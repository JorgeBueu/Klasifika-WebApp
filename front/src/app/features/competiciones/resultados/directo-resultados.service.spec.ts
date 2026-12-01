import { TestBed } from '@angular/core/testing';
import { AuthService } from '../../../core/auth/auth.service';
import { FETCH } from '../../../core/directo/fetch.token';
import { DirectoResultadosService } from './directo-resultados.service';

/** Canal falso: el test decide cuándo llegan trozos, cuándo termina el flujo y cuándo falla. */
class CanalFalso {
  private pendiente: { resolver: (r: ReadableStreamReadResult<Uint8Array>) => void; rechazar: (e: unknown) => void } | null =
    null;
  private cola: ReadableStreamReadResult<Uint8Array>[] = [];
  readonly lector = {
    read: () =>
      new Promise<ReadableStreamReadResult<Uint8Array>>((resolver, rechazar) => {
        const siguiente = this.cola.shift();
        if (siguiente) {
          resolver(siguiente);
        } else {
          this.pendiente = { resolver, rechazar };
        }
      }),
  };

  enviar(texto: string): void {
    this.entregar({ done: false, value: new TextEncoder().encode(texto) });
  }
  terminar(): void {
    this.entregar({ done: true, value: undefined });
  }
  fallar(): void {
    this.pendiente?.rechazar(new TypeError('red'));
    this.pendiente = null;
  }
  private entregar(r: ReadableStreamReadResult<Uint8Array>): void {
    if (this.pendiente) {
      this.pendiente.resolver(r);
      this.pendiente = null;
    } else {
      this.cola.push(r);
    }
  }
}

describe('DirectoResultadosService (spec 009, T-11: RF16 a RF19)', () => {
  let servicio: DirectoResultadosService;
  let llamadas: { url: string; init: RequestInit }[];
  let canales: CanalFalso[];
  let respuestas: (() => Promise<unknown>)[];
  let logout: ReturnType<typeof vi.fn>;

  const ok = () => {
    const canal = new CanalFalso();
    canales.push(canal);
    return () => Promise.resolve({ ok: true, status: 200, body: { getReader: () => canal.lector } });
  };
  const error = (status: number, codigos: string[]) => () =>
    Promise.resolve({ ok: false, status, body: null, json: () => Promise.resolve({ codigos }) });
  const sinRed = () => () => Promise.reject(new TypeError('Failed to fetch'));
  const avanzar = (ms: number) => vi.advanceTimersByTimeAsync(ms);
  const evento = (nombre: string, datos = '') => `event: ${nombre}\ndata: ${datos}\n\n`;

  beforeEach(() => {
    vi.useFakeTimers();
    llamadas = [];
    canales = [];
    respuestas = [];
    logout = vi.fn();
    const falso = (url: string, init: RequestInit) => {
      llamadas.push({ url, init });
      return (respuestas.shift() ?? ok())();
    };
    TestBed.configureTestingModule({
      providers: [
        DirectoResultadosService,
        { provide: FETCH, useValue: falso },
        { provide: AuthService, useValue: { token: () => 'tok-123', logout } },
      ],
    });
    servicio = TestBed.inject(DirectoResultadosService);
  });

  afterEach(() => {
    servicio.detener();
    vi.useRealTimers();
  });

  it('la petición lleva Authorization: Bearer y la dirección no lleva el token', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    expect(llamadas.length).toBe(1);
    expect(llamadas[0].url).toBe('/api/competiciones/7/resultados/directo');
    expect(llamadas[0].url).not.toContain('tok-123');
    expect((llamadas[0].init.headers as Record<string, string>)['Authorization']).toBe('Bearer tok-123');
  });

  it('iniciar es idempotente: dos llamadas abren un solo canal', async () => {
    servicio.iniciar(7);
    servicio.iniciar(7);
    await avanzar(0);
    expect(llamadas.length).toBe(1);
  });

  it('con "listo" se lee una vez y no hay consulta periódica', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    expect(servicio.releer()).toBe(0);
    canales[0].enviar(evento('listo', 'ok'));
    await avanzar(0);
    expect(servicio.releer()).toBe(1);
    await avanzar(30_000);
    expect(servicio.releer()).toBe(1);
    expect(servicio.sinConexion()).toBe(false);
  });

  it('dos "cambio" en 100 ms producen un solo releer a los 300 ms', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    canales[0].enviar(evento('listo', 'ok'));
    await avanzar(0);
    canales[0].enviar(evento('cambio', '1'));
    await avanzar(100);
    canales[0].enviar(evento('cambio', '2'));
    await avanzar(150);
    expect(servicio.releer()).toBe(1); // solo la lectura de "listo"
    await avanzar(100);
    expect(servicio.releer()).toBe(2);
    await avanzar(1000);
    expect(servicio.releer()).toBe(2);
  });

  it('"estado" FINALIZADA marca finalizada y cierra el canal', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    canales[0].enviar(evento('listo', 'ok') + evento('estado', '{"estado":"FINALIZADA"}'));
    await avanzar(0);
    expect(servicio.finalizada()).toBe(true);
    expect(servicio.releer()).toBe(1); // solo la lectura de "listo"
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
  });

  it('flujo terminado: releer enseguida, cada 10 s y reintento del canal a los 2 s', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    canales[0].enviar(evento('listo', 'ok'));
    await avanzar(0);
    expect(servicio.releer()).toBe(1); // lectura de "listo"
    canales[0].terminar();
    await avanzar(0);
    expect(servicio.releer()).toBe(2);
    await avanzar(1_999);
    expect(llamadas.length).toBe(1);
    await avanzar(1);
    expect(llamadas.length).toBe(2);
    // la consulta periódica sigue (el canal nuevo aún no ha dicho "listo")
    await avanzar(8_000);
    expect(servicio.releer()).toBe(3);
  });

  it('los reintentos se espacian 2, 5 y 10 s', async () => {
    respuestas = [sinRed(), sinRed(), sinRed(), sinRed()];
    servicio.iniciar(7);
    await avanzar(0);
    expect(llamadas.length).toBe(1);
    await avanzar(2_000);
    expect(llamadas.length).toBe(2);
    await avanzar(5_000);
    expect(llamadas.length).toBe(3);
    await avanzar(10_000);
    expect(llamadas.length).toBe(4);
    await avanzar(10_000);
    expect(llamadas.length).toBe(5);
  });

  it('al volver "listo" se para la consulta periódica', async () => {
    respuestas = [sinRed()];
    servicio.iniciar(7);
    await avanzar(0);
    expect(servicio.releer()).toBe(1);
    await avanzar(2_000); // el reintento abre un canal nuevo
    const antes = servicio.releer();
    canales[0].enviar(evento('listo', 'ok'));
    await avanzar(0);
    expect(servicio.releer()).toBe(antes + 1); // una lectura al volver, sin esperar a un "cambio"
    await avanzar(30_000);
    expect(servicio.releer()).toBe(antes + 1);
  });

  it('al reconectar se lee lo que cambió con el canal caído, aunque no llegue ningún "cambio"', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    canales[0].enviar(evento('listo', 'ok'));
    await avanzar(0);
    canales[0].fallar(); // la Wi-Fi del portátil se cae: lectura inmediata
    await avanzar(0);
    const trasCaida = servicio.releer();
    // Uxía registra la V4 de Marta ahora: el canal no está y no llega ningún aviso
    await avanzar(2_000); // reintento: canal nuevo
    expect(llamadas.length).toBe(2);
    canales[1].enviar(evento('listo', 'ok'));
    await avanzar(0);
    expect(servicio.releer()).toBe(trasCaida + 1);
  });

  it('401 cierra la sesión', async () => {
    respuestas = [error(401, ['TOKEN_INVALIDO'])];
    servicio.iniciar(7);
    await avanzar(0);
    expect(logout).toHaveBeenCalledTimes(1);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
  });

  it('409 RESULTADOS_CERRADOS marca finalizada, sin reintentos', async () => {
    respuestas = [error(409, ['RESULTADOS_CERRADOS'])];
    servicio.iniciar(7);
    await avanzar(0);
    expect(servicio.finalizada()).toBe(true);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
    expect(servicio.releer()).toBe(0);
  });

  it('404 marca noEncontrada, sin reintentos', async () => {
    respuestas = [error(404, ['COMPETICION_NO_ENCONTRADA'])];
    servicio.iniciar(7);
    await avanzar(0);
    expect(servicio.noEncontrada()).toBe(true);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
  });

  it('un 403 termina sin reintentos ni consulta', async () => {
    respuestas = [error(403, ['SIN_PERMISO'])];
    servicio.iniciar(7);
    await avanzar(0);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
    expect(servicio.releer()).toBe(0);
  });

  it('un 500 (servidor o proxy caído) se trata como canal caído: consulta y reintentos', async () => {
    respuestas = [error(500, [])];
    servicio.iniciar(7);
    await avanzar(0);
    expect(servicio.releer()).toBe(1);
    await avanzar(2_000);
    expect(llamadas.length).toBe(2);
  });

  it('sinConexion solo con el canal caído y lecturaFallida(true); lecturaOk lo quita', async () => {
    servicio.iniciar(7);
    await avanzar(0);
    canales[0].enviar(evento('listo', 'ok'));
    await avanzar(0);
    servicio.lecturaFallida(true);
    expect(servicio.sinConexion()).toBe(false); // canal abierto

    canales[0].fallar();
    await avanzar(0);
    expect(servicio.sinConexion()).toBe(true); // canal caído y última lectura sin red
    servicio.lecturaFallida(false);
    expect(servicio.sinConexion()).toBe(false);
    servicio.lecturaFallida(true);
    expect(servicio.sinConexion()).toBe(true);
    servicio.lecturaOk();
    expect(servicio.sinConexion()).toBe(false);
  });

  it('detener aborta la petición y no deja temporizadores', async () => {
    respuestas = [sinRed()];
    servicio.iniciar(7);
    await avanzar(0);
    expect(vi.getTimerCount()).toBeGreaterThan(0);
    const senal = llamadas[0].init.signal!;
    servicio.detener();
    expect(senal.aborted).toBe(true);
    expect(vi.getTimerCount()).toBe(0);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
  });
});
