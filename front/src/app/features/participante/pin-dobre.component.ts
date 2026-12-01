import { Component, input, output, signal } from '@angular/core';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

/**
 * Dos campos de PIN (RF10): presentación pura. El padre llama a `enviar()` desde el botón de
 * su formulario; si los dos PIN coinciden se emite el PIN (`pinConfirmado`) y, si no, se
 * muestra el aviso y NO se emite nada. Si el PIN vale (4 cifras, no trivial) lo decide el servidor.
 * El PIN solo vive en estos dos signals mientras se escribe: nunca va a localStorage (RF27).
 */
@Component({
  selector: 'app-pin-dobre',
  imports: [TraducirPipe],
  template: `
    <label for="pin-a">{{ etiqueta() | t }}</label>
    <input
      id="pin-a"
      class="pin-a"
      type="password"
      inputmode="numeric"
      pattern="[0-9]*"
      maxlength="4"
      autocomplete="off"
      [value]="a()"
      (input)="escribirA($event)"
    />
    <label for="pin-b">{{ 'pin.repite' | t }}</label>
    <input
      id="pin-b"
      class="pin-b"
      type="password"
      inputmode="numeric"
      pattern="[0-9]*"
      maxlength="4"
      autocomplete="off"
      [value]="b()"
      (input)="escribirB($event)"
    />
    @if (noCoinciden()) {
      <p class="error" role="alert">{{ 'pin.non_coinciden' | t }}</p>
    }
  `,
  styleUrl: './pin-dobre.component.css',
})
export class PinDobreComponent {
  /** Clave del texto del primer campo ("O teu PIN" al unirse, "PIN novo" tras uno temporal). */
  readonly etiqueta = input('entrada.pin');
  /** Sale solo cuando los dos campos coinciden. */
  readonly pinConfirmado = output<string>();

  protected readonly a = signal('');
  protected readonly b = signal('');
  protected readonly noCoinciden = signal(false);

  protected escribirA(evento: Event): void {
    this.a.set((evento.target as HTMLInputElement).value);
    this.noCoinciden.set(false);
  }

  protected escribirB(evento: Event): void {
    this.b.set((evento.target as HTMLInputElement).value);
    this.noCoinciden.set(false);
  }

  /** Lo llama el formulario del padre al enviar. */
  enviar(): void {
    if (this.a() === this.b()) {
      this.noCoinciden.set(false);
      this.pinConfirmado.emit(this.a());
    } else {
      this.noCoinciden.set(true);
    }
  }
}
