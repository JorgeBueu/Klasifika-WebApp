import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AvisoService } from '../../core/avisos/aviso.service';
import { GL } from '../../core/i18n/gl';
import { equiposBuscadosPrueba, registroViaPrueba } from '../../testing/datos-prueba';
import { parchearDialog } from '../../testing/polyfill-dialog';
import { ViaMonitorComponent } from './via-monitor.component';

describe('ViaMonitorComponent (RF25 a RF30)', () => {
  let fixture: ComponentFixture<ViaMonitorComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;

  const BASE = '/api/monitor/competiciones/1/vias/24';
  const busqueda = (texto = '') => (r: { url: string; params: { get(k: string): string | null } }) =>
    r.url === `${BASE}/busqueda` && r.params.get('texto') === texto;

  const refrescar = () => {
    fixture.detectChanges();
    fixture.detectChanges();
  };
  const boton = (ambito: ParentNode, texto: string) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto) as
      | HTMLButtonElement
      | undefined;
  const persona = (id: number) => el.querySelector(`[data-participante="${id}"]`)!;
  const dialogo = () => el.querySelector('app-dialogo-confirmacion dialog')!;
  const fallo = (codigos: string[], status = 403) => ({
    cuerpo: { codigos },
    opciones: { status, statusText: 'Error' },
  });

  /** Atiende la lectura de la lista de competiciones del monitor, de donde sale la modalidad. */
  const atenderModalidad = (individual: boolean) =>
    httpMock
      .expectOne('/api/monitor/competiciones')
      .flush([{ id: 1, nombre: 'San Granito 2027', individual, vias: [{ pruebaId: 24, numero: 4 }] }]);

  /** Abre la pantalla y atiende la búsqueda inicial (texto vacío). */
  function abrir(individual = false) {
    fixture = TestBed.createComponent(ViaMonitorComponent);
    fixture.componentRef.setInput('id', '1');
    fixture.componentRef.setInput('pruebaId', '24');
    fixture.detectChanges();
    atenderModalidad(individual);
    httpMock.expectOne(busqueda()).flush(equiposBuscadosPrueba());
    refrescar();
    el = fixture.nativeElement;
  }

  /** Elige Rocainómanas y atiende la pantalla de registro. */
  function elegirRocainomanas(registro = registroViaPrueba()) {
    (el.querySelectorAll('button.equipo')[0] as HTMLButtonElement).click();
    httpMock.expectOne(`${BASE}/equipos/100`).flush(registro);
    refrescar();
  }

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('al abrir lista los equipos con alguien dentro (búsqueda con texto vacío)', () => {
    abrir();
    expect(el.querySelectorAll('button.equipo').length).toBe(2);
  });

  it('buscar envía el texto escrito al servidor', () => {
    abrir();
    const campo = el.querySelector('input')!;
    campo.value = 'rocai';
    campo.dispatchEvent(new Event('input'));
    httpMock.expectOne(busqueda('rocai')).flush([equiposBuscadosPrueba()[0]]);
    refrescar();
    expect(el.querySelectorAll('button.equipo').length).toBe(1);
  });

  it('elegir un equipo muestra la pantalla de registro con sus integrantes', () => {
    abrir();
    elegirRocainomanas();
    expect(el.querySelector('h1')!.textContent).toContain('Rocainómanas');
    expect(el.querySelector('h1')!.textContent).toContain('Vía 4');
    expect(el.querySelectorAll('[data-participante]').length).toBe(2);
  });

  it('confirma con PUT enviando solo la persona cambiada y vuelve al buscador con el aviso', () => {
    abrir();
    elegirRocainomanas();
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), GL['via.non_intentada'])!.click();
    fixture.detectChanges();
    boton(el, GL['via.confirmar'])!.click();

    const req = httpMock.expectOne(`${BASE}/resultados`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ resultados: [{ participanteId: 1001, etiqueta: 'VIA_ZONA_2' }] });
    req.flush(null, { status: 204, statusText: 'No Content' });
    httpMock.expectOne(busqueda()).flush(equiposBuscadosPrueba());
    refrescar();
    expect(el.textContent).toContain(GL['via.gardado']);
    expect(el.querySelector('app-registro-via')).toBeNull();
  });

  it('"Borrar resultado" con confirmación envía DELETE y recarga el registro', () => {
    abrir();
    elegirRocainomanas(
      registroViaPrueba({
        integrantes: [
          { participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 },
          { participanteId: 1000, nombre: 'Lucía', etiqueta: null, puntos: null },
        ],
      }),
    );
    boton(persona(1001), GL['resultado.borrar'])!.click();
    refrescar();
    httpMock.expectNone(`${BASE}/participantes/1001`);
    boton(dialogo(), GL['comun.confirmar'])!.click();
    const req = httpMock.expectOne(`${BASE}/participantes/1001`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    httpMock.expectOne(`${BASE}/equipos/100`).flush(registroViaPrueba());
    refrescar();
    expect(boton(persona(1001), GL['resultado.borrar'])).toBeUndefined();
    expect(boton(persona(1001), GL['via.non_intentada'])).toBeTruthy();
  });

  it('VIA_NO_ASIGNADA al confirmar muestra el error en la lista de vías, recargada', () => {
    abrir();
    elegirRocainomanas();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), 'Zona 1')!.click();
    fixture.detectChanges();
    boton(el, GL['via.confirmar'])!.click();
    const f = fallo(['VIA_NO_ASIGNADA']);
    httpMock.expectOne(`${BASE}/resultados`).flush(f.cuerpo, f.opciones);

    expect(navegar).toHaveBeenCalledWith(['/monitor']);
    expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.VIA_NO_ASIGNADA');
  });

  it('RESULTADOS_CERRADOS al confirmar vuelve a la lista de competiciones con el aviso', () => {
    abrir();
    elegirRocainomanas();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), 'Zona 1')!.click();
    fixture.detectChanges();
    boton(el, GL['via.confirmar'])!.click();
    const f = fallo(['RESULTADOS_CERRADOS'], 409);
    httpMock.expectOne(`${BASE}/resultados`).flush(f.cuerpo, f.opciones);

    expect(navegar).toHaveBeenCalledWith(['/monitor']);
    expect(TestBed.inject(AvisoService).pendiente()).toBe('erro.RESULTADOS_CERRADOS');
  });

  it('PARTICIPANTE_NO_ENCONTRADO muestra el error y recarga el registro, perdiendo las marcas', () => {
    abrir();
    elegirRocainomanas();
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), 'Zona 1')!.click();
    fixture.detectChanges();
    boton(el, GL['via.confirmar'])!.click();
    const f = fallo(['PARTICIPANTE_NO_ENCONTRADO'], 404);
    httpMock.expectOne(`${BASE}/resultados`).flush(f.cuerpo, f.opciones);

    // Lucía ya no existe: el registro vuelve solo con Marta y sin marcas.
    httpMock
      .expectOne(`${BASE}/equipos/100`)
      .flush(registroViaPrueba({ integrantes: [registroViaPrueba().integrantes[0]] }));
    refrescar();
    expect(el.textContent).toContain(GL['erro.PARTICIPANTE_NO_ENCONTRADO']);
    expect(el.querySelectorAll('[data-participante]').length).toBe(1);
    expect(persona(1001).querySelector('[aria-pressed="true"]')).toBeNull();
  });

  it('un error de otro tipo (NIVEL_NO_VALIDO) se muestra y deja la pantalla como estaba', () => {
    abrir();
    elegirRocainomanas();
    boton(persona(1001), 'Zona 2')!.click();
    boton(persona(1000), 'Zona 1')!.click();
    fixture.detectChanges();
    boton(el, GL['via.confirmar'])!.click();
    const f = fallo(['NIVEL_NO_VALIDO'], 400);
    httpMock.expectOne(`${BASE}/resultados`).flush(f.cuerpo, f.opciones);
    refrescar();
    expect(el.textContent).toContain(GL['erro.NIVEL_NO_VALIDO']);
    expect(persona(1001).querySelector('[aria-pressed="true"]')).toBeTruthy();
  });

  it('VIA_NO_ASIGNADA al buscar también lleva a la lista', () => {
    fixture = TestBed.createComponent(ViaMonitorComponent);
    fixture.componentRef.setInput('id', '1');
    fixture.componentRef.setInput('pruebaId', '24');
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
    atenderModalidad(false);
    const f = fallo(['VIA_NO_ASIGNADA']);
    httpMock.expectOne(busqueda()).flush(f.cuerpo, f.opciones);
    expect(navegar).toHaveBeenCalledWith(['/monitor']);
  });

  it('"Buscar outro equipo" vuelve al buscador', () => {
    abrir();
    elegirRocainomanas();
    boton(el, GL['via.outra_busca'])!.click();
    httpMock.expectOne(busqueda()).flush(equiposBuscadosPrueba());
    refrescar();
    expect(el.querySelector('app-registro-via')).toBeNull();
    expect(el.querySelectorAll('button.equipo').length).toBe(2);
  });

  describe('en una competición individual (spec 004)', () => {
    it('el buscador y "Buscar outra persoa" no hablan de equipos', () => {
      abrir(true);
      expect(el.querySelector('input')!.placeholder).toBe(GL['resultados.buscar_individual']);
      elegirRocainomanas();
      expect(boton(el, GL['via.outra_busca_individual'])).toBeTruthy();
      expect(boton(el, GL['via.outra_busca'])).toBeUndefined();
    });

    it('en parejas sigue hablando de equipo o persoa', () => {
      abrir(false);
      expect(el.querySelector('input')!.placeholder).toBe(GL['monitor.buscar']);
      elegirRocainomanas();
      expect(boton(el, GL['via.outra_busca'])).toBeTruthy();
    });

    it('EQUIPO_NO_ENCONTRADO sale con el texto de persona', () => {
      abrir(true);
      (el.querySelectorAll('button.equipo')[0] as HTMLButtonElement).click();
      const f = fallo(['EQUIPO_NO_ENCONTRADO'], 404);
      httpMock.expectOne(`${BASE}/equipos/100`).flush(f.cuerpo, f.opciones);
      // al volver al buscador se recarga la lista
      httpMock.expectOne(busqueda()).flush(equiposBuscadosPrueba());
      refrescar();
      expect(el.textContent).toContain(GL['erro.individual.EQUIPO_NO_ENCONTRADO']);
      expect(el.textContent).not.toContain(GL['erro.EQUIPO_NO_ENCONTRADO']);
    });
  });
});
