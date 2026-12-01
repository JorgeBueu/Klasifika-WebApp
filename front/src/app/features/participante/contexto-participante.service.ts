import { Injectable, signal } from '@angular/core';
import { EstadoCompeticion } from '../../core/api/modelos';

/**
 * Estado compartido del área del participante (plan P13). Lo provee `AreaCompeticionComponent`, así que
 * cada vez que se entra en el área hay una instancia nueva y las cuatro pantallas hijas ven la misma.
 * Lo rellenan el área (con `/yo`) y cada pantalla (con su propia lectura); el área reacciona a los cambios
 * (barra, marca "Finalizada", redirecciones).
 */
@Injectable()
export class ContextoParticipanteService {
  /** Estado de la competición según la última lectura; null mientras no se ha leído nada. */
  readonly estado = signal<EstadoCompeticion | null>(null);
  /** Clasificación oculta según la última lectura que lo dice; null si aún no se sabe. */
  readonly oculta = signal<boolean | null>(null);

  /** Anota el estado de una lectura. `oculta` solo se cambia si la lectura lo trae. */
  informar(estado: EstadoCompeticion, oculta?: boolean): void {
    this.estado.set(estado);
    if (oculta !== undefined) {
      this.oculta.set(oculta);
    }
  }
}
