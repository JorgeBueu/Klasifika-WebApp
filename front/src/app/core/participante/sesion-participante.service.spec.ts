import { TestBed } from '@angular/core/testing';
import { bienvenidaIndividualPrueba, bienvenidaPrueba } from '../../testing/datos-prueba';
import { SesionParticipanteService } from './sesion-participante.service';

const CLAVE = 'klasifika.participante';

describe('SesionParticipanteService', () => {
  beforeEach(() => localStorage.clear());

  const crear = () => TestBed.inject(SesionParticipanteService);
  const entrada = (token: string, nombre: string, equipo: string, equipoId = 100) => ({
    debeElegirPin: false,
    tokenSesion: token,
    participante: bienvenidaPrueba({ nombre, equipoNombre: equipo, equipoId }),
  });

  it('sin nada guardado no hay sesion', () => {
    const s = crear();
    expect(s.sesion()).toBeNull();
    expect(s.tieneSesion()).toBe(false);
  });

  it('guardar deja la sesion en el signal y en su propia clave de localStorage', () => {
    const s = crear();
    s.guardar(entrada('tok-1', 'Lucía', 'Rocainómanas'));
    expect(s.tieneSesion()).toBe(true);
    expect(s.sesion()).toEqual({
      token: 'tok-1',
      participanteId: 1000,
      equipoId: 100,
      nombre: 'Lucía',
      equipoNombre: 'Rocainómanas',
      competicionNombre: 'San Granito 2027',
      individual: false,
    });
    expect(JSON.parse(localStorage.getItem(CLAVE)!).token).toBe('tok-1');
    // La del organizador es otra clave: no se toca.
    expect(localStorage.getItem('klasifika.token')).toBeNull();
  });

  it('guardar sustituye la sesion anterior (una sola por dispositivo, RF28)', () => {
    const s = crear();
    s.guardar(entrada('tok-1', 'Lucía', 'Rocainómanas'));
    s.guardar(entrada('tok-2', 'Iago', 'Croquis', 101));
    expect(s.sesion()?.token).toBe('tok-2');
    expect(s.sesion()?.nombre).toBe('Iago');
    expect(JSON.parse(localStorage.getItem(CLAVE)!).token).toBe('tok-2');
  });

  it('actualizarDatos refresca nombre y equipo y conserva el token (RF42)', () => {
    const s = crear();
    s.guardar(entrada('tok-1', 'Lucía', 'Rocainómanas'));
    s.actualizarDatos(bienvenidaPrueba({ nombre: 'Lucía R.', equipoNombre: 'Rocainómanas 2' }));
    expect(s.sesion()?.nombre).toBe('Lucía R.');
    expect(s.sesion()?.equipoNombre).toBe('Rocainómanas 2');
    expect(s.sesion()?.token).toBe('tok-1');
    expect(JSON.parse(localStorage.getItem(CLAVE)!).nombre).toBe('Lucía R.');
  });

  it('guardar y actualizarDatos recuerdan la competicion y si es individual (spec 004)', () => {
    const s = crear();
    s.guardar({ debeElegirPin: false, tokenSesion: 'tok', participante: bienvenidaIndividualPrueba() });
    expect(s.sesion()?.individual).toBe(true);
    expect(s.sesion()?.competicionNombre).toBe('Bloque de iniciación');
    s.actualizarDatos(bienvenidaPrueba({ competicionNombre: 'San Granito 2027' }));
    expect(s.sesion()?.individual).toBe(false);
    expect(s.sesion()?.competicionNombre).toBe('San Granito 2027');
    expect(JSON.parse(localStorage.getItem(CLAVE)!).individual).toBe(false);
  });

  it('actualizarDatos sin sesion no inventa ninguna', () => {
    const s = crear();
    s.actualizarDatos(bienvenidaPrueba());
    expect(s.sesion()).toBeNull();
    expect(localStorage.getItem(CLAVE)).toBeNull();
  });

  it('borrar quita la sesion del signal y de localStorage', () => {
    const s = crear();
    s.guardar(entrada('tok-1', 'Lucía', 'Rocainómanas'));
    s.borrar();
    expect(s.sesion()).toBeNull();
    expect(s.tieneSesion()).toBe(false);
    expect(localStorage.getItem(CLAVE)).toBeNull();
  });

  it('al crearse lee lo que ya estaba guardado', () => {
    localStorage.setItem(
      CLAVE,
      JSON.stringify({ token: 'tok-9', participanteId: 5, equipoId: 7, nombre: 'Marta', equipoNombre: 'Croquis' }),
    );
    const s = crear();
    expect(s.sesion()?.nombre).toBe('Marta');
    expect(s.tieneSesion()).toBe(true);
  });

  it('si lo guardado esta roto, lo ignora', () => {
    localStorage.setItem(CLAVE, '{no es json');
    expect(crear().sesion()).toBeNull();
  });
});
