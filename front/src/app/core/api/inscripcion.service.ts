import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  EquipoDto,
  EquipoRequest,
  ListaEquiposDto,
  ParticipanteOrgDto,
  ParticipanteRequest,
  PinTemporalDto,
} from './modelos';

/** Llamadas HTTP del organizador a /api/competiciones/{id}/equipos (plan 2.6). */
@Injectable({ providedIn: 'root' })
export class InscripcionService {
  private readonly http = inject(HttpClient);

  private base(compId: number): string {
    return `/api/competiciones/${compId}/equipos`;
  }

  listar(compId: number): Observable<ListaEquiposDto> {
    return this.http.get<ListaEquiposDto>(this.base(compId));
  }

  crearEquipo(compId: number, datos: EquipoRequest): Observable<EquipoDto> {
    return this.http.post<EquipoDto>(this.base(compId), datos);
  }

  editarEquipo(compId: number, equipoId: number, datos: EquipoRequest): Observable<EquipoDto> {
    return this.http.put<EquipoDto>(`${this.base(compId)}/${equipoId}`, datos);
  }

  /** El servidor responde 204 (sin cuerpo). */
  eliminarEquipo(compId: number, equipoId: number): Observable<void> {
    return this.http.delete<void>(`${this.base(compId)}/${equipoId}`);
  }

  cambiarCodigo(compId: number, equipoId: number): Observable<EquipoDto> {
    return this.http.post<EquipoDto>(`${this.base(compId)}/${equipoId}/codigo`, null);
  }

  editarParticipante(
    compId: number,
    equipoId: number,
    participanteId: number,
    datos: ParticipanteRequest,
  ): Observable<ParticipanteOrgDto> {
    return this.http.put<ParticipanteOrgDto>(
      `${this.base(compId)}/${equipoId}/participantes/${participanteId}`,
      datos,
    );
  }

  eliminarParticipante(compId: number, equipoId: number, participanteId: number): Observable<void> {
    return this.http.delete<void>(`${this.base(compId)}/${equipoId}/participantes/${participanteId}`);
  }

  restablecerPin(compId: number, equipoId: number, participanteId: number): Observable<PinTemporalDto> {
    return this.http.post<PinTemporalDto>(
      `${this.base(compId)}/${equipoId}/participantes/${participanteId}/restablecer-pin`,
      null,
    );
  }
}
