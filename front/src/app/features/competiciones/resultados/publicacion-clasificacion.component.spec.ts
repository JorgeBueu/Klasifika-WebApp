import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { VisibilidadDto } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { PublicacionClasificacionComponent } from './publicacion-clasificacion.component';

describe('PublicacionClasificacionComponent', () => {
  let fixture: ComponentFixture<PublicacionClasificacionComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let cambiados: VisibilidadDto[];
  let rechazados: string[][];

  const URL = '/api/competiciones/5/publicar-clasificacion';

  function crear(oculta: boolean) {
    fixture = TestBed.createComponent(PublicacionClasificacionComponent);
    fixture.componentRef.setInput('competicionId', 5);
    fixture.componentRef.setInput('oculta', oculta);
    cambiados = [];
    rechazados = [];
    fixture.componentInstance.cambiado.subscribe((v) => cambiados.push(v));
    fixture.componentInstance.rechazado.subscribe((c) => rechazados.push(c));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const boton = (texto: string, ambito: ParentNode = el) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto);
  const dialogo = () => el.querySelector('dialog')!;

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('oculta: aviso "aínda non está publicada" y botón "Publicar clasificación"', () => {
    crear(true);
    expect(el.querySelector('.aviso-atencion')!.textContent).toContain(GL['publicacion.pendente']);
    expect(boton(GL['publicacion.boton'])).toBeTruthy();
    expect(el.textContent).not.toContain(GL['publicacion.feita']);
  });

  it('publicada: solo "Clasificación publicada", sin ningún control', () => {
    crear(false);
    expect(el.textContent).toContain(GL['publicacion.feita']);
    expect(el.querySelector('.aviso-atencion')).toBeNull();
    expect(boton(GL['publicacion.boton'])).toBeUndefined();
  });

  it('oculta: la descripción de D77 sale debajo del botón', () => {
    crear(true);
    const descripcion = el.querySelector('p.axuda')!;
    expect(descripcion.textContent!.trim()).toBe(GL['publicacion.descricion_oculta']);
    expect(el.textContent).not.toContain(GL['publicacion.descricion_publicada']);
  });

  it('publicada: la descripción dice que ya la ven los participantes y el público', () => {
    crear(false);
    expect(el.querySelector('p.axuda')!.textContent!.trim()).toBe(GL['publicacion.descricion_publicada']);
    expect(el.textContent).not.toContain(GL['publicacion.descricion_oculta']);
  });

  it('el botón pide confirmación con "Publicar" / "Cancelar" y no envía nada todavía', () => {
    crear(true);
    expect(dialogo().hasAttribute('open')).toBe(false);
    boton(GL['publicacion.boton'])!.click();
    fixture.detectChanges();
    expect(dialogo().hasAttribute('open')).toBe(true);
    expect(dialogo().textContent).toContain(GL['publicacion.confirmar']);
    expect(boton(GL['publicacion.publicar'], dialogo())).toBeTruthy();
    expect(boton(GL['comun.cancelar'], dialogo())).toBeTruthy();
    httpMock.expectNone(URL);
  });

  it('cancelar cierra el diálogo y no envía nada', () => {
    crear(true);
    boton(GL['publicacion.boton'])!.click();
    fixture.detectChanges();
    boton(GL['comun.cancelar'], dialogo())!.click();
    fixture.detectChanges();
    expect(dialogo().hasAttribute('open')).toBe(false);
    httpMock.expectNone(URL);
    expect(cambiados).toEqual([]);
  });

  it('confirmar hace POST publicar-clasificacion (nunca el PUT del interruptor) y emite el resultado', () => {
    crear(true);
    boton(GL['publicacion.boton'])!.click();
    fixture.detectChanges();
    boton(GL['publicacion.publicar'], dialogo())!.click();
    fixture.detectChanges();
    expect(dialogo().hasAttribute('open')).toBe(false);
    const req = httpMock.expectOne(URL);
    expect(req.request.method).toBe('POST');
    httpMock.expectNone('/api/competiciones/5/visibilidad-clasificacion');
    req.flush({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false });
    expect(cambiados).toEqual([{ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false }]);
  });

  it('TRANSICION_NO_PERMITIDA se emite como rechazo (vista desactualizada)', () => {
    crear(true);
    boton(GL['publicacion.boton'])!.click();
    fixture.detectChanges();
    boton(GL['publicacion.publicar'], dialogo())!.click();
    httpMock.expectOne(URL).flush({ codigos: ['TRANSICION_NO_PERMITIDA'] }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(rechazados).toEqual([['TRANSICION_NO_PERMITIDA']]);
  });

  it('un error de datos o sin red se pinta junto al botón y no se emite', () => {
    crear(true);
    boton(GL['publicacion.boton'])!.click();
    fixture.detectChanges();
    boton(GL['publicacion.publicar'], dialogo())!.click();
    httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(el.querySelector('[role="alert"]')!.textContent).toContain(GL['erro.SEN_CONEXION']);
    expect(rechazados).toEqual([]);
    expect(boton(GL['publicacion.boton'])).toBeTruthy();
  });
});
