import { EquipoDto } from '../../../core/api/modelos';
import { TraduccionService } from '../../../core/i18n/traduccion.service';
import { enlaceCodigo, formatearCodigo, normalizarCodigo } from '../../../core/participante/codigo-equipo';

const SEPARADOR = ' · ';
const SIN_TALLA = '—';

/** Nombres en orden de entrada: "Lucía · Marta" ("" si aún no ha entrado nadie). */
export function columnaIntegrantes(equipo: EquipoDto): string {
  return equipo.participantes.map((p) => p.nombre).join(SEPARADOR);
}

/** Plazas que faltan por ocupar según `personas_por_equipo` (RF5): se muestran como "1 praza libre". */
export function prazasLibres(equipo: EquipoDto, personas: number): number {
  return Math.max(0, personas - equipo.participantes.length);
}

/** Tallas en el mismo orden; "—" si no hay talla o la plaza está libre: "M · —". */
export function columnaTallas(equipo: EquipoDto, personas: number): string {
  const tallas = equipo.participantes.map((p) => p.tallaCamiseta ?? SIN_TALLA);
  while (tallas.length < personas) {
    tallas.push(SIN_TALLA);
  }
  return tallas.join(SEPARADOR);
}

/** Filtro de la lista (RF5): por equipo, por persona o por código, sin distinguir mayúsculas. */
export function filtrarEquipos(equipos: EquipoDto[], texto: string): EquipoDto[] {
  const buscado = texto.trim().toLowerCase();
  if (!buscado) {
    return equipos;
  }
  const codigo = normalizarCodigo(texto);
  return equipos.filter(
    (e) =>
      e.nombre.toLowerCase().includes(buscado) ||
      e.participantes.some((p) => p.nombre.toLowerCase().includes(buscado)) ||
      e.codigo.includes(codigo),
  );
}

/** Texto que usan "Copiar" y "Enviar por WhatsApp" (RF8): equipo, competición, código y enlace. `clave` elige el texto (parejas o individual). */
export function textoCompartir(
  traduccion: TraduccionService,
  clave: string,
  competicion: string,
  equipo: string,
  codigo: string,
): string {
  return traduccion.t(clave, {
    equipo,
    competicion,
    codigo: formatearCodigo(codigo),
    ligazon: enlaceCodigo(codigo),
  });
}

/** En individual, la inscripción "entró" cuando ya tiene su única persona (RF7). */
export function entrou(equipo: EquipoDto): boolean {
  return equipo.participantes.length > 0;
}

/** Talla de la única persona, o "—" si no entró o no la indicó (RF7). */
export function tallaIndividual(equipo: EquipoDto): string {
  return equipo.participantes[0]?.tallaCamiseta ?? SIN_TALLA;
}

/** "12 participantes · 9 entraron" (con singulares: "1 participante · 1 entrou") (RF5). */
export function totalIndividual(traduccion: TraduccionService, inscritas: number, entraron: number): string {
  const participantes =
    inscritas === 1
      ? traduccion.t('individual.participante_un')
      : traduccion.t('individual.participantes_n', { n: inscritas });
  const entrados =
    entraron === 1 ? traduccion.t('individual.entrou_un') : traduccion.t('individual.entraron_n', { n: entraron });
  return traduccion.t('individual.total', { participantes, entraron: entrados });
}
