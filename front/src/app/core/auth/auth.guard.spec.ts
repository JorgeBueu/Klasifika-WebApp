import { TestBed } from '@angular/core/testing';
import { CanActivateFn, provideRouter, Router, UrlTree } from '@angular/router';
import { monitorGuard, organizadorGuard } from './auth.guard';
import {
  expFuturo,
  expPasado,
  jwtMonitor,
  jwtOrganizador,
  jwtPrueba,
} from '../../testing/datos-prueba';
import { AuthService } from './auth.service';

describe('guards de rol', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  const ejecutar = (guard: CanActivateFn) =>
    TestBed.runInInjectionContext(() => guard({} as never, {} as never));
  const url = (r: unknown) => TestBed.inject(Router).serializeUrl(r as UrlTree);
  const entrar = (token: string) => TestBed.inject(AuthService).guardarToken(token);

  describe('organizadorGuard', () => {
    it('sin token redirige a /acceso', () => {
      const r = ejecutar(organizadorGuard);
      expect(r instanceof UrlTree).toBe(true);
      expect(url(r)).toBe('/acceso');
    });

    it('con token de organizador deja pasar', () => {
      entrar(jwtOrganizador());
      expect(ejecutar(organizadorGuard)).toBe(true);
    });

    it('con token de monitor lleva a /monitor', () => {
      entrar(jwtMonitor());
      expect(url(ejecutar(organizadorGuard))).toBe('/monitor');
    });

    it('con token caducado redirige a /acceso', () => {
      entrar(jwtPrueba(expPasado(), 'ORGANIZADOR'));
      expect(url(ejecutar(organizadorGuard))).toBe('/acceso');
    });

    it('un token sin rol legible deja pasar (el back respondera 401 o 403)', () => {
      entrar('abc');
      expect(ejecutar(organizadorGuard)).toBe(true);
      entrar(jwtPrueba(expFuturo()));
      expect(ejecutar(organizadorGuard)).toBe(true);
    });
  });

  describe('monitorGuard', () => {
    it('sin token redirige a /acceso', () => {
      expect(url(ejecutar(monitorGuard))).toBe('/acceso');
    });

    it('con token de monitor deja pasar', () => {
      entrar(jwtMonitor());
      expect(ejecutar(monitorGuard)).toBe(true);
    });

    it('con token de organizador lleva a /competiciones', () => {
      entrar(jwtOrganizador());
      expect(url(ejecutar(monitorGuard))).toBe('/competiciones');
    });

    it('con token de monitor caducado redirige a /acceso', () => {
      entrar(jwtPrueba(expPasado(), 'MONITOR'));
      expect(url(ejecutar(monitorGuard))).toBe('/acceso');
    });
  });
});
