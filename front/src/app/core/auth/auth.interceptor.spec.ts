import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => httpMock.verify());

  it('anade la cabecera Authorization si hay token', () => {
    auth.guardarToken('abc');
    http.get('/api/competiciones').subscribe();
    const req = httpMock.expectOne('/api/competiciones');
    expect(req.request.headers.get('Authorization')).toBe('Bearer abc');
    req.flush([]);
  });

  it('no anade cabecera si no hay token', () => {
    http.get('/api/competiciones').subscribe();
    const req = httpMock.expectOne('/api/competiciones');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush([]);
  });

  it('no anade un token caducado: la peticion (p. ej. el login) sale sin Authorization', () => {
    const exp = Math.floor(Date.now() / 1000) - 3600;
    const payload = btoa(JSON.stringify({ exp })).replace(/=+$/, '');
    auth.guardarToken(`cabecera.${payload}.firma`);
    http.post('/api/auth/login', {}).subscribe();
    const req = httpMock.expectOne('/api/auth/login');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('con 401 NO_AUTENTICADO llama a logout y reenvia el error', () => {
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    let status = 0;
    http.get('/api/competiciones').subscribe({ error: (e) => (status = e.status) });
    httpMock
      .expectOne('/api/competiciones')
      .flush({ codigos: ['NO_AUTENTICADO'] }, { status: 401, statusText: 'Unauthorized' });
    expect(logout).toHaveBeenCalledTimes(1);
    expect(status).toBe(401);
  });

  it('con 401 CREDENCIALES_INVALIDAS no llama a logout', () => {
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    http.post('/api/auth/login', {}).subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/auth/login')
      .flush({ codigos: ['CREDENCIALES_INVALIDAS'] }, { status: 401, statusText: 'Unauthorized' });
    expect(logout).not.toHaveBeenCalled();
  });

  it('no pone el token del organizador en /api/participante/** ni en /api/entrada/** (RF29)', () => {
    auth.guardarToken('abc');
    http.get('/api/participante/yo').subscribe();
    const yo = httpMock.expectOne('/api/participante/yo');
    expect(yo.request.headers.has('Authorization')).toBe(false);
    yo.flush({});
    http.post('/api/entrada/consulta', {}).subscribe();
    const entrada = httpMock.expectOne('/api/entrada/consulta');
    expect(entrada.request.headers.has('Authorization')).toBe(false);
    entrada.flush({});
  });

  it('un 401 PIN_INCORRECTO de /api/entrada no cierra la sesion del organizador', () => {
    auth.guardarToken('abc');
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    http.post('/api/entrada/xa-estou', {}).subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/entrada/xa-estou')
      .flush({ codigos: ['PIN_INCORRECTO'] }, { status: 401, statusText: 'Unauthorized' });
    expect(logout).not.toHaveBeenCalled();
  });

  it('un 401 SESION_NO_VALIDA de /api/participante no cierra la sesion del organizador', () => {
    auth.guardarToken('abc');
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    http.get('/api/participante/yo').subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/participante/yo')
      .flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(logout).not.toHaveBeenCalled();
  });

  it('en /api/publica/ no pone Authorization aunque haya sesion de organizador (RF32, RF27, D54)', () => {
    auth.guardarToken('abc');
    http.get('/api/publica/K7M4XQ2ABCDE/clasificacion').subscribe();
    const req = httpMock.expectOne('/api/publica/K7M4XQ2ABCDE/clasificacion');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('un 401 de /api/publica/ no cierra la sesion del organizador (RF27)', () => {
    auth.guardarToken('abc');
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    http.get('/api/publica/K7M4XQ2ABCDE/clasificacion').subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/publica/K7M4XQ2ABCDE/clasificacion')
      .flush({ codigos: ['NO_AUTENTICADO'] }, { status: 401, statusText: 'Unauthorized' });
    expect(logout).not.toHaveBeenCalled();
  });

  it('con 403 no llama a logout', () => {
    const logout = vi.spyOn(auth, 'logout').mockImplementation(() => {});
    http.get('/api/competiciones').subscribe({ error: () => {} });
    httpMock
      .expectOne('/api/competiciones')
      .flush({ codigos: ['NO_AUTORIZADO'] }, { status: 403, statusText: 'Forbidden' });
    expect(logout).not.toHaveBeenCalled();
  });
});
