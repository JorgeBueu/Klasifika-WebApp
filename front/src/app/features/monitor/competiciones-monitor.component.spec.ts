import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { GL } from '../../core/i18n/gl';
import { AvisoService } from '../../core/avisos/aviso.service';
import { jwtMonitor } from '../../testing/datos-prueba';
import { AuthService } from '../../core/auth/auth.service';
import { CompeticionesMonitorComponent } from './competiciones-monitor.component';
import { MarcoMonitorComponent } from './marco-monitor.component';

describe('Area del monitor (RF9, RF24)', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  describe('CompeticionesMonitorComponent', () => {
    function pintar(respuesta: object, opciones?: { status: number; statusText: string }) {
      const fixture = TestBed.createComponent(CompeticionesMonitorComponent);
      fixture.detectChanges();
      httpMock.expectOne('/api/monitor/competiciones').flush(respuesta, opciones);
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    it('muestra cada competicion con sus vias', () => {
      const el = pintar([
        {
          id: 1,
          nombre: 'San Granito 2027',
          vias: [
            { pruebaId: 21, numero: 1 },
            { pruebaId: 24, numero: 4 },
          ],
        },
        { id: 2, nombre: 'Bloque de iniciación', vias: [{ pruebaId: 31, numero: 2 }] },
      ]);
      const secciones = Array.from(el.querySelectorAll('section'));
      expect(secciones.length).toBe(2);
      expect(secciones[0].querySelector('h2')!.textContent).toBe('San Granito 2027');
      expect(Array.from(secciones[0].querySelectorAll('li')).map((l) => l.textContent!.trim())).toEqual([
        'Vía 1',
        'Vía 4',
      ]);
      expect(secciones[1].textContent).toContain('Vía 2');
      expect(el.textContent).not.toContain(GL['monitor.sen_vias']);
    });

    it('sin ninguna, avisa con "Non tes vías asignadas"', () => {
      const el = pintar([]);
      expect(el.textContent).toContain('Non tes vías asignadas');
      expect(el.querySelector('section')).toBeNull();
    });

    it('cada vía enlaza a su pantalla de registro', () => {
      const el = pintar([{ id: 1, nombre: 'San Granito 2027', vias: [{ pruebaId: 24, numero: 4 }] }]);
      const enlace = el.querySelector('li.via a') as HTMLAnchorElement;
      expect(enlace.getAttribute('href')).toBe('/monitor/competiciones/1/vias/24');
    });

    it('muestra el aviso que dejó la pantalla de una vía (VIA_NO_ASIGNADA) y recarga la lista', () => {
      TestBed.inject(AvisoService).poner('erro.VIA_NO_ASIGNADA');
      const el = pintar([]);
      expect(el.textContent).toContain(GL['erro.VIA_NO_ASIGNADA']);
    });

    it('un error de carga se muestra traducido', () => {
      const el = pintar({ codigos: ['NO_AUTORIZADO'] }, { status: 403, statusText: 'Forbidden' });
      expect(el.textContent).toContain(GL['erro.NO_AUTORIZADO']);
    });
  });

  describe('MarcoMonitorComponent', () => {
    it('muestra el nombre del monitor y "Pechar sesión" cierra la sesion y vuelve a /acceso', () => {
      const auth = TestBed.inject(AuthService);
      auth.guardarToken(jwtMonitor(), 'Uxía Pena');
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      const fixture = TestBed.createComponent(MarcoMonitorComponent);
      fixture.detectChanges();
      const el: HTMLElement = fixture.nativeElement;
      expect(el.querySelector('header')!.textContent).toContain('Uxía Pena');

      const pechar = Array.from(el.querySelectorAll('button')).find(
        (b) => b.textContent!.trim() === GL['monitor.pechar_sesion'],
      )!;
      pechar.click();

      expect(navegar).toHaveBeenCalledWith(['/acceso']);
      expect(auth.estaAutenticado()).toBe(false);
      expect(localStorage.getItem('klasifika.token')).toBeNull();
    });
  });
});
