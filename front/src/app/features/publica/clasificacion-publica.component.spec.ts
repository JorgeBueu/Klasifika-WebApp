import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ClasificacionPublica } from '../../core/api/modelos';
import { authInterceptor } from '../../core/auth/auth.interceptor';
import { clasificacionPublicaPrueba } from '../../testing/datos-prueba';
import { DirectoPublicoFalso } from '../../testing/directo-publico.falso';
import { ClasificacionPublicaComponent } from './clasificacion-publica.component';
import { DirectoPublicoService } from './directo-publico.service';
import { SeguimientoPublicoService } from './seguimiento-publico.service';

const CODIGO = 'K7M4XQ2ABCDE';
const URL = `/api/publica/${CODIGO}/clasificacion`;

describe('ClasificacionPublicaComponent (spec 011, T4: RF9 a RF11, RF16; D3, D7, D31, D43, D47, D50, D63)', () => {
  let fixture: ComponentFixture<ClasificacionPublicaComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;

  const directo = () =>
    fixture.debugElement.injector.get(DirectoPublicoService) as unknown as DirectoPublicoFalso;
  const filas = () => Array.from(el.querySelectorAll<HTMLElement>('li.fila'));
  const botones = () => Array.from(el.querySelectorAll<HTMLButtonElement>('[role="group"] button'));
  const estado = () => el.querySelector('.estado');

  function crear(datos: ClasificacionPublica): void {
    fixture = TestBed.createComponent(ClasificacionPublicaComponent);
    fixture.componentRef.setInput('codigo', CODIGO);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock.expectOne(URL).flush(datos);
    fixture.detectChanges();
  }

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2027-06-12T08:05:00Z')); // 10:05 en Madrid
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
    });
    // El canal no es lo que se prueba aqui (directo-publico.service.spec): se sustituye por uno falso.
    TestBed.overrideComponent(ClasificacionPublicaComponent, {
      set: { providers: [SeguimientoPublicoService, { provide: DirectoPublicoService, useClass: DirectoPublicoFalso }] },
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    fixture?.destroy();
    httpMock.verify();
    vi.useRealTimers();
  });

  it('antes de empezar: cabecera, "A competición aínda non empezou" y nada mas, sin punto ni hora (RF9, D7, D50)', () => {
    crear(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
    expect(el.querySelector('h1')!.textContent).toContain('San Granito 2027');
    expect(el.textContent).toContain('Espazo de Escalada Bonobo');
    expect(el.textContent).toContain('A competición aínda non empezou');
    expect(estado()).toBeNull();
    expect(el.querySelector('.punto')).toBeNull();
    expect(el.querySelector('[role="group"]')).toBeNull();
    expect(el.querySelector('li')).toBeNull();
  });

  it('antes de empezar el estado prima sobre "oculta": sigue siendo "aínda non empezou" (D47)', () => {
    crear(clasificacionPublicaPrueba({ estado: 'BORRADOR', oculta: true, categorias: [] }));
    expect(el.textContent).toContain('A competición aínda non empezou');
    expect(el.textContent).not.toContain('ocultou');
  });

  it('EN_CURSO visible: "● Clasificación en directo · HH:MM", selector y lista (RF9, D41)', () => {
    crear(clasificacionPublicaPrueba());
    expect(estado()!.textContent).toContain('Clasificación en directo · 10:05');
    expect(el.querySelector('.punto')!.getAttribute('aria-hidden')).toBe('true');
    expect(el.querySelector('.punto')!.classList.contains('gris')).toBe(false);
    expect(botones().map((b) => b.textContent!.trim())).toEqual(['Mixta', 'Feminina']);
    expect(filas().length).toBe(3);
  });

  it('la hora avanza con el reloj', async () => {
    crear(clasificacionPublicaPrueba());
    await vi.advanceTimersByTimeAsync(60_000);
    fixture.detectChanges();
    expect(estado()!.textContent).toContain('10:06');
  });

  it('sin conexion el punto pasa a gris y la hora se queda; al volver se recupera (RF15, D8)', async () => {
    crear(clasificacionPublicaPrueba());
    directo().sinConexion.set(true);
    await vi.advanceTimersByTimeAsync(120_000);
    fixture.detectChanges();
    expect(el.querySelector('.punto')!.classList.contains('gris')).toBe(true);
    expect(estado()!.textContent).toContain('10:05');
    expect(el.querySelector('.sen-conexion')).toBeNull(); // sin aviso de texto (D8)
    expect(el.querySelector('[role="status"]')).toBeNull();
    directo().sinConexion.set(false);
    fixture.detectChanges();
    expect(el.querySelector('.punto')!.classList.contains('gris')).toBe(false);
    expect(estado()!.textContent).toContain('10:07');
  });

  it('sin "Vós", sin fila resaltada y sin filas pulsables (RF10, D3)', () => {
    crear(clasificacionPublicaPrueba());
    expect(el.textContent).not.toContain('Vós');
    expect(el.querySelector('.fila-propia')).toBeNull();
    expect(el.querySelector('li[aria-label]')).toBeNull();
    expect(el.querySelectorAll('li.fila button, li.fila a, li.fila [tabindex]').length).toBe(0);
  });

  it('abre por defecto la primera categoria con equipos, no la primera (D63)', () => {
    const base = clasificacionPublicaPrueba();
    crear(
      clasificacionPublicaPrueba({
        categorias: [{ categoriaId: 9, nombre: 'Masculina', equipos: [] }, ...base.categorias],
      }),
    );
    expect(botones().map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true', 'false']);
    expect(filas().length).toBe(3);
  });

  it('con todas las categorias vacias abre la primera con el texto de vacia (D63)', () => {
    crear(
      clasificacionPublicaPrueba({
        categorias: [
          { categoriaId: 1, nombre: 'Mixta', equipos: [] },
          { categoriaId: 2, nombre: 'Feminina', equipos: [] },
        ],
      }),
    );
    expect(botones()[0].getAttribute('aria-pressed')).toBe('true');
    expect(el.textContent).toContain('Aínda non hai ningún equipo nesta categoría.');
  });

  it('cambiar de categoria no pide nada al servidor y una relectura conserva la elegida (RF10, RF12)', () => {
    crear(clasificacionPublicaPrueba());
    botones()[1].click();
    fixture.detectChanges();
    expect(filas().length).toBe(1);
    expect(filas()[0].textContent).toContain('Gatas do Granito');
    httpMock.expectNone(URL);
    directo().avisar();
    TestBed.tick();
    httpMock.expectOne(URL).flush(clasificacionPublicaPrueba());
    fixture.detectChanges();
    expect(botones().map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true']);
    expect(filas().length).toBe(1);
  });

  it('una relectura se pinta sin repintar las filas que siguen (sin animacion, D43)', () => {
    crear(clasificacionPublicaPrueba());
    const antes = filas()[2];
    directo().avisar();
    TestBed.tick();
    const nueva = clasificacionPublicaPrueba();
    nueva.categorias[0].equipos[2] = { ...nueva.categorias[0].equipos[2], puntos: 5 };
    httpMock.expectOne(URL).flush(nueva);
    fixture.detectChanges();
    expect(filas()[2]).toBe(antes);
    expect(filas()[2].textContent).toContain('5 pts');
  });

  it('con una sola categoria no hay selector', () => {
    crear(clasificacionPublicaPrueba({ categorias: [clasificacionPublicaPrueba().categorias[0]] }));
    expect(el.querySelector('[role="group"]')).toBeNull();
    expect(filas().length).toBe(3);
  });

  it('individual: la categoria vacia usa el texto sin "equipo" (RF9 de la 004)', () => {
    crear(clasificacionPublicaPrueba({ individual: true, categorias: [{ categoriaId: 1, nombre: 'Iniciación', equipos: [] }] }));
    expect(el.textContent).toContain('Aínda non hai ninguén nesta categoría.');
  });

  it('EN_CURSO oculta: el texto de ocultar, sin punto, hora ni lista (RF9, D50)', () => {
    crear(clasificacionPublicaPrueba({ oculta: true, categorias: [] }));
    expect(el.textContent).toContain('A organización ocultou a clasificación');
    expect(estado()).toBeNull();
    expect(el.querySelector('.punto')).toBeNull();
    expect(el.querySelector('li')).toBeNull();
    expect(el.querySelector('[role="group"]')).toBeNull();
  });

  it('FINALIZADA oculta: "A clasificación final publicarase na entrega de premios" (RF9)', () => {
    crear(clasificacionPublicaPrueba({ estado: 'FINALIZADA', oculta: true, categorias: [], caducaEn: '2027-06-27T22:00:00Z' }));
    expect(el.textContent).toContain('A clasificación final publicarase na entrega de premios');
    expect(el.querySelector('.punto')).toBeNull();
  });

  it('FINALIZADA publicada: "Clasificación final", sin punto ni hora, con selector y lista (RF9, D50)', () => {
    crear(clasificacionPublicaPrueba({ estado: 'FINALIZADA', caducaEn: '2027-06-27T22:00:00Z' }));
    expect(estado()!.textContent!.trim()).toBe('Clasificación final');
    expect(el.querySelector('.punto')).toBeNull();
    expect(botones().length).toBe(2);
    expect(filas().length).toBe(3);
  });

  it('el estado cambia solo al releer: INSCRIPCION_ABIERTA -> EN_CURSO muestra la lista (RF13)', () => {
    crear(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
    vi.advanceTimersByTime(10_000);
    httpMock.expectOne(URL).flush(clasificacionPublicaPrueba());
    fixture.detectChanges();
    expect(el.textContent).not.toContain('aínda non empezou');
    expect(filas().length).toBe(3);
  });

  it('el móvil no tiene botón ni enlace "Modo pantalla" (RF9, D73)', () => {
    crear(clasificacionPublicaPrueba());
    expect(el.querySelector('a')).toBeNull();
    expect(el.textContent).not.toContain('Modo pantalla');
    expect(el.querySelector('header.cabecera h1')).not.toBeNull();
  });

  it('el logotipo "Klasifika" va al pie', () => {
    crear(clasificacionPublicaPrueba());
    expect(el.querySelector('footer.marca')!.textContent).toContain('Klasifika');
  });

  it('404: "Non atopamos esta clasificación. Revisa a ligazón." y nada mas, sin boton ni cabecera (RF16, D31)', () => {
    fixture = TestBed.createComponent(ClasificacionPublicaComponent);
    fixture.componentRef.setInput('codigo', CODIGO);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock.expectOne(URL).flush({ codigos: ['CLASIFICACION_PUBLICA_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    expect(el.textContent).toContain('Non atopamos esta clasificación. Revisa a ligazón.');
    expect(el.querySelector('h1')).toBeNull();
    expect(el.querySelector('a, button')).toBeNull();
    expect(el.querySelector('.punto')).toBeNull();
  });

  it('410: "Esta clasificación xa non está dispoñible." (RF16, D31)', () => {
    fixture = TestBed.createComponent(ClasificacionPublicaComponent);
    fixture.componentRef.setInput('codigo', CODIGO);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock.expectOne(URL).flush({ codigos: ['CLASIFICACION_PUBLICA_CADUCADA'] }, { status: 410, statusText: 'Gone' });
    fixture.detectChanges();
    expect(el.textContent).toContain('Esta clasificación xa non está dispoñible.');
    expect(el.querySelector('a, button')).toBeNull();
  });

  it('mientras llega la primera lectura muestra "Cargando…"', () => {
    fixture = TestBed.createComponent(ClasificacionPublicaComponent);
    fixture.componentRef.setInput('codigo', CODIGO);
    el = fixture.nativeElement;
    fixture.detectChanges();
    expect(el.textContent).toContain('Cargando');
    httpMock.expectOne(URL).flush(clasificacionPublicaPrueba());
  });

  it('pone <meta name="robots" content="noindex"> mientras esta abierta y la quita al salir (RF11, D30, P23)', () => {
    const meta = () => document.head.querySelector('meta[name="robots"]');
    expect(meta()).toBeNull();
    crear(clasificacionPublicaPrueba());
    expect(meta()!.getAttribute('content')).toBe('noindex');
    fixture.destroy();
    expect(meta()).toBeNull();
  });

  it('al salir de la pagina para el canal y el seguimiento', () => {
    crear(clasificacionPublicaPrueba());
    const d = directo();
    fixture.destroy();
    expect(d.detener).toHaveBeenCalled();
    vi.advanceTimersByTime(600_000);
    httpMock.expectNone(URL);
  });

  it('la lectura no lleva Authorization (RF27, RF32)', () => {
    fixture = TestBed.createComponent(ClasificacionPublicaComponent);
    fixture.componentRef.setInput('codigo', CODIGO);
    fixture.detectChanges();
    const req = httpMock.expectOne(URL);
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush(clasificacionPublicaPrueba());
  });
});
