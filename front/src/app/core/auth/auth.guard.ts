import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/**
 * Guard del área de la organización: exige sesión y que no sea de un monitor.
 * Sin sesión -> /acceso; un MONITOR que abre `/competiciones` -> /monitor (su pantalla).
 * No mira la caducidad más allá de `estaAutenticado()`: la detecta la siguiente petición (401).
 * Un token cuyo rol no se puede leer pasa: el servidor es quien decide los permisos.
 */
export const organizadorGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.estaAutenticado()) {
    return router.createUrlTree(['/acceso']);
  }
  return auth.rol() === 'MONITOR' ? router.createUrlTree(['/monitor']) : true;
};

/** Guard del área del monitor: el contrario. Un organizador que abre `/monitor` -> /competiciones. */
export const monitorGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.estaAutenticado()) {
    return router.createUrlTree(['/acceso']);
  }
  return auth.rol() === 'MONITOR' ? true : router.createUrlTree(['/competiciones']);
};
