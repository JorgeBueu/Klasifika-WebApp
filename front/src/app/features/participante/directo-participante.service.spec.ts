import { TestBed } from '@angular/core/testing';
import { FETCH } from '../../core/directo/fetch.token';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { bienvenidaPrueba } from '../../testing/datos-prueba';
import { ALEATORIO, DirectoParticipanteService } from './directo-participante.service';

/** Canal falso: el test decide cuándo llegan trozos y cuándo termina el flujo. */
class CanalFalso {
  private pendiente: { resolver: (r: ReadableStreamReadResult<Uint8Array>) => void } | null = null;
  private cola: ReadableStreamReadResult<Uint8Array>[] = [];
  readonly lector = {
    read: () =>
      new Promise<ReadableStreamReadResult<Uint8Array>>((resolver) => {
        const siguiente = this.cola.shift();
        if (siguiente) {
          resolver(siguiente);
        } else {
          this.pendiente = { resolver };
        }
      }),
  };

  enviar(texto: string): void {
    this.entregar({ done: false, value: new TextEncoder().encode(texto) });
  }
  terminar(): void {
    this.entregar({ done: true, value: undefined });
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

describe('DirectoParticipanteService (spec 010, T5: RF11, RF14, RF15, RF16, RF30, RF33)', () => {
  let servicio: DirectoParticipanteService;
  let llamadas: { url: string; init: RequestInit }[];
  let canales: CanalFalso[];
  let respuestas: (() => Promise<unknown>)[];
  let aleatorio: number;

  const ok = () => {
    const canal = new CanalFalso();
    canales.push(canal);
    return () => Promise.resolve({ ok: true, status: 200, body: { getReader: () => canal.lector } });
  };
  const error = (status: number, codigos: string[]) => () =>
    Promise.resolve({ ok: false, status, body: null, json: () => Promise.resolve({ codigos }) });
  const sinRed = () => () => Promise.reject(new TypeError('Failed to fetch'));
  const avanzar = (ms: number) => vi.advanceTimersByTimeAsync(ms);
  const evento = (nombre: string, datos = '{}') => `event: ${nombre}\ndata: ${datos}\n\n`;
  const cambio = (...tipos: string[]) => evento('cambio', JSON.stringify({ tipos }));
  const tipos = () => Array.from(servicio.releer().tipos).sort();

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    llamadas = [];
    canales = [];
    respuestas = [];
    aleatorio = 0;
    const falso = (url: string, init: RequestInit) => {
      llamadas.push({ url, init });
      return (respuestas.shift() ?? ok())();
    };
    TestBed.configureTestingModule({
      providers: [
        DirectoParticipanteService,
        { provide: FETCH, useValue: falso },
        { provide: ALEATORIO, useValue: () => aleatorio },
      ],
    });
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok-123',
      participante: bienvenidaPrueba(),
    });
    servicio = TestBed.inject(DirectoParticipanteService);
  });

  afterEach(() => {
    servicio.detener();
    vi.useRealTimers();
  });

  it('la petición lleva Authorization: Bearer y la dirección no lleva el token', async () => {
    servicio.iniciar();
    await avanzar(0);
    expect(llamadas.length).toBe(1);
    expect(llamadas[0].url).toBe('/api/participante/directo');
    expect(llamadas[0].url).not.toContain('tok-123');
    expect((llamadas[0].init.headers as Record<string, string>)['Authorization']).toBe('Bearer tok-123');
  });

  it('iniciar es idempotente: dos llamadas abren un solo canal', async () => {
    servicio.iniciar();
    servicio.iniciar();
    await avanzar(0);
    expect(llamadas.length).toBe(1);
  });

  it('con "listo" se relee una vez con "sondeo" tras el retardo aleatorio y no hay consulta periódica (D71)', async () => {
    aleatorio = 0.5;
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(249);
    expect(servicio.releer().n).toBe(0);
    await avanzar(1);
    expect(servicio.releer().n).toBe(1);
    expect(tipos()).toEqual(['sondeo']);
    await avanzar(30_000);
    expect(servicio.releer().n).toBe(1);
    expect(servicio.sinConexion()).toBe(false);
  });

  it('"cambio" sube releer con sus tipos tras un retardo aleatorio de 0 a 500 ms (RF33)', async () => {
    aleatorio = 0.5;
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo') + cambio('equipo'));
    await avanzar(249);
    expect(servicio.releer().n).toBe(0);
    await avanzar(1);
    expect(servicio.releer().n).toBe(1);
    expect(tipos()).toEqual(['equipo', 'sondeo']); // el "cambio" se junta con la relectura de "listo"
  });

  it('con aleatorio 0 la relectura sale enseguida', async () => {
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo') + cambio('competicion'));
    await avanzar(0);
    expect(servicio.releer().n).toBe(1);
    expect(tipos()).toEqual(['competicion', 'sondeo']);
  });

  it('los avisos que llegan durante la espera se juntan en una relectura con todos los tipos', async () => {
    aleatorio = 0.8; // 400 ms
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo') + cambio('competicion'));
    await avanzar(100);
    canales[0].enviar(cambio('equipo'));
    await avanzar(299);
    expect(servicio.releer().n).toBe(0);
    await avanzar(1);
    expect(servicio.releer().n).toBe(1);
    expect(tipos()).toEqual(['competicion', 'equipo', 'sondeo']);
    await avanzar(5_000);
    expect(servicio.releer().n).toBe(1);
  });

  it('un aviso con datos que no son JSON se ignora', async () => {
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo') + evento('cambio', 'basura'));
    await avanzar(1_000);
    expect(servicio.releer().n).toBe(1); // solo la relectura de "listo"
    expect(tipos()).toEqual(['sondeo']);
  });

  it('"estado" FINALIZADA cierra el canal, sube cierre y no reintenta (RF16)', async () => {
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo') + evento('estado', '{"estado":"FINALIZADA"}'));
    await avanzar(0);
    expect(servicio.cierre()).toBe(1);
    expect(servicio.releer().n).toBe(1);
    expect(tipos()).toEqual(['sondeo']);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
  });

  it('flujo cortado: releer con "sondeo" enseguida, cada 10 s y reintento del canal a los 2 s (RF14)', async () => {
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(0);
    expect(servicio.releer().n).toBe(1); // relectura de "listo" (D71)
    canales[0].terminar();
    await avanzar(0);
    expect(servicio.releer().n).toBe(2);
    expect(tipos()).toEqual(['sondeo']);
    await avanzar(1_999);
    expect(llamadas.length).toBe(1);
    await avanzar(1);
    expect(llamadas.length).toBe(2);
    await avanzar(8_000);
    expect(servicio.releer().n).toBe(3);
  });

  it('los reintentos se espacian 2, 5 y 10 s', async () => {
    respuestas = [sinRed(), sinRed(), sinRed(), sinRed()];
    servicio.iniciar();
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
    servicio.iniciar();
    await avanzar(0);
    await avanzar(2_000);
    const antes = servicio.releer().n;
    canales[0].enviar(evento('listo'));
    await avanzar(0);
    expect(servicio.releer().n).toBe(antes + 1); // una relectura al volver (D71)
    await avanzar(30_000);
    expect(servicio.releer().n).toBe(antes + 1);
  });

  it('al reconectar relee con el retardo lo que cambió durante el corte, sin esperar a un "cambio" (D71)', async () => {
    servicio.iniciar();
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(0);
    canales[0].terminar(); // la wifi corta el canal de Marta: relectura inmediata
    await avanzar(0);
    const trasCorte = servicio.releer().n;
    // Lucía registra el B5 ahora: no hay canal y no llega ningún aviso
    aleatorio = 0.5;
    await avanzar(2_000); // reintento: canal nuevo
    expect(llamadas.length).toBe(2);
    canales[1].enviar(evento('listo'));
    await avanzar(249);
    expect(servicio.releer().n).toBe(trasCorte);
    await avanzar(1);
    expect(servicio.releer().n).toBe(trasCorte + 1);
    expect(tipos()).toEqual(['sondeo']);
  });

  it('401 sube cierre y no reintenta; no borra la sesión, lo hace el interceptor al releer /yo (RF14)', async () => {
    respuestas = [error(401, ['SESION_FINALIZADA'])];
    servicio.iniciar();
    await avanzar(0);
    expect(TestBed.inject(SesionParticipanteService).sesion()).not.toBeNull();
    expect(servicio.cierre()).toBe(1);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
  });

  it('409 RESULTADOS_CERRADOS: sin reintento, cierre y una relectura con "sondeo" (D66)', async () => {
    respuestas = [error(409, ['RESULTADOS_CERRADOS'])];
    servicio.iniciar();
    await avanzar(0);
    expect(servicio.cierre()).toBe(1);
    expect(servicio.releer().n).toBe(1);
    expect(tipos()).toEqual(['sondeo']);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
    expect(servicio.releer().n).toBe(1);
  });

  it('otro 4xx detiene el canal sin reintentos', async () => {
    respuestas = [error(403, [])];
    servicio.iniciar();
    await avanzar(0);
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
    expect(servicio.cierre()).toBe(0);
  });

  it('5xx se trata como canal caído: sondeo y reintento', async () => {
    respuestas = [error(502, [])];
    servicio.iniciar();
    await avanzar(0);
    expect(servicio.releer().n).toBe(1);
    await avanzar(2_000);
    expect(llamadas.length).toBe(2);
  });

  it('sinConexion: canal caído y última lectura sin red; se apaga con una lectura buena o con "listo" (RF30, D20)', async () => {
    respuestas = [sinRed()];
    servicio.iniciar();
    await avanzar(0);
    expect(servicio.sinConexion()).toBe(false);
    servicio.lecturaFallida(true);
    expect(servicio.sinConexion()).toBe(true);
    servicio.lecturaOk();
    expect(servicio.sinConexion()).toBe(false);
    servicio.lecturaFallida(true);
    await avanzar(2_000);
    canales[0].enviar(evento('listo'));
    await avanzar(0);
    expect(servicio.sinConexion()).toBe(false);
  });

  it('un fallo que no es de red no enciende sinConexion', async () => {
    respuestas = [sinRed()];
    servicio.iniciar();
    await avanzar(0);
    servicio.lecturaFallida(false);
    expect(servicio.sinConexion()).toBe(false);
  });

  it('detener aborta, apaga la consulta y se puede volver a iniciar', async () => {
    respuestas = [sinRed()];
    servicio.iniciar();
    await avanzar(0);
    servicio.detener();
    await avanzar(30_000);
    expect(llamadas.length).toBe(1);
    servicio.iniciar();
    await avanzar(0);
    expect(llamadas.length).toBe(2);
  });
});
