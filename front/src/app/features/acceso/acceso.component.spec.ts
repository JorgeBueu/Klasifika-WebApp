import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { jwtMonitor, jwtOrganizador } from '../../testing/datos-prueba';
import { AccesoComponent } from './acceso.component';

describe('AccesoComponent: destino tras el login (RF9, RF24)', () => {
  let httpMock: HttpTestingController;
  let navegar: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  afterEach(() => httpMock.verify());

  function entrarCon(token: string, rol: string) {
    const fixture = TestBed.createComponent(AccesoComponent);
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    httpMock
      .expectOne('/api/auth/login')
      .flush({ token, expiraEn: '2027-06-19T20:00:00Z', nombreCompleto: 'Uxía', rol });
  }

  it('un monitor va a /monitor', () => {
    entrarCon(jwtMonitor(), 'MONITOR');
    expect(navegar).toHaveBeenCalledWith(['/monitor']);
  });

  it('un organizador va a /competiciones', () => {
    entrarCon(jwtOrganizador(), 'ORGANIZADOR');
    expect(navegar).toHaveBeenCalledWith(['/competiciones']);
  });
});
