import { inject, Pipe, PipeTransform } from '@angular/core';
import { ParamsTexto, TraduccionService } from './traduccion.service';

/**
 * Pipe `t`: en una plantilla, `{{ 'acceso.titulo' | t }}` muestra el texto en gallego.
 * Con parámetros: `{{ 'clave' | t: { nome: valor } }}`.
 * Es "puro": solo se recalcula si cambia la clave o los parámetros, y el idioma es fijo.
 */
@Pipe({ name: 't' })
export class TraducirPipe implements PipeTransform {
  private readonly traduccion = inject(TraduccionService);

  transform(clave: string, params?: ParamsTexto): string {
    return this.traduccion.t(clave, params);
  }
}
