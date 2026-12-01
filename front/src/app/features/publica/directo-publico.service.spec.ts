import { TestBed } from '@angular/core/testing';
import { FETCH } from '../../core/directo/fetch.token';
import { ALEATORIO } from '../participante/directo-participante.service';
import { DirectoPublicoService } from './directo-publico.service';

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

const CODIGO = 'K7M4XQ2ABCDE';

describe('DirectoPublicoService (spec 011, T4: RF12, RF14, RF16, RF27, RF32; D46, D50, D54, D67)', () => {
  let servicio: DirectoPublicoService;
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
  const lecturas = () => servicio.releer();

  beforeEach(() => {
    vi.useFakeTimers();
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
        DirectoPublicoService,
        { provide: FETCH, useValue: falso },
        { provide: ALEATORIO, useValue: () => aleatorio },
      ],
    });
    servicio = TestBed.inject(DirectoPublicoService);
  });

  afterEach(() => {
    servicio.detener();
    vi.useRealTimers();
  });

  it('la peticion va a la direccion publica y NO lleva Authorization (RF32, RF27, D54)', async () => {
    servicio.iniciar(CODIGO);
    await avanzar(0);
    expect(llamadas.length).toBe(1);
    expect(llamadas[0].url).toBe(`/api/publica/${CODIGO}/directo`);
    const cabeceras = llamadas[0].init.headers as Record<string, string>;
    expect(Object.keys(cabeceras).map((k) => k.toLowerCase())).not.toContain('authorization');
    expect(cabeceras['Accept']).toContain('text/event-stream');
  });

  it('iniciar es idempotente: dos llamadas abren un solo canal', async () => {
    servicio.iniciar(CODIGO);
    servicio.iniciar(CODIGO);
    await avanzar(0);
    expect(llamadas.length).toBe(1);
  });

  it('"listo": el canal queda abierto y se relee una vez tras el retardo aleatorio de 0 a 500 ms (D71 de la 010)', async () => {
    aleatorio = 0.4; // 200 ms
    servicio.iniciar(CODIGO);
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(0);
    expect(servicio.abierto()).toBe(true);
    expect(lecturas()).toBe(0);
    await avanzar(199);
    expect(lecturas()).toBe(0);
    await avanzar(1);
    expect(lecturas()).toBe(1);
  });

  it('un aviso "cambio" relee tras el retardo y varios seguidos se juntan en una sola relectura', async () => {
    aleatorio = 0.5; // 250 ms
    servicio.iniciar(CODIGO);
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(250);
    expect(lecturas()).toBe(1);
    canales[0].enviar(cambio('clasificacion') + cambio('visibilidad'));
    await avanzar(0);
    expect(lecturas()).toBe(1);
    await avanzar(250);
    expect(lecturas()).toBe(2);
    await avanzar(5_000);
    expect(lecturas()).toBe(2);
  });

  it('con el canal abierto no hay consulta de reserva ni mas reintentos', async () => {
    servicio.iniciar(CODIGO);
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(500);
    const antes = lecturas();
    await avanzar(24_000);
    expect(lecturas()).toBe(antes);
    expect(llamadas.length).toBe(1);
  });

  it('"estado" FINALIZADA: cierra el canal sin reintentos y pide una relectura inmediata', async () => {
    servicio.iniciar(CODIGO);
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(500);
    const antes = lecturas();
    canales[0].enviar(evento('estado', '{"estado":"FINALIZADA"}'));
    canales[0].terminar();
    await avanzar(0);
    expect(lecturas()).toBe(antes + 1);
    expect(servicio.abierto()).toBe(false);
    await avanzar(60_000);
    expect(llamadas.length).toBe(1);
  });

  it('cada trozo recibido, tambien el latido, sube "recibido" (hora con conexion, D41)', async () => {
    servicio.iniciar(CODIGO);
    await avanzar(0);
    canales[0].enviar(evento('listo'));
    await avanzar(0);
    const a = servicio.recibido();
    canales[0].enviar(':\n\n');
    await avanzar(0);
    expect(servicio.recibido()).toBe(a + 1);
  });

  describe('vigilante de 60 s (D50)', () => {
    it('con 60 s sin recibir nada, aborta el canal, lo da por caido, consulta y reintenta', async () => {
      servicio.iniciar(CODIGO);
      await avanzar(0);
      canales[0].enviar(evento('listo'));
      await avanzar(500);
      const antes = lecturas();
      await avanzar(59_000);
      expect(llamadas[0].init.signal!.aborted).toBe(false);
      await avanzar(500); // 60 s desde el ultimo trozo
      expect(llamadas[0].init.signal!.aborted).toBe(true);
      expect(servicio.abierto()).toBe(false);
      expect(lecturas()).toBeGreaterThan(antes); // sondeo inmediato
      await avanzar(2_000);
      expect(llamadas.length).toBe(2); // reintento a los 2 s
    });

    it('un latido reinicia el vigilante: no salta con latidos cada 25 s', async () => {
      servicio.iniciar(CODIGO);
      await avanzar(0);
      canales[0].enviar(evento('listo'));
      await avanzar(500);
      for (let i = 0; i < 6; i++) {
        await avanzar(25_000);
        canales[0].enviar(':\n\n');
        await avanzar(0);
      }
      expect(llamadas[0].init.signal!.aborted).toBe(false);
      expect(servicio.abierto()).toBe(true);
      expect(llamadas.length).toBe(1);
    });
  });

  describe('canal caido (red o 5xx)', () => {
    it('consulta enseguida y cada 10 s, y reintenta a los 2, 5 y 10 s', async () => {
      respuestas = [sinRed(), sinRed(), sinRed(), sinRed()];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(lecturas()).toBe(1); // sondeo inmediato
      await avanzar(2_000);
      expect(llamadas.length).toBe(2); // t = 2 s
      await avanzar(5_000);
      expect(llamadas.length).toBe(3); // t = 7 s
      await avanzar(3_000);
      expect(lecturas()).toBe(2); // t = 10 s: consulta de reserva
      await avanzar(7_000);
      expect(llamadas.length).toBe(4); // t = 17 s: 10 s despues del tercer intento
    });

    it('un 5xx sin codigo tambien se trata como canal caido', async () => {
      respuestas = [error(502, [])];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(lecturas()).toBe(1);
      await avanzar(2_000);
      expect(llamadas.length).toBe(2);
    });

    it('al volver a abrir el canal ("listo") se relee una vez y se paran consulta y reintentos', async () => {
      respuestas = [sinRed(), ok()];
      servicio.iniciar(CODIGO);
      await avanzar(2_000);
      canales[0].enviar(evento('listo'));
      await avanzar(500);
      const antes = lecturas();
      await avanzar(50_000); // menos que el vigilante de 60 s
      expect(lecturas()).toBe(antes);
      expect(llamadas.length).toBe(2);
    });
  });

  describe('sinConexion (RF15, D50, D67)', () => {
    it('solo con el canal caido y la ultima lectura sin red; vuelve al recuperarse', async () => {
      respuestas = [sinRed()];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(servicio.sinConexion()).toBe(false);
      servicio.lecturaFallida(true);
      expect(servicio.sinConexion()).toBe(true);
      servicio.lecturaOk();
      expect(servicio.sinConexion()).toBe(false);
    });

    it('con el canal abierto no se pone gris aunque falle una lectura', async () => {
      servicio.iniciar(CODIGO);
      await avanzar(0);
      canales[0].enviar(evento('listo'));
      await avanzar(0);
      servicio.lecturaFallida(true);
      expect(servicio.sinConexion()).toBe(false);
    });

    it('sin iniciar nunca esta sin conexion', () => {
      servicio.lecturaFallida(true);
      expect(servicio.sinConexion()).toBe(false);
    });
  });

  describe('503 DIRECTO_COMPLETO (RF31, D67)', () => {
    it('consulta cada 10 s sin poner el punto gris y reintenta el canal cada 60 s', async () => {
      respuestas = [error(503, ['DIRECTO_COMPLETO']), error(503, ['DIRECTO_COMPLETO']), ok()];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(llamadas.length).toBe(1);
      servicio.lecturaOk();
      expect(servicio.sinConexion()).toBe(false);
      await avanzar(10_000);
      expect(lecturas()).toBe(1);
      await avanzar(10_000);
      expect(lecturas()).toBe(2);
      await avanzar(39_000);
      expect(llamadas.length).toBe(1);
      await avanzar(1_000); // 60 s
      expect(llamadas.length).toBe(2);
      await avanzar(60_000); // segundo 503 -> otro intento a los 60 s
      expect(llamadas.length).toBe(3);
      canales[0].enviar(evento('listo'));
      await avanzar(500);
      expect(servicio.abierto()).toBe(true);
      const antes = lecturas();
      await avanzar(50_000); // con el canal abierto no hay consulta ni mas reintentos
      expect(lecturas()).toBe(antes);
      expect(llamadas.length).toBe(3);
    });

    it('si ademas fallan las lecturas, entonces si se pone gris', async () => {
      respuestas = [error(503, ['DIRECTO_COMPLETO'])];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      servicio.lecturaFallida(true);
      expect(servicio.sinConexion()).toBe(true);
    });

    it('no pone "cierre" ni se rinde', async () => {
      respuestas = [error(503, ['DIRECTO_COMPLETO'])];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(servicio.cierre()).toBeNull();
    });
  });

  describe('respuestas del servidor al abrir', () => {
    it('409 RESULTADOS_CERRADOS: una relectura y sin reintento (D46)', async () => {
      respuestas = [error(409, ['RESULTADOS_CERRADOS'])];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(lecturas()).toBe(1);
      await avanzar(120_000);
      expect(lecturas()).toBe(1);
      expect(llamadas.length).toBe(1);
      expect(servicio.cierre()).toBeNull();
    });

    it('404: avisa con cierre "no_encontrada" y no reintenta ni consulta (RF16)', async () => {
      respuestas = [error(404, ['CLASIFICACION_PUBLICA_NO_ENCONTRADA'])];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(servicio.cierre()).toBe('no_encontrada');
      await avanzar(120_000);
      expect(llamadas.length).toBe(1);
      expect(lecturas()).toBe(0);
    });

    it('410: avisa con cierre "caducada" (RF16)', async () => {
      respuestas = [error(410, ['CLASIFICACION_PUBLICA_CADUCADA'])];
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(servicio.cierre()).toBe('caducada');
      await avanzar(120_000);
      expect(llamadas.length).toBe(1);
    });
  });

  describe('detener', () => {
    it('aborta el fetch y apaga temporizadores', async () => {
      servicio.iniciar(CODIGO);
      await avanzar(0);
      canales[0].enviar(evento('listo'));
      await avanzar(0);
      servicio.detener();
      expect(llamadas[0].init.signal!.aborted).toBe(true);
      expect(servicio.abierto()).toBe(false);
      const antes = lecturas();
      await avanzar(120_000);
      expect(lecturas()).toBe(antes);
      expect(llamadas.length).toBe(1);
    });

    it('se puede volver a iniciar despues de detener (FINALIZADA oculta tras el aviso de estado)', async () => {
      servicio.iniciar(CODIGO);
      await avanzar(0);
      servicio.detener();
      servicio.iniciar(CODIGO);
      await avanzar(0);
      expect(llamadas.length).toBe(2);
    });
  });
});
