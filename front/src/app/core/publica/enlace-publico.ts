/**
 * Dirección pública de la clasificación (spec 011, P11, PA4): `https://<servidor>/p/<código>`.
 * Corta a propósito: el QR sale menos denso y cabe mejor en una publicación. Como `enlaceCodigo`
 * de los códigos de equipo, usa el servidor desde el que se abre la aplicación.
 */
export function enlacePublico(codigo: string): string {
  return `${location.origin}/p/${codigo}`;
}

/** Dirección de la pantalla (televisor o proxector, spec 011, D73): `https://<servidor>/p/<código>/pantalla`. */
export function enlacePantalla(codigo: string): string {
  return `${enlacePublico(codigo)}/pantalla`;
}
