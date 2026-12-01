import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { bienvenidaPrueba } from '../../testing/datos-prueba';
import { participanteInterceptor } from './participante.interceptor';
import { SesionParticipanteService } from './sesion-participante.service';

describe('participanteInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let sesion: SesionParticipanteService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([participanteInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    sesion = TestBed.inject(SesionParticipanteService);
    sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok-lucia', participante: bienvenidaPrueba() });
  });

  afterEach(() => httpMock.verify());

  it('pone el token del participante en /api/participante/**', () => {
    http.get('/api/participante/yo').subscribe();
    const req = httpMock.expectOne('/api/participante/yo');
    expect(req.request.headers.get('Authorization')).toBe('Bearer tok-lucia');
    req.flush({});
  });

  it('no lo pone en /api/entrada/** ni en las rutas del organizador', () => {
    http.post('/api/entrada/consulta', {}).subscribe();
    const entrada = httpMock.expectOne('/api/entrada/consulta');
    expect(entrada.request.headers.has('Authorization')).toBe(false);
    entrada.flush({});
    http.get('/api/competiciones').subscribe();
    const req = httpMock.expectOne('/api/competiciones');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush([]);
  });

  it('un 401 SESION_NO_VALIDA borra la sesion y reenvia el error', () => {
    let status = 0;
    http.get('/api/participante/yo').subscribe({ error: (e) => (status = e.status) });
    httpMock
      .expectOne('/api/participante/yo')
      .flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(sesion.tieneSesion()).toBe(false);
    expect(status).toBe(401);
  });

  it('un 401 SESION_FINALIZADA tambien la borra', () => {
    http.get('/api/participante/yo').subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/participante/yo')
      .flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(sesion.tieneSesion()).toBe(false);
  });

  it('otros errores (409 de edicion cerrada) no la borran', () => {
    http.put('/api/participante/yo', {}).subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/participante/yo')
      .flush({ codigos: ['EDICION_PARTICIPANTE_CERRADA'] }, { status: 409, statusText: 'Conflict' });
    expect(sesion.tieneSesion()).toBe(true);
  });

  it('un 401 PIN_INCORRECTO de /api/entrada no toca la sesion guardada', () => {
    http.post('/api/entrada/xa-estou', {}).subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/entrada/xa-estou')
      .flush({ codigos: ['PIN_INCORRECTO'] }, { status: 401, statusText: 'Unauthorized' });
    expect(sesion.tieneSesion()).toBe(true);
  });
});
