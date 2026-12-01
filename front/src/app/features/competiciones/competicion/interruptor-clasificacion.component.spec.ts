import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { VisibilidadDto } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { InterruptorClasificacionComponent } from './interruptor-clasificacion.component';

describe('InterruptorClasificacionComponent', () => {
  let fixture: ComponentFixture<InterruptorClasificacionComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let cambiados: VisibilidadDto[];
  let rechazados: string[][];

  const URL = '/api/competiciones/5/visibilidad-clasificacion';

  function crear(oculta: boolean) {
    fixture = TestBed.createComponent(InterruptorClasificacionComponent);
    fixture.componentRef.setInput('competicionId', 5);
    fixture.componentRef.setInput('oculta', oculta);
    cambiados = [];
    rechazados = [];
    fixture.componentInstance.cambiado.subscribe((v) => cambiados.push(v));
    fixture.componentInstance.rechazado.subscribe((c) => rechazados.push(c));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const interruptor = () => el.querySelector<HTMLButtonElement>('button[role="switch"]')!;
  const fallar = (codigos: string[], status: number) => {
    httpMock.expectOne(URL).flush({ codigos }, { status, statusText: 'Error' });
    fixture.detectChanges();
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('visible: role="switch", aria-checked true y el texto "Visible"', () => {
    crear(false);
    expect(interruptor().getAttribute('aria-checked')).toBe('true');
    expect(el.textContent).toContain(GL['visibilidade.mostrar']);
    expect(el.textContent).toContain(GL['visibilidade.visible']);
    expect(el.textContent).not.toContain(GL['visibilidade.oculta']);
  });

  it('oculta: aria-checked false y el texto "Oculta"', () => {
    crear(true);
    expect(interruptor().getAttribute('aria-checked')).toBe('false');
    expect(el.textContent).toContain(GL['visibilidade.oculta']);
  });

  it('el estado escrito describe al interruptor', () => {
    crear(false);
    expect(interruptor().getAttribute('aria-describedby')!.split(' ')).toContain('estado-visibilidad');
    expect(el.querySelector('#estado-visibilidad')!.textContent!.trim()).toBe(GL['visibilidade.visible']);
  });

  it('la descripción gris (D71) se lee debajo y también describe al interruptor', () => {
    crear(false);
    const descripcion = el.querySelector<HTMLElement>('p.axuda')!;
    expect(descripcion.textContent!.trim()).toBe(GL['visibilidade.descricion']);
    const ids = interruptor().getAttribute('aria-describedby')!.split(' ');
    expect(ids).toContain('estado-visibilidad');
    expect(ids).toContain(descripcion.id);
    expect(descripcion.id).toBeTruthy();
  });

  it('pulsar visible -> PUT { oculta: true }; mientras envía está desactivado y no cambia hasta la respuesta', () => {
    crear(false);
    interruptor().click();
    fixture.detectChanges();
    const req = httpMock.expectOne(URL);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ oculta: true });
    expect(interruptor().disabled).toBe(true);
    expect(interruptor().getAttribute('aria-checked')).toBe('true');
    expect(cambiados).toEqual([]);

    req.flush({ estadoCompeticion: 'EN_CURSO', clasificacionOculta: true });
    fixture.detectChanges();
    expect(cambiados).toEqual([{ estadoCompeticion: 'EN_CURSO', clasificacionOculta: true }]);
    expect(interruptor().disabled).toBe(false);
  });

  it('pulsar oculta -> PUT { oculta: false }', () => {
    crear(true);
    interruptor().click();
    expect(httpMock.expectOne(URL).request.body).toEqual({ oculta: false });
  });

  it('sin red: el error sale dentro, el interruptor sigue como estaba y no emite nada', () => {
    crear(false);
    interruptor().click();
    httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(el.querySelector('[role="alert"]')!.textContent).toContain(GL['erro.SEN_CONEXION']);
    expect(interruptor().getAttribute('aria-checked')).toBe('true');
    expect(interruptor().disabled).toBe(false);
    expect(cambiados).toEqual([]);
    expect(rechazados).toEqual([]);
  });

  it('un error de datos (PETICION_INVALIDA) se pinta dentro y no se emite', () => {
    crear(false);
    interruptor().click();
    fallar(['PETICION_INVALIDA'], 400);
    expect(el.querySelector('[role="alert"]')).toBeTruthy();
    expect(rechazados).toEqual([]);
  });

  it('COMPETICION_FINALIZADA se emite como rechazo (vista desactualizada) y no se pinta aquí', () => {
    crear(false);
    interruptor().click();
    fallar(['COMPETICION_FINALIZADA'], 409);
    expect(rechazados).toEqual([['COMPETICION_FINALIZADA']]);
    expect(el.querySelector('[role="alert"]')).toBeNull();
  });

  it('COMPETICION_NO_ENCONTRADA se emite como rechazo', () => {
    crear(false);
    interruptor().click();
    fallar(['COMPETICION_NO_ENCONTRADA'], 404);
    expect(rechazados).toEqual([['COMPETICION_NO_ENCONTRADA']]);
  });

  it('un intento nuevo borra el error anterior', () => {
    crear(false);
    interruptor().click();
    fallar(['PETICION_INVALIDA'], 400);
    interruptor().click();
    fixture.detectChanges();
    expect(el.querySelector('[role="alert"]')).toBeNull();
    httpMock.expectOne(URL).flush({ estadoCompeticion: 'BORRADOR', clasificacionOculta: true });
  });
});
