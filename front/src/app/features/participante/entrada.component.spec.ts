import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { EquipoPublicoDto } from '../../core/api/modelos';
import { GL } from '../../core/i18n/gl';
import { participanteInterceptor } from '../../core/participante/participante.interceptor';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import {
  bienvenidaIndividualPrueba,
  bienvenidaPrueba,
  equipoPublicoIndividualPrueba,
  equipoPublicoPrueba,
} from '../../testing/datos-prueba';
import { parchearDialog } from '../../testing/polyfill-dialog';
import { EntradaComponent, opcionesEquipo } from './entrada.component';

const CONSULTA = '/api/entrada/consulta';
const UNIRSE = '/api/entrada/unirse';
const XA_ESTOU = '/api/entrada/xa-estou';
const PIN_NOVO = '/api/entrada/pin-novo';
const YO = '/api/participante/yo';

/** Equipo de 2 plazas con Lucía dentro y una plaza libre (el caso del San Granito). */
const lucia = { id: 1000, nombre: 'Lucía' };
const marta = { id: 1001, nombre: 'Marta' };

describe('opcionesEquipo (RF14, RF28)', () => {
  const propia = { equipoId: 100, participanteId: 1000 };
  const otra = { equipoId: 999, participanteId: 5 };
  const info = (cambios: Partial<EquipoPublicoDto>) => equipoPublicoPrueba(cambios);

  it('sin sesion: Unirme si hay plaza y Xa estou si hay integrantes', () => {
    expect(opcionesEquipo(info({}), null)).toEqual(['unirse', 'xaEstou']);
    expect(opcionesEquipo(info({ integrantes: [lucia, marta], plazasLibres: 0 }), null)).toEqual(['xaEstou']);
    expect(opcionesEquipo(info({ integrantes: [], plazasLibres: 2 }), null)).toEqual(['unirse']);
  });

  it('sesion del mismo equipo con otro integrante y plaza: las tres opciones', () => {
    expect(opcionesEquipo(info({ integrantes: [lucia, marta], plazasLibres: 1 }), propia)).toEqual([
      'continuar',
      'outraPersoa',
      'unirse',
    ]);
  });

  it('sesion del mismo equipo, equipo completo: Continuar y Entrar como outra persoa', () => {
    expect(opcionesEquipo(info({ integrantes: [lucia, marta], plazasLibres: 0 }), propia)).toEqual([
      'continuar',
      'outraPersoa',
    ]);
  });

  it('sesion del mismo equipo estando solo: no ofrece Entrar como outra persoa', () => {
    expect(opcionesEquipo(info({ integrantes: [lucia], plazasLibres: 1 }), propia)).toEqual(['continuar', 'unirse']);
    expect(opcionesEquipo(info({ integrantes: [lucia], plazasLibres: 0 }), propia)).toEqual(['continuar']);
  });

  it('en FINALIZADA nunca ofrece Unirme, aunque haya plaza (RF18)', () => {
    const f = { estadoCompeticion: 'FINALIZADA' as const };
    expect(opcionesEquipo(info({ ...f }), null)).toEqual(['xaEstou']);
    expect(opcionesEquipo(info({ ...f, integrantes: [] }), null)).toEqual([]);
    expect(opcionesEquipo(info({ ...f }), propia)).toEqual(['continuar']);
    expect(opcionesEquipo(info({ ...f, integrantes: [lucia, marta] }), propia)).toEqual(['continuar', 'outraPersoa']);
  });

  it('sesion de otro equipo: Continuar mas las opciones sin sesion', () => {
    expect(opcionesEquipo(info({}), otra)).toEqual(['continuar', 'unirse', 'xaEstou']);
    expect(opcionesEquipo(info({ integrantes: [lucia, marta], plazasLibres: 0 }), otra)).toEqual([
      'continuar',
      'xaEstou',
    ]);
  });
});

describe('EntradaComponent', () => {
  let fixture: ComponentFixture<EntradaComponent>;
  let httpMock: HttpTestingController;
  let sesion: SesionParticipanteService;
  let router: Router;
  let el: HTMLElement;

  const refrescar = () => {
    fixture.detectChanges();
    fixture.detectChanges();
  };
  const boton = (texto: string, ambito: ParentNode = el) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto);
  const escribir = (input: HTMLInputElement, valor: string) => {
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  };
  const enviarFormulario = (selector: string) => {
    el.querySelector<HTMLFormElement>(selector)!.dispatchEvent(new Event('submit'));
    refrescar();
  };
  const dialogoConfirmacion = () => el.querySelector('app-dialogo-confirmacion dialog')!;

  /** Abre la pantalla; con `conSesion`, el dispositivo ya tiene a Lucía y el GET /yo responde bien. */
  function abrir(opciones: { codigo?: string; conSesion?: boolean } = {}) {
    if (opciones.conSesion) {
      sesion.guardar({
        debeElegirPin: false,
        tokenSesion: 'tok-lucia',
        participante: bienvenidaPrueba(),
      });
    }
    fixture = TestBed.createComponent(EntradaComponent);
    el = fixture.nativeElement;
    if (opciones.codigo) {
      fixture.componentRef.setInput('codigo', opciones.codigo);
    }
    fixture.detectChanges();
    if (opciones.conSesion) {
      httpMock.expectOne(YO).flush(bienvenidaPrueba());
    }
    refrescar();
  }

  function consultar(texto: string, respuesta: EquipoPublicoDto = equipoPublicoPrueba()) {
    escribir(el.querySelector<HTMLInputElement>('#codigo')!, texto);
    enviarFormulario('form.form-codigo');
    const req = httpMock.expectOne(CONSULTA);
    expect(req.request.method).toBe('POST');
    req.flush(respuesta);
    refrescar();
  }

  beforeEach(() => {
    localStorage.clear();
    parchearDialog();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([participanteInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    sesion = TestBed.inject(SesionParticipanteService);
    router = TestBed.inject(Router);
  });

  afterEach(() => httpMock.verify());

  it('el codigo escrito en minusculas y con espacio se envia normalizado y muestra el equipo (RF13, RF14)', () => {
    abrir();
    expect(el.textContent).toContain(GL['entrada.acceso_organizacion']);
    consultar('k7m 4xq');
    expect(el.textContent).toContain('Rocainómanas');
    expect(el.textContent).toContain('Bonobo');
    expect(el.textContent).toContain('Lucía xa entrou · queda 1 praza');
    expect(boton(GL['entrada.unirme'])).toBeTruthy();
    expect(boton(GL['entrada.xa_estou'])).toBeTruthy();
  });

  it('antes de conocer la modalidad los textos son neutros (RF23)', () => {
    abrir();
    expect(el.querySelector('h1')!.textContent).toContain('Entra na competición');
    expect(el.querySelector('label[for=codigo]')!.textContent).toContain('Código de inscrición');
    expect(boton('Buscar')).toBeTruthy();
    expect(el.textContent!.toLowerCase()).not.toContain('equipo');
  });

  it('CODIGO_NO_VALIDO no habla de equipo (RF23)', () => {
    abrir();
    escribir(el.querySelector<HTMLInputElement>('#codigo')!, 'K7M4X0');
    enviarFormulario('form.form-codigo');
    httpMock
      .expectOne(CONSULTA)
      .flush({ codigos: ['CODIGO_NO_VALIDO'] }, { status: 404, statusText: 'Not Found' });
    refrescar();
    expect(el.querySelector('.errores')!.textContent!.toLowerCase()).not.toContain('equipo');
  });

  it('el cuerpo de la consulta lleva el codigo normalizado', () => {
    abrir();
    escribir(el.querySelector<HTMLInputElement>('#codigo')!, 'k7m 4xq');
    enviarFormulario('form.form-codigo');
    const req = httpMock.expectOne(CONSULTA);
    expect(req.request.body).toEqual({ codigo: 'K7M4XQ' });
    req.flush(equipoPublicoPrueba());
  });

  it('con el equipo completo no aparece "Unirme ao equipo"', () => {
    abrir();
    consultar('K7M4XQ', equipoPublicoPrueba({ integrantes: [lucia, marta], plazasLibres: 0 }));
    expect(boton(GL['entrada.unirme'])).toBeUndefined();
    expect(boton(GL['entrada.xa_estou'])).toBeTruthy();
  });

  describe('periodo de solo lectura (FINALIZADA, RF18, PA1)', () => {
    it('con alguien dentro solo ofrece "Xa estou no equipo", sin "Unirme" ni plazas', () => {
      abrir();
      consultar('K7M4XQ', equipoPublicoPrueba({ estadoCompeticion: 'FINALIZADA', plazasLibres: 1 }));
      expect(boton(GL['entrada.unirme'])).toBeUndefined();
      expect(boton(GL['entrada.xa_estou'])).toBeTruthy();
      const resumen = el.querySelector('.integrantes')!.textContent!;
      expect(resumen).toContain('Lucía xa entrou');
      expect(resumen).not.toContain('praza');
      expect(el.querySelector('.sen-entrada')).toBeNull();
    });

    it('un equipo sin nadie dentro muestra el nombre y el texto gris, sin botones de entrada (PA1)', () => {
      abrir();
      consultar('K7M4XQ', equipoPublicoPrueba({ estadoCompeticion: 'FINALIZADA', integrantes: [], plazasLibres: 2 }));
      expect(el.querySelector('.equipo-info h1')!.textContent).toContain('Rocainómanas');
      expect(el.querySelector('.sen-entrada')!.textContent).toContain(GL['sesion.rematada']);
      expect(boton(GL['entrada.unirme'])).toBeUndefined();
      expect(boton(GL['entrada.xa_estou'])).toBeUndefined();
      expect(boton(GL['entrada.outro_codigo'])).toBeTruthy();
    });

    it('una inscripción individual "Pendente" también muestra el texto gris, y con sesión, "Continuar como"', () => {
      abrir({ conSesion: true });
      consultar(
        'K7M4XQ',
        equipoPublicoIndividualPrueba({ estadoCompeticion: 'FINALIZADA', integrantes: [], plazasLibres: 1 }),
      );
      expect(el.querySelector('.sen-entrada')!.textContent).toContain(GL['sesion.rematada']);
      expect(boton(GL['entrada.individual.entrar'])).toBeUndefined();
      expect(boton('Continuar como Lucía')).toBeTruthy();
    });
  });

  it('/c/:codigo rellena el campo y consulta sola, sin enviar ninguna entrada (RF9)', () => {
    abrir({ codigo: 'K7M4XQ' });
    const req = httpMock.expectOne(CONSULTA);
    expect(req.request.body).toEqual({ codigo: 'K7M4XQ' });
    req.flush(equipoPublicoPrueba());
    refrescar();
    expect(el.textContent).toContain('Rocainómanas');
    httpMock.expectNone(UNIRSE);
    httpMock.expectNone(XA_ESTOU);
  });

  it('un codigo erroneo se muestra en gallego y deja volver a escribir', () => {
    abrir();
    escribir(el.querySelector<HTMLInputElement>('#codigo')!, 'K7M4X0');
    enviarFormulario('form.form-codigo');
    httpMock
      .expectOne(CONSULTA)
      .flush({ codigos: ['CODIGO_NO_VALIDO'] }, { status: 404, statusText: 'Not Found' });
    refrescar();
    expect(el.textContent).toContain(GL['erro.CODIGO_NO_VALIDO']);
    expect(el.querySelector<HTMLInputElement>('#codigo')!.value).toBe('K7M4X0');
    expect(boton(GL['entrada.volver_benvida'])).toBeUndefined();
  });

  it('DEMASIADOS_INTENTOS_CODIGO muestra la hora de reintento, sin el marcador sin rellenar', () => {
    abrir();
    escribir(el.querySelector<HTMLInputElement>('#codigo')!, 'ZZZZZZ');
    enviarFormulario('form.form-codigo');
    httpMock
      .expectOne(CONSULTA)
      .flush(
        { codigos: ['DEMASIADOS_INTENTOS_CODIGO'], reintentarDesde: '2027-06-19T10:42:00Z' },
        { status: 429, statusText: 'Too Many Requests' },
      );
    refrescar();
    expect(el.textContent).toContain('Demasiados códigos incorrectos');
    expect(el.textContent).not.toContain('{hora}');
  });

  it('con sesion, un codigo erroneo ofrece volver a la bienvenida y no borra la sesion (RF28)', () => {
    abrir({ conSesion: true });
    escribir(el.querySelector<HTMLInputElement>('#codigo')!, 'K7M4X0');
    enviarFormulario('form.form-codigo');
    httpMock
      .expectOne(CONSULTA)
      .flush({ codigos: ['CODIGO_NO_VALIDO'] }, { status: 404, statusText: 'Not Found' });
    refrescar();
    expect(boton(GL['entrada.volver_benvida'])).toBeTruthy();
    expect(sesion.sesion()?.token).toBe('tok-lucia');
  });

  it('al abrir con sesion refresca los nombres con GET /yo (RF42)', () => {
    sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok-lucia', participante: bienvenidaPrueba() });
    fixture = TestBed.createComponent(EntradaComponent);
    fixture.detectChanges();
    const req = httpMock.expectOne(YO);
    expect(req.request.headers.get('Authorization')).toBe('Bearer tok-lucia');
    req.flush(bienvenidaPrueba({ nombre: 'Lucía R.' }));
    expect(sesion.sesion()?.nombre).toBe('Lucía R.');
  });

  it('si GET /yo da SESION_NO_VALIDA, avisa encima del formulario y sigue sin sesion', () => {
    sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok-lucia', participante: bienvenidaPrueba() });
    fixture = TestBed.createComponent(EntradaComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock
      .expectOne(YO)
      .flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    refrescar();
    expect(sesion.tieneSesion()).toBe(false);
    expect(el.textContent).toContain(GL['sesion.non_valida']);
    expect(el.querySelector('#codigo')).toBeTruthy();
  });

  it('si GET /yo da SESION_FINALIZADA, avisa de que la competicion rematou', () => {
    sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok-lucia', participante: bienvenidaPrueba() });
    fixture = TestBed.createComponent(EntradaComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock
      .expectOne(YO)
      .flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
    refrescar();
    expect(sesion.tieneSesion()).toBe(false);
    expect(el.textContent).toContain(GL['sesion.rematada']);
  });

  it('con sesion del mismo equipo muestra "Neste móbil estás como Lucía" y las opciones', () => {
    abrir({ conSesion: true });
    consultar('K7M4XQ', equipoPublicoPrueba({ integrantes: [lucia, marta], plazasLibres: 0 }));
    expect(el.textContent).toContain('Neste móbil estás como Lucía');
    expect(el.textContent).not.toContain('Lucía (Rocainómanas)');
    expect(boton('Continuar como Lucía')).toBeTruthy();
    expect(boton(GL['entrada.outra_persoa'])).toBeTruthy();
    expect(boton(GL['entrada.unirme'])).toBeUndefined();
  });

  it('con sesion de otro equipo indica el nombre del equipo de la sesion', () => {
    abrir({ conSesion: true });
    consultar('H3P9RT', equipoPublicoPrueba({ equipoId: 101, equipoNombre: 'Croquis', integrantes: [], plazasLibres: 2 }));
    expect(el.textContent).toContain('Neste móbil estás como Lucía (Rocainómanas)');
    expect(boton('Continuar como Lucía')).toBeTruthy();
    expect(boton(GL['entrada.unirme'])).toBeTruthy();
  });

  it('"Continuar como" navega a la bienvenida sin enviar ninguna entrada (RF28)', () => {
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    abrir({ conSesion: true });
    consultar('K7M4XQ');
    boton('Continuar como Lucía')!.click();
    expect(navegar).toHaveBeenCalledWith(['/participante']);
    httpMock.expectNone(UNIRSE);
    httpMock.expectNone(XA_ESTOU);
  });

  describe('Unirme ao equipo', () => {
    function abrirUnirse() {
      boton(GL['entrada.unirme'])!.click();
      refrescar();
    }
    const rellenar = (pinA: string, pinB: string, talla = 'M') => {
      escribir(el.querySelector<HTMLInputElement>('#nome')!, 'Marta');
      const select = el.querySelector<HTMLSelectElement>('#talla')!;
      select.value = talla;
      select.dispatchEvent(new Event('change'));
      escribir(el.querySelector<HTMLInputElement>('input.pin-a')!, pinA);
      escribir(el.querySelector<HTMLInputElement>('input.pin-b')!, pinB);
    };

    it('muestra el aviso del PIN y la proteccion de datos antes del boton Entrar (RF18)', () => {
      abrir();
      consultar('K7M4XQ');
      abrirUnirse();
      const texto = el.textContent!;
      expect(texto).toContain(GL['entrada.lembra_pin']);
      expect(texto).toContain('Bonobo trata o teu nome');
      const form = el.querySelector('app-unirse form')!;
      const html = form.innerHTML;
      expect(html.indexOf('lembra-pin')).toBeLessThan(html.indexOf('type="submit"'));
      expect(html.indexOf('privacidade')).toBeLessThan(html.indexOf('type="submit"'));
      // Las 6 tallas y la opcion vacia (RF17)
      expect(el.querySelectorAll('#talla option').length).toBe(7);
    });

    it('con dos PIN distintos no se envia nada (RF10)', () => {
      abrir();
      consultar('K7M4XQ');
      abrirUnirse();
      rellenar('4827', '4828');
      enviarFormulario('app-unirse form');
      httpMock.expectNone(UNIRSE);
      expect(el.textContent).toContain(GL['pin.non_coinciden']);
    });

    it('sin sesion: envia el alta, guarda la sesion y va a la bienvenida', () => {
      const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
      abrir();
      consultar('K7M4XQ');
      abrirUnirse();
      rellenar('4827', '4827');
      enviarFormulario('app-unirse form');
      const req = httpMock.expectOne(UNIRSE);
      expect(req.request.body).toEqual({ codigo: 'K7M4XQ', nombre: 'Marta', tallaCamiseta: 'M', pin: '4827' });
      req.flush(
        { debeElegirPin: false, tokenSesion: 'tok-marta', participante: bienvenidaPrueba({ nombre: 'Marta', participanteId: 1001 }) },
        { status: 201, statusText: 'Created' },
      );
      expect(sesion.sesion()?.token).toBe('tok-marta');
      expect(sesion.sesion()?.nombre).toBe('Marta');
      expect(navegar).toHaveBeenCalledWith(['/participante']);
    });

    it('con sesion pide confirmacion antes de enviar: cancelar no envia nada (RF28)', () => {
      abrir({ conSesion: true });
      consultar('K7M4XQ');
      abrirUnirse();
      rellenar('4827', '4827');
      enviarFormulario('app-unirse form');
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
      expect(dialogoConfirmacion().textContent).toContain('pecharase a sesión de Lucía');
      httpMock.expectNone(UNIRSE);

      boton(GL['comun.cancelar'], dialogoConfirmacion())!.click();
      refrescar();
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(false);
      httpMock.expectNone(UNIRSE);
      expect(sesion.sesion()?.token).toBe('tok-lucia');
    });

    it('con sesion, al confirmar y tener exito, la sesion nueva sustituye a la anterior', () => {
      vi.spyOn(router, 'navigate').mockResolvedValue(true);
      abrir({ conSesion: true });
      consultar('K7M4XQ');
      abrirUnirse();
      rellenar('4827', '4827');
      enviarFormulario('app-unirse form');
      boton(GL['comun.confirmar'], dialogoConfirmacion())!.click();
      httpMock
        .expectOne(UNIRSE)
        .flush(
          { debeElegirPin: false, tokenSesion: 'tok-marta', participante: bienvenidaPrueba({ nombre: 'Marta', participanteId: 1001 }) },
          { status: 201, statusText: 'Created' },
        );
      expect(sesion.sesion()?.token).toBe('tok-marta');
    });

    it('una entrada fallida conserva la sesion anterior y muestra el error (RF28)', () => {
      abrir({ conSesion: true });
      consultar('K7M4XQ');
      abrirUnirse();
      rellenar('4827', '4827');
      enviarFormulario('app-unirse form');
      boton(GL['comun.confirmar'], dialogoConfirmacion())!.click();
      httpMock
        .expectOne(UNIRSE)
        .flush({ codigos: ['EQUIPO_COMPLETO'] }, { status: 409, statusText: 'Conflict' });
      refrescar();
      expect(sesion.sesion()?.token).toBe('tok-lucia');
      expect(el.textContent).toContain(GL['erro.EQUIPO_COMPLETO']);
      expect(el.querySelector<HTMLInputElement>('#nome')!.value).toBe('Marta');
    });
  });

  describe('Xa estou no equipo', () => {
    function abrirXaEstou(info = equipoPublicoPrueba({ integrantes: [lucia, marta], plazasLibres: 0 })) {
      consultar('K7M4XQ', info);
      boton(GL['entrada.xa_estou'])!.click();
      refrescar();
    }
    const elegirYEscribir = (indice: number, pin: string) => {
      el.querySelectorAll<HTMLInputElement>('app-xa-estou input[type=radio]')[indice].click();
      escribir(el.querySelector<HTMLInputElement>('#pin')!, pin);
    };

    it('lista los integrantes, pide el PIN con teclado numerico y no muestra la proteccion de datos', () => {
      abrir();
      abrirXaEstou();
      expect(el.querySelectorAll('app-xa-estou input[type=radio]').length).toBe(2);
      const pin = el.querySelector<HTMLInputElement>('#pin')!;
      expect(pin.type).toBe('password');
      expect(pin.getAttribute('inputmode')).toBe('numeric');
      expect(el.textContent).not.toContain('Bonobo trata o teu nome');
    });

    it('envia el id del participante elegido (no el nombre) y el PIN', () => {
      vi.spyOn(router, 'navigate').mockResolvedValue(true);
      abrir();
      abrirXaEstou();
      elegirYEscribir(1, '4827');
      enviarFormulario('app-xa-estou form');
      const req = httpMock.expectOne(XA_ESTOU);
      expect(req.request.body).toEqual({ codigo: 'K7M4XQ', participanteId: 1001, pin: '4827' });
      req.flush({ debeElegirPin: false, tokenSesion: 'tok-marta', participante: bienvenidaPrueba({ nombre: 'Marta' }) });
      expect(sesion.sesion()?.token).toBe('tok-marta');
    });

    it('"Entrar como outra persoa" no ofrece al propio participante en la lista', () => {
      abrir({ conSesion: true });
      consultar('K7M4XQ', equipoPublicoPrueba({ integrantes: [lucia, marta], plazasLibres: 0 }));
      boton(GL['entrada.outra_persoa'])!.click();
      refrescar();
      const nombres = Array.from(el.querySelectorAll('app-xa-estou label.persoa')).map((l) => l.textContent!.trim());
      expect(nombres).toEqual(['Marta']);
    });

    it('con sesion pide confirmacion y cancelar no envia nada', () => {
      abrir({ conSesion: true });
      consultar('H3P9RT', equipoPublicoPrueba({ equipoId: 101, equipoNombre: 'Croquis', integrantes: [marta], plazasLibres: 1 }));
      boton(GL['entrada.xa_estou'])!.click();
      refrescar();
      elegirYEscribir(0, '4827');
      enviarFormulario('app-xa-estou form');
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
      boton(GL['comun.cancelar'], dialogoConfirmacion())!.click();
      refrescar();
      httpMock.expectNone(XA_ESTOU);
      expect(sesion.sesion()?.token).toBe('tok-lucia');
    });

    it('PIN_BLOQUEADO muestra el error con hora y conserva la sesion anterior', () => {
      abrir({ conSesion: true });
      consultar('H3P9RT', equipoPublicoPrueba({ equipoId: 101, integrantes: [marta], plazasLibres: 1 }));
      boton(GL['entrada.xa_estou'])!.click();
      refrescar();
      elegirYEscribir(0, '0000');
      enviarFormulario('app-xa-estou form');
      boton(GL['comun.confirmar'], dialogoConfirmacion())!.click();
      httpMock
        .expectOne(XA_ESTOU)
        .flush(
          { codigos: ['PIN_BLOQUEADO'], reintentarDesde: '2027-06-19T10:42:00Z' },
          { status: 423, statusText: 'Locked' },
        );
      refrescar();
      expect(el.textContent).toContain('Demasiados intentos fallidos');
      expect(el.textContent).not.toContain('{hora}');
      expect(sesion.sesion()?.token).toBe('tok-lucia');
    });

    it('PARTICIPANTE_NO_ENCONTRADO ofrece volver a cargar el equipo, que repite la consulta (RF36)', () => {
      abrir();
      abrirXaEstou();
      elegirYEscribir(0, '4827');
      enviarFormulario('app-xa-estou form');
      httpMock
        .expectOne(XA_ESTOU)
        .flush({ codigos: ['PARTICIPANTE_NO_ENCONTRADO'] }, { status: 404, statusText: 'Not Found' });
      refrescar();
      boton(GL['entrada.recargar'])!.click();
      const req = httpMock.expectOne(CONSULTA);
      req.flush(equipoPublicoPrueba({ integrantes: [lucia], plazasLibres: 1 }));
      refrescar();
      expect(el.textContent).toContain('Lucía xa entrou · queda 1 praza');
    });

    it('debeElegirPin lleva al paso de PIN nuevo sin guardar ninguna sesion (RF38)', () => {
      abrir();
      abrirXaEstou();
      elegirYEscribir(1, '4827');
      enviarFormulario('app-xa-estou form');
      httpMock.expectOne(XA_ESTOU).flush({ debeElegirPin: true, tokenSesion: null, participante: null });
      refrescar();
      expect(el.querySelector('app-pin-novo')).toBeTruthy();
      expect(el.textContent).toContain(GL['entrada.lembra_pin']);
      expect(sesion.tieneSesion()).toBe(false);
      expect(localStorage.getItem('klasifika.participante')).toBeNull();
      // El PIN temporal tampoco se guarda en ningun almacenamiento del navegador.
      expect(JSON.stringify({ ...localStorage, ...sessionStorage })).not.toContain('4827');
    });

    it('el PIN nuevo se envia con el temporal y abre la sesion', () => {
      vi.spyOn(router, 'navigate').mockResolvedValue(true);
      abrir();
      abrirXaEstou();
      elegirYEscribir(1, '4827');
      enviarFormulario('app-xa-estou form');
      httpMock.expectOne(XA_ESTOU).flush({ debeElegirPin: true, tokenSesion: null, participante: null });
      refrescar();

      escribir(el.querySelector<HTMLInputElement>('input.pin-a')!, '8901');
      escribir(el.querySelector<HTMLInputElement>('input.pin-b')!, '8902');
      enviarFormulario('app-pin-novo form');
      httpMock.expectNone(PIN_NOVO);
      expect(el.textContent).toContain(GL['pin.non_coinciden']);

      escribir(el.querySelector<HTMLInputElement>('input.pin-b')!, '8901');
      enviarFormulario('app-pin-novo form');
      const req = httpMock.expectOne(PIN_NOVO);
      expect(req.request.body).toEqual({
        codigo: 'K7M4XQ',
        participanteId: 1001,
        pinActual: '4827',
        pinNovo: '8901',
      });
      req.flush({ debeElegirPin: false, tokenSesion: 'tok-marta', participante: bienvenidaPrueba({ nombre: 'Marta' }) });
      expect(sesion.sesion()?.token).toBe('tok-marta');
    });
  });

  describe('competicion individual (spec 004)', () => {
    const lucia1 = { id: 1000, nombre: 'Lucía' };
    const pepe = bienvenidaIndividualPrueba({ nombre: 'Pepe', equipoNombre: 'Pepe', equipoId: 105, participanteId: 1005 });

    function abrirConSesion(b = bienvenidaIndividualPrueba()) {
      sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok-' + b.nombre, participante: b });
      fixture = TestBed.createComponent(EntradaComponent);
      el = fixture.nativeElement;
      fixture.detectChanges();
      httpMock.expectOne(YO).flush(b);
      refrescar();
    }
    const rellenarPin = () => {
      escribir(el.querySelector<HTMLInputElement>('input.pin-a')!, '4827');
      escribir(el.querySelector<HTMLInputElement>('input.pin-b')!, '4827');
    };

    it('sin sesion y sin nadie dentro: nombre, categoria, sin integrantes ni plazas y solo "Entrar"', () => {
      abrir();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba());
      expect(el.querySelector('h1')!.textContent).toContain('Lucía');
      expect(el.textContent).toContain('Feminina');
      expect(el.querySelector('.integrantes')).toBeNull();
      expect(el.textContent).not.toContain('praza');
      expect(boton('Entrar')).toBeTruthy();
      expect(boton('Xa entrei antes')).toBeUndefined();
      expect(boton(GL['entrada.unirme'])).toBeUndefined();
    });

    it('si ya entro: solo "Xa entrei antes"', () => {
      abrir();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba({ integrantes: [lucia1], plazasLibres: 0 }));
      expect(boton('Xa entrei antes')).toBeTruthy();
      expect(boton('Entrar')).toBeUndefined();
      expect(el.querySelector('.integrantes')).toBeNull();
    });

    it('con su propia sesion: solo "Continuar como Lucía"', () => {
      abrirConSesion();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba({ integrantes: [lucia1], plazasLibres: 0 }));
      expect(el.textContent).toContain('Neste móbil estás como Lucía');
      expect(boton('Continuar como Lucía')).toBeTruthy();
      expect(boton(GL['entrada.outra_persoa'])).toBeUndefined();
      expect(boton('Xa entrei antes')).toBeUndefined();
      expect(boton('Entrar')).toBeUndefined();
    });

    it('con la sesion de otra persona: "Neste móbil estás como Pepe" sin parentesis y pide confirmacion', () => {
      abrirConSesion(pepe);
      consultar('K7M4XQ', equipoPublicoIndividualPrueba());
      expect(el.textContent).toContain('Neste móbil estás como Pepe');
      expect(el.textContent).not.toContain('Pepe (');
      expect(boton('Continuar como Pepe')).toBeTruthy();
      boton('Entrar')!.click();
      refrescar();
      rellenarPin();
      enviarFormulario('app-unirse form');
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
      httpMock.expectNone(UNIRSE);
    });

    it('con la sesion de otra persona y la inscripcion ya usada: ofrece "Xa entrei antes"', () => {
      abrirConSesion(pepe);
      consultar('K7M4XQ', equipoPublicoIndividualPrueba({ integrantes: [lucia1], plazasLibres: 0 }));
      expect(boton('Continuar como Pepe')).toBeTruthy();
      expect(boton('Xa entrei antes')).toBeTruthy();
    });

    it('"Entrar" pide solo talla y PIN y envia nombre null', () => {
      vi.spyOn(router, 'navigate').mockResolvedValue(true);
      abrir();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba());
      boton('Entrar')!.click();
      refrescar();
      expect(el.querySelector('#nome')).toBeNull();
      const select = el.querySelector<HTMLSelectElement>('#talla')!;
      select.value = 'M';
      select.dispatchEvent(new Event('change'));
      rellenarPin();
      enviarFormulario('app-unirse form');
      const req = httpMock.expectOne(UNIRSE);
      expect(req.request.body).toEqual({ codigo: 'K7M4XQ', nombre: null, tallaCamiseta: 'M', pin: '4827' });
      req.flush(
        { debeElegirPin: false, tokenSesion: 'tok-lucia', participante: bienvenidaIndividualPrueba() },
        { status: 201, statusText: 'Created' },
      );
      expect(sesion.sesion()?.individual).toBe(true);
    });

    it('EQUIPO_COMPLETO sugiere "Xa entrei antes"', () => {
      abrir();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba());
      boton('Entrar')!.click();
      refrescar();
      rellenarPin();
      enviarFormulario('app-unirse form');
      httpMock.expectOne(UNIRSE).flush({ codigos: ['EQUIPO_COMPLETO'] }, { status: 409, statusText: 'Conflict' });
      refrescar();
      expect(el.textContent).toContain('Esta inscrición xa está en uso. Se é túa, usa «Xa entrei antes».');
    });

    it('"Xa entrei antes" entra solo con el PIN (sin elegir nombre)', () => {
      vi.spyOn(router, 'navigate').mockResolvedValue(true);
      abrir();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba({ integrantes: [lucia1], plazasLibres: 0 }));
      boton('Xa entrei antes')!.click();
      refrescar();
      expect(el.querySelector('app-xa-estou input[type=radio]')).toBeNull();
      escribir(el.querySelector<HTMLInputElement>('#pin')!, '4827');
      enviarFormulario('app-xa-estou form');
      const req = httpMock.expectOne(XA_ESTOU);
      expect(req.request.body).toEqual({ codigo: 'K7M4XQ', participanteId: 1000, pin: '4827' });
      req.flush({ debeElegirPin: false, tokenSesion: 'tok-lucia', participante: bienvenidaIndividualPrueba() });
      expect(sesion.sesion()?.token).toBe('tok-lucia');
    });

    it('PARTICIPANTE_NO_ENCONTRADO ofrece "Volver cargar" sin mencionar el equipo', () => {
      abrir();
      consultar('K7M4XQ', equipoPublicoIndividualPrueba({ integrantes: [lucia1], plazasLibres: 0 }));
      boton('Xa entrei antes')!.click();
      refrescar();
      escribir(el.querySelector<HTMLInputElement>('#pin')!, '4827');
      enviarFormulario('app-xa-estou form');
      httpMock
        .expectOne(XA_ESTOU)
        .flush({ codigos: ['PARTICIPANTE_NO_ENCONTRADO'] }, { status: 404, statusText: 'Not Found' });
      refrescar();
      expect(el.textContent).toContain(GL['entrada.individual.recargar.axuda']);
      expect(el.textContent).not.toContain('equipo');
      boton(GL['entrada.individual.recargar'])!.click();
      httpMock.expectOne(CONSULTA).flush(equipoPublicoIndividualPrueba({ integrantes: [lucia1], plazasLibres: 0 }));
    });
  });
});
