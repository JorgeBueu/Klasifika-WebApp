import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CompeticionDetalle } from '../../../core/api/modelos';
import { GL } from '../../../core/i18n/gl';
import { detallePrueba } from '../../../testing/datos-prueba';
import { ResumenConfiguracionComponent } from './resumen-configuracion.component';

describe('ResumenConfiguracionComponent (RF17)', () => {
  let fixture: ComponentFixture<ResumenConfiguracionComponent>;

  function crear(detalle: CompeticionDetalle): string {
    fixture = TestBed.createComponent(ResumenConfiguracionComponent);
    fixture.componentRef.setInput('detalle', detalle);
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
  }

  it('muestra nombre, fecha dd/mm/aaaa, modalidad, pruebas, puntos con nombre traducido y categorias', () => {
    const t = crear(detallePrueba('INSCRIPCION_ABIERTA'));
    expect(t).toContain('San Granito 2027');
    expect(t).toContain('19/06/2027');
    expect(t).toContain(GL['modalidade.2']);
    expect(t).toContain('16');
    expect(t).toContain('10');
    expect(t).toContain('1.º intento: 10 · 2.º intento: 8 · 3.º intento ou máis: 5');
    expect(t).toContain('Zona 1: 5 · Zona 2: 10');
    expect(t).toContain('Sen zona: 0');
    expect(t).toContain('Masculina, Femenina');
    expect(t).not.toContain(GL['resumo.sen_categorias']);
  });

  it('no usa campos de formulario', () => {
    crear(detallePrueba('INSCRIPCION_ABIERTA'));
    expect(fixture.nativeElement.querySelector('input, select, button')).toBeNull();
  });

  it('con 0 vias no aparecen los niveles de vias', () => {
    const t = crear(detallePrueba('INSCRIPCION_ABIERTA', { numVias: 0 }));
    expect(t).toContain('1.º intento');
    expect(t).not.toContain('Zona 1');
    expect(t).not.toContain(GL['resumo.puntos_vias']);
  });

  it('con 0 bloques no aparecen los niveles de bloques', () => {
    const t = crear(detallePrueba('INSCRIPCION_ABIERTA', { numBloques: 0 }));
    expect(t).not.toContain('1.º intento');
    expect(t).not.toContain(GL['resumo.puntos_bloques']);
    expect(t).toContain('Zona 1');
  });

  it('con 5 intentos: "1.º intento: 10 · … · 5.º intento ou máis: 2" y el 3.º sin "ou máis"', () => {
    const t = crear(
      detallePrueba('INSCRIPCION_ABIERTA', {
        numIntentos: 5,
        puntuaciones: [10, 8, 6, 4, 2].map((p, i) => ({
          tipoPrueba: 'BLOQUE',
          etiqueta: `BLOQUE_INTENTO_${i + 1}`,
          puntos: p,
          orden: i + 1,
        })),
      }),
    );
    expect(t).toContain('1.º intento: 10 · 2.º intento: 8 · 3.º intento: 6 · 4.º intento: 4 · 5.º intento ou máis: 2');
    expect(t).not.toContain('3.º intento ou máis');
  });

  it('con 1 intento: "Top (calquera intento): 10"', () => {
    const t = crear(
      detallePrueba('INSCRIPCION_ABIERTA', {
        numIntentos: 1,
        puntuaciones: [{ tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10, orden: 1 }],
      }),
    );
    expect(t).toContain('Top (calquera intento): 10');
    expect(t).not.toContain('1.º intento ou máis');
  });

  it('sin categorias muestra "Sen categorías"', () => {
    const t = crear(detallePrueba('INSCRIPCION_ABIERTA', { categorias: [] }));
    expect(t).toContain('Sen categorías');
  });

  it('en INSCRIPCION_ABIERTA no hay fechas de inicio ni de fin', () => {
    const t = crear(detallePrueba('INSCRIPCION_ABIERTA'));
    expect(t).not.toContain(GL['resumo.inicio']);
    expect(t).not.toContain(GL['resumo.fin']);
  });

  it('en EN_CURSO muestra el inicio en hora de Madrid y no el fin', () => {
    const t = crear(detallePrueba('EN_CURSO', { fechaInicio: '2027-06-19T08:00:00Z' }));
    expect(t).toContain(GL['resumo.inicio']);
    expect(t).toContain('19/06/2027 10:00');
    expect(t).not.toContain(GL['resumo.fin']);
  });

  it('en FINALIZADA muestra inicio y fin en hora de Madrid', () => {
    const t = crear(
      detallePrueba('FINALIZADA', {
        fechaInicio: '2027-06-19T08:00:00Z',
        fechaFin: '2027-06-19T17:30:00Z',
      }),
    );
    expect(t).toContain('19/06/2027 10:00');
    expect(t).toContain(GL['resumo.fin']);
    expect(t).toContain('19/06/2027 19:30');
  });
});
