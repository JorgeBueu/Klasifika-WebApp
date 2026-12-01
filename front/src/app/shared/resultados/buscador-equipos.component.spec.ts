import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EquipoBuscado } from '../../core/api/modelos';
import { GL } from '../../core/i18n/gl';
import { equiposBuscadosPrueba } from '../../testing/datos-prueba';
import { BuscadorEquiposComponent } from './buscador-equipos.component';

describe('BuscadorEquiposComponent', () => {
  let fixture: ComponentFixture<BuscadorEquiposComponent>;
  let el: HTMLElement;

  function pintar(equipos: EquipoBuscado[] | null) {
    fixture = TestBed.createComponent(BuscadorEquiposComponent);
    fixture.componentRef.setInput('equipos', equipos);
    fixture.componentRef.setInput('placeholder', GL['monitor.buscar']);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  it('lista cada equipo con su categoría y sus integrantes', () => {
    pintar(equiposBuscadosPrueba());
    const filas = Array.from(el.querySelectorAll('button.equipo'));
    expect(filas.length).toBe(2);
    const texto = filas[0].textContent!.replace(/\s+/g, ' ');
    expect(texto).toContain('Rocainómanas');
    expect(texto).toContain('Mixta');
    expect(texto).toContain('Marta, Lucía');
    expect(filas[1].textContent).toContain('Hugo');
  });

  it('el campo lleva la ayuda del padre y avisa de lo que se escribe', () => {
    pintar(equiposBuscadosPrueba());
    const textos: string[] = [];
    fixture.componentInstance.buscar.subscribe((t) => textos.push(t));
    const campo = el.querySelector('input')!;
    expect(campo.placeholder).toBe(GL['monitor.buscar']);
    campo.value = 'rocai';
    campo.dispatchEvent(new Event('input'));
    expect(textos).toEqual(['rocai']);
  });

  it('elegir un resultado emite ese equipo', () => {
    pintar(equiposBuscadosPrueba());
    const elegidos: EquipoBuscado[] = [];
    fixture.componentInstance.elegido.subscribe((e) => elegidos.push(e));
    (el.querySelectorAll('button.equipo')[0] as HTMLButtonElement).click();
    expect(elegidos.map((e) => e.equipoId)).toEqual([100]);
  });

  it('sin coincidencias muestra el aviso', () => {
    pintar([]);
    expect(el.textContent).toContain(GL['buscador.sen_resultados']);
    expect(el.querySelector('button.equipo')).toBeNull();
  });

  it('mientras carga muestra "Cargando"', () => {
    pintar(null);
    expect(el.textContent).toContain(GL['comun.cargando']);
  });

  it('una persona sola con el nombre del equipo (individual) no repite el nombre', () => {
    pintar([
      { equipoId: 5, equipoNombre: 'Lucía', categoriaNombre: 'Femenina', integrantes: [{ id: 50, nombre: 'Lucía' }] },
    ]);
    expect(el.querySelector('.integrantes')).toBeNull();
  });
});
