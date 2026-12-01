import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { EstadoCompeticion, ListaEquiposDto } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import {
  listaEquiposPrueba,
  listaFiltrosPrueba,
  listaIndividualFiltrosPrueba,
  listaIndividualPrueba,
} from '../../../testing/datos-prueba';
import { parchearDialog } from '../../../testing/polyfill-dialog';
import { ParejasComponent } from './parejas.component';

describe('ParejasComponent', () => {
  let fixture: ComponentFixture<ParejasComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;

  const URL = '/api/competiciones/1/equipos';

  function refrescar() {
    fixture.detectChanges();
    fixture.detectChanges();
  }

  function cargar(estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA') {
    fixture = TestBed.createComponent(ParejasComponent);
    fixture.componentRef.setInput('competicionId', 1);
    fixture.componentRef.setInput('estado', estado);
    fixture.detectChanges();
    httpMock.expectOne(URL).flush(listaEquiposPrueba(estado));
    refrescar();
    el = fixture.nativeElement;
  }

  const boton = (ambito: ParentNode, texto: string) =>
    Array.from(ambito.querySelectorAll('button')).find((b) => b.textContent?.trim() === texto);
  // «Camisetas (n)»: se busca por su texto, porque la clase "camisetas" ya no existe (spec 013).
  const botonCamisetas = () =>
    Array.from(el.querySelectorAll<HTMLButtonElement>('app-resumen-camisetas button')).find((b) =>
      b.textContent!.trim().startsWith('Camisetas'),
    )!;
  const fila = (nombre: string) =>
    Array.from(el.querySelectorAll('tr.equipo')).find((f) => f.textContent?.includes(nombre))!;
  const dialogoConfirmacion = () => el.querySelector('app-dialogo-confirmacion dialog')!;
  const escribir = (input: HTMLInputElement, valor: string) => {
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  };

  beforeEach(() => {
    parchearDialog();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('muestra el total y las columnas, y no repite el nombre ni el estado de la competicion (RF18)', () => {
    cargar();
    const cabecera = el.querySelector('thead th')!.textContent!.trim();
    expect(cabecera).toBe('Equipos (2)');
    expect(el.querySelector('.contador')).toBeNull();
    expect(el.querySelector('h1')).toBeNull();
    expect(el.textContent).not.toContain(GL['estado.INSCRIPCION_ABIERTA']);
    expect(el.textContent).not.toContain('San Granito 2027');
    expect(Array.from(el.querySelectorAll('a')).find((a) => a.textContent!.includes(GL['competicion.volver']))).toBeUndefined();

    const rocas = fila('Rocainómanas').textContent!;
    expect(rocas).toContain('K7M-4XQ');
    expect(rocas.replace(/\s+/g, ' ')).toContain('Lucía · 1 praza libre');
    expect(rocas).toContain('M · —');
    expect(fila('Croquis').textContent).toContain('2 prazas libres');
    expect(el.textContent).not.toContain('pendente');
    expect(fila('Croquis').querySelector('.libre')).toBeTruthy();
  });

  it('despues del borrado (spec 012, RF14, D36): "Integrante 1 · Integrante 2" tal cual y sin tallas', () => {
    fixture = TestBed.createComponent(ParejasComponent);
    fixture.componentRef.setInput('competicionId', 1);
    fixture.componentRef.setInput('estado', 'FINALIZADA');
    fixture.detectChanges();
    const lista = listaEquiposPrueba('FINALIZADA');
    lista.equipos[0].participantes = [
      { id: 1000, nombre: 'Integrante 1', tallaCamiseta: null },
      { id: 1001, nombre: 'Integrante 2', tallaCamiseta: null },
    ];
    httpMock.expectOne(URL).flush(lista);
    refrescar();
    el = fixture.nativeElement;
    const celdas = Array.from(fila('Rocainómanas').querySelectorAll('td')).map((c) => c.textContent!.replace(/\s+/g, ' ').trim());
    expect(celdas.some((c) => c.includes('Integrante 1 · Integrante 2'))).toBe(true);
    expect(celdas.some((c) => c === '— · —')).toBe(true);
  });

  it('COMPETICION_NO_ENCONTRADA al cargar emite competicionNoEncontrada y no pinta el error', () => {
    fixture = TestBed.createComponent(ParejasComponent);
    fixture.componentRef.setInput('competicionId', 1);
    fixture.componentRef.setInput('estado', 'INSCRIPCION_ABIERTA');
    let avisos = 0;
    fixture.componentInstance.competicionNoEncontrada.subscribe(() => avisos++);
    fixture.detectChanges();
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
    refrescar();
    expect(avisos).toBe(1);
    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain(GL['erro.COMPETICION_NO_ENCONTRADA']);
  });

  it('COMPETICION_NO_ENCONTRADA en el alta o en una accion tambien se emite', () => {
    cargar();
    let avisos = 0;
    fixture.componentInstance.competicionNoEncontrada.subscribe(() => avisos++);
    const form = el.querySelector<HTMLFormElement>('app-alta-equipo form')!;
    form.dispatchEvent(new Event('submit'));
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
    refrescar();
    expect(avisos).toBe(1);

    boton(fila('Croquis'), GL['parellas.eliminar'])!.click();
    refrescar();
    boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
    httpMock
      .expectOne(`${URL}/101`)
      .flush({ codigos: ['COMPETICION_NO_ENCONTRADA'] }, { status: 404, statusText: 'Not Found' });
    refrescar();
    expect(avisos).toBe(2);
    expect(el.textContent).not.toContain(GL['erro.COMPETICION_NO_ENCONTRADA']);
  });

  describe('INSCRIPCION_CERRADA es vista desactualizada (RF6)', () => {
    const cerrada = { codigos: ['INSCRIPCION_CERRADA'] };
    const conflicto = { status: 409, statusText: 'Conflict' };
    let emitidos: string[];

    beforeEach(() => {
      cargar('EN_CURSO');
      emitidos = [];
      fixture.componentInstance.vistaDesactualizada.subscribe((c) => emitidos.push(c));
    });

    const sinPintar = () => {
      expect(emitidos).toEqual(['INSCRIPCION_CERRADA']);
      expect(el.textContent).not.toContain(GL['erro.INSCRIPCION_CERRADA']);
    };

    it('al dar de alta emite el aviso y no se pinta como error', () => {
      const form = el.querySelector<HTMLFormElement>('app-alta-equipo form')!;
      form.dispatchEvent(new Event('submit'));
      httpMock.expectOne(URL).flush(cerrada, conflicto);
      refrescar();
      sinPintar();
    });

    it('al editar emite el aviso y no se pinta como error', () => {
      boton(fila('Croquis'), GL['parellas.editar'])!.click();
      refrescar();
      el.querySelector<HTMLFormElement>('form.edicion')!.dispatchEvent(new Event('submit'));
      httpMock.expectOne((r) => r.method === 'PUT' && r.url === `${URL}/101`).flush(cerrada, conflicto);
      refrescar();
      sinPintar();
    });

    it('al eliminar emite el aviso y no se pinta como error', () => {
      boton(fila('Croquis'), GL['parellas.eliminar'])!.click();
      refrescar();
      // En EN_CURSO primero se pide el recuento de resultados
      httpMock.expectOne(`${URL}/101/recuento-resultados`).flush({ total: 0 });
      refrescar();
      boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
      httpMock.expectOne(`${URL}/101`).flush(cerrada, conflicto);
      refrescar();
      sinPintar();
    });
  });

  it('al cambiar estado a FINALIZADA vuelve a cargar y queda en solo lectura', () => {
    cargar('EN_CURSO');
    expect(el.querySelector('app-alta-equipo')).not.toBeNull();
    fixture.componentRef.setInput('estado', 'FINALIZADA');
    refrescar();
    httpMock.expectOne(URL).flush(listaEquiposPrueba('FINALIZADA'));
    refrescar();
    expect(el.querySelector('app-alta-equipo')).toBeNull();
    expect(el.textContent).toContain(GL['parellas.pechada']);
  });

  it('al subir `refresco` vuelve a pedir la lista (categorias nuevas)', () => {
    cargar();
    fixture.componentRef.setInput('refresco', 1);
    refrescar();
    httpMock.expectOne(URL).flush(listaEquiposPrueba());
  });

  it('el alta crea el equipo, recarga la lista y muestra el codigo con Copiar y WhatsApp', () => {
    cargar();
    const form = el.querySelector<HTMLFormElement>('app-alta-equipo form')!;
    escribir(form.querySelector<HTMLInputElement>('input')!, 'Croquis');
    const select = form.querySelector<HTMLSelectElement>('select')!;
    select.value = '10';
    select.dispatchEvent(new Event('change'));
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    const req = httpMock.expectOne(URL);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ nombre: 'Croquis', categoriaId: 10 });
    req.flush(listaEquiposPrueba().equipos[1], { status: 201, statusText: 'Created' });
    fixture.detectChanges();
    httpMock.expectOne(URL).flush(listaEquiposPrueba());
    refrescar();

    const aviso = el.querySelector('.creado')!;
    expect(aviso.textContent).toContain('Creado «Croquis» · H3P-9RT');
    expect(boton(aviso, GL['parellas.copiar'])).toBeTruthy();
    expect(boton(aviso, GL['parellas.whatsapp.boton'])).toBeTruthy();
  });

  it('un error del alta se muestra y conserva lo escrito', () => {
    cargar();
    const form = el.querySelector<HTMLFormElement>('app-alta-equipo form')!;
    const campo = form.querySelector<HTMLInputElement>('input')!;
    escribir(campo, 'rocainómanas');
    form.dispatchEvent(new Event('submit'));
    httpMock
      .expectOne(URL)
      .flush({ codigos: ['EQUIPO_DUPLICADO'] }, { status: 409, statusText: 'Conflict' });
    refrescar();
    expect(el.textContent).toContain(GL['erro.EQUIPO_DUPLICADO']);
    expect(campo.value).toBe('rocainómanas');
  });

  it('Copiar deja en el portapapeles solo el codigo con guion', () => {
    cargar();
    const escribirPortapapeles = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText: escribirPortapapeles },
      configurable: true,
    });
    boton(fila('Rocainómanas'), GL['parellas.copiar'])!.click();
    expect(escribirPortapapeles).toHaveBeenCalledWith('K7M-4XQ');
  });

  it('Enviar por WhatsApp abre wa.me sin destinatario y sin peticion', () => {
    cargar();
    const abrir = vi.spyOn(window, 'open').mockReturnValue(null);
    boton(fila('Rocainómanas'), GL['parellas.whatsapp.boton'])!.click();
    const [url, destino, opciones] = abrir.mock.calls[0];
    expect(String(url).startsWith('https://wa.me/?text=')).toBe(true);
    expect(decodeURIComponent(String(url))).toContain('K7M-4XQ');
    expect(destino).toBe('_blank');
    expect(opciones).toBe('noopener');
  });

  it('Cambiar codigo pide confirmacion: cancelar no envia nada, confirmar hace POST y muestra el codigo nuevo', () => {
    cargar();
    boton(fila('Rocainómanas'), GL['parellas.cambiar_codigo'])!.click();
    refrescar();
    expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
    httpMock.expectNone(`${URL}/100/codigo`);

    boton(dialogoConfirmacion(), GL['comun.cancelar'])!.click();
    refrescar();
    expect(dialogoConfirmacion().hasAttribute('open')).toBe(false);
    httpMock.expectNone(`${URL}/100/codigo`);
    expect(fila('Rocainómanas').textContent).toContain('K7M-4XQ');

    boton(fila('Rocainómanas'), GL['parellas.cambiar_codigo'])!.click();
    refrescar();
    boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
    const req = httpMock.expectOne(`${URL}/100/codigo`);
    expect(req.request.method).toBe('POST');
    req.flush({ ...listaEquiposPrueba().equipos[0], codigo: 'N2B8WC' });
    refrescar();
    expect(fila('Rocainómanas').textContent).toContain('N2B-8WC');
  });

  it('Restablecer PIN pide confirmacion y muestra el PIN temporal una sola vez', () => {
    cargar();
    const persona = fila('Rocainómanas').nextElementSibling as HTMLElement;
    boton(persona, GL['parellas.restablecer_pin'])!.click();
    refrescar();
    expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
    httpMock.expectNone(`${URL}/100/participantes/1000/restablecer-pin`);

    boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
    const req = httpMock.expectOne(`${URL}/100/participantes/1000/restablecer-pin`);
    expect(req.request.method).toBe('POST');
    req.flush({ pinTemporal: '4827' });
    refrescar();

    const dialogoPin = el.querySelector('app-pin-temporal-dialogo')!;
    expect(dialogoPin.textContent).toContain('4827');
    boton(dialogoPin, GL['pin_temporal.pechar'])!.click();
    refrescar();
    expect(el.textContent).not.toContain('4827');
  });

  it('Eliminar equipo pide confirmacion y despues hace DELETE', () => {
    cargar();
    boton(fila('Croquis'), GL['parellas.eliminar'])!.click();
    refrescar();
    httpMock.expectNone(`${URL}/101`);
    boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
    const req = httpMock.expectOne(`${URL}/101`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    refrescar();
    expect(el.textContent).not.toContain('Croquis');
  });

  it('Eliminar persoa pide confirmacion: cancelar no llama al servicio, confirmar hace DELETE', () => {
    cargar();
    const persona = fila('Rocainómanas').nextElementSibling as HTMLElement;
    boton(persona, GL['parellas.eliminar'])!.click();
    refrescar();
    expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
    expect(dialogoConfirmacion().textContent).toContain('«Lucía»');
    httpMock.expectNone(`${URL}/100/participantes/1000`);

    boton(dialogoConfirmacion(), GL['comun.cancelar'])!.click();
    refrescar();
    expect(dialogoConfirmacion().hasAttribute('open')).toBe(false);
    httpMock.expectNone(`${URL}/100/participantes/1000`);

    boton(persona, GL['parellas.eliminar'])!.click();
    refrescar();
    boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
    const req = httpMock.expectOne(`${URL}/100/participantes/1000`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('el filtro funciona por equipo, persona y codigo', () => {
    cargar();
    const filtro = el.querySelector<HTMLInputElement>('input.filtro')!;
    escribir(filtro, 'lucía');
    refrescar();
    expect(el.querySelectorAll('tr.equipo').length).toBe(1);
    expect(fila('Rocainómanas')).toBeTruthy();

    escribir(filtro, 'h3p 9rt');
    refrescar();
    expect(el.querySelectorAll('tr.equipo').length).toBe(1);
    expect(fila('Croquis')).toBeTruthy();
  });

  it('en FINALIZADA es solo lectura: codigo visible, aviso y ninguna accion', () => {
    cargar('FINALIZADA');
    expect(el.textContent).toContain('K7M-4XQ');
    expect(el.textContent).toContain(GL['parellas.pechada']);
    expect(el.querySelector('app-alta-equipo')).toBeNull();
    const prohibidos = [
      'parellas.copiar', 'parellas.whatsapp.boton', 'parellas.cambiar_codigo', 'parellas.editar',
      'parellas.eliminar', 'parellas.restablecer_pin',
    ].map((k) => GL[k]);
    for (const b of Array.from(el.querySelectorAll('button'))) {
      expect(prohibidos).not.toContain(b.textContent?.trim());
    }
  });

  describe('recuento de resultados al eliminar (spec 005, RF35, D6)', () => {
    it('en EN_CURSO pide el recuento al pulsar "Eliminar" y la confirmación indica cuántos resultados se borran', () => {
      cargar('EN_CURSO');
      boton(fila('Rocainómanas'), GL['parellas.eliminar'])!.click();
      httpMock.expectNone(`${URL}/100`);
      httpMock.expectOne(`${URL}/100/recuento-resultados`).flush({ total: 17 });
      refrescar();
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
      expect(dialogoConfirmacion().textContent).toContain('Borraranse tamén 17 resultados.');
      expect(dialogoConfirmacion().textContent).toContain('Rocainómanas');
      // el recuento se lee ANTES de la pregunta final
      const texto = dialogoConfirmacion().textContent!;
      expect(texto.indexOf('Borraranse tamén 17 resultados.')).toBeGreaterThan(-1);
      expect(texto.indexOf('Borraranse tamén 17 resultados.')).toBeLessThan(texto.indexOf('Seguro que queres continuar?'));

      boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
      const req = httpMock.expectOne(`${URL}/100`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
    });

    it('sin resultados la confirmación no menciona ninguna cifra', () => {
      cargar('EN_CURSO');
      boton(fila('Croquis'), GL['parellas.eliminar'])!.click();
      httpMock.expectOne(`${URL}/101/recuento-resultados`).flush({ total: 0 });
      refrescar();
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
      expect(dialogoConfirmacion().textContent).not.toContain('tamén');
      expect(dialogoConfirmacion().textContent).not.toContain('resultado');
    });

    it('con un solo resultado usa el singular', () => {
      cargar('EN_CURSO');
      boton(fila('Croquis'), GL['parellas.eliminar'])!.click();
      httpMock.expectOne(`${URL}/101/recuento-resultados`).flush({ total: 1 });
      refrescar();
      expect(dialogoConfirmacion().textContent).toContain('Borrarase tamén 1 resultado.');
    });

    it('al eliminar una persona pide el recuento de esa persona', () => {
      cargar('EN_CURSO');
      const persona = fila('Rocainómanas').nextElementSibling as HTMLElement;
      boton(persona, GL['parellas.eliminar'])!.click();
      httpMock.expectOne(`${URL}/100/participantes/1000/recuento-resultados`).flush({ total: 10 });
      refrescar();
      expect(dialogoConfirmacion().textContent).toContain('«Lucía»');
      expect(dialogoConfirmacion().textContent).toContain('Borraranse tamén 10 resultados.');
    });

    it('cancelar no elimina nada', () => {
      cargar('EN_CURSO');
      boton(fila('Rocainómanas'), GL['parellas.eliminar'])!.click();
      httpMock.expectOne(`${URL}/100/recuento-resultados`).flush({ total: 3 });
      refrescar();
      boton(dialogoConfirmacion(), GL['comun.cancelar'])!.click();
      refrescar();
      httpMock.expectNone(`${URL}/100`);
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(false);
    });

    it('si el recuento falla se muestra el error y no se abre la confirmación', () => {
      cargar('EN_CURSO');
      boton(fila('Rocainómanas'), GL['parellas.eliminar'])!.click();
      httpMock
        .expectOne(`${URL}/100/recuento-resultados`)
        .flush({ codigos: ['EQUIPO_NO_ENCONTRADO'] }, { status: 404, statusText: 'Not Found' });
      refrescar();
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(false);
      expect(el.textContent).toContain(GL['erro.EQUIPO_NO_ENCONTRADO']);
    });

    it('fuera de EN_CURSO no hay resultados y no se pide el recuento', () => {
      cargar('INSCRIPCION_ABIERTA');
      boton(fila('Croquis'), GL['parellas.eliminar'])!.click();
      refrescar();
      httpMock.expectNone(`${URL}/101/recuento-resultados`);
      expect(dialogoConfirmacion().hasAttribute('open')).toBe(true);
    });

    it('en individual la confirmación con resultados no habla de equipos', () => {
      fixture = TestBed.createComponent(ParejasComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', 'EN_CURSO');
      fixture.detectChanges();
      httpMock.expectOne(URL).flush(listaIndividualPrueba('EN_CURSO'));
      refrescar();
      el = fixture.nativeElement;
      boton(fila('Lucía'), GL['parellas.eliminar'])!.click();
      httpMock.expectOne(`${URL}/100/recuento-resultados`).flush({ total: 12 });
      refrescar();
      const texto = dialogoConfirmacion().textContent!;
      expect(texto).toContain('Borraranse tamén 12 resultados.');
      expect(texto.toLowerCase()).not.toContain('equipo');
    });
  });

  describe('individual (spec 004)', () => {
    function cargarIndividual(estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA') {
      fixture = TestBed.createComponent(ParejasComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', estado);
      fixture.detectChanges();
      httpMock.expectOne(URL).flush(listaIndividualPrueba(estado));
      refrescar();
      el = fixture.nativeElement;
    }
    const cabeceras = () => Array.from(el.querySelectorAll('thead th')).map((th) => th.textContent!.trim());
    const celdas = (nombre: string) =>
      Array.from(fila(nombre).querySelectorAll('td')).map((td) => td.textContent!.replace(/\s+/g, ' ').trim());

    it('muestra el total, las columnas y las filas con su estado', () => {
      cargarIndividual();
      expect(el.querySelector('.contador')).toBeNull();
      expect(el.textContent).not.toContain('entrou ·');
      expect(el.textContent).not.toMatch(/\d entra/);
      expect(cabeceras()).toEqual(['Participantes (2)', 'Categoría', 'Código', 'Talla camiseta', 'Estado', 'Accións']);
      expect(celdas('Lucía').slice(0, 5)).toEqual(['Lucía', 'Feminina', 'K7M-4XQ', 'M', 'Entrou']);
      expect(celdas('Antón').slice(0, 5)).toEqual(['Antón', 'Masculina', 'H3P-9RT', '—', 'Pendente']);
    });

    it('no pinta integrantes, plazas libres ni desplegable de personas ni palabras de equipo', () => {
      cargarIndividual();
      expect(el.querySelector('tr.personas')).toBeNull();
      expect(el.querySelector('details')).toBeNull();
      expect(el.querySelector('.libre')).toBeNull();
      const texto = el.textContent!.toLowerCase();
      for (const palabra of ['equipo', 'parella', 'integrantes', 'praza']) {
        expect(texto).not.toContain(palabra);
      }
      const marcas = Array.from(el.querySelectorAll('[placeholder], [aria-label]')).map(
        (n) => (n.getAttribute('placeholder') ?? '') + (n.getAttribute('aria-label') ?? ''),
      );
      expect(marcas.join(' ').toLowerCase()).not.toContain('equipo');
    });

    it('"Restablecer PIN" solo esta en la fila de quien ya entro', () => {
      cargarIndividual();
      expect(boton(fila('Antón'), GL['parellas.restablecer_pin'])).toBeUndefined();
      boton(fila('Lucía'), GL['parellas.restablecer_pin'])!.click();
      refrescar();
      boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
      const req = httpMock.expectOne(`${URL}/100/participantes/1000/restablecer-pin`);
      expect(req.request.method).toBe('POST');
      req.flush({ pinTemporal: '4827' });
    });

    it('"Editar" de quien entro muestra nombre, categoria y talla y envia tallaCamiseta', () => {
      cargarIndividual();
      boton(fila('Lucía'), GL['parellas.editar'])!.click();
      refrescar();
      const form = el.querySelector<HTMLFormElement>('form.edicion')!;
      expect(form.querySelector('input')).toBeTruthy();
      expect(form.querySelectorAll('select').length).toBe(2);
      const talla = form.querySelector<HTMLSelectElement>('select[formControlName="talla"]')!;
      expect(talla.value).toBe('M');
      talla.value = 'L';
      talla.dispatchEvent(new Event('change'));
      form.dispatchEvent(new Event('submit'));
      const req = httpMock.expectOne(`${URL}/100`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual({ nombre: 'Lucía', categoriaId: 11, tallaCamiseta: 'L' });
      req.flush({ ...listaIndividualPrueba().equipos[0] });
    });

    it('"Editar" de quien no entro no muestra la talla ni la envia', () => {
      cargarIndividual();
      boton(fila('Antón'), GL['parellas.editar'])!.click();
      refrescar();
      const form = el.querySelector<HTMLFormElement>('form.edicion')!;
      expect(form.querySelectorAll('select').length).toBe(1);
      form.dispatchEvent(new Event('submit'));
      const req = httpMock.expectOne(`${URL}/101`);
      expect(req.request.body).toEqual({ nombre: 'Antón', categoriaId: 10 });
      expect('tallaCamiseta' in req.request.body).toBe(false);
      req.flush({ ...listaIndividualPrueba().equipos[1] });
    });

    it('PARTICIPANTE_PENDIENTE y EQUIPO_DUPLICADO muestran los textos individuales', () => {
      cargarIndividual();
      boton(fila('Antón'), GL['parellas.editar'])!.click();
      refrescar();
      const form = el.querySelector<HTMLFormElement>('form.edicion')!;
      form.dispatchEvent(new Event('submit'));
      httpMock
        .expectOne(`${URL}/101`)
        .flush({ codigos: ['PARTICIPANTE_PENDIENTE'] }, { status: 409, statusText: 'Conflict' });
      refrescar();
      expect(el.textContent).toContain(GL['erro.PARTICIPANTE_PENDIENTE']);

      form.dispatchEvent(new Event('submit'));
      httpMock
        .expectOne(`${URL}/101`)
        .flush({ codigos: ['EQUIPO_DUPLICADO'] }, { status: 409, statusText: 'Conflict' });
      refrescar();
      expect(el.textContent).toContain(GL['erro.individual.EQUIPO_DUPLICADO']);
      expect(el.textContent).not.toContain(GL['erro.EQUIPO_DUPLICADO']);
    });

    it('"Eliminar" pide la confirmacion individual con el nombre y hace DELETE', () => {
      cargarIndividual();
      boton(fila('Lucía'), GL['parellas.eliminar'])!.click();
      refrescar();
      const texto = dialogoConfirmacion().textContent!;
      expect(texto).toContain('«Lucía»');
      expect(texto.toLowerCase()).not.toContain('equipo');
      boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
      const req = httpMock.expectOne(`${URL}/100`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null, { status: 204, statusText: 'No Content' });
      refrescar();
      expect(el.querySelector('thead th')!.textContent!.trim()).toBe('Participantes (1)');
      expect(el.textContent).not.toContain('entraron');
    });

    it('"Cambiar codigo" usa la confirmacion individual', () => {
      cargarIndividual();
      boton(fila('Lucía'), GL['parellas.cambiar_codigo'])!.click();
      refrescar();
      expect(dialogoConfirmacion().textContent).toContain('Se xa entrou, non perde a sesión');
    });

    it('el alta usa "Nova persoa", "Nome" y "Engadir" y muestra el codigo al crear', () => {
      cargarIndividual();
      const alta = el.querySelector<HTMLElement>('app-alta-equipo')!;
      expect(alta.querySelector('h2')!.textContent).toContain('Nova persoa');
      expect(alta.querySelector('label')!.textContent).toContain('Nome');
      expect(boton(alta, 'Engadir')).toBeTruthy();

      const form = alta.querySelector<HTMLFormElement>('form')!;
      escribir(form.querySelector<HTMLInputElement>('input')!, 'Noa');
      const select = form.querySelector<HTMLSelectElement>('select')!;
      select.value = '11';
      select.dispatchEvent(new Event('change'));
      form.dispatchEvent(new Event('submit'));
      const req = httpMock.expectOne(URL);
      expect(req.request.body).toEqual({ nombre: 'Noa', categoriaId: 11 });
      req.flush({ ...listaIndividualPrueba().equipos[1], nombre: 'Noa' }, { status: 201, statusText: 'Created' });
      fixture.detectChanges();
      httpMock.expectOne(URL).flush(listaIndividualPrueba());
      refrescar();
      expect(el.querySelector('.creado')!.textContent).toContain('Engadiuse «Noa» · H3P-9RT');
    });

    it('un error del alta usa el texto individual', () => {
      cargarIndividual();
      const form = el.querySelector<HTMLFormElement>('app-alta-equipo form')!;
      form.dispatchEvent(new Event('submit'));
      httpMock
        .expectOne(URL)
        .flush({ codigos: ['EQUIPO_DUPLICADO'] }, { status: 409, statusText: 'Conflict' });
      refrescar();
      expect(el.textContent).toContain(GL['erro.individual.EQUIPO_DUPLICADO']);
    });

    it('en FINALIZADA muestra las mismas columnas con Estado, sin alta ni acciones', () => {
      cargarIndividual('FINALIZADA');
      expect(cabeceras()).toEqual(['Participantes (2)', 'Categoría', 'Código', 'Talla camiseta', 'Estado']);
      expect(el.querySelector('app-alta-equipo')).toBeNull();
      expect(el.textContent).toContain(GL['individual.pechada']);
      expect(celdas('Lucía')).toEqual(['Lucía', 'Feminina', 'K7M-4XQ', 'M', 'Entrou']);
      expect(el.querySelectorAll('tbody button').length).toBe(0);
    });

    it('el filtro usa el texto individual y busca por nombre o codigo', () => {
      cargarIndividual();
      expect(el.querySelector<HTMLInputElement>('input.filtro')!.placeholder).toBe(GL['individual.filtro']);
      escribir(el.querySelector<HTMLInputElement>('input.filtro')!, 'h3p 9rt');
      refrescar();
      expect(el.querySelectorAll('tr.equipo').length).toBe(1);
      escribir(el.querySelector<HTMLInputElement>('input.filtro')!, 'zzz');
      refrescar();
      expect(el.textContent).toContain(GL['individual.sen_resultados']);
    });
  });

  describe('orden por categoría y mensaje único sin resultados (spec 007, RF5, RF7)', () => {
    function cargarFiltros(individual = false) {
      fixture = TestBed.createComponent(ParejasComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', 'INSCRIPCION_ABIERTA');
      fixture.detectChanges();
      httpMock.expectOne(URL).flush(individual ? listaIndividualFiltrosPrueba() : listaFiltrosPrueba());
      refrescar();
      el = fixture.nativeElement;
    }
    const nombres = () =>
      Array.from(el.querySelectorAll('tr.equipo')).map((f) => f.querySelector('strong')!.textContent);

    it('las filas salen agrupadas por categoría, en el orden de la configuración', () => {
      cargarFiltros();
      expect(nombres()).toEqual(['Rocainómanas', 'Os Rapeis', 'As Lagartixas', 'Pé de Gato', 'Croquis', 'Bloque Norte']);
    });

    it('al guardar un cambio de categoría, el equipo pasa a su grupo sin otra petición GET', () => {
      cargarFiltros();
      boton(fila('Os Rapeis'), GL['parellas.editar'])!.click();
      refrescar();
      const form = el.querySelector<HTMLFormElement>('form.edicion')!;
      const select = form.querySelector<HTMLSelectElement>('select[formControlName="categoria"]')!;
      select.value = '3';
      select.dispatchEvent(new Event('change'));
      form.dispatchEvent(new Event('submit'));
      const req = httpMock.expectOne(`${URL}/204`);
      expect(req.request.method).toBe('PUT');
      const original = listaFiltrosPrueba().equipos.find((e) => e.id === 204)!;
      req.flush({ ...original, categoriaId: 3, categoriaNombre: 'Masculina' });
      refrescar();
      expect(nombres()).toEqual(['Rocainómanas', 'As Lagartixas', 'Pé de Gato', 'Croquis', 'Os Rapeis', 'Bloque Norte']);
      // httpMock.verify() (afterEach) comprueba que no hubo ninguna petición más.
    });

    it('una búsqueda sin coincidencias dice el mensaje único', () => {
      cargarFiltros();
      escribir(el.querySelector<HTMLInputElement>('input.filtro')!, 'zzz');
      refrescar();
      expect(el.querySelector('.vacio')!.textContent!.trim()).toBe('Ningún equipo coincide coa busca nin cos filtros.');
    });

    it('en individual el mensaje habla de persoas', () => {
      cargarFiltros(true);
      escribir(el.querySelector<HTMLInputElement>('input.filtro')!, 'zzz');
      refrescar();
      expect(el.querySelector('.vacio')!.textContent!.trim()).toBe(
        'Ningunha persoa coincide coa busca nin cos filtros.',
      );
    });
  });

  describe('fila de herramientas: categoría y estado (spec 007, RF1 a RF6)', () => {
    function cargarF(opciones: { estado?: EstadoCompeticion; individual?: boolean; lista?: ListaEquiposDto } = {}) {
      const estado = opciones.estado ?? 'INSCRIPCION_ABIERTA';
      fixture = TestBed.createComponent(ParejasComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', estado);
      fixture.detectChanges();
      httpMock
        .expectOne(URL)
        .flush(opciones.lista ?? (opciones.individual ? listaIndividualFiltrosPrueba(estado) : listaFiltrosPrueba(estado)));
      refrescar();
      el = fixture.nativeElement;
    }
    const nombres = () =>
      Array.from(el.querySelectorAll('tr.equipo')).map((f) => f.querySelector('strong')!.textContent);
    /** El desplegable cuya etiqueta ("Categoría:" o "Estado:") envuelve al <select>. */
    const selector = (etiqueta: string) =>
      Array.from(el.querySelectorAll<HTMLLabelElement>('app-herramientas-parejas .selectores label'))
        .find((l) => l.textContent!.trim().startsWith(etiqueta))
        ?.querySelector<HTMLSelectElement>('select') ?? null;
    const textosOpciones = (s: HTMLSelectElement | null) =>
      Array.from(s?.options ?? []).map((o) => o.textContent!.replace(/\s+/g, ' ').trim());
    /** Elige la opción por su texto: pone `value` y lanza `change`, como el navegador. */
    const elegir = (etiqueta: string, texto: string) => {
      const s = selector(etiqueta)!;
      const op = Array.from(s.options).find((o) => o.textContent!.replace(/\s+/g, ' ').trim() === texto)!;
      s.value = op.value;
      s.dispatchEvent(new Event('change'));
      refrescar();
    };
    const marcada = (etiqueta: string) => {
      const s = selector(etiqueta)!;
      return s.options[s.selectedIndex].textContent!.replace(/\s+/g, ' ').trim();
    };
    const categoria = (texto: string) => elegir(GL['filtros.categoria'], texto);
    const estadoF = (texto: string) => elegir(GL['filtros.estado'], texto);
    // El contador va en la cabecera de la primera columna (X1).
    const cabecera = () => el.querySelector('thead th')!.textContent!.trim();
    const buscar = (texto: string) => {
      escribir(el.querySelector<HTMLInputElement>('input.filtro')!, texto);
      refrescar();
    };
    const mensaje = () => el.querySelector('.vacio')?.textContent?.trim();
    const textosGrupo = (etiqueta: string) => textosOpciones(selector(etiqueta));
    const original = (id: number) => listaFiltrosPrueba().equipos.find((e) => e.id === id)!;

    /** Abre la edición de Lucía (la segunda persona de "Rocainómanas"). */
    function editarLucia() {
      const lucia = Array.from(el.querySelectorAll('li.persona')).find((li) => li.textContent!.includes('Lucía'))!;
      boton(lucia, GL['parellas.editar'])!.click();
      refrescar();
    }

    /** Edita el equipo cambiando su categoría y devuelve la petición PUT sin responder. */
    function editarCategoria(nombre: string, categoriaId: string) {
      boton(fila(nombre), GL['parellas.editar'])!.click();
      refrescar();
      const form = el.querySelector<HTMLFormElement>('form.edicion')!;
      const select = form.querySelector<HTMLSelectElement>('select[formControlName="categoria"]')!;
      select.value = categoriaId;
      select.dispatchEvent(new Event('change'));
      form.dispatchEvent(new Event('submit'));
    }

    describe('visibilidad y orden de la plantilla (RF1)', () => {
      for (const estado of ['INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA'] as EstadoCompeticion[]) {
        it(`se muestran los filtros en ${estado}`, () => {
          cargarF({ estado });
          expect(el.querySelector('app-herramientas-parejas')).not.toBeNull();
          expect(textosGrupo(GL['filtros.categoria'])).toEqual([
            'Todas',
            'Mixta',
            'Feminina',
            'Masculina',
            'Veteranos',
          ]);
        });
      }

      it('con 0 equipos: sin tabla ni contador, "Camisetas (0)" y buscador, sin desplegables ni "Quitar filtros" (V11, X1)', () => {
        cargarF({ lista: { ...listaFiltrosPrueba(), totalEquipos: 0, equipos: [] } });
        expect(el.querySelector('app-herramientas-parejas')).not.toBeNull();
        expect(el.querySelector('.selectores')).toBeNull();
        expect(el.querySelector('table')).toBeNull();
        expect(el.querySelector('thead th')).toBeNull();
        expect(el.querySelector('.contador')).toBeNull();
        expect(el.textContent).not.toContain('Equipos (');
        expect(botonCamisetas().textContent!.trim()).toBe('Camisetas (0)');
        expect(el.querySelector('input.filtro')).not.toBeNull();
        expect(el.querySelector('button.quitar')).toBeNull();
        expect(el.querySelector('.vacio')!.textContent).toContain(GL['parellas.baleira']);
      });

      it('con una sola categoría no hay desplegable de categorías, pero sí el de estado', () => {
        const base = listaFiltrosPrueba();
        cargarF({
          lista: {
            ...base,
            categorias: [base.categorias[0]],
            equipos: base.equipos.filter((e) => e.categoriaId === 1),
            totalEquipos: 2,
          },
        });
        expect(selector(GL['filtros.categoria'])).toBeNull();
        expect(selector(GL['filtros.estado'])).not.toBeNull();
      });

      it('el orden es alta, herramientas y tabla, con el contador en la primera cabecera (X1)', () => {
        cargarF();
        const fila = el.querySelector('app-herramientas-parejas')!;
        const antes = (a: Element, b: Element) => !!(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING);
        expect(antes(el.querySelector('app-alta-equipo')!, fila)).toBe(true);
        expect(antes(fila, el.querySelector('.tabla-contenedor')!)).toBe(true);
        expect(el.querySelector('.contador')).toBeNull();
        expect(el.querySelector('p.contador')).toBeNull();
        expect(el.querySelector('thead th')!.textContent!.trim()).toBe('Equipos (6)');
      });

      it('la fila lleva selectores, camisetas y buscador, sin contador (W1)', () => {
        cargarF();
        const fila = el.querySelector('app-herramientas-parejas')!;
        const hijos = Array.from(fila.children).map((c) => c.tagName.toLowerCase());
        expect(hijos).toEqual(['div', 'app-resumen-camisetas', 'input']);
        expect(fila.querySelector('.contador')).toBeNull();
      });

      it('en FINALIZADA, el aviso de inscripción cerrada va antes de la fila', () => {
        cargarF({ estado: 'FINALIZADA' });
        const aviso = el.querySelector('p.aviso-atencion')!;
        expect(
          !!(aviso.compareDocumentPosition(el.querySelector('app-herramientas-parejas')!) & Node.DOCUMENT_POSITION_FOLLOWING),
        ).toBe(true);
        expect(el.querySelector('header.cabecera')).toBeNull();
      });
    });

    describe('categoría y estado', () => {
      it('"Feminina" deja 203 y 205, la cabecera dice "Equipos (2 de 6)" y las opciones no llevan números', () => {
        cargarF();
        expect(cabecera()).toBe('Equipos (6)');
        categoria('Feminina');
        expect(nombres()).toEqual(['As Lagartixas', 'Pé de Gato']);
        expect(cabecera()).toBe('Equipos (2 de 6)');
        expect(textosGrupo(GL['filtros.categoria'])).toEqual(['Todas', 'Mixta', 'Feminina', 'Masculina', 'Veteranos']);
        estadoF('Completos');
        buscar('Uxía');
        expect(textosGrupo(GL['filtros.categoria'])).toEqual(['Todas', 'Mixta', 'Feminina', 'Masculina', 'Veteranos']);
      });

      it('elegir otra vez la categoría la deja igual; "Todas" vuelve a mostrar todo', () => {
        cargarF();
        categoria('Feminina');
        categoria('Feminina');
        expect(nombres().length).toBe(2);
        categoria('Todas');
        expect(nombres().length).toBe(6);
        expect(cabecera()).toBe('Equipos (6)');
      });

      it('una categoría sin equipos muestra el mensaje único', () => {
        cargarF();
        categoria('Veteranos');
        expect(nombres()).toEqual([]);
        expect(mensaje()).toBe('Ningún equipo coincide coa busca nin cos filtros.');
        expect(cabecera()).toBe('Equipos (0 de 6)');
      });

      it('cada estado deja los equipos que le tocan', () => {
        cargarF();
        estadoF('Completos');
        expect(nombres()).toEqual(['Rocainómanas', 'As Lagartixas', 'Bloque Norte']);
        estadoF('Con prazas libres');
        expect(nombres()).toEqual(['Os Rapeis', 'Pé de Gato', 'Croquis']);
      });

      it('"Estado:" no ofrece "Sen ninguén apuntado" (W2)', () => {
        cargarF();
        expect(textosGrupo(GL['filtros.estado'])).toEqual(['Todos', 'Completos', 'Con prazas libres', 'Falta algunha talla']);
        expect(el.textContent).not.toContain('Sen ninguén apuntado');
      });

      it('elegir "Todos" quita el estado', () => {
        cargarF();
        estadoF('Con prazas libres');
        expect(nombres().length).toBe(3);
        estadoF('Todos');
        expect(nombres().length).toBe(6);
        expect(marcada(GL['filtros.estado'])).toBe('Todos');
      });

      it('"Con prazas libres" incluye el equipo vacío, con su botón de WhatsApp (W2)', () => {
        cargarF();
        estadoF('Con prazas libres');
        expect(nombres()).toContain('Croquis');
        expect(fila('Croquis').textContent).toContain('2 prazas libres');
        expect(boton(fila('Croquis'), GL['parellas.whatsapp.boton'])).toBeTruthy();
      });

      it('"Falta algunha talla" deja 201, 204, 205 y 202 (sin talla o con plazas libres, vacíos incluidos)', () => {
        cargarF();
        estadoF('Falta algunha talla');
        expect(nombres()).toEqual(['Rocainómanas', 'Os Rapeis', 'Pé de Gato', 'Croquis']);
        expect(cabecera()).toBe('Equipos (4 de 6)');
        estadoF('Todos');
        expect(nombres().length).toBe(6);
      });

      it('"Falta algunha talla" no se combina con los otros estados: elegir uno sustituye al otro', () => {
        cargarF();
        estadoF('Completos');
        estadoF('Falta algunha talla');
        expect(marcada(GL['filtros.estado'])).toBe('Falta algunha talla');
        expect(nombres().length).toBe(4);
      });

      it('se combinan con la búsqueda', () => {
        cargarF();
        estadoF('Falta algunha talla');
        buscar('lucía');
        expect(nombres()).toEqual(['Rocainómanas']);
        expect(cabecera()).toBe('Equipos (1 de 6)');
        categoria('Feminina');
        expect(nombres()).toEqual([]);
        expect(mensaje()).toBe('Ningún equipo coincide coa busca nin cos filtros.');
      });

      it('un solo equipo buscado por su código dice "Equipos (1 de 1)"', () => {
        const base = listaFiltrosPrueba();
        cargarF({ lista: { ...base, totalEquipos: 1, equipos: [base.equipos[0]] } });
        buscar('k7m');
        expect(cabecera()).toBe('Equipos (1 de 1)');
      });

      it('ninguna de estas operaciones hace peticiones', () => {
        cargarF();
        categoria('Mixta');
        estadoF('Completos');
        estadoF('Falta algunha talla');
        buscar('Marta');
        httpMock.expectNone(() => true);
      });
    });

    describe('"Quitar filtros" (RF5)', () => {
      it('solo aparece con algún filtro o con búsqueda', () => {
        cargarF();
        expect(el.querySelector('button.quitar')).toBeNull();
        estadoF('Completos');
        expect(el.querySelector('button.quitar')!.textContent!.trim()).toBe('Quitar filtros');
        estadoF('Todos');
        expect(el.querySelector('button.quitar')).toBeNull();
        buscar('a');
        expect(el.querySelector('button.quitar')).not.toBeNull();
      });

      it('lo deja todo y vacía el buscador', () => {
        cargarF();
        categoria('Feminina');
        estadoF('Falta algunha talla');
        buscar('Iria');
        el.querySelector<HTMLButtonElement>('button.quitar')!.click();
        refrescar();
        expect(nombres().length).toBe(6);
        expect(el.querySelector<HTMLInputElement>('input.filtro')!.value).toBe('');
        expect(cabecera()).toBe('Equipos (6)');
        expect(marcada(GL['filtros.categoria'])).toBe('Todas');
        expect(marcada(GL['filtros.estado'])).toBe('Todos');
        expect(el.querySelector('button.quitar')).toBeNull();
      });
    });

    describe('conservación de los filtros (RF6)', () => {
      it('tras subir `refresco` se conservan filtros y búsqueda', () => {
        cargarF();
        categoria('Feminina');
        buscar('Iria');
        fixture.componentRef.setInput('refresco', 1);
        refrescar();
        httpMock.expectOne(URL).flush(listaFiltrosPrueba());
        refrescar();
        expect(nombres()).toEqual(['Pé de Gato']);
        expect(el.querySelector<HTMLInputElement>('input.filtro')!.value).toBe('Iria');
        expect(marcada(GL['filtros.categoria'])).toBe('Feminina');
      });

      it('tras crear un equipo se conservan; si no cumple los filtros sale en .creado y no en la tabla', () => {
        cargarF();
        categoria('Masculina');
        const form = el.querySelector<HTMLFormElement>('app-alta-equipo form')!;
        escribir(form.querySelector<HTMLInputElement>('input')!, 'Nuevo');
        const select = form.querySelector<HTMLSelectElement>('select')!;
        select.value = '1';
        select.dispatchEvent(new Event('change'));
        form.dispatchEvent(new Event('submit'));
        fixture.detectChanges();
        const nuevo = {
          id: 207,
          nombre: 'Nuevo',
          categoriaId: 1,
          categoriaNombre: 'Mixta',
          codigo: 'Z9Y8X7',
          participantes: [],
        };
        httpMock.expectOne(URL).flush(nuevo, { status: 201, statusText: 'Created' });
        fixture.detectChanges();
        const lista = listaFiltrosPrueba();
        httpMock.expectOne(URL).flush({ ...lista, totalEquipos: 7, equipos: [...lista.equipos, nuevo] });
        refrescar();

        expect(el.querySelector('.creado')!.textContent).toContain('Creado «Nuevo» · Z9Y-8X7');
        expect(nombres()).toEqual(['Croquis', 'Bloque Norte']);
        expect(textosGrupo(GL['filtros.categoria'])[1]).toBe('Mixta');
        expect(cabecera()).toBe('Equipos (2 de 7)');
      });

      it('tras editar un equipo que sigue cumpliéndolos, se conservan y no hay aviso', () => {
        cargarF();
        categoria('Mixta');
        boton(fila('Os Rapeis'), GL['parellas.editar'])!.click();
        refrescar();
        const form = el.querySelector<HTMLFormElement>('form.edicion')!;
        form.dispatchEvent(new Event('submit'));
        httpMock.expectOne(`${URL}/204`).flush({ ...original(204), nombre: 'Os Rapeis 2' });
        refrescar();
        expect(nombres()).toEqual(['Rocainómanas', 'Os Rapeis 2']);
        expect(el.querySelector('.fuera-filtros')).toBeNull();
        expect(marcada(GL['filtros.categoria'])).toBe('Mixta');
      });

      it('una relectura sin la categoría filtrada vuelve a "Todas"', () => {
        cargarF();
        categoria('Feminina');
        fixture.componentRef.setInput('refresco', 1);
        refrescar();
        const base = listaFiltrosPrueba();
        httpMock.expectOne(URL).flush({
          ...base,
          totalEquipos: 4,
          categorias: base.categorias.filter((c) => c.id !== 2),
          equipos: base.equipos.filter((e) => e.categoriaId !== 2),
        });
        refrescar();
        expect(marcada(GL['filtros.categoria'])).toBe('Todas');
        expect(nombres().length).toBe(4);
        expect(cabecera()).toBe('Equipos (4)');
      });

      it('con la edición abierta, cambiar un desplegable la cierra sin enviar nada', () => {
        cargarF();
        boton(fila('Croquis'), GL['parellas.editar'])!.click();
        refrescar();
        expect(el.querySelector('form.edicion')).not.toBeNull();
        estadoF('Falta algunha talla');
        expect(el.querySelector('form.edicion')).toBeNull();
        httpMock.expectNone(() => true);
      });

      it('con la edición de una persona abierta, cambiar un desplegable también la cierra', () => {
        cargarF();
        const persona = fila('Rocainómanas').nextElementSibling as HTMLElement;
        boton(persona, GL['parellas.editar'])!.click();
        refrescar();
        expect(el.querySelector('form.edicion')).not.toBeNull();
        categoria('Mixta');
        expect(el.querySelector('form.edicion')).toBeNull();
      });
    });

    describe('aviso "Gardouse…" (RF6, D13)', () => {
      it('al cambiar la categoría de 201 con "Mixta" activa desaparece con el aviso, que se va con "Todas"', () => {
        cargarF();
        categoria('Mixta');
        editarCategoria('Rocainómanas', '2');
        httpMock
          .expectOne(`${URL}/201`)
          .flush({ ...original(201), categoriaId: 2, categoriaNombre: 'Feminina' });
        refrescar();
        expect(nombres()).toEqual(['Os Rapeis']);
        expect(el.querySelector('.fuera-filtros')!.textContent!.trim()).toBe(
          'Gardouse. O equipo xa non se ve cos filtros actuais.',
        );
        expect(el.querySelector('.fuera-filtros')!.getAttribute('role')).toBe('status');
        // Se ve: la clase global .oculto lo dejaría solo para lectores de pantalla.
        expect(el.querySelector('.fuera-filtros')!.classList).not.toContain('oculto');
        expect(el.querySelector('.fuera-filtros')!.classList).toContain('creado');
        expect(textosGrupo(GL['filtros.categoria'])).toContain('Mixta');
        expect(textosGrupo(GL['filtros.categoria'])).toContain('Feminina');

        categoria('Todas');
        expect(el.querySelector('.fuera-filtros')).toBeNull();
        expect(nombres()).toContain('Rocainómanas');
      });

      it('el aviso también se va al escribir en el buscador', () => {
        cargarF();
        categoria('Mixta');
        editarCategoria('Rocainómanas', '2');
        httpMock.expectOne(`${URL}/201`).flush({ ...original(201), categoriaId: 2, categoriaNombre: 'Feminina' });
        refrescar();
        expect(el.querySelector('.fuera-filtros')).not.toBeNull();
        buscar('a');
        expect(el.querySelector('.fuera-filtros')).toBeNull();
      });

      it('el aviso se va al empezar otra operación', () => {
        cargarF();
        categoria('Mixta');
        editarCategoria('Rocainómanas', '2');
        httpMock.expectOne(`${URL}/201`).flush({ ...original(201), categoriaId: 2, categoriaNombre: 'Feminina' });
        refrescar();
        boton(fila('Os Rapeis'), GL['parellas.cambiar_codigo'])!.click();
        refrescar();
        boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
        refrescar();
        expect(el.querySelector('.fuera-filtros')).toBeNull();
        httpMock.expectOne(`${URL}/204/codigo`).flush(original(204));
      });

      it('poner la talla que faltaba a Lucía con "Falta algunha talla": su equipo (completo) desaparece con el mismo aviso', () => {
        cargarF();
        estadoF('Falta algunha talla');
        editarLucia();
        const form = el.querySelector<HTMLFormElement>('form.edicion')!;
        const select = form.querySelector<HTMLSelectElement>('select[formControlName="talla"]')!;
        select.value = 'M';
        select.dispatchEvent(new Event('change'));
        form.dispatchEvent(new Event('submit'));
        const req = httpMock.expectOne(`${URL}/201/participantes/2002`);
        expect(req.request.method).toBe('PUT');
        req.flush({ id: 2002, nombre: 'Lucía', tallaCamiseta: 'M' });
        refrescar();
        expect(nombres()).toEqual(['Os Rapeis', 'Pé de Gato', 'Croquis']);
        expect(el.querySelector('.fuera-filtros')!.textContent!.trim()).toBe(
          'Gardouse. O equipo xa non se ve cos filtros actuais.',
        );
      });

      it('poner la talla a Iria con "Falta algunha talla": su equipo sigue (le queda una plaza) y no hay aviso', () => {
        cargarF();
        estadoF('Falta algunha talla');
        const iria = Array.from(el.querySelectorAll('li.persona')).find((li) => li.textContent!.includes('Iria'))!;
        boton(iria, GL['parellas.editar'])!.click();
        refrescar();
        const form = el.querySelector<HTMLFormElement>('form.edicion')!;
        const select = form.querySelector<HTMLSelectElement>('select[formControlName="talla"]')!;
        select.value = 'S';
        select.dispatchEvent(new Event('change'));
        form.dispatchEvent(new Event('submit'));
        httpMock
          .expectOne((r) => r.url.startsWith(`${URL}/205/participantes/`))
          .flush({ id: 2005, nombre: 'Iria', tallaCamiseta: 'S' });
        refrescar();
        expect(nombres()).toContain('Pé de Gato');
        expect(el.querySelector('.fuera-filtros')).toBeNull();
      });

      it('"Cambiar código" de un equipo que desaparece no saca el aviso (V12)', () => {
        cargarF();
        buscar('K7M');
        expect(nombres()).toEqual(['Rocainómanas']);
        boton(fila('Rocainómanas'), GL['parellas.cambiar_codigo'])!.click();
        refrescar();
        boton(dialogoConfirmacion(), GL['comun.confirmar'])!.click();
        refrescar();
        httpMock.expectOne(`${URL}/201/codigo`).flush({ ...original(201), codigo: 'Z9Y8X7' });
        refrescar();
        expect(nombres()).toEqual([]);
        expect(el.querySelector('.fuera-filtros')).toBeNull();
      });

      it('si el equipo editado sigue visible no hay aviso', () => {
        cargarF();
        estadoF('Falta algunha talla');
        editarLucia();
        el.querySelector<HTMLFormElement>('form.edicion')!.dispatchEvent(new Event('submit'));
        httpMock.expectOne(`${URL}/201/participantes/2002`).flush({ id: 2002, nombre: 'Lucía', tallaCamiseta: null });
        refrescar();
        expect(nombres()).toContain('Rocainómanas');
        expect(el.querySelector('.fuera-filtros')).toBeNull();
      });
    });

    describe('individual', () => {
      it('el estado ofrece "Todos · Entrou · Pendente · Falta algunha talla", sin "Con prazas libres"', () => {
        cargarF({ individual: true });
        expect(textosGrupo(GL['filtros.estado'])).toEqual(['Todos', 'Entrou', 'Pendente', 'Falta algunha talla']);
        expect(el.textContent).not.toContain('Con prazas libres');
      });

      it('"Pendente" deja a Antón y la cabecera dice "Participantes (1 de 3)"', () => {
        cargarF({ individual: true });
        estadoF('Pendente');
        expect(nombres()).toEqual(['Antón']);
        expect(cabecera()).toBe('Participantes (1 de 3)');
      });

      it('con una sola inscripción la cabecera dice "Participantes (1 de 1)"', () => {
        const base = listaIndividualFiltrosPrueba();
        cargarF({ lista: { ...base, totalEquipos: 1, equipos: [base.equipos[0]] } });
        buscar('lucía');
        expect(cabecera()).toBe('Participantes (1 de 1)');
      });

      it('"Falta algunha talla" deja a Antón (pendiente) e Iria (sin talla)', () => {
        cargarF({ individual: true });
        estadoF('Falta algunha talla');
        expect(nombres()).toEqual(['Iria', 'Antón']);
        expect(cabecera()).toBe('Participantes (2 de 3)');
      });

      it('con búsqueda sin coincidencias el mensaje habla de persoas', () => {
        cargarF({ individual: true });
        buscar('zzz');
        expect(mensaje()).toBe('Ningunha persoa coincide coa busca nin cos filtros.');
      });

      it('al pasar a Lucía a Masculina con "Feminina" activa sale el aviso de persoa', () => {
        cargarF({ individual: true });
        categoria('Feminina');
        boton(fila('Lucía'), GL['parellas.editar'])!.click();
        refrescar();
        const form = el.querySelector<HTMLFormElement>('form.edicion')!;
        const select = form.querySelector<HTMLSelectElement>('select[formControlName="categoria"]')!;
        select.value = '2';
        select.dispatchEvent(new Event('change'));
        form.dispatchEvent(new Event('submit'));
        const lucia = listaIndividualFiltrosPrueba().equipos[0];
        httpMock.expectOne(`${URL}/301`).flush({ ...lucia, categoriaId: 2, categoriaNombre: 'Masculina' });
        refrescar();
        expect(nombres()).toEqual(['Iria']);
        expect(el.querySelector('.fuera-filtros')!.textContent!.trim()).toBe(
          'Gardouse. A persoa xa non se ve cos filtros actuais.',
        );
      });
    });
  });

  describe('botón y ventana de camisetas (spec 007, V5, RF8 a RF10)', () => {
    function cargarC(opciones: { estado?: EstadoCompeticion; lista?: (e: EstadoCompeticion) => ListaEquiposDto } = {}) {
      const estado = opciones.estado ?? 'INSCRIPCION_ABIERTA';
      fixture = TestBed.createComponent(ParejasComponent);
      fixture.componentRef.setInput('competicionId', 1);
      fixture.componentRef.setInput('estado', estado);
      fixture.detectChanges();
      httpMock.expectOne(URL).flush((opciones.lista ?? listaFiltrosPrueba)(estado));
      refrescar();
      el = fixture.nativeElement;
    }
    const norm = (t: string | null | undefined) => (t ?? '').replace(/\s+/g, ' ').trim();
    const camisetas = botonCamisetas;
    const dialogo = () => el.querySelector<HTMLDialogElement>('app-resumen-camisetas dialog')!;
    const abrir = () => {
      camisetas().click();
      refrescar();
    };
    const numeros = () =>
      Array.from(el.querySelectorAll('app-resumen-camisetas table.tabla-horizontal tr')[1].children).map((c) =>
        norm(c.textContent),
      );

    it('con listaFiltrosPrueba: "Camisetas (8)" y, al abrir, la tabla sin línea de plazas (X2)', () => {
      cargarC();
      expect(norm(camisetas().textContent)).toBe('Camisetas (8)');
      expect(dialogo().hasAttribute('open')).toBe(false);
      abrir();
      expect(dialogo().hasAttribute('open')).toBe(true);
      expect(numeros()).toEqual(['Participantes', '0', '1', '2', '1', '1', '1', '2', '8']);
      expect(dialogo().textContent).not.toContain('Ademais');
      expect(el.querySelector('app-resumen-camisetas p.suave')).toBeNull();
    });

    it('con "Feminina" activa y con búsqueda sigue diciendo 8 (no respeta filtros ni buscador)', () => {
      cargarC();
      const selectorCategoria = el.querySelector<HTMLSelectElement>('app-herramientas-parejas .selectores select')!;
      selectorCategoria.value = '2';
      selectorCategoria.dispatchEvent(new Event('change'));
      refrescar();
      expect(el.querySelectorAll('tr.equipo').length).toBe(2);
      expect(norm(camisetas().textContent)).toBe('Camisetas (8)');
      escribir(el.querySelector<HTMLInputElement>('input.filtro')!, 'zzz');
      refrescar();
      expect(norm(camisetas().textContent)).toBe('Camisetas (8)');
    });

    it('editar una talla y volver a abrir muestra los números nuevos', () => {
      cargarC();
      abrir();
      dialogo().querySelector<HTMLButtonElement>('.pie button')!.click();
      refrescar();
      const lucia = Array.from(el.querySelectorAll('li.persona')).find((li) => li.textContent!.includes('Lucía'))!;
      boton(lucia, GL['parellas.editar'])!.click();
      refrescar();
      const form = el.querySelector<HTMLFormElement>('form.edicion')!;
      const select = form.querySelector<HTMLSelectElement>('select[formControlName="talla"]')!;
      select.value = 'M';
      select.dispatchEvent(new Event('change'));
      form.dispatchEvent(new Event('submit'));
      httpMock.expectOne(`${URL}/201/participantes/2002`).flush({ id: 2002, nombre: 'Lucía', tallaCamiseta: 'M' });
      refrescar();
      abrir();
      expect(numeros()).toEqual(['Participantes', '0', '1', '3', '1', '1', '1', '1', '8']);
    });

    it('sin equipos: "Camisetas (0)" y todo a 0', () => {
      cargarC({ lista: (e) => ({ ...listaFiltrosPrueba(e), totalEquipos: 0, equipos: [] }) });
      expect(el.querySelector('.selectores')).toBeNull();
      expect(norm(camisetas().textContent)).toBe('Camisetas (0)');
      abrir();
      expect(numeros()).toEqual(['Participantes', '0', '0', '0', '0', '0', '0', '0', '0']);
      expect(el.querySelector('app-resumen-camisetas p.suave')).toBeNull();
    });

    it('individual: "Camisetas (2)" y sin "Ademais…" (X2)', () => {
      cargarC({ lista: listaIndividualFiltrosPrueba });
      expect(norm(camisetas().textContent)).toBe('Camisetas (2)');
      abrir();
      expect(numeros()).toEqual(['Participantes', '0', '0', '1', '0', '0', '0', '1', '2']);
      expect(dialogo().textContent).not.toContain('Ademais');
      expect(el.querySelector('app-resumen-camisetas p.suave')).toBeNull();
    });

    it('abrir y cerrar no hace peticiones', () => {
      cargarC();
      abrir();
      dialogo().querySelector<HTMLButtonElement>('.pie button')!.click();
      refrescar();
      expect(dialogo().hasAttribute('open')).toBe(false);
      httpMock.verify();
    });
  });
});
