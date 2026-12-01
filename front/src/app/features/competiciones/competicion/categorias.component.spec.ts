import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CompeticionDetalle } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { detallePrueba } from '../../../testing/datos-prueba';
import { CategoriasComponent } from './categorias.component';

describe('CategoriasComponent', () => {
  let fixture: ComponentFixture<CategoriasComponent>;
  let httpMock: HttpTestingController;
  let el: HTMLElement;
  let emitidos: CompeticionDetalle[];
  let rechazados: string[][];

  function crear(individual = false, detalle = detallePrueba()) {
    fixture = TestBed.createComponent(CategoriasComponent);
    fixture.componentRef.setInput('detalle', detalle);
    fixture.componentRef.setInput('individual', individual);
    emitidos = [];
    rechazados = [];
    fixture.componentInstance.actualizado.subscribe((d) => emitidos.push(d));
    fixture.componentInstance.rechazado.subscribe((c) => rechazados.push(c));
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const escribir = (input: HTMLInputElement, valor: string) => {
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  };
  /** Dispara el evento submit del <form>, como hace el navegador al pulsar el botón. */
  const enviar = (form: HTMLFormElement) => {
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };
  const formNueva = () => el.querySelector<HTMLFormElement>('form.nueva')!;
  const botonAria = (prefijo: string, nombre: string) =>
    el.querySelector<HTMLButtonElement>(`button[aria-label="${prefijo} ${nombre}"]`)!;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('anadir: el submit hace POST, emite la categoria nueva y limpia el campo', () => {
    crear();
    const campo = formNueva().querySelector('input')!;
    escribir(campo, 'Mixta');
    enviar(formNueva());

    const req = httpMock.expectOne('/api/competiciones/1/categorias');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ nombre: 'Mixta' });
    req.flush({ id: 12, nombre: 'Mixta' });
    fixture.detectChanges();

    expect(emitidos.length).toBe(1);
    expect(emitidos[0].categorias.map((c) => c.nombre)).toEqual(['Masculina', 'Femenina', 'Mixta']);
    expect(campo.value).toBe('');
  });

  it('renombrar: el submit de la edicion hace PUT y emite', () => {
    crear();
    botonAria(GL['config.categorias.renomear'], 'Masculina').click();
    fixture.detectChanges();
    const campo = el.querySelector<HTMLInputElement>('form.edicion input')!;
    expect(campo.value).toBe('Masculina');
    escribir(campo, 'Masculino');
    enviar(el.querySelector<HTMLFormElement>('form.edicion')!);

    const req = httpMock.expectOne('/api/competiciones/1/categorias/10');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ nombre: 'Masculino' });
    req.flush({ id: 10, nombre: 'Masculino' });
    fixture.detectChanges();

    expect(emitidos[0].categorias.map((c) => c.nombre)).toEqual(['Masculino', 'Femenina']);
    expect(el.querySelector('form.edicion')).toBeNull();
  });

  it('eliminar: hace DELETE y emite sin esa categoria', () => {
    crear();
    botonAria(GL['config.categorias.eliminar'], 'Femenina').click();
    const req = httpMock.expectOne('/api/competiciones/1/categorias/11');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(emitidos[0].categorias.map((c) => c.nombre)).toEqual(['Masculina']);
  });

  it('CATEGORIA_DUPLICADA se muestra y se conserva lo escrito', () => {
    crear();
    const campo = formNueva().querySelector('input')!;
    escribir(campo, 'mixta');
    enviar(formNueva());
    httpMock
      .expectOne('/api/competiciones/1/categorias')
      .flush({ codigos: ['CATEGORIA_DUPLICADA'] }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el.textContent).toContain(GL['erro.CATEGORIA_DUPLICADA']);
    expect(campo.value).toBe('mixta');
    expect(emitidos.length).toBe(0);
  });

  it('CATEGORIA_CON_EQUIPOS es un codigo de datos: se pinta y no se emite como rechazo', () => {
    crear();
    botonAria(GL['config.categorias.eliminar'], 'Femenina').click();
    httpMock
      .expectOne('/api/competiciones/1/categorias/11')
      .flush({ codigos: ['CATEGORIA_CON_EQUIPOS'] }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['erro.CATEGORIA_CON_EQUIPOS']);
    expect(rechazados.length).toBe(0);
  });

  it('con una sola categoria, su boton de eliminar esta activo (RF4: lo decide el servidor)', () => {
    crear(false, detallePrueba('INSCRIPCION_ABIERTA', { categorias: [{ id: 12, nombre: 'Mixta' }] }));
    expect(botonAria(GL['config.categorias.eliminar'], 'Mixta').disabled).toBe(false);
  });

  it('ULTIMA_CATEGORIA muestra su texto y la categoria sigue', () => {
    crear(false, detallePrueba('INSCRIPCION_ABIERTA', { categorias: [{ id: 12, nombre: 'Mixta' }] }));
    botonAria(GL['config.categorias.eliminar'], 'Mixta').click();
    httpMock
      .expectOne('/api/competiciones/1/categorias/12')
      .flush({ codigos: ['ULTIMA_CATEGORIA'] }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['erro.ULTIMA_CATEGORIA']);
    expect(el.textContent).toContain('Mixta');
    expect(emitidos.length).toBe(0);
    expect(rechazados.length).toBe(0);
  });

  it('con individual, CATEGORIA_CON_EQUIPOS dice "participantes"; sin individual, "equipos"', () => {
    for (const individual of [true, false]) {
      crear(individual);
      botonAria(GL['config.categorias.eliminar'], 'Femenina').click();
      httpMock
        .expectOne('/api/competiciones/1/categorias/11')
        .flush({ codigos: ['CATEGORIA_CON_EQUIPOS'] }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();
      expect(el.textContent).toContain(individual ? 'que ten participantes' : 'que ten equipos');
      fixture.destroy();
    }
  });

  it('CONFIGURACION_BLOQUEADA y COMPETICION_NO_ENCONTRADA se emiten en `rechazado` y no se pintan (RF13)', () => {
    for (const codigo of ['CONFIGURACION_BLOQUEADA', 'COMPETICION_NO_ENCONTRADA']) {
      crear();
      const campo = formNueva().querySelector('input')!;
      escribir(campo, 'Mixta');
      enviar(formNueva());
      httpMock
        .expectOne('/api/competiciones/1/categorias')
        .flush({ codigos: [codigo] }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();

      expect(rechazados).toEqual([[codigo]]);
      expect(el.querySelector('.errores')).toBeNull();
      expect(emitidos.length).toBe(0);
      fixture.destroy();
    }
  });
});
