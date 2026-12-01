import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { extraerCodigos } from '../api/errores';
import { SesionParticipanteService } from './sesion-participante.service';

/**
 * Interceptor del participante (D7): actúa SOLO en `/api/participante/**`.
 * 1. Añade `Authorization: Bearer <token de sesión del participante>`.
 * 2. Si el servidor responde 401 SESION_NO_VALIDA o SESION_FINALIZADA, borra la sesión guardada.
 *    No navega: cada pantalla decide qué enseñar.
 * Las rutas `/api/entrada/**` no llevan cabecera (son públicas) y el resto es del organizador.
 */
export const participanteInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/participante/')) {
    return next(req);
  }
  const sesion = inject(SesionParticipanteService);
  const token = sesion.sesion()?.token;
  const peticion = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(peticion).pipe(
    catchError((err) => {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        const codigos = extraerCodigos(err);
        if (codigos.includes('SESION_NO_VALIDA') || codigos.includes('SESION_FINALIZADA')) {
          sesion.borrar();
        }
      }
      return throwError(() => err);
    }),
  );
};
