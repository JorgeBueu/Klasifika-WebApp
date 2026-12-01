// Interfaces que reflejan los DTO del back (plan 2.6). Las fechas viajan como texto ISO.

export interface LoginRequest {
  nombreUsuario: string;
  contrasena: string;
}

export interface LoginResponse {
  token: string;
  expiraEn: string;
  nombreCompleto: string;
  rol: string;
}

export type EstadoCompeticion = 'BORRADOR' | 'INSCRIPCION_ABIERTA' | 'EN_CURSO' | 'FINALIZADA';

export interface CompeticionResumen {
  id: number;
  nombre: string;
  fechaEvento: string; // AAAA-MM-DD
  estado: EstadoCompeticion;
  /** 1 = individual (cada inscripción es una persona), 2 = parejas, etc. (spec 004). */
  personasPorEquipo: number;
  totalEquipos: number;
  totalParticipantes: number;
  /** Spec 012, RF13: han pasado más de 15 días desde la fecha del evento y sigue sin finalizar (lo calcula el servidor). */
  sinFinalizar: boolean;
}

export interface CrearCompeticionRequest {
  nombre: string;
  fechaEvento: string | null;
}

export interface CategoriaDto {
  id: number;
  nombre: string;
}

export interface PuntuacionDto {
  tipoPrueba: string;
  etiqueta: string;
  puntos: number;
  orden: number;
}

export interface CompeticionDetalle {
  id: number;
  nombre: string;
  fechaEvento: string;
  estado: EstadoCompeticion;
  personasPorEquipo: number;
  clasificacionOculta: boolean;
  fechaInicio: string | null;
  fechaFin: string | null;
  numBloques: number;
  numVias: number;
  /** Intentos que puntúan (1 a 5) y zonas por vía (1 a 5) (RF15). */
  numIntentos: number;
  numZonas: number;
  /** Hay algún equipo/inscripción: la modalidad ya no se puede cambiar (RF14). */
  hayInscripciones: boolean;
  categorias: CategoriaDto[];
  puntuaciones: PuntuacionDto[];
  /** Versión de la competición (RF20): se devuelve tal cual en los tres guardados. */
  version: number;
  /** Dirección pública de la clasificación, solo para el organizador (spec 011, RF2). */
  ligazonPublica: LigazonPublica;
  /** Datos del borrado de los datos personales, solo para el organizador (spec 012, RF11). */
  borradoDatos: BorradoDatos;
}

/** Spec 012, RF11: fechas `AAAA-MM-DD` de Madrid; `ultimoDia` solo en FINALIZADA con `fecha_fin`. */
export interface BorradoDatos {
  ultimoDia: string | null;
  diaBorrado: string | null;
  atrasado: boolean;
  sinFinalizar: boolean;
}

/**
 * Datos de la dirección pública para el organizador (spec 011, RF2, D59, P10). `caducaEn` es el primer
 * instante en que ya no vale (solo en FINALIZADA con `fecha_fin`); `ultimoDia` es el último día que vale
 * (`AAAA-MM-DD`, Europe/Madrid); `caducada` es true si ya no vale.
 */
export interface LigazonPublica {
  codigo: string;
  caducaEn: string | null;
  ultimoDia: string | null;
  caducada: boolean;
}

/** Respuesta del interruptor y de "Publicar clasificación" (spec 010, RF22): estado y visibilidad actuales. */
export interface VisibilidadDto {
  estadoCompeticion: EstadoCompeticion;
  clasificacionOculta: boolean;
}

/**
 * Los valores del formulario único de configuración (RF11). Lo que falta o está vacío viaja
 * como `null`: el servidor responde con el código de ese dato.
 */
export interface ValoresConfiguracion {
  nombre: string | null;
  fechaEvento: string | null;
  personasPorEquipo: number | null;
  numBloques: number | null;
  numVias: number | null;
  numIntentos: number | null;
  numZonas: number | null;
  /** etiqueta del nivel -> puntos (solo los niveles visibles, RF15). */
  puntos: Record<string, number | null>;
}

/** Cuerpo de "Gardar borrador", "Gardar" (editar) y "Abrir inscricións": los valores + la versión cargada. */
export interface ConfiguracionRequest extends ValoresConfiguracion {
  version: number;
}

// ---- Inscripción (spec 002, plan 2.5): lo que ve el organizador ----

export const TALLAS = ['XS', 'S', 'M', 'L', 'XL', 'XXL'] as const;

export interface ParticipanteOrgDto {
  id: number;
  nombre: string;
  tallaCamiseta: string | null;
}

export interface EquipoDto {
  id: number;
  nombre: string;
  categoriaId: number;
  categoriaNombre: string;
  /** Código sin guion (K7M4XQ); se muestra con `formatearCodigo`. */
  codigo: string;
  participantes: ParticipanteOrgDto[];
}

export interface ListaEquiposDto {
  competicionId: number;
  competicionNombre: string;
  estado: EstadoCompeticion;
  personasPorEquipo: number;
  totalEquipos: number;
  categorias: CategoriaDto[];
  equipos: EquipoDto[];
}

export interface EquipoRequest {
  nombre: string;
  categoriaId: number | null;
  /** Solo en individual y si la persona ya entró; si no, se omite (RF8). */
  tallaCamiseta?: string | null;
}

export interface ParticipanteRequest {
  nombre: string;
  /** null o vacío = sin talla. */
  tallaCamiseta: string | null;
}

export interface PinTemporalDto {
  pinTemporal: string;
}

// ---- Monitores y asignación de vías (spec 005) ----

export interface MonitorDto {
  id: number;
  nombreUsuario: string;
  nombreCompleto: string;
}

export interface MonitorRequest {
  nombreUsuario: string;
  nombreCompleto: string;
  contrasena: string;
}

export interface ContrasenaRequest {
  contrasena: string;
}

/** Una vía con su monitor; `monitorId` y `monitorNombre` son null si no tiene. */
export interface ViaMonitorDto {
  pruebaId: number;
  numero: number;
  monitorId: number | null;
  monitorNombre: string | null;
}

/** `monitorId` null = dejar la vía sin monitor. */
export interface AsignacionRequest {
  monitorId: number | null;
}

/** Una competición EN_CURSO con las vías que el monitor tiene asignadas (RF24). */
export interface CompeticionMonitorDto {
  id: number;
  nombre: string;
  /** true = competición individual (spec 004): en pantalla "persoa", no "equipo". */
  individual: boolean;
  vias: { pruebaId: number; numero: number }[];
}

// ---- Área del participante (spec 002, plan 2.5): entrada y sesión ----

export interface IntegranteDto {
  id: number;
  nombre: string;
}

/** Lo que ve quien conoce el código (POST /api/entrada/consulta). */
export interface EquipoPublicoDto {
  competicionNombre: string;
  organizacionNombre: string;
  equipoId: number;
  equipoNombre: string;
  categoriaNombre: string;
  integrantes: IntegranteDto[];
  plazasLibres: number;
  /** 1 = competición individual (spec 004). */
  personasPorEquipo: number;
  /** Spec 010 (RF18): en FINALIZADA no se ofrece "Unirme" ni se cuentan plazas. */
  estadoCompeticion: EstadoCompeticion;
}

/** Bienvenida del participante (GET y PUT /api/participante/yo). */
export interface BienvenidaDto {
  participanteId: number;
  nombre: string;
  tallaCamiseta: string | null;
  equipoId: number;
  equipoNombre: string;
  categoriaNombre: string;
  competicionNombre: string;
  organizacionNombre: string;
  estadoCompeticion: EstadoCompeticion;
  integrantes: IntegranteDto[];
  plazasLibres: number;
  edicionPermitida: boolean;
  /** 1 = competición individual (spec 004). */
  personasPorEquipo: number;
  /** Spec 010 (D38): en FINALIZADA, true = la clasificación final aún no está publicada. */
  clasificacionOculta: boolean;
}

/**
 * Respuesta de unirse, xa-estou y pin-novo. Con PIN temporal correcto, `debeElegirPin` es true
 * y los otros dos campos vienen a null (RF38).
 */
export interface EntradaDto {
  debeElegirPin: boolean;
  tokenSesion: string | null;
  participante: BienvenidaDto | null;
}

export interface CodigoRequest {
  codigo: string;
}

export interface UnirseRequest {
  codigo: string;
  /** null en una competición individual: el nombre ya lo puso la organización (RF10). */
  nombre: string | null;
  /** null = sin talla. */
  tallaCamiseta: string | null;
  pin: string;
}

export interface XaEstouRequest {
  codigo: string;
  participanteId: number;
  pin: string;
}

export interface PinNovoRequest {
  codigo: string;
  participanteId: number;
  pinActual: string;
  pinNovo: string;
}

// ---- Resultados del participante (spec 005): bloques, vías y puntos ----

/** Una prueba tal como la ve el participante: su id y su número (B1, V3...). */
export interface PruebaCortaDto {
  pruebaId: number;
  numero: number;
}

/** Nivel de una persona en una prueba y los puntos de ese nivel (calculados por el servidor). */
export interface ResultadoPruebaDto {
  pruebaId: number;
  etiqueta: string;
  puntos: number;
}

/** Puntos de un integrante; `resultados` solo trae las pruebas con resultado (el resto cuenta 0). */
export interface PuntosIntegranteDto {
  participanteId: number;
  nombre: string;
  propio: boolean;
  resultados: ResultadoPruebaDto[];
  puntosBloques: number;
  puntosVias: number;
  total: number;
}

/** Todo lo de "Bloques", "Vías" y "Puntos": GET, PUT y DELETE /api/participante/resultados. */
export interface ResultadosParticipanteDto {
  numIntentos: number;
  niveles: PuntuacionDto[];
  bloques: PruebaCortaDto[];
  vias: PruebaCortaDto[];
  integrantes: PuntosIntegranteDto[];
  totalEquipo: number;
  /** Estado de la competición en cualquier lectura (spec 010, RF16): para la marca "Finalizada". */
  estadoCompeticion: EstadoCompeticion;
}

/** Cuerpo del registro de un bloque: la clave del nivel (`BLOQUE_INTENTO_2`), nunca un id. */
export interface NivelRequest {
  etiqueta: string;
}

// ---- Registro de vías del monitor y apartado "Resultados" del organizador (spec 005) ----

/** Un equipo (o persona, en individual) del buscador; solo trae los integrantes que han entrado (RF15). */
export interface EquipoBuscado {
  equipoId: number;
  equipoNombre: string;
  categoriaNombre: string;
  integrantes: IntegranteDto[];
}

/** Nivel de una persona en una prueba; `etiqueta` y `puntos` son null si está "Sen rexistrar". */
export interface IntegranteResultado {
  participanteId: number;
  nombre: string;
  etiqueta: string | null;
  puntos: number | null;
}

/** Pantalla de registro de una prueba para un equipo: sus niveles y lo registrado de cada integrante. */
export interface RegistroPrueba {
  pruebaId: number;
  tipo: 'BLOQUE' | 'VIA';
  numero: number;
  numIntentos: number;
  niveles: PuntuacionDto[];
  integrantes: IntegranteResultado[];
}

/** Un nivel que se envía: la clave (`VIA_ZONA_2`), nunca el id ni los puntos. */
export interface ResultadoItem {
  participanteId: number;
  etiqueta: string;
}

export interface ResultadosRequest {
  resultados: ResultadoItem[];
}

export interface PruebaResultados {
  pruebaId: number;
  tipo: 'BLOQUE' | 'VIA';
  numero: number;
  integrantes: IntegranteResultado[];
}

/** Resumen de una persona en la ficha de su equipo: puntos y pruebas hechas sobre el total (spec 009, RF10). */
export interface ResumenPersona {
  participanteId: number;
  nombre: string;
  puntos: number;
  bloquesHechos: number;
  totalBloques: number;
  viasHechas: number;
  totalVias: number;
}

/**
 * Ficha de un equipo para el organizador: todas sus pruebas (bloques y después vías) y, de la misma
 * lectura que la clasificación, su categoría, posición, empate, puntos y el resumen por persona (RF10).
 */
export interface FichaEquipo {
  equipoId: number;
  equipoNombre: string;
  numIntentos: number;
  niveles: PuntuacionDto[];
  integrantes: IntegranteDto[];
  pruebas: PruebaResultados[];
  estadoCompeticion: EstadoCompeticion;
  categoriaId: number;
  categoriaNombre: string;
  posicion: number;
  empate: boolean;
  puntos: number;
  personas: ResumenPersona[];
}

/** Un equipo (en individual, una inscripción) en la clasificación; los puntos y la posición los calcula el servidor (RF21). */
export interface FilaClasificacion {
  equipoId: number;
  nombre: string;
  posicion: number;
  empate: boolean;
  /** Explícito: el cliente no lo deduce de `integrantes` (D36). */
  sinNadieDentro: boolean;
  integrantes: IntegranteDto[];
  puntos: number;
}

/** Una categoría con sus equipos ya ordenados; vacía si no tiene equipos. */
export interface CategoriaClasificacion {
  categoriaId: number;
  nombre: string;
  equipos: FilaClasificacion[];
}

/** GET /api/competiciones/{id}/resultados/clasificacion: categorías en el orden de la configuración. */
export interface Clasificacion {
  estadoCompeticion: EstadoCompeticion;
  categorias: CategoriaClasificacion[];
}

/** Cuántos resultados se borrarían al eliminar un equipo o una persona (RF35). */
export interface RecuentoResultados {
  total: number;
}

// ---- Clasificación del participante (spec 010) ----

/** Una fila de la clasificación del participante: solo equipo, posición, empate y puntos (D5, D15). */
export interface FilaParticipante {
  equipoId: number;
  nombre: string;
  posicion: number;
  empate: boolean;
  puntos: number;
}

export interface CategoriaParticipante {
  categoriaId: number;
  nombre: string;
  equipos: FilaParticipante[];
}

/**
 * GET /api/participante/clasificacion. Con `oculta` el servidor no manda nada más (D21):
 * `equipoId` y `categoriaId` a null y `categorias` vacía.
 */
export interface ClasificacionParticipante {
  estadoCompeticion: EstadoCompeticion;
  oculta: boolean;
  equipoId: number | null;
  categoriaId: number | null;
  categorias: CategoriaParticipante[];
}

// ---- Clasificación pública (spec 011) ----

/**
 * GET /api/publica/{codigo}/clasificacion (sin credencial). Siempre trae la cabecera y el estado; `categorias`
 * solo trae datos con la clasificación visible y la competición en EN_CURSO o FINALIZADA (RF3 a RF5).
 * `caducaEn` (instante ISO) solo viene en FINALIZADA: a partir de ahí la dirección deja de valer (D45).
 */
export interface ClasificacionPublica {
  competicion: string;
  organizacion: string;
  individual: boolean;
  estado: EstadoCompeticion;
  oculta: boolean;
  caducaEn: string | null;
  categorias: CategoriaParticipante[];
}
