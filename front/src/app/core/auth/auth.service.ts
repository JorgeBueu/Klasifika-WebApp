import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { LoginRequest, LoginResponse } from '../api/modelos';

const CLAVE_TOKEN = 'klasifika.token';
const CLAVE_NOMBRE = 'klasifika.nombre';

/**
 * true si el JWT trae un `exp` (segundos) ya pasado. El cliente no comprueba la firma: eso lo
 * hace el back. Si el token no se puede leer o no trae `exp`, no lo decide el cliente (false):
 * el back responderá 401 y el interceptor cerrará la sesión.
 */
function caducado(token: string): boolean {
  const exp = leerClaims(token)?.['exp'];
  return typeof exp === 'number' && exp * 1000 <= Date.now();
}

/** Contenido (claims) del JWT sin comprobar la firma; null si el token no se puede leer. */
function leerClaims(token: string): Record<string, unknown> | null {
  try {
    const parte = token.split('.')[1];
    if (!parte) {
      return null;
    }
    const base64 = parte.replace(/-/g, '+').replace(/_/g, '/');
    const relleno = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const claims: unknown = JSON.parse(atob(relleno));
    return claims && typeof claims === 'object' ? (claims as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

/** Roles de usuario que entran por el acceso de la organización. */
export type RolUsuario = 'ORGANIZADOR' | 'MONITOR';

/**
 * Sesión del organizador. El token vive en localStorage (sobrevive a recargas y a cerrar la
 * pestaña) y se refleja en un signal para que la interfaz reaccione a los cambios.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _token = signal<string | null>(localStorage.getItem(CLAVE_TOKEN));
  private readonly _nombre = signal<string | null>(localStorage.getItem(CLAVE_NOMBRE));

  /** Token actual (solo lectura hacia fuera). */
  readonly token = this._token.asReadonly();
  readonly nombreCompleto = this._nombre.asReadonly();
  /**
   * true si hay token y no ha caducado (RF29: un token caducado no cuenta como sesión).
   * Es un método y no un `computed`: un `computed` solo se recalcula cuando cambia el token,
   * y el paso del tiempo no lo invalidaría.
   */
  estaAutenticado(): boolean {
    const token = this._token();
    return token !== null && !caducado(token);
  }

  /**
   * Token para añadir a las peticiones: el actual si no ha caducado, o null. Un token caducado
   * no se envía: el back lo rechazaría con 401 incluso en rutas públicas como el login.
   */
  tokenVigente(): string | null {
    return this.estaAutenticado() ? this._token() : null;
  }

  /**
   * Rol del usuario, leído del claim `rol` del token (D5): el cliente no lo guarda aparte, así
   * que las sesiones ya guardadas siguen valiendo. Sin token, o con un token ilegible, null.
   * Es solo una ayuda para elegir la pantalla; quien decide los permisos es el servidor.
   */
  rol(): RolUsuario | null {
    const token = this._token();
    const rol = token === null ? undefined : leerClaims(token)?.['rol'];
    return rol === 'ORGANIZADOR' || rol === 'MONITOR' ? rol : null;
  }

  login(datos: LoginRequest): Observable<LoginResponse> {
    return this.http
      .post<LoginResponse>('/api/auth/login', datos)
      .pipe(tap((r) => this.guardarToken(r.token, r.nombreCompleto)));
  }

  guardarToken(token: string, nombre: string | null = null): void {
    localStorage.setItem(CLAVE_TOKEN, token);
    this._token.set(token);
    if (nombre !== null) {
      localStorage.setItem(CLAVE_NOMBRE, nombre);
    } else {
      localStorage.removeItem(CLAVE_NOMBRE);
    }
    this._nombre.set(nombre);
  }

  /** Cierra la sesión solo en el cliente (RF12): el servidor no guarda tokens revocados. */
  logout(): void {
    localStorage.removeItem(CLAVE_TOKEN);
    localStorage.removeItem(CLAVE_NOMBRE);
    this._token.set(null);
    this._nombre.set(null);
    this.router.navigate(['/acceso']);
  }
}
