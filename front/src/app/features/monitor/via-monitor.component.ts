import { Component, inject, input, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { extraerCodigos } from '../../core/api/errores';
import { EquipoBuscado, RegistroPrueba, ResultadoItem } from '../../core/api/modelos';
import { MonitorService } from '../../core/api/monitor.service';
import { AvisoService } from '../../core/avisos/aviso.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { BuscadorEquiposComponent } from '../../shared/resultados/buscador-equipos.component';
import { reaccionResultados } from '../../shared/resultados/reaccion-resultados';
import { RegistroViaComponent } from '../../shared/resultados/registro-via.component';

/**
 * Pantalla de una vía del monitor (RF25 a RF30). Es el CONTENEDOR: hace todas las llamadas y
 * decide qué se ve:
 *  1. buscador (texto vacío = todos los equipos con alguien dentro);
 *  2. al elegir un equipo, la pantalla de registro (`RegistroViaComponent`, de presentación).
 * Reacciones a los errores (RF30), siempre mostrando el error traducido y sin dar nada por guardado:
 *  - VIA_NO_ASIGNADA y RESULTADOS_CERRADOS: de vuelta a la lista de competiciones y vías, recargada;
 *  - PARTICIPANTE_NO_ENCONTRADO y RESULTADO_NO_ENCONTRADO: se recarga el registro con los datos actuales.
 */
@Component({
  selector: 'app-via-monitor',
  imports: [
    RouterLink,
    TraducirPipe,
    MensajesErrorComponent,
    BuscadorEquiposComponent,
    RegistroViaComponent,
  ],
  template: `
    <a class="boton secundario alinear-inicio" routerLink="/monitor">{{ 'monitor.volver' | t }}</a>

    <app-mensajes-error [codigos]="codigos()" [individual]="individual()" />

    @if (registro(); as r) {
      <h1>{{ seleccionado()?.equipoNombre }} · {{ 'monitor.via' | t: { n: r.numero } }}</h1>
      <app-registro-via
        [registro]="r"
        [enviando]="enviando()"
        (confirmar)="confirmar($event)"
        (borrar)="borrar($event)"
      />
      <button type="button" class="boton secundario" [disabled]="enviando()" (click)="otraBusqueda()">
        {{ (individual() ? 'via.outra_busca_individual' : 'via.outra_busca') | t }}
      </button>
    } @else {
      @if (gardado()) {
        <p class="aviso-atencion" role="status">{{ 'via.gardado' | t }}</p>
      }
      <app-buscador-equipos
        [equipos]="equipos()"
        [placeholder]="(individual() ? 'resultados.buscar_individual' : 'monitor.buscar') | t"
        (buscar)="buscar($event)"
        (elegido)="elegir($event)"
      />
    }
  `,
  styleUrl: './via-monitor.component.css',
})
export class ViaMonitorComponent implements OnInit {
  /** Parámetros de la ruta (`competiciones/:id/vias/:pruebaId`); llegan como input por `withComponentInputBinding()`. */
  readonly id = input.required<string>();
  readonly pruebaId = input.required<string>();

  private readonly servicio = inject(MonitorService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);

  protected readonly equipos = signal<EquipoBuscado[] | null>(null);
  protected readonly seleccionado = signal<EquipoBuscado | null>(null);
  protected readonly registro = signal<RegistroPrueba | null>(null);
  protected readonly codigos = signal<string[]>([]);
  protected readonly enviando = signal(false);
  /** Competición individual (spec 004): la pantalla habla de "persoa" y no de "equipo". Se lee de la lista del monitor. */
  protected readonly individual = signal(false);
  /** Tras confirmar se vuelve al buscador con este aviso. */
  protected readonly gardado = signal(false);

  /** Contador para ignorar la respuesta de una búsqueda vieja si ya se ha escrito otra cosa. */
  private ultimaBusqueda = 0;

  ngOnInit(): void {
    // La modalidad viene en la lista de competiciones del monitor (RF24). Si esa lectura falla, se
    // queda el texto genérico; los errores reales los dan el buscador y el registro.
    this.servicio.competiciones().subscribe({
      next: (lista) => this.individual.set(lista.find((c) => c.id === Number(this.id()))?.individual ?? false),
      error: () => undefined,
    });
    this.buscar('');
  }

  protected buscar(texto: string): void {
    const numero = ++this.ultimaBusqueda;
    this.servicio.buscar(Number(this.id()), Number(this.pruebaId()), texto).subscribe({
      next: (lista) => {
        if (numero === this.ultimaBusqueda) {
          this.equipos.set(lista);
        }
      },
      error: (err) => {
        if (numero === this.ultimaBusqueda) {
          this.fallarCarga(extraerCodigos(err));
        }
      },
    });
  }

  protected elegir(equipo: EquipoBuscado): void {
    this.seleccionado.set(equipo);
    this.gardado.set(false);
    this.codigos.set([]);
    this.cargarRegistro();
  }

  protected otraBusqueda(): void {
    this.registro.set(null);
    this.seleccionado.set(null);
    this.codigos.set([]);
    this.equipos.set(null);
    this.buscar('');
  }

  /** Confirmar: un solo envío, todo o nada, solo con las personas cambiadas (RF26, RF27). */
  protected confirmar(items: ResultadoItem[]): void {
    this.empezar();
    this.servicio.registrar(Number(this.id()), Number(this.pruebaId()), items).subscribe({
      next: () => {
        this.enviando.set(false);
        this.registro.set(null);
        this.seleccionado.set(null);
        this.equipos.set(null);
        this.gardado.set(true);
        this.buscar('');
      },
      error: (err) => this.fallarEnvio(extraerCodigos(err)),
    });
  }

  /** "Borrar resultado" ya confirmado en el diálogo (RF28). */
  protected borrar(participanteId: number): void {
    this.empezar();
    this.servicio.borrar(Number(this.id()), Number(this.pruebaId()), participanteId).subscribe({
      next: () => {
        this.enviando.set(false);
        this.cargarRegistro();
      },
      error: (err) => this.fallarEnvio(extraerCodigos(err)),
    });
  }

  private empezar(): void {
    this.codigos.set([]);
    this.gardado.set(false);
    this.enviando.set(true);
  }

  private cargarRegistro(): void {
    const equipo = this.seleccionado();
    if (!equipo) {
      return;
    }
    this.servicio.prueba(Number(this.id()), Number(this.pruebaId()), equipo.equipoId).subscribe({
      next: (r) => this.registro.set(r),
      error: (err) => {
        const codigos = extraerCodigos(err);
        if (codigos.includes('EQUIPO_NO_ENCONTRADO')) {
          // El equipo ya no existe: se enseña el error y se vuelve a la búsqueda.
          this.otraBusqueda();
        }
        this.fallarCarga(codigos);
      },
    });
  }

  /** Error al confirmar o borrar (RF30): se muestra y, según el código, se vuelve o se recarga. */
  private fallarEnvio(codigos: string[]): void {
    this.enviando.set(false);
    this.codigos.set(codigos);
    switch (reaccionResultados(codigos)) {
      case 'listaVias':
      case 'listaCompeticiones':
        this.volverALista(codigos);
        break;
      case 'recargar':
        this.cargarRegistro();
        break;
    }
  }

  /** Error al leer (buscador o registro): VIA_NO_ASIGNADA y RESULTADOS_CERRADOS también mandan a la lista. */
  private fallarCarga(codigos: string[]): void {
    const reaccion = reaccionResultados(codigos);
    if (reaccion === 'listaVias' || reaccion === 'listaCompeticiones') {
      this.volverALista(codigos);
    } else {
      this.codigos.set(codigos);
    }
  }

  /** La lista de competiciones del monitor se recarga sola al abrirse; el aviso sobrevive a la navegación. */
  private volverALista(codigos: string[]): void {
    const codigo = codigos.includes('VIA_NO_ASIGNADA') ? 'VIA_NO_ASIGNADA' : 'RESULTADOS_CERRADOS';
    this.avisos.poner('erro.' + codigo);
    void this.router.navigate(['/monitor']);
  }
}
