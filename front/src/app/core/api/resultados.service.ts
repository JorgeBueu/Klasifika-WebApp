import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Clasificacion,
  FichaEquipo,
  RecuentoResultados,
  RegistroPrueba,
  ResultadoItem,
  ResultadosRequest,
} from './modelos';

/**
 * Llamadas del organizador al apartado "Resultados" (`/api/competiciones/{id}/resultados`: clasificación,
 * ficha y edición de pruebas) y los recuentos que se piden antes de confirmar una eliminación (RF35, D6).
 */
@Injectable({ providedIn: 'root' })
export class ResultadosService {
  private readonly http = inject(HttpClient);

  private base(compId: number): string {
    return `/api/competiciones/${compId}/resultados`;
  }

  /** Clasificación de toda la competición (todas las categorías); el servidor calcula puntos y posiciones (spec 009, RF1 a RF4). */
  clasificacion(compId: number): Observable<Clasificacion> {
    return this.http.get<Clasificacion>(`${this.base(compId)}/clasificacion`);
  }

  ficha(compId: number, equipoId: number): Observable<FichaEquipo> {
    return this.http.get<FichaEquipo>(`${this.base(compId)}/equipos/${equipoId}`);
  }

  prueba(compId: number, pruebaId: number, equipoId: number): Observable<RegistroPrueba> {
    return this.http.get<RegistroPrueba>(`${this.base(compId)}/pruebas/${pruebaId}/equipos/${equipoId}`);
  }

  /** Todo o nada; el servidor responde 204. */
  registrar(compId: number, pruebaId: number, resultados: ResultadoItem[]): Observable<void> {
    const cuerpo: ResultadosRequest = { resultados };
    return this.http.put<void>(`${this.base(compId)}/pruebas/${pruebaId}`, cuerpo);
  }

  borrar(compId: number, pruebaId: number, participanteId: number): Observable<void> {
    return this.http.delete<void>(`${this.base(compId)}/pruebas/${pruebaId}/participantes/${participanteId}`);
  }

  recuentoEquipo(compId: number, equipoId: number): Observable<RecuentoResultados> {
    return this.http.get<RecuentoResultados>(`/api/competiciones/${compId}/equipos/${equipoId}/recuento-resultados`);
  }

  recuentoParticipante(compId: number, equipoId: number, participanteId: number): Observable<RecuentoResultados> {
    return this.http.get<RecuentoResultados>(
      `/api/competiciones/${compId}/equipos/${equipoId}/participantes/${participanteId}/recuento-resultados`,
    );
  }
}
