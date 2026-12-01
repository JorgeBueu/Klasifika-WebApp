import { Router } from '@angular/router';
import { PruebaCortaDto, PuntosIntegranteDto, ResultadoPruebaDto } from '../../core/api/modelos';
import { AvisoService } from '../../core/avisos/aviso.service';

/**
 * Pantalla a la que hay que ir según los códigos de un error de las operaciones de resultados
 * del participante, o null si se queda donde está. Las dos sesiones caducadas llevan donde ya
 * llevaban en la bienvenida (002); RESULTADOS_CERRADOS vuelve a la bienvenida, que explica el estado.
 */
export function rutaPorError(codigos: string[]): string | null {
  if (codigos.includes('SESION_FINALIZADA')) {
    return '/participante/competicion-rematada';
  }
  if (codigos.includes('SESION_NO_VALIDA')) {
    return '/participante/sesion-non-valida';
  }
  if (codigos.includes('RESULTADOS_CERRADOS')) {
    return '/participante';
  }
  return null;
}

/**
 * Navega a `ruta`. Con RESULTADOS_CERRADOS deja además el error traducido como aviso, que la
 * bienvenida muestra al llegar (el aviso sobrevive a la navegación; ver `AvisoService`).
 */
export function navegarConAviso(ruta: string, codigos: string[], router: Router, avisos: AvisoService): void {
  if (codigos.includes('RESULTADOS_CERRADOS')) {
    avisos.poner('erro.RESULTADOS_CERRADOS');
  }
  void router.navigate([ruta]);
}

/** Resultado de una persona en una prueba, o undefined si no lo tiene. */
export function resultadoDe(i: PuntosIntegranteDto, pruebaId: number): ResultadoPruebaDto | undefined {
  return i.resultados.find((r) => r.pruebaId === pruebaId);
}

/** Pruebas de la lista con resultado de la persona ("Sen zona" cuenta). Sin persona, 0. */
export function contarFeitas(i: PuntosIntegranteDto | undefined, pruebas: PruebaCortaDto[]): number {
  if (!i) {
    return 0;
  }
  return pruebas.filter((p) => resultadoDe(i, p.pruebaId) !== undefined).length;
}

/** Porcentaje entero 0-100 para la barra; con total 0, 0. */
export function porcentaje(feitas: number, total: number): number {
  return total > 0 ? Math.round((feitas * 100) / total) : 0;
}

/** Integrantes con el propio primero; el resto, en el orden del servidor (D43). */
export function propioPrimero(integrantes: PuntosIntegranteDto[]): PuntosIntegranteDto[] {
  return [...integrantes.filter((i) => i.propio), ...integrantes.filter((i) => !i.propio)];
}
