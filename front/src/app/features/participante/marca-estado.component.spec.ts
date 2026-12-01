import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstadoCompeticion } from '../../core/api/modelos';
import { MarcaEstadoComponent } from './marca-estado.component';

describe('MarcaEstadoComponent (RF10)', () => {
  let fixture: ComponentFixture<MarcaEstadoComponent>;

  const pintar = (estado: EstadoCompeticion) => {
    fixture.componentRef.setInput('estado', estado);
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).querySelector('.estado-competicion');
  };

  beforeEach(() => {
    fixture = TestBed.createComponent(MarcaEstadoComponent);
  });

  it('INSCRIPCION_ABIERTA: "Inscrición aberta" con la clase inscricion', () => {
    const marca = pintar('INSCRIPCION_ABIERTA')!;
    expect(marca.textContent!.trim()).toBe('Inscrición aberta');
    expect(marca.classList).toContain('inscricion');
  });

  it('FINALIZADA: "Finalizada" con la clase finalizada', () => {
    const marca = pintar('FINALIZADA')!;
    expect(marca.textContent!.trim()).toBe('Finalizada');
    expect(marca.classList).toContain('finalizada');
  });

  it('EN_CURSO y BORRADOR no pintan nada', () => {
    expect(pintar('EN_CURSO')).toBeNull();
    expect(pintar('BORRADOR')).toBeNull();
  });
});
