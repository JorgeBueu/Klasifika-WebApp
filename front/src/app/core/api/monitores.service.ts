import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AsignacionRequest, ContrasenaRequest, MonitorDto, MonitorRequest, ViaMonitorDto } from './modelos';

/**
 * Llamadas del organizador para gestionar monitores (`/api/monitores`) y asignar sus vías
 * (`/api/competiciones/{id}/vias`). Spec 005, RF2 a RF8.
 */
@Injectable({ providedIn: 'root' })
export class MonitoresService {
  private readonly http = inject(HttpClient);

  listar(): Observable<MonitorDto[]> {
    return this.http.get<MonitorDto[]>('/api/monitores');
  }

  crear(datos: MonitorRequest): Observable<MonitorDto> {
    return this.http.post<MonitorDto>('/api/monitores', datos);
  }

  /** El servidor responde 204 (sin cuerpo). */
  cambiarContrasena(monitorId: number, datos: ContrasenaRequest): Observable<void> {
    return this.http.put<void>(`/api/monitores/${monitorId}/contrasena`, datos);
  }

  /** El servidor responde 204 (sin cuerpo). */
  eliminar(monitorId: number): Observable<void> {
    return this.http.delete<void>(`/api/monitores/${monitorId}`);
  }

  vias(compId: number): Observable<ViaMonitorDto[]> {
    return this.http.get<ViaMonitorDto[]>(`/api/competiciones/${compId}/vias`);
  }

  /** Asigna la vía a un monitor (o la deja sin monitor con `null`); devuelve todas las vías. */
  asignar(compId: number, pruebaId: number, datos: AsignacionRequest): Observable<ViaMonitorDto[]> {
    return this.http.put<ViaMonitorDto[]>(`/api/competiciones/${compId}/vias/${pruebaId}/monitor`, datos);
  }
}
