import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { TraducirPipe } from '../i18n/traducir.pipe';

/** Marco de las pantallas privadas: barra lateral (como el boceto) y el contenido a la derecha. */
@Component({
  selector: 'app-marco',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TraducirPipe],
  templateUrl: './marco.component.html',
  styleUrl: './marco.component.css',
})
export class MarcoComponent {
  protected readonly auth = inject(AuthService);
}
