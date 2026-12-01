import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
  bienvenidaPrueba,
  expFuturo,
  expPasado,
  jwtMonitor,
  jwtOrganizador,
  jwtPrueba,
} from '../../testing/datos-prueba';
import { AuthService } from '../auth/auth.service';
import { SesionParticipanteService } from '../participante/sesion-participante.service';
import { redirigirInicio } from './inicio';

describe('redirigirInicio (RF29)', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient()] });
  });

  const destino = () => TestBed.runInInjectionContext(() => redirigirInicio({} as never));
  const organizador = () => TestBed.inject(AuthService).guardarToken('jwt');
  const participante = () =>
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: bienvenidaPrueba(),
    });

  it('solo organizador: /competiciones', () => {
    organizador();
    expect(destino()).toBe('/competiciones');
  });

  it('monitor: /monitor (RF24)', () => {
    TestBed.inject(AuthService).guardarToken(jwtMonitor());
    expect(destino()).toBe('/monitor');
  });

  it('organizador con rol en el token: /competiciones', () => {
    TestBed.inject(AuthService).guardarToken(jwtOrganizador());
    expect(destino()).toBe('/competiciones');
  });

  it('monitor con token caducado y sin participante: /entrar', () => {
    TestBed.inject(AuthService).guardarToken(jwtPrueba(expPasado(), 'MONITOR'));
    expect(destino()).toBe('/entrar');
  });

  it('solo participante: /participante', () => {
    participante();
    expect(destino()).toBe('/participante');
  });

  it('los dos: manda el organizador y la sesion de participante sigue guardada', () => {
    organizador();
    participante();
    expect(destino()).toBe('/competiciones');
    expect(TestBed.inject(SesionParticipanteService).tieneSesion()).toBe(true);
    expect(localStorage.getItem('klasifika.participante')).not.toBeNull();
  });

  it('ninguno: /entrar', () => {
    expect(destino()).toBe('/entrar');
  });

  it('organizador con token caducado y sin participante: /entrar', () => {
    TestBed.inject(AuthService).guardarToken(jwtPrueba(expPasado()));
    expect(destino()).toBe('/entrar');
  });

  it('organizador con token caducado y con participante: /participante', () => {
    TestBed.inject(AuthService).guardarToken(jwtPrueba(expPasado()));
    participante();
    expect(destino()).toBe('/participante');
  });

  it('organizador con token vigente: /competiciones', () => {
    TestBed.inject(AuthService).guardarToken(jwtPrueba(expFuturo()));
    expect(destino()).toBe('/competiciones');
  });
});
