import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ClasificacionParticipante } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { participanteInterceptor } from '../../core/participante/participante.interceptor';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import {
  bienvenidaIndividualPrueba,
  bienvenidaPrueba,
  clasificacionParticipantePrueba,
} from '../../testing/datos-prueba';
import { ClasificacionParticipanteComponent } from './clasificacion-participante.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteFalso } from '../../testing/directo-participante.falso';
import { DirectoParticipanteService } from './directo-participante.service';

describe('ClasificacionParticipanteComponent (RF6 a RF9)', () => {
  let fixture: ComponentFixture<ClasificacionParticipanteComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let contexto: ContextoParticipanteService;

  const URL = '/api/participante/clasificacion';
  const directo = () => TestBed.inject(DirectoParticipanteService) as unknown as DirectoParticipanteFalso;
  const filas = () => Array.from(el.querySelectorAll<HTMLElement>('li.fila'));
  const botones = () => Array.from(el.querySelectorAll<HTMLButtonElement>('[role="group"] button'));

  function crear(individual = false): void {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: individual ? bienvenidaIndividualPrueba() : bienvenidaPrueba(),
    });
    contexto = TestBed.inject(ContextoParticipanteService);
    fixture = TestBed.createComponent(ClasificacionParticipanteComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
  }

  function cargar(
    datos: ClasificacionParticipante = clasificacionParticipantePrueba(),
    individual = false,
  ): void {
    crear(individual);
    httpMock.expectOne(URL).flush(datos);
    fixture.detectChanges();
  }

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        ContextoParticipanteService,
        { provide: DirectoParticipanteService, useClass: DirectoParticipanteFalso },
        provideRouter([]),
        provideHttpClient(withInterceptors([participanteInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('en EN_CURSO el título es "Clasificación en directo" (D22)', () => {
    cargar();
    expect(el.querySelector('h1')!.textContent).toContain('Clasificación en directo');
  });

  it('en FINALIZADA publicada, "Clasificación final"', () => {
    cargar(clasificacionParticipantePrueba({ estadoCompeticion: 'FINALIZADA' }));
    expect(el.querySelector('h1')!.textContent).toContain('Clasificación final');
  });

  it('abre la categoría propia, con una fila por equipo, posición ("1.º", igual si empata) y puntos', () => {
    cargar();
    expect(filas().length).toBe(3);
    expect(filas()[0].textContent).toContain('1.º');
    expect(filas()[0].textContent).toContain('Rocainómanas');
    expect(filas()[0].textContent).toContain('23 pts');
    expect(filas()[1].textContent).toContain('1.º');
    expect(filas()[0].textContent).not.toContain('Empate');
    expect(filas()[2].textContent).toContain('3.º');
    expect(filas()[2].textContent).not.toContain('=');
    expect(filas()[2].textContent).toContain('0 pts'); // Os do Morrazo, nadie dentro
  });

  it('la posición empatada lleva aria-label "1.º, empate" y no hay palabra "Empate" en la fila', () => {
    cargar();
    const otra = Array.from(filas()[1].children).map((c) => c.textContent!.trim());
    expect(otra).toEqual(['1.º', 'As Xabarinas', '23 pts']);
    expect(filas()[1].querySelector('.posicion')!.getAttribute('aria-label')).toBe('1.º, empate');
  });

  it('la fila propia lleva la clase fila-propia, "Vós" y un nombre accesible; las otras, nada de eso', () => {
    cargar();
    expect(filas()[0].classList.contains('fila-propia')).toBe(true);
    expect(filas()[0].textContent).toContain('Vós');
    expect(filas()[0].getAttribute('aria-label')).toBe('Rocainómanas, Vós');
    expect(filas()[1].classList.contains('fila-propia')).toBe(false);
    expect(filas()[1].textContent).not.toContain('Vós');
    expect(filas()[1].getAttribute('aria-label')).toBeNull();
  });

  it('en individual la fila propia lleva "Ti" y no hay selector con una sola categoría', () => {
    cargar(
      clasificacionParticipantePrueba({
        categorias: [
          {
            categoriaId: 1,
            nombre: 'Mixta',
            equipos: [
              { equipoId: 100, nombre: 'Lucía', posicion: 1, empate: false, puntos: 10 },
              { equipoId: 101, nombre: 'Brais', posicion: 2, empate: false, puntos: 5 },
            ],
          },
        ],
      }),
      true,
    );
    expect(filas()[0].textContent).toContain('Ti');
    expect(filas()[0].textContent).not.toContain('Vós');
    expect(el.querySelector('[role="group"]')).toBeNull();
  });

  it('ninguna fila es pulsable (RF8)', () => {
    cargar();
    expect(el.querySelectorAll('li.fila button, li.fila a, li.fila [tabindex]').length).toBe(0);
  });

  it('el selector tiene un botón por categoría con aria-pressed y cambia sin pedir nada al servidor (RF6)', () => {
    cargar();
    expect(botones().map((b) => b.textContent!.trim())).toEqual(['Mixta', 'Feminina']);
    expect(botones().map((b) => b.getAttribute('aria-pressed'))).toEqual(['true', 'false']);
    botones()[1].click();
    fixture.detectChanges();
    expect(botones().map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true']);
    expect(filas().length).toBe(1);
    expect(filas()[0].textContent).toContain('Gatas do Granito');
    expect(filas()[0].classList.contains('fila-propia')).toBe(false);
    httpMock.expectNone(URL);
  });

  it('con la clasificación oculta, el texto por estado y nada más (RF9)', () => {
    cargar(clasificacionParticipantePrueba({ oculta: true, equipoId: null, categoriaId: null, categorias: [] }));
    expect(el.textContent).toContain('A organización ocultou a clasificación');
    expect(el.querySelector('li.fila')).toBeNull();
    expect(el.querySelector('[role="group"]')).toBeNull();
  });

  it('oculta en FINALIZADA: "A clasificación final publicarase na entrega de premios"', () => {
    cargar(
      clasificacionParticipantePrueba({
        estadoCompeticion: 'FINALIZADA',
        oculta: true,
        equipoId: null,
        categoriaId: null,
        categorias: [],
      }),
    );
    expect(el.textContent).toContain('A clasificación final publicarase na entrega de premios');
  });

  it('una categoría sin equipos muestra el texto de vacía', () => {
    cargar(clasificacionParticipantePrueba({ categorias: [{ categoriaId: 1, nombre: 'Mixta', equipos: [] }] }));
    expect(el.textContent).toContain('Aínda non hai ningún equipo nesta categoría.');
  });

  it('cada lectura informa al contexto del estado y de la visibilidad', () => {
    cargar();
    expect(contexto.estado()).toBe('EN_CURSO');
    expect(contexto.oculta()).toBe(false);
  });

  it('muestra el aviso pendiente de otra pantalla (RF16) una sola vez', () => {
    TestBed.inject(AvisoService).poner('erro.RESULTADOS_CERRADOS');
    cargar();
    expect(el.querySelector('.aviso-atencion')!.textContent).toContain('competición');
    expect(TestBed.inject(AvisoService).pendiente()).toBeNull();
  });

  it('RESULTADOS_CERRADOS vuelve a la bienvenida sin aviso (D69)', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    crear();
    httpMock.expectOne(URL).flush({ codigos: ['RESULTADOS_CERRADOS'] }, { status: 409, statusText: 'Conflict' });
    expect(navegar).toHaveBeenCalledWith(['/participante'], { replaceUrl: true });
    expect(TestBed.inject(AvisoService).pendiente()).toBeNull();
  });

  it('SESION_FINALIZADA lleva a la pantalla de competición rematada', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    crear();
    httpMock.expectOne(URL).flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(navegar).toHaveBeenCalledWith(['/participante/competicion-rematada']);
  });

  it('relee con cualquier tipo, incluido "competicion" y "visibilidad" (RF11)', () => {
    cargar();
    for (const tipo of ['competicion', 'visibilidad', 'equipo', 'sondeo'] as const) {
      directo().avisar(tipo);
      TestBed.tick();
      httpMock.expectOne(URL).flush(clasificacionParticipantePrueba());
    }
    expect(directo().lecturaOk).toHaveBeenCalledTimes(5);
  });

  it('una relectura conserva la categoría elegida a mano (RF12)', () => {
    cargar();
    botones()[1].click();
    fixture.detectChanges();
    directo().avisar('competicion');
    TestBed.tick();
    httpMock.expectOne(URL).flush(clasificacionParticipantePrueba());
    fixture.detectChanges();
    expect(botones()[1].getAttribute('aria-pressed')).toBe('true');
    expect(filas().length).toBe(1);
  });

  it('si cambia la categoría propia salta a la nueva aunque hubiera una elegida (D54)', () => {
    cargar();
    botones()[0].click();
    fixture.detectChanges();
    directo().avisar('equipo');
    TestBed.tick();
    httpMock.expectOne(URL).flush(clasificacionParticipantePrueba({ categoriaId: 2 }));
    fixture.detectChanges();
    expect(botones()[1].getAttribute('aria-pressed')).toBe('true');
    expect(filas().length).toBe(1);
  });

  it('con "Clasificación" abierta, EN_CURSO -> FINALIZADA oculta: la relectura muestra el texto de FINALIZADA (RF16, RF9)', () => {
    cargar();
    expect(el.querySelector('h1')!.textContent).toContain('Clasificación en directo');
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock
      .expectOne(URL)
      .flush(
        clasificacionParticipantePrueba({
          estadoCompeticion: 'FINALIZADA',
          oculta: true,
          equipoId: null,
          categoriaId: null,
          categorias: [],
        }),
      );
    fixture.detectChanges();
    expect(el.textContent).toContain('A clasificación final publicarase na entrega de premios');
    expect(el.querySelector('li.fila')).toBeNull();
    expect(directo().detener).not.toHaveBeenCalled();
  });

  it('con "Clasificación" abierta, EN_CURSO -> FINALIZADA publicada: la relectura muestra "Clasificación final" y cierra el canal (RF16, D38)', () => {
    cargar();
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).flush(clasificacionParticipantePrueba({ estadoCompeticion: 'FINALIZADA', oculta: false }));
    fixture.detectChanges();
    expect(el.querySelector('h1')!.textContent).toContain('Clasificación final');
    expect(filas().length).toBe(3);
    expect(directo().detener).toHaveBeenCalled();
  });

  it('al ocultarse y volver a mostrarse conserva la categoría elegida (RF11)', () => {
    cargar();
    botones()[1].click();
    fixture.detectChanges();
    directo().avisar('visibilidad');
    TestBed.tick();
    httpMock
      .expectOne(URL)
      .flush(clasificacionParticipantePrueba({ oculta: true, equipoId: null, categoriaId: null, categorias: [] }));
    fixture.detectChanges();
    expect(el.querySelector('li.fila')).toBeNull();
    directo().avisar('visibilidad');
    TestBed.tick();
    httpMock.expectOne(URL).flush(clasificacionParticipantePrueba());
    fixture.detectChanges();
    expect(botones()[1].getAttribute('aria-pressed')).toBe('true');
    expect(filas().length).toBe(1);
  });

  it('FINALIZADA publicada detiene el canal (D38)', () => {
    cargar(clasificacionParticipantePrueba({ estadoCompeticion: 'FINALIZADA', oculta: false }));
    expect(directo().detener).toHaveBeenCalled();
  });

  it('FINALIZADA oculta no detiene el canal', () => {
    cargar(clasificacionParticipantePrueba({ estadoCompeticion: 'FINALIZADA', oculta: true }));
    expect(directo().detener).not.toHaveBeenCalled();
  });

  it('sin red en una relectura avisa con lecturaFallida(true) y mantiene la lista', () => {
    cargar();
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(directo().lecturaFallida).toHaveBeenCalledWith(true);
    expect(filas().length).toBe(3);
  });

  it('un fallo con respuesta del servidor avisa con lecturaFallida(false)', () => {
    cargar();
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).flush({ codigos: ['ERROR_INTERNO'] }, { status: 500, statusText: 'Server Error' });
    expect(directo().lecturaFallida).toHaveBeenCalledWith(false);
  });

  it('con sinConexion muestra la línea "Sen conexión…" con role status (RF30, D20)', () => {
    cargar();
    expect(el.querySelector('.sen-conexion')).toBeNull();
    directo().sinConexion.set(true);
    fixture.detectChanges();
    const l = el.querySelector('.sen-conexion')!;
    expect(l.getAttribute('role')).toBe('status');
    expect(l.textContent!.trim()).toBe('Sen conexión. A clasificación pode non estar ao día.');
    directo().sinConexion.set(false);
    fixture.detectChanges();
    expect(el.querySelector('.sen-conexion')).toBeNull();
  });
});
