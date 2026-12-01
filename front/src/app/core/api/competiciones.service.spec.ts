import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CompeticionesService } from './competiciones.service';

describe('CompeticionesService.cambiarEstado', () => {
  let servicio: CompeticionesService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(CompeticionesService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('con FINALIZADA envía la casilla que se le pasa (true = ocultar hasta publicar)', () => {
    servicio.cambiarEstado(7, 'FINALIZADA', true).subscribe();
    const req = httpMock.expectOne('/api/competiciones/7/estado');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ estado: 'FINALIZADA', ocultarClasificacion: true });
    req.flush({});
  });

  it('con FINALIZADA y la casilla sin marcar envía ocultarClasificacion: false', () => {
    servicio.cambiarEstado(7, 'FINALIZADA', false).subscribe();
    const req = httpMock.expectOne('/api/competiciones/7/estado');
    expect(req.request.body).toEqual({ estado: 'FINALIZADA', ocultarClasificacion: false });
    req.flush({});
  });

  it('con EN_CURSO no envía la casilla (el servidor la ignora)', () => {
    servicio.cambiarEstado(7, 'EN_CURSO').subscribe();
    const req = httpMock.expectOne('/api/competiciones/7/estado');
    expect(req.request.body).toEqual({ estado: 'EN_CURSO' });
    req.flush({});
  });
});

describe('CompeticionesService (visibilidad de la clasificación, spec 010)', () => {
  let servicio: CompeticionesService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(CompeticionesService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('cambiarVisibilidad hace PUT /visibilidad-clasificacion con { oculta }', () => {
    let recibido: unknown;
    servicio.cambiarVisibilidad(7, true).subscribe((v) => (recibido = v));
    const req = httpMock.expectOne('/api/competiciones/7/visibilidad-clasificacion');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ oculta: true });
    req.flush({ estadoCompeticion: 'EN_CURSO', clasificacionOculta: true });
    expect(recibido).toEqual({ estadoCompeticion: 'EN_CURSO', clasificacionOculta: true });
  });

  it('publicarClasificacion hace POST /publicar-clasificacion sin cuerpo', () => {
    servicio.publicarClasificacion(7).subscribe();
    const req = httpMock.expectOne('/api/competiciones/7/publicar-clasificacion');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toBeNull();
    req.flush({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false });
  });
});
