// Funciones puras para el código de equipo (plan 3.2). La validación de verdad la hace el servidor.

/** Quita espacios y guiones y pasa a mayúsculas: "k7m 4xq" -> "K7M4XQ". */
export function normalizarCodigo(texto: string): string {
  return texto.replace(/[\s-]/g, '').toUpperCase();
}

/** "K7M4XQ" -> "K7M-4XQ" (así se muestra siempre). */
export function formatearCodigo(codigo: string): string {
  return codigo.length === 6 ? `${codigo.slice(0, 3)}-${codigo.slice(3)}` : codigo;
}

/** Enlace que rellena el código al abrirlo (RF9). Lleva el código sin guion. */
export function enlaceCodigo(codigo: string): string {
  return `${location.origin}/c/${codigo}`;
}

/** WhatsApp Web sin destinatario y con el texto ya escrito (RF8). */
export function urlWhatsApp(texto: string): string {
  return 'https://wa.me/?text=' + encodeURIComponent(texto);
}
