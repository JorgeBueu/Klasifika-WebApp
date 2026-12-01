import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstadoCompeticion } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { monitoresPrueba, viasMonitorPrueba } from '../../../testing/datos-prueba';
import { px } from '../../../testing/estilos';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { MonitoresComponent } from './monitores.component';

describe('MonitoresComponent (RF8)', () => {
  let fixture: ComponentFixture<MonitoresComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let noEncontrada: number;

  const URL_VIAS = '/api/competiciones/1/vias';

  function refrescar() {
    fixture.detectChanges();
    fixture.detectChanges();
  }

  function cargar(estado: EstadoCompeticion = 'EN_CURSO') {
    fixture = TestBed.createComponent(MonitoresComponent);
    fixture.componentRef.setInput('competicionId', 1);
    fixture.componentRef.setInput('estado', estado);
    noEncontrada = 0;
    fixture.componentInstance.competicionNoEncontrada.subscribe(() => noEncontrada++);
    fixture.detectChanges();
    atender();
    el = fixture.nativeElement;
  }

  /** Atiende las dos lecturas del apartado: la lista de monitores y las vías. */
  function atender(vias = viasMonitorPrueba(), monitores = monitoresPrueba()) {
    httpMock.expectOne('/api/monitores').flush(monitores);
    httpMock.expectOne(URL_VIAS).flush(vias);
    refrescar();
  }

  const boton = (texto: string, ambito: ParentNode = el) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto);
  const texto = () => el.textContent!.replace(/\s+/g, ' ');
  const escribir = (id: string, valor: string) => {
    const c = el.querySelector<HTMLInputElement>('#' + id)!;
    c.value = valor;
    c.dispatchEvent(new Event('input'));
  };
  const rellenarAlta = (usuario: string, nombre: string, contrasena: string) => {
    escribir('monitor-usuario', usuario);
    escribir('monitor-nome', nombre);
    escribir('monitor-contrasinal', contrasena);
  };
  const enviarAlta = () => {
    el.querySelector<HTMLFormElement>('form.alta')!.dispatchEvent(new Event('submit'));
    refrescar();
  };
  const fallo = (cuerpo: object, status: number) => ({ cuerpo, opciones: { status, statusText: 'Error' } });
  const selectores = () => Array.from(el.querySelectorAll<HTMLSelectElement>('table select'));
  const dialogo = () => el.querySelector('app-dialogo-confirmacion dialog')!;
  const filaMonitor = (nombre: string) =>
    Array.from(el.querySelectorAll<HTMLElement>('li.monitor')).find((li) => li.textContent!.includes(nombre))!;

  function elegir(select: HTMLSelectElement, valor: string) {
    select.value = valor;
    select.dispatchEvent(new Event('change'));
  }

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  describe('lista y vias', () => {
    it('muestra el titulo, los monitores y una fila por via con su monitor o "Sen monitor"', () => {
      cargar();
      expect(el.querySelector('h2')!.textContent).toContain(GL['monitores.titulo']);
      expect(texto()).toContain('Uxía Pena');
      expect(texto()).toContain('Breixo Lago');
      expect(selectores().length).toBe(2);
      // V1 -> Uxía (id 5); V2 -> "Sen monitor" (valor vacío)
      expect(selectores().map((s) => s.value)).toEqual(['5', '']);
      expect(selectores()[1].selectedOptions[0].textContent!.trim()).toBe(GL['monitores.sen_monitor']);
      expect(texto()).toContain('Vía 1');
      expect(texto()).toContain('Vía 2');
    });

    it('tiene dos bloques en columnas, "Monitores" (alta y lista) y "Asignacion de vias" (tabla), sin bloques de prueba (RF14)', () => {
      cargar();
      const columnas = el.querySelector('.columnas')!;
      expect(getComputedStyle(columnas).display).toBe('grid');
      const bloques = Array.from(columnas.querySelectorAll(':scope > section'));
      expect(bloques.length).toBe(2);
      expect(bloques[0].querySelector('h2')!.textContent!.trim()).toBe(GL['monitores.titulo']);
      expect(bloques[1].querySelector('h2')!.textContent!.trim()).toBe(GL['monitores.asignacion']);
      expect(GL['monitores.asignacion']).toBe('Asignación de vías');
      // izquierda: alta y lista; derecha: la tabla de vias
      expect(bloques[0].querySelector('form.alta')).not.toBeNull();
      expect(bloques[0].querySelectorAll('li.monitor').length).toBe(2);
      expect(bloques[0].querySelector('table')).toBeNull();
      expect(bloques[1].querySelectorAll('table select').length).toBe(2);
      // solo vias: no hay ninguna fila de bloque
      expect(bloques[1].querySelectorAll('tr').length).toBe(2);
      expect(texto()).not.toContain('Bloque');
    });

    it('la seccion no lleva margen superior propio (RF14)', () => {
      cargar();
      const m = px(el.querySelector('.columnas')!, 'margin-top');
      expect(Number.isNaN(m) || m === 0).toBe(true);
    });

    it('con 0 monitores y 0 vias muestra los avisos', () => {
      fixture = TestBed.createComponent(MonitoresComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', 'BORRADOR');
      fixture.detectChanges();
      atender([], []);
      el = fixture.nativeElement;
      expect(texto()).toContain(GL['monitores.baleiro']);
      expect(texto()).toContain(GL['monitores.sen_vias_competicion']);
      // el aviso de 0 vias esta en la columna de la asignacion
      const derecha = el.querySelectorAll('.columnas > section')[1];
      expect(derecha.textContent).toContain(GL['monitores.sen_vias_competicion']);
      expect(derecha.querySelector('table')).toBeNull();
    });

    it('si la competicion ya no existe, avisa al contenedor', () => {
      fixture = TestBed.createComponent(MonitoresComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', 'EN_CURSO');
      noEncontrada = 0;
      fixture.componentInstance.competicionNoEncontrada.subscribe(() => noEncontrada++);
      fixture.detectChanges();
      httpMock.expectOne('/api/monitores').flush(monitoresPrueba());
      const f = fallo({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, 404);
      httpMock.expectOne(URL_VIAS).flush(f.cuerpo, f.opciones);
      expect(noEncontrada).toBe(1);
    });
  });

  describe('alta (RF2)', () => {
    beforeEach(() => cargar());

    it('envia los tres campos, vacia el formulario y vuelve a leer la lista', () => {
      rellenarAlta('xoel', 'Xoel Baña', 'clave-segura-1');
      enviarAlta();
      const req = httpMock.expectOne('/api/monitores');
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual({
        nombreUsuario: 'xoel',
        nombreCompleto: 'Xoel Baña',
        contrasena: 'clave-segura-1',
      });
      req.flush({ id: 7, nombreUsuario: 'xoel', nombreCompleto: 'Xoel Baña' }, { status: 201, statusText: 'Created' });
      const lectura = httpMock.expectOne('/api/monitores');
      expect(lectura.request.method).toBe('GET');
      lectura.flush([...monitoresPrueba(), { id: 7, nombreUsuario: 'xoel', nombreCompleto: 'Xoel Baña' }]);
      refrescar();
      expect(texto()).toContain('Xoel Baña');
      expect(el.querySelector<HTMLInputElement>('#monitor-usuario')!.value).toBe('');
      expect(el.querySelector<HTMLInputElement>('#monitor-contrasinal')!.value).toBe('');
    });

    it('los tres errores de datos salen junto a su campo y se conserva lo escrito', () => {
      rellenarAlta('', '', 'corta');
      enviarAlta();
      const f = fallo(
        {
          codigos: ['USUARIO_VACIO', 'NOMBRE_MONITOR_VACIO', 'CONTRASENA_DEMASIADO_CORTA'],
          campos: {
            nombreUsuario: 'USUARIO_VACIO',
            nombreCompleto: 'NOMBRE_MONITOR_VACIO',
            contrasena: 'CONTRASENA_DEMASIADO_CORTA',
          },
        },
        400,
      );
      httpMock.expectOne('/api/monitores').flush(f.cuerpo, f.opciones);
      refrescar();
      const etiquetas = Array.from(el.querySelectorAll('form.alta label'));
      expect(etiquetas[0].textContent).toContain(GL['erro.USUARIO_VACIO']);
      expect(etiquetas[1].textContent).toContain(GL['erro.NOMBRE_MONITOR_VACIO']);
      expect(etiquetas[2].textContent).toContain(GL['erro.CONTRASENA_DEMASIADO_CORTA']);
      // no se repiten abajo como errores generales
      expect(el.querySelectorAll('form.alta app-mensajes-error li').length).toBe(0);
      expect(el.querySelector<HTMLInputElement>('#monitor-contrasinal')!.value).toBe('corta');
    });

    it('USUARIO_DUPLICADO (409, sin campos) sale junto al campo Usuario', () => {
      rellenarAlta('Uxia', 'Outra Uxía', 'clave-segura-1');
      enviarAlta();
      const f = fallo({ codigos: ['USUARIO_DUPLICADO'] }, 409);
      httpMock.expectOne('/api/monitores').flush(f.cuerpo, f.opciones);
      refrescar();
      const etiquetas = Array.from(el.querySelectorAll('form.alta label'));
      expect(etiquetas[0].textContent).toContain(GL['erro.USUARIO_DUPLICADO']);
      expect(etiquetas[1].textContent).not.toContain(GL['erro.USUARIO_DUPLICADO']);
      expect(el.querySelector<HTMLInputElement>('#monitor-usuario')!.value).toBe('Uxia');
    });

    it('un error general (sin conexion) se muestra bajo el formulario', () => {
      rellenarAlta('xoel', 'Xoel Baña', 'clave-segura-1');
      enviarAlta();
      httpMock.expectOne('/api/monitores').error(new ProgressEvent('error'));
      refrescar();
      expect(el.querySelector('form.alta app-mensajes-error')!.textContent).toContain(GL['erro.SEN_CONEXION']);
    });
  });

  describe('cambiar contrasinal (RF3)', () => {
    beforeEach(() => cargar());

    const abrir = (nombre: string) => {
      boton(GL['monitores.cambiar_contrasinal'], filaMonitor(nombre))!.click();
      refrescar();
    };
    const escribirContrasena = (valor: string) => {
      const campo = el.querySelector<HTMLInputElement>('form.contrasena input')!;
      campo.value = valor;
      campo.dispatchEvent(new Event('input'));
    };
    const enviar = () => {
      el.querySelector<HTMLFormElement>('form.contrasena')!.dispatchEvent(new Event('submit'));
      refrescar();
    };

    it('abre un campo, envia PUT con la contrasena y confirma', () => {
      abrir('Uxía');
      escribirContrasena('outra-clave-9');
      enviar();
      const req = httpMock.expectOne('/api/monitores/5/contrasena');
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ contrasena: 'outra-clave-9' });
      req.flush(null, { status: 204, statusText: 'No Content' });
      refrescar();
      expect(el.querySelector('form.contrasena')).toBeNull();
      expect(texto()).toContain(GL['monitores.contrasinal_gardado']);
    });

    it('un error de contrasena se ve en el propio formulario, que sigue abierto', () => {
      abrir('Breixo');
      escribirContrasena('corta');
      enviar();
      const f = fallo({ codigos: ['CONTRASENA_DEMASIADO_CORTA'] }, 400);
      httpMock.expectOne('/api/monitores/6/contrasena').flush(f.cuerpo, f.opciones);
      refrescar();
      expect(el.querySelector('form.contrasena')!.textContent).toContain(GL['erro.CONTRASENA_DEMASIADO_CORTA']);
    });

    it('"Cancelar" cierra el formulario sin enviar nada', () => {
      abrir('Uxía');
      boton(GL['comun.cancelar'], el.querySelector('form.contrasena')!)!.click();
      refrescar();
      expect(el.querySelector('form.contrasena')).toBeNull();
    });

    it('si el monitor ya no existe, cierra el formulario, avisa y vuelve a leer', () => {
      abrir('Uxía');
      escribirContrasena('outra-clave-9');
      enviar();
      const f = fallo({ codigos: ['MONITOR_NO_ENCONTRADO'] }, 404);
      httpMock.expectOne('/api/monitores/5/contrasena').flush(f.cuerpo, f.opciones);
      atender(
        viasMonitorPrueba().map((v) => ({ ...v, monitorId: null, monitorNombre: null })),
        [monitoresPrueba()[1]],
      );
      expect(el.querySelector('form.contrasena')).toBeNull();
      expect(texto()).toContain(GL['erro.MONITOR_NO_ENCONTRADO']);
      expect(texto()).not.toContain('Uxía Pena');
    });
  });

  describe('eliminar (RF4)', () => {
    beforeEach(() => cargar());

    it('pide confirmacion con el nombre y el aviso de las vias, y no envia nada hasta confirmar', () => {
      boton(GL['monitores.eliminar'], filaMonitor('Uxía'))!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(dialogo().textContent).toContain('Uxía Pena');
      expect(dialogo().textContent).toContain('vías quedarán sen monitor');
      boton(GL['comun.cancelar'], dialogo())!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
    });

    it('al confirmar envia DELETE y vuelve a leer monitores y vias (quedan sin monitor)', () => {
      boton(GL['monitores.eliminar'], filaMonitor('Uxía'))!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      const req = httpMock.expectOne('/api/monitores/5');
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
      atender(
        [
          { pruebaId: 21, numero: 1, monitorId: null, monitorNombre: null },
          { pruebaId: 22, numero: 2, monitorId: null, monitorNombre: null },
        ],
        [monitoresPrueba()[1]],
      );
      expect(texto()).not.toContain('Uxía Pena');
      expect(selectores().map((s) => s.value)).toEqual(['', '']);
    });

    it('MONITOR_CON_RESULTADOS: muestra el error y no cambia nada', () => {
      boton(GL['monitores.eliminar'], filaMonitor('Uxía'))!.click();
      refrescar();
      boton(GL['comun.confirmar'], dialogo())!.click();
      const f = fallo({ codigos: ['MONITOR_CON_RESULTADOS'] }, 409);
      httpMock.expectOne('/api/monitores/5').flush(f.cuerpo, f.opciones);
      refrescar();
      expect(texto()).toContain(GL['erro.MONITOR_CON_RESULTADOS']);
      expect(texto()).toContain('Uxía Pena');
    });
  });

  describe('asignar vias (RF5, RF6)', () => {
    it('al cambiar el selector envia PUT .../monitor con el monitor y actualiza las filas', () => {
      cargar('EN_CURSO');
      elegir(selectores()[1], '6');
      const req = httpMock.expectOne(`${URL_VIAS}/22/monitor`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ monitorId: 6 });
      req.flush([
        { pruebaId: 21, numero: 1, monitorId: 5, monitorNombre: 'Uxía Pena' },
        { pruebaId: 22, numero: 2, monitorId: 6, monitorNombre: 'Breixo Lago' },
      ]);
      refrescar();
      expect(selectores().map((s) => s.value)).toEqual(['5', '6']);
    });

    it('"Sen monitor" envia monitorId null', () => {
      cargar('EN_CURSO');
      elegir(selectores()[0], '');
      const req = httpMock.expectOne(`${URL_VIAS}/21/monitor`);
      expect(req.request.body).toEqual({ monitorId: null });
      req.flush(viasMonitorPrueba().map((v) => ({ ...v, monitorId: null, monitorNombre: null })));
    });

    it('en EN_CURSO, BORRADOR e INSCRIPCION_ABIERTA los selectores estan activos', () => {
      for (const estado of ['EN_CURSO', 'BORRADOR', 'INSCRIPCION_ABIERTA'] as const) {
        cargar(estado);
        expect(selectores().every((s) => !s.disabled)).toBe(true);
        fixture.destroy();
      }
    });

    it('en FINALIZADA los selectores estan desactivados, pero el alta, "Cambiar contrasinal" y "Eliminar" siguen', () => {
      cargar('FINALIZADA');
      expect(selectores().every((s) => s.disabled)).toBe(true);
      expect(boton(GL['monitores.engadir'])!.disabled).toBe(false);
      expect(boton(GL['monitores.cambiar_contrasinal'], filaMonitor('Uxía'))!.disabled).toBe(false);
      expect(boton(GL['monitores.eliminar'], filaMonitor('Uxía'))!.disabled).toBe(false);
    });

    it('CONFIGURACION_BLOQUEADA y PRUEBA_NO_ENCONTRADA emiten vistaDesactualizada, el selector vuelve y no se pinta el error (RF6)', () => {
      for (const codigo of ['CONFIGURACION_BLOQUEADA', 'PRUEBA_NO_ENCONTRADA']) {
        cargar('EN_CURSO');
        const emitidos: string[] = [];
        fixture.componentInstance.vistaDesactualizada.subscribe((c) => emitidos.push(c));
        elegir(selectores()[1], '6');
        const f = fallo({ codigos: [codigo] }, 409);
        httpMock.expectOne(`${URL_VIAS}/22/monitor`).flush(f.cuerpo, f.opciones);
        // Con la vista desactualizada vuelve a leer monitores y vias (RF14): aqui ya solo queda la via 1.
        atender(viasMonitorPrueba().slice(0, 1));
        expect(emitidos).toEqual([codigo]);
        expect(selectores().length).toBe(1);
        expect(texto()).not.toContain(GL['erro.' + codigo]);
        fixture.destroy();
      }
    });

    it('otros rechazos de la asignacion se siguen pintando como error y no emiten vistaDesactualizada', () => {
      cargar('EN_CURSO');
      const emitidos: string[] = [];
      fixture.componentInstance.vistaDesactualizada.subscribe((c) => emitidos.push(c));
      elegir(selectores()[1], '6');
      const f = fallo({ codigos: ['MONITOR_CON_RESULTADOS'] }, 409);
      httpMock.expectOne(`${URL_VIAS}/22/monitor`).flush(f.cuerpo, f.opciones);
      refrescar();
      expect(emitidos).toEqual([]);
      expect(selectores()[1].value).toBe('');
      expect(texto()).toContain(GL['erro.MONITOR_CON_RESULTADOS']);
    });

    it('MONITOR_NO_ENCONTRADO: error y se vuelve a leer todo', () => {
      cargar('EN_CURSO');
      elegir(selectores()[1], '6');
      const f = fallo({ codigos: ['MONITOR_NO_ENCONTRADO'] }, 404);
      httpMock.expectOne(`${URL_VIAS}/22/monitor`).flush(f.cuerpo, f.opciones);
      atender(viasMonitorPrueba(), [monitoresPrueba()[0]]);
      expect(texto()).toContain(GL['erro.MONITOR_NO_ENCONTRADO']);
      expect(texto()).not.toContain('Breixo Lago');
    });
  });
});
