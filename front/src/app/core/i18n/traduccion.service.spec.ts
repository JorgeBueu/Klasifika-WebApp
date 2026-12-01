import { TestBed } from '@angular/core/testing';
import { TraduccionService } from './traduccion.service';
import { GL } from './gl';

describe('TraduccionService', () => {
  let servicio: TraduccionService;

  beforeEach(() => {
    servicio = TestBed.inject(TraduccionService);
  });

  it('t() devuelve el texto de una clave existente', () => {
    expect(servicio.t('acceso.titulo')).toBe(GL['acceso.titulo']);
  });

  it('t() devuelve la propia clave si falta', () => {
    expect(servicio.t('no.existe')).toBe('no.existe');
  });

  it('traducirError() traduce un codigo conocido', () => {
    expect(servicio.traducirError('CREDENCIALES_INVALIDAS')).toBe(GL['erro.CREDENCIALES_INVALIDAS']);
  });

  it('traducirError() con codigo desconocido da el generico con el codigo al lado', () => {
    expect(servicio.traducirError('CODIGO_RARO')).toBe(`${GL['erro.XENERICO']} (CODIGO_RARO)`);
  });

  it('traducirError() con individual usa erro.individual.X si existe y si no erro.X', () => {
    expect(servicio.traducirError('CATEGORIA_CON_EQUIPOS', undefined, true)).toBe(
      GL['erro.individual.CATEGORIA_CON_EQUIPOS'],
    );
    expect(servicio.traducirError('CATEGORIA_CON_EQUIPOS', undefined, true)).toContain('participantes');
    expect(servicio.traducirError('PIN_INCORRECTO', undefined, true)).toBe(GL['erro.PIN_INCORRECTO']);
  });

  it('traducirError() sin individual usa siempre erro.X', () => {
    expect(servicio.traducirError('CATEGORIA_CON_EQUIPOS')).toBe(GL['erro.CATEGORIA_CON_EQUIPOS']);
    expect(servicio.traducirError('CATEGORIA_CON_EQUIPOS', undefined, false)).toContain('equipos');
  });

  it('t() sustituye los marcadores {nombre} por los parametros', () => {
    expect(servicio.t('parellas.creado', { equipo: 'Croquis', codigo: 'H3P-9RT' })).toBe(
      'Creado «Croquis» · H3P-9RT',
    );
  });

  it('traducirError() rellena {hora} en los errores con hora de reintento', () => {
    const texto = servicio.traducirError('PIN_BLOQUEADO', { hora: '10:42' });
    expect(texto).toContain('10:42');
    expect(texto).not.toContain('{');
  });

  it('el catalogo tiene mensaje para los 26 codigos de la spec 002', () => {
    const nuevos = [
      'NOMBRE_EQUIPO_VACIO', 'NOMBRE_EQUIPO_DEMASIADO_LARGO', 'EQUIPO_DUPLICADO',
      'EQUIPO_NO_ENCONTRADO', 'PARTICIPANTE_NO_ENCONTRADO', 'INSCRIPCION_CERRADA',
      'CATEGORIA_CON_EQUIPOS', 'MODALIDAD_CON_EQUIPOS', 'CODIGO_NO_VALIDO',
      'DEMASIADOS_INTENTOS_CODIGO', 'ENTRADA_CERRADA', 'NOMBRE_PARTICIPANTE_VACIO',
      'NOMBRE_PARTICIPANTE_DEMASIADO_LARGO', 'NOMBRE_PARTICIPANTE_DUPLICADO', 'EQUIPO_COMPLETO',
      'TALLA_INVALIDA', 'PIN_INVALIDO', 'PIN_DEMASIADO_FACIL', 'PIN_IGUAL_AL_TEMPORAL',
      'PIN_INCORRECTO', 'PIN_BLOQUEADO', 'PIN_BLOQUEADO_DEFINITIVO', 'CAMBIO_PIN_NO_PERMITIDO',
      'SESION_NO_VALIDA', 'SESION_FINALIZADA', 'EDICION_PARTICIPANTE_CERRADA',
    ];
    expect(nuevos.length).toBe(26);
    for (const c of nuevos) {
      expect(GL['erro.' + c], c).toBeTruthy();
    }
  });

  it('el catalogo tiene un mensaje para todos los codigos del back y SEN_CONEXION', () => {
    const codigos = [
      'CREDENCIALES_INVALIDAS', 'NO_AUTENTICADO', 'NO_AUTORIZADO', 'COMPETICION_NO_ENCONTRADA',
      'NOMBRE_COMPETICION_VACIO', 'NOMBRE_COMPETICION_DEMASIADO_LARGO', 'COMPETICION_DUPLICADA',
      'FECHA_EVENTO_INVALIDA', 'MODALIDAD_INVALIDA', 'NOMBRE_CATEGORIA_VACIO',
      'NOMBRE_CATEGORIA_DEMASIADO_LARGO', 'CATEGORIA_DUPLICADA', 'CATEGORIA_NO_ENCONTRADA',
      'CONFIGURACION_BLOQUEADA', 'TRANSICION_NO_PERMITIDA', 'SIN_CATEGORIAS', 'SIN_PRUEBAS',
      'PUNTOS_A_CERO_BLOQUE', 'PUNTOS_A_CERO_VIA', 'NUMERO_PRUEBAS_INVALIDO',
      'NUMERO_PRUEBAS_EXCEDE_MAXIMO', 'PUNTOS_INVALIDOS', 'NIVEL_PUNTUACION_DESCONOCIDO',
      'PETICION_INVALIDA', 'SEN_CONEXION',
    ];
    for (const c of codigos) {
      expect(GL['erro.' + c], c).toBeTruthy();
    }
  });
});
