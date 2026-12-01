import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { bienvenidaPrueba } from '../../testing/datos-prueba';
import { participanteGuard } from './participante.guard';
import { SesionParticipanteService } from './sesion-participante.service';

describe('participanteGuard', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  const ejecutar = () => TestBed.runInInjectionContext(() => participanteGuard({} as never, {} as never));

  it('sin sesion de participante redirige a /entrar', () => {
    const r = ejecutar();
    expect(r instanceof UrlTree).toBe(true);
    expect(TestBed.inject(Router).serializeUrl(r as UrlTree)).toBe('/entrar');
  });

  it('con sesion deja pasar', () => {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: bienvenidaPrueba(),
    });
    expect(ejecutar()).toBe(true);
  });
});
