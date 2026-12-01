/**
 * jsdom (el navegador simulado de los tests) aún no implementa showModal()/close() de <dialog>.
 * Este parche imita lo esencial: poner o quitar el atributo `open`.
 */
export function parchearDialog(): void {
  const proto = HTMLDialogElement.prototype as unknown as Record<string, unknown>;
  if (typeof proto['showModal'] !== 'function') {
    proto['showModal'] = function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    };
  }
  if (typeof proto['close'] !== 'function') {
    proto['close'] = function (this: HTMLDialogElement) {
      this.removeAttribute('open');
    };
  }
}
