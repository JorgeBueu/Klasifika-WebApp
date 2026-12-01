import { provideHttpClient } from '@angular/common/http';
import { signal } from '@angular/core';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import {
  clasificacionPrueba,
  fichaEquipoPrueba,
  registroBloquePrueba,
  registroViaPrueba,
} from '../../../testing/datos-prueba';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { DirectoResultadosService } from './directo-resultados.service';
import { ResultadosComponent } from './resultados.component';

/** Directo falso: el test sube `releer` o activa los avisos a mano y mira qué se le ha pedido. */
class DirectoFalso {
  readonly releer = signal(0);
  readonly sinConexion = signal(false);
  readonly finalizada = signal(false);
  readonly noEncontrada = signal(false);
  readonly iniciar = vi.fn();
  readonly detener = vi.fn();
  readonly lecturaOk = vi.fn();
  readonly lecturaFallida = vi.fn();
}

describe('ResultadosComponent (spec 009: clasificación, ficha y edición por dirección)', () => {
  let fixture: ComponentFixture<ResultadosComponent>;
  let httpMock: HttpTestingController;
  let navegar: ReturnType<typeof vi.spyOn>;
  let el: HTMLElement;
  let cerrados: number;
  let noEncontradas: number;
  let finalizadas: number;
  let directo: DirectoFalso;

  const BASE = '/api/competiciones/1/resultados';
  const REF = ['/competiciones', 1, 'resultados'];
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
  const fallo = (codigos: string[], status = 409) => ({
    cuerpo: { codigos },
    opciones: { status, statusText: 'Error' },
  });
  const fila = (id: number) => el.querySelector(`tr[data-equipo="${id}"]`) as HTMLElement | null;

  /**
   * Crea el componente con los inputs de la dirección. El `Router` es un espía que además imita lo que
   * hace la ruta de verdad: traduce los comandos de `navigate` a los inputs `equipoId` y `pruebaId`.
   */
  function crear(opciones: { individual?: boolean; estado?: EstadoCompeticion; equipoId?: string; pruebaId?: string } = {}) {
    fixture = TestBed.createComponent(ResultadosComponent);
    fixture.componentRef.setInput('competicionId', 1);
    fixture.componentRef.setInput('individual', opciones.individual ?? false);
    fixture.componentRef.setInput('estado', opciones.estado ?? 'EN_CURSO');
    fixture.componentRef.setInput('equipoId', opciones.equipoId);
    fixture.componentRef.setInput('pruebaId', opciones.pruebaId);
    cerrados = 0;
    noEncontradas = 0;
    finalizadas = 0;
    fixture.componentInstance.resultadosCerrados.subscribe(() => cerrados++);
    fixture.componentInstance.competicionNoEncontrada.subscribe(() => noEncontradas++);
    fixture.componentInstance.competicionFinalizada.subscribe(() => finalizadas++);
    navegar.mockImplementation(async (comandos: unknown[]) => {
      fixture.componentRef.setInput('equipoId', comandos[4] === undefined ? undefined : String(comandos[4]));
      fixture.componentRef.setInput('pruebaId', comandos[6] === undefined ? undefined : String(comandos[6]));
      return true;
    });
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  /** Abre la clasificación y atiende su lectura. */
  function abrir(opciones: Parameters<typeof crear>[0] = {}, clasificacion = clasificacionPrueba()) {
    crear(opciones);
    httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacion);
    refrescar();
  }

  /** Abre directamente la ficha de Rocainómanas (como al recargar la página en ella). */
  function abrirFicha(opciones: Parameters<typeof crear>[0] = {}) {
    crear({ equipoId: '100', ...opciones });
    httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
    refrescar();
  }

  /** Desde la ficha, abre la edición de una prueba y atiende su pantalla de registro. */
  function abrirPrueba(pruebaId: number, registro = registroViaPrueba()) {
    fixture.componentRef.setInput('pruebaId', String(pruebaId));
    refrescar();
    httpMock.expectOne(`${BASE}/pruebas/${pruebaId}/equipos/100`).flush(registro);
    refrescar();
  }

  beforeEach(() => {
    parchearDialog();
    directo = new DirectoFalso();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    // El directo es un servicio del propio componente (`providers`): se sustituye por el falso.
    TestBed.overrideComponent(ResultadosComponent, {
      set: { providers: [{ provide: DirectoResultadosService, useValue: directo }] },
    });
    httpMock = TestBed.inject(HttpTestingController);
    navegar = vi.spyOn(TestBed.inject(Router), 'navigate');
  });

  afterEach(() => httpMock.verify());

  describe('clasificación (RF6 a RF9)', () => {
    it('al abrir pide GET .../clasificacion y muestra la primera categoría', () => {
      abrir();
      expect(el.querySelector('h2')!.textContent!.trim()).toBe('Clasificación en directo · Mixta');
      expect(el.querySelectorAll('tbody tr').length).toBe(3);
      expect(el.querySelector('[role="group"] [aria-pressed="true"]')!.textContent!.trim()).toBe('Mixta');
    });

    it('con la competición FINALIZADA el título es "Clasificación final · Mixta"', () => {
      abrir({ estado: 'FINALIZADA' });
      expect(el.querySelector('h2')!.textContent!.trim()).toBe('Clasificación final · Mixta');
    });

    it('cambiar de categoría no hace ninguna petición', () => {
      abrir();
      (el.querySelectorAll('[role="group"] button')[1] as HTMLButtonElement).click();
      refrescar();
      expect(el.querySelector('h2')!.textContent!.trim()).toBe('Clasificación en directo · Feminina');
      expect(fila(110)).not.toBeNull();
      expect(fila(100)).toBeNull();
    });

    it('el buscador filtra dentro de la categoría sin pedir nada', () => {
      abrir();
      const campo = el.querySelector('input[type="search"]') as HTMLInputElement;
      campo.value = 'lucia';
      campo.dispatchEvent(new Event('input'));
      refrescar();
      expect(el.querySelectorAll('tbody tr').length).toBe(1);
      expect(fila(100)).not.toBeNull();
    });

    it('si la categoría elegida ya no existe en una lectura nueva, se vuelve a la primera (D16)', () => {
      abrir();
      (el.querySelectorAll('[role="group"] button')[2] as HTMLButtonElement).click();
      refrescar();
      expect(el.querySelector('h2')!.textContent).toContain('Masculina');
      // la clasificación se vuelve a leer (p. ej. al volver de la ficha) y Masculina ya no está
      fixture.componentRef.setInput('equipoId', '100');
      refrescar();
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      fixture.componentRef.setInput('equipoId', undefined);
      refrescar();
      const nueva = clasificacionPrueba();
      nueva.categorias = nueva.categorias.slice(0, 2);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(nueva);
      refrescar();
      expect(el.querySelector('h2')!.textContent).toContain('Mixta');
    });

    it('pulsar una fila navega a la ficha de ese equipo', () => {
      abrir();
      fila(100)!.click();
      expect(navegar).toHaveBeenCalledWith([...REF, 'equipos', 100], {});
    });

    it('al ir a la ficha y volver se conservan la categoría elegida y la búsqueda (D17)', () => {
      abrir();
      (el.querySelectorAll('[role="group"] button')[1] as HTMLButtonElement).click();
      refrescar();
      const campo = el.querySelector('input[type="search"]') as HTMLInputElement;
      campo.value = 'gat';
      campo.dispatchEvent(new Event('input'));
      refrescar();

      fila(111)!.click();
      refrescar();
      httpMock.expectOne(`${BASE}/equipos/111`).flush(fichaEquipoPrueba({ equipoId: 111, equipoNombre: 'Gatas do Granito' }));
      refrescar();
      expect(el.querySelector('app-clasificacion')).toBeNull();
      expect(el.querySelector('app-ficha-equipo')).not.toBeNull();

      boton(el, GL['ficha.volver'])!.click();
      expect(navegar).toHaveBeenLastCalledWith(REF, {});
      refrescar();
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
      refrescar();
      expect(el.querySelector('h2')!.textContent!.trim()).toBe('Clasificación en directo · Feminina');
      expect((el.querySelector('input[type="search"]') as HTMLInputElement).value).toBe('gat');
      expect(el.querySelectorAll('tbody tr').length).toBe(1);
    });

    it('en individual, sin "Integrantes" ni palabras de equipo', () => {
      abrir({ individual: true });
      expect(el.textContent).not.toContain('Integrantes');
      expect((el.querySelector('input[type="search"]') as HTMLInputElement).placeholder).toBe('Buscar persoa');
    });
  });

  describe('ficha (RF24)', () => {
    it('con equipoId en la dirección pide GET .../equipos/100 (y no la clasificación) y muestra la ficha', () => {
      abrirFicha();
      expect(el.querySelector('app-ficha-equipo')).not.toBeNull();
      expect(el.querySelectorAll('app-ficha-equipo button.prueba-boton').length).toBe(3);
      expect(el.querySelector('app-clasificacion')).toBeNull();
    });

    it('"← Volver á clasificación" navega a la dirección de la clasificación', () => {
      abrirFicha();
      boton(el, GL['ficha.volver'])!.click();
      expect(navegar).toHaveBeenCalledWith(REF, {});
    });

    it('con la competición FINALIZADA las tarjetas no son botones (solo lectura, D10)', () => {
      crear({ equipoId: '100', estado: 'FINALIZADA' });
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba({ estadoCompeticion: 'FINALIZADA' }));
      refrescar();
      expect(el.querySelectorAll('app-ficha-equipo [data-prueba]').length).toBe(3);
      expect(el.querySelectorAll('app-ficha-equipo button').length).toBe(0);
    });

    it('tocar una prueba navega a la dirección de su edición', () => {
      abrirFicha();
      (el.querySelector('[data-prueba="24"]') as HTMLButtonElement).click();
      expect(navegar).toHaveBeenCalledWith([...REF, 'equipos', '100', 'pruebas', 24], {});
    });

    it('una lectura FINALIZADA con la competición en EN_CURSO avisa para releer la competición (D28)', () => {
      crear({ equipoId: '100' });
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba({ estadoCompeticion: 'FINALIZADA' }));
      expect(finalizadas).toBe(1);
    });

    it('con la competición ya FINALIZADA no avisa', () => {
      crear({ equipoId: '100', estado: 'FINALIZADA' });
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba({ estadoCompeticion: 'FINALIZADA' }));
      expect(finalizadas).toBe(0);
    });

    it('EQUIPO_NO_ENCONTRADO muestra el aviso y lleva a la clasificación sustituyendo el historial (D37)', () => {
      crear({ equipoId: '999' });
      const f = fallo(['EQUIPO_NO_ENCONTRADO'], 404);
      httpMock.expectOne(`${BASE}/equipos/999`).flush(f.cuerpo, f.opciones);
      refrescar();
      expect(navegar).toHaveBeenCalledWith(REF, { replaceUrl: true });
      expect(el.textContent).toContain(GL['erro.EQUIPO_NO_ENCONTRADO']);
      // ya en la clasificación (la dirección cambió): se lee y el aviso se conserva
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
      refrescar();
      expect(el.querySelector('app-clasificacion')).not.toBeNull();
      expect(el.textContent).toContain(GL['erro.EQUIPO_NO_ENCONTRADO']);
    });

    it('un id que no es un número se trata como un equipo que no existe, sin pedir nada', () => {
      crear({ equipoId: 'abc' });
      expect(navegar).toHaveBeenCalledWith(REF, { replaceUrl: true });
      refrescar();
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
      refrescar();
      expect(el.textContent).toContain(GL['erro.EQUIPO_NO_ENCONTRADO']);
    });

    it('RESULTADOS_CERRADOS lleva a la clasificación con replaceUrl y avisa al contenedor (D29)', () => {
      crear({ equipoId: '100' });
      const f = fallo(['RESULTADOS_CERRADOS']);
      httpMock.expectOne(`${BASE}/equipos/100`).flush(f.cuerpo, f.opciones);
      expect(navegar).toHaveBeenCalledWith(REF, { replaceUrl: true });
      expect(cerrados).toBe(1);
      refrescar();
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
    });
  });

  describe('clasificación: errores y estado', () => {
    it('RESULTADOS_CERRADOS en la clasificación avisa al contenedor', () => {
      crear();
      const f = fallo(['RESULTADOS_CERRADOS']);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(f.cuerpo, f.opciones);
      expect(cerrados).toBe(1);
    });

    it('COMPETICION_NO_ENCONTRADA avisa al contenedor', () => {
      crear();
      const f = fallo(['COMPETICION_NO_ENCONTRADA'], 404);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(f.cuerpo, f.opciones);
      expect(noEncontradas).toBe(1);
    });

    it('una lectura con estadoCompeticion FINALIZADA y la competición en EN_CURSO avisa (D28)', () => {
      abrir({}, clasificacionPrueba({ estadoCompeticion: 'FINALIZADA' }));
      expect(finalizadas).toBe(1);
    });

    it('otro error se muestra y no hay navegación', () => {
      crear();
      const f = fallo(['PETICION_INVALIDA'], 400);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(f.cuerpo, f.opciones);
      refrescar();
      expect(el.textContent).toContain(GL['erro.PETICION_INVALIDA']);
      expect(navegar).not.toHaveBeenCalled();
    });
  });

  describe('edición de una vía (pantalla del monitor)', () => {
    it('abrir la dirección de una vía pide GET .../pruebas/24/equipos/100 y muestra "Non intentada"', () => {
      crear({ equipoId: '100', pruebaId: '24' });
      httpMock.expectOne(`${BASE}/pruebas/24/equipos/100`).flush(registroViaPrueba());
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(el.querySelector('h2')!.textContent).toContain('V4');
      expect(boton(persona(1000), GL['via.non_intentada'])).toBeTruthy();
      expect(el.querySelector('app-ficha-equipo')).toBeNull();
    });

    it('con la competición FINALIZADA, la edición lleva a la clasificación con replaceUrl, sin aviso ni petición (D37)', () => {
      crear({ equipoId: '100', pruebaId: '24', estado: 'FINALIZADA' });
      expect(navegar).toHaveBeenCalledWith(REF, { replaceUrl: true });
      refrescar();
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba({ estadoCompeticion: 'FINALIZADA' }));
      refrescar();
      expect(el.querySelector('app-registro-via')).toBeNull();
      expect(el.querySelector('mensajes-error, app-mensajes-error [role="alert"]')).toBeNull();
    });

    it('PRUEBA_NO_ENCONTRADA muestra el aviso y lleva a la clasificación con replaceUrl', () => {
      crear({ equipoId: '100', pruebaId: '17' });
      const f = fallo(['PRUEBA_NO_ENCONTRADA'], 404);
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      httpMock.expectOne(`${BASE}/pruebas/17/equipos/100`).flush(f.cuerpo, f.opciones);
      refrescar();
      expect(navegar).toHaveBeenCalledWith(REF, { replaceUrl: true });
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
      refrescar();
      expect(el.textContent).toContain(GL['erro.PRUEBA_NO_ENCONTRADA']);
    });

    it('confirmar envía PUT solo con los cambiados y vuelve a la ficha, leída de nuevo', () => {
      abrirFicha();
      abrirPrueba(24);
      boton(persona(1001), 'Zona 3')!.click();
      boton(persona(1000), GL['via.non_intentada'])!.click();
      fixture.detectChanges();
      boton(el, GL['via.confirmar'])!.click();

      const req = httpMock.expectOne(`${BASE}/pruebas/24`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ resultados: [{ participanteId: 1001, etiqueta: 'VIA_ZONA_3' }] });
      req.flush(null, { status: 204, statusText: 'No Content' });
      expect(navegar).toHaveBeenLastCalledWith([...REF, 'equipos', '100'], {});
      refrescar();
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(el.querySelector('app-ficha-equipo')).toBeTruthy();
      expect(el.querySelector('app-registro-via')).toBeNull();
    });

    it('"Borrar resultado" con confirmación envía DELETE y recarga la vía', () => {
      abrirFicha();
      abrirPrueba(
        24,
        registroViaPrueba({
          integrantes: [
            { participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 },
            { participanteId: 1000, nombre: 'Lucía', etiqueta: null, puntos: null },
          ],
        }),
      );
      boton(persona(1001), GL['resultado.borrar'])!.click();
      refrescar();
      httpMock.expectNone(`${BASE}/pruebas/24/participantes/1001`);
      boton(dialogo(), GL['comun.confirmar'])!.click();
      const req = httpMock.expectOne(`${BASE}/pruebas/24/participantes/1001`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
      httpMock.expectOne(`${BASE}/pruebas/24/equipos/100`).flush(registroViaPrueba());
      refrescar();
      expect(boton(persona(1001), GL['resultado.borrar'])).toBeUndefined();
    });
  });

  describe('edición de un bloque (botones de nivel)', () => {
    it('muestra los botones de nivel de cada integrante con el nivel marcado y sin "Non intentada"', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      expect(el.querySelector('app-registro-via')).toBeNull();
      const textos = Array.from(persona(1001).querySelectorAll('app-botones-nivel button')).map((b) =>
        b.textContent?.trim(),
      );
      expect(textos).toEqual(['1.º', '2.º', '3.º+']);
      expect(persona(1001).querySelector('[aria-pressed="true"]')!.textContent!.trim()).toBe('1.º');
      expect(boton(el, GL['via.non_intentada'])).toBeUndefined();
      expect(boton(persona(1001), GL['resultado.borrar'])).toBeTruthy();
      expect(boton(persona(1000), GL['resultado.borrar'])).toBeUndefined();
    });

    it('el título lleva el nombre del equipo si la ficha ya estaba leída', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      expect(el.querySelector('h2.titulo-edicion')!.textContent!.replace(/\s+/g, ' ').trim()).toBe('Rocainómanas · B2');
    });

    it('al recargar directamente en la edición, la ficha no está cargada: se lee también para sacar el nombre', () => {
      crear({ equipoId: '100', pruebaId: '12' });
      httpMock.expectOne(`${BASE}/pruebas/12/equipos/100`).flush(registroBloquePrueba());
      refrescar();
      // hasta que llega la ficha, el título solo lleva la prueba
      expect(el.querySelector('h2.titulo-edicion')!.textContent!.replace(/\s+/g, ' ').trim()).toBe('B2');
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(el.querySelector('h2.titulo-edicion')!.textContent!.replace(/\s+/g, ' ').trim()).toBe('Rocainómanas · B2');
    });

    it('si la ficha ya estaba cargada, la edición no la vuelve a pedir', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      httpMock.expectNone(`${BASE}/equipos/100`);
    });

    it('muestra la ayuda de los bloques y el título como h2 (no h3)', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      expect(el.querySelector('app-edicion-bloque .axuda')!.textContent).toContain(GL['resultados.bloque_axuda']);
      expect(el.querySelector('h3')).toBeNull();
    });

    it('tocar un nivel lo registra con PUT al momento y recarga el bloque', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(persona(1000), '2.º')!.click();
      const req = httpMock.expectOne(`${BASE}/pruebas/12`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ resultados: [{ participanteId: 1000, etiqueta: 'BLOQUE_INTENTO_2' }] });
      req.flush(null, { status: 204, statusText: 'No Content' });
      httpMock.expectOne(`${BASE}/pruebas/12/equipos/100`).flush(
        registroBloquePrueba({
          integrantes: [
            { participanteId: 1001, nombre: 'Marta', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 },
            { participanteId: 1000, nombre: 'Lucía', etiqueta: 'BLOQUE_INTENTO_2', puntos: 8 },
          ],
        }),
      );
      refrescar();
      expect(persona(1000).querySelector('[aria-pressed="true"]')!.textContent!.trim()).toBe('2.º');
    });

    it('tocar el nivel ya marcado no borra: envía PUT (idempotente) y nunca DELETE', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(persona(1001), '1.º')!.click();
      const req = httpMock.expectOne(`${BASE}/pruebas/12`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ resultados: [{ participanteId: 1001, etiqueta: 'BLOQUE_INTENTO_1' }] });
      req.flush(null, { status: 204, statusText: 'No Content' });
      httpMock.expectOne(`${BASE}/pruebas/12/equipos/100`).flush(registroBloquePrueba());
      refrescar();
      expect(persona(1001).querySelector('[aria-pressed="true"]')!.textContent!.trim()).toBe('1.º');
    });

    it('"Borrar resultado" pide confirmación: cancelar no envía y confirmar envía DELETE', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(persona(1001), GL['resultado.borrar'])!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain('Marta');
      expect(dialogo().textContent).toContain('B2');

      boton(dialogo(), GL['comun.cancelar'])!.click();
      refrescar();
      httpMock.expectNone(`${BASE}/pruebas/12/participantes/1001`);

      boton(persona(1001), GL['resultado.borrar'])!.click();
      refrescar();
      boton(dialogo(), GL['comun.confirmar'])!.click();
      const req = httpMock.expectOne(`${BASE}/pruebas/12/participantes/1001`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
      httpMock.expectOne(`${BASE}/pruebas/12/equipos/100`).flush(
        registroBloquePrueba({
          integrantes: [
            { participanteId: 1001, nombre: 'Marta', etiqueta: null, puntos: null },
            { participanteId: 1000, nombre: 'Lucía', etiqueta: null, puntos: null },
          ],
        }),
      );
      refrescar();
      expect(persona(1001).querySelector('[aria-pressed="true"]')).toBeNull();
    });

    it('"← Volver á ficha" navega a la dirección de la ficha y esta se lee de nuevo', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(el, GL['resultados.volver_ficha'])!.click();
      expect(navegar).toHaveBeenLastCalledWith([...REF, 'equipos', '100'], {});
      refrescar();
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(el.querySelector('app-ficha-equipo')).toBeTruthy();
      expect(el.querySelector('app-edicion-bloque')).toBeNull();
    });
  });

  describe('reacciones a los errores de la edición (RF14)', () => {
    it('RESULTADOS_CERRADOS al registrar lleva a la clasificación con replaceUrl y avisa al contenedor', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(persona(1000), '2.º')!.click();
      const f = fallo(['RESULTADOS_CERRADOS']);
      httpMock.expectOne(`${BASE}/pruebas/12`).flush(f.cuerpo, f.opciones);
      expect(navegar).toHaveBeenLastCalledWith(REF, { replaceUrl: true });
      expect(cerrados).toBe(1);
      refrescar();
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
    });

    it('PARTICIPANTE_NO_ENCONTRADO muestra el error y vuelve a la ficha recargada', () => {
      abrirFicha();
      abrirPrueba(24);
      boton(persona(1001), 'Zona 2')!.click();
      boton(persona(1000), 'Zona 1')!.click();
      fixture.detectChanges();
      boton(el, GL['via.confirmar'])!.click();
      const f = fallo(['PARTICIPANTE_NO_ENCONTRADO'], 404);
      httpMock.expectOne(`${BASE}/pruebas/24`).flush(f.cuerpo, f.opciones);
      refrescar();
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(el.textContent).toContain(GL['erro.PARTICIPANTE_NO_ENCONTRADO']);
      expect(el.querySelector('app-ficha-equipo')).toBeTruthy();
      expect(el.querySelector('app-registro-via')).toBeNull();
    });

    it('RESULTADO_NO_ENCONTRADO al borrar muestra el error y vuelve a la ficha recargada', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(persona(1001), GL['resultado.borrar'])!.click();
      refrescar();
      boton(dialogo(), GL['comun.confirmar'])!.click();
      const f = fallo(['RESULTADO_NO_ENCONTRADO'], 404);
      httpMock.expectOne(`${BASE}/pruebas/12/participantes/1001`).flush(f.cuerpo, f.opciones);
      refrescar();
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(el.textContent).toContain(GL['erro.RESULTADO_NO_ENCONTRADO']);
      expect(el.querySelector('app-ficha-equipo')).toBeTruthy();
    });

    it('un error de otro tipo se muestra y deja la pantalla como estaba', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      boton(persona(1000), '2.º')!.click();
      const f = fallo(['NIVEL_NO_VALIDO'], 400);
      httpMock.expectOne(`${BASE}/pruebas/12`).flush(f.cuerpo, f.opciones);
      refrescar();
      expect(el.textContent).toContain(GL['erro.NIVEL_NO_VALIDO']);
      expect(el.querySelector('app-edicion-bloque')).toBeTruthy();
    });
  });

  describe('directo (RF16 a RF19, T-12)', () => {
    /** Sube `releer` como lo haría el servicio y deja que corra el efecto. */
    const releer = () => {
      directo.releer.update((n) => n + 1);
      refrescar();
    };

    it('en la clasificación EN_CURSO inicia el directo con el id de la competición', () => {
      abrir();
      expect(directo.iniciar).toHaveBeenCalledWith(1);
    });

    it('en la ficha EN_CURSO también lo inicia', () => {
      abrirFicha();
      expect(directo.iniciar).toHaveBeenCalledWith(1);
    });

    it('en la edición se detiene y no se vuelve a iniciar (RF18)', () => {
      abrirFicha();
      directo.detener.mockClear();
      directo.iniciar.mockClear();
      abrirPrueba(12, registroBloquePrueba());
      expect(directo.detener).toHaveBeenCalled();
      expect(directo.iniciar).not.toHaveBeenCalled();
    });

    it('al abrir directamente la edición no se inicia', () => {
      crear({ equipoId: '100', pruebaId: '12' });
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      httpMock.expectOne(`${BASE}/pruebas/12/equipos/100`).flush(registroBloquePrueba());
      refrescar();
      expect(directo.iniciar).not.toHaveBeenCalled();
    });

    it('en FINALIZADA no se inicia', () => {
      abrir({ estado: 'FINALIZADA' });
      expect(directo.iniciar).not.toHaveBeenCalled();
    });

    it('al destruirse el componente se detiene', () => {
      abrir();
      directo.detener.mockClear();
      fixture.destroy();
      expect(directo.detener).toHaveBeenCalled();
    });

    it('releer en la clasificación vuelve a pedir .../clasificacion sin vaciar la vista y conserva categoría y búsqueda', () => {
      abrir();
      (el.querySelectorAll('[role="group"] button')[1] as HTMLButtonElement).click();
      refrescar();
      const campo = el.querySelector('input[type="search"]') as HTMLInputElement;
      campo.value = 'gat';
      campo.dispatchEvent(new Event('input'));
      refrescar();

      releer();
      expect(el.querySelector('app-clasificacion')).not.toBeNull(); // sigue en pantalla mientras llega
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba());
      refrescar();
      expect(el.querySelector('h2')!.textContent).toContain('Feminina');
      expect((el.querySelector('input[type="search"]') as HTMLInputElement).value).toBe('gat');
      expect(directo.lecturaOk).toHaveBeenCalled();
    });

    it('conserva el foco en "Ver ficha" del mismo equipo aunque cambie de fila', async () => {
      abrir();
      const enlace = () => fila(101)!.querySelector('a.ver-ficha') as HTMLElement;
      enlace().focus();
      expect(document.activeElement).toBe(enlace());

      releer();
      const nueva = clasificacionPrueba();
      nueva.categorias[0].equipos.reverse();
      httpMock.expectOne(`${BASE}/clasificacion`).flush(nueva);
      refrescar();
      await fixture.whenStable();
      expect(document.activeElement).toBe(enlace());
    });

    it('si el equipo con foco desaparece, el foco pasa al contenedor de la tabla', async () => {
      abrir();
      (fila(101)!.querySelector('a.ver-ficha') as HTMLElement).focus();

      releer();
      const nueva = clasificacionPrueba();
      nueva.categorias[0].equipos = nueva.categorias[0].equipos.filter((f) => f.equipoId !== 101);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(nueva);
      refrescar();
      await fixture.whenStable();
      expect(document.activeElement).toBe(el.querySelector('.tabla'));
    });

    it('releer en la ficha vuelve a pedir la ficha sin vaciarla', () => {
      abrirFicha();
      releer();
      expect(el.querySelector('app-ficha-equipo')).not.toBeNull();
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba());
      refrescar();
      expect(directo.lecturaOk).toHaveBeenCalled();
    });

    it('releer con el servidor sin responder avisa con lecturaFallida(true), deja la vista y no muestra error', () => {
      abrir();
      releer();
      httpMock.expectOne(`${BASE}/clasificacion`).error(new ProgressEvent('error'), { status: 0 });
      refrescar();
      expect(directo.lecturaFallida).toHaveBeenCalledWith(true);
      expect(el.querySelector('app-clasificacion')).not.toBeNull();
      expect(el.querySelector('app-mensajes-error')!.textContent!.trim()).toBe('');
    });

    it('releer con COMPETICION_NO_ENCONTRADA avisa al contenedor', () => {
      abrir();
      releer();
      const f = fallo(['COMPETICION_NO_ENCONTRADA'], 404);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(f.cuerpo, f.opciones);
      refrescar();
      expect(noEncontradas).toBe(1);
    });

    it('releer en la edición no hace ninguna lectura', () => {
      abrirFicha();
      abrirPrueba(12, registroBloquePrueba());
      releer();
      httpMock.expectNone(`${BASE}/clasificacion`);
      httpMock.expectNone(`${BASE}/equipos/100`);
      httpMock.expectNone(`${BASE}/pruebas/12/equipos/100`);
    });

    it('finalizada del directo emite competicionFinalizada', () => {
      abrir();
      directo.finalizada.set(true);
      refrescar();
      expect(finalizadas).toBe(1);
    });

    it('noEncontrada del directo emite competicionNoEncontrada', () => {
      abrir();
      directo.noEncontrada.set(true);
      refrescar();
      expect(noEncontradas).toBe(1);
    });

    it('la línea "Sen conexión…" con role="status" aparece y desaparece', () => {
      abrir();
      expect(el.querySelector('.sen-conexion')).toBeNull();
      directo.sinConexion.set(true);
      refrescar();
      const linea = el.querySelector('.sen-conexion')!;
      expect(linea.getAttribute('role')).toBe('status');
      expect(linea.textContent!.trim()).toBe(GL['directo.sen_conexion']);
      directo.sinConexion.set(false);
      refrescar();
      expect(el.querySelector('.sen-conexion')).toBeNull();
    });

    it('la tabla no tiene aria-live', () => {
      abrir();
      expect(el.querySelector('[aria-live]')).toBeNull();
    });
  });
  describe('sin interruptor ni publicación; aviso con "Ir a «Público»" (spec 011, RF35, D72, D78)', () => {
    const aviso = () => el.querySelector('.aviso-publicacion');
    const enlace = () => aviso()?.querySelector<HTMLAnchorElement>('a');

    function abrirEn(estado: EstadoCompeticion, oculta: boolean) {
      crear({ estado });
      fixture.componentRef.setInput('clasificacionOculta', oculta);
      httpMock.expectOne(`${BASE}/clasificacion`).flush(clasificacionPrueba({ estadoCompeticion: estado }));
      refrescar();
    }

    it('no hay interruptor, publicación ni tarjeta de la ligazón en ningún estado', () => {
      for (const estado of ['EN_CURSO', 'FINALIZADA'] as const) {
        for (const oculta of [false, true]) {
          abrirEn(estado, oculta);
          expect(el.querySelector('app-interruptor-clasificacion'), estado).toBeNull();
          expect(el.querySelector('button[role="switch"]'), estado).toBeNull();
          expect(el.querySelector('app-publicacion-clasificacion'), estado).toBeNull();
          expect(el.querySelector('app-ligazon-publica'), estado).toBeNull();
          expect(boton(el, GL['publicacion.boton']), estado).toBeUndefined();
          fixture.destroy();
        }
      }
    });

    it('FINALIZADA oculta: aviso fijo con "Ir a «Público»", sin botón, encima de la clasificación', () => {
      abrirEn('FINALIZADA', true);
      expect(aviso()!.textContent).toContain(GL['publicacion.pendente']);
      expect(aviso()!.querySelector('button')).toBeNull();
      expect(enlace()!.textContent!.trim()).toBe(GL['publicacion.ir_publico']);
      expect(enlace()!.getAttribute('href')).toBe('/competiciones/1/publico');
      expect(aviso()!.compareDocumentPosition(el.querySelector('app-clasificacion')!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('FINALIZADA oculta: también en la ficha del equipo, encima de ella', () => {
      crear({ estado: 'FINALIZADA', equipoId: '100' });
      fixture.componentRef.setInput('clasificacionOculta', true);
      httpMock.expectOne(`${BASE}/equipos/100`).flush(fichaEquipoPrueba({ estadoCompeticion: 'FINALIZADA' }));
      refrescar();
      expect(aviso()).toBeTruthy();
      expect(enlace()!.getAttribute('href')).toBe('/competiciones/1/publico');
      expect(aviso()!.compareDocumentPosition(el.querySelector('app-ficha-equipo')!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('FINALIZADA publicada: sin aviso', () => {
      abrirEn('FINALIZADA', false);
      expect(aviso()).toBeNull();
      expect(el.textContent).not.toContain(GL['publicacion.pendente']);
    });

    it('EN_CURSO, aunque esté oculta: sin aviso (el interruptor está en «Público»)', () => {
      abrirEn('EN_CURSO', true);
      expect(aviso()).toBeNull();
    });

    it('al publicar en «Público» el contenedor cambia el input y el aviso desaparece', () => {
      abrirEn('FINALIZADA', true);
      expect(aviso()).toBeTruthy();
      fixture.componentRef.setInput('clasificacionOculta', false);
      refrescar();
      expect(aviso()).toBeNull();
    });
  });
});
