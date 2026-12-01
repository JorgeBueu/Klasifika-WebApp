import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AvisoService } from '../../../core/avisos/aviso.service';
import { BorradoDatos, CompeticionDetalle, EstadoCompeticion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import {
  clasificacionPrueba,
  detallePrueba,
  fichaEquipoPrueba,
  listaEquiposPrueba,
  listaFiltrosPrueba,
} from '../../../testing/datos-prueba';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { FETCH } from '../../../core/directo/fetch.token';
import { CompeticionComponent } from './competicion.component';

describe('CompeticionComponent', () => {
  let fixture: ComponentFixture<CompeticionComponent>;
  let httpMock: HttpTestingController;
  let navegar: ReturnType<typeof vi.spyOn>;
  let el: HTMLElement;

  const URL = '/api/competiciones/1';
  const URL_EQUIPOS = '/api/competiciones/1/equipos';
  const URL_CLASIFICACION = `${URL}/resultados/clasificacion`;

  /** El apartado por defecto de cada estado (RF3), escrito aqui a mano para no depender del codigo que se prueba. */
  const POR_DEFECTO: Record<EstadoCompeticion, string> = {
    BORRADOR: 'paso-1',
    INSCRIPCION_ABIERTA: 'parellas',
    EN_CURSO: 'resultados',
    FINALIZADA: 'resultados',
  };

  function refrescar() {
    fixture.detectChanges();
    fixture.detectChanges();
  }

  /** Atiende las lecturas que hace cada apartado al pintarse (los demas no piden nada). */
  function atender(apartado: string, estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA') {
    switch (apartado) {
      case 'paso-2':
      case 'vias-monitores':
        httpMock.expectOne('/api/monitores').flush([]);
        httpMock.expectOne(`${URL}/vias`).flush([]);
        break;
      case 'parellas':
      case 'participantes':
        httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba(estado));
        break;
      case 'resultados':
        httpMock.expectOne(URL_CLASIFICACION).flush(clasificacionPrueba({ estadoCompeticion: estado }));
        break;
    }
    refrescar();
  }

  /** Abre la pantalla en un apartado (por defecto, el del estado) y atiende la carga y lo que ese apartado lee. */
  function cargar(estado: EstadoCompeticion, cambios: Partial<CompeticionDetalle> = {}, apartado = POR_DEFECTO[estado]) {
    abrir(apartado);
    httpMock.expectOne(URL).flush(detallePrueba(estado, cambios));
    refrescar();
    atender(apartado, estado);
    el = fixture.nativeElement;
  }

  /** Crea el componente con el apartado de la direccion (null = direccion sin apartado) y deja pendiente el GET. */
  function abrir(apartado: string | null) {
    fixture = TestBed.createComponent(CompeticionComponent);
    fixture.componentRef.setInput('id', '1');
    if (apartado !== null) {
      fixture.componentRef.setInput('apartado', apartado);
    }
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const boton = (texto: string, ambito: ParentNode = el) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto);
  /** Un boton del cambio de estado, arriba a la derecha, en la linea de "Volver" (V-2). */
  const botonArriba = (texto: string) => {
    const zona = el.querySelector('.linea-superior app-boton-estado');
    return zona ? (boton(texto, zona) as HTMLButtonElement | undefined) : undefined;
  };
  /** Un boton del final del formulario o de los monitores (V-3). */
  const botonFinal = (texto: string) => {
    const zona = el.querySelector('app-acciones-final');
    return zona ? (boton(texto, zona) as HTMLButtonElement | undefined) : undefined;
  };
  /** `a` va antes que `b` en el documento. */
  const antes = (a: Element, b: Element) => !!(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING);
  const pestana = (texto: string) => boton(texto, el.querySelector('app-navegacion-competicion')!);
  const campo = (id: string) => el.querySelector<HTMLInputElement>('#' + id)!;
  const escribir = (id: string, valor: string) => {
    const c = campo(id);
    c.value = valor;
    c.dispatchEvent(new Event('input'));
  };
  /** El diálogo propio de la pantalla (hijo directo, no el de la lista de parejas). */
  const dialogo = () => el.querySelector(':scope > app-dialogo-confirmacion dialog')!;
  const texto = () => el.textContent!.replace(/\s+/g, ' ');
  /**
   * "Finalizar" (spec 010, RF25, D47): primero relee la competición y solo entonces abre el diálogo.
   * Atiende esa lectura (por defecto, EN_CURSO y sin ocultar) y deja el diálogo abierto.
   */
  const pedirFinalizar = (cambios: Partial<CompeticionDetalle> = {}) => {
    botonArriba(GL['competicion.finalizar'])!.click();
    refrescar();
    httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO', cambios));
    refrescar();
  };
  const fallo = (codigos: string[], status = 409, extra: object = {}) => ({
    cuerpo: { codigos, ...extra },
    opciones: { status, statusText: 'Error' },
  });
  const rechazar = (url: string, codigos: string[], status = 409, extra: object = {}) => {
    const f = fallo(codigos, status, extra);
    httpMock.expectOne(url).flush(f.cuerpo, f.opciones);
    refrescar();
  };
  /** Nombres de las pestanas que se ven, en orden. */
  const pestanas = () =>
    Array.from(el.querySelectorAll('app-navegacion-competicion nav button')).map((b) => b.textContent!.trim());
  const activa = () => el.querySelector('app-navegacion-competicion [aria-current]')?.textContent?.trim();

  const PUNTOS = {
    BLOQUE_INTENTO_1: 10,
    BLOQUE_INTENTO_2: 8,
    BLOQUE_INTENTO_3: 5,
    VIA_ZONA_1: 5,
    VIA_ZONA_2: 10,
    VIA_ZONA_3: 20,
    VIA_SIN_ZONA: 0,
  };
  const CUERPO = {
    nombre: 'San Granito 2027',
    fechaEvento: '2027-06-19',
    personasPorEquipo: 2,
    numBloques: 16,
    numVias: 10,
    numIntentos: 3,
    numZonas: 3,
    puntos: PUNTOS,
    version: 3,
  };

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        // El directo de "Resultados" no llega a ninguna parte: su canal se queda esperando (se prueba aparte).
        { provide: FETCH, useValue: () => new Promise(() => undefined) },
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    // Imita lo que hace el router de verdad: navegar a `/competiciones/1/<apartado>` cambia el input `apartado`.
    navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockImplementation(((comandos: unknown[]) => {
      if (fixture && comandos.length >= 3) {
        fixture.componentRef.setInput('apartado', comandos[2]);
        // los niveles de "Resultados" llevan además `equipoId` y `pruebaId` en la dirección (spec 009, RF24)
        fixture.componentRef.setInput('equipoId', comandos[4] === undefined ? undefined : String(comandos[4]));
        fixture.componentRef.setInput('pruebaId', comandos[6] === undefined ? undefined : String(comandos[6]));
      }
      return Promise.resolve(true);
    }) as never);
  });

  afterEach(() => httpMock.verify());

  // ---- Cabecera y barra de estados (RF1) ----

  for (const estado of ['BORRADOR', 'INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'] as const) {
    it(`en ${estado} se ve la cabecera con la barra de estados, sin botones`, () => {
      cargar(estado);
      expect(el.querySelector('h1')!.textContent).toContain('San Granito 2027');
      expect(el.querySelector('app-cabecera-competicion')!.textContent).toContain('19/06/2027');
      const pasos = el.querySelectorAll('app-barra-estados .paso');
      expect(pasos.length).toBe(4);
      expect(el.querySelector('app-barra-estados .paso.actual')!.textContent).toContain(GL['estado.' + estado]);
      expect(el.querySelector('app-barra-estados button')).toBeNull();
    });
  }

  // ---- Navegacion de cada estado (RF2) ----

  describe('navegacion por estado', () => {
    it('BORRADOR: dos pestanas solo visuales, sin botones', () => {
      cargar('BORRADOR');
      expect(el.querySelector('app-navegacion-competicion nav')).toBeNull();
      expect(el.querySelector('app-navegacion-competicion button')).toBeNull();
      expect(el.querySelectorAll('app-navegacion-competicion ol.pasos > li').length).toBe(2);
    });

    it('BORRADOR: pulsar la pestana "Vias e monitores" no navega', () => {
      cargar('BORRADOR');
      const segunda = el.querySelectorAll<HTMLElement>('app-navegacion-competicion ol.pasos > li')[1];
      segunda.click();
      refrescar();
      expect(navegar).not.toHaveBeenCalled();
    });

    it('INSCRIPCION_ABIERTA: cuatro pestanas con "Parellas" activa', () => {
      cargar('INSCRIPCION_ABIERTA');
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Parellas', 'Público']);
      expect(activa()).toBe('Parellas');
    });

    it('EN_CURSO: cinco pestanas con "Resultados" activa', () => {
      cargar('EN_CURSO');
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Parellas', 'Resultados', 'Público']);
      expect(activa()).toBe('Resultados');
    });

    it('FINALIZADA: cinco pestanas con "Resultados" activa (RF6)', () => {
      cargar('FINALIZADA');
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Parellas', 'Resultados', 'Público']);
      expect(activa()).toBe('Resultados');
      expect(el.querySelector('app-resultados app-clasificacion h2')!.textContent!.trim()).toBe('Clasificación final · Mixta');
    });

    it('en individual la pestana se llama "Participantes" y no hay titulo propio de la lista', () => {
      cargar('INSCRIPCION_ABIERTA', { personasPorEquipo: 1 });
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Participantes', 'Público']);
      expect(activa()).toBe('Participantes');
      expect(el.querySelector(':scope > h2')).toBeNull();
      expect(texto()).not.toContain(GL['competicion.parellas']);
    });

    for (const estado of ['BORRADOR', 'INSCRIPCION_ABIERTA'] as const) {
      it(`en ${estado} no se ofrece el apartado "Resultados"`, () => {
        cargar(estado);
        expect(el.querySelector('app-resultados')).toBeNull();
        expect(pestana(GL['resultados.titulo'])).toBeUndefined();
      });
    }
  });

  // ---- Apartado por defecto, direccion y correcciones (RF3, RF4) ----

  describe('apartado de la direccion', () => {
    for (const estado of ['BORRADOR', 'INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'] as const) {
      it(`al entrar en ${estado} sin apartado navega al de por defecto (${POR_DEFECTO[estado]}) con replaceUrl`, () => {
        abrir(null);
        httpMock.expectOne(URL).flush(detallePrueba(estado));
        refrescar();
        expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', POR_DEFECTO[estado]], { replaceUrl: true });
        atender(POR_DEFECTO[estado], estado);
      });
    }

    it('justo despues de crear (sin apartado, BORRADOR) lleva al paso 1', () => {
      abrir(null);
      httpMock.expectOne(URL).flush(detallePrueba('BORRADOR'));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], { replaceUrl: true });
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      atender('paso-1');
    });

    it('en individual, sin apartado, entra en "participantes"', () => {
      abrir(null);
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { personasPorEquipo: 1 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'participantes'], { replaceUrl: true });
      atender('participantes');
    });

    it('no navega mientras se esta cargando la competicion', () => {
      abrir(null);
      refrescar();
      expect(navegar).not.toHaveBeenCalled();
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA'));
      refrescar();
      atender('parellas');
    });

    it('un apartado que no existe en el estado lleva al de por defecto, sin error', () => {
      abrir('resultados');
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA'));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'parellas'], { replaceUrl: true });
      atender('parellas');
      expect(el.querySelector('app-resultados')).toBeNull();
      expect(el.querySelector('.error-campo, [role="alert"]')).toBeNull();
    });

    it('un paso del asistente fuera de BORRADOR lleva a la pestana por defecto', () => {
      abrir('paso-2');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'resultados'], { replaceUrl: true });
      atender('resultados');
    });

    it('la direccion antigua ".../parellas" lleva a "participantes" en individual', () => {
      abrir('parellas');
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { personasPorEquipo: 1 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'participantes'], { replaceUrl: true });
      atender('participantes');
      expect(activa()).toBe('Participantes');
    });

    it('"participantes" en una competicion de parejas lleva a "parellas"', () => {
      abrir('participantes');
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA'));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'parellas'], { replaceUrl: true });
      atender('parellas');
    });

    it('"parellas" en BORRADOR lleva al paso 1', () => {
      abrir('parellas');
      httpMock.expectOne(URL).flush(detallePrueba('BORRADOR'));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], { replaceUrl: true });
      atender('paso-1');
    });

    it('el paso 2 de una competicion sin pruebas guardadas, al cargar, lleva al paso 1 (I1)', () => {
      abrir('paso-2');
      httpMock.expectOne(URL).flush(detallePrueba('BORRADOR', { numBloques: 0, numVias: 0 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], { replaceUrl: true });
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      atender('paso-1');
    });

    it('el paso 2 con pruebas guardadas muestra "Monitores" sin formulario', () => {
      cargar('BORRADOR', {}, 'paso-2');
      expect(el.querySelector('app-monitores')).not.toBeNull();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(navegar).not.toHaveBeenCalled();
      expect(el.querySelector('app-navegacion-competicion [aria-current="step"]')!.textContent).toContain(GL['apartado.vias_monitores']);
    });

    it('un apartado valido no se corrige', () => {
      cargar('EN_CURSO', {}, 'vias-monitores');
      expect(navegar).not.toHaveBeenCalled();
      expect(activa()).toBe('Vías e monitores');
    });
  });

  // ---- Cambiar de pestana (RF2, D1) ----

  describe('cambiar de pestana', () => {
    it('el clic navega a la direccion de la pestana, la muestra y no vuelve a leer la competicion', () => {
      cargar('INSCRIPCION_ABIERTA');
      pestana('Vías e monitores')!.click();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'vias-monitores'], {});
      refrescar();
      atender('vias-monitores');
      expect(el.querySelector('app-monitores')).not.toBeNull();
      expect(el.querySelector('app-parejas')).toBeNull();
      expect(activa()).toBe('Vías e monitores');
      httpMock.expectNone(URL);

      // "Datos básicos" de INSCRIPCION_ABIERTA es la unica pestana que relee la competicion (T-6, RF13)
      pestana('Datos básicos')!.click();
      refrescar();
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA'));
      refrescar();
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      expect(el.querySelector('app-monitores')).toBeNull();
      httpMock.expectNone(URL);
    });

    it('al volver a "Parellas" la lista se vuelve a leer (empieza de cero)', () => {
      cargar('INSCRIPCION_ABIERTA');
      pestana('Vías e monitores')!.click();
      refrescar();
      atender('vias-monitores');
      pestana('Parellas')!.click();
      refrescar();
      atender('parellas');
      expect(el.querySelector('app-alta-equipo')).not.toBeNull();
    });

    it('pulsar la pestana activa no hace nada', () => {
      cargar('INSCRIPCION_ABIERTA');
      pestana('Parellas')!.click();
      expect(navegar).not.toHaveBeenCalled();
    });

    it('en EN_CURSO se llega a "Resultados" desde otra pestana', () => {
      cargar('EN_CURSO', {}, 'datos-basicos');
      pestana('Resultados')!.click();
      refrescar();
      atender('resultados');
      expect(el.querySelector('app-resultados')).not.toBeNull();
    });
  });

  // ---- BORRADOR, paso 1 (RF7, RF8) ----

  describe('en BORRADOR (paso 1)', () => {
    beforeEach(() => cargar('BORRADOR'));

    it('muestra el formulario sin botones propios, las categorias y, despues, "Gardar borrador" y "Seguinte"', () => {
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      const propios = Array.from(el.querySelectorAll('app-formulario-configuracion button')).filter(
        (b) => !b.closest('app-categorias'),
      );
      expect(propios.length).toBe(0);
      expect(el.querySelector('app-formulario-configuracion app-categorias')).not.toBeNull();
      expect(boton(GL['competicion.volver'])).toBeTruthy();
      expect(botonFinal(GL['competicion.gardar_borrador'])).toBeTruthy();
      expect(botonFinal(GL['competicion.seguinte'])).toBeTruthy();
      expect(botonArriba(GL['competicion.abrir_inscricions'])).toBeUndefined();
      expect(botonArriba(GL['competicion.empezar'])).toBeUndefined();
      // arriba no hay boton de estado en el paso 1, y abajo los botones van despues de las categorias
      expect(el.querySelector('.linea-superior app-boton-estado button')).toBeNull();
      expect(el.querySelector('app-barra-acciones')).toBeNull();
      expect(
        antes(el.querySelector('app-formulario-configuracion app-categorias')!, el.querySelector('app-acciones-final')!),
      ).toBe(true);
      expect(el.querySelector('app-formulario-configuracion app-acciones-final')).toBeNull();
    });

    it('el paso 1 no muestra "Monitores", ni la lista de parejas, ni el resumen, ni el aviso de categorias', () => {
      expect(el.querySelector('app-monitores')).toBeNull();
      expect(el.querySelector('app-parejas')).toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).toBeNull();
      expect(texto()).not.toContain(GL['config.categorias.aviso']);
    });

    it('con 5 intentos y 2 zonas, PUT /borrador envia numIntentos, numZonas y solo los niveles visibles', () => {
      const elegir = (id: string, n: number) => {
        const c = campo(id) as unknown as HTMLSelectElement;
        c.selectedIndex = n - 1;
        c.dispatchEvent(new Event('change'));
        fixture.detectChanges();
      };
      elegir('f-intentos', 5);
      elegir('f-zonas', 2);
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      const req = httpMock.expectOne(`${URL}/borrador`);
      expect(req.request.body.numIntentos).toBe(5);
      expect(req.request.body.numZonas).toBe(2);
      expect(Object.keys(req.request.body.puntos)).toEqual([
        'BLOQUE_INTENTO_1',
        'BLOQUE_INTENTO_2',
        'BLOQUE_INTENTO_3',
        'BLOQUE_INTENTO_4',
        'BLOQUE_INTENTO_5',
        'VIA_ZONA_1',
        'VIA_ZONA_2',
        'VIA_SIN_ZONA',
      ]);
      req.flush(detallePrueba());
    });

    it('"Gardar borrador" envia PUT /borrador con la version y vuelve a la lista sin aviso (V-5)', () => {
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      const req = httpMock.expectOne(`${URL}/borrador`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual(CUERPO);
      req.flush(detallePrueba('BORRADOR', { version: 4, nombre: 'San Granito 2027 (rev)' }));
      refrescar();

      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(texto()).not.toContain(GL['competicion.gardado']);
    });

    it('"Gardar borrador" con datos invalidos no navega a la lista', () => {
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      rechazar(`${URL}/borrador`, ['PUNTOS_INVALIDOS'], 400, { campos: { puntos: 'PUNTOS_INVALIDOS' } });
      expect(navegar).not.toHaveBeenCalled();
      expect(texto()).not.toContain(GL['competicion.gardado']);
    });

    it('"Seguinte" sin cambios envia el PUT, usa la version nueva y navega al paso 2 con las vias', () => {
      botonFinal(GL['competicion.seguinte'])!.click();
      const req = httpMock.expectOne(`${URL}/borrador`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual(CUERPO);
      req.flush(detallePrueba('BORRADOR', { version: 4 }));
      refrescar();

      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-2'], {});
      atender('paso-2');
      expect(el.querySelector('app-monitores')).not.toBeNull();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(el.querySelector('[aria-current="step"]')!.textContent).toContain(GL['apartado.vias_monitores']);

      // "Abrir inscricións" desde el paso 2 usa la version nueva
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      const abrir = httpMock.expectOne(`${URL}/abrir-inscripcion`);
      expect(abrir.request.body.version).toBe(4);
      abrir.flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 5 }));
      refrescar();
      httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba());
    });

    it('"Seguinte" de una competicion con 0 bloques y 0 vias guardada llega al paso 2 (D3)', () => {
      botonFinal(GL['competicion.seguinte'])!.click();
      httpMock
        .expectOne(`${URL}/borrador`)
        .flush(detallePrueba('BORRADOR', { version: 4, numBloques: 0, numVias: 0 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-2'], {});
      expect(navegar).not.toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], { replaceUrl: true });
      atender('paso-2');
      expect(el.querySelector('app-monitores')).not.toBeNull();
    });

    it('"Seguinte" con varios codigos de datos los muestra junto a su campo, conserva lo escrito y se queda en el paso 1', () => {
      escribir('f-vias', '51');
      escribir('puntos-BLOQUE_INTENTO_1', '-5');
      botonFinal(GL['competicion.seguinte'])!.click();
      rechazar(`${URL}/borrador`, ['NUMERO_PRUEBAS_EXCEDE_MAXIMO', 'PUNTOS_INVALIDOS', 'FECHA_EVENTO_PASADA'], 400, {
        campos: {
          numVias: 'NUMERO_PRUEBAS_EXCEDE_MAXIMO',
          puntos: 'PUNTOS_INVALIDOS',
          fechaEvento: 'FECHA_EVENTO_PASADA',
        },
      });

      expect(el.querySelector('[data-campo="numVias"]')!.textContent).toContain(
        GL['erro.NUMERO_PRUEBAS_EXCEDE_MAXIMO'],
      );
      expect(el.querySelector('[data-campo="puntos"]')!.textContent).toContain(GL['erro.PUNTOS_INVALIDOS']);
      expect(el.querySelector('[data-campo="fechaEvento"]')!.textContent).toContain(GL['erro.FECHA_EVENTO_PASADA']);
      expect(campo('f-vias').value).toBe('51');
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('-5');
      expect(navegar).not.toHaveBeenCalled();
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
    });

    it('"Gardar borrador" con datos invalidos tambien los muestra y conserva lo escrito', () => {
      escribir('f-nombre', '');
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      const req = httpMock.expectOne(`${URL}/borrador`);
      expect(req.request.body.nombre).toBeNull();
      req.flush(
        { codigos: ['NOMBRE_COMPETICION_VACIO'], campos: { nombre: 'NOMBRE_COMPETICION_VACIO' } },
        { status: 400, statusText: 'Bad Request' },
      );
      refrescar();
      expect(el.querySelector('[data-campo="nombre"]')!.textContent).toContain(GL['erro.NOMBRE_COMPETICION_VACIO']);
      expect(navegar).not.toHaveBeenCalled();
    });

    it('con COMPETICION_NO_EN_BORRADOR en "Seguinte" recarga en INSCRIPCION_ABIERTA y lleva a "Parellas"', () => {
      botonFinal(GL['competicion.seguinte'])!.click();
      rechazar(`${URL}/borrador`, ['COMPETICION_NO_EN_BORRADOR']);
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 5 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'parellas'], { replaceUrl: true });
      expect(navegar).not.toHaveBeenCalledWith(['/competiciones', '1', 'paso-2'], {});
      atender('parellas', 'INSCRIPCION_ABIERTA');
      expect(texto()).toContain(GL['aviso.COMPETICION_NO_EN_BORRADOR']);
      expect(activa()).toBe('Parellas');
    });

    it('anadir una categoria no pisa lo escrito en el formulario y el guardado posterior usa la misma version', () => {
      escribir('f-nombre', 'Proba Bonobo');
      const nueva = el.querySelector<HTMLInputElement>('app-categorias form.nueva input')!;
      nueva.value = 'Mixta';
      nueva.dispatchEvent(new Event('input'));
      el.querySelector<HTMLFormElement>('app-categorias form.nueva')!.dispatchEvent(new Event('submit'));
      httpMock.expectOne(`${URL}/categorias`).flush({ id: 12, nombre: 'Mixta' });
      refrescar();

      expect(campo('f-nombre').value).toBe('Proba Bonobo');
      expect(el.querySelector('app-categorias')!.textContent).toContain('Mixta');
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      const req = httpMock.expectOne(`${URL}/borrador`);
      expect(req.request.body.version).toBe(3);
      expect(req.request.body.nombre).toBe('Proba Bonobo');
      req.flush(detallePrueba());
    });

    it('los botones del final estan desactivados mientras se envia', () => {
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      refrescar();
      const botones = Array.from(el.querySelectorAll<HTMLButtonElement>('app-acciones-final button'));
      expect(botones.length).toBe(2);
      expect(botones.every((b) => b.disabled)).toBe(true);
      httpMock.expectOne(`${URL}/borrador`).flush(detallePrueba());
      refrescar();
      const despues = Array.from(el.querySelectorAll<HTMLButtonElement>('app-acciones-final button'));
      expect(despues.some((b) => b.disabled)).toBe(false);
    });

    // RF6: vista desactualizada -> aviso, GET, la pantalla con los datos nuevos, sin diálogo.
    const casos: [string, string, EstadoCompeticion][] = [
      ['COMPETICION_NO_EN_BORRADOR', 'competicion.gardar_borrador', 'INSCRIPCION_ABIERTA'],
      ['COMPETICION_MODIFICADA', 'competicion.gardar_borrador', 'BORRADOR'],
      ['COMPETICION_MODIFICADA', 'competicion.seguinte', 'BORRADOR'],
      ['CONFIGURACION_BLOQUEADA', 'competicion.gardar_borrador', 'EN_CURSO'],
      ['CONFIGURACION_BLOQUEADA', 'competicion.seguinte', 'FINALIZADA'],
    ];
    for (const [codigo, clave, estadoNuevo] of casos) {
      it(`${codigo} con "${GL[clave]}": muestra el aviso, recarga ${estadoNuevo} y descarta lo escrito, sin dialogo`, () => {
        escribir('puntos-BLOQUE_INTENTO_1', '99');
        escribir('f-nombre', 'Texto que se perdera');
        botonFinal(GL[clave])!.click();
        const f = fallo([codigo]);
        httpMock.expectOne(`${URL}/borrador`).flush(f.cuerpo, f.opciones);
        fixture.detectChanges();

        expect(texto()).toContain(GL['aviso.' + codigo]);
        const get = httpMock.expectOne(URL);
        expect(get.request.method).toBe('GET');
        get.flush(detallePrueba(estadoNuevo, { version: 7, nombre: 'Nome do outro organizador' }));
        refrescar();
        if (estadoNuevo !== 'BORRADOR') {
          // Un paso del asistente no existe fuera de BORRADOR: se abre la pestana por defecto (B3).
          expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', POR_DEFECTO[estadoNuevo]], {
            replaceUrl: true,
          });
          atender(POR_DEFECTO[estadoNuevo], estadoNuevo);
        }

        expect(texto()).toContain(GL['aviso.' + codigo]);
        expect(dialogo().hasAttribute('open')).toBe(false);
        expect(navegar).not.toHaveBeenCalledWith(['/competiciones']);
        if (estadoNuevo === 'BORRADOR') {
          // Sigue en el mismo paso, con los datos nuevos (B3)
          expect(navegar).not.toHaveBeenCalled();
          expect(campo('f-nombre').value).toBe('Nome do outro organizador');
          expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('10');
        } else {
          expect(el.querySelector('app-formulario-configuracion')).toBeNull();
          expect(texto()).toContain('Nome do outro organizador');
        }
      });
    }

    it('CONFIGURACION_BLOQUEADA en una operacion de categorias tambien recarga con aviso', () => {
      const nueva = el.querySelector<HTMLInputElement>('app-categorias form.nueva input')!;
      nueva.value = 'Mixta';
      nueva.dispatchEvent(new Event('input'));
      el.querySelector<HTMLFormElement>('app-categorias form.nueva')!.dispatchEvent(new Event('submit'));
      rechazar(`${URL}/categorias`, ['CONFIGURACION_BLOQUEADA']);
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO', { version: 5 }));
      refrescar();
      atender('resultados', 'EN_CURSO');

      expect(texto()).toContain(GL['aviso.CONFIGURACION_BLOQUEADA']);
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(dialogo().hasAttribute('open')).toBe(false);
    });

    it('COMPETICION_NO_ENCONTRADA al guardar deja el aviso y navega a la lista', () => {
      botonFinal(GL['competicion.gardar_borrador'])!.click();
      rechazar(`${URL}/borrador`, ['COMPETICION_NO_ENCONTRADA'], 404);
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.COMPETICION_NO_ENCONTRADA');
    });

    it('"← Volver" sin cambios navega directamente', () => {
      boton(GL['competicion.volver'])!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(dialogo().hasAttribute('open')).toBe(false);
    });

    it('"← Volver" con cambios abre el dialogo; cancelar se queda con lo escrito', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      boton(GL['competicion.volver'])!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['competicion.sair_sen_gardar']);
      expect(navegar).not.toHaveBeenCalled();

      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(navegar).not.toHaveBeenCalled();
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('12');
    });

    it('"← Volver" con cambios y aceptar navega sin ninguna peticion', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      boton(GL['competicion.volver'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      // httpMock.verify() de afterEach comprueba que no salio ninguna peticion.
    });

    it('si solo se anadio una categoria, "← Volver" no pregunta', () => {
      const nueva = el.querySelector<HTMLInputElement>('app-categorias form.nueva input')!;
      nueva.value = 'Mixta';
      nueva.dispatchEvent(new Event('input'));
      el.querySelector<HTMLFormElement>('app-categorias form.nueva')!.dispatchEvent(new Event('submit'));
      httpMock.expectOne(`${URL}/categorias`).flush({ id: 12, nombre: 'Mixta' });
      refrescar();
      boton(GL['competicion.volver'])!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
    });
  });

  // ---- BORRADOR, paso 2 (RF9) ----

  describe('en BORRADOR (paso 2)', () => {
    beforeEach(() => cargar('BORRADOR', {}, 'paso-2'));

    it('tiene "Abrir inscricións" arriba y "Anterior" despues de los monitores, sin "Gardar borrador" y sin formulario', () => {
      const arriba = Array.from(el.querySelectorAll('.linea-superior app-boton-estado button')).map((b) =>
        b.textContent!.trim(),
      );
      const final = Array.from(el.querySelectorAll('app-acciones-final button')).map((b) => b.textContent!.trim());
      expect(arriba).toEqual([GL['competicion.abrir_inscricions']]);
      expect(final).toEqual([GL['competicion.anterior']]);
      expect(antes(el.querySelector('app-monitores')!, el.querySelector('app-acciones-final')!)).toBe(true);
      expect(el.querySelector('app-barra-acciones')).toBeNull();
      expect(botonFinal(GL['competicion.gardar_borrador'])).toBeUndefined();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(el.querySelector('app-monitores')).not.toBeNull();
    });

    it('"Anterior" navega al paso 1 sin ninguna peticion', () => {
      botonFinal(GL['competicion.anterior'])!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], {});
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      // httpMock.verify() de afterEach comprueba que no salio ninguna peticion.
    });

    it('con categorias no hay aviso y "Abrir inscricións" esta activo', () => {
      expect(texto()).not.toContain(GL['config.categorias.aviso']);
      expect(botonArriba(GL['competicion.abrir_inscricions'])!.disabled).toBe(false);
    });

    it('sin categorias muestra el aviso debajo de "Abrir inscricións" desactivado, arriba', () => {
      fixture.destroy();
      cargar('BORRADOR', { categorias: [] }, 'paso-2');
      const zona = el.querySelector('.linea-superior app-boton-estado')!;
      const aviso = zona.querySelector('.aviso-atencion')!;
      expect(aviso.textContent).toContain(GL['config.categorias.aviso']);
      expect(antes(botonArriba(GL['competicion.abrir_inscricions'])!, aviso)).toBe(true);
      expect(zona.classList.contains('con-aviso')).toBe(true);
      expect(botonArriba(GL['competicion.abrir_inscricions'])!.disabled).toBe(true);
      expect(botonFinal(GL['competicion.anterior'])!.disabled).toBe(false);
    });

    it('"Abrir inscricións" envia POST /abrir-inscripcion con los datos guardados y lleva a "Parellas" (RF5)', () => {
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      const req = httpMock.expectOne(`${URL}/abrir-inscripcion`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(CUERPO);
      req.flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 4 }));
      refrescar();

      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'parellas'], {});
      expect(navegar).not.toHaveBeenCalledWith(['/competiciones']);
      expect(el.querySelector('.paso.actual')!.textContent).toContain(GL['estado.INSCRIPCION_ABIERTA']);
      const vacia = { ...listaEquiposPrueba(), totalEquipos: 0, equipos: [] };
      httpMock.expectOne(URL_EQUIPOS).flush(vacia);
      refrescar();
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Parellas', 'Público']);
      expect(activa()).toBe('Parellas');
      expect(el.querySelector('app-alta-equipo')).not.toBeNull();
      expect(botonArriba(GL['competicion.empezar'])).toBeTruthy();
    });

    it('tras "Abrir inscricións" en individual lleva a "Participantes"', () => {
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      httpMock
        .expectOne(`${URL}/abrir-inscripcion`)
        .flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 4, personasPorEquipo: 1 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'participantes'], {});
      httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba());
      refrescar();
      expect(activa()).toBe('Participantes');
    });

    it('con 5 intentos guardados envia solo los niveles visibles', () => {
      fixture.destroy();
      const puntuaciones = [
        ...[1, 2, 3, 4, 5].map((n) => ({
          tipoPrueba: 'BLOQUE',
          etiqueta: `BLOQUE_INTENTO_${n}`,
          puntos: 10 - n,
          orden: n,
        })),
        ...['VIA_ZONA_1', 'VIA_SIN_ZONA'].map((e, i) => ({
          tipoPrueba: 'VIA',
          etiqueta: e,
          puntos: i,
          orden: i + 1,
        })),
      ];
      cargar('BORRADOR', { numIntentos: 5, numZonas: 1, puntuaciones }, 'paso-2');
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      const req = httpMock.expectOne(`${URL}/abrir-inscripcion`);
      expect(Object.keys(req.request.body.puntos)).toEqual([
        'BLOQUE_INTENTO_1',
        'BLOQUE_INTENTO_2',
        'BLOQUE_INTENTO_3',
        'BLOQUE_INTENTO_4',
        'BLOQUE_INTENTO_5',
        'VIA_ZONA_1',
        'VIA_SIN_ZONA',
      ]);
      req.flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 4 }));
      refrescar();
      httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba());
    });

    it('los botones de arriba y del final estan desactivados mientras se envia', () => {
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      refrescar();
      const botones = Array.from(
        el.querySelectorAll<HTMLButtonElement>('.linea-superior app-boton-estado button, app-acciones-final button'),
      );
      expect(botones.length).toBe(2);
      expect(botones.every((b) => b.disabled)).toBe(true);
      httpMock.expectOne(`${URL}/abrir-inscripcion`).flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 4 }));
      refrescar();
      httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba());
    });

    it('un rechazo por datos con campo vuelve al paso 1, junto al formulario, y relee la competicion (RF9)', () => {
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      rechazar(`${URL}/abrir-inscripcion`, ['NOMBRE_COMPETICION_VACIO'], 400, {
        campos: { nombre: 'NOMBRE_COMPETICION_VACIO' },
      });
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], {});
      httpMock.expectOne(URL).flush(detallePrueba('BORRADOR', { version: 6, nombre: '' }));
      refrescar();
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      expect(el.querySelector('[data-campo="nombre"]')!.textContent).toContain(GL['erro.NOMBRE_COMPETICION_VACIO']);
      // con campo: no se repite debajo de la cabecera
      expect(el.querySelector('app-cabecera-competicion + app-mensajes-error')!.textContent).not.toContain(
        GL['erro.NOMBRE_COMPETICION_VACIO'],
      );
    });

    it('SIN_CATEGORIAS vuelve al paso 1 con el codigo debajo de la cabecera (no junto al formulario) y relee las categorias', () => {
      botonArriba(GL['competicion.abrir_inscricions'])!.click();
      rechazar(`${URL}/abrir-inscripcion`, ['SIN_CATEGORIAS'], 409);
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], {});
      httpMock.expectOne(URL).flush(detallePrueba('BORRADOR', { version: 6, categorias: [] }));
      refrescar();
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      expect(texto()).toContain(GL['erro.SIN_CATEGORIAS']);
      const codigo = Array.from(el.querySelectorAll('app-mensajes-error')).find((m) =>
        m.textContent!.includes(GL['erro.SIN_CATEGORIAS']),
      )!;
      expect(antes(el.querySelector('app-cabecera-competicion')!, codigo)).toBe(true);
      expect(antes(codigo, el.querySelector('app-navegacion-competicion')!)).toBe(true);
      expect(codigo.closest('app-formulario-configuracion')).toBeNull();
      expect(texto()).not.toContain(GL['config.categorias.aviso']);
      expect(el.querySelector('app-categorias')!.textContent).not.toContain('Masculina');
    });

    const casos: [string, EstadoCompeticion][] = [
      ['COMPETICION_MODIFICADA', 'BORRADOR'],
      ['TRANSICION_NO_PERMITIDA', 'INSCRIPCION_ABIERTA'],
      ['CONFIGURACION_BLOQUEADA', 'FINALIZADA'],
    ];
    for (const [codigo, estadoNuevo] of casos) {
      const donde = estadoNuevo === 'BORRADOR' ? 'en el mismo paso 2 (B3)' : 'en su pestana por defecto';
      it(`${codigo} en "Abrir inscricións": aviso y recarga ${estadoNuevo} ${donde}`, () => {
        botonArriba(GL['competicion.abrir_inscricions'])!.click();
        const f = fallo([codigo]);
        httpMock.expectOne(`${URL}/abrir-inscripcion`).flush(f.cuerpo, f.opciones);
        fixture.detectChanges();
        expect(texto()).toContain(GL['aviso.' + codigo]);
        httpMock.expectOne(URL).flush(detallePrueba(estadoNuevo, { version: 7, nombre: 'Nome do outro organizador' }));
        refrescar();

        expect(texto()).toContain(GL['aviso.' + codigo]);
        expect(texto()).toContain('Nome do outro organizador');
        expect(dialogo().hasAttribute('open')).toBe(false);
        if (estadoNuevo === 'BORRADOR') {
          // Se queda en el paso 2 con los datos nuevos: ni navega ni vuelve al paso 1.
          expect(navegar).not.toHaveBeenCalled();
          expect(el.querySelector('app-monitores')).not.toBeNull();
          expect(el.querySelector('[aria-current="step"]')!.textContent).toContain(GL['apartado.vias_monitores']);
          botonArriba(GL['competicion.abrir_inscricions'])!.click();
          const otra = httpMock.expectOne(`${URL}/abrir-inscripcion`);
          expect(otra.request.body.version).toBe(7);
          otra.flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 8 }));
          refrescar();
          httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba());
        } else {
          expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', POR_DEFECTO[estadoNuevo]], {
            replaceUrl: true,
          });
          atender(POR_DEFECTO[estadoNuevo], estadoNuevo);
        }
      });
    }
  });

  // ---- Carga ----

  it('COMPETICION_NO_ENCONTRADA en la carga deja el aviso y navega a la lista', () => {
    abrir('parellas');
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
    expect(navegar).toHaveBeenCalledWith(['/competiciones']);
    expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.COMPETICION_NO_ENCONTRADA');
  });

  it('otro error de carga se muestra en la pantalla', () => {
    abrir('parellas');
    httpMock.expectOne(URL).flush({ codigos: ['NO_AUTORIZADO'] }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(GL['erro.NO_AUTORIZADO']);
    expect(navegar).not.toHaveBeenCalled();
  });

  // ---- INSCRIPCION_ABIERTA ----

  describe('en INSCRIPCION_ABIERTA, pestana "Parellas"', () => {
    beforeEach(() => cargar('INSCRIPCION_ABIERTA'));

    it('muestra la lista de parejas con el alta, sin titulo propio, y no el resumen ni el formulario', () => {
      expect(el.querySelector('app-parejas')).not.toBeNull();
      expect(el.querySelector('app-alta-equipo')).not.toBeNull();
      expect(el.querySelector(':scope > h2')).toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).toBeNull();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(el.querySelector('app-monitores')).toBeNull();
    });

    it('COMPETICION_NO_ENCONTRADA desde la lista de parejas deja el aviso y navega a la lista', () => {
      el.querySelector<HTMLFormElement>('app-alta-equipo form')!.dispatchEvent(new Event('submit'));
      rechazar(URL_EQUIPOS, ['COMPETICION_NO_ENCONTRADA'], 404);
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.COMPETICION_NO_ENCONTRADA');
    });
  });

  describe('en INSCRIPCION_ABIERTA, pestana "Vías e monitores"', () => {
    beforeEach(() => cargar('INSCRIPCION_ABIERTA', {}, 'vias-monitores'));

    it('muestra "Monitores" y no la lista de parejas', () => {
      expect(el.querySelector('app-monitores')).not.toBeNull();
      expect(el.querySelector('app-parejas')).toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).toBeNull();
    });
  });

  describe('en INSCRIPCION_ABIERTA, pestana "Datos básicos"', () => {
    beforeEach(() => cargar('INSCRIPCION_ABIERTA', {}, 'datos-basicos'));

    // ---- "Datos básicos" directamente editable (RF13, D1) ----

    it('muestra el formulario con las categorias, sin resumen, "Editar competición" ni "Cancelar"', () => {
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      expect(el.querySelector('app-formulario-configuracion app-categorias')).not.toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).toBeNull();
      expect(el.querySelector('app-parejas')).toBeNull();
      expect(texto()).not.toContain('Editar competición');
      // (el "Cancelar" del dialogo de confirmacion existe siempre; no cuenta)
      expect(botonFinal(GL['comun.cancelar'])).toBeUndefined();
      expect(boton(GL['comun.cancelar'], el.querySelector('app-formulario-configuracion')!)).toBeUndefined();
      // Las categorias van dentro del formulario, antes de "Gardar"
      const cat = el.querySelector('app-formulario-configuracion app-categorias')!;
      expect(antes(cat, el.querySelector('app-acciones-final')!)).toBe(true);
      expect(antes(el.querySelector('app-formulario-configuracion')!, el.querySelector('app-acciones-final')!)).toBe(true);
      expect(el.querySelector('app-formulario-configuracion button.boton')).toBeNull();
    });

    it('"Gardar" esta al final solo en "Datos básicos" y "Empezar competición" arriba', () => {
      expect(botonFinal(GL['competicion.gardar'])).toBeTruthy();
      expect(botonFinal(GL['competicion.empezar'])).toBeUndefined();
      expect(botonArriba(GL['competicion.empezar'])).toBeTruthy();
      for (const ap of ['vias-monitores', 'parellas']) {
        fixture.destroy();
        cargar('INSCRIPCION_ABIERTA', {}, ap);
        expect(el.querySelector('app-acciones-final')).toBeNull();
        expect(botonFinal(GL['competicion.gardar'])).toBeUndefined();
        expect(botonArriba(GL['competicion.empezar'])).toBeTruthy();
      }
    });

    it('al cargar la pantalla en "Datos básicos" no se lee la competicion dos veces', () => {
      // `cargar` ya comprueba con httpMock.verify() que solo hubo un GET.
      expect(campo('f-nombre').value).toBe('San Granito 2027');
    });

    it('pulsar la pestana relee la competicion antes de mostrar el formulario', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA');
      pestana('Datos básicos')!.click();
      refrescar();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(navegar).not.toHaveBeenCalled();
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 9 }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'datos-basicos'], {});
      expect(el.querySelector('app-formulario-configuracion app-categorias')).not.toBeNull();
      expect(activa()).toBe('Datos básicos');
    });

    it('el selector de modalidad usa hayInscripciones de la lectura al pulsar la pestana (activo aunque al cargar fuera true)', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA', { hayInscripciones: true });
      pestana('Datos básicos')!.click();
      refrescar();
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: false }));
      refrescar();
      expect((campo('f-modalidad') as unknown as HTMLSelectElement).disabled).toBe(false);
    });

    it('con hayInscripciones true el selector de modalidad queda desactivado', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA');
      pestana('Datos básicos')!.click();
      refrescar();
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: true }));
      refrescar();
      expect((campo('f-modalidad') as unknown as HTMLSelectElement).disabled).toBe(true);
      expect(texto()).toContain(GL['config.modalidade.bloqueada']);
    });

    it('un error al leer al pulsar la pestana no la abre y muestra el codigo', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA');
      pestana('Datos básicos')!.click();
      rechazar(URL, ['NO_AUTORIZADO'], 403);
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(texto()).toContain(GL['erro.NO_AUTORIZADO']);
      expect(activa()).toBe('Parellas');
    });

    it('ULTIMA_CATEGORIA se muestra y la categoria sigue', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA', { categorias: [{ id: 12, nombre: 'Mixta' }] }, 'datos-basicos');
      const eliminar = el.querySelector<HTMLButtonElement>(
        `app-categorias button[aria-label="${GL['config.categorias.eliminar']} Mixta"]`,
      )!;
      eliminar.click();
      rechazar(`${URL}/categorias/12`, ['ULTIMA_CATEGORIA']);
      expect(el.querySelector('app-categorias')!.textContent).toContain(GL['erro.ULTIMA_CATEGORIA']);
      expect(el.querySelector('app-categorias')!.textContent).toContain('Mixta');
    });

    it('"Gardar" envia PUT /configuracion y sigue en el formulario con "Gardáronse os cambios"', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      botonFinal(GL['competicion.gardar'])!.click();
      const req = httpMock.expectOne(`${URL}/configuracion`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ ...CUERPO, puntos: { ...PUNTOS, BLOQUE_INTENTO_1: 12 } });
      const nuevo = detallePrueba('INSCRIPCION_ABIERTA', { version: 4 });
      nuevo.puntuaciones[0].puntos = 12;
      req.flush(nuevo);
      refrescar();

      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).toBeNull();
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('12');
      expect(texto()).toContain(GL['competicion.gardado']);
      expect(navegar).not.toHaveBeenCalled();
      // Ya no hay cambios sin guardar: cambiar de pestana no pregunta
      pestana('Vías e monitores')!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      atender('vias-monitores');
    });

    it('un error de datos al guardar mantiene el formulario con lo escrito', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '-1');
      botonFinal(GL['competicion.gardar'])!.click();
      rechazar(`${URL}/configuracion`, ['PUNTOS_INVALIDOS'], 400, { campos: { puntos: 'PUNTOS_INVALIDOS' } });
      expect(el.querySelector('[data-campo="puntos"]')!.textContent).toContain(GL['erro.PUNTOS_INVALIDOS']);
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('-1');
      expect(botonArriba(GL['competicion.empezar'])).toBeTruthy();
    });

    it('COMPETICION_MODIFICADA al guardar recarga y muestra el formulario con los datos nuevos', () => {
      escribir('f-nombre', 'Texto que se perdera');
      botonFinal(GL['competicion.gardar'])!.click();
      rechazar(`${URL}/configuracion`, ['COMPETICION_MODIFICADA']);
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 6, nombre: 'Nome novo' }));
      refrescar();

      expect(texto()).toContain(GL['aviso.COMPETICION_MODIFICADA']);
      expect(campo('f-nombre').value).toBe('Nome novo');
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(activa()).toBe('Datos básicos');
    });

    it('CONFIGURACION_BLOQUEADA al guardar recarga en EN_CURSO con el resumen, sin preguntar', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      botonFinal(GL['competicion.gardar'])!.click();
      rechazar(`${URL}/configuracion`, ['CONFIGURACION_BLOQUEADA']);
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO', { version: 5 }));
      refrescar();

      expect(texto()).toContain(GL['aviso.CONFIGURACION_BLOQUEADA']);
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).not.toBeNull();
      expect(activa()).toBe('Datos básicos');
      expect(dialogo().hasAttribute('open')).toBe(false);
    });

    // ---- Cambios sin guardar (RF10, I8) ----

    it('cambiar de pestana con cambios pregunta; cancelar deja lo escrito', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      pestana('Vías e monitores')!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['competicion.sair_sen_gardar']);
      expect(navegar).not.toHaveBeenCalled();

      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(navegar).not.toHaveBeenCalled();
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('12');
    });

    it('cambiar de pestana con cambios y aceptar navega descartando; al volver, datos guardados', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      pestana('Vías e monitores')!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'vias-monitores'], {});
      atender('vias-monitores');
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();

      pestana('Datos básicos')!.click();
      refrescar();
      httpMock.expectOne(URL).flush(detallePrueba('INSCRIPCION_ABIERTA'));
      refrescar();
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('10');
    });

    it('sin cambios no pregunta al cambiar de pestana', () => {
      pestana('Parellas')!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'parellas'], {});
      atender('parellas');
    });

    it('con solo una categoria anadida no pregunta al cambiar de pestana', () => {
      const nueva = el.querySelector<HTMLInputElement>('app-categorias form.nueva input')!;
      nueva.value = 'Mixta';
      nueva.dispatchEvent(new Event('input'));
      el.querySelector<HTMLFormElement>('app-categorias form.nueva')!.dispatchEvent(new Event('submit'));
      httpMock.expectOne(`${URL}/categorias`).flush({ id: 12, nombre: 'Mixta' });
      refrescar();
      pestana('Vías e monitores')!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      atender('vias-monitores');
    });

    it('"← Volver" con cambios pregunta; cancelar deja lo escrito y aceptar navega a la lista', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      boton(GL['competicion.volver'])!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['competicion.sair_sen_gardar']);
      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(navegar).not.toHaveBeenCalled();
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('12');

      boton(GL['competicion.volver'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
    });

    it('"← Volver" sin cambios navega directamente', () => {
      boton(GL['competicion.volver'])!.click();
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(dialogo().hasAttribute('open')).toBe(false);
    });

    it('en "Parellas" lo escrito a medias no pregunta y se pierde al volver', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA');
      const nombre = el.querySelector<HTMLInputElement>('app-alta-equipo input')!;
      nombre.value = 'Croq';
      nombre.dispatchEvent(new Event('input'));
      pestana('Vías e monitores')!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      atender('vias-monitores');
      expect(el.querySelector('app-alta-equipo')).toBeNull();
    });

    // ---- "Empezar" con cambios sin guardar (RF12, M8b) ----

    it('"Empezar" con cambios pregunta "Descartalos e continuar?"; no aceptar conserva lo escrito', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['competicion.descartar_continuar']);
      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('12');
      httpMock.expectNone(`${URL}/estado`);
    });

    it('"Empezar" con cambios: aceptar descarta y abre la confirmacion de "Empezar"; confirmar envia el POST', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['config.confirmar.EN_CURSO']);
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('10');

      boton(GL['comun.confirmar'], dialogo())!.click();
      const req = httpMock.expectOne(`${URL}/estado`);
      expect(req.request.body).toEqual({ estado: 'EN_CURSO' });
      req.flush(detallePrueba('EN_CURSO', { version: 4 }));
      refrescar();
      atender('resultados', 'EN_CURSO');
    });

    it('"Empezar" con cambios: aceptar y luego cancelar la confirmacion no envia nada y deja los datos guardados', () => {
      escribir('puntos-BLOQUE_INTENTO_1', '12');
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      refrescar();
      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('10');
      httpMock.expectNone(`${URL}/estado`);
      httpMock.expectNone(`${URL}/configuracion`);
    });

    it('"Empezar" sin cambios va directo a la confirmacion de "Empezar"', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      expect(dialogo().textContent).toContain(GL['config.confirmar.EN_CURSO']);
      expect(dialogo().textContent).not.toContain(GL['competicion.descartar_continuar']);
    });

    it('"Empezar competición" abre el dialogo sin enviar; cancelar no envia', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['config.confirmar.EN_CURSO']);
      httpMock.expectNone(`${URL}/estado`);

      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      httpMock.expectNone(`${URL}/estado`);
    });

    it('confirmar envia POST /estado, pasa a EN_CURSO y abre "Resultados" (RF5)', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      const req = httpMock.expectOne(`${URL}/estado`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual({ estado: 'EN_CURSO' });
      req.flush(detallePrueba('EN_CURSO', { version: 4, fechaInicio: '2027-06-19T08:00:00Z' }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'resultados'], {});
      atender('resultados', 'EN_CURSO');

      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(el.querySelector('.paso.actual')!.textContent).toContain(GL['estado.EN_CURSO']);
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Parellas', 'Resultados', 'Público']);
      expect(activa()).toBe('Resultados');
      expect(el.querySelector('app-resultados')).not.toBeNull();
    });

    it('los codigos de "Empezar" (SIN_CATEGORIAS, SIN_PRUEBAS) se muestran todos', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      rechazar(`${URL}/estado`, ['SIN_CATEGORIAS', 'SIN_PRUEBAS']);
      expect(texto()).toContain(GL['erro.SIN_CATEGORIAS']);
      expect(texto()).toContain(GL['erro.SIN_PRUEBAS']);
      expect(el.querySelector('app-formulario-configuracion')).not.toBeNull();
    });

    it('COMPETICION_NO_ENCONTRADA en "Empezar" deja el aviso y navega a la lista', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      rechazar(`${URL}/estado`, ['COMPETICION_NO_ENCONTRADA'], 404);
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.COMPETICION_NO_ENCONTRADA');
    });

    it('TRANSICION_NO_PERMITIDA en "Empezar" recarga con aviso', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      rechazar(`${URL}/estado`, ['TRANSICION_NO_PERMITIDA']);
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO', { version: 5 }));
      refrescar();
      expect(texto()).toContain(GL['aviso.TRANSICION_NO_PERMITIDA']);
      expect(el.querySelector('.paso.actual')!.textContent).toContain(GL['estado.EN_CURSO']);
      // "Datos básicos" existe en EN_CURSO: se queda en la misma pestana
      expect(activa()).toBe('Datos básicos');
    });

    it('"Empezar competición" esta arriba desde cualquier pestana', () => {
      for (const ap of ['datos-basicos', 'vias-monitores', 'parellas']) {
        fixture.destroy();
        cargar('INSCRIPCION_ABIERTA', {}, ap);
        expect(botonArriba(GL['competicion.empezar'])).toBeTruthy();
      }
    });

    it('PUNTOS_A_CERO_VIA desde "Parellas" se muestra debajo de la cabecera, sin recargar, y desaparece al cambiar de pestana', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA');
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      rechazar(`${URL}/estado`, ['PUNTOS_A_CERO_VIA']);
      const encima = el.querySelector('app-cabecera-competicion')!.nextElementSibling!;
      expect(encima.tagName).toBe('APP-MENSAJES-ERROR');
      expect(encima.textContent).toContain(GL['erro.PUNTOS_A_CERO_VIA']);
      expect(antes(encima, el.querySelector('app-navegacion-competicion')!)).toBe(true);
      expect(activa()).toBe('Parellas');
      httpMock.expectNone(URL);

      pestana('Vías e monitores')!.click();
      refrescar();
      atender('vias-monitores');
      expect(texto()).not.toContain(GL['erro.PUNTOS_A_CERO_VIA']);
    });

    it('los codigos de "Empezar" tambien desaparecen al pulsar otra vez el boton', () => {
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      rechazar(`${URL}/estado`, ['PUNTOS_A_CERO_VIA']);
      expect(texto()).toContain(GL['erro.PUNTOS_A_CERO_VIA']);
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      expect(texto()).not.toContain(GL['erro.PUNTOS_A_CERO_VIA']);
    });

    it('los botones de arriba y del final estan desactivados mientras se envia "Empezar"', () => {
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA', {}, 'datos-basicos');
      botonArriba(GL['competicion.empezar'])!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      refrescar();
      const botones = Array.from(
        el.querySelectorAll<HTMLButtonElement>('.linea-superior app-boton-estado button, app-acciones-final button'),
      );
      expect(botones.length).toBe(2);
      expect(botones.length).toBeGreaterThan(0);
      expect(botones.every((b) => b.disabled)).toBe(true);
      httpMock.expectOne(`${URL}/estado`).flush(detallePrueba('EN_CURSO', { version: 4 }));
      refrescar();
      atender('resultados', 'EN_CURSO');
    });
  });

  // ---- EN_CURSO y FINALIZADA ----

  describe('en EN_CURSO', () => {
    beforeEach(() => cargar('EN_CURSO', { fechaInicio: '2027-06-19T08:00:00Z' }));

    it('abre "Resultados" con la clasificación y su buscador', () => {
      const apartado = el.querySelector('app-resultados')!;
      expect(apartado).toBeTruthy();
      expect(apartado.querySelector('app-clasificacion h2')!.textContent!.trim()).toBe('Clasificación en directo · Mixta');
      expect(apartado.querySelector('app-clasificacion input[type="search"]')).toBeTruthy();
      expect(el.querySelector('app-parejas')).toBeNull();
      expect(el.querySelector('app-resumen-configuracion')).toBeNull();
    });

    it('"Datos básicos" muestra el aviso de bloqueo, el resumen con el inicio y "Finalizar"', () => {
      pestana('Datos básicos')!.click();
      refrescar();
      expect(texto()).toContain(GL['config.bloqueada.EN_CURSO']);
      expect(el.querySelector('app-resumen-configuracion')!.textContent).toContain('19/06/2027 10:00');
      expect(botonArriba(GL['competicion.finalizar'])).toBeTruthy();
      expect(boton(GL['competicion.volver'])).toBeTruthy();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      expect(el.querySelector('app-categorias')).toBeNull();
      expect(el.querySelector('#f-nombre, #f-fecha, #f-bloques, #f-vias, input.puntos')).toBeNull();
      expect(texto()).not.toContain('Editar competición');
      expect(botonArriba(GL['competicion.empezar'])).toBeUndefined();
    });

    it('"Finalizar" esta arriba desde cualquier pestana, y no dentro de "Datos básicos"', () => {
      for (const ap of ['resultados', 'datos-basicos', 'vias-monitores', 'parellas']) {
        fixture.destroy();
        cargar('EN_CURSO', {}, ap);
        expect(botonArriba(GL['competicion.finalizar'])).toBeTruthy();
      }
      fixture.destroy();
      cargar('EN_CURSO', {}, 'datos-basicos');
      expect(boton(GL['competicion.finalizar'], el.querySelector('app-resumen-configuracion')!)).toBeUndefined();
    });

    it('"Finalizar" desde "Resultados" pide confirmacion, envia POST /estado y se queda en "Resultados" con la clasificación final (D24)', () => {
      pedirFinalizar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      boton(GL['comun.confirmar'], dialogo())!.click();
      const req = httpMock.expectOne(`${URL}/estado`);
      expect(req.request.body).toEqual({ estado: 'FINALIZADA', ocultarClasificacion: false });
      req.flush(detallePrueba('FINALIZADA', { version: 4, fechaFin: '2027-06-19T17:00:00Z' }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'resultados'], {});
      // con el estado nuevo, "Resultados" vuelve a leer la clasificación, ya final
      atender('resultados', 'FINALIZADA');
      expect(el.querySelector('app-resultados app-clasificacion h2')!.textContent!.trim()).toBe('Clasificación final · Mixta');
      expect(activa()).toBe('Resultados');
      expect(el.querySelector('app-barra-acciones')).toBeNull();
      expect(el.querySelector('.linea-superior app-boton-estado button')).toBeNull();
    });

    it('un rechazo de "Finalizar" por datos se muestra debajo de la cabecera', () => {
      pedirFinalizar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      rechazar(`${URL}/estado`, ['SIN_PRUEBAS']);
      expect(el.querySelector('app-cabecera-competicion')!.nextElementSibling!.textContent).toContain(
        GL['erro.SIN_PRUEBAS'],
      );
    });

    it('"Parellas" muestra la lista con alta', () => {
      pestana('Parellas')!.click();
      refrescar();
      atender('parellas', 'EN_CURSO');
      expect(el.querySelector('app-alta-equipo')).not.toBeNull();
      expect(el.querySelector('app-resultados')).toBeNull();
    });

    it('RESULTADOS_CERRADOS en una ficha recarga la competicion en FINALIZADA y se queda en "Resultados" (D29)', () => {
      fixture.destroy();
      abrir('resultados');
      fixture.componentRef.setInput('equipoId', '100');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock
        .expectOne(`${URL}/resultados/equipos/100`)
        .flush({ codigos: ['RESULTADOS_CERRADOS'] }, { status: 409, statusText: 'Conflict' });
      // la direccion se corrige a la clasificacion (sustituyendo el historial) y la pantalla vuelve a leer la competicion, ya finalizada
      expect(navegar).toHaveBeenCalledWith(['/competiciones', 1, 'resultados'], { replaceUrl: true });
      httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', { version: 4, fechaFin: '2027-06-19T17:00:00Z' }));
      refrescar();
      atender('resultados', 'FINALIZADA');
      el = fixture.nativeElement;
      expect(texto()).toContain(GL['aviso.RESULTADOS_CERRADOS']);
      expect(activa()).toBe('Resultados');
      expect(el.querySelector('app-resultados app-clasificacion h2')!.textContent!.trim()).toBe('Clasificación final · Mixta');
    });

    it('una lectura de "Resultados" que dice FINALIZADA hace que la pantalla relea la competicion y se quede en "Resultados" (D28)', () => {
      fixture.destroy();
      abrir('resultados');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock.expectOne(URL_CLASIFICACION).flush(clasificacionPrueba({ estadoCompeticion: 'FINALIZADA' }));
      httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', { version: 4, fechaFin: '2027-06-19T17:00:00Z' }));
      refrescar();
      atender('resultados', 'FINALIZADA');
      el = fixture.nativeElement;
      expect(activa()).toBe('Resultados');
      expect(el.querySelector('app-resultados app-clasificacion h2')!.textContent!.trim()).toBe('Clasificación final · Mixta');
    });

    it('los inputs equipoId y pruebaId de la direccion llegan a "Resultados" (RF24)', () => {
      fixture.destroy();
      abrir('resultados');
      fixture.componentRef.setInput('equipoId', '100');
      fixture.componentRef.setInput('pruebaId', '12');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock.expectOne(`${URL}/resultados/pruebas/12/equipos/100`).flush({
        pruebaId: 12,
        tipo: 'BLOQUE',
        numero: 2,
        numIntentos: 3,
        niveles: fichaEquipoPrueba().niveles,
        integrantes: [],
      });
      // en la edición, sin la ficha cargada, se lee también para sacar el nombre del equipo
      httpMock.expectOne(`${URL}/resultados/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      el = fixture.nativeElement;
      expect(el.querySelector('app-resultados app-edicion-bloque')).not.toBeNull();
      expect(el.querySelector('app-clasificacion')).toBeNull();
    });

    it('pulsar "Resultados" en la ficha lleva a la clasificacion', () => {
      fixture.destroy();
      abrir('resultados');
      fixture.componentRef.setInput('equipoId', '100');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock.expectOne(`${URL}/resultados/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      el = fixture.nativeElement;
      navegar.mockClear();
      pestana('Resultados')!.click();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'resultados']);
    });

    it('pulsar "Resultados" en la edicion lleva a la clasificacion', () => {
      fixture.destroy();
      abrir('resultados');
      fixture.componentRef.setInput('equipoId', '100');
      fixture.componentRef.setInput('pruebaId', '12');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock.expectOne(`${URL}/resultados/pruebas/12/equipos/100`).flush({
        pruebaId: 12,
        tipo: 'BLOQUE',
        numero: 2,
        numIntentos: 3,
        niveles: fichaEquipoPrueba().niveles,
        integrantes: [],
      });
      httpMock.expectOne(`${URL}/resultados/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      el = fixture.nativeElement;
      navegar.mockClear();
      pestana('Resultados')!.click();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'resultados']);
    });

    it('pulsar "Resultados" en la clasificacion no hace nada', () => {
      navegar.mockClear();
      pestana('Resultados')!.click();
      expect(navegar).not.toHaveBeenCalled();
    });

    it('COMPETICION_NO_ENCONTRADA desde "Resultados" deja el aviso y navega a la lista', () => {
      fixture.destroy();
      abrir('resultados');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock
        .expectOne(URL_CLASIFICACION)
        .flush({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.COMPETICION_NO_ENCONTRADA');
    });

    it('"Finalizar" abre el dialogo sin enviar, cancelar no envia y confirmar envia POST /estado y abre "Resultados"', () => {
      pestana('Datos básicos')!.click();
      refrescar();
      pedirFinalizar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain(GL['config.confirmar.FINALIZADA']);
      httpMock.expectNone(`${URL}/estado`);

      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      httpMock.expectNone(`${URL}/estado`);

      pedirFinalizar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      const req = httpMock.expectOne(`${URL}/estado`);
      expect(req.request.body).toEqual({ estado: 'FINALIZADA', ocultarClasificacion: false });
      req.flush(detallePrueba('FINALIZADA', { version: 4, fechaFin: '2027-06-19T17:00:00Z' }));
      refrescar();
      expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'resultados'], {});
      atender('resultados', 'FINALIZADA');
      expect(botonArriba(GL['competicion.finalizar'])).toBeUndefined();
      expect(pestanas()).toEqual(['Datos básicos', 'Vías e monitores', 'Parellas', 'Resultados', 'Público']);
      expect(activa()).toBe('Resultados');
    });
  });

  describe('en FINALIZADA', () => {
    const cambios = { fechaInicio: '2027-06-19T08:00:00Z', fechaFin: '2027-06-19T17:00:00Z' };

    it('"Datos básicos" muestra el aviso y el resumen con inicio y fin, sin "Finalizar" ni formulario', () => {
      cargar('FINALIZADA', cambios, 'datos-basicos');
      expect(texto()).toContain(GL['config.bloqueada.FINALIZADA']);
      expect(el.querySelector('app-resumen-configuracion')!.textContent).toContain(GL['resumo.fin']);
      expect(botonArriba(GL['competicion.finalizar'])).toBeUndefined();
      expect(el.querySelector('app-formulario-configuracion')).toBeNull();
    });

    it('no hay barra inferior ni botones de estado o del final en ninguna pestana', () => {
      for (const ap of ['datos-basicos', 'vias-monitores', 'parellas', 'resultados']) {
        fixture.destroy();
        cargar('FINALIZADA', cambios, ap);
        expect(el.querySelector('app-barra-acciones')).toBeNull();
        expect(el.querySelector('.linea-superior app-boton-estado button')).toBeNull();
        expect(el.querySelector('app-acciones-final button')).toBeNull();
      }
    });

    it('"Parellas" muestra la lista en solo lectura', () => {
      cargar('FINALIZADA', cambios, 'parellas');
      expect(el.querySelector('app-alta-equipo')).toBeNull();
      expect(texto()).toContain(GL['parellas.pechada']);
      expect(texto()).toContain('K7M-4XQ');
    });
  });

  // ---- Visibilidad de la clasificación y casilla de "Finalizar" (spec 010, T3) ----

  describe('visibilidad de la clasificación y casilla de "Finalizar" (spec 010)', () => {
    const URL_VIS = `${URL}/visibilidad-clasificacion`;
    const interruptor = () => el.querySelector<HTMLButtonElement>('button[role="switch"]');
    const tarjeta = () => el.querySelector('.tarjeta-visibilidade');
    const casilla = () => dialogo().querySelector<HTMLInputElement>('input[type="checkbox"]')!;

    function pulsar(oculta: boolean) {
      interruptor()!.click();
      const req = httpMock.expectOne(URL_VIS);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ oculta });
      return req;
    }

    describe('BORRADOR: sin interruptor ni "Público" (spec 011, D76)', () => {
      it('el paso 1 ya no tiene la tarjeta "Mostrar clasificación"', () => {
        cargar('BORRADOR');
        expect(tarjeta()).toBeNull();
        expect(interruptor()).toBeNull();
        expect(el.querySelector('app-interruptor-clasificacion')).toBeNull();
      });

      it('el paso 2 tampoco, y el asistente son solo "Paso 1" y "Paso 2"', () => {
        cargar('BORRADOR', {}, 'paso-2');
        expect(interruptor()).toBeNull();
        expect(tarjeta()).toBeNull();
        const pasos = Array.from(el.querySelectorAll('app-navegacion-competicion li')).map((li) => li.textContent!.trim());
        expect(pasos).toEqual([GL['apartado.datos_basicos'], GL['apartado.vias_monitores']]);
      });

      it('escribir ".../publico" en BORRADOR lleva al paso 1', () => {
        abrir('publico');
        httpMock.expectOne(URL).flush(detallePrueba('BORRADOR'));
        refrescar();
        expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], { replaceUrl: true });
      });
    });

    describe('INSCRIPCION_ABIERTA: la pestaña "Público" (spec 011, RF35, D72)', () => {
      it('"Datos básicos" ya no tiene el interruptor ni la tarjeta de las ligazóns', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'datos-basicos');
        expect(tarjeta()).toBeNull();
        expect(interruptor()).toBeNull();
        expect(el.querySelector('app-ligazon-publica')).toBeNull();
        expect(el.querySelector('app-formulario-configuracion')).toBeTruthy();
      });

      it('"Público" es la última pestaña y pinta el interruptor y la tarjeta, sin formulario', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'publico');
        expect(pestanas().at(-1)).toBe(GL['apartado.publico']);
        expect(activa()).toBe(GL['apartado.publico']);
        expect(el.querySelector('app-publico')).toBeTruthy();
        expect(tarjeta()!.textContent).toContain(GL['visibilidade.mostrar']);
        expect(interruptor()!.getAttribute('aria-checked')).toBe('true');
        expect(el.querySelector('app-ligazon-publica')).toBeTruthy();
        expect(el.querySelector('app-formulario-configuracion')).toBeNull();
      });

      it('"Parellas" no la tiene', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'parellas');
        expect(interruptor()).toBeNull();
        expect(el.querySelector('app-publico')).toBeNull();
      });

      it('apagarlo pasa a "Oculta" sin recargar (ni leer de nuevo la competición ni navegar)', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'publico');
        pulsar(true).flush({ estadoCompeticion: 'INSCRIPCION_ABIERTA', clasificacionOculta: true });
        refrescar();
        expect(interruptor()!.getAttribute('aria-checked')).toBe('false');
        expect(tarjeta()!.textContent).toContain(GL['visibilidade.oculta']);
        expect(navegar).not.toHaveBeenCalled();
      });

      it('tocarlo no activa la pregunta de cambios sin guardar y la versión no cambia', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'publico');
        pulsar(true).flush({ estadoCompeticion: 'INSCRIPCION_ABIERTA', clasificacionOculta: true });
        refrescar();
        expect(tarjeta()!.textContent).toContain(GL['visibilidade.oculta']);
        pestana('Vías e monitores')!.click();
        refrescar();
        expect(dialogo().hasAttribute('open')).toBe(false);
        atender('vias-monitores');
      });

      it('"Gardar" de "Datos básicos" después de tocarlo envía la versión de siempre', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'publico');
        pulsar(true).flush({ estadoCompeticion: 'INSCRIPCION_ABIERTA', clasificacionOculta: true });
        refrescar();
        fixture.destroy();
        // El detalle sigue con la versión 3: el interruptor no la sube (D43)
        cargar('INSCRIPCION_ABIERTA', { clasificacionOculta: true }, 'datos-basicos');
        botonFinal(GL['competicion.gardar'])!.click();
        const req = httpMock.expectOne(`${URL}/configuracion`);
        expect(req.request.body.version).toBe(3);
        req.flush(detallePrueba('INSCRIPCION_ABIERTA', { version: 4, clasificacionOculta: true }));
      });

      it('sin red: el interruptor se queda como estaba y el error sale dentro de la tarjeta', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'publico');
        interruptor()!.click();
        httpMock.expectOne(URL_VIS).error(new ProgressEvent('error'), { status: 0 });
        refrescar();
        expect(interruptor()!.getAttribute('aria-checked')).toBe('true');
        expect(tarjeta()!.querySelector('[role="alert"]')!.textContent).toContain(GL['erro.SEN_CONEXION']);
      });

      it('COMPETICION_FINALIZADA (otra pestaña finalizó): aviso y recarga con el estado actual', () => {
        cargar('INSCRIPCION_ABIERTA', {}, 'publico');
        interruptor()!.click();
        httpMock
          .expectOne(URL_VIS)
          .flush({ codigos: ['COMPETICION_FINALIZADA'] }, { status: 409, statusText: 'Conflict' });
        refrescar();
        httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', { version: 5, fechaFin: '2027-06-19T17:00:00Z' }));
        refrescar();
        expect(texto()).toContain('A competición xa rematou: a clasificación só se pode publicar desde «Público». Cargouse de novo co seu estado actual.');
        expect(el.querySelector('app-cabecera-competicion')!.textContent).toContain(GL['estado.FINALIZADA']);
        expect(interruptor()).toBeNull();
      });
    });

    describe('en EN_CURSO', () => {
      const EN_CURSO = { fechaInicio: '2027-06-19T08:00:00Z' };

      it('"Resultados" ya no tiene el interruptor junto al título ni tarjeta suelta', () => {
        cargar('EN_CURSO', EN_CURSO);
        const fila = el.querySelector('app-resultados app-clasificacion .titulo-fila')!;
        expect(fila.querySelector('app-interruptor-clasificacion')).toBeNull();
        expect(tarjeta()).toBeNull();
        expect(interruptor()).toBeNull();
      });

      it('"Público" es la última pestaña, con el interruptor; al apagarlo pasa a "Oculta"', () => {
        cargar('EN_CURSO', EN_CURSO);
        expect(pestanas().at(-1)).toBe(GL['apartado.publico']);
        pestana(GL['apartado.publico'])!.click();
        refrescar();
        expect(navegar).toHaveBeenCalledWith(['/competiciones', '1', 'publico'], {});
        fixture.destroy();
        cargar('EN_CURSO', EN_CURSO, 'publico');
        pulsar(true).flush({ estadoCompeticion: 'EN_CURSO', clasificacionOculta: true });
        refrescar();
        expect(interruptor()!.getAttribute('aria-checked')).toBe('false');
      });

      it('"Datos básicos" (resumen bloqueado) no tiene interruptor', () => {
        cargar('EN_CURSO', EN_CURSO);
        pestana('Datos básicos')!.click();
        refrescar();
        expect(interruptor()).toBeNull();
      });

      it('COMPETICION_FINALIZADA desde "Público": aviso y recarga', () => {
        cargar('EN_CURSO', EN_CURSO, 'publico');
        interruptor()!.click();
        httpMock
          .expectOne(URL_VIS)
          .flush({ codigos: ['COMPETICION_FINALIZADA'] }, { status: 409, statusText: 'Conflict' });
        refrescar();
        httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', { version: 5, fechaFin: '2027-06-19T17:00:00Z' }));
        refrescar();
        expect(texto()).toContain('A competición xa rematou: a clasificación só se pode publicar desde «Público». Cargouse de novo co seu estado actual.');
        expect(el.querySelector('app-cabecera-competicion')!.textContent).toContain(GL['estado.FINALIZADA']);
      });
    });

    describe('"Finalizar" con relectura y casilla (RF25, D47, D68)', () => {
      beforeEach(() => cargar('EN_CURSO', { fechaInicio: '2027-06-19T08:00:00Z' }));

      it('pulsar "Finalizar" lee la competición ANTES de abrir el diálogo', () => {
        botonArriba(GL['competicion.finalizar'])!.click();
        refrescar();
        expect(dialogo().hasAttribute('open')).toBe(false);
        httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO', { fechaInicio: '2027-06-19T08:00:00Z' }));
        refrescar();
        expect(dialogo().hasAttribute('open')).toBe(true);
      });

      it('el diálogo trae la casilla, con la línea gris de "publicada" si la clasificación está visible', () => {
        pedirFinalizar({ clasificacionOculta: false });
        expect(casilla().checked).toBe(false);
        expect(dialogo().textContent).toContain(GL['finalizar.ocultar']);
        expect(dialogo().textContent).toContain(GL['finalizar.ocultar.non']);
      });

      it('la casilla sale marcada si la clasificación está oculta (según la relectura, no según lo que había cargado)', () => {
        pedirFinalizar({ clasificacionOculta: true });
        expect(casilla().checked).toBe(true);
        expect(dialogo().textContent).toContain('Poderás publicala despois desde «Público».');
      });

      it('la línea gris cambia al marcar la casilla, sin enviar nada', () => {
        pedirFinalizar({ clasificacionOculta: false });
        casilla().checked = true;
        casilla().dispatchEvent(new Event('change'));
        refrescar();
        expect(dialogo().textContent).toContain('Poderás publicala despois desde «Público».');
        expect(dialogo().textContent).not.toContain(GL['finalizar.ocultar.non']);
        httpMock.expectNone(`${URL}/estado`);
      });

      it('confirmar con la casilla marcada envía ocultarClasificacion: true', () => {
        pedirFinalizar({ clasificacionOculta: false });
        casilla().checked = true;
        casilla().dispatchEvent(new Event('change'));
        refrescar();
        boton(GL['comun.confirmar'], dialogo())!.click();
        const req = httpMock.expectOne(`${URL}/estado`);
        expect(req.request.body).toEqual({ estado: 'FINALIZADA', ocultarClasificacion: true });
        req.flush(
          detallePrueba('FINALIZADA', { version: 4, fechaFin: '2027-06-19T17:00:00Z', clasificacionOculta: true }),
        );
        refrescar();
        atender('resultados', 'FINALIZADA');
        // "Resultados" muestra el aviso sin botón, con el enlace a "Público" (spec 011, D78)
        expect(el.querySelector('app-publicacion-clasificacion')).toBeNull();
        expect(el.querySelector('.aviso-publicacion')!.textContent).toContain(GL['publicacion.pendente']);
        expect(el.querySelector('.aviso-publicacion a')!.textContent).toContain(GL['publicacion.ir_publico']);
      });

      it('cancelar no envía nada, y la casilla de la próxima vez parte otra vez de la relectura', () => {
        pedirFinalizar({ clasificacionOculta: false });
        casilla().checked = true;
        casilla().dispatchEvent(new Event('change'));
        boton(GL['comun.cancelar'], dialogo())!.click();
        refrescar();
        httpMock.expectNone(`${URL}/estado`);
        expect(dialogo().hasAttribute('open')).toBe(false);
        pedirFinalizar({ clasificacionOculta: false });
        expect(casilla().checked).toBe(false);
      });

      it('una relectura fallida deja el error debajo de la cabecera y no abre el diálogo', () => {
        botonArriba(GL['competicion.finalizar'])!.click();
        httpMock.expectOne(URL).error(new ProgressEvent('error'), { status: 0 });
        refrescar();
        expect(dialogo().hasAttribute('open')).toBe(false);
        expect(el.querySelector('app-cabecera-competicion')!.nextElementSibling!.textContent).toContain(
          GL['erro.SEN_CONEXION'],
        );
      });

      it('una relectura que ya dice FINALIZADA avisa (TRANSICION_NO_PERMITIDA), recarga y no abre el diálogo', () => {
        botonArriba(GL['competicion.finalizar'])!.click();
        refrescar();
        const finalizada = detallePrueba('FINALIZADA', { version: 5, fechaFin: '2027-06-19T17:00:00Z' });
        httpMock.expectOne(URL).flush(finalizada);
        refrescar();
        httpMock.expectOne(URL).flush(finalizada);
        refrescar();
        // "Resultados" se lee con el estado nuevo
        httpMock.expectOne(URL_CLASIFICACION).flush(clasificacionPrueba({ estadoCompeticion: 'FINALIZADA' }));
        refrescar();
        expect(dialogo().hasAttribute('open')).toBe(false);
        expect(texto()).toContain(GL['aviso.TRANSICION_NO_PERMITIDA']);
      });
    });

    describe('"Publicar clasificación" en FINALIZADA, desde "Público" (spec 011, D72, D78)', () => {
      const cambios = { fechaInicio: '2027-06-19T08:00:00Z', fechaFin: '2027-06-19T17:00:00Z' };

      it('con la clasificación oculta: "Resultados" avisa; en "Público", confirmar publica y el aviso desaparece', () => {
        cargar('FINALIZADA', { ...cambios, clasificacionOculta: true });
        expect(el.querySelector('.aviso-publicacion')).toBeTruthy();
        expect(boton(GL['publicacion.boton'])).toBeUndefined();
        fixture.destroy();
        cargar('FINALIZADA', { ...cambios, clasificacionOculta: true }, 'publico');
        const publicacion = el.querySelector('app-publicacion-clasificacion')!;
        expect(publicacion.textContent).toContain(GL['publicacion.pendente']);
        boton(GL['publicacion.boton'], publicacion)!.click();
        refrescar();
        boton(GL['publicacion.publicar'], publicacion.querySelector('dialog')!)!.click();
        const req = httpMock.expectOne(`${URL}/publicar-clasificacion`);
        expect(req.request.method).toBe('POST');
        req.flush({ estadoCompeticion: 'FINALIZADA', clasificacionOculta: false });
        refrescar();
        expect(el.querySelector('app-publicacion-clasificacion')!.textContent).toContain(GL['publicacion.feita']);
        expect(boton(GL['publicacion.boton'])).toBeUndefined();
      });

      it('ya publicada: "Resultados" sin aviso y "Público" solo con "Clasificación publicada"', () => {
        cargar('FINALIZADA', { ...cambios, clasificacionOculta: false });
        expect(el.querySelector('.aviso-publicacion')).toBeNull();
        fixture.destroy();
        cargar('FINALIZADA', { ...cambios, clasificacionOculta: false }, 'publico');
        expect(el.querySelector('app-publicacion-clasificacion')!.textContent).toContain(GL['publicacion.feita']);
        expect(interruptor()).toBeNull();
      });
    });
  });

  // ---- Borrado de datos personales: textos del organizador (spec 012, T4, RF12, RF13, RF19; PB1) ----

  describe('aviso del borrado de datos personales (spec 012)', () => {
    const PREVISTO = 'Os datos persoais eliminaranse ao rematar o 27/06/2027.';
    const FEITO = 'Datos persoais eliminados o 28/06/2027.';
    const SEN_FINALIZAR_EN_CURSO =
      'Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.';
    const SEN_FINALIZAR_ABIERTA =
      'Esta competición non está finalizada: os datos persoais non se eliminarán ata que a comeces e a finalices, ou a elimines.';
    const borrado = (b: Partial<BorradoDatos>): Partial<CompeticionDetalle> => ({
      borradoDatos: { ultimoDia: null, diaBorrado: null, atrasado: false, sinFinalizar: false, ...b },
    });
    /** Los <p role="status"> del texto del borrado que contienen un texto. */
    const parrafo = (texto: string) =>
      Array.from(el.querySelectorAll('p[role="status"]')).find((p) => p.textContent!.includes(texto));

    it('FINALIZADA, "Datos básicos": entre el aviso de configuración bloqueada y el resumen', () => {
      cargar('FINALIZADA', borrado({ ultimoDia: '2027-06-27' }), 'datos-basicos');
      const aviso = parrafo(PREVISTO)!;
      expect(aviso).toBeTruthy();
      const bloqueada = parrafo('A configuración está bloqueada')!;
      const resumen = el.querySelector('app-resumen-configuracion')!;
      expect(bloqueada.compareDocumentPosition(aviso) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
      expect(aviso.compareDocumentPosition(resumen) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('EN_CURSO sin finalizar, "Datos básicos": debajo del aviso de bloqueo y encima del resumen', () => {
      cargar('EN_CURSO', borrado({ sinFinalizar: true }), 'datos-basicos');
      const aviso = parrafo(SEN_FINALIZAR_EN_CURSO)!;
      expect(aviso).toBeTruthy();
      const bloqueada = parrafo('A configuración está bloqueada')!;
      const resumen = el.querySelector('app-resumen-configuracion')!;
      expect(bloqueada.compareDocumentPosition(aviso) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
      expect(aviso.compareDocumentPosition(resumen) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('INSCRIPCION_ABIERTA sin finalizar, "Datos básicos": encima del formulario', () => {
      cargar('INSCRIPCION_ABIERTA', borrado({ sinFinalizar: true }), 'datos-basicos');
      const aviso = parrafo(SEN_FINALIZAR_ABIERTA)!;
      expect(aviso).toBeTruthy();
      const formulario = el.querySelector('app-formulario-configuracion')!;
      expect(aviso.compareDocumentPosition(formulario) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('FINALIZADA, "Parellas": el texto va encima de la lista', () => {
      cargar('FINALIZADA', borrado({ diaBorrado: '2027-06-28' }), 'parellas');
      const aviso = parrafo(FEITO)!;
      expect(aviso).toBeTruthy();
      const lista = el.querySelector('app-parejas')!;
      expect(aviso.compareDocumentPosition(lista) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('FINALIZADA individual, "Participantes": el mismo texto', () => {
      cargar('FINALIZADA', { personasPorEquipo: 1, ...borrado({ ultimoDia: '2027-06-27' }) }, 'participantes');
      expect(parrafo(PREVISTO)).toBeTruthy();
    });

    it('EN_CURSO sin finalizar: en "Parellas" no sale el aviso (D44)', () => {
      cargar('EN_CURSO', borrado({ sinFinalizar: true }), 'parellas');
      expect(parrafo(SEN_FINALIZAR_EN_CURSO)).toBeUndefined();
    });

    it('sin nada que decir (EN_CURSO sin el indicador), no hay ningun texto del borrado', () => {
      cargar('EN_CURSO', {}, 'datos-basicos');
      expect(el.querySelector('app-aviso-borrado-datos')!.querySelector('p')).toBeNull();
    });
  });

  // ---- Clasificación pública: tarjeta del organizador (spec 011, T3, RF26, PA2) ----

  describe('tarjeta "Clasificación pública" (spec 011, RF26, RF35)', () => {
    const tarjetaPublica = () => el.querySelector('app-ligazon-publica');
    const URL_PUBLICA = `${location.origin}/p/K7M4XQ2ABCDE`;

    it('INSCRIPCION_ABIERTA: en "Público", justo debajo de la del interruptor', () => {
      cargar('INSCRIPCION_ABIERTA', {}, 'publico');
      expect(tarjetaPublica()).toBeTruthy();
      expect(tarjetaPublica()!.textContent).toContain(GL['ligazon.titulo']);
      expect(tarjetaPublica()!.querySelector<HTMLInputElement>('input.direccion')!.value).toBe(URL_PUBLICA);
      const interruptor = el.querySelector('.tarjeta-visibilidade')!;
      expect(interruptor.nextElementSibling).toBe(tarjetaPublica());
    });

    it('BORRADOR: no hay tarjeta en ningún paso', () => {
      cargar('BORRADOR');
      expect(tarjetaPublica()).toBeNull();
      fixture.destroy();
      cargar('BORRADOR', {}, 'paso-2');
      expect(tarjetaPublica()).toBeNull();
    });

    it('en las demás pestañas no hay tarjeta, ni en "Datos básicos" ni en "Resultados"', () => {
      cargar('INSCRIPCION_ABIERTA', {}, 'parellas');
      expect(tarjetaPublica()).toBeNull();
      fixture.destroy();
      cargar('INSCRIPCION_ABIERTA', {}, 'datos-basicos');
      expect(tarjetaPublica()).toBeNull();
      for (const estado of ['EN_CURSO', 'FINALIZADA'] as const) {
        fixture.destroy();
        cargar(estado, {}, 'datos-basicos');
        expect(tarjetaPublica(), estado).toBeNull();
        fixture.destroy();
        cargar(estado, {}, 'resultados');
        expect(tarjetaPublica(), estado).toBeNull();
      }
    });

    it('EN_CURSO y FINALIZADA: en "Público"', () => {
      for (const estado of ['EN_CURSO', 'FINALIZADA'] as const) {
        cargar(estado, {}, 'publico');
        expect(tarjetaPublica(), estado).toBeTruthy();
        expect(tarjetaPublica()!.querySelector<HTMLInputElement>('input.direccion')!.value).toBe(URL_PUBLICA);
        fixture.destroy();
      }
    });

    it('caducada: dice que caducó, sin dirección ni botones', () => {
      cargar(
        'FINALIZADA',
        {
          ligazonPublica: {
            codigo: 'K7M4XQ2ABCDE',
            caducaEn: '2027-06-27T22:00:00Z',
            ultimoDia: '2027-06-27',
            caducada: true,
          },
        },
        'publico',
      );
      expect(tarjetaPublica()!.textContent).toContain('A ligazón pública caducou o 27/06/2027');
      expect(tarjetaPublica()!.querySelector('input, button, a')).toBeNull();
    });

    it('tocarla no activa la pregunta de cambios sin guardar al volver', () => {
      cargar('INSCRIPCION_ABIERTA', {}, 'publico');
      Object.defineProperty(navigator, 'clipboard', {
        value: { writeText: vi.fn().mockResolvedValue(undefined) },
        configurable: true,
      });
      boton(GL['ligazon.copiar'], tarjetaPublica()!)!.click();
      refrescar();
      boton(GL['competicion.volver'])!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      expect(navegar).toHaveBeenCalledWith(['/competiciones']);
      Object.defineProperty(navigator, 'clipboard', { value: undefined, configurable: true });
    });
  });

  // ---- Vista desactualizada desde las pestanas (RF6, T4) ----

  describe('vista desactualizada desde las pestanas', () => {
    const FINALIZADA = { fechaInicio: '2027-06-19T08:00:00Z', fechaFin: '2027-06-19T17:00:00Z', version: 4 };
    const dosVias = [
      { pruebaId: 21, numero: 1, monitorId: 5, monitorNombre: 'Uxía Pena' },
      { pruebaId: 22, numero: 2, monitorId: null, monitorNombre: null },
    ];
    const selectoresVias = () => Array.from(el.querySelectorAll<HTMLSelectElement>('app-monitores table select'));

    /** Abre "Vías e monitores" o el paso 2 con dos vias y un monitor, y deja la asignacion lista para usarse. */
    function abrirConVias(estado: EstadoCompeticion, apartado: string) {
      abrir(apartado);
      httpMock.expectOne(URL).flush(detallePrueba(estado));
      refrescar();
      httpMock.expectOne('/api/monitores').flush([{ id: 6, nombreUsuario: 'breixo', nombreCompleto: 'Breixo Lago' }]);
      httpMock.expectOne(`${URL}/vias`).flush(dosVias);
      refrescar();
    }

    function asignarVia2() {
      const select = selectoresVias()[1];
      select.value = '6';
      select.dispatchEvent(new Event('change'));
    }

    it('INSCRIPCION_CERRADA en "Parellas" avisa, recarga en FINALIZADA y sigue en "Parellas" en solo lectura', () => {
      cargar('EN_CURSO', {}, 'parellas');
      el.querySelector<HTMLFormElement>('app-alta-equipo form')!.dispatchEvent(new Event('submit'));
      rechazar(URL_EQUIPOS, ['INSCRIPCION_CERRADA']);
      httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', FINALIZADA));
      refrescar();
      // la lista se vuelve a leer con el estado nuevo y queda en solo lectura
      httpMock.expectOne(URL_EQUIPOS).flush(listaEquiposPrueba('FINALIZADA'));
      refrescar();
      expect(texto()).toContain(GL['aviso.INSCRIPCION_CERRADA']);
      expect(texto()).not.toContain(GL['erro.INSCRIPCION_CERRADA']);
      expect(activa()).toBe('Parellas');
      expect(navegar).not.toHaveBeenCalledWith(['/competiciones', '1', 'datos-basicos'], expect.anything());
      expect(el.querySelector('app-alta-equipo')).toBeNull();
      expect(texto()).toContain(GL['parellas.pechada']);
      expect(el.querySelector('app-barra-acciones')).toBeNull();
    });

    it('los filtros y el buscador de "Parellas" se conservan tras INSCRIPCION_CERRADA y empiezan de cero al cambiar de pestana (spec 007, RF6)', () => {
      abrir('parellas');
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO'));
      refrescar();
      httpMock.expectOne(URL_EQUIPOS).flush(listaFiltrosPrueba('EN_CURSO'));
      refrescar();
      const parejas = el.querySelector('app-parejas');
      const buscador = () => el.querySelector<HTMLInputElement>('app-parejas input.filtro')!;
      const selectorCategoria = () => el.querySelector<HTMLSelectElement>('app-herramientas-parejas .selectores select')!;
      const categoriaMarcada = () => {
        const s = selectorCategoria();
        return s.options[s.selectedIndex].textContent!.replace(/\s+/g, ' ').trim();
      };

      selectorCategoria().value = '1';
      selectorCategoria().dispatchEvent(new Event('change'));
      buscador().value = 'Marta';
      buscador().dispatchEvent(new Event('input'));
      refrescar();
      expect(categoriaMarcada()).toBe('Mixta');

      el.querySelector<HTMLFormElement>('app-alta-equipo form')!.dispatchEvent(new Event('submit'));
      rechazar(URL_EQUIPOS, ['INSCRIPCION_CERRADA']);
      httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', FINALIZADA));
      refrescar();
      httpMock.expectOne(URL_EQUIPOS).flush(listaFiltrosPrueba('FINALIZADA'));
      refrescar();

      // Misma instancia del componente, ya en solo lectura, con filtro y busqueda intactos.
      expect(el.querySelector('app-parejas')).toBe(parejas);
      expect(el.querySelector('app-alta-equipo')).toBeNull();
      expect(categoriaMarcada()).toBe('Mixta');
      expect(buscador().value).toBe('Marta');

      // Al cambiar de pestana y volver, empiezan de cero.
      pestana('Vías e monitores')!.click();
      refrescar();
      atender('vias-monitores', 'FINALIZADA');
      pestana('Parellas')!.click();
      refrescar();
      httpMock.expectOne(URL_EQUIPOS).flush(listaFiltrosPrueba('FINALIZADA'));
      refrescar();
      expect(categoriaMarcada()).toBe('Todas');
      expect(buscador().value).toBe('');
    });

    it('CONFIGURACION_BLOQUEADA en la asignacion recarga en FINALIZADA, en "Vías e monitores", con la asignacion en solo lectura', () => {
      abrirConVias('EN_CURSO', 'vias-monitores');
      asignarVia2();
      rechazar(`${URL}/vias/22/monitor`, ['CONFIGURACION_BLOQUEADA']);
      httpMock.expectOne(URL).flush(detallePrueba('FINALIZADA', FINALIZADA));
      // MonitoresComponent vuelve a leer monitores y vias
      httpMock.expectOne('/api/monitores').flush([{ id: 6, nombreUsuario: 'breixo', nombreCompleto: 'Breixo Lago' }]);
      httpMock.expectOne(`${URL}/vias`).flush(dosVias);
      refrescar();
      expect(texto()).toContain(GL['aviso.CONFIGURACION_BLOQUEADA']);
      expect(texto()).not.toContain(GL['erro.CONFIGURACION_BLOQUEADA']);
      expect(activa()).toBe('Vías e monitores');
      expect(selectoresVias().length).toBe(2);
      expect(selectoresVias().every((s) => s.disabled)).toBe(true);
      expect(el.querySelector('app-barra-acciones')).toBeNull();
    });

    it('PRUEBA_NO_ENCONTRADA en el paso 2 avisa y se queda en el paso 2 con las vias releidas', () => {
      abrirConVias('BORRADOR', 'paso-2');
      asignarVia2();
      rechazar(`${URL}/vias/22/monitor`, ['PRUEBA_NO_ENCONTRADA']);
      httpMock.expectOne(URL).flush(detallePrueba('BORRADOR', { version: 4, numVias: 1 }));
      httpMock.expectOne('/api/monitores').flush([{ id: 6, nombreUsuario: 'breixo', nombreCompleto: 'Breixo Lago' }]);
      httpMock.expectOne(`${URL}/vias`).flush(dosVias.slice(0, 1));
      refrescar();
      expect(texto()).toContain(GL['aviso.PRUEBA_NO_ENCONTRADA']);
      expect(texto()).not.toContain(GL['erro.PRUEBA_NO_ENCONTRADA']);
      expect(el.querySelector('app-monitores')).not.toBeNull();
      expect(navegar).not.toHaveBeenCalledWith(['/competiciones', '1', 'paso-1'], expect.anything());
      expect(selectoresVias().length).toBe(1);
    });

    it('PRUEBA_NO_ENCONTRADA en "Vías e monitores" de EN_CURSO se queda en la misma pestana', () => {
      abrirConVias('EN_CURSO', 'vias-monitores');
      asignarVia2();
      rechazar(`${URL}/vias/22/monitor`, ['PRUEBA_NO_ENCONTRADA']);
      httpMock.expectOne(URL).flush(detallePrueba('EN_CURSO', { version: 4, numVias: 1 }));
      httpMock.expectOne('/api/monitores').flush([]);
      httpMock.expectOne(`${URL}/vias`).flush(dosVias.slice(0, 1));
      refrescar();
      expect(texto()).toContain(GL['aviso.PRUEBA_NO_ENCONTRADA']);
      expect(activa()).toBe('Vías e monitores');
      expect(selectoresVias().length).toBe(1);
    });
  });

  // ---- Lo que no debe haber ----

  for (const estado of ['BORRADOR', 'INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'] as const) {
    it(`en ${estado} no hay boton "Eliminar" de la competicion ni enlace "Parellas"`, () => {
      cargar(estado);
      const propios = Array.from(el.querySelectorAll<HTMLElement>('button, a')).filter(
        (b) => !b.closest('app-parejas, app-categorias, app-monitores, app-navegacion-competicion'),
      );
      for (const b of propios) {
        expect(b.textContent?.trim()).not.toBe('Eliminar');
        expect(b.textContent?.trim()).not.toBe(GL['competicion.parellas']);
      }
      expect(el.querySelector('a[href$="/parellas"]')).toBeNull();
    });
  }
});
