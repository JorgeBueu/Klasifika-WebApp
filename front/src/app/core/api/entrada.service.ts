import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  BienvenidaDto,
  ClasificacionParticipante,
  CodigoRequest,
  EntradaDto,
  EquipoPublicoDto,
  ParticipanteRequest,
  NivelRequest,
  PinNovoRequest,
  ResultadosParticipanteDto,
  UnirseRequest,
  XaEstouRequest,
} from './modelos';

/**
 * Llamadas HTTP del participante (plan 2.6): `/api/entrada/**` (públicas; el código y los PIN
 * van en el cuerpo del POST, nunca en la URL, RF27) y `/api/participante/yo` (con su sesión,
 * que añade `participanteInterceptor`).
 */
@Injectable({ providedIn: 'root' })
export class EntradaService {
  private readonly http = inject(HttpClient);

  consultar(datos: CodigoRequest): Observable<EquipoPublicoDto> {
    return this.http.post<EquipoPublicoDto>('/api/entrada/consulta', datos);
  }

  unirse(datos: UnirseRequest): Observable<EntradaDto> {
    return this.http.post<EntradaDto>('/api/entrada/unirse', datos);
  }

  xaEstou(datos: XaEstouRequest): Observable<EntradaDto> {
    return this.http.post<EntradaDto>('/api/entrada/xa-estou', datos);
  }

  pinNovo(datos: PinNovoRequest): Observable<EntradaDto> {
    return this.http.post<EntradaDto>('/api/entrada/pin-novo', datos);
  }

  yo(): Observable<BienvenidaDto> {
    return this.http.get<BienvenidaDto>('/api/participante/yo');
  }

  corregirYo(datos: ParticipanteRequest): Observable<BienvenidaDto> {
    return this.http.put<BienvenidaDto>('/api/participante/yo', datos);
  }

  /** Bloques, vías y puntos del participante de la sesión (RF19, RF21, RF22). */
  resultados(): Observable<ResultadosParticipanteDto> {
    return this.http.get<ResultadosParticipanteDto>('/api/participante/resultados');
  }

  /** Clasificación de todas las categorías vista por el participante (spec 010, RF4 a RF9). */
  clasificacion(): Observable<ClasificacionParticipante> {
    return this.http.get<ClasificacionParticipante>('/api/participante/clasificacion');
  }

  /** Registra o cambia el nivel de un bloque propio; devuelve el estado completo (RF16). */
  registrarBloque(pruebaId: number, etiqueta: string): Observable<ResultadosParticipanteDto> {
    const cuerpo: NivelRequest = { etiqueta };
    return this.http.put<ResultadosParticipanteDto>(`/api/participante/resultados/${pruebaId}`, cuerpo);
  }

  /** Deshace el resultado de un bloque propio (RF17). */
  borrarBloque(pruebaId: number): Observable<ResultadosParticipanteDto> {
    return this.http.delete<ResultadosParticipanteDto>(`/api/participante/resultados/${pruebaId}`);
  }
}
