import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstadoCompeticion, VisibilidadDto } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { detallePrueba } from '../../../testing/datos-prueba';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { PublicoComponent } from './publico.component';

describe('PublicoComponent (spec 011, RF35, D72)', () => {
  let fixture: ComponentFixture<PublicoComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let cambiadas: VisibilidadDto[];
  let rechazadas: string[][];

  const URL_VIS = '/api/competiciones/1/visibilidad-clasificacion';
  const URL_PUBLICAR = '/api/competiciones/1/publicar-clasificacion';
  const interruptor = () => el.querySelector<HTMLButtonElement>('button[role="switch"]');
  const tarjeta = () => el.querySelector('.tarjeta-visibilidade');
  const ligazon = () => el.querySelector('app-ligazon-publica');
  const boton = (texto: string, dentro: ParentNode = el) =>
    Array.from(dentro.querySelectorAll('button')).find((b) => b.textContent!.trim() === texto);

  function crear(estado: EstadoCompeticion, cambios: Parameters<typeof detallePrueba>[1] = {}) {
    fixture = TestBed.createComponent(PublicoComponent);
    fixture.componentRef.setInput('detalle', detallePrueba(estado, cambios));
    cambiadas = [];
    rechazadas = [];
    fixture.componentInstance.visibilidadCambiada.subscribe((v) => cambiadas.push(v));
    fixture.componentInstance.visibilidadRechazada.subscribe((c) => rechazadas.push(c));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('INSCRIPCION_ABIERTA y EN_CURSO: el interruptor en su tarjeta, sin publicación', () => {
    for (const estado of ['INSCRIPCION_ABIERTA', 'EN_CURSO'] as const) {
      crear(estado);
      expect(tarjeta(), estado).toBeTruthy();
      expect(tarjeta()!.textContent).toContain(GL['visibilidade.mostrar']);
      expect(interruptor()!.getAttribute('aria-checked')).toBe('true');
      expect(el.querySelector('app-publicacion-clasificacion'), estado).toBeNull();
      fixture.destroy();
    }
  });

  it('la tarjeta de la ligazón va debajo de la del interruptor', () => {
    crear('INSCRIPCION_ABIERTA');
    expect(ligazon()).toBeTruthy();
    expect(ligazon()!.textContent).toContain(GL['ligazon.titulo']);
    expect(tarjeta()!.nextElementSibling).toBe(ligazon());
  });

  it('con la clasificación oculta, el interruptor está apagado', () => {
    crear('EN_CURSO', { clasificacionOculta: true });
    expect(interruptor()!.getAttribute('aria-checked')).toBe('false');
    expect(tarjeta()!.textContent).toContain(GL['visibilidade.oculta']);
  });

  it('pulsar el interruptor hace el PUT y reenvía el cambio hacia arriba', () => {
    crear('INSCRIPCION_ABIERTA');
    interruptor()!.click();
    const req = httpMock.expectOne(URL_VIS);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ oculta: true });
    req.flush({ estadoCompeticion: 'INSCRIPCION_ABIERTA', clasificacionOculta: true });
    expect(cambiadas).toEqual([{ estadoCompeticion: 'INSCRIPCION_ABIERTA', clasificacionOculta: true }]);
  });

  it('COMPETICION_FINALIZADA del interruptor se reenvía como visibilidadRechazada', () => {
    crear('EN_CURSO');
    interruptor()!.click();
    httpMock.expectOne(URL_VIS).flush({ codigos: ['COMPETICION_FINALIZADA'] }, { status: 409, statusText: 'Conflict' });
    expect(rechazadas).toEqual([['COMPETICION_FINALIZADA']]);
  });

  it('sin red: el interruptor se queda como estaba y el error sale dentro de la tarjeta', () => {
    crear('INSCRIPCION_ABIERTA');
    interruptor()!.click();
    httpMock.expectOne(URL_VIS).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(interruptor()!.getAttribute('aria-checked')).toBe('true');
    expect(tarjeta()!.querySelector('[role="alert"]')!.textContent).toContain(GL['erro.SEN_CONEXION']);
  });

  it('FINALIZADA oculta: aviso y "Publicar clasificación", sin interruptor; confirmar publica y lo reenvía', () => {
    crear('FINALIZADA', { clasificacionOculta: true });
    const publicacion = el.querySelector('app-publicacion-clasificacion')!;
    expect(publicacion.textContent).toContain(GL['publicacion.pendente']);
    expect(interruptor()).toBeNull();
    expect(tarjeta()!.contains(publicacion)).toBe(true);
    boton(GL['publicacion.boton'], publicacion)!.click();
    fixture.detectChanges();
    boton(GL['publicacion.publicar'], publicacion.querySelector('dialog')!)!.click();
    const req = httpMock.expectOne(URL_PUBLICAR);
    expect(req.request.method).toBe('POST');
    req.flush({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false });
    expect(cambiadas).toEqual([{ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false }]);
  });

  it('FINALIZADA publicada: solo "Clasificación publicada", sin botón', () => {
    crear('FINALIZADA', { clasificacionOculta: false });
    expect(el.querySelector('app-publicacion-clasificacion')!.textContent).toContain(GL['publicacion.feita']);
    expect(boton(GL['publicacion.boton'])).toBeUndefined();
    expect(interruptor()).toBeNull();
  });

  it('FINALIZADA: la tarjeta de la ligazón sigue debajo', () => {
    crear('FINALIZADA');
    expect(tarjeta()!.nextElementSibling).toBe(ligazon());
  });
});
