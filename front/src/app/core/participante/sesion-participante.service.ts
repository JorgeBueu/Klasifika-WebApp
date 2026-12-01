import { computed, Injectable, signal } from '@angular/core';
import { BienvenidaDto, EntradaDto } from '../api/modelos';

/** Clave propia en localStorage: distinta de la del organizador (`klasifika.token`), D7. */
const CLAVE = 'klasifika.participante';

/** Lo único que el dispositivo recuerda del participante. El PIN nunca se guarda (RF27). */
export interface SesionParticipante {
  token: string;
  participanteId: number;
  equipoId: number;
  nombre: string;
  equipoNombre: string;
  /** Opcionales: una sesión guardada antes de la spec 004 no los trae. */
  competicionNombre?: string;
  individual?: boolean;
}

/**
 * Sesión del participante en este dispositivo (RF20, RF28, RF42). Como mucho hay una:
 * `guardar` sustituye la anterior. El signal `sesion` hace que la cabecera y las pantallas
 * se repinten solas cuando cambia.
 */
@Injectable({ providedIn: 'root' })
export class SesionParticipanteService {
  private readonly _sesion = signal<SesionParticipante | null>(this.leer());

  readonly sesion = this._sesion.asReadonly();
  readonly tieneSesion = computed(() => this._sesion() !== null);

  /** Guarda la sesión de una entrada correcta; la que hubiera antes desaparece (RF28). */
  guardar(entrada: EntradaDto): void {
    const b = entrada.participante;
    if (!entrada.tokenSesion || !b) {
      return;
    }
    this.fijar({
      token: entrada.tokenSesion,
      participanteId: b.participanteId,
      equipoId: b.equipoId,
      nombre: b.nombre,
      equipoNombre: b.equipoNombre,
      competicionNombre: b.competicionNombre,
      individual: b.personasPorEquipo === 1,
    });
  }

  /** Refresca los nombres con los datos del servidor (RF42); el token no cambia. */
  actualizarDatos(b: BienvenidaDto): void {
    const actual = this._sesion();
    if (!actual) {
      return;
    }
    this.fijar({
      ...actual,
      participanteId: b.participanteId,
      equipoId: b.equipoId,
      nombre: b.nombre,
      equipoNombre: b.equipoNombre,
      competicionNombre: b.competicionNombre,
      individual: b.personasPorEquipo === 1,
    });
  }

  borrar(): void {
    localStorage.removeItem(CLAVE);
    this._sesion.set(null);
  }

  private fijar(sesion: SesionParticipante): void {
    localStorage.setItem(CLAVE, JSON.stringify(sesion));
    this._sesion.set(sesion);
  }

  /** Lee lo guardado; si falta o está roto, no hay sesión. */
  private leer(): SesionParticipante | null {
    try {
      const texto = localStorage.getItem(CLAVE);
      const s = texto ? JSON.parse(texto) : null;
      return s && typeof s.token === 'string' ? (s as SesionParticipante) : null;
    } catch {
      return null;
    }
  }
}
