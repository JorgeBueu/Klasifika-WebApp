import { HttpErrorResponse } from '@angular/common/http';
import { computed, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { ClasificacionPublica } from '../../core/api/modelos';
import { PublicaService } from '../../core/api/publica.service';
import { horaEnMadrid } from '../../core/fecha/fecha-madrid';
import { DirectoPublicoService, FinPublico } from './directo-publico.service';

/** Consulta mientras la competición no ha empezado (D17, RF13). */
const CONSULTA_ANTES_MS = 10_000;
/** Relectura de la final ya publicada, sin canal: detecta la caducidad y que se eliminó la competición (D45). */
const CONSULTA_FINAL_MS = 600_000;
/** Tope de `setTimeout` (unos 24,8 días); `caducaEn` queda a 16 días como mucho. */
const TOPE_TEMPORIZADOR_MS = 2_147_483_647;

/**
 * Qué hace la página pública en cada estado (spec 011, plan P13, 3.3). Un ejemplar por pantalla (móvil o modo
 * pantalla): las dos solo pintan sus signals. Orquesta las lecturas, el canal (`DirectoPublicoService`), las
 * consultas de reserva, la relectura en `caducaEn` y la hora con el punto gris.
 *
 * | Estado leído                  | Canal                          | Consulta                          |
 * | BORRADOR, INSCRIPCION_ABIERTA | no                             | cada 10 s (D17)                   |
 * | EN_CURSO (visible u oculta)   | sí                             | solo la de reserva del canal      |
 * | FINALIZADA oculta             | sí, para la publicación (D46)  | solo la de reserva del canal      |
 * | FINALIZADA publicada          | no                             | cada 10 min (D45)                 |
 * | 404 / 410                     | no                             | no: `fin` dice cuál (RF16)        |
 * En FINALIZADA, además, una lectura justo en `caducaEn` (D45).
 */
@Injectable()
export class SeguimientoPublicoService {
  private readonly publica = inject(PublicaService);
  private readonly directo = inject(DirectoPublicoService);

  readonly datos = signal<ClasificacionPublica | null>(null);
  /** Distinto de null cuando la dirección no existe o caducó (RF16): la página solo muestra su texto. */
  readonly fin = signal<FinPublico | null>(null);
  /** Sube con cada lectura aplicada (la pantalla anima con ella, T5). */
  readonly relecturas = signal(0);
  /** D50: el canal no está abierto y la última lectura falló por falta de red. */
  readonly sinConexion = computed(() => this.directo.sinConexion());
  /** D50: punto y hora solo en EN_CURSO con la clasificación visible. */
  readonly conPunto = computed(() => {
    const d = this.datos();
    return this.fin() === null && d !== null && d.estado === 'EN_CURSO' && !d.oculta;
  });
  /** Hora actual de Madrid (`HH:MM`); sin conexión se queda en la última con conexión (D41, P24). */
  readonly hora = computed(() => horaEnMadrid(this.sinConexion() ? this.ultimaConConexion() : this.ahora()));

  private readonly ahora = signal(new Date());
  private readonly ultimaConConexion = signal(new Date());

  private codigo = '';
  /** Cada lectura lleva un número; solo vale la última pedida (una respuesta vieja se ignora). */
  private contador = 0;
  private parado = false;
  private reloj: ReturnType<typeof setInterval> | null = null;
  private consulta: ReturnType<typeof setInterval> | null = null;
  private consultaMs = 0;
  private caducidad: ReturnType<typeof setTimeout> | null = null;

  constructor() {
    // Un aviso del canal o un turno de su consulta de reserva relee (RF12).
    let ultimoReleer = this.directo.releer();
    effect(() => {
      const n = this.directo.releer();
      untracked(() => {
        if (n !== ultimoReleer) {
          ultimoReleer = n;
          this.leer();
        }
      });
    });
    // Cualquier trozo del canal, también un latido, demuestra que hay conexión (hora, D41).
    let ultimoRecibido = this.directo.recibido();
    effect(() => {
      const n = this.directo.recibido();
      untracked(() => {
        if (n !== ultimoRecibido) {
          ultimoRecibido = n;
          this.ultimaConConexion.set(new Date());
        }
      });
    });
    // El canal puede enterarse antes que la lectura de que la dirección dejó de valer (RF16).
    effect(() => {
      const cierre = this.directo.cierre();
      if (cierre !== null) {
        untracked(() => this.terminar(cierre));
      }
    });
  }

  /** Hace la primera lectura y arranca el reloj de la hora. */
  iniciar(codigo: string): void {
    this.codigo = codigo;
    this.parado = false;
    this.ahora.set(new Date());
    this.ultimaConConexion.set(new Date());
    this.reloj = setInterval(() => this.ahora.set(new Date()), 1_000);
    this.leer();
  }

  /** Para todo (al destruir la página): consultas, canal, temporizador de `caducaEn` y reloj. */
  detener(): void {
    this.pararLecturas();
    if (this.reloj !== null) {
      clearInterval(this.reloj);
      this.reloj = null;
    }
  }

  private leer(): void {
    if (this.parado || this.codigo === '') {
      return;
    }
    const n = ++this.contador;
    this.publica.clasificacion(this.codigo).subscribe({
      next: (d) => {
        if (n === this.contador && !this.parado) {
          this.aplicar(d);
        }
      },
      error: (err: unknown) => {
        if (n === this.contador && !this.parado) {
          this.alFallar(err);
        }
      },
    });
  }

  private aplicar(d: ClasificacionPublica): void {
    this.datos.set(d);
    this.ultimaConConexion.set(new Date());
    this.directo.lecturaOk();
    this.relecturas.update((r) => r + 1);
    this.programarCaducidad(d.caducaEn);
    if (d.estado === 'BORRADOR' || d.estado === 'INSCRIPCION_ABIERTA') {
      this.directo.detener();
      this.programarConsulta(CONSULTA_ANTES_MS);
    } else if (d.estado === 'EN_CURSO' || d.oculta) {
      // EN_CURSO, o FINALIZADA oculta (el canal solo avisa de la publicación, D46).
      this.pararConsulta();
      this.directo.iniciar(this.codigo);
    } else {
      // FINALIZADA publicada: ya no cambia nada; solo interesa saber si caducó o se eliminó (D45).
      this.directo.detener();
      this.programarConsulta(CONSULTA_FINAL_MS);
    }
  }

  private alFallar(err: unknown): void {
    if (err instanceof HttpErrorResponse && err.status === 404) {
      this.terminar('no_encontrada');
    } else if (err instanceof HttpErrorResponse && err.status === 410) {
      this.terminar('caducada');
    } else {
      // Sin respuesta (status 0) o servidor caído: cuenta como "sin red" para el punto gris (D50).
      const sinRed = !(err instanceof HttpErrorResponse) || err.status === 0 || err.status >= 500;
      this.directo.lecturaFallida(sinRed);
      // Sin ninguna lectura buena todavía no hay estado que decida qué hacer: se reintenta cada 10 s hasta tenerla.
      if (this.datos() === null) {
        this.programarConsulta(CONSULTA_ANTES_MS);
      }
    }
  }

  private terminar(fin: FinPublico): void {
    this.fin.set(fin);
    this.pararLecturas();
  }

  private pararLecturas(): void {
    this.parado = true;
    this.contador++;
    this.directo.detener();
    this.pararConsulta();
    if (this.caducidad !== null) {
      clearTimeout(this.caducidad);
      this.caducidad = null;
    }
  }

  private programarConsulta(ms: number): void {
    if (this.consulta !== null && this.consultaMs === ms) {
      return;
    }
    this.pararConsulta();
    this.consultaMs = ms;
    this.consulta = setInterval(() => this.leer(), ms);
  }

  private pararConsulta(): void {
    if (this.consulta !== null) {
      clearInterval(this.consulta);
      this.consulta = null;
      this.consultaMs = 0;
    }
  }

  /**
   * Lectura justo en `caducaEn` (D45), que dará 410. Se rearma con cada lectura. Si el instante ya pasó según este
   * reloj pero el servidor aún responde 200 (reloj del dispositivo adelantado), se espera 10 s en lugar de leer sin
   * parar.
   */
  private programarCaducidad(caducaEn: string | null): void {
    if (this.caducidad !== null) {
      clearTimeout(this.caducidad);
      this.caducidad = null;
    }
    if (caducaEn === null) {
      return;
    }
    const falta = Date.parse(caducaEn) - Date.now();
    if (Number.isNaN(falta)) {
      return;
    }
    const espera = falta > 0 ? Math.min(falta, TOPE_TEMPORIZADOR_MS) : CONSULTA_ANTES_MS;
    this.caducidad = setTimeout(() => {
      this.caducidad = null;
      this.leer();
    }, espera);
  }
}
