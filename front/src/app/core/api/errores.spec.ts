import { HttpErrorResponse } from '@angular/common/http';
import { extraerCampos, extraerReintento } from './errores';

describe('extraerReintento', () => {
  it('devuelve reintentarDesde si el cuerpo lo trae', () => {
    const err = new HttpErrorResponse({
      status: 423,
      error: { codigos: ['PIN_BLOQUEADO'], reintentarDesde: '2027-06-19T10:42:00Z' },
    });
    expect(extraerReintento(err)).toBe('2027-06-19T10:42:00Z');
  });

  it('devuelve null si no lo trae o no es un error HTTP', () => {
    expect(extraerReintento(new HttpErrorResponse({ status: 409, error: { codigos: ['X'] } }))).toBeNull();
    expect(extraerReintento(new Error('x'))).toBeNull();
  });
});

describe('extraerCampos', () => {
  it('devuelve el mapa campo -> codigo si el cuerpo lo trae', () => {
    const err = new HttpErrorResponse({
      status: 400,
      error: {
        codigos: ['NUMERO_PRUEBAS_EXCEDE_MAXIMO', 'PUNTOS_INVALIDOS'],
        campos: { numVias: 'NUMERO_PRUEBAS_EXCEDE_MAXIMO', puntos: 'PUNTOS_INVALIDOS' },
      },
    });
    expect(extraerCampos(err)).toEqual({
      numVias: 'NUMERO_PRUEBAS_EXCEDE_MAXIMO',
      puntos: 'PUNTOS_INVALIDOS',
    });
  });

  it('devuelve un objeto vacio si no hay campos, si no es un objeto o si no es un error HTTP', () => {
    expect(extraerCampos(new HttpErrorResponse({ status: 409, error: { codigos: ['X'] } }))).toEqual({});
    expect(extraerCampos(new HttpErrorResponse({ status: 409, error: { campos: 'x' } }))).toEqual({});
    expect(extraerCampos(new HttpErrorResponse({ status: 0 }))).toEqual({});
    expect(extraerCampos(new Error('x'))).toEqual({});
  });
});
