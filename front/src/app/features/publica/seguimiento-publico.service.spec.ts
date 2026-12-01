import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ClasificacionPublica } from '../../core/api/modelos';
import { authInterceptor } from '../../core/auth/auth.interceptor';
import { AuthService } from '../../core/auth/auth.service';
import { clasificacionPublicaPrueba } from '../../testing/datos-prueba';
import { DirectoPublicoFalso } from '../../testing/directo-publico.falso';
import { DirectoPublicoService } from './directo-publico.service';
import { SeguimientoPublicoService } from './seguimiento-publico.service';

const CODIGO = 'K7M4XQ2ABCDE';
const URL = `/api/publica/${CODIGO}/clasificacion`;
const DIEZ_S = 10_000;
const DIEZ_MIN = 600_000;

describe('SeguimientoPublicoService (spec 011, T4: RF12 a RF16, RF27; D17, D41, D45, D46, D50)', () => {
  let seguimiento: SeguimientoPublicoService;
  let directo: DirectoPublicoFalso;
  let httpMock: HttpTestingController;

  const avanzar = (ms: number) => vi.advanceTimersByTimeAsync(ms);
  /** Atiende la lectura pendiente con estos datos. */
  const responder = (datos: ClasificacionPublica) => httpMock.expectOne(URL).flush(datos);
  const fallar = (status: number, codigos: string[] = []) =>
    httpMock.expectOne(URL).flush({ codigos }, { status, statusText: 'Error' });
  const finalizada = (cambios: Partial<ClasificacionPublica> = {}) =>
    clasificacionPublicaPrueba({ estado: 'FINALIZADA', caducaEn: '2027-06-27T22:00:00Z', ...cambios });

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2027-06-12T08:05:00Z')); // 10:05 en Madrid
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        SeguimientoPublicoService,
        { provide: DirectoPublicoService, useClass: DirectoPublicoFalso },
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    seguimiento = TestBed.inject(SeguimientoPublicoService);
    directo = TestBed.inject(DirectoPublicoService) as unknown as DirectoPublicoFalso;
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    seguimiento.detener();
    httpMock.verify();
    vi.useRealTimers();
  });

  describe('antes de empezar (BORRADOR, INSCRIPCION_ABIERTA)', () => {
    it('lee al iniciar, no abre el canal y consulta cada 10 s (RF13, D17)', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      expect(seguimiento.datos()!.estado).toBe('INSCRIPCION_ABIERTA');
      expect(directo.iniciar).not.toHaveBeenCalled();
      await avanzar(DIEZ_S - 1);
      httpMock.expectNone(URL);
      await avanzar(1);
      responder(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      await avanzar(DIEZ_S);
      responder(clasificacionPublicaPrueba({ estado: 'BORRADOR', categorias: [] }));
      expect(directo.iniciar).not.toHaveBeenCalled();
    });

    it('al leer EN_CURSO abre el canal y deja de consultar cada 10 s (RF13)', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      await avanzar(DIEZ_S);
      responder(clasificacionPublicaPrueba());
      expect(directo.iniciar).toHaveBeenCalledWith(CODIGO);
      await avanzar(DIEZ_S * 3);
      httpMock.expectNone(URL);
    });
  });

  describe('EN_CURSO', () => {
    it('abre el canal y relee cuando el canal lo pide (aviso o consulta de reserva)', () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      expect(directo.iniciar).toHaveBeenCalledWith(CODIGO);
      directo.avisar();
      TestBed.tick();
      responder(clasificacionPublicaPrueba());
      expect(seguimiento.relecturas()).toBe(2);
    });

    it('oculta tambien tiene canal (avisa de la visibilidad)', () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba({ oculta: true, categorias: [] }));
      expect(directo.iniciar).toHaveBeenCalledWith(CODIGO);
    });

    it('la lectura correcta avisa al canal con lecturaOk', () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      expect(directo.lecturaOk).toHaveBeenCalledTimes(1);
    });
  });

  describe('FINALIZADA', () => {
    it('oculta: canal abierto solo para la publicacion, sin consulta de 10 min (D46)', async () => {
      seguimiento.iniciar(CODIGO);
      responder(finalizada({ oculta: true, categorias: [] }));
      expect(directo.iniciar).toHaveBeenCalledWith(CODIGO);
      expect(directo.detener).not.toHaveBeenCalled();
      await avanzar(DIEZ_MIN * 2);
      httpMock.expectNone(URL);
    });

    it('publicada: cierra el canal y relee cada 10 minutos, no cada 10 s (D45, RF14)', async () => {
      seguimiento.iniciar(CODIGO);
      responder(finalizada());
      expect(directo.detener).toHaveBeenCalled();
      expect(directo.iniciar).not.toHaveBeenCalled();
      await avanzar(DIEZ_MIN - 1);
      httpMock.expectNone(URL);
      await avanzar(1);
      responder(finalizada());
      await avanzar(DIEZ_MIN);
      responder(finalizada());
    });

    it('oculta -> publicada: pasa a releer cada 10 minutos y cierra el canal', async () => {
      seguimiento.iniciar(CODIGO);
      responder(finalizada({ oculta: true, categorias: [] }));
      directo.avisar();
      TestBed.tick();
      responder(finalizada());
      expect(directo.detener).toHaveBeenCalled();
      await avanzar(DIEZ_MIN);
      responder(finalizada());
    });

    it('relee justo en caducaEn y muestra "caducada" con el 410 (RF8, D45)', async () => {
      seguimiento.iniciar(CODIGO);
      responder(finalizada({ caducaEn: '2027-06-12T08:10:00Z' })); // 5 min despues del reloj de la prueba (08:05)
      await avanzar(5 * 60_000 - 1);
      httpMock.expectNone(URL);
      await avanzar(1);
      fallar(410, ['CLASIFICACION_PUBLICA_CADUCADA']);
      expect(seguimiento.fin()).toBe('caducada');
      await avanzar(DIEZ_MIN * 2);
      httpMock.expectNone(URL);
    });

    it('si caducaEn ya paso pero el servidor sigue dando 200 (reloj adelantado), no hay bucle de lecturas', async () => {
      seguimiento.iniciar(CODIGO);
      responder(finalizada({ caducaEn: '2027-06-12T08:00:00Z' })); // ya pasado para este reloj
      await avanzar(500);
      httpMock.expectNone(URL);
      await avanzar(DIEZ_S);
      responder(finalizada({ caducaEn: '2027-06-12T08:00:00Z' }));
    });
  });

  describe('la direccion deja de valer (RF16)', () => {
    it('404: "no_encontrada" y todo parado', async () => {
      seguimiento.iniciar(CODIGO);
      fallar(404, ['CLASIFICACION_PUBLICA_NO_ENCONTRADA']);
      expect(seguimiento.fin()).toBe('no_encontrada');
      expect(directo.detener).toHaveBeenCalled();
      await avanzar(DIEZ_MIN * 2);
      httpMock.expectNone(URL);
    });

    it('410: "caducada" y todo parado', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      directo.avisar();
      TestBed.tick();
      fallar(410, ['CLASIFICACION_PUBLICA_CADUCADA']);
      expect(seguimiento.fin()).toBe('caducada');
      expect(directo.detener).toHaveBeenCalled();
      expect(seguimiento.conPunto()).toBe(false);
      await avanzar(DIEZ_MIN * 2);
      httpMock.expectNone(URL);
    });

    it('si el canal dice 404/410 al abrir, tambien termina', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      directo.cierre.set('no_encontrada');
      TestBed.tick();
      expect(seguimiento.fin()).toBe('no_encontrada');
      directo.avisar();
      TestBed.tick();
      httpMock.expectNone(URL); // ya no lee mas
    });
  });

  describe('lecturas que fallan (RF15)', () => {
    it('sin red (status 0): lecturaFallida(true) y se conservan los datos', () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      directo.avisar();
      TestBed.tick();
      httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
      expect(directo.lecturaFallida).toHaveBeenCalledWith(true);
      expect(seguimiento.datos()).not.toBeNull();
      expect(seguimiento.fin()).toBeNull();
    });

    it('si la primera lectura falla, reintenta cada 10 s hasta tener una buena', async () => {
      seguimiento.iniciar(CODIGO);
      httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
      expect(seguimiento.datos()).toBeNull();
      await avanzar(DIEZ_S);
      responder(clasificacionPublicaPrueba());
      expect(seguimiento.datos()).not.toBeNull();
      expect(directo.iniciar).toHaveBeenCalled();
      await avanzar(DIEZ_S * 3); // con el canal en marcha ya no consulta por su cuenta
      httpMock.expectNone(URL);
    });

    it('un 500 cuenta como sin red; otro error, no', () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      directo.avisar();
      TestBed.tick();
      fallar(500, ['ERROR_INTERNO']);
      expect(directo.lecturaFallida).toHaveBeenLastCalledWith(true);
      directo.avisar();
      TestBed.tick();
      fallar(400, ['PETICION_INVALIDA']);
      expect(directo.lecturaFallida).toHaveBeenLastCalledWith(false);
    });

    it('una respuesta vieja que llega despues de una mas nueva se ignora', () => {
      seguimiento.iniciar(CODIGO);
      const primera = httpMock.expectOne(URL);
      directo.avisar();
      TestBed.tick();
      const segunda = httpMock.expectOne(URL);
      segunda.flush(clasificacionPublicaPrueba({ competicion: 'Nueva' }));
      primera.flush(clasificacionPublicaPrueba({ competicion: 'Vieja' }));
      expect(seguimiento.datos()!.competicion).toBe('Nueva');
    });
  });

  describe('punto y hora (RF15, D41, D50)', () => {
    it('conPunto solo en EN_CURSO visible', () => {
      seguimiento.iniciar(CODIGO);
      expect(seguimiento.conPunto()).toBe(false);
      responder(clasificacionPublicaPrueba());
      expect(seguimiento.conPunto()).toBe(true);
      directo.avisar();
      TestBed.tick();
      responder(clasificacionPublicaPrueba({ oculta: true, categorias: [] }));
      expect(seguimiento.conPunto()).toBe(false);
      directo.avisar();
      TestBed.tick();
      responder(finalizada());
      expect(seguimiento.conPunto()).toBe(false);
      directo.avisar();
      TestBed.tick();
      responder(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      expect(seguimiento.conPunto()).toBe(false);
    });

    it('la hora es la actual en Madrid y avanza cada segundo', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      expect(seguimiento.hora()).toBe('10:05');
      await avanzar(60_000);
      expect(seguimiento.hora()).toBe('10:06');
    });

    it('sin conexion la hora se para en la ultima con conexion y al volver pasa a la actual', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      directo.sinConexion.set(true);
      expect(seguimiento.sinConexion()).toBe(true);
      await avanzar(180_000);
      expect(seguimiento.hora()).toBe('10:05');
      directo.sinConexion.set(false);
      expect(seguimiento.sinConexion()).toBe(false);
      expect(seguimiento.hora()).toBe('10:08');
    });

    it('un trozo recibido del canal (latido) cuenta como "con conexion" para la hora', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba());
      await avanzar(120_000); // 10:07
      directo.recibido.update((n) => n + 1);
      TestBed.tick();
      directo.sinConexion.set(true);
      await avanzar(120_000);
      expect(seguimiento.hora()).toBe('10:07');
    });
  });

  describe('sin la sesion del organizador (RF27, RF32)', () => {
    it('la lectura no lleva Authorization aunque haya sesion, y un 401 no la cierra', () => {
      const auth = TestBed.inject(AuthService);
      auth.guardarToken('token-del-organizador');
      const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
      seguimiento.iniciar(CODIGO);
      const req = httpMock.expectOne(URL);
      expect(req.request.headers.has('Authorization')).toBe(false);
      req.flush({ codigos: ['NO_AUTENTICADO'] }, { status: 401, statusText: 'Unauthorized' });
      expect(logout).not.toHaveBeenCalled();
    });
  });

  describe('detener', () => {
    it('para consultas, canal y temporizadores', async () => {
      seguimiento.iniciar(CODIGO);
      responder(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      seguimiento.detener();
      expect(directo.detener).toHaveBeenCalled();
      await avanzar(DIEZ_MIN);
      httpMock.expectNone(URL);
    });
  });
});
