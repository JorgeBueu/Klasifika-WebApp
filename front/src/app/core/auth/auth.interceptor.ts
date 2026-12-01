import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { extraerCodigos } from '../api/errores';
import { AuthService } from './auth.service';

/**
 * Interceptor del organizador: se ejecuta en todas las peticiones salvo `/api/participante/**`,
 * `/api/entrada/**` y `/api/publica/**`.
 * 1. Si hay token y no ha caducado, añade la cabecera `Authorization: Bearer <token>`.
 * 2. Si el servidor responde 401 (sesión caducada o token inválido), cierra la sesión.
 *    Se exceptúa CREDENCIALES_INVALIDAS (contraseña mala en el login: no hay sesión que cerrar).
 *    Un 403 NO cierra la sesión: el usuario sigue autenticado, solo le falta permiso.
 * 3. Siempre reenvía el error para que cada pantalla muestre su mensaje.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // Las rutas del participante tienen su propio interceptor y sus propios 401 (D7): aquí
  // no se añade el token del organizador ni se cierra su sesión (p. ej. PIN_INCORRECTO es 401).
  // Lo público (spec 011, P12) tampoco: la pantalla del televisor debe seguir viva aunque la sesión del
  // organizador caduque o se cierre (RF27, D54).
  if (
    req.url.startsWith('/api/participante/') ||
    req.url.startsWith('/api/entrada/') ||
    req.url.startsWith('/api/publica/')
  ) {
    return next(req);
  }
  const auth = inject(AuthService);
  const token = auth.tokenVigente();
  const peticion = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(peticion).pipe(
    catchError((err) => {
      if (
        err instanceof HttpErrorResponse &&
        err.status === 401 &&
        !extraerCodigos(err).includes('CREDENCIALES_INVALIDAS')
      ) {
        auth.logout();
      }
      return throwError(() => err);
    }),
  );
};
