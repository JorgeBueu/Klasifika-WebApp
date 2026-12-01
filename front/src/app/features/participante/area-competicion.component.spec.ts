import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { BienvenidaDto } from '../../core/api/modelos';
import { participanteInterceptor } from '../../core/participante/participante.interceptor';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { bienvenidaPrueba } from '../../testing/datos-prueba';
import { DirectoParticipanteFalso } from '../../testing/directo-participante.falso';
import { AreaCompeticionComponent } from './area-competicion.component';
import { ContextoParticipanteService } from './contexto-participante.service';
import { DirectoParticipanteService } from './directo-participante.service';

@Component({ template: '<p id="hija">hija</p>' })
class HijaComponent {}

describe('AreaCompeticionComponent (RF1, RF2, RF19, RF32)', () => {
  let httpMock: HttpTestingController;
  let harness: RouterTestingHarness;

  const URL = '/api/participante/yo';
  const el = () => harness.routeNativeElement as HTMLElement;
  const tabs = () => Array.from(el().querySelectorAll('nav a')).map((a) => a.textContent!.trim());

  async function entrar(ruta: string): Promise<void> {
    TestBed.inject(SesionParticipanteService).guardar({
      debeElegirPin: false,
      tokenSesion: 'tok',
      participante: bienvenidaPrueba({ estadoCompeticion: 'EN_CURSO' }),
    });
    harness = await RouterTestingHarness.create(ruta);
  }

  /** Responde a `/yo` y deja que se asienten las navegaciones que provoque. */
  async function responder(cambios: Partial<BienvenidaDto>): Promise<void> {
    httpMock.expectOne(URL).flush(bienvenidaPrueba(cambios));
    await harness.fixture.whenStable();
    harness.detectChanges();
  }

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'participante/competicion-rematada', component: HijaComponent },
          { path: 'participante/sesion-non-valida', component: HijaComponent },
          {
            path: 'participante',
            children: [
              { path: '', pathMatch: 'full', component: HijaComponent },
              {
                path: '',
                component: AreaCompeticionComponent,
                children: [
                  { path: 'bloques', component: HijaComponent },
                  { path: 'vias', component: HijaComponent },
                  { path: 'puntos', component: HijaComponent },
                  { path: 'clasificacion', component: HijaComponent },
                ],
              },
            ],
          },
        ]),
        provideHttpClient(withInterceptors([participanteInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    // El área trae su propio canal en `providers`; en el test se cambia por uno falso.
    TestBed.overrideComponent(AreaCompeticionComponent, {
      set: {
        providers: [ContextoParticipanteService, { provide: DirectoParticipanteService, useClass: DirectoParticipanteFalso }],
      },
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  const directo = () => harness.routeDebugElement!.injector.get(DirectoParticipanteService) as unknown as DirectoParticipanteFalso;

  afterEach(() => httpMock.verify());

  it('lee /yo al iniciar y, mientras no llega, no pinta la barra ni la marca', async () => {
    await entrar('/participante/bloques');
    expect(el().querySelector('nav')).toBeNull();
    expect(el().querySelector('.estado-competicion')).toBeNull();
    expect(el().querySelector('#hija')).not.toBeNull();
    await responder({ estadoCompeticion: 'EN_CURSO' });
  });

  it('EN_CURSO: barra de cuatro pestañas y sin marca "Finalizada"', async () => {
    await entrar('/participante/vias');
    await responder({ estadoCompeticion: 'EN_CURSO' });
    expect(tabs()).toEqual(['Bloques', 'Vías', 'Puntos', 'Clasificación']);
    expect(el().querySelector('.estado-competicion')).toBeNull();
  });

  it('refresca los datos de la sesión con la respuesta de /yo (cabecera, RF42)', async () => {
    await entrar('/participante/vias');
    await responder({ estadoCompeticion: 'EN_CURSO', equipoNombre: 'Rocainómanas 2' });
    expect(TestBed.inject(SesionParticipanteService).sesion()!.equipoNombre).toBe('Rocainómanas 2');
  });

  it('FINALIZADA: marca "Finalizada" y barra de dos pestañas (RF1)', async () => {
    await entrar('/participante/puntos');
    await responder({ estadoCompeticion: 'FINALIZADA' });
    expect(el().querySelector('.estado-competicion')!.textContent!.trim()).toBe('Finalizada');
    expect(tabs()).toEqual(['Puntos', 'Clasificación']);
    expect(TestBed.inject(Router).url).toBe('/participante/puntos');
  });

  it('FINALIZADA en "bloques" o "vías" lleva a "Clasificación" (RF2)', async () => {
    await entrar('/participante/bloques');
    await responder({ estadoCompeticion: 'FINALIZADA' });
    expect(TestBed.inject(Router).url).toBe('/participante/clasificacion');
  });

  it('FINALIZADA en "vías" también lleva a "Clasificación" (RF2)', async () => {
    await entrar('/participante/vias');
    await responder({ estadoCompeticion: 'FINALIZADA' });
    expect(TestBed.inject(Router).url).toBe('/participante/clasificacion');
  });

  it('INSCRIPCION_ABIERTA lleva a la bienvenida (RF32)', async () => {
    await entrar('/participante/clasificacion');
    await responder({ estadoCompeticion: 'INSCRIPCION_ABIERTA' });
    expect(TestBed.inject(Router).url).toBe('/participante');
  });

  it('SESION_FINALIZADA lleva a "competición rematada"', async () => {
    await entrar('/participante/clasificacion');
    httpMock.expectOne(URL).flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
    await harness.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe('/participante/competicion-rematada');
  });

  describe('directo (T5: RF11, RF14, RF15, RF16, D38, D55)', () => {
    it('EN_CURSO inicia el canal', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      expect(directo().iniciar).toHaveBeenCalled();
    });

    it('FINALIZADA con la clasificación oculta inicia el canal (D38)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: true });
      expect(directo().iniciar).toHaveBeenCalled();
      expect(directo().detener).not.toHaveBeenCalled();
    });

    it('FINALIZADA publicada no inicia el canal y lo detiene (D38)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false });
      expect(directo().iniciar).not.toHaveBeenCalled();
      expect(directo().detener).toHaveBeenCalled();
    });

    it('INSCRIPCION_ABIERTA no inicia el canal', async () => {
      await entrar('/participante/clasificacion');
      const canal = directo(); // al irse a la bienvenida el área desaparece
      await responder({ estadoCompeticion: 'INSCRIPCION_ABIERTA' });
      expect(canal.iniciar).not.toHaveBeenCalled();
    });

    it('al salir del área detiene el canal', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      const canal = directo();
      harness.fixture.destroy();
      expect(canal.detener).toHaveBeenCalled();
    });

    it('un aviso "equipo" o "sondeo" relee /yo y refresca la cabecera (D55)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      directo().avisar('equipo');
      harness.detectChanges();
      await responder({ estadoCompeticion: 'EN_CURSO', equipoNombre: 'Rocainómanas 2' });
      expect(TestBed.inject(SesionParticipanteService).sesion()!.equipoNombre).toBe('Rocainómanas 2');
      directo().avisar('sondeo');
      harness.detectChanges();
      await responder({ estadoCompeticion: 'EN_CURSO' });
    });

    it('un aviso solo de "competicion" o "visibilidad" no relee /yo', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      directo().avisar('competicion', 'visibilidad');
      harness.detectChanges();
      httpMock.expectNone(URL);
    });

    it('cuando sube "cierre" relee /yo (409, 401 o estado del canal)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      directo().cierre.update((n) => n + 1);
      harness.detectChanges();
      await responder({ estadoCompeticion: 'EN_CURSO' });
    });

    it('la relectura tras un cierre con SESION_NO_VALIDA lleva a "sesión non válida" (RF14)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      directo().cierre.update((n) => n + 1);
      harness.detectChanges();
      httpMock.expectOne(URL).flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
      await harness.fixture.whenStable();
      expect(TestBed.inject(Router).url).toBe('/participante/sesion-non-valida');
    });

    it('la relectura tras un cierre con SESION_FINALIZADA lleva a "competición rematada" (RF14)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      directo().cierre.update((n) => n + 1);
      harness.detectChanges();
      httpMock.expectOne(URL).flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
      await harness.fixture.whenStable();
      expect(TestBed.inject(Router).url).toBe('/participante/competicion-rematada');
    });

    it('EN_CURSO -> FINALIZADA visto en vivo lleva a "Clasificación" desde cualquier pantalla (RF16)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'EN_CURSO' });
      expect(TestBed.inject(Router).url).toBe('/participante/puntos');
      directo().cierre.update((n) => n + 1);
      harness.detectChanges();
      await responder({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: true });
      expect(TestBed.inject(Router).url).toBe('/participante/clasificacion');
      expect(el().querySelector('.estado-competicion')!.textContent!.trim()).toBe('Finalizada');
    });

    it('FINALIZADA vista al entrar en "Puntos" no lleva a "Clasificación" (no es una transición)', async () => {
      await entrar('/participante/puntos');
      await responder({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: true });
      expect(TestBed.inject(Router).url).toBe('/participante/puntos');
    });
  });

  it('SESION_NO_VALIDA lleva a "sesión non válida"', async () => {
    await entrar('/participante/clasificacion');
    httpMock.expectOne(URL).flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    await harness.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe('/participante/sesion-non-valida');
  });
});
