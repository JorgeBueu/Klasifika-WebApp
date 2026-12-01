import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ClasificacionPublica, FilaParticipante } from '../../core/api/modelos';
import { authInterceptor } from '../../core/auth/auth.interceptor';
import { clasificacionPublicaPrueba } from '../../testing/datos-prueba';
import { DirectoPublicoFalso } from '../../testing/directo-publico.falso';
import { DirectoPublicoService } from './directo-publico.service';
import { PantallaPublicaComponent } from './pantalla-publica.component';
import { BLOQUEO_PANTALLA, MENOS_MOVIMIENTO, OBSERVAR_TAMANO } from './publica.tokens';
import { SeguimientoPublicoService } from './seguimiento-publico.service';

const CODIGO = 'K7M4XQ2ABCDE';
const URL = `/api/publica/${CODIGO}/clasificacion`;

const equipos = (base: number, n: number, puntos = 100): FilaParticipante[] =>
  Array.from({ length: n }, (_, i) => ({
    equipoId: base + i,
    nombre: `Equipo ${base + i}`,
    posicion: i + 1,
    empate: false,
    puntos: puntos - i,
  }));

/** San Granito de los ejemplos: Mixta 15 equipos, Feminina 9 y Masculina sin nadie. */
function sanGranito(cambios: Partial<ClasificacionPublica> = {}): ClasificacionPublica {
  return clasificacionPublicaPrueba({
    categorias: [
      { categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 15) },
      { categoriaId: 2, nombre: 'Feminina', equipos: equipos(200, 9) },
      { categoriaId: 3, nombre: 'Masculina', equipos: [] },
    ],
    ...cambios,
  });
}

describe('PantallaPublicaComponent (spec 011, T5: RF17 a RF25; D4, D9 a D12, D20 a D29, D37, D48, D49, D52, D53, D62, D64, D68)', () => {
  let fixture: ComponentFixture<PantallaPublicaComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let medir: (alto: number) => void;
  let desconectar: ReturnType<typeof vi.fn>;
  let pedirBloqueo: ReturnType<typeof vi.fn>;
  let liberar: ReturnType<typeof vi.fn>;
  let menos: ReturnType<typeof signal<boolean>>;

  const directo = () => fixture.debugElement.injector.get(DirectoPublicoService) as unknown as DirectoPublicoFalso;
  const filas = () => Array.from(el.querySelectorAll<HTMLElement>('li.fila'));
  const fila = (id: number) => el.querySelector<HTMLElement>(`li[data-equipo="${id}"]`)!;
  const titulo = () => el.querySelector('h2')?.textContent?.replace(/\s+/g, ' ').trim() ?? null;
  const cortinilla = () => el.querySelector('.cortinilla');
  const logo = () => el.querySelector('.pantalla-logo');
  const texto = () => el.querySelector('.texto-grande')?.textContent?.trim() ?? null;
  const avanzar = (ms: number) => {
    vi.advanceTimersByTime(ms);
    fixture.detectChanges();
  };

  /** Avanza paso a paso: cada paso del carrusel se programa al pintar el anterior, asi que hace falta detectar cambios entre medias. */
  const ir = (...ms: number[]) => ms.forEach((m) => avanzar(m));

  function crear(datos: ClasificacionPublica | null = sanGranito(), alto = 784): void {
    fixture = TestBed.createComponent(PantallaPublicaComponent);
    fixture.componentRef.setInput('codigo', CODIGO);
    el = fixture.nativeElement;
    fixture.detectChanges();
    medir(alto);
    if (datos) {
      httpMock.expectOne(URL).flush(datos);
    }
    fixture.detectChanges();
  }

  /** Una relectura (aviso del canal) que trae `datos`. */
  function releer(datos: ClasificacionPublica): void {
    directo().avisar();
    TestBed.tick();
    httpMock.expectOne(URL).flush(datos);
    fixture.detectChanges();
  }

  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2027-06-12T08:05:00Z')); // 10:05 en Madrid
    localStorage.clear();
    desconectar = vi.fn();
    liberar = vi.fn().mockResolvedValue(undefined);
    pedirBloqueo = vi.fn().mockResolvedValue({ release: liberar });
    menos = signal(false);
    medir = () => {};
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: MENOS_MOVIMIENTO, useValue: menos },
        { provide: BLOQUEO_PANTALLA, useValue: pedirBloqueo },
        {
          provide: OBSERVAR_TAMANO,
          useValue: (_: Element, cb: (alto: number) => void) => {
            medir = cb;
            return desconectar;
          },
        },
      ],
    });
    TestBed.overrideComponent(PantallaPublicaComponent, {
      set: {
        providers: [SeguimientoPublicoService, { provide: DirectoPublicoService, useClass: DirectoPublicoFalso }],
      },
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    fixture?.destroy();
    httpMock.verify();
    vi.useRealTimers();
  });

  describe('texto en grande por estado (RF17, D47, D49, D68)', () => {
    it('antes de empezar: "A competición aínda non empezou", sin carrusel, sin punto ni hora y con el QR (RF25)', () => {
      crear(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      expect(texto()).toBe('A competición aínda non empezou');
      expect(el.querySelector('li')).toBeNull();
      expect(el.querySelector('.punto')).toBeNull();
      expect(el.querySelector('app-qr svg')).not.toBeNull();
      expect(el.textContent).toContain('Síguea no teu móbil');
    });

    it('antes de empezar el estado prima sobre "oculta" (D47)', () => {
      crear(clasificacionPublicaPrueba({ estado: 'BORRADOR', oculta: true, categorias: [] }));
      expect(texto()).toBe('A competición aínda non empezou');
    });

    it('EN_CURSO oculta: el texto de ocultar en grande, sin carrusel, sin punto ni hora y con QR', () => {
      crear(clasificacionPublicaPrueba({ oculta: true, categorias: [] }));
      expect(texto()).toBe('A organización ocultou a clasificación');
      expect(el.querySelector('.punto')).toBeNull();
      expect(el.querySelector('.estado')).toBeNull();
      expect(el.querySelector('app-qr')).not.toBeNull();
    });

    it('FINALIZADA oculta: "A clasificación final publicarase na entrega de premios"', () => {
      crear(clasificacionPublicaPrueba({ estado: 'FINALIZADA', oculta: true, categorias: [] }));
      expect(texto()).toBe('A clasificación final publicarase na entrega de premios');
    });

    it('todas las categorias vacias: "Aínda non hai ninguén inscrito", sin carrusel y con QR', () => {
      crear(sanGranito({ categorias: sanGranito().categorias.map((c) => ({ ...c, equipos: [] })) }));
      expect(texto()).toBe('Aínda non hai ninguén inscrito');
      expect(cortinilla()).toBeNull();
      expect(el.querySelector('app-qr')).not.toBeNull();
    });

    it('404: "Non atopamos esta clasificación. Revisa a ligazón.", sin QR (D62)', () => {
      crear(null);
      httpMock
        .expectOne(URL)
        .flush({ codigo: 'CLASIFICACION_PUBLICA_NO_ENCONTRADA' }, { status: 404, statusText: 'Not Found' });
      fixture.detectChanges();
      expect(texto()).toBe('Non atopamos esta clasificación. Revisa a ligazón.');
      expect(el.querySelector('app-qr')).toBeNull();
      expect(el.querySelector('.titulos')!.textContent!.trim()).toBe('');
    });

    it('410: "Esta clasificación xa non está dispoñible.", sin QR', () => {
      crear(null);
      httpMock.expectOne(URL).flush({ codigo: 'CLASIFICACION_PUBLICA_CADUCADA' }, { status: 410, statusText: 'Gone' });
      fixture.detectChanges();
      expect(texto()).toBe('Esta clasificación xa non está dispoñible.');
      expect(el.querySelector('app-qr')).toBeNull();
    });
  });

  describe('cabecera (RF17, D22, D50)', () => {
    it('organizacion, competicion, "● Clasificación en directo · HH:MM" y logotipo en EN_CURSO visible', () => {
      crear();
      expect(el.querySelector('.organizacion')!.textContent).toBe('Espazo de Escalada Bonobo');
      expect(el.querySelector('h1')!.textContent).toBe('San Granito 2027');
      expect(el.querySelector('.estado')!.textContent).toContain('Clasificación en directo · 10:05');
      expect(el.querySelector('.punto')!.classList.contains('gris')).toBe(false);
      expect(el.querySelector('.marca')!.textContent).toBe('Klasifika');
    });

    it('FINALIZADA visible: "Clasificación final", sin punto ni hora', () => {
      crear(sanGranito({ estado: 'FINALIZADA', caducaEn: '2027-06-27T22:00:00Z' }));
      expect(el.querySelector('.estado')!.textContent).toContain('Clasificación final');
      expect(el.querySelector('.punto')).toBeNull();
    });

    it('el QR codifica la direccion de la lista (/p/<codigo>), no la del modo pantalla', () => {
      crear();
      const nombre = el.querySelector('app-qr svg')!.getAttribute('aria-label')!;
      expect(nombre).toContain(`${location.origin}/p/${CODIGO}`);
      expect(nombre).not.toContain('/pantalla');
    });
  });

  describe('carrusel y cortinilla (RF19, RF20, RF21; C1 a C8; D48, D49)', () => {
    it('arranca con la cortinilla de la primera categoria con equipos: categoria y competicion', () => {
      crear();
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Mixta');
      expect(cortinilla()!.querySelector('.cortinilla-competicion')!.textContent).toBe('San Granito 2027');
      expect(filas().length).toBe(0);
    });

    it('recorre el San Granito: 2 s de cortinilla, Mixta 1/2 (12 filas), Mixta 2/2 (3), cortinilla Feminina y Feminina sin indicador', () => {
      crear();
      avanzar(2400);
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
      expect(filas().length).toBe(12);
      avanzar(10000);
      expect(titulo()).toBe('Mixta 2/2');
      expect(filas().length).toBe(3);
      avanzar(10000);
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Feminina');
      avanzar(2400);
      expect(titulo()).toBe('Feminina');
      expect(filas().length).toBe(9);
      avanzar(10000);
      expect(cortinilla()).toBeNull(); // tras Feminina, la ultima, cierra la vuelta el logotipo (D75)
      expect(logo()).not.toBeNull();
      avanzar(2400);
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Mixta');
    });

    it('con animacion la cortinilla dura 2400 ms: 400 de entrada y 2000 a la vista (D52)', () => {
      crear();
      avanzar(2399);
      expect(cortinilla()).not.toBeNull();
      avanzar(1);
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
    });

    it('con "reducir movimiento" la cortinilla dura 2000 ms', () => {
      menos.set(true);
      crear();
      avanzar(1999);
      expect(cortinilla()).not.toBeNull();
      avanzar(1);
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
    });

    it('la cortinilla no cuenta en los 10 s de la pagina y Masculina, vacia, no aparece', () => {
      crear();
      avanzar(2400);
      avanzar(9999);
      expect(titulo()).toBe('Mixta 1/2');
      avanzar(1);
      expect(titulo()).toBe('Mixta 2/2');
      for (let i = 0; i < 6; i++) {
        avanzar(10000);
        avanzar(2400);
        expect(el.textContent).not.toContain('Masculina');
      }
    });

    it('con una sola categoria con equipos, sin cortinilla ni al cargar; sus paginas alternan (C4, C8, D49)', () => {
      crear(
        sanGranito({
          categorias: [sanGranito().categorias[0], { categoriaId: 2, nombre: 'Feminina', equipos: [] }],
        }),
      );
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
      avanzar(10000);
      expect(titulo()).toBe('Mixta 2/2');
      avanzar(10000);
      expect(logo()).not.toBeNull(); // la vuelta se cierra con el logotipo (D75)
      expect(titulo()).toBeNull();
      avanzar(2400);
      expect(logo()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
      expect(cortinilla()).toBeNull();
    });

    it('una sola categoria con una sola pagina: la pantalla se queda fija', () => {
      crear(sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 8) }] }));
      expect(titulo()).toBe('Mixta');
      avanzar(60000);
      expect(titulo()).toBe('Mixta');
      expect(filas().length).toBe(8);
      expect(logo()).toBeNull(); // sin vueltas, el logotipo no sale nunca (D75)
    });

    const mixta8 = () => sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 8) }] });

    it('pantalla fija y una lectura trae mas de una pagina: el carrusel sigue y pasa a la 2/2 como mucho a los 10 s (RF20, D49)', () => {
      crear(mixta8());
      avanzar(10000);
      releer(
        sanGranito({
          categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 15) }],
        }),
      );
      expect(titulo()).toBe('Mixta 1/2');
      avanzar(10000);
      expect(titulo()).toBe('Mixta 2/2');
    });

    it('pantalla fija y otra categoria recibe su primer equipo: aparece su cortinilla como mucho a los 10 s (RF20, D49)', () => {
      crear(mixta8());
      avanzar(10000);
      releer(
        sanGranito({
          categorias: [
            { categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 8) },
            { categoriaId: 2, nombre: 'Feminina', equipos: equipos(200, 2) },
          ],
        }),
      );
      avanzar(10000);
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Feminina');
    });

    it('con la pantalla fija no se repite el fundido: la clase de la animacion no cambia cada 10 s', () => {
      crear(mixta8());
      const lista = () => el.querySelector('ol.filas')!;
      avanzar(1000); // termina la entrada de las filas (RF33)
      const antes = lista().className;
      const primera = filas()[0];
      avanzar(10000);
      avanzar(10000);
      expect(lista().className).toBe(antes);
      expect(filas()[0]).toBe(primera);
    });

    it('la categoria con su primer equipo entra en la siguiente vuelta (D49)', () => {
      crear();
      ir(2400, 10000, 10000, 2400, 1000); // Feminina, a la vista y con la entrada terminada (RF33)
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) =>
            c.categoriaId === 3 ? { ...c, equipos: equipos(300, 2) } : c,
          ),
        }),
      );
      expect(titulo()).toBe('Feminina');
      avanzar(10000);
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Masculina');
    });

    it('si la categoria visible se queda vacia, pasa enseguida a la siguiente con equipos, con cortinilla (D49)', () => {
      crear();
      ir(2400, 10000, 10000, 2400, 1000); // Feminina, con la entrada terminada (RF33)
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) =>
            c.categoriaId === 2 ? { ...c, equipos: [] } : c.categoriaId === 3 ? { ...c, equipos: equipos(300, 2) } : c,
          ),
        }),
      );
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Masculina');
    });

    it('si la categoria visible se queda vacia y solo queda otra con equipos, pasa a ella sin cortinilla (C8)', () => {
      crear();
      ir(2400, 10000, 10000, 2400, 1000); // Feminina, con la entrada terminada (RF33)
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) => (c.categoriaId === 2 ? { ...c, equipos: [] } : c)),
        }),
      );
      expect(cortinilla()).toBeNull();
      expect(logo()).not.toBeNull(); // Feminina era la ultima: el salto cierra la vuelta (D75)
      avanzar(2400);
      expect(titulo()).toBe('Mixta 1/2');
    });

    it('una relectura conserva la pagina en curso y su tiempo (D26)', () => {
      crear();
      ir(2400, 10000); // Mixta 2/2
      avanzar(6000);
      releer(sanGranito());
      expect(titulo()).toBe('Mixta 2/2');
      avanzar(3999);
      expect(titulo()).toBe('Mixta 2/2');
      avanzar(1);
      expect(cortinilla()).not.toBeNull();
    });
  });

  describe('pantalla del logotipo tras cada vuelta (RF34, D75)', () => {
    const marca = () => logo()!.textContent!.replace(/\s+/g, '');
    /** Feminina, la ultima categoria, a 1 ms de acabar su pagina. */
    const hastaUltimaPagina = () => ir(2400, 10000, 10000, 2400, 9999);

    it('tras la ultima pagina de la ultima categoria sale el logotipo y despues la cortinilla de la primera', () => {
      crear();
      hastaUltimaPagina();
      expect(titulo()).toBe('Feminina');
      avanzar(1);
      expect(logo()).not.toBeNull();
      expect(marca()).toBe('Klasifika');
      expect(titulo()).toBeNull();
      expect(filas().length).toBe(0);
      avanzar(2400);
      expect(logo()).toBeNull();
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Mixta');
      avanzar(2400);
      expect(titulo()).toBe('Mixta 1/2');
    });

    it('con animacion dura 2400 ms y no cuenta en los 10 s de la pagina siguiente', () => {
      crear();
      hastaUltimaPagina();
      avanzar(1);
      avanzar(2399);
      expect(logo()).not.toBeNull();
      avanzar(1);
      expect(logo()).toBeNull();
      avanzar(2400); // cortinilla de Mixta
      avanzar(9999);
      expect(titulo()).toBe('Mixta 1/2');
      avanzar(1);
      expect(titulo()).toBe('Mixta 2/2');
    });

    it('lleva su nombre accesible y la clase "animada", y ocupa la zona de las filas, no la del QR', () => {
      crear();
      hastaUltimaPagina();
      avanzar(1);
      const l = logo()!;
      expect(l.getAttribute('role')).toBe('img');
      expect(l.getAttribute('aria-label')).toBe('Klasifika');
      expect(l.classList.contains('animada')).toBe(true);
      expect(el.querySelector('.zona')!.contains(l)).toBe(true);
      expect(el.querySelector('header app-qr')).not.toBeNull();
    });

    it('con "reducir movimiento" se muestra fijo: sin "animada" y 2000 ms', () => {
      menos.set(true);
      crear();
      ir(2000, 10000, 10000, 2000, 10000);
      expect(logo()).not.toBeNull();
      expect(logo()!.classList.contains('animada')).toBe(false);
      avanzar(1999);
      expect(logo()).not.toBeNull();
      avanzar(1);
      expect(logo()).toBeNull();
      expect(cortinilla()).not.toBeNull();
    });

    it('con una sola categoria de dos paginas: pagina 2, logotipo y pagina 1, sin cortinilla', () => {
      crear(sanGranito({ categorias: [sanGranito().categorias[0]] }));
      avanzar(10000);
      expect(titulo()).toBe('Mixta 2/2');
      avanzar(10000);
      expect(logo()).not.toBeNull();
      avanzar(2400);
      expect(logo()).toBeNull();
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
      expect(filas().length).toBe(12);
    });

    it('con una sola categoria y una sola pagina no sale nunca, ni al arrancar', () => {
      crear(sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 8) }] }));
      expect(logo()).toBeNull();
      for (let i = 0; i < 5; i++) {
        avanzar(10000);
        expect(logo()).toBeNull();
      }
    });

    it('al arrancar el carrusel no sale: empieza por la cortinilla', () => {
      crear();
      expect(logo()).toBeNull();
      expect(cortinilla()).not.toBeNull();
    });

    it('al ocultar y volver a mostrar, cortinilla y sin logotipo', () => {
      crear();
      hastaUltimaPagina();
      avanzar(1);
      releer(sanGranito({ oculta: true, categorias: [] }));
      expect(logo()).toBeNull();
      expect(texto()).toBe('A organización ocultou a clasificación');
      releer(sanGranito());
      expect(logo()).toBeNull();
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Mixta');
    });

    it('con la pantalla fija, si una lectura trae una segunda pagina, a los 10 s pasa a ella y despues sale el logotipo', () => {
      crear(sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 8) }] }));
      avanzar(10000);
      releer(sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 15) }] }));
      avanzar(10000);
      expect(titulo()).toBe('Mixta 2/2');
      avanzar(10000);
      expect(logo()).not.toBeNull();
    });

    it('una categoria vacia que recibe su primer equipo mientras se ve el logotipo entra en la vuelta siguiente', () => {
      crear();
      hastaUltimaPagina();
      avanzar(1);
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) =>
            c.categoriaId === 3 ? { ...c, equipos: equipos(300, 2) } : c,
          ),
        }),
      );
      expect(logo()).not.toBeNull(); // el logotipo sigue, sin reiniciarse
      avanzar(2400);
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Mixta');
      ir(2400, 10000, 10000, 2400, 10000); // Mixta 1/2, Mixta 2/2, cortinilla Feminina, Feminina, cortinilla Masculina
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Masculina');
    });

    it('si la categoria visible se queda vacia y el salto cierra la vuelta, sale el logotipo', () => {
      crear();
      ir(2400, 10000, 10000, 2400, 1000); // Feminina con la entrada terminada
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) => (c.categoriaId === 2 ? { ...c, equipos: [] } : c)),
        }),
      );
      expect(logo()).not.toBeNull();
    });

    it('lo que llega durante el logotipo se pinta al mostrar la pagina siguiente, sin animacion (D27)', () => {
      crear();
      hastaUltimaPagina();
      avanzar(1);
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) =>
            c.categoriaId === 1 ? { ...c, equipos: c.equipos.map((e, i) => (i === 0 ? { ...e, puntos: 500 } : e)) } : c,
          ),
        }),
      );
      avanzar(2400); // fin del logotipo: cortinilla de Mixta
      avanzar(2400);
      expect(titulo()).toBe('Mixta 1/2');
      expect(fila(100).querySelector('.numero')!.textContent).toBe('500');
      expect(el.querySelector('.destella')).toBeNull();
    });
  });

  describe('filas por pagina medidas (RF19, RF24; C2, D52)', () => {
    it('1920 x 1080: la zona mide 784 px y caben 12 filas', () => {
      crear(sanGranito(), 784);
      avanzar(2400);
      expect(filas().length).toBe(12);
    });

    it('1280 x 720: la zona mide 424 px y caben 6 filas (Mixta en 3 paginas)', () => {
      crear(sanGranito(), 424);
      avanzar(2400);
      expect(filas().length).toBe(6);
      expect(titulo()).toBe('Mixta 1/3');
    });

    it('al cambiar el tamano vuelve a la primera pagina de la categoria actual, sin cortinilla, y reinicia los 10 s', () => {
      crear();
      ir(2400, 10000); // Mixta 2/2
      avanzar(7000);
      medir(424);
      fixture.detectChanges();
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/3');
      expect(filas().length).toBe(6);
      avanzar(9999);
      expect(titulo()).toBe('Mixta 1/3');
      avanzar(1);
      expect(titulo()).toBe('Mixta 2/3');
    });

    it('entrar en pantalla completa tambien vuelve a la primera pagina, sin cortinilla', () => {
      crear();
      ir(2400, 10000); // Mixta 2/2
      document.dispatchEvent(new Event('fullscreenchange'));
      fixture.detectChanges();
      expect(cortinilla()).toBeNull();
      expect(titulo()).toBe('Mixta 1/2');
    });

    it('la primera medida no se salta la cortinilla de arranque', () => {
      crear(sanGranito(), 424);
      expect(cortinilla()).not.toBeNull();
    });

    it('al destruir se deja de observar el tamano', () => {
      crear();
      fixture.destroy();
      expect(desconectar).toHaveBeenCalled();
    });
  });

  describe('filas (RF19, D23, D53, PA3)', () => {
    it('posicion ("1.º", igual si empata), nombre y puntos con "pts", sin la palabra "Empate"', () => {
      const cats = [
        {
          categoriaId: 1,
          nombre: 'Mixta',
          equipos: [
            { equipoId: 1, nombre: 'Rocainómanas', posicion: 1, empate: true, puntos: 61 },
            { equipoId: 2, nombre: 'As Xabarinas da Rocha', posicion: 1, empate: true, puntos: 61 },
            { equipoId: 3, nombre: 'Croquis', posicion: 3, empate: false, puntos: 40 },
          ],
        },
      ];
      crear(sanGranito({ categorias: cats }));
      expect(fila(1).querySelector('.posicion')!.textContent).toBe('1.º');
      expect(fila(2).querySelector('.posicion')!.textContent).toBe('1.º');
      expect(fila(3).querySelector('.posicion')!.textContent).toBe('3.º');
      expect(fila(1).querySelector('.nombre')!.textContent).toBe('Rocainómanas');
      expect(fila(1).textContent).toContain('61 pts');
      expect(el.textContent).not.toContain('Empate');
      expect(fila(1).querySelector('.empate')).toBeNull();
    });

    it('la posicion empatada lleva aria-label "1.º, empate"; la no empatada, ninguno; y la fila no tiene elemento de empate', () => {
      const cats = [
        {
          categoriaId: 1,
          nombre: 'Mixta',
          equipos: [
            { equipoId: 1, nombre: 'Rocainómanas', posicion: 1, empate: true, puntos: 61 },
            { equipoId: 2, nombre: 'As Xabarinas da Rocha', posicion: 1, empate: true, puntos: 61 },
            { equipoId: 3, nombre: 'Croquis', posicion: 3, empate: false, puntos: 40 },
          ],
        },
      ];
      crear(sanGranito({ categorias: cats }));
      const clases = Array.from(fila(1).children).map((c) => c.className.split(' ')[0]);
      expect(clases).toEqual(['posicion', 'nombre', 'puntos']);
      expect(fila(1).querySelector('.posicion')!.getAttribute('aria-label')).toBe('1.º, empate');
      expect(fila(2).querySelector('.posicion')!.getAttribute('aria-label')).toBe('1.º, empate');
      expect(fila(3).querySelector('.posicion')!.hasAttribute('aria-label')).toBe(false);
    });

    const podio = (id: number) =>
      ['podio-1', 'podio-2', 'podio-3'].filter((c) => fila(id).classList.contains(c));

    it('podio: oro, plata y bronce en 1.º, 2.º y 3.º con puntos, y nada en el 4.º', () => {
      const cats = [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(1, 4, 100) }];
      crear(sanGranito({ categorias: cats }));
      expect(podio(1)).toEqual(['podio-1']);
      expect(podio(2)).toEqual(['podio-2']);
      expect(podio(3)).toEqual(['podio-3']);
      expect(podio(4)).toEqual([]);
    });

    it('podio: los dos empatados en el 2.º llevan los dos podio-2, y el siguiente (4.º) ninguno', () => {
      const cats = [
        {
          categoriaId: 1,
          nombre: 'Mixta',
          equipos: [
            { equipoId: 1, nombre: 'A', posicion: 1, empate: false, puntos: 80 },
            { equipoId: 2, nombre: 'B', posicion: 2, empate: true, puntos: 61 },
            { equipoId: 3, nombre: 'C', posicion: 2, empate: true, puntos: 61 },
            { equipoId: 4, nombre: 'D', posicion: 4, empate: false, puntos: 40 },
          ],
        },
      ];
      crear(sanGranito({ categorias: cats }));
      expect(podio(1)).toEqual(['podio-1']);
      expect(podio(2)).toEqual(['podio-2']);
      expect(podio(3)).toEqual(['podio-2']);
      expect(podio(4)).toEqual([]);
    });

    it('podio: con 0 puntos no hay color, ni en el 1.º ni en el 3.º', () => {
      const ceros = [
        { equipoId: 1, nombre: 'A', posicion: 1, empate: true, puntos: 0 },
        { equipoId: 2, nombre: 'B', posicion: 1, empate: true, puntos: 0 },
        { equipoId: 3, nombre: 'C', posicion: 3, empate: false, puntos: 0 },
      ];
      crear(sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: ceros }] }));
      expect(el.querySelector('.podio-1, .podio-2, .podio-3')).toBeNull();
      expect(el.querySelector('.posicion.primero')).toBeNull();
    });

    it('"Síguea no teu móbil" va entero en un solo elemento, sin ancho maximo y sin partir la linea', () => {
      crear();
      const texto = el.querySelector('.siguea > span') as HTMLElement;
      expect(texto.textContent).toBe('Síguea no teu móbil');
      const estilo = getComputedStyle(texto);
      expect(estilo.maxWidth).not.toBe('150px');
      expect(estilo.whiteSpace).toBe('nowrap');
    });
  });

  describe('cambios de estado (D48)', () => {
    it('al ocultar: texto en grande sin carrusel ni punto; al volver a mostrar, cortinilla', () => {
      crear();
      avanzar(2400);
      releer(sanGranito({ oculta: true, categorias: [] }));
      expect(texto()).toBe('A organización ocultou a clasificación');
      expect(el.querySelector('.punto')).toBeNull();
      expect(filas().length).toBe(0);
      avanzar(30000);
      expect(texto()).toBe('A organización ocultou a clasificación');
      releer(sanGranito());
      expect(cortinilla()!.querySelector('.cortinilla-categoria')!.textContent).toBe('Mixta');
    });

    it('al pasar de EN_CURSO a "Clasificación final" vuelve a arrancar con cortinilla', () => {
      crear();
      avanzar(2400);
      expect(titulo()).toBe('Mixta 1/2');
      releer(sanGranito({ estado: 'FINALIZADA', caducaEn: '2027-06-27T22:00:00Z' }));
      expect(cortinilla()).not.toBeNull();
      expect(el.querySelector('.estado')!.textContent).toContain('Clasificación final');
    });

    it('antes de empezar -> EN_CURSO: cortinilla de la primera categoria con equipos', () => {
      crear(clasificacionPublicaPrueba({ estado: 'INSCRIPCION_ABIERTA', categorias: [] }));
      expect(cortinilla()).toBeNull();
      releer(sanGranito());
      expect(cortinilla()).not.toBeNull();
    });
  });

  describe('animaciones de nivel 1 (RF22, RF23, RF29; D26, D27, D28, D53)', () => {
    /** Mixta con Rocainómanas (equipo 103) 4.º con 48 pts; tras registrar, 2.º con 58. */
    const mixta = (puntos: [number, number, number, number]) => {
      const [a, b, c, d] = puntos;
      const orden = [
        { equipoId: 101, nombre: 'Gatas', puntos: a },
        { equipoId: 102, nombre: 'Xabarinas', puntos: b },
        { equipoId: 103, nombre: 'Rocainómanas', puntos: d },
        { equipoId: 104, nombre: 'Croquis', puntos: c },
      ].sort((x, y) => y.puntos - x.puntos);
      return sanGranito({
        categorias: [
          {
            categoriaId: 1,
            nombre: 'Mixta',
            equipos: orden.map((e, i) => ({ ...e, posicion: i + 1, empate: false })),
          },
        ],
      });
    };

    it('solo el que cambio sus puntos destella y cuenta; los que baja solo se deslizan', () => {
      crear(mixta([70, 60, 30, 48]));
      avanzar(1000); // termina la entrada de las filas (RF33)
      expect(fila(103).querySelector('.numero')!.textContent).toBe('48');
      releer(mixta([70, 60, 30, 58]));
      expect(fila(103).classList.contains('destella')).toBe(true);
      expect(fila(102).classList.contains('destella')).toBe(false);
      expect(fila(104).classList.contains('destella')).toBe(false);
      // Empieza en el valor anterior y cuenta hasta el nuevo
      expect(fila(103).querySelector('.numero')!.textContent).toBe('48');
      avanzar(400);
      const enMedio = Number(fila(103).querySelector('.numero')!.textContent);
      expect(enMedio).toBeGreaterThan(48);
      expect(enMedio).toBeLessThan(58);
      avanzar(600);
      expect(fila(103).querySelector('.numero')!.textContent).toBe('58');
      // El destello dura 2 s
      avanzar(1100);
      expect(fila(103).classList.contains('destella')).toBe(false);
    });

    it('los datos finales son siempre los del servidor aunque llegue otro cambio durante la cuenta (RF29)', () => {
      crear(mixta([70, 60, 30, 48]));
      avanzar(1000); // termina la entrada de las filas (RF33)
      releer(mixta([70, 60, 30, 58]));
      avanzar(300);
      releer(mixta([70, 60, 30, 63]));
      avanzar(2400);
      expect(fila(103).querySelector('.numero')!.textContent).toBe('63');
      expect(fila(103).textContent).toContain('63 pts');
    });

    it('con "reducir movimiento" no hay destello, cuenta ni fundidos: el valor nuevo aparece directamente (RF23)', () => {
      menos.set(true);
      crear(mixta([70, 60, 30, 48]));
      expect(el.querySelector('.cortinilla.animada')).toBeNull();
      avanzar(0);
      releer(mixta([70, 60, 30, 58]));
      expect(fila(103).classList.contains('destella')).toBe(false);
      expect(fila(103).querySelector('.numero')!.textContent).toBe('58');
      expect(el.querySelector('.animada')).toBeNull();
      expect(el.querySelector('.entra')).toBeNull();
    });

    it('sin "reducir movimiento", la cortinilla lleva su transicion y las filas su entrada (RF33)', () => {
      crear(sanGranito());
      expect(el.querySelector('.cortinilla.animada')).not.toBeNull();
      avanzar(2400);
      expect(el.querySelector('ol.filas.entrada')).not.toBeNull();
      expect(el.querySelector('ol.filas.animada')).toBeNull(); // el fundido de la pagina entera sale (D74)
    });

    it('un cambio durante la cortinilla se pinta sin animacion al mostrarse (D27)', () => {
      crear();
      ir(2400, 10000, 10000); // cortinilla de Feminina
      expect(cortinilla()).not.toBeNull();
      releer(
        sanGranito({
          categorias: sanGranito().categorias.map((c) =>
            c.categoriaId === 2 ? { ...c, equipos: c.equipos.map((e, i) => (i === 0 ? { ...e, puntos: 500 } : e)) } : c,
          ),
        }),
      );
      avanzar(2400);
      expect(titulo()).toBe('Feminina');
      expect(fila(200).querySelector('.numero')!.textContent).toBe('500');
      expect(el.querySelector('.destella')).toBeNull();
    });

    it('un cambio en otra categoria que no se ve no anima nada (D27)', () => {
      crear();
      avanzar(2400); // Mixta 1/2
      const feminina = (puntos: number) =>
        sanGranito({
          categorias: sanGranito().categorias.map((c) =>
            c.categoriaId === 2 ? { ...c, equipos: c.equipos.map((e, i) => (i === 0 ? { ...e, puntos } : e)) } : c,
          ),
        });
      releer(feminina(500));
      expect(el.querySelector('.destella')).toBeNull();
      ir(10000, 10000, 2400); // Feminina ya con el dato nuevo
      expect(fila(200).querySelector('.numero')!.textContent).toBe('500');
      expect(el.querySelector('.destella')).toBeNull();
    });

    it('una fila que entra en la pagina visible lo hace con un fundido', () => {
      crear(mixta([70, 60, 30, 48]));
      avanzar(1000); // termina la entrada de las filas (RF33)
      const con5 = mixta([70, 60, 30, 48]);
      con5.categorias[0].equipos.push({
        equipoId: 105,
        nombre: 'Nueva',
        posicion: 5,
        empate: false,
        puntos: 5,
      });
      releer(con5);
      expect(fila(105).classList.contains('entra')).toBe(true);
      expect(fila(101).classList.contains('entra')).toBe(false);
      avanzar(400);
      expect(fila(105).classList.contains('entra')).toBe(false);
    });

    describe('entrada de las filas una tras otra (RF33, D74)', () => {
      const mixta8 = () => sanGranito({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: equipos(100, 8) }] });
      const indices = () => filas().map((f) => f.style.getPropertyValue('--i'));
      const lista = () => el.querySelector('ol.filas')!;

      it('tras la cortinilla las 12 filas de Mixta 1/2 llevan la clase "entrada" y su --i (0 a 11)', () => {
        crear();
        expect(lista()).toBeNull();
        avanzar(2400);
        expect(lista().classList.contains('entrada')).toBe(true);
        expect(indices()).toEqual(Array.from({ length: 12 }, (_, i) => String(i)));
        expect(filas()[0].dataset['equipo']).toBe('100'); // empieza por la 1.ª posicion
      });

      it('la entrada de 12 filas dura 960 ms (menos de 1 s) y despues la clase se quita', () => {
        crear();
        avanzar(2400);
        avanzar(959);
        expect(lista().classList.contains('entrada')).toBe(true);
        avanzar(1);
        expect(lista().classList.contains('entrada')).toBe(false);
      });

      it('en cada cambio de pagina entra otra vez, con filas nuevas (Mixta 2/2: --i 0, 1, 2)', () => {
        crear();
        avanzar(2400);
        avanzar(1000);
        const primera = filas()[0];
        avanzar(9000); // los 10 s de la pagina cuentan desde que se muestra: la entrada va dentro
        expect(titulo()).toBe('Mixta 2/2');
        expect(lista().classList.contains('entrada')).toBe(true);
        expect(indices()).toEqual(['0', '1', '2']);
        expect(filas()[0]).not.toBe(primera);
        avanzar(3 * 60 + 300 - 60);
        expect(lista().classList.contains('entrada')).toBe(false);
      });

      it('con una sola categoria (sin cortinilla) entra al cargar y la pagina no se repite despues', () => {
        crear(mixta8());
        expect(lista().classList.contains('entrada')).toBe(true);
        expect(indices().length).toBe(8);
        avanzar(10000);
        expect(lista().classList.contains('entrada')).toBe(false);
      });

      it('tras repaginar (cambio de tamano) vuelven a entrar desde la primera fila', () => {
        crear();
        avanzar(2400);
        avanzar(1000);
        medir(424); // 6 filas por pagina
        fixture.detectChanges();
        expect(titulo()).toBe('Mixta 1/3');
        expect(lista().classList.contains('entrada')).toBe(true);
        expect(indices()).toEqual(['0', '1', '2', '3', '4', '5']);
        avanzar(5 * 60 + 300);
        expect(lista().classList.contains('entrada')).toBe(false);
      });

      it('la pantalla fija no repite la entrada cada 10 s', () => {
        crear(mixta8());
        avanzar(1000);
        const primera = filas()[0];
        for (let i = 0; i < 3; i++) {
          avanzar(10000);
          expect(lista().classList.contains('entrada')).toBe(false);
          expect(filas()[0]).toBe(primera);
        }
      });

      it('una relectura con la pagina a la vista no vuelve a poner "entrada": solo anima lo que cambia', () => {
        crear(mixta([70, 60, 30, 48]));
        avanzar(1000);
        const gatas = fila(101);
        releer(mixta([70, 60, 30, 58]));
        expect(lista().classList.contains('entrada')).toBe(false);
        expect(fila(101)).toBe(gatas);
        expect(fila(103).classList.contains('destella')).toBe(true);
        expect(fila(101).classList.contains('destella')).toBe(false);
      });

      it('una relectura durante la entrada se guarda y se aplica al terminar, con sus animaciones', () => {
        crear(mixta([70, 60, 30, 48])); // 4 filas: la entrada dura 480 ms
        avanzar(100);
        releer(mixta([70, 60, 30, 58]));
        expect(fila(103).querySelector('.numero')!.textContent).toBe('48');
        expect(fila(103).classList.contains('destella')).toBe(false);
        avanzar(380);
        expect(lista().classList.contains('entrada')).toBe(false);
        expect(fila(103).classList.contains('destella')).toBe(true);
        avanzar(1000);
        expect(fila(103).querySelector('.numero')!.textContent).toBe('58');
      });

      it('si llegan varias durante la entrada, se aplica solo la ultima', () => {
        crear(mixta([70, 60, 30, 48]));
        avanzar(100);
        releer(mixta([70, 60, 30, 58]));
        releer(mixta([70, 60, 30, 63]));
        expect(fila(103).querySelector('.numero')!.textContent).toBe('48');
        avanzar(400);
        avanzar(1500);
        expect(fila(103).querySelector('.numero')!.textContent).toBe('63');
      });

      it('con "reducir movimiento" no hay entrada ni espera: la pagina aparece entera de golpe (RF23)', () => {
        menos.set(true);
        crear();
        avanzar(2000);
        expect(titulo()).toBe('Mixta 1/2');
        expect(filas().length).toBe(12);
        expect(el.querySelector('.entrada')).toBeNull();
        avanzar(10000);
        expect(el.querySelector('.entrada')).toBeNull();
      });
    });
  });

  describe('controles (RF18; D20, D64)', () => {
    const controles = () => el.querySelector('.controles')!;
    const ocultos = () => controles().classList.contains('ocultos');

    it('visibles al abrir y ocultos, con el cursor, a los 3 s sin tocar nada', () => {
      crear();
      expect(ocultos()).toBe(false);
      avanzar(2999);
      expect(ocultos()).toBe(false);
      avanzar(1);
      expect(ocultos()).toBe(true);
      expect(el.classList.contains('sin-cursor')).toBe(true);
    });

    it('vuelven al mover el raton o al tocar la pantalla y se ocultan otra vez a los 3 s', () => {
      crear();
      avanzar(3000);
      el.dispatchEvent(new Event('pointermove'));
      fixture.detectChanges();
      expect(ocultos()).toBe(false);
      expect(el.classList.contains('sin-cursor')).toBe(false);
      avanzar(3000);
      expect(ocultos()).toBe(true);
      el.dispatchEvent(new Event('touchstart'));
      fixture.detectChanges();
      expect(ocultos()).toBe(false);
    });

    it('moverse reinicia los 3 s', () => {
      crear();
      avanzar(2400);
      el.dispatchEvent(new Event('pointermove'));
      avanzar(2400);
      expect(ocultos()).toBe(false);
      avanzar(1000);
      expect(ocultos()).toBe(true);
    });

    it('"Pantalla completa" llama a requestFullscreen y pasa a "Saír de pantalla completa"', () => {
      crear();
      const pedir = vi.fn().mockResolvedValue(undefined);
      document.documentElement.requestFullscreen = pedir;
      const boton = controles().querySelector('button')!;
      expect(boton.textContent!.trim()).toBe('Pantalla completa');
      boton.click();
      expect(pedir).toHaveBeenCalledTimes(1);
      Object.defineProperty(document, 'fullscreenElement', {
        configurable: true,
        value: document.documentElement,
      });
      try {
        document.dispatchEvent(new Event('fullscreenchange'));
        fixture.detectChanges();
        expect(boton.textContent!.trim()).toBe('Saír de pantalla completa');
      } finally {
        Object.defineProperty(document, 'fullscreenElement', { configurable: true, value: null });
      }
    });

    it('si el navegador no tiene pantalla completa, el boton no falla', () => {
      crear();
      (document.documentElement as { requestFullscreen?: unknown }).requestFullscreen = undefined;
      expect(() => controles().querySelector('button')!.click()).not.toThrow();
    });

    it('los controles son solo "Pantalla completa": sin "Saír do modo pantalla" (RF11, D73)', () => {
      crear();
      expect(controles().querySelectorAll('button').length).toBe(1);
      expect(controles().querySelector('a')).toBeNull();
      expect(controles().textContent).not.toContain('Saír do modo pantalla');
    });
  });

  describe('pantalla encendida y no indexar (RF18, D29, D30)', () => {
    it('pide el bloqueo al abrir y otra vez al volver a estar visible la pestana', async () => {
      crear();
      await vi.advanceTimersByTimeAsync(0);
      expect(pedirBloqueo).toHaveBeenCalledTimes(1);
      document.dispatchEvent(new Event('visibilitychange'));
      await vi.advanceTimersByTimeAsync(0);
      expect(pedirBloqueo).toHaveBeenCalledTimes(2);
    });

    it('lo suelta al destruir la pantalla', async () => {
      crear();
      await vi.advanceTimersByTimeAsync(0);
      fixture.destroy();
      expect(liberar).toHaveBeenCalled();
    });

    it('sin bloqueo disponible o si falla, la pantalla funciona igual', async () => {
      pedirBloqueo.mockReturnValueOnce(undefined);
      crear();
      await vi.advanceTimersByTimeAsync(0);
      pedirBloqueo.mockRejectedValueOnce(new Error('denegado'));
      document.dispatchEvent(new Event('visibilitychange'));
      await vi.advanceTimersByTimeAsync(0);
      expect(cortinilla()).not.toBeNull();
    });

    it('lleva <meta name="robots" content="noindex"> y la quita al destruirse', () => {
      crear();
      expect(document.head.querySelector('meta[name="robots"][content="noindex"]')).not.toBeNull();
      fixture.destroy();
      expect(document.head.querySelector('meta[name="robots"]')).toBeNull();
    });

    it('al destruir se paran todos los temporizadores', () => {
      crear();
      avanzar(2400);
      fixture.destroy();
      expect(vi.getTimerCount()).toBe(0);
    });
  });
});
