import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ResultadosParticipanteDto } from '../../core/api/modelos';
import { GL } from '../../core/i18n/gl';
import { participanteInterceptor } from '../../core/participante/participante.interceptor';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import {
  bienvenidaIndividualPrueba,
  bienvenidaPrueba,
  resultadosParticipantePrueba,
} from '../../testing/datos-prueba';
import { PuntosComponent } from './puntos.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteFalso } from '../../testing/directo-participante.falso';
import { DirectoParticipanteService } from './directo-participante.service';

describe('PuntosComponent', () => {
  let fixture: ComponentFixture<PuntosComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;

  const URL = '/api/participante/resultados';
  const directo = () => TestBed.inject(DirectoParticipanteService) as unknown as DirectoParticipanteFalso;
  const seccion = (participanteId: number) => el.querySelector(`[data-integrante="${participanteId}"]`)!;
  const texto = (participanteId: number, selector: string) =>
    seccion(participanteId).querySelector(selector)?.textContent?.trim() ?? null;
  /** Etiqueta de una prueba (el segundo elemento de su fila; los bloques y las vías tienen ids distintos). */
  const puntos = (participanteId: number, pruebaId: number) =>
    texto(participanteId, `li[data-prueba="${pruebaId}"] .etiqueta`);

  function cargar(datos: ResultadosParticipanteDto = resultadosParticipantePrueba(), individual = false): void {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: individual ? bienvenidaIndividualPrueba() : bienvenidaPrueba(),
    });
    fixture = TestBed.createComponent(PuntosComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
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

  it('muestra por persona "+N pts" / "Sen facer" / "Sen rexistrar", los subtotales y el total sin signo (RF20)', () => {
    cargar();
    expect(seccion(1000).querySelector('h2')!.textContent).toBe('Lucía');
    expect(puntos(1000, 11)).toBe('+10 pts'); // B1
    expect(puntos(1000, 12)).toBe('Sen facer'); // B2 sin registrar
    expect(puntos(1000, 21)).toBe('+0 pts'); // V1 "Sen zona": hecha, vale 0
    expect(puntos(1000, 22)).toBe('Sen rexistrar'); // V2 sin registrar
    expect(texto(1000, 'li[data-prueba="11"] .etiqueta.hecha')).toBe('+10 pts');
    expect(texto(1000, 'li[data-prueba="12"] .etiqueta.pendente')).toBe('Sen facer');
    expect(texto(1000, 'li[data-prueba="21"] .etiqueta.hecha')).toBe('+0 pts');
    expect(texto(1000, '.subtotal-bloques .etiqueta.total')).toBe('10 pts');
    expect(texto(1000, '.subtotal-vias .etiqueta.total')).toBe('0 pts');
    expect(texto(1000, '.total .etiqueta.total')).toBe('10 pts');

    expect(seccion(1001).querySelector('h2')!.textContent).toBe('Marta');
    expect(puntos(1001, 11)).toBe('+8 pts');
    expect(puntos(1001, 21)).toBe('+5 pts');
    expect(texto(1001, '.subtotal-bloques .etiqueta.total')).toBe('8 pts');
    expect(texto(1001, '.subtotal-vias .etiqueta.total')).toBe('5 pts');
    expect(texto(1001, '.total .etiqueta.total')).toBe('13 pts');
  });

  it('la tarjeta propia va primero aunque el servidor la mande segunda, y en parejas sale "Total do equipo"', () => {
    const base = resultadosParticipantePrueba();
    cargar({ ...base, integrantes: [base.integrantes[1], base.integrantes[0]] });
    const ids = Array.from(el.querySelectorAll('[data-integrante]')).map((s) => s.getAttribute('data-integrante'));
    expect(ids).toEqual(['1000', '1001']);
    const equipo = el.querySelector('.total-equipo')!;
    expect(equipo.textContent).toContain('Total do equipo');
    expect(equipo.querySelector('.etiqueta.total')!.textContent!.trim()).toBe('23 pts');
    expect(el.textContent).not.toContain('Os teus puntos');
  });

  it('en individual solo sale la tarjeta propia, sin "Total do equipo" ni "equipo"', () => {
    const base = resultadosParticipantePrueba();
    cargar(resultadosParticipantePrueba({ integrantes: [base.integrantes[0]], totalEquipo: 10 }), true);
    expect(el.querySelectorAll('[data-integrante]').length).toBe(1);
    expect(el.querySelector('.total-equipo')).toBeNull();
    expect(el.textContent!.toLowerCase()).not.toContain('equipo');
  });

  it('sin bloques omite el apartado de bloques', () => {
    cargar(resultadosParticipantePrueba({ bloques: [] }));
    expect(seccion(1000).querySelector('.subtotal-bloques')).toBeNull();
    expect(seccion(1000).querySelector('.subtotal-vias')).not.toBeNull();
  });

  it('sin vías omite el apartado de vías', () => {
    cargar(resultadosParticipantePrueba({ vias: [] }));
    expect(seccion(1000).querySelector('.subtotal-bloques')).not.toBeNull();
    expect(seccion(1000).querySelector('.subtotal-vias')).toBeNull();
  });

  it('informa al área del estado de la competición y ya no pinta las pestañas (RF1, RF16)', () => {
    cargar(resultadosParticipantePrueba({ estadoCompeticion: 'FINALIZADA' }));
    expect(TestBed.inject(ContextoParticipanteService).estado()).toBe('FINALIZADA');
    expect(el.querySelector('nav')).toBeNull();
  });

  it('relee con "equipo" o "sondeo" y no con solo "competicion" ni "visibilidad" (RF11)', () => {
    cargar();
    directo().avisar('competicion');
    TestBed.tick();
    directo().avisar('visibilidad');
    TestBed.tick();
    httpMock.expectNone(URL);
    directo().avisar('equipo');
    TestBed.tick();
    httpMock.expectOne(URL).flush(resultadosParticipantePrueba());
    expect(directo().lecturaOk).toHaveBeenCalled();
    directo().avisar('competicion', 'sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).flush(resultadosParticipantePrueba());
  });

  it('un fallo de red en una relectura avisa con lecturaFallida(true) y no borra lo pintado (RF30)', () => {
    cargar();
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(directo().lecturaFallida).toHaveBeenCalledWith(true);
    expect(el.querySelector('section.tarjeta')).not.toBeNull();
  });

  it('con sinConexion muestra la línea "Sen conexión…" con role status (RF30, D20)', () => {
    cargar();
    expect(el.querySelector('.sen-conexion')).toBeNull();
    directo().sinConexion.set(true);
    fixture.detectChanges();
    const l = el.querySelector('.sen-conexion')!;
    expect(l.getAttribute('role')).toBe('status');
    expect(l.textContent!.trim()).toBe('Sen conexión. Os datos poden non estar ao día.');
    directo().sinConexion.set(false);
    fixture.detectChanges();
    expect(el.querySelector('.sen-conexion')).toBeNull();
  });
});
