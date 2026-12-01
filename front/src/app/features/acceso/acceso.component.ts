import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { extraerCodigos } from '../../core/api/errores';
import { AuthService } from '../../core/auth/auth.service';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';
import { MensajesErrorComponent } from '../../shared/mensajes-error.component';

/** Pantalla de acceso (RF36). Si falla, muestra el error y conserva lo escrito (RF38). */
@Component({
  selector: 'app-acceso',
  imports: [ReactiveFormsModule, TraducirPipe, MensajesErrorComponent],
  templateUrl: './acceso.component.html',
  styleUrl: './acceso.component.css',
})
export class AccesoComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  // Formulario reactivo: el estado de los campos vive en este objeto.
  protected readonly form = inject(FormBuilder).nonNullable.group({
    nombreUsuario: '',
    contrasena: '',
  });

  // Signals: la plantilla se repinta sola cuando cambian.
  protected readonly codigosError = signal<string[]>([]);
  protected readonly enviando = signal(false);

  protected entrar(): void {
    this.enviando.set(true);
    this.codigosError.set([]);
    this.auth.login(this.form.getRawValue()).subscribe({
      // El monitor entra en su pantalla; el organizador, en la lista de competiciones.
      next: () => this.router.navigate([this.auth.rol() === 'MONITOR' ? '/monitor' : '/competiciones']),
      error: (err) => {
        // El formulario NO se reinicia: el usuario conserva lo que había escrito.
        this.codigosError.set(extraerCodigos(err));
        this.enviando.set(false);
      },
    });
  }
}
