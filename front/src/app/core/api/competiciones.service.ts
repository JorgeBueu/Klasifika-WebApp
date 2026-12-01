import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CategoriaDto,
  CompeticionDetalle,
  CompeticionResumen,
  ConfiguracionRequest,
  CrearCompeticionRequest,
  EstadoCompeticion,
  VisibilidadDto,
} from './modelos';

/** Llamadas HTTP a /api/competiciones (tabla 2.7 del plan). Las rutas son relativas. */
@Injectable({ providedIn: 'root' })
export class CompeticionesService {
  private readonly http = inject(HttpClient);

  listar(): Observable<CompeticionResumen[]> {
    return this.http.get<CompeticionResumen[]>('/api/competiciones');
  }

  crear(datos: CrearCompeticionRequest): Observable<CompeticionDetalle> {
    return this.http.post<CompeticionDetalle>('/api/competiciones', datos);
  }

  obtener(id: number): Observable<CompeticionDetalle> {
    return this.http.get<CompeticionDetalle>(`/api/competiciones/${id}`);
  }

  /** "Gardar borrador": guardado único, solo vale en BORRADOR (RF11). */
  gardarBorrador(id: number, datos: ConfiguracionRequest): Observable<CompeticionDetalle> {
    return this.http.put<CompeticionDetalle>(`/api/competiciones/${id}/borrador`, datos);
  }

  /** "Gardar" de "Editar competición": el mismo guardado único, en INSCRIPCION_ABIERTA (RF11). */
  gardarEdicion(id: number, datos: ConfiguracionRequest): Observable<CompeticionDetalle> {
    return this.http.put<CompeticionDetalle>(`/api/competiciones/${id}/configuracion`, datos);
  }

  /** "Abrir inscricións": guarda todo y pasa a INSCRIPCION_ABIERTA en una sola operación (RF12). */
  abrirInscricions(id: number, datos: ConfiguracionRequest): Observable<CompeticionDetalle> {
    return this.http.post<CompeticionDetalle>(`/api/competiciones/${id}/abrir-inscripcion`, datos);
  }

  /**
   * Cambia el estado. Con FINALIZADA hay que pasar la casilla `ocultarClasificacion` (spec 010, RF25):
   * el servidor la exige y responde PETICION_INVALIDA si falta. Con EN_CURSO no se envía (se ignoraría).
   */
  cambiarEstado(
    id: number,
    estado: EstadoCompeticion,
    ocultarClasificacion?: boolean,
  ): Observable<CompeticionDetalle> {
    const cuerpo = ocultarClasificacion === undefined ? { estado } : { estado, ocultarClasificacion };
    return this.http.post<CompeticionDetalle>(`/api/competiciones/${id}/estado`, cuerpo);
  }

  /** Interruptor "Mostrar clasificación" (RF24): no toca la versión ni exige la configuración sin bloquear. */
  cambiarVisibilidad(id: number, oculta: boolean): Observable<VisibilidadDto> {
    return this.http.put<VisibilidadDto>(`/api/competiciones/${id}/visibilidad-clasificacion`, { oculta });
  }

  /** "Publicar clasificación" (RF26): solo en FINALIZADA, sin cuerpo. */
  publicarClasificacion(id: number): Observable<VisibilidadDto> {
    return this.http.post<VisibilidadDto>(`/api/competiciones/${id}/publicar-clasificacion`, null);
  }

  crearCategoria(id: number, nombre: string): Observable<CategoriaDto> {
    return this.http.post<CategoriaDto>(`/api/competiciones/${id}/categorias`, { nombre });
  }

  renombrarCategoria(id: number, categoriaId: number, nombre: string): Observable<CategoriaDto> {
    return this.http.put<CategoriaDto>(`/api/competiciones/${id}/categorias/${categoriaId}`, {
      nombre,
    });
  }

  /** El servidor responde 204 (sin cuerpo). */
  eliminarCategoria(id: number, categoriaId: number): Observable<void> {
    return this.http.delete<void>(`/api/competiciones/${id}/categorias/${categoriaId}`);
  }

  /** Elimina la competición con todo lo suyo (RF1). El servidor responde 204 (sin cuerpo). */
  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`/api/competiciones/${id}`);
  }
}
