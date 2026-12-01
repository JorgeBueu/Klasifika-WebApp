import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CompeticionesService } from '../../core/api/competiciones.service';
import { extraerCodigos } from '../../core/api/errores';
import { AvisoService } from '../../core/avisos/aviso.service';
import { CompeticionResumen } from '../../core/api/modelos';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { hoyEnMadrid } from '../../core/fecha/fecha-madrid';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';
import { DialogoEliminarCompeticionComponent } from './dialogo-eliminar-competicion.component';

/** Lista de competiciones de la organización (RF14) y formulario para crear una (RF13). */
@Component({
  selector: 'app-lista-competiciones',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    DatePipe,
    TraducirPipe,
    MensajesErrorComponent,
    DialogoEliminarCompeticionComponent,
  ],
  templateUrl: './lista-competiciones.component.html',
  styleUrl: './lista-competiciones.component.css',
})
export class ListaCompeticionesComponent implements OnInit {
  private readonly servicio = inject(CompeticionesService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisoService);

  protected readonly competiciones = signal<CompeticionResumen[]>([]);
  protected readonly cargando = signal(true);
  protected readonly codigosLista = signal<string[]>([]);
  protected readonly codigosCrear = signal<string[]>([]);
  protected readonly creando = signal(false);
  /** Aviso que dejó otra pantalla (por ejemplo, "la competición ya no existe", RF13): clave de `gl.ts`. */
  protected readonly aviso = signal<string | null>(null);

  /** Competición cuyo diálogo de eliminar está abierto (null = cerrado). */
  protected readonly eliminando = signal<CompeticionResumen | null>(null);
  /**
   * Mínimo del selector de fecha: "hoy" en Madrid (RF9). Es solo una ayuda; quien manda es el servidor.
   * Es una signal que se recalcula al poner el foco en el campo: si la pantalla queda abierta pasada
   * la medianoche de Madrid, al abrir el selector ya es el día nuevo.
   */
  protected readonly hoy = signal(hoyEnMadrid());

  protected actualizarHoy(): void {
    this.hoy.set(hoyEnMadrid());
  }

  protected readonly form = inject(FormBuilder).nonNullable.group({
    nombre: '',
    fechaEvento: '',
  });

  ngOnInit(): void {
    // Se toma (y se borra) una sola vez: al volver a la lista no se repite.
    this.aviso.set(this.avisos.tomar());
    this.cargar();
  }

  private cargar(): void {
    this.servicio.listar().subscribe({
      next: (lista) => {
        this.competiciones.set(lista);
        this.cargando.set(false);
      },
      error: (err) => {
        this.codigosLista.set(extraerCodigos(err));
        this.cargando.set(false);
      },
    });
  }

  /** "Eliminar" solo abre el diálogo: no se envía nada hasta que se confirme (RF3). */
  protected pedirEliminar(c: CompeticionResumen): void {
    this.eliminando.set(c);
  }

  protected cancelarEliminar(): void {
    this.eliminando.set(null);
  }

  protected confirmarEliminar(): void {
    const c = this.eliminando();
    if (!c) {
      return;
    }
    this.eliminando.set(null);
    this.codigosLista.set([]);
    this.servicio.eliminar(c.id).subscribe({
      // Va bien: la fila se quita sin recargar (RF6).
      next: () => this.quitar(c.id),
      error: (err) => {
        const codigos = extraerCodigos(err);
        if (codigos.includes('COMPETICION_NO_ENCONTRADA')) {
          // Ya no existe (otro organizador la eliminó): se quita igualmente.
          this.quitar(c.id);
          this.codigosLista.set(codigos);
        } else if (codigos.includes('COMPETICION_NO_ELIMINABLE')) {
          // Otro organizador la empezó: se recarga la lista para ver su estado real.
          // `cargar()` no borra el mensaje, así que sigue visible.
          this.codigosLista.set(codigos);
          this.cargar();
        } else {
          this.codigosLista.set(codigos);
        }
      },
    });
  }

  private quitar(id: number): void {
    this.competiciones.update((lista) => lista.filter((c) => c.id !== id));
  }

  protected crear(): void {
    const { nombre, fechaEvento } = this.form.getRawValue();
    this.creando.set(true);
    this.codigosCrear.set([]);
    // Una fecha vacía se envía como null para que el servidor responda FECHA_EVENTO_INVALIDA.
    this.servicio.crear({ nombre, fechaEvento: fechaEvento || null }).subscribe({
      next: (nueva) => {
        // Va bien: se pasa directamente a configurar la competición recién creada (RF13).
        this.creando.set(false);
        this.router.navigate(['/competiciones', nueva.id]);
      },
      error: (err) => {
        // Va mal: el formulario conserva lo escrito (RF38).
        this.codigosCrear.set(extraerCodigos(err));
        this.creando.set(false);
      },
    });
  }
}
