import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ClasificacionPublica } from './modelos';

/**
 * Lectura pública de la clasificación (spec 011, RF3). La ruta no necesita sesión y `authInterceptor` no
 * la toca: ni pone el token del organizador ni cierra su sesión con un 401 (P12, D54).
 */
@Injectable({ providedIn: 'root' })
export class PublicaService {
  private readonly http = inject(HttpClient);

  clasificacion(codigo: string): Observable<ClasificacionPublica> {
    return this.http.get<ClasificacionPublica>(`/api/publica/${encodeURIComponent(codigo)}/clasificacion`);
  }
}
