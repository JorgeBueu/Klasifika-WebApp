import { ComponentFixture, TestBed } from '@angular/core/testing';
import { BorradoDatos, CompeticionDetalle, EstadoCompeticion } from '../../../core/api/modelos';
import { detallePrueba } from '../../../testing/datos-prueba';
import { AvisoBorradoDatosComponent } from './aviso-borrado-datos.component';

describe('AvisoBorradoDatosComponent (spec 012, RF12, RF13, RF19)', () => {
  let fixture: ComponentFixture<AvisoBorradoDatosComponent>;

  const sinDatos: BorradoDatos = { ultimoDia: null, diaBorrado: null, atrasado: false, sinFinalizar: false };

  /** Pinta el componente; los textos esperados van escritos a mano, no leidos de GL. */
  function pintar(
    estado: EstadoCompeticion,
    borrado: Partial<BorradoDatos>,
    lugar: 'datos' | 'lista' = 'datos',
    cambios: Partial<CompeticionDetalle> = {},
  ): HTMLParagraphElement | null {
    fixture = TestBed.createComponent(AvisoBorradoDatosComponent);
    fixture.componentRef.setInput('detalle', detallePrueba(estado, { borradoDatos: { ...sinDatos, ...borrado }, ...cambios }));
    fixture.componentRef.setInput('lugar', lugar);
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).querySelector('p');
  }

  describe('FINALIZADA', () => {
    it('antes del borrado, con ultimo dia: lo dice con el dia en DD/MM/AAAA, en gris', () => {
      const p = pintar('FINALIZADA', { ultimoDia: '2027-06-27' })!;
      expect(p.textContent!.trim()).toBe('Os datos persoais eliminaranse ao rematar o 27/06/2027.');
      expect(p.classList.contains('aviso-atencion')).toBe(false);
      expect(p.getAttribute('role')).toBe('status');
    });

    it('sin ultimo dia (sin fecha_fin): "en breve"', () => {
      expect(pintar('FINALIZADA', {})!.textContent!.trim()).toBe('Os datos persoais eliminaranse en breve.');
    });

    it('atrasado: el aviso, con estilo de aviso, en lugar del texto previo', () => {
      const p = pintar('FINALIZADA', { ultimoDia: '2027-06-27', atrasado: true })!;
      expect(p.textContent!.trim()).toBe('A eliminación dos datos persoais está atrasada.');
      expect(p.classList.contains('aviso-atencion')).toBe(true);
    });

    it('ya borrado: "Datos persoais eliminados o ..." con el dia del borrado, en gris', () => {
      const p = pintar('FINALIZADA', { ultimoDia: '2027-06-27', diaBorrado: '2027-06-28' })!;
      expect(p.textContent!.trim()).toBe('Datos persoais eliminados o 28/06/2027.');
      expect(p.classList.contains('aviso-atencion')).toBe(false);
    });

    it('ya borrado gana al atrasado', () => {
      const p = pintar('FINALIZADA', { diaBorrado: '2027-06-28', atrasado: true })!;
      expect(p.textContent!.trim()).toBe('Datos persoais eliminados o 28/06/2027.');
    });

    it('sale igual en la cabecera de la lista (lugar "lista") y en individual', () => {
      expect(pintar('FINALIZADA', { ultimoDia: '2027-06-27' }, 'lista')!.textContent!.trim()).toBe(
        'Os datos persoais eliminaranse ao rematar o 27/06/2027.',
      );
      fixture.destroy();
      expect(
        pintar('FINALIZADA', { diaBorrado: '2027-06-28' }, 'lista', { personasPorEquipo: 1 })!.textContent!.trim(),
      ).toBe('Datos persoais eliminados o 28/06/2027.');
      fixture.destroy();
      expect(pintar('FINALIZADA', { atrasado: true }, 'lista')!.textContent!.trim()).toBe(
        'A eliminación dos datos persoais está atrasada.',
      );
    });
  });

  describe('sin finalizar (RF13, D29, D44)', () => {
    it('EN_CURSO con el indicador, en "Datos basicos": el texto de EN_CURSO, con estilo de aviso', () => {
      const p = pintar('EN_CURSO', { sinFinalizar: true })!;
      expect(p.textContent!.trim()).toBe(
        'Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.',
      );
      expect(p.classList.contains('aviso-atencion')).toBe(true);
    });

    it('INSCRIPCION_ABIERTA con el indicador: el texto de INSCRIPCION_ABIERTA', () => {
      expect(pintar('INSCRIPCION_ABIERTA', { sinFinalizar: true })!.textContent!.trim()).toBe(
        'Esta competición non está finalizada: os datos persoais non se eliminarán ata que a comeces e a finalices, ou a elimines.',
      );
    });

    it('en la cabecera de la lista (Parellas/Participantes) no sale nunca', () => {
      expect(pintar('EN_CURSO', { sinFinalizar: true }, 'lista')).toBeNull();
      fixture.destroy();
      expect(pintar('INSCRIPCION_ABIERTA', { sinFinalizar: true }, 'lista')).toBeNull();
    });

    it('sin el indicador, nada', () => {
      expect(pintar('EN_CURSO', {})).toBeNull();
      fixture.destroy();
      expect(pintar('INSCRIPCION_ABIERTA', {})).toBeNull();
    });
  });

  it('BORRADOR no dice nada, aunque llegue el indicador', () => {
    expect(pintar('BORRADOR', { sinFinalizar: true })).toBeNull();
  });

  it('FINALIZADA nunca usa el aviso de sin finalizar', () => {
    const p = pintar('FINALIZADA', { sinFinalizar: true })!;
    expect(p.textContent).not.toContain('non está finalizada');
  });
});
