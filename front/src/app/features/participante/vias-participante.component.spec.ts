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
import { ViasParticipanteComponent } from './vias-participante.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteFalso } from '../../testing/directo-participante.falso';
import { DirectoParticipanteService } from './directo-participante.service';

describe('ViasParticipanteComponent', () => {
  let fixture: ComponentFixture<ViasParticipanteComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;

  const URL = '/api/participante/resultados';
  const directo = () => TestBed.inject(DirectoParticipanteService) as unknown as DirectoParticipanteFalso;
  const fila = (pruebaId: number) => el.querySelector(`[data-prueba="${pruebaId}"]`)!.textContent!;

  function cargar(datos: ResultadosParticipanteDto = resultadosParticipantePrueba(), individual = false): void {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: individual ? bienvenidaIndividualPrueba() : bienvenidaPrueba(),
    });
    fixture = TestBed.createComponent(ViasParticipanteComponent);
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

  it('muestra el resumen con "N de M vías feitas" (también "Sen zona") y solo los puntos de vías propios (RF19)', () => {
    cargar();
    const resumen = el.querySelector('app-resumen-progreso')!;
    expect(resumen.querySelector('h2')!.textContent).toContain('Progresión en vías');
    expect(resumen.textContent).toContain('1 de 2 vías feitas');
    expect(resumen.querySelector('.etiqueta.total')!.textContent!.trim()).toBe('0 pts');
    expect(resumen.querySelector('[role="progressbar"]')!.getAttribute('aria-valuenow')).toBe('1');
  });

  it('cada vía muestra solo el resultado propio: nivel en gris y "+N pts", o "Sen rexistrar"', () => {
    const base = resultadosParticipantePrueba();
    cargar({
      ...base,
      integrantes: [
        {
          ...base.integrantes[0],
          resultados: [
            { pruebaId: 21, etiqueta: 'VIA_ZONA_2', puntos: 10 },
            { pruebaId: 22, etiqueta: 'VIA_SIN_ZONA', puntos: 0 },
          ],
          puntosVias: 10,
        },
        base.integrantes[1],
      ],
    });
    const v1 = el.querySelector('[data-prueba="21"]')!;
    expect(v1.classList).toContain('tarjeta');
    expect(v1.querySelector('h2')!.textContent).toContain('V1');
    expect(v1.querySelector('.nivel-via')!.textContent!.trim()).toBe('Zona 2');
    expect(v1.querySelector('.etiqueta')!.textContent!.trim()).toBe('+10 pts');
    expect(v1.querySelector('.etiqueta')!.classList).toContain('hecha');
    const v2 = el.querySelector('[data-prueba="22"]')!;
    expect(v2.querySelector('.nivel-via')!.textContent!.trim()).toBe('Sen zona');
    expect(v2.querySelector('.etiqueta')!.textContent!.trim()).toBe('+0 pts');
    expect(v2.querySelector('.etiqueta')!.classList).toContain('hecha');
    expect(el.querySelector('app-resumen-progreso')!.textContent).toContain('2 de 2 vías feitas');
    expect(el.querySelector('app-resumen-progreso .etiqueta.total')!.textContent!.trim()).toBe('10 pts');
  });

  it('una vía sin resultado propio dice "Sen rexistrar" en gris y no se ve a la compañera', () => {
    cargar();
    const v2 = el.querySelector('[data-prueba="22"]')!;
    expect(v2.querySelector('.etiqueta')!.textContent!.trim()).toBe(GL['vias.sen_rexistrar']);
    expect(v2.querySelector('.etiqueta')!.classList).toContain('pendente');
    expect(v2.querySelector('.nivel-via')).toBeNull();
    // Marta (compañera) con Zona 1 en la V1: no aparece ni su nombre ni su resultado
    expect(el.textContent).not.toContain('Marta');
    expect(el.textContent).not.toContain('Zona 1');
    expect(el.textContent).not.toContain('Top');
  });

  it('es de solo consulta: no hay botones', () => {
    cargar();
    expect(el.querySelectorAll('main button, [data-prueba] button').length).toBe(0);
  });

  it('en individual solo sale la persona, sin su nombre ni equipo', () => {
    const base = resultadosParticipantePrueba();
    cargar(resultadosParticipantePrueba({ integrantes: [base.integrantes[0]], totalEquipo: 10 }), true);
    expect(fila(21)).toContain('Sen zona');
    expect(fila(21)).toContain('+0 pts');
    expect(fila(21)).not.toContain('Marta');
    expect(fila(21)).not.toContain('Lucía');
  });

  it('sin vías muestra el aviso', () => {
    cargar(resultadosParticipantePrueba({ vias: [] }));
    expect(el.textContent).toContain(GL['participante.sen_vias']);
    expect(el.querySelectorAll('[data-prueba]').length).toBe(0);
    expect(el.querySelector('app-resumen-progreso')).toBeNull();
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
