import {
  BienvenidaDto,
  Clasificacion,
  ClasificacionParticipante,
  ClasificacionPublica,
  CompeticionDetalle,
  CompeticionResumen,
  EquipoBuscado,
  EquipoPublicoDto,
  EstadoCompeticion,
  FichaEquipo,
  IntegranteResultado,
  ListaEquiposDto,
  MonitorDto,
  PuntuacionDto,
  RegistroPrueba,
  ResultadosParticipanteDto,
  ViaMonitorDto,
} from '../core/api/modelos';

/** Un detalle de competición como el que devuelve el back, para usar en los tests. */
export function detallePrueba(
  estado: EstadoCompeticion = 'BORRADOR',
  cambios: Partial<CompeticionDetalle> = {},
): CompeticionDetalle {
  return {
    id: 1,
    nombre: 'San Granito 2027',
    fechaEvento: '2027-06-19',
    estado,
    personasPorEquipo: 2,
    clasificacionOculta: false,
    fechaInicio: null,
    fechaFin: null,
    numBloques: 16,
    numVias: 10,
    numIntentos: 3,
    numZonas: 3,
    hayInscripciones: false,
    categorias: [
      { id: 10, nombre: 'Masculina' },
      { id: 11, nombre: 'Femenina' },
    ],
    puntuaciones: [
      { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10, orden: 1 },
      { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_2', puntos: 8, orden: 2 },
      { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_3', puntos: 5, orden: 3 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_1', puntos: 5, orden: 1 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_2', puntos: 10, orden: 2 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_3', puntos: 20, orden: 3 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_SIN_ZONA', puntos: 0, orden: 4 },
    ],
    version: 3,
    ligazonPublica: { codigo: 'K7M4XQ2ABCDE', caducaEn: null, ultimoDia: null, caducada: false },
    borradoDatos: { ultimoDia: null, diaBorrado: null, atrasado: false, sinFinalizar: false },
    ...cambios,
  };
}

/** Lista de equipos como la devuelve GET /api/competiciones/1/equipos (spec 002). */
export function listaEquiposPrueba(estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA'): ListaEquiposDto {
  return {
    competicionId: 1,
    competicionNombre: 'San Granito 2027',
    estado,
    personasPorEquipo: 2,
    totalEquipos: 2,
    categorias: [
      { id: 10, nombre: 'Masculina' },
      { id: 11, nombre: 'Feminina' },
      { id: 12, nombre: 'Mixta' },
    ],
    equipos: [
      {
        id: 100,
        nombre: 'Rocainómanas',
        categoriaId: 12,
        categoriaNombre: 'Mixta',
        codigo: 'K7M4XQ',
        participantes: [{ id: 1000, nombre: 'Lucía', tallaCamiseta: 'M' }],
      },
      {
        id: 101,
        nombre: 'Croquis',
        categoriaId: 10,
        categoriaNombre: 'Masculina',
        codigo: 'H3P9RT',
        participantes: [],
      },
    ],
  };
}

/**
 * Lista de una competición individual (spec 004): cada inscripción es una persona.
 * Lucía ya entró (con talla M) y Antón está pendiente de entrar.
 */
export function listaIndividualPrueba(estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA'): ListaEquiposDto {
  return {
    competicionId: 1,
    competicionNombre: 'San Granito 2027',
    estado,
    personasPorEquipo: 1,
    totalEquipos: 2,
    categorias: [
      { id: 10, nombre: 'Masculina' },
      { id: 11, nombre: 'Feminina' },
    ],
    equipos: [
      {
        id: 100,
        nombre: 'Lucía',
        categoriaId: 11,
        categoriaNombre: 'Feminina',
        codigo: 'K7M4XQ',
        participantes: [{ id: 1000, nombre: 'Lucía', tallaCamiseta: 'M' }],
      },
      {
        id: 101,
        nombre: 'Antón',
        categoriaId: 10,
        categoriaNombre: 'Masculina',
        codigo: 'H3P9RT',
        participantes: [],
      },
    ],
  };
}

/**
 * Lista para probar filtros y resumen de camisetas (spec 007): ids de equipo desordenados respecto
 * a la categoría. Orden esperado por categoría: 201, 204, 203, 205, 202, 206.
 * Resumen: XS 0, S 1, M 2, L 1, XL 1, XXL 1, Sen talla 2, Total 8.
 */
export function listaFiltrosPrueba(estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA'): ListaEquiposDto {
  const p = (id: number, nombre: string, tallaCamiseta: string | null) => ({ id, nombre, tallaCamiseta });
  return {
    competicionId: 1,
    competicionNombre: 'San Granito 2027',
    estado,
    personasPorEquipo: 2,
    totalEquipos: 6,
    categorias: [
      { id: 1, nombre: 'Mixta' },
      { id: 2, nombre: 'Feminina' },
      { id: 3, nombre: 'Masculina' },
      { id: 4, nombre: 'Veteranos' },
    ],
    equipos: [
      {
        id: 201,
        nombre: 'Rocainómanas',
        categoriaId: 1,
        categoriaNombre: 'Mixta',
        codigo: 'K7M4XQ',
        participantes: [p(2001, 'Marta', 'M'), p(2002, 'Lucía', null)],
      },
      { id: 202, nombre: 'Croquis', categoriaId: 3, categoriaNombre: 'Masculina', codigo: 'H3P9RT', participantes: [] },
      {
        id: 203,
        nombre: 'As Lagartixas',
        categoriaId: 2,
        categoriaNombre: 'Feminina',
        codigo: 'A2B3C4',
        participantes: [p(2031, 'Uxía', 'S'), p(2032, 'Sara', 'XL')],
      },
      {
        id: 204,
        nombre: 'Os Rapeis',
        categoriaId: 1,
        categoriaNombre: 'Mixta',
        codigo: 'D5E6F7',
        participantes: [p(2041, 'Brais', 'L')],
      },
      {
        id: 205,
        nombre: 'Pé de Gato',
        categoriaId: 2,
        categoriaNombre: 'Feminina',
        codigo: 'G8H9J2',
        participantes: [p(2051, 'Iria', null)],
      },
      {
        id: 206,
        nombre: 'Bloque Norte',
        categoriaId: 3,
        categoriaNombre: 'Masculina',
        codigo: 'M3N4P5',
        participantes: [p(2061, 'Antón', 'XXL'), p(2062, 'Xoán', 'M')],
      },
    ],
  };
}

/**
 * Lista individual para probar filtros y resumen (spec 007): Lucía (Feminina, M), Antón
 * (Masculina, pendente) e Iria (Feminina, sen talla). Resumen: M 1, Sen talla 1, Total 2.
 */
export function listaIndividualFiltrosPrueba(estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA'): ListaEquiposDto {
  return {
    competicionId: 1,
    competicionNombre: 'San Granito 2027',
    estado,
    personasPorEquipo: 1,
    totalEquipos: 3,
    categorias: [
      { id: 1, nombre: 'Feminina' },
      { id: 2, nombre: 'Masculina' },
    ],
    equipos: [
      {
        id: 301,
        nombre: 'Lucía',
        categoriaId: 1,
        categoriaNombre: 'Feminina',
        codigo: 'K7M4XQ',
        participantes: [{ id: 3001, nombre: 'Lucía', tallaCamiseta: 'M' }],
      },
      { id: 302, nombre: 'Antón', categoriaId: 2, categoriaNombre: 'Masculina', codigo: 'H3P9RT', participantes: [] },
      {
        id: 303,
        nombre: 'Iria',
        categoriaId: 1,
        categoriaNombre: 'Feminina',
        codigo: 'A2B3C4',
        participantes: [{ id: 3003, nombre: 'Iria', tallaCamiseta: null }],
      },
    ],
  };
}

/** Lo que ve quien escribe el código de "Rocainómanas": Lucía dentro y una plaza libre. */
export function equipoPublicoPrueba(cambios: Partial<EquipoPublicoDto> = {}): EquipoPublicoDto {
  return {
    competicionNombre: 'San Granito 2027',
    organizacionNombre: 'Bonobo',
    equipoId: 100,
    equipoNombre: 'Rocainómanas',
    categoriaNombre: 'Mixta',
    integrantes: [{ id: 1000, nombre: 'Lucía' }],
    plazasLibres: 1,
    personasPorEquipo: 2,
    estadoCompeticion: 'INSCRIPCION_ABIERTA',
    ...cambios,
  };
}

/** Lo que ve quien escribe el código de Lucía en "Bloque de iniciación" (individual, sin nadie dentro). */
export function equipoPublicoIndividualPrueba(cambios: Partial<EquipoPublicoDto> = {}): EquipoPublicoDto {
  return equipoPublicoPrueba({
    competicionNombre: 'Bloque de iniciación',
    equipoNombre: 'Lucía',
    categoriaNombre: 'Feminina',
    integrantes: [],
    plazasLibres: 1,
    personasPorEquipo: 1,
    ...cambios,
  });
}

/** Bienvenida de Lucía en "Rocainómanas", como la devuelve GET /api/participante/yo. */
export function bienvenidaPrueba(cambios: Partial<BienvenidaDto> = {}): BienvenidaDto {
  return {
    participanteId: 1000,
    nombre: 'Lucía',
    tallaCamiseta: 'M',
    equipoId: 100,
    equipoNombre: 'Rocainómanas',
    categoriaNombre: 'Mixta',
    competicionNombre: 'San Granito 2027',
    organizacionNombre: 'Bonobo',
    estadoCompeticion: 'INSCRIPCION_ABIERTA',
    integrantes: [{ id: 1000, nombre: 'Lucía' }],
    plazasLibres: 1,
    edicionPermitida: true,
    personasPorEquipo: 2,
    clasificacionOculta: false,
    ...cambios,
  };
}

/** Bienvenida de Lucía en una competición individual ("Bloque de iniciación"). */
export function bienvenidaIndividualPrueba(cambios: Partial<BienvenidaDto> = {}): BienvenidaDto {
  return bienvenidaPrueba({
    competicionNombre: 'Bloque de iniciación',
    equipoNombre: 'Lucía',
    categoriaNombre: 'Feminina',
    integrantes: [{ id: 1000, nombre: 'Lucía' }],
    plazasLibres: 0,
    personasPorEquipo: 1,
    ...cambios,
  });
}

/**
 * JWT de mentira con el `exp` indicado (segundos desde 1970), para probar la caducidad en el
 * cliente. La firma no se comprueba en el front, así que basta con cualquier texto.
 */
export function jwtPrueba(expSegundos: number, rol?: string): string {
  const b64url = (o: object) =>
    btoa(JSON.stringify(o)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  const claims = { sub: 'org', exp: expSegundos, ...(rol ? { rol } : {}) };
  return `${b64url({ alg: 'HS256', typ: 'JWT' })}.${b64url(claims)}.firma`;
}

/** Tokens vigentes de un organizador y de un monitor (con el claim `rol` como el del back). */
export const jwtOrganizador = () => jwtPrueba(expFuturo(), 'ORGANIZADOR');
export const jwtMonitor = () => jwtPrueba(expFuturo(), 'MONITOR');

/** `exp` de un token que caducó hace una hora / que caduca dentro de una hora. */
export const expPasado = () => Math.floor(Date.now() / 1000) - 3600;
export const expFuturo = () => Math.floor(Date.now() / 1000) + 3600;

/** Los monitores de la organización (spec 005): Uxía y Breixo. */
export function monitoresPrueba(): MonitorDto[] {
  return [
    { id: 5, nombreUsuario: 'uxia', nombreCompleto: 'Uxía Pena' },
    { id: 6, nombreUsuario: 'breixo', nombreCompleto: 'Breixo Lago' },
  ];
}

/** Dos vías de "San Granito 2027": la V1 de Uxía y la V2 sin monitor. */
export function viasMonitorPrueba(): ViaMonitorDto[] {
  return [
    { pruebaId: 21, numero: 1, monitorId: 5, monitorNombre: 'Uxía Pena' },
    { pruebaId: 22, numero: 2, monitorId: null, monitorNombre: null },
  ];
}

/** Una fila de la lista de competiciones, con las cifras de equipos y participantes (RF3). */
export function resumenPrueba(
  estado: EstadoCompeticion = 'INSCRIPCION_ABIERTA',
  cambios: Partial<CompeticionResumen> = {},
): CompeticionResumen {
  return {
    id: 1,
    nombre: 'San Granito 2027',
    fechaEvento: '2027-06-19',
    estado,
    personasPorEquipo: 2,
    totalEquipos: 0,
    totalParticipantes: 0,
    sinFinalizar: false,
    ...cambios,
  };
}

/**
 * Resultados de Lucía (propia, id 1000) y su compañera Marta en "Rocainómanas": 3 bloques y 2 vías,
 * con niveles 10/8/5 (bloques) y zonas 5/10 + "Sen zona" 0 (vías). Lucía hizo el B1 al 1.º intento
 * (10) y la V1 sin zona (0); Marta el B1 al 2.º (8) y la V1 hasta la zona 1 (5). Equipo: 23.
 */
export function resultadosParticipantePrueba(
  cambios: Partial<ResultadosParticipanteDto> = {},
): ResultadosParticipanteDto {
  return {
    numIntentos: 3,
    niveles: [
      { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10, orden: 1 },
      { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_2', puntos: 8, orden: 2 },
      { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_3', puntos: 5, orden: 3 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_1', puntos: 5, orden: 1 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_2', puntos: 10, orden: 2 },
      { tipoPrueba: 'VIA', etiqueta: 'VIA_SIN_ZONA', puntos: 0, orden: 3 },
    ],
    bloques: [
      { pruebaId: 11, numero: 1 },
      { pruebaId: 12, numero: 2 },
      { pruebaId: 13, numero: 3 },
    ],
    vias: [
      { pruebaId: 21, numero: 1 },
      { pruebaId: 22, numero: 2 },
    ],
    integrantes: [
      {
        participanteId: 1000,
        nombre: 'Lucía',
        propio: true,
        resultados: [
          { pruebaId: 11, etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 },
          { pruebaId: 21, etiqueta: 'VIA_SIN_ZONA', puntos: 0 },
        ],
        puntosBloques: 10,
        puntosVias: 0,
        total: 10,
      },
      {
        participanteId: 1001,
        nombre: 'Marta',
        propio: false,
        resultados: [
          { pruebaId: 11, etiqueta: 'BLOQUE_INTENTO_2', puntos: 8 },
          { pruebaId: 21, etiqueta: 'VIA_ZONA_1', puntos: 5 },
        ],
        puntosBloques: 8,
        puntosVias: 5,
        total: 13,
      },
    ],
    totalEquipo: 23,
    estadoCompeticion: 'EN_CURSO',
    ...cambios,
  };
}

// ---- Registro de vías y "Resultados" (spec 005, T6) ----

export const NIVELES_VIA: PuntuacionDto[] = [
  { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_1', puntos: 5, orden: 1 },
  { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_2', puntos: 10, orden: 2 },
  { tipoPrueba: 'VIA', etiqueta: 'VIA_ZONA_3', puntos: 20, orden: 3 },
  { tipoPrueba: 'VIA', etiqueta: 'VIA_SIN_ZONA', puntos: 0, orden: 4 },
];

export const NIVELES_BLOQUE: PuntuacionDto[] = [
  { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10, orden: 1 },
  { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_2', puntos: 8, orden: 2 },
  { tipoPrueba: 'BLOQUE', etiqueta: 'BLOQUE_INTENTO_3', puntos: 5, orden: 3 },
];

/** Lo que devuelve el buscador: Rocainómanas con Marta y Lucía dentro. */
export function equiposBuscadosPrueba(): EquipoBuscado[] {
  return [
    {
      equipoId: 100,
      equipoNombre: 'Rocainómanas',
      categoriaNombre: 'Mixta',
      integrantes: [
        { id: 1001, nombre: 'Marta' },
        { id: 1000, nombre: 'Lucía' },
      ],
    },
    {
      equipoId: 101,
      equipoNombre: 'Desplome',
      categoriaNombre: 'Masculina',
      integrantes: [{ id: 1002, nombre: 'Hugo' }],
    },
  ];
}

/** Pantalla de registro de la vía 4 para Rocainómanas; por defecto nadie tiene resultado. */
export function registroViaPrueba(cambios: Partial<RegistroPrueba> = {}): RegistroPrueba {
  return {
    pruebaId: 24,
    tipo: 'VIA',
    numero: 4,
    numIntentos: 3,
    niveles: NIVELES_VIA,
    integrantes: [
      { participanteId: 1001, nombre: 'Marta', etiqueta: null, puntos: null },
      { participanteId: 1000, nombre: 'Lucía', etiqueta: null, puntos: null },
    ],
    ...cambios,
  };
}

/** Pantalla de registro del bloque 2 para Rocainómanas; Marta lo tiene al 1.º intento. */
export function registroBloquePrueba(cambios: Partial<RegistroPrueba> = {}): RegistroPrueba {
  return {
    pruebaId: 12,
    tipo: 'BLOQUE',
    numero: 2,
    numIntentos: 3,
    niveles: NIVELES_BLOQUE,
    integrantes: [
      { participanteId: 1001, nombre: 'Marta', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 },
      { participanteId: 1000, nombre: 'Lucía', etiqueta: null, puntos: null },
    ],
    ...cambios,
  };
}

/** Ficha de Rocainómanas: B1, B2 y V4. Marta tiene B2 al 1.º y V4 en Zona 2; Lucía, nada. */
export function fichaEquipoPrueba(cambios: Partial<FichaEquipo> = {}): FichaEquipo {
  const vacio = (participanteId: number, nombre: string): IntegranteResultado => ({
    participanteId,
    nombre,
    etiqueta: null,
    puntos: null,
  });
  return {
    equipoId: 100,
    equipoNombre: 'Rocainómanas',
    numIntentos: 3,
    niveles: [...NIVELES_BLOQUE, ...NIVELES_VIA],
    integrantes: [
      { id: 1001, nombre: 'Marta' },
      { id: 1000, nombre: 'Lucía' },
    ],
    pruebas: [
      {
        pruebaId: 11,
        tipo: 'BLOQUE',
        numero: 1,
        integrantes: [vacio(1001, 'Marta'), vacio(1000, 'Lucía')],
      },
      {
        pruebaId: 12,
        tipo: 'BLOQUE',
        numero: 2,
        integrantes: [
          { participanteId: 1001, nombre: 'Marta', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 },
          vacio(1000, 'Lucía'),
        ],
      },
      {
        pruebaId: 24,
        tipo: 'VIA',
        numero: 4,
        integrantes: [
          { participanteId: 1001, nombre: 'Marta', etiqueta: 'VIA_ZONA_2', puntos: 10 },
          vacio(1000, 'Lucía'),
        ],
      },
    ],
    estadoCompeticion: 'EN_CURSO',
    categoriaId: 1,
    categoriaNombre: 'Mixta',
    posicion: 1,
    empate: false,
    puntos: 20,
    personas: [
      { participanteId: 1001, nombre: 'Marta', puntos: 20, bloquesHechos: 1, totalBloques: 2, viasHechas: 1, totalVias: 1 },
      { participanteId: 1000, nombre: 'Lucía', puntos: 0, bloquesHechos: 0, totalBloques: 2, viasHechas: 0, totalVias: 1 },
    ],
    ...cambios,
  };
}

/**
 * Clasificación de San Granito en EN_CURSO: Mixta con Rocainómanas (61), Desplome (48, solo Hugo) y
 * Os do Morrazo (0, nadie dentro), y Feminina con As Xabarinas (48) y Gatas (48) empatadas.
 */
export function clasificacionPrueba(cambios: Partial<Clasificacion> = {}): Clasificacion {
  return {
    estadoCompeticion: 'EN_CURSO',
    categorias: [
      {
        categoriaId: 1,
        nombre: 'Mixta',
        equipos: [
          {
            equipoId: 100,
            nombre: 'Rocainómanas',
            posicion: 1,
            empate: false,
            sinNadieDentro: false,
            integrantes: [
              { id: 1001, nombre: 'Marta' },
              { id: 1000, nombre: 'Lucía' },
            ],
            puntos: 61,
          },
          {
            equipoId: 101,
            nombre: 'Desplome',
            posicion: 2,
            empate: false,
            sinNadieDentro: false,
            integrantes: [{ id: 1002, nombre: 'Hugo' }],
            puntos: 48,
          },
          {
            equipoId: 102,
            nombre: 'Os do Morrazo',
            posicion: 3,
            empate: false,
            sinNadieDentro: true,
            integrantes: [],
            puntos: 0,
          },
        ],
      },
      {
        categoriaId: 2,
        nombre: 'Feminina',
        equipos: [
          {
            equipoId: 110,
            nombre: 'As Xabarinas da Rocha',
            posicion: 1,
            empate: true,
            sinNadieDentro: false,
            integrantes: [{ id: 1100, nombre: 'Clara' }],
            puntos: 48,
          },
          {
            equipoId: 111,
            nombre: 'Gatas do Granito',
            posicion: 1,
            empate: true,
            sinNadieDentro: false,
            integrantes: [{ id: 1101, nombre: 'Nuria' }],
            puntos: 48,
          },
        ],
      },
      { categoriaId: 3, nombre: 'Masculina', equipos: [] },
    ],
    ...cambios,
  };
}

/**
 * Clasificación vista por Lucía (equipo 100, categoría Mixta, 1): Mixta con Rocainómanas (23 pts, 1.º),
 * As Xabarinas (23 pts, empate) y Os do Morrazo (0 pts, nadie dentro, 3.º); Feminina con Gatas do Granito.
 */
export function clasificacionParticipantePrueba(
  cambios: Partial<ClasificacionParticipante> = {},
): ClasificacionParticipante {
  return {
    estadoCompeticion: 'EN_CURSO',
    oculta: false,
    equipoId: 100,
    categoriaId: 1,
    categorias: [
      {
        categoriaId: 1,
        nombre: 'Mixta',
        equipos: [
          { equipoId: 100, nombre: 'Rocainómanas', posicion: 1, empate: true, puntos: 23 },
          { equipoId: 101, nombre: 'As Xabarinas', posicion: 1, empate: true, puntos: 23 },
          { equipoId: 102, nombre: 'Os do Morrazo', posicion: 3, empate: false, puntos: 0 },
        ],
      },
      {
        categoriaId: 2,
        nombre: 'Feminina',
        equipos: [{ equipoId: 103, nombre: 'Gatas do Granito', posicion: 1, empate: false, puntos: 40 }],
      },
    ],
    ...cambios,
  };
}

/**
 * Clasificación pública (spec 011) en EN_CURSO y visible: las mismas dos categorías que la del participante,
 * pero sin parte propia (ni `equipoId` ni `categoriaId`) y con la cabecera de la competición.
 */
export function clasificacionPublicaPrueba(cambios: Partial<ClasificacionPublica> = {}): ClasificacionPublica {
  return {
    competicion: 'San Granito 2027',
    organizacion: 'Espazo de Escalada Bonobo',
    individual: false,
    estado: 'EN_CURSO',
    oculta: false,
    caducaEn: null,
    categorias: clasificacionParticipantePrueba().categorias,
    ...cambios,
  };
}
