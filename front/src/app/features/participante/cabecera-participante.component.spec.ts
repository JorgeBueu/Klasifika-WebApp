import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SesionParticipanteService } from '../../core/participante/sesion-participante.service';
import { bienvenidaIndividualPrueba, bienvenidaPrueba } from '../../testing/datos-prueba';
import { CabeceraParticipanteComponent } from './cabecera-participante.component';

describe('CabeceraParticipanteComponent (RF42)', () => {
  let fixture: ComponentFixture<CabeceraParticipanteComponent>;
  let sesion: SesionParticipanteService;

  const texto = () => (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ').trim();
  const el = (sel: string) => (fixture.nativeElement as HTMLElement).querySelector(sel);
  const entrada = (nombre: string, equipoNombre: string) => ({
    debeElegirPin: false,
    tokenSesion: 'tok',
    participante: bienvenidaPrueba({ nombre, equipoNombre }),
  });

  beforeEach(() => {
    localStorage.clear();
    sesion = TestBed.inject(SesionParticipanteService);
    fixture = TestBed.createComponent(CabeceraParticipanteComponent);
    fixture.detectChanges();
  });

  it('sin sesion no pinta nada', () => {
    expect(texto()).toBe('');
  });

  it('con sesion muestra el nombre y, aparte, la etiqueta del equipo (RF8)', () => {
    sesion.guardar(entrada('Lucía', 'Rocainómanas'));
    fixture.detectChanges();
    expect(el('.nome')!.textContent!.trim()).toBe('Lucía');
    expect(el('.equipo')!.textContent!.trim()).toBe('Rocainómanas');
  });

  it('no lleva marca de estado en ningun caso (RF8, RF10)', () => {
    sesion.guardar(entrada('Lucía', 'Rocainómanas'));
    fixture.detectChanges();
    expect(texto()).not.toContain('En curso');
    expect(el('.estado-competicion')).toBeNull();
  });

  it('en individual muestra el nombre en .nome y la competición en la etiqueta .equipo (RF8)', () => {
    sesion.guardar({ debeElegirPin: false, tokenSesion: 'tok', participante: bienvenidaIndividualPrueba() });
    fixture.detectChanges();
    expect(el('.nome')!.textContent!.trim()).toBe('Lucía');
    expect(el('.equipo')!.textContent!.trim()).toBe('Bloque de iniciación');
  });

  it('una sesion antigua sin "individual" muestra el equipo', () => {
    localStorage.setItem(
      'klasifika.participante',
      JSON.stringify({ token: 'tok', participanteId: 1000, equipoId: 100, nombre: 'Lucía', equipoNombre: 'Rocainómanas' }),
    );
    TestBed.resetTestingModule();
    fixture = TestBed.createComponent(CabeceraParticipanteComponent);
    fixture.detectChanges();
    expect(el('.equipo')!.textContent!.trim()).toBe('Rocainómanas');
  });

  it('cambia sola al guardar otra sesion y al actualizar los datos', () => {
    sesion.guardar(entrada('Lucía', 'Rocainómanas'));
    fixture.detectChanges();
    sesion.guardar(entrada('Iago', 'Croquis'));
    fixture.detectChanges();
    expect(el('.nome')!.textContent!.trim()).toBe('Iago');
    expect(el('.equipo')!.textContent!.trim()).toBe('Croquis');

    sesion.actualizarDatos(bienvenidaPrueba({ nombre: 'Iago R.', equipoNombre: 'Croquis Bueu' }));
    fixture.detectChanges();
    expect(el('.nome')!.textContent!.trim()).toBe('Iago R.');
    expect(el('.equipo')!.textContent!.trim()).toBe('Croquis Bueu');
  });

  it('desaparece al borrar la sesion', () => {
    sesion.guardar(entrada('Lucía', 'Rocainómanas'));
    fixture.detectChanges();
    sesion.borrar();
    fixture.detectChanges();
    expect(texto()).toBe('');
  });
});
