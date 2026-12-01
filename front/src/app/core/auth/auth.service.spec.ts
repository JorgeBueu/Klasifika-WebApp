import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { expFuturo, jwtMonitor, jwtOrganizador, jwtPrueba } from '../../testing/datos-prueba';
import { AuthService } from './auth.service';

describe('AuthService.rol (D5)', () => {
  let auth: AuthService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient()] });
    auth = TestBed.inject(AuthService);
    // logout() navega a /acceso, que aqui no existe: se sustituye la navegacion.
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  it('sin token, null', () => {
    expect(auth.rol()).toBeNull();
  });

  it('lee ORGANIZADOR del claim rol del token', () => {
    auth.guardarToken(jwtOrganizador());
    expect(auth.rol()).toBe('ORGANIZADOR');
  });

  it('lee MONITOR del claim rol del token', () => {
    auth.guardarToken(jwtMonitor());
    expect(auth.rol()).toBe('MONITOR');
  });

  it('un token sin claim rol o con un rol desconocido, null', () => {
    auth.guardarToken(jwtPrueba(expFuturo()));
    expect(auth.rol()).toBeNull();
    auth.guardarToken(jwtPrueba(expFuturo(), 'ADMIN'));
    expect(auth.rol()).toBeNull();
  });

  it('un token ilegible, null', () => {
    auth.guardarToken('abc');
    expect(auth.rol()).toBeNull();
    auth.guardarToken('a.no-es-base64!.c');
    expect(auth.rol()).toBeNull();
  });

  it('tras cerrar sesion, null', () => {
    auth.guardarToken(jwtMonitor());
    auth.logout();
    expect(auth.rol()).toBeNull();
  });
});
