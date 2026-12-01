import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AvisoService } from '../../core/avisos/aviso.service';
import { ResultadosParticipanteDto } from '../../core/api/modelos';
import { GL } from '../../core/i18n/gl';
import { participanteInterceptor } from '../../core/participante/participante.interceptor';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import {
  bienvenidaIndividualPrueba,
  bienvenidaPrueba,
  resultadosParticipantePrueba,
} from '../../testing/datos-prueba';
import { BloquesComponent } from './bloques.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteFalso } from '../../testing/directo-participante.falso';
import { DirectoParticipanteService } from './directo-participante.service';

describe('BloquesComponent', () => {
  let fixture: ComponentFixture<BloquesComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;

  const URL = '/api/participante/resultados';
  const directo = () => TestBed.inject(DirectoParticipanteService) as unknown as DirectoParticipanteFalso;

  /** Botón de un bloque (por su pruebaId) con el texto dado, p. ej. "2". */
  const boton = (pruebaId: number, texto: string) =>
    Array.from(el.querySelectorAll(`[data-prueba="${pruebaId}"] button`)).find(
      (b) => b.textContent?.trim() === texto,
    ) as HTMLButtonElement;
  const marcados = (pruebaId: number) =>
    Array.from(el.querySelectorAll(`[data-prueba="${pruebaId}"] button[aria-pressed="true"]`)).map((b) =>
      b.textContent?.trim(),
    );

  function cargar(
    datos: ResultadosParticipanteDto = resultadosParticipantePrueba(),
    individual = false,
  ): void {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: individual ? bienvenidaIndividualPrueba() : bienvenidaPrueba(),
    });
    fixture = TestBed.createComponent(BloquesComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock.expectOne(URL).flush(datos);
    fixture.detectChanges();
  }

  /** Lo que devuelve el servidor tras cambiar el B2 de Lucía a "2.º" (8): total 18, equipo 31. */
  function conB2Intento2(): ResultadosParticipanteDto {
    const base = resultadosParticipantePrueba();
    const lucia = {
      ...base.integrantes[0],
      resultados: [...base.integrantes[0].resultados, { pruebaId: 12, etiqueta: 'BLOQUE_INTENTO_2', puntos: 8 }],
      puntosBloques: 18,
      total: 18,
    };
    return { ...base, integrantes: [lucia, base.integrantes[1]], totalEquipo: 31 };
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

  it('muestra "Número de intentos:" sobre los botones y los botones con etiqueta accesible (RF11, RF14)', () => {
    cargar();
    const fila = el.querySelector('[data-prueba="11"]')!;
    expect(fila.querySelector('.intentos')!.textContent).toContain('Número de intentos:');
    expect(fila.querySelector('[role="group"]')!.getAttribute('aria-label')).toBe('Número de intentos, B1');
    const botones = Array.from(fila.querySelectorAll('button'));
    expect(botones.map((b) => b.getAttribute('aria-label'))).toEqual(['1 intento', '2 intentos', '3 ou máis intentos']);
  });

  it('pinta una fila por bloque con un botón por nivel ("1", "2", "3+") y el nivel marcado', () => {
    cargar();
    expect(el.querySelectorAll('[data-prueba]').length).toBe(3);
    const b1 = Array.from(el.querySelectorAll('[data-prueba="11"] button')).map((b) => b.textContent?.trim());
    expect(b1).toEqual(['1', '2', '3+']);
    expect(marcados(11)).toEqual(['1']);
    expect(marcados(12)).toEqual([]);
    expect(el.textContent).toContain('B1');
    expect(el.textContent).toContain(GL['bloques.axuda']);
  });

  it('muestra el resumen con "N de M bloques feitos" y solo los puntos de bloques propios (RF17)', () => {
    cargar();
    const resumen = el.querySelector('app-resumen-progreso')!;
    expect(resumen.querySelector('h2')!.textContent).toContain('Progresión en bloques');
    expect(resumen.textContent).toContain('1 de 3 bloques feitos');
    expect(resumen.querySelector('.etiqueta.total')!.textContent!.trim()).toBe('10 pts');
    expect(resumen.querySelector('[role="progressbar"]')!.getAttribute('aria-valuenow')).toBe('1');
    // ni "Os teus puntos", ni "Equipo", ni el total del equipo (23) en esta pantalla
    expect(el.textContent).not.toContain('Os teus puntos');
    expect(el.textContent).not.toContain('Equipo');
    expect(el.textContent).not.toContain('23');
  });

  it('el resumen usa puntosBloques, no el total (RF17, D41)', () => {
    const base = resultadosParticipantePrueba();
    cargar({
      ...base,
      integrantes: [{ ...base.integrantes[0], puntosVias: 20, total: 30 }, base.integrantes[1]],
    });
    expect(el.querySelector('app-resumen-progreso .etiqueta.total')!.textContent!.trim()).toBe('10 pts');
  });

  it('la ayuda va fuera de toda tarjeta, entre el resumen y el primer bloque (D32)', () => {
    cargar();
    const axuda = el.querySelector('.axuda')!;
    expect(axuda.textContent).toContain(GL['bloques.axuda']);
    expect(axuda.closest('.tarjeta')).toBeNull();
    expect(axuda.previousElementSibling!.tagName.toLowerCase()).toBe('app-resumen-progreso');
    expect(axuda.nextElementSibling!.getAttribute('data-prueba')).toBe('11');
  });

  it('cada bloque tiene su etiqueta: "+10 pts" hecha o "Sen facer" pendiente (RF18)', () => {
    cargar();
    const etiqueta = (id: number) => el.querySelector(`[data-prueba="${id}"] .etiqueta`)!;
    expect(etiqueta(11).textContent!.trim()).toBe('+10 pts');
    expect(etiqueta(11).classList).toContain('hecha');
    expect(etiqueta(12).textContent!.trim()).toBe('Sen facer');
    expect(etiqueta(12).classList).toContain('pendente');
    expect(el.querySelector('[data-prueba="11"]')!.classList).toContain('tarjeta');
  });

  it('un nivel que vale 0 se muestra como "+0 pts" hecha (D38)', () => {
    const base = resultadosParticipantePrueba();
    cargar({
      ...base,
      integrantes: [
        { ...base.integrantes[0], resultados: [{ pruebaId: 11, etiqueta: 'BLOQUE_INTENTO_3', puntos: 0 }] },
        base.integrantes[1],
      ],
    });
    const e = el.querySelector('[data-prueba="11"] .etiqueta')!;
    expect(e.textContent!.trim()).toBe('+0 pts');
    expect(e.classList).toContain('hecha');
  });

  it('en individual el resumen y las etiquetas son iguales y no sale nada de equipo', () => {
    cargar(
      resultadosParticipantePrueba({ integrantes: [resultadosParticipantePrueba().integrantes[0]], totalEquipo: 10 }),
      true,
    );
    expect(el.querySelector('app-resumen-progreso')!.textContent).toContain('1 de 3 bloques feitos');
    expect(el.textContent).not.toContain('Equipo');
  });

  it('marcar un nivel envía PUT con la clave del nivel y el cambio se ve solo tras la respuesta', () => {
    cargar();
    boton(12, '2').click();
    const req = httpMock.expectOne(`${URL}/12`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ etiqueta: 'BLOQUE_INTENTO_2' });
    expect(req.request.headers.get('Authorization')).toBe('Bearer tok');

    fixture.detectChanges();
    expect(marcados(12)).toEqual([]); // todavía no: falta la confirmación del servidor
    expect(boton(12, '2').disabled).toBe(true); // y mientras va, la fila no admite más toques

    req.flush(conB2Intento2());
    fixture.detectChanges();
    expect(marcados(12)).toEqual(['2']);
    expect(el.querySelector('[data-prueba="12"] .etiqueta')!.textContent!.trim()).toBe('+8 pts');
    expect(el.querySelector('app-resumen-progreso')!.textContent).toContain('2 de 3 bloques feitos');
    expect(el.querySelector('app-resumen-progreso .etiqueta.total')!.textContent!.trim()).toBe('18 pts');
  });

  it('tocar el nivel marcado envía DELETE y lo desmarca tras la respuesta', () => {
    cargar();
    boton(11, '1').click();
    const req = httpMock.expectOne(`${URL}/11`);
    expect(req.request.method).toBe('DELETE');
    fixture.detectChanges();
    expect(marcados(11)).toEqual(['1']);

    const sin = resultadosParticipantePrueba();
    req.flush({
      ...sin,
      integrantes: [{ ...sin.integrantes[0], resultados: [], puntosBloques: 0, total: 0 }, sin.integrantes[1]],
      totalEquipo: 13,
    });
    fixture.detectChanges();
    expect(marcados(11)).toEqual([]);
    expect(el.querySelector('[data-prueba="11"] .etiqueta')!.textContent!.trim()).toBe('Sen facer');
    expect(el.querySelector('app-resumen-progreso')!.textContent).toContain('0 de 3 bloques feitos');
    expect(el.querySelector('app-resumen-progreso .etiqueta.total')!.textContent!.trim()).toBe('0 pts');
  });

  it('un error del servidor deja la fila como estaba y muestra el aviso traducido', () => {
    cargar();
    boton(11, '2').click();
    httpMock.expectOne(`${URL}/11`).flush({ codigos: ['NIVEL_NO_VALIDO'] }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();
    expect(marcados(11)).toEqual(['1']);
    expect(el.querySelector('[data-prueba="11"] .etiqueta')!.textContent!.trim()).toBe('+10 pts');
    expect(el.querySelector('app-resumen-progreso')!.textContent).toContain('1 de 3 bloques feitos');
    expect(el.textContent).toContain(GL['erro.NIVEL_NO_VALIDO']);
    expect(boton(11, '2').disabled).toBe(false);
  });

  it('sin conexión deja la fila como estaba y muestra el aviso de conexión', () => {
    cargar();
    boton(12, '1').click();
    httpMock.expectOne(`${URL}/12`).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(marcados(12)).toEqual([]);
    expect(el.textContent).toContain(GL['erro.SEN_CONEXION']);
  });

  it('RESULTADO_NO_ENCONTRADO muestra el aviso y recarga los datos', () => {
    cargar();
    boton(11, '1').click();
    httpMock
      .expectOne(`${URL}/11`)
      .flush({ codigos: ['RESULTADO_NO_ENCONTRADO'] }, { status: 404, statusText: 'Not Found' });
    const recarga = httpMock.expectOne(URL);
    expect(recarga.request.method).toBe('GET');
    const sin = resultadosParticipantePrueba();
    recarga.flush({
      ...sin,
      integrantes: [{ ...sin.integrantes[0], resultados: [], puntosBloques: 0, total: 0 }, sin.integrantes[1]],
    });
    fixture.detectChanges();
    expect(marcados(11)).toEqual([]);
    expect(el.textContent).toContain(GL['erro.RESULTADO_NO_ENCONTRADO']);
  });

  it('RESULTADOS_CERRADOS lleva a la bienvenida', () => {
    cargar();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    boton(12, '1').click();
    httpMock
      .expectOne(`${URL}/12`)
      .flush({ codigos: ['RESULTADOS_CERRADOS'] }, { status: 409, statusText: 'Conflict' });
    expect(navegar).toHaveBeenCalledWith(['/participante']);
    // el error queda como aviso para que la bienvenida lo enseñe
    expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.RESULTADOS_CERRADOS');
  });

  it('SESION_NO_VALIDA al cargar lleva a la pantalla de sesión no válida', () => {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: bienvenidaPrueba(),
    });
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(BloquesComponent);
    fixture.detectChanges();
    httpMock.expectOne(URL).flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(navegar).toHaveBeenCalledWith(['/participante/sesion-non-valida']);
  });

  it('sin bloques muestra el aviso', () => {
    cargar(resultadosParticipantePrueba({ bloques: [] }));
    expect(el.textContent).toContain(GL['participante.sen_bloques']);
    expect(el.querySelectorAll('[data-prueba]').length).toBe(0);
    expect(el.querySelector('app-resumen-progreso')).toBeNull();
    expect(el.querySelector('.axuda')).toBeNull();
  });

  it('muestra una sola vez el aviso que llega de otra pantalla (T-11)', () => {
    TestBed.inject(AvisoService).poner('erro.EDICION_PARTICIPANTE_CERRADA');
    cargar();
    const aviso = el.querySelector('.aviso-atencion[role="alert"]')!;
    expect(aviso.textContent).toContain(GL['erro.EDICION_PARTICIPANTE_CERRADA']);
    expect(TestBed.inject(AvisoService).pendiente()).toBeNull();
  });

  it('sin aviso pendiente no hay aviso de atención', () => {
    cargar();
    expect(el.querySelector('.aviso-atencion')).toBeNull();
  });

  it('informa al área del estado de la competición y ya no pinta las pestañas (RF1, RF16)', () => {
    cargar(resultadosParticipantePrueba({ estadoCompeticion: 'FINALIZADA' }));
    expect(TestBed.inject(ContextoParticipanteService).estado()).toBe('FINALIZADA');
    expect(el.querySelector('nav')).toBeNull();
  });

  it('relee con "equipo" o "sondeo" y no con "competicion" ni "visibilidad" (RF11)', () => {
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
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).flush(resultadosParticipantePrueba());
  });

  it('con un bloque enviándose no se aplica ninguna relectura (aviso ni sondeo) y al responder se hace una sola (RF12, P15)', () => {
    cargar();
    boton(12, '2').click();
    const req = httpMock.expectOne(`${URL}/12`);
    directo().avisar('equipo');
    TestBed.tick();
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectNone(URL);
    req.flush(conB2Intento2());
    httpMock.expectOne(URL).flush(conB2Intento2());
    httpMock.expectNone(URL);
    fixture.detectChanges();
    expect(marcados(12)).toEqual(['2']);
  });

  it('si la pulsación falla, la relectura pendiente también se hace una vez', () => {
    cargar();
    boton(12, '2').click();
    const req = httpMock.expectOne(`${URL}/12`);
    directo().avisar('equipo');
    TestBed.tick();
    httpMock.expectNone(URL);
    req.flush({ codigos: ['NIVEL_NO_VALIDO'] }, { status: 400, statusText: 'Bad Request' });
    httpMock.expectOne(URL).flush(resultadosParticipantePrueba());
    httpMock.expectNone(URL);
  });

  it('sin relectura pendiente, la respuesta de la pulsación no pide nada más', () => {
    cargar();
    boton(12, '2').click();
    httpMock.expectOne(`${URL}/12`).flush(conB2Intento2());
    httpMock.expectNone(URL);
  });

  it('un fallo de red en una relectura avisa con lecturaFallida(true) y no borra lo pintado (RF30)', () => {
    cargar();
    directo().avisar('sondeo');
    TestBed.tick();
    httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(directo().lecturaFallida).toHaveBeenCalledWith(true);
    expect(el.querySelector('app-resumen-progreso')).not.toBeNull();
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
