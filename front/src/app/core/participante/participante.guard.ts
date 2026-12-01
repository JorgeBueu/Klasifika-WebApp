import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SesionParticipanteService } from './sesion-participante.service';

/** Guard del área del participante: sin sesión guardada, redirige a la pantalla del código. */
export const participanteGuard: CanActivateFn = () =>
  inject(SesionParticipanteService).tieneSesion() ? true : inject(Router).createUrlTree(['/entrar']);
