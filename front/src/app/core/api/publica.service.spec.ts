import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from '../auth/auth.interceptor';
import { AuthService } from '../auth/auth.service';
import { PublicaService } from './publica.service';

describe('PublicaService (spec 011, RF3, RF27)', () => {
  let servicio: PublicaService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    servicio = TestBed.inject(PublicaService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('lee GET /api/publica/<codigo>/clasificacion', () => {
    servicio.clasificacion('K7M4XQ2ABCDE').subscribe();
    const req = httpMock.expectOne('/api/publica/K7M4XQ2ABCDE/clasificacion');
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('no lleva Authorization aunque el organizador tenga la sesion abierta (RF27)', () => {
    TestBed.inject(AuthService).guardarToken('token-del-organizador');
    servicio.clasificacion('K7M4XQ2ABCDE').subscribe();
    const req = httpMock.expectOne('/api/publica/K7M4XQ2ABCDE/clasificacion');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });
});
