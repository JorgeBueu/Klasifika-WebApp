import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CompeticionDetalle } from '../../../core/api/modelos';
import { hoyEnMadrid } from '../../../core/fecha/fecha-madrid';
import { GL } from '../../../core/i18n/gl';
import { detallePrueba } from '../../../testing/datos-prueba';
import { ErroresFormulario } from './competicion.util';
import { FormularioConfiguracionComponent } from './formulario-configuracion.component';

describe('FormularioConfiguracionComponent', () => {
  let fixture: ComponentFixture<FormularioConfiguracionComponent>;
  let el: HTMLElement;

  function crear(modo: 'borrador' | 'edicion' = 'borrador', detalle = detallePrueba()) {
    fixture = TestBed.createComponent(FormularioConfiguracionComponent);
    fixture.componentRef.setInput('detalle', detalle);
    fixture.componentRef.setInput('modo', modo);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const campo = (id: string) => el.querySelector<HTMLInputElement | HTMLSelectElement>('#' + id)!;
  const escribir = (id: string, valor: string) => {
    const c = campo(id);
    c.value = valor;
    c.dispatchEvent(new Event('input'));
  };
  /** Elige la opcion n (1 a 5) de un <select> de niveles, como haria quien lo usa. */
  const elegir = (id: string, n: number) => {
    const c = campo(id) as HTMLSelectElement;
    c.selectedIndex = n - 1;
    c.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  };
  const etiqueta = (clave: string) => el.querySelector(`label[for="puntos-${clave}"]`)?.textContent?.trim() ?? null;
  const error = (nombreCampo: string) =>
    el.querySelector(`[data-campo="${nombreCampo}"]`)?.textContent?.trim() ?? null;

  afterEach(() => vi.useRealTimers());

  it('se rellena con el detalle guardado', () => {
    crear();
    expect(campo('f-nombre').value).toBe('San Granito 2027');
    expect(campo('f-fecha').value).toBe('2027-06-19');
    expect((campo('f-modalidad') as HTMLSelectElement).selectedOptions[0].textContent).toContain(
      GL['modalidade.2'],
    );
    expect(campo('f-bloques').value).toBe('16');
    expect(campo('f-vias').value).toBe('10');
    expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('10');
    expect(campo('puntos-VIA_ZONA_3').value).toBe('20');
  });

  it('muestra 3 + 4 niveles con sus nombres generados', () => {
    crear();
    expect(el.querySelectorAll('input.puntos').length).toBe(7);
    expect(['BLOQUE_INTENTO_1', 'BLOQUE_INTENTO_2', 'BLOQUE_INTENTO_3'].map(etiqueta)).toEqual([
      '1.º intento',
      '2.º intento',
      '3.º intento ou máis',
    ]);
    expect(['VIA_ZONA_1', 'VIA_ZONA_2', 'VIA_ZONA_3', 'VIA_SIN_ZONA'].map(etiqueta)).toEqual([
      'Zona 1',
      'Zona 2',
      'Zona 3',
      'Sen zona',
    ]);
    expect(campo('f-intentos').value).toBeTruthy();
    expect(etiqueta('BLOQUE_INTENTO_4')).toBeNull();
  });

  it('subir a 5 intentos muestra al momento los 5 niveles, con 0 en los nuevos y sin ninguna peticion', () => {
    crear();
    elegir('f-intentos', 5);
    expect([1, 2, 3, 4, 5].map((k) => etiqueta(`BLOQUE_INTENTO_${k}`))).toEqual([
      '1.º intento',
      '2.º intento',
      '3.º intento',
      '4.º intento',
      '5.º intento ou máis',
    ]);
    expect([1, 2, 3, 4, 5].map((k) => campo(`puntos-BLOQUE_INTENTO_${k}`).value)).toEqual(['10', '8', '5', '0', '0']);
    expect(el.querySelectorAll('input.puntos').length).toBe(9);
  });

  it('bajar a 3 y volver a 5 recupera el 4.º y el 5.º; mientras hay 3, el 3.º es "ou máis"', () => {
    crear();
    elegir('f-intentos', 5);
    escribir('puntos-BLOQUE_INTENTO_4', '40');
    escribir('puntos-BLOQUE_INTENTO_5', '20');
    elegir('f-intentos', 3);
    expect(etiqueta('BLOQUE_INTENTO_3')).toBe('3.º intento ou máis');
    expect(etiqueta('BLOQUE_INTENTO_4')).toBeNull();
    elegir('f-intentos', 5);
    expect(campo('puntos-BLOQUE_INTENTO_4').value).toBe('40');
    expect(campo('puntos-BLOQUE_INTENTO_5').value).toBe('20');
  });

  it('"Sen zona" conserva su valor al subir a 5 zonas y al bajar a 1, siempre al final', () => {
    crear('borrador', detallePrueba('BORRADOR', {
      puntuaciones: detallePrueba().puntuaciones.map((p) =>
        p.etiqueta === 'VIA_SIN_ZONA' ? { ...p, puntos: 2 } : p,
      ),
    }));
    const ultimaVia = () => {
      const ids = Array.from(el.querySelectorAll<HTMLInputElement>('.nivel.via input')).map((i) => i.id);
      return ids[ids.length - 1];
    };
    elegir('f-zonas', 5);
    expect(campo('puntos-VIA_SIN_ZONA').value).toBe('2');
    expect(ultimaVia()).toBe('puntos-VIA_SIN_ZONA');
    expect(el.querySelectorAll('.nivel.via').length).toBe(6);
    elegir('f-zonas', 1);
    expect(campo('puntos-VIA_SIN_ZONA').value).toBe('2');
    expect(ultimaVia()).toBe('puntos-VIA_SIN_ZONA');
    expect(el.querySelectorAll('.nivel.via').length).toBe(2);
  });

  it('con 1 intento el unico nivel es "Top (calquera intento)"', () => {
    crear();
    elegir('f-intentos', 1);
    expect(etiqueta('BLOQUE_INTENTO_1')).toBe('Top (calquera intento)');
  });

  it('al pasar de 1 a 2 intentos, "1.º intento" conserva su valor y "2.º intento ou máis" empieza en 0', () => {
    crear('borrador', detallePrueba('BORRADOR', {
      numIntentos: 1,
      puntuaciones: [{ tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10, orden: 1 }],
    }));
    escribir('puntos-BLOQUE_INTENTO_1', '12');
    elegir('f-intentos', 2);
    expect(etiqueta('BLOQUE_INTENTO_1')).toBe('1.º intento');
    expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('12');
    expect(etiqueta('BLOQUE_INTENTO_2')).toBe('2.º intento ou máis');
    expect(campo('puntos-BLOQUE_INTENTO_2').value).toBe('0');
  });

  it('la ayuda de "Intentos que puntúan" se ve con 1, 3 y 5 intentos y esta enlazada al select', () => {
    crear();
    for (const n of [1, 3, 5]) {
      elegir('f-intentos', n);
      expect(el.querySelector('p.axuda#axuda-intentos[data-axuda="intentos"]')?.textContent?.trim()).toBe(
        GL['config.niveis.intentos.axuda'],
      );
    }
    expect(campo('f-intentos').getAttribute('aria-describedby')).toBe('axuda-intentos');
  });

  it('la ayuda tambien se ve en edicion con inscripciones', () => {
    crear('edicion', detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: true }));
    expect(el.querySelector('#axuda-intentos')?.textContent?.trim()).toBe(GL['config.niveis.intentos.axuda']);
  });

  it('valores() devuelve numIntentos, numZonas y solo las claves visibles de puntos', () => {
    crear();
    elegir('f-intentos', 5);
    escribir('puntos-BLOQUE_INTENTO_4', '40');
    escribir('puntos-BLOQUE_INTENTO_5', '20');
    elegir('f-intentos', 3);
    elegir('f-zonas', 2);
    const v = fixture.componentInstance.valores();
    expect(v.numIntentos).toBe(3);
    expect(v.numZonas).toBe(2);
    expect(Object.keys(v.puntos)).toEqual([
      'BLOQUE_INTENTO_1',
      'BLOQUE_INTENTO_2',
      'BLOQUE_INTENTO_3',
      'VIA_ZONA_1',
      'VIA_ZONA_2',
      'VIA_SIN_ZONA',
    ]);
  });

  it('con errores de datos se conservan los puntos recordados (RF17)', () => {
    crear();
    elegir('f-intentos', 5);
    escribir('puntos-BLOQUE_INTENTO_4', '40');
    elegir('f-intentos', 3);
    fixture.componentRef.setInput('errores', {
      codigos: ['NUMERO_PRUEBAS_EXCEDE_MAXIMO'],
      campos: { numVias: 'NUMERO_PRUEBAS_EXCEDE_MAXIMO' },
    } satisfies ErroresFormulario);
    fixture.detectChanges();
    elegir('f-intentos', 5);
    expect(campo('puntos-BLOQUE_INTENTO_4').value).toBe('40');
  });

  it('tras un guardado aceptado (version nueva) los niveles ocultos vuelven a 0', () => {
    crear();
    elegir('f-intentos', 5);
    escribir('puntos-BLOQUE_INTENTO_4', '40');
    elegir('f-intentos', 3);
    fixture.componentRef.setInput('detalle', detallePrueba('BORRADOR', { version: 4 }));
    fixture.detectChanges();
    elegir('f-intentos', 5);
    expect(campo('puntos-BLOQUE_INTENTO_4').value).toBe('0');
    expect(campo('puntos-BLOQUE_INTENTO_5').value).toBe('0');
  });

  it('subir reinicio (descartar ao saír) tambien devuelve los niveles ocultos a 0', () => {
    crear();
    elegir('f-intentos', 5);
    escribir('puntos-BLOQUE_INTENTO_4', '40');
    elegir('f-intentos', 3);
    fixture.componentRef.setInput('reinicio', 1);
    fixture.detectChanges();
    elegir('f-intentos', 5);
    expect(campo('puntos-BLOQUE_INTENTO_4').value).toBe('0');
  });

  it('los errores de numIntentos y numZonas salen junto a su selector', () => {
    crear();
    fixture.componentRef.setInput('errores', {
      codigos: ['NUMERO_NIVELES_INVALIDO'],
      campos: { numIntentos: 'NUMERO_NIVELES_INVALIDO', numZonas: 'NUMERO_NIVELES_INVALIDO' },
    } satisfies ErroresFormulario);
    fixture.detectChanges();
    expect(error('numIntentos')).toBe(GL['erro.NUMERO_NIVELES_INVALIDO']);
    expect(error('numZonas')).toBe(GL['erro.NUMERO_NIVELES_INVALIDO']);
    expect(el.querySelector('#f-intentos')!.parentElement!.contains(el.querySelector('[data-campo="numIntentos"]'))).toBe(true);
    // Tiene campo: no se repite debajo del formulario.
    expect(el.querySelectorAll('.errores').length).toBe(0);
  });

  it('modalidad: en edicion con hayInscripciones el selector esta desactivado, con su valor y el aviso', () => {
    crear('edicion', detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: true }));
    const sel = campo('f-modalidad') as HTMLSelectElement;
    expect(sel.disabled).toBe(true);
    expect(sel.selectedOptions[0].textContent).toContain(GL['modalidade.2']);
    expect(el.textContent).toContain(GL['config.modalidade.bloqueada']);
    expect(fixture.componentInstance.valores().personasPorEquipo).toBe(2);
  });

  it('modalidad: con hayInscripciones false esta activo; en borrador siempre activo', () => {
    crear('edicion', detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: false }));
    expect((campo('f-modalidad') as HTMLSelectElement).disabled).toBe(false);
    expect(el.textContent).not.toContain(GL['config.modalidade.bloqueada']);
    crear('borrador', detallePrueba('BORRADOR', { hayInscripciones: true }));
    expect((campo('f-modalidad') as HTMLSelectElement).disabled).toBe(false);
  });

  it('modalidad: si hayInscripciones pasa de true a false con un detalle nuevo, el selector se activa', () => {
    crear('edicion', detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: true }));
    fixture.componentRef.setInput('detalle', detallePrueba('INSCRIPCION_ABIERTA', { hayInscripciones: false }));
    fixture.detectChanges();
    expect((campo('f-modalidad') as HTMLSelectElement).disabled).toBe(false);
  });

  describe('categorias dentro del formulario (RF3)', () => {
    @Component({
      imports: [FormularioConfiguracionComponent],
      template: `<app-formulario-configuracion [detalle]="detalle()" modo="borrador">
        <p categorias id="proyectado">Categorias aqui</p>
      </app-formulario-configuracion>`,
    })
    class Anfitrion {
      readonly detalle = signal<CompeticionDetalle>(detallePrueba('BORRADOR', { categorias: [] }));
    }

    let anfitrion: ComponentFixture<Anfitrion>;

    beforeEach(() => {
      anfitrion = TestBed.createComponent(Anfitrion);
      anfitrion.detectChanges();
      el = anfitrion.nativeElement;
    });

    it('sin categorias no hay aviso ni botones: eso es del paso 2 y de los botones del contenedor', () => {
      expect(el.querySelector('[data-aviso="sen-categorias"]')).toBeNull();
      expect(el.textContent).not.toContain(GL['config.categorias.aviso']);
      expect(el.querySelector('button')).toBeNull();
    });

    it('con una categoria y la misma version lo escrito se conserva', () => {
      escribir('f-nombre', 'Proba Bonobo');
      anfitrion.componentInstance.detalle.update((d) => ({ ...d, categorias: [{ id: 12, nombre: 'Mixta' }] }));
      anfitrion.detectChanges();
      expect(campo('f-nombre').value).toBe('Proba Bonobo');
    });

    it('el contenido proyectado [categorias] aparece dentro del formulario', () => {
      const proyectado = el.querySelector('#proyectado')!;
      expect(proyectado).not.toBeNull();
      expect(el.querySelector('section')!.contains(proyectado)).toBe(true);
      expect(el.querySelector('form')).toBeNull();
    });
  });

  it('el min de la fecha es el "hoy" de Madrid, aunque el dispositivo este en otra zona (RF9)', () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-11-12T23:30:00Z')); // en Madrid ya es el 13/11
    crear();
    expect(campo('f-fecha').getAttribute('min')).toBe('2026-11-13');
    expect(hoyEnMadrid()).toBe('2026-11-13');
  });

  it('si la pantalla sigue abierta tras la medianoche de Madrid, el min pasa al dia nuevo', () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-11-12T22:50:00Z')); // 23:50 del 12/11 en Madrid
    crear();
    expect(campo('f-fecha').getAttribute('min')).toBe('2026-11-12');
    vi.setSystemTime(new Date('2026-11-12T23:10:00Z')); // 00:10 del 13/11 en Madrid
    campo('f-fecha').dispatchEvent(new Event('focus')); // el organizador va a elegir la fecha
    fixture.detectChanges();
    expect(campo('f-fecha').getAttribute('min')).toBe('2026-11-13');
  });

  it('una fecha guardada ya pasada se sigue mostrando (RF9)', () => {
    crear('edicion', detallePrueba('INSCRIPCION_ABIERTA', { fechaEvento: '2020-01-01' }));
    expect(campo('f-fecha').value).toBe('2020-01-01');
  });

  it('no hay ningun boton, ni en modo borrador ni en edicion (los botones del final son del contenedor)', () => {
    crear('borrador');
    expect(el.querySelector('button')).toBeNull();
    crear('edicion', detallePrueba('INSCRIPCION_ABIERTA'));
    expect(el.querySelector('button')).toBeNull();
  });

  it('valores() devuelve todo lo escrito, sin la version', () => {
    crear('borrador');
    escribir('puntos-BLOQUE_INTENTO_1', '12');
    expect(fixture.componentInstance.valores()).toEqual({
      nombre: 'San Granito 2027',
      fechaEvento: '2027-06-19',
      personasPorEquipo: 2,
      numBloques: 16,
      numVias: 10,
      numIntentos: 3,
      numZonas: 3,
      puntos: {
        BLOQUE_INTENTO_1: 12,
        BLOQUE_INTENTO_2: 8,
        BLOQUE_INTENTO_3: 5,
        VIA_ZONA_1: 5,
        VIA_ZONA_2: 10,
        VIA_ZONA_3: 20,
        VIA_SIN_ZONA: 0,
      },
    });
  });

  it('los valores vacios se emiten como null', () => {
    crear('borrador');
    escribir('f-nombre', '');
    escribir('f-fecha', '');
    escribir('f-bloques', '');
    escribir('puntos-VIA_ZONA_2', '');

    const v = fixture.componentInstance.valores();
    expect(v.nombre).toBeNull();
    expect(v.fechaEvento).toBeNull();
    expect(v.numBloques).toBeNull();
    expect(v.puntos['VIA_ZONA_2']).toBeNull();
    expect(v.numVias).toBe(10);
  });

  it('con errores muestra cada mensaje junto a su campo y conserva lo escrito (RF11, RF13)', () => {
    crear('borrador');
    escribir('f-vias', '51');
    escribir('puntos-BLOQUE_INTENTO_1', '-5');
    const errores: ErroresFormulario = {
      codigos: ['NUMERO_PRUEBAS_EXCEDE_MAXIMO', 'PUNTOS_INVALIDOS', 'FECHA_EVENTO_PASADA'],
      campos: {
        numVias: 'NUMERO_PRUEBAS_EXCEDE_MAXIMO',
        puntos: 'PUNTOS_INVALIDOS',
        fechaEvento: 'FECHA_EVENTO_PASADA',
      },
    };
    fixture.componentRef.setInput('errores', errores);
    fixture.detectChanges();

    expect(error('numVias')).toBe(GL['erro.NUMERO_PRUEBAS_EXCEDE_MAXIMO']);
    expect(error('puntos')).toBe(GL['erro.PUNTOS_INVALIDOS']);
    expect(error('fechaEvento')).toBe(GL['erro.FECHA_EVENTO_PASADA']);
    expect(error('nombre')).toBeNull();
    expect(campo('f-vias').value).toBe('51');
    expect(campo('puntos-BLOQUE_INTENTO_1').value).toBe('-5');
  });

  it('un codigo sin campo se muestra debajo del formulario', () => {
    crear('borrador');
    fixture.componentRef.setInput('errores', { codigos: ['PETICION_INVALIDA'], campos: {} });
    fixture.detectChanges();
    expect(el.textContent).toContain(GL['erro.PETICION_INVALIDA']);
  });

  it('un detalle con otras categorias y la misma version no pisa lo escrito (caso "Mixta")', () => {
    crear('borrador');
    escribir('f-nombre', 'Proba Bonobo');
    const base = detallePrueba();
    fixture.componentRef.setInput('detalle', {
      ...base,
      categorias: [...base.categorias, { id: 12, nombre: 'Mixta' }],
    });
    fixture.detectChanges();
    expect(campo('f-nombre').value).toBe('Proba Bonobo');
  });

  it('un detalle con otra version vuelve a rellenar el formulario', () => {
    crear('borrador');
    escribir('f-nombre', 'Proba Bonobo');
    fixture.componentRef.setInput('detalle', detallePrueba('BORRADOR', { version: 4, nombre: 'Otro nome' }));
    fixture.detectChanges();
    expect(campo('f-nombre').value).toBe('Otro nome');
  });

  it('subir reinicio vuelve a los valores guardados aunque la version sea la misma', () => {
    crear('borrador');
    escribir('f-nombre', 'Proba Bonobo');
    escribir('puntos-VIA_ZONA_1', '99');
    fixture.componentRef.setInput('reinicio', 1);
    fixture.detectChanges();
    expect(campo('f-nombre').value).toBe('San Granito 2027');
    expect(campo('puntos-VIA_ZONA_1').value).toBe('5');
  });

  it('haiCambios detecta lo escrito y no lo guardado', () => {
    crear('borrador');
    expect(fixture.componentInstance.haiCambios()).toBe(false);
    escribir('puntos-BLOQUE_INTENTO_1', '12');
    expect(fixture.componentInstance.haiCambios()).toBe(true);
  });
});
