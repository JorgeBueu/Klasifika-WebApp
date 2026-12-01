import { Component, computed, inject, input } from '@angular/core';
import qrcode from 'qrcode-generator';
import { TraduccionService } from '../core/i18n/traduccion.service';

/** Margen blanco alrededor del código, en módulos (el mínimo que piden los lectores). */
const MARGEN = 4;

/**
 * Código QR de un texto, dibujado como SVG en línea (spec 011, P20, RF25). Se genera en el navegador con
 * `qrcode-generator`: la dirección no sale a ningún servicio externo (D37). Cada módulo oscuro es un `<rect>`
 * de una unidad; el `viewBox` hace que el SVG se estire al tamaño que le dé quien lo use (por CSS).
 * Fondo blanco aunque la pantalla sea oscura: los lectores necesitan el contraste negro sobre blanco.
 */
@Component({
  selector: 'app-qr',
  template: `
    <svg
      xmlns="http://www.w3.org/2000/svg"
      [attr.viewBox]="'0 0 ' + lado() + ' ' + lado()"
      shape-rendering="crispEdges"
      role="img"
      [attr.aria-label]="nombre()"
    >
      <rect class="qr-fondo" width="100%" height="100%" />
      @for (m of modulos(); track m.indice) {
        <rect [attr.x]="m.x" [attr.y]="m.y" width="1" height="1" class="qr-modulo" />
      }
    </svg>
  `,
  styleUrl: './qr.component.css',
})
export class QrComponent {
  private readonly traduccion = inject(TraduccionService);

  /** Lo que codifica el QR (aquí, la dirección pública). */
  readonly texto = input.required<string>();

  /** Corrección de errores media ("M"), tipo automático: el más pequeño donde quepa el texto. */
  private readonly matriz = computed(() => {
    const qr = qrcode(0, 'M');
    qr.addData(this.texto());
    qr.make();
    return qr;
  });

  protected readonly lado = computed(() => this.matriz().getModuleCount() + 2 * MARGEN);

  protected readonly modulos = computed(() => {
    const qr = this.matriz();
    const n = qr.getModuleCount();
    const oscuros: { indice: number; x: number; y: number }[] = [];
    for (let fila = 0; fila < n; fila++) {
      for (let columna = 0; columna < n; columna++) {
        if (qr.isDark(fila, columna)) {
          oscuros.push({ indice: fila * n + columna, x: columna + MARGEN, y: fila + MARGEN });
        }
      }
    }
    return oscuros;
  });

  protected readonly nombre = computed(() => this.traduccion.t('publica.qr', { ligazon: this.texto() }));
}
