import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CompeticionMonitorDto,
  EquipoBuscado,
  RegistroPrueba,
  ResultadoItem,
  ResultadosRequest,
} from './modelos';

/**
 * Llamadas del monitor a `/api/monitor` (spec 005): sus competiciones y vías (RF24), el buscador y
 * la pantalla de registro de una vía (RF25), el envío todo o nada (RF27) y el borrado (RF28).
 */
@Injectable({ providedIn: 'root' })
export class MonitorService {
  private readonly http = inject(HttpClient);

  private via(compId: number, pruebaId: number): string {
    return `/api/monitor/competiciones/${compId}/vias/${pruebaId}`;
  }

  /** Competiciones EN_CURSO con las vías asignadas al monitor del token (RF24). */
  competiciones(): Observable<CompeticionMonitorDto[]> {
    return this.http.get<CompeticionMonitorDto[]>('/api/monitor/competiciones');
  }

  /** Texto vacío = todos los equipos con alguien dentro. */
  buscar(compId: number, pruebaId: number, texto: string): Observable<EquipoBuscado[]> {
    return this.http.get<EquipoBuscado[]>(`${this.via(compId, pruebaId)}/busqueda`, {
      params: new HttpParams().set('texto', texto),
    });
  }

  prueba(compId: number, pruebaId: number, equipoId: number): Observable<RegistroPrueba> {
    return this.http.get<RegistroPrueba>(`${this.via(compId, pruebaId)}/equipos/${equipoId}`);
  }

  /** Todo o nada; el servidor responde 204. */
  registrar(compId: number, pruebaId: number, resultados: ResultadoItem[]): Observable<void> {
    const cuerpo: ResultadosRequest = { resultados };
    return this.http.put<void>(`${this.via(compId, pruebaId)}/resultados`, cuerpo);
  }

  borrar(compId: number, pruebaId: number, participanteId: number): Observable<void> {
    return this.http.delete<void>(`${this.via(compId, pruebaId)}/participantes/${participanteId}`);
  }
}
