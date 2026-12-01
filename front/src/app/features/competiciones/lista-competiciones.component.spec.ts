import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { CompeticionResumen } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';
import { GL } from '../../core/i18n/gl';
import { resumenPrueba } from '../../testing/datos-prueba';
import { parchearDialog } from '../../testing/polyfill-dialog';
import { ListaCompeticionesComponent } from './lista-competiciones.component';

describe('ListaCompeticionesComponent', () => {
  let fixture: ComponentFixture<ListaCompeticionesComponent>;
  let httpMock: HttpTestingController;

  function abrir(lista: CompeticionResumen[] = []): HTMLElement {
    fixture = TestBed.createComponent(ListaCompeticionesComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/competiciones').flush(lista);
    fixture.detectChanges();
    return fixture.nativeElement;
  }

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('muestra el aviso pendiente de AvisoService (RF13) y lo consume: se muestra una sola vez', () => {
    const avisos = TestBed.inject(AvisoService);
    avisos.poner('erro.COMPETICION_NO_ENCONTRADA');
    const el = abrir();

    expect(el.querySelector('[role="status"]')!.textContent).toContain(GL['erro.COMPETICION_NO_ENCONTRADA']);
    expect(avisos.pendiente()).toBeNull();

    fixture.destroy();
    expect(abrir().querySelector('[role="status"]')).toBeNull();
  });

  it('sin aviso pendiente no hay ningun aviso', () => {
    expect(abrir().querySelector('[role="status"]')).toBeNull();
  });

  describe('eliminar (RF2, RF3, RF6)', () => {
    const lista = () => [
      resumenPrueba('BORRADOR', { id: 1, nombre: 'Borrador' }),
      resumenPrueba('INSCRIPCION_ABIERTA', {
        id: 2,
        nombre: 'Proba Bonobo',
        totalEquipos: 2,
        totalParticipantes: 3,
      }),
      resumenPrueba('EN_CURSO', { id: 3, nombre: 'En curso' }),
      resumenPrueba('FINALIZADA', { id: 4, nombre: 'Rematada' }),
    ];
    const fila = (el: HTMLElement, nombre: string) =>
      Array.from(el.querySelectorAll('tbody tr')).find((f) => f.textContent?.includes(nombre));
    const botonEliminar = (el: HTMLElement, nombre: string) =>
      Array.from(fila(el, nombre)?.querySelectorAll('button') ?? []).find(
        (b) => b.textContent?.trim() === GL['lista.eliminar'],
      );
    const dialogo = (el: HTMLElement) => el.querySelector('app-dialogo-eliminar-competicion dialog')!;
    const botonDialogo = (el: HTMLElement, texto: string) =>
      Array.from(dialogo(el).querySelectorAll('button')).find((b) => b.textContent?.trim() === texto)!;

    /** Abre el diálogo de "Proba Bonobo" y escribe su nombre para habilitar el botón. */
    function pedirEliminar(el: HTMLElement) {
      botonEliminar(el, 'Proba Bonobo')!.click();
      fixture.detectChanges();
      fixture.detectChanges();
      const campo = dialogo(el).querySelector<HTMLInputElement>('input[type="text"]')!;
      campo.value = 'Proba Bonobo';
      campo.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    }
    function confirmar(el: HTMLElement) {
      botonDialogo(el, GL['eliminar.confirmar']).click();
      fixture.detectChanges();
    }

    it('"Eliminar" sale en BORRADOR, INSCRIPCION_ABIERTA y FINALIZADA y no en EN_CURSO', () => {
      const el = abrir(lista());
      expect(botonEliminar(el, 'Borrador')).toBeTruthy();
      expect(botonEliminar(el, 'Proba Bonobo')).toBeTruthy();
      expect(botonEliminar(el, 'Rematada')).toBeTruthy();
      expect(fila(el, 'En curso')).toBeTruthy();
      expect(botonEliminar(el, 'En curso')).toBeUndefined();
    });

    it('pulsar "Eliminar" abre el dialogo con las cifras y no envia ninguna peticion', () => {
      const el = abrir(lista());
      expect(dialogo(el).hasAttribute('open')).toBe(false);
      botonEliminar(el, 'Proba Bonobo')!.click();
      fixture.detectChanges();
      fixture.detectChanges();
      expect(dialogo(el).hasAttribute('open')).toBe(true);
      expect(dialogo(el).textContent).toContain('2 equipos e 3 participantes');
      httpMock.expectNone('/api/competiciones/2');
    });

    it('cancelar cierra el dialogo y no envia el DELETE', () => {
      const el = abrir(lista());
      pedirEliminar(el);
      botonDialogo(el, GL['comun.cancelar']).click();
      fixture.detectChanges();
      expect(dialogo(el).hasAttribute('open')).toBe(false);
      httpMock.expectNone('/api/competiciones/2');
      expect(fila(el, 'Proba Bonobo')).toBeTruthy();
    });

    it('confirmar envia DELETE y la fila desaparece sin un nuevo GET', () => {
      const el = abrir(lista());
      pedirEliminar(el);
      confirmar(el);
      const req = httpMock.expectOne('/api/competiciones/2');
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
      fixture.detectChanges();
      expect(fila(el, 'Proba Bonobo')).toBeUndefined();
      expect(fila(el, 'Borrador')).toBeTruthy();
      expect(dialogo(el).hasAttribute('open')).toBe(false);
      httpMock.expectNone('/api/competiciones');
    });

    it('COMPETICION_NO_ENCONTRADA: muestra el mensaje y quita la fila igualmente', () => {
      const el = abrir(lista());
      pedirEliminar(el);
      confirmar(el);
      httpMock
        .expectOne('/api/competiciones/2')
        .flush({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
      fixture.detectChanges();
      expect(el.querySelector('[role="alert"]')!.textContent).toContain(
        GL['erro.COMPETICION_NO_ENCONTRADA'],
      );
      expect(fila(el, 'Proba Bonobo')).toBeUndefined();
      httpMock.expectNone('/api/competiciones');
    });

    it('COMPETICION_NO_ELIMINABLE: muestra el mensaje y recarga la lista con la competicion en curso', () => {
      const el = abrir(lista());
      pedirEliminar(el);
      confirmar(el);
      httpMock
        .expectOne('/api/competiciones/2')
        .flush({ codigos: ['COMPETICION_NO_ELIMINABLE'] }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();
      expect(el.querySelector('[role="alert"]')!.textContent).toContain(
        GL['erro.COMPETICION_NO_ELIMINABLE'],
      );
      const recarga = httpMock.expectOne('/api/competiciones');
      expect(recarga.request.method).toBe('GET');
      recarga.flush([
        resumenPrueba('EN_CURSO', { id: 2, nombre: 'Proba Bonobo', totalEquipos: 2, totalParticipantes: 3 }),
      ]);
      fixture.detectChanges();
      expect(fila(el, 'Proba Bonobo')).toBeTruthy();
      expect(botonEliminar(el, 'Proba Bonobo')).toBeUndefined();
      expect(dialogo(el).hasAttribute('open')).toBe(false);
      // El mensaje del 409 debe seguir visible tras recargar.
      expect(el.querySelector('[role="alert"]')!.textContent).toContain(
        GL['erro.COMPETICION_NO_ELIMINABLE'],
      );
    });
  });

  describe('crear (RF9)', () => {
    afterEach(() => vi.useRealTimers());

    it('el selector de fecha no deja elegir dias anteriores al hoy de Madrid', () => {
      // 23:30 UTC del 12/11/2026 son las 00:30 del 13/11 en Madrid: "hoy" es el 13.
      vi.useFakeTimers({ toFake: ['Date'] });
      vi.setSystemTime(new Date('2026-11-12T23:30:00Z'));
      const el = abrir();
      expect(el.querySelector<HTMLInputElement>('#fecha')!.min).toBe('2026-11-13');
    });

    it('si la lista sigue abierta tras la medianoche de Madrid, el min pasa al dia nuevo', () => {
      vi.useFakeTimers({ toFake: ['Date'] });
      vi.setSystemTime(new Date('2026-11-12T22:50:00Z')); // 23:50 del 12/11 en Madrid
      const el = abrir();
      expect(el.querySelector<HTMLInputElement>('#fecha')!.min).toBe('2026-11-12');
      vi.setSystemTime(new Date('2026-11-12T23:10:00Z')); // 00:10 del 13/11 en Madrid
      el.querySelector<HTMLInputElement>('#fecha')!.dispatchEvent(new Event('focus')); // va a elegir la fecha
      fixture.detectChanges();
      expect(el.querySelector<HTMLInputElement>('#fecha')!.min).toBe('2026-11-13');
    });

    it('muestra FECHA_EVENTO_PASADA si el servidor la devuelve al crear y conserva lo escrito', () => {
      const el = abrir();
      const nombre = el.querySelector<HTMLInputElement>('#nombre')!;
      nombre.value = 'Nova';
      nombre.dispatchEvent(new Event('input'));
      el.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
      httpMock
        .expectOne('/api/competiciones')
        .flush({ codigos: ['FECHA_EVENTO_PASADA'] }, { status: 400, statusText: 'Bad Request' });
      fixture.detectChanges();
      expect(el.querySelector('[role="alert"]')!.textContent).toContain(GL['erro.FECHA_EVENTO_PASADA']);
      expect(nombre.value).toBe('Nova');
    });
  });

  describe('aviso de competicion sin finalizar (spec 012, RF13, D44)', () => {
    const EN_CURSO = 'Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.';
    const ABIERTA =
      'Esta competición non está finalizada: os datos persoais non se eliminarán ata que a comeces e a finalices, ou a elimines.';
    const fila = (el: HTMLElement, nombre: string) =>
      Array.from(el.querySelectorAll('tbody tr')).find((f) => f.textContent?.includes(nombre))!;

    it('con sinFinalizar, en la celda del estado, el texto de su estado', () => {
      const el = abrir([
        resumenPrueba('EN_CURSO', { id: 1, nombre: 'Liga de inverno', sinFinalizar: true }),
        resumenPrueba('INSCRIPCION_ABIERTA', { id: 2, nombre: 'Proba de primavera', sinFinalizar: true }),
      ]);
      expect(fila(el, 'Liga de inverno').querySelector('.aviso-lista')!.textContent!.trim()).toBe(EN_CURSO);
      expect(fila(el, 'Proba de primavera').querySelector('.aviso-lista')!.textContent!.trim()).toBe(ABIERTA);
    });

    it('sin la marca, nada', () => {
      const el = abrir([
        resumenPrueba('EN_CURSO', { id: 1, nombre: 'Liga de inverno' }),
        resumenPrueba('FINALIZADA', { id: 2, nombre: 'San Granito' }),
      ]);
      expect(el.querySelector('.aviso-lista')).toBeNull();
      expect(el.querySelector('[role="status"]')).toBeNull();
    });
  });
});
