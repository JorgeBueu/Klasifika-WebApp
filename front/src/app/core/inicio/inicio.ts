import { inject } from '@angular/core';
import { RedirectFunction } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { SesionParticipanteService } from '../participante/sesion-participante.service';

/**
 * Adónde lleva la dirección principal `/` (RF29). Manda la sesión del organizador; si no hay,
 * la del participante; si tampoco, la pantalla del código. No borra ninguna sesión.
 */
export const redirigirInicio: RedirectFunction = () => {
  const auth = inject(AuthService);
  if (auth.estaAutenticado()) {
    // El monitor tiene su propia pantalla (spec 005, RF24).
    return auth.rol() === 'MONITOR' ? '/monitor' : '/competiciones';
  }
  return inject(SesionParticipanteService).tieneSesion() ? '/participante' : '/entrar';
};
