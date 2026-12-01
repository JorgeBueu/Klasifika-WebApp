import { HttpErrorResponse } from '@angular/common/http';

/**
 * Saca la lista de códigos de error de una respuesta HTTP fallida.
 * El back siempre responde `{"codigos":[...]}`; estado 0 = el servidor no responde.
 */
export function extraerCodigos(err: unknown): string[] {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return ['SEN_CONEXION'];
    }
    const codigos = err.error?.codigos;
    if (Array.isArray(codigos) && codigos.length > 0) {
      return codigos;
    }
  }
  return ['PETICION_INVALIDA'];
}

/**
 * Hora de reintento (ISO) que el back añade en PIN_BLOQUEADO y DEMASIADOS_INTENTOS_CODIGO
 * (`reintentarDesde`); null si la respuesta no la trae.
 */
export function extraerReintento(err: unknown): string | null {
  if (err instanceof HttpErrorResponse) {
    const hora = err.error?.reintentarDesde;
    if (typeof hora === 'string') {
      return hora;
    }
  }
  return null;
}

/**
 * Mapa dato -> código que el back añade en los errores del guardado de la configuración
 * (`campos`: `{"numVias":"NUMERO_PRUEBAS_EXCEDE_MAXIMO"}`), para pintar cada mensaje junto a su
 * campo. Vacío si la respuesta no lo trae.
 */
export function extraerCampos(err: unknown): Record<string, string> {
  if (err instanceof HttpErrorResponse) {
    const campos = err.error?.campos;
    if (campos && typeof campos === 'object' && !Array.isArray(campos)) {
      return campos as Record<string, string>;
    }
  }
  return {};
}
