import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AvisoService } from '../../core/avisos/aviso.service';
import { GL } from '../../core/i18n/gl';
import { participanteInterceptor } from '../../core/participante/participante.interceptor';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { bienvenidaIndividualPrueba, bienvenidaPrueba } from '../../testing/datos-prueba';
import { BienvenidaComponent } from './bienvenida.component';

describe('BienvenidaComponent', () => {
  let fixture: ComponentFixture<BienvenidaComponent>;
  let httpMock: HttpTestingController;
  let sesion: SesionParticipanteService;
  let el: HTMLElement;

  const URL = '/api/participante/yo';

  const escribir = (input: HTMLInputElement, valor: string) => {
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  };
  const boton = (texto: string) =>
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto);
  const editar = () => {
    boton(GL['benvida.editar'])!.click();
    fixture.detectChanges();
    fixture.detectChanges();
  };
  const enviarFormulario = () =>
    el.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));

  function cargar(respuesta: ReturnType<typeof bienvenidaPrueba> = bienvenidaPrueba()) {
    fixture = TestBed.createComponent(BienvenidaComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    httpMock.expectOne(URL).flush(respuesta);
    fixture.detectChanges();
    fixture.detectChanges();
  }

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([participanteInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    sesion = TestBed.inject(SesionParticipanteService);
    sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok', participante: bienvenidaPrueba() });
  });

  afterEach(() => httpMock.verify());

  it('carga la bienvenida con equipo, categoria, integrantes y los datos en solo lectura', () => {
    cargar();
    expect(httpMock.match(() => true)).toEqual([]);
    expect(el.textContent).toContain('Rocainómanas');
    expect(el.textContent).toContain('Mixta');
    expect(el.textContent).toContain('San Granito 2027');
    expect(el.querySelector('input')).toBeNull();
    expect(el.querySelector('select')).toBeNull();
    const datos = el.querySelector('.datos')!.textContent!;
    expect(datos).toContain(GL['benvida.nome']);
    expect(datos).toContain('Lucía');
    expect(datos).toContain(GL['benvida.talla']);
    expect(datos).toContain('M');
  });

  it('sin talla, la vista dice "Sen talla"', () => {
    cargar(bienvenidaPrueba({ tallaCamiseta: null }));
    expect(el.querySelector('.datos')!.textContent).toContain(GL['entrada.sen_talla']);
  });

  it('muestra el aviso que dejó otra pantalla (RESULTADOS_CERRADOS) una sola vez', () => {
    TestBed.inject(AvisoService).poner('erro.RESULTADOS_CERRADOS');
    cargar();
    expect(el.textContent).toContain(GL['erro.RESULTADOS_CERRADOS']);
    expect(TestBed.inject(AvisoService).pendiente()).toBeNull();
  });

  it('en individual: sin "Equipo" ni "Integrantes", nombre como texto sin aviso en la vista', () => {
    cargar(bienvenidaIndividualPrueba());
    expect(el.textContent).not.toContain(GL['benvida.equipo']);
    expect(el.textContent).not.toContain(GL['benvida.integrantes']);
    expect(el.textContent).toContain('Bloque de iniciación');
    expect(el.textContent).toContain('Feminina');
    expect(el.querySelector('.datos')!.textContent).toContain('Lucía');
    expect(el.textContent).not.toContain(GL['benvida.nome_organizacion']);
  });

  it('en individual, Editar solo deja la talla y el nombre como texto con el aviso; Gardar envia la talla', () => {
    cargar(bienvenidaIndividualPrueba());
    editar();
    expect(el.querySelector('#nome')).toBeNull();
    expect(el.querySelector('.nome-fixo')!.textContent).toContain('Lucía');
    expect(el.textContent).toContain(GL['benvida.nome_organizacion']);
    expect(document.activeElement).toBe(el.querySelector('#talla'));

    const select = el.querySelector<HTMLSelectElement>('#talla')!;
    select.value = 'L';
    select.dispatchEvent(new Event('change'));
    enviarFormulario();
    const req = httpMock.expectOne({ url: URL, method: 'PUT' });
    expect(req.request.body).toEqual({ nombre: 'Lucía', tallaCamiseta: 'L' });
    req.flush(bienvenidaIndividualPrueba({ tallaCamiseta: 'L' }));
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['benvida.gardado']);
    expect(el.textContent).not.toContain(GL['benvida.nome_organizacion']);
  });

  it('en parejas, Editar abre el formulario con los valores actuales, sin aviso de la organizacion y con el foco en el nombre', () => {
    cargar();
    editar();
    const nome = el.querySelector<HTMLInputElement>('#nome')!;
    expect(nome.readOnly).toBe(false);
    expect(nome.value).toBe('Lucía');
    expect(el.querySelector<HTMLSelectElement>('#talla')!.value).toBe('M');
    expect(el.textContent).not.toContain(GL['benvida.nome_organizacion']);
    expect(document.activeElement).toBe(nome);
    expect(boton(GL['benvida.editar'])).toBeUndefined();
    expect(boton(GL['benvida.comprobar'])).toBeUndefined();
    expect(boton(GL['comun.gardar'])).toBeDefined();
    expect(boton(GL['comun.cancelar'])).toBeDefined();
  });

  it('un 401 SESION_NO_VALIDA lleva a la pantalla de sesion no valida y borra la sesion', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(BienvenidaComponent);
    fixture.detectChanges();
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(navegar).toHaveBeenCalledWith(['/participante/sesion-non-valida']);
    expect(sesion.tieneSesion()).toBe(false);
  });

  it('un 401 SESION_FINALIZADA lleva a la pantalla de competicion rematada', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(BienvenidaComponent);
    fixture.detectChanges();
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(navegar).toHaveBeenCalledWith(['/participante/competicion-rematada']);
  });

  it('en EN_CURSO lleva a la pantalla de bloques (RF23)', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    cargar(bienvenidaPrueba({ edicionPermitida: false, estadoCompeticion: 'EN_CURSO' }));
    expect(navegar).toHaveBeenCalledWith(['/participante/bloques'], { replaceUrl: true });
  });

  it('en FINALIZADA lleva a "Clasificación" con replaceUrl (RF3, RF19)', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    cargar(bienvenidaPrueba({ edicionPermitida: false, estadoCompeticion: 'FINALIZADA' }));
    expect(navegar).toHaveBeenCalledWith(['/participante/clasificacion'], { replaceUrl: true });
  });

  it('al redirigir (EN_CURSO o FINALIZADA) no consume el aviso pendiente: se queda para la pantalla de destino (D49)', () => {
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.inject(AvisoService).poner('erro.RESULTADOS_CERRADOS');
    cargar(bienvenidaPrueba({ edicionPermitida: false, estadoCompeticion: 'FINALIZADA' }));
    expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.RESULTADOS_CERRADOS');
  });

  it('en INSCRIPCION_ABIERTA se queda en la bienvenida', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    cargar(bienvenidaPrueba({ estadoCompeticion: 'INSCRIPCION_ABIERTA' }));
    expect(navegar).not.toHaveBeenCalled();
  });

  it('con edicionPermitida falso no hay Editar ni campos ni texto de solo lectura (RF1)', () => {
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    cargar(bienvenidaPrueba({ edicionPermitida: false, estadoCompeticion: 'EN_CURSO' }));
    expect(boton(GL['benvida.editar'])).toBeUndefined();
    expect(el.textContent).not.toContain(GL['erro.EDICION_PARTICIPANTE_CERRADA']);
    expect(el.querySelector('input')).toBeNull();
  });

  it('con edicionPermitida, la vista tiene Editar', () => {
    cargar();
    expect(boton(GL['benvida.editar'])).toBeDefined();
  });

  it('guardar envia nombre y talla, cierra con los datos del servidor y la cabecera cambia (RF3, RF42)', () => {
    cargar();
    editar();
    escribir(el.querySelector<HTMLInputElement>('#nome')!, 'Lucía R.');
    const talla = el.querySelector<HTMLSelectElement>('#talla')!;
    talla.value = 'S';
    talla.dispatchEvent(new Event('change'));
    enviarFormulario();
    fixture.detectChanges();
    expect((boton(GL['comun.gardar']) as HTMLButtonElement).disabled).toBe(true);
    expect((boton(GL['comun.cancelar']) as HTMLButtonElement).disabled).toBe(true);

    const req = httpMock.expectOne(URL);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ nombre: 'Lucía R.', tallaCamiseta: 'S' });
    expect(req.request.headers.get('Authorization')).toBe('Bearer tok');
    req.flush(bienvenidaPrueba({ nombre: 'Lucía R.', tallaCamiseta: 'S' }));
    fixture.detectChanges();

    expect(el.querySelector('form')).toBeNull();
    expect(el.querySelector('.datos')!.textContent).toContain('Lucía R.');
    expect(sesion.sesion()?.nombre).toBe('Lucía R.');
    expect(el.textContent).toContain(GL['benvida.gardado']);
    expect(boton(GL['benvida.comprobar'])).toBeDefined();
  });

  it('dejar la talla vacia envia null', () => {
    cargar();
    editar();
    const talla = el.querySelector<HTMLSelectElement>('#talla')!;
    talla.value = '';
    talla.dispatchEvent(new Event('change'));
    enviarFormulario();
    const req = httpMock.expectOne(URL);
    expect(req.request.body).toEqual({ nombre: 'Lucía', tallaCamiseta: null });
    req.flush(bienvenidaPrueba({ tallaCamiseta: null }));
  });

  it('Gardar sin cambios tambien envia, y "Datos gardados." desaparece al pulsar Editar', () => {
    cargar();
    editar();
    enviarFormulario();
    const req = httpMock.expectOne({ url: URL, method: 'PUT' });
    expect(req.request.body).toEqual({ nombre: 'Lucía', tallaCamiseta: 'M' });
    req.flush(bienvenidaPrueba());
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['benvida.gardado']);
    editar();
    expect(el.textContent).not.toContain(GL['benvida.gardado']);
  });

  it('Cancelar no envia nada, vuelve a los datos de antes y al reabrir salen los guardados', () => {
    cargar();
    editar();
    escribir(el.querySelector<HTMLInputElement>('#nome')!, 'Otra');
    const talla = el.querySelector<HTMLSelectElement>('#talla')!;
    talla.value = 'XL';
    talla.dispatchEvent(new Event('change'));
    boton(GL['comun.cancelar'])!.click();
    fixture.detectChanges();
    expect(httpMock.match(() => true)).toEqual([]);
    expect(el.querySelector('form')).toBeNull();
    expect(el.querySelector('.datos')!.textContent).toContain('Lucía');
    expect(el.querySelector('.datos')!.textContent).not.toContain('XL');
    editar();
    expect(el.querySelector<HTMLInputElement>('#nome')!.value).toBe('Lucía');
    expect(el.querySelector<HTMLSelectElement>('#talla')!.value).toBe('M');
  });

  describe('EDICION_PARTICIPANTE_CERRADA al guardar (RF4)', () => {
    const rechazar = () => {
      cargar();
      editar();
      enviarFormulario();
      httpMock
        .expectOne({ url: URL, method: 'PUT' })
        .flush({ codigos: ['EDICION_PARTICIPANTE_CERRADA'] }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();
    };

    it('con EN_CURSO, relee y lleva a Bloques con el aviso', () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      rechazar();
      expect(el.querySelector('form')).toBeNull();
      httpMock
        .expectOne({ url: URL, method: 'GET' })
        .flush(bienvenidaPrueba({ estadoCompeticion: 'EN_CURSO', edicionPermitida: false }));
      expect(navegar).toHaveBeenCalledWith(['/participante/bloques'], { replaceUrl: true });
      expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.EDICION_PARTICIPANTE_CERRADA');
    });

    it('con FINALIZADA, relee y lleva a Clasificación con el aviso (RF19)', () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      rechazar();
      httpMock
        .expectOne({ url: URL, method: 'GET' })
        .flush(bienvenidaPrueba({ estadoCompeticion: 'FINALIZADA', edicionPermitida: false }));
      expect(navegar).toHaveBeenCalledWith(['/participante/clasificacion'], { replaceUrl: true });
      expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.EDICION_PARTICIPANTE_CERRADA');
    });

    it('si la relectura falla por red, avisa de la conexion y no deja aviso pendiente', () => {
      vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      rechazar();
      httpMock.expectOne({ url: URL, method: 'GET' }).error(new ProgressEvent('error'), { status: 0 });
      fixture.detectChanges();
      expect(el.querySelector('.comprobacion')!.textContent).toContain(GL['benvida.comprobar_erro']);
      expect(TestBed.inject(AvisoService).pendiente()).toBeNull();
    });

    it('durante la relectura el boton esta desactivado y, al terminar sin navegar, se reactiva', () => {
      vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      rechazar();
      const b = boton(GL['benvida.comprobando']) as HTMLButtonElement;
      expect(b.disabled).toBe(true);
      b.click();
      const req = httpMock.expectOne({ url: URL, method: 'GET' });
      req.flush(bienvenidaPrueba());
      fixture.detectChanges();
      expect((boton(GL['benvida.comprobar']) as HTMLButtonElement).disabled).toBe(false);
    });
  });

  it('SESION_NO_VALIDA al guardar lleva a su pantalla', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    cargar();
    editar();
    enviarFormulario();
    httpMock
      .expectOne({ url: URL, method: 'PUT' })
      .flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
    expect(navegar).toHaveBeenCalledWith(['/participante/sesion-non-valida']);
  });

  describe('estado de la inscripcion y "Comprobar de novo" (RF6, RF7)', () => {
    const comprobar = () => boton(GL['benvida.comprobar']) ?? boton(GL['benvida.comprobando'])!;

    it('en parejas, la marca y el texto van antes de la tarjeta de la competicion', () => {
      cargar();
      const marca = el.querySelector('.estado-competicion.inscricion')!;
      expect(marca.textContent).toContain(GL['estado.INSCRIPCION_ABIERTA']);
      const estado = el.querySelector('.estado')!;
      expect(estado.textContent).toContain(GL['benvida.estado.parellas']);
      const tarjeta = el.querySelector('.competicion')!.closest('.tarjeta')!;
      expect(
        estado.compareDocumentPosition(tarjeta) & Node.DOCUMENT_POSITION_FOLLOWING,
      ).toBeTruthy();
      expect(comprobar()).toBeDefined();
    });

    it('en individual, el texto de individual y sin "equipo"', () => {
      cargar(bienvenidaIndividualPrueba());
      const estado = el.querySelector('.estado')!;
      expect(estado.textContent).toContain(GL['benvida.estado.individual']);
      expect(estado.textContent).not.toContain('equipo');
    });

    it('en EN_CURSO no hay bloque de estado', () => {
      vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      cargar(bienvenidaPrueba({ estadoCompeticion: 'EN_CURSO', edicionPermitida: false }));
      expect(el.querySelector('.estado')).toBeNull();
    });

    it('mientras lee, el boton esta desactivado con "Comprobando…" y un segundo clic no hace otra peticion', () => {
      cargar();
      comprobar().click();
      fixture.detectChanges();
      const b = comprobar() as HTMLButtonElement;
      expect(b.textContent?.trim()).toBe(GL['benvida.comprobando']);
      expect(b.disabled).toBe(true);
      b.click();
      const req = httpMock.expectOne(URL);
      expect(req.request.method).toBe('GET');
      req.flush(bienvenidaPrueba());
    });

    it('EN_CURSO lleva a Bloques', () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      cargar();
      comprobar().click();
      httpMock.expectOne(URL).flush(bienvenidaPrueba({ estadoCompeticion: 'EN_CURSO', edicionPermitida: false }));
      expect(navegar).toHaveBeenCalledWith(['/participante/bloques'], { replaceUrl: true });
    });

    it('FINALIZADA lleva a Clasificación', () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      cargar();
      comprobar().click();
      httpMock.expectOne(URL).flush(bienvenidaPrueba({ estadoCompeticion: 'FINALIZADA', edicionPermitida: false }));
      expect(navegar).toHaveBeenCalledWith(['/participante/clasificacion'], { replaceUrl: true });
    });

    it('sigue abierta: refresca datos y cabecera y avisa de que no ha empezado', () => {
      cargar();
      comprobar().click();
      httpMock.expectOne(URL).flush(bienvenidaPrueba({ nombre: 'Lucía R.' }));
      fixture.detectChanges();
      expect(el.querySelector('.datos')!.textContent).toContain('Lucía R.');
      expect(sesion.sesion()?.nombre).toBe('Lucía R.');
      expect(el.querySelector('.comprobacion')!.textContent).toContain(GL['benvida.non_empezou']);
      expect((comprobar() as HTMLButtonElement).disabled).toBe(false);
    });

    it('sin conexion: avisa, no cambia los datos y el boton vuelve a estar activo', () => {
      cargar();
      comprobar().click();
      httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
      fixture.detectChanges();
      expect(el.querySelector('.comprobacion')!.textContent).toContain(GL['benvida.comprobar_erro']);
      expect(el.querySelector('.datos')!.textContent).toContain('Lucía');
      expect((comprobar() as HTMLButtonElement).disabled).toBe(false);
    });

    it('SESION_FINALIZADA y SESION_NO_VALIDA llevan a sus pantallas', () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
      cargar();
      comprobar().click();
      httpMock
        .expectOne(URL)
        .flush({ codigos: ['SESION_FINALIZADA'] }, { status: 401, statusText: 'Unauthorized' });
      expect(navegar).toHaveBeenCalledWith(['/participante/competicion-rematada']);

      fixture.detectChanges();
      comprobar().click();
      httpMock
        .expectOne(URL)
        .flush({ codigos: ['SESION_NO_VALIDA'] }, { status: 401, statusText: 'Unauthorized' });
      expect(navegar).toHaveBeenCalledWith(['/participante/sesion-non-valida']);
    });

    it('borra "Datos gardados." y el aviso que llegó de otra pantalla', () => {
      TestBed.inject(AvisoService).poner('erro.RESULTADOS_CERRADOS');
      cargar();
      editar();
      enviarFormulario();
      httpMock.expectOne({ url: URL, method: 'PUT' }).flush(bienvenidaPrueba());
      fixture.detectChanges();
      expect(el.textContent).toContain(GL['benvida.gardado']);
      expect(el.textContent).toContain(GL['erro.RESULTADOS_CERRADOS']);

      comprobar().click();
      httpMock.expectOne({ url: URL, method: 'GET' }).flush(bienvenidaPrueba());
      fixture.detectChanges();
      expect(el.textContent).not.toContain(GL['benvida.gardado']);
      expect(el.textContent).not.toContain(GL['erro.RESULTADOS_CERRADOS']);
    });
  });

  it('un error al guardar se muestra y deja el formulario abierto con lo escrito', () => {
    cargar();
    editar();
    escribir(el.querySelector<HTMLInputElement>('#nome')!, 'Marta');
    enviarFormulario();
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['NOMBRE_PARTICIPANTE_DUPLICADO'] }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['erro.NOMBRE_PARTICIPANTE_DUPLICADO']);
    expect(el.querySelector<HTMLInputElement>('#nome')!.value).toBe('Marta');
    expect(sesion.sesion()?.nombre).toBe('Lucía');
    expect((boton(GL['comun.gardar']) as HTMLButtonElement).disabled).toBe(false);
  });

  it('un error de red al guardar deja el formulario abierto con lo escrito', () => {
    cargar();
    editar();
    escribir(el.querySelector<HTMLInputElement>('#nome')!, 'Marta');
    enviarFormulario();
    httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['erro.SEN_CONEXION']);
    expect(el.querySelector<HTMLInputElement>('#nome')!.value).toBe('Marta');
  });
});
