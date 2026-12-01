import { Component, computed, input } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { TraducirPipe } from '../../core/i18n/traducir.pipe';

type Icono = 'bloque' | 'via' | 'puntos' | 'clasificacion';

interface Pestana {
  ruta: string;
  clave: string;
  icono: Icono;
}

const TODAS: Pestana[] = [
  { ruta: '/participante/bloques', clave: 'participante.pestana.bloques', icono: 'bloque' },
  { ruta: '/participante/vias', clave: 'participante.pestana.vias', icono: 'via' },
  { ruta: '/participante/puntos', clave: 'participante.pestana.puntos', icono: 'puntos' },
  { ruta: '/participante/clasificacion', clave: 'participante.pestana.clasificacion', icono: 'clasificacion' },
];

/**
 * Barra inferior fija del participante (RF1, RF2, plan P19 y P20): una pestaña por pantalla, con icono y el
 * texto debajo. En EN_CURSO son cuatro; en FINALIZADA solo "Puntos" y "Clasificación" (D25).
 * Los iconos son SVG en línea (sin librería), con `currentColor` y ocultos a los lectores de pantalla.
 */
@Component({
  selector: 'app-barra-inferior',
  imports: [RouterLink, RouterLinkActive, TraducirPipe],
  template: `
    <nav class="barra-inferior" [attr.aria-label]="'participante.barra' | t">
      @for (p of pestanas(); track p.ruta) {
        <a [routerLink]="p.ruta" routerLinkActive="activa" ariaCurrentWhenActive="page">
          <svg
            width="24"
            height="24"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            @switch (p.icono) {
              @case ('bloque') {
                <!-- Presa: una piedra irregular -->
                <path d="M5 15c-1-4 2-9 7-9s8 3 7 8c-1 4-5 5-9 5-3 0-4.500-1.500-5-4z" />
              }
              @case ('via') {
                <!-- Vía: línea con presas -->
                <path d="M12 3v18" />
                <circle cx="12" cy="7" r="2" />
                <circle cx="12" cy="13" r="2" />
                <circle cx="12" cy="19" r="1.500" />
              }
              @case ('puntos') {
                <!-- Estrella -->
                <path d="M12 3l2.700 5.600 6.100.8-4.500 4.200 1.100 6.100L12 16.800 6.600 19.700l1.100-6.100L3.200 9.400l6.100-.8z" />
              }
              @case ('clasificacion') {
                <!-- Podio -->
                <path d="M3 21h18" />
                <path d="M9 21V11h6v10" />
                <path d="M3 21v-6h6" />
                <path d="M15 21v-4h6v4" />
              }
            }
          </svg>
          <span>{{ p.clave | t }}</span>
        </a>
      }
    </nav>
  `,
  styleUrl: './barra-inferior.component.css',
})
export class BarraInferiorComponent {
  /** En FINALIZADA la barra solo lleva "Puntos" y "Clasificación" (D25). */
  readonly finalizada = input(false);

  protected readonly pestanas = computed(() =>
    this.finalizada() ? TODAS.filter((p) => p.icono === 'puntos' || p.icono === 'clasificacion') : TODAS,
  );
}
