import { Routes } from '@angular/router';
import { monitorGuard, organizadorGuard } from './core/auth/auth.guard';
import { redirigirInicio } from './core/inicio/inicio';
import { MarcoComponent } from './core/layout/marco.component';
import { participanteGuard } from './core/participante/participante.guard';
import { AccesoComponent } from './features/acceso/acceso.component';
import { CompeticionComponent } from './features/competiciones/competicion/competicion.component';
import { coincidirCompeticion } from './features/competiciones/competicion/competicion.routes';
import { ListaCompeticionesComponent } from './features/competiciones/lista-competiciones.component';
import { AreaCompeticionComponent } from './features/participante/area-competicion.component';
import { BloquesComponent } from './features/participante/bloques.component';
import { ClasificacionParticipanteComponent } from './features/participante/clasificacion-participante.component';
import { BienvenidaComponent } from './features/participante/bienvenida.component';
import { CompeticionRematadaComponent } from './features/participante/competicion-rematada.component';
import { EntradaComponent } from './features/participante/entrada.component';
import { MarcoParticipanteComponent } from './features/participante/marco-participante.component';
import { PuntosComponent } from './features/participante/puntos.component';
import { ViasParticipanteComponent } from './features/participante/vias-participante.component';
import { SesionNonValidaComponent } from './features/participante/sesion-non-valida.component';
import { CompeticionesMonitorComponent } from './features/monitor/competiciones-monitor.component';
import { MarcoMonitorComponent } from './features/monitor/marco-monitor.component';
import { ViaMonitorComponent } from './features/monitor/via-monitor.component';
import { ClasificacionPublicaComponent } from './features/publica/clasificacion-publica.component';
import { PantallaPublicaComponent } from './features/publica/pantalla-publica.component';

export const routes: Routes = [
  // La dirección principal decide según las sesiones guardadas (RF29).
  { path: '', pathMatch: 'full', redirectTo: redirigirInicio },
  { path: 'acceso', component: AccesoComponent },
  // Clasificación pública (spec 011, P11, PA4): sin sesión y fuera de los marcos (ni cabecera del participante
  // ni barra del organizador). El código llega como input (`withComponentInputBinding`).
  { path: 'p/:codigo', component: ClasificacionPublicaComponent },
  { path: 'p/:codigo/pantalla', component: PantallaPublicaComponent },
  {
    // Área del participante (móvil): marco con la cabecera fija "<nome> · <equipo>" (RF42).
    path: '',
    component: MarcoParticipanteComponent,
    children: [
      { path: 'entrar', component: EntradaComponent },
      { path: 'c/:codigo', component: EntradaComponent }, // enlace del código (RF9)
      { path: 'participante/sesion-non-valida', component: SesionNonValidaComponent },
      { path: 'participante/competicion-rematada', component: CompeticionRematadaComponent },
      {
        // Bienvenida y área de la competición (spec 010): "Bloques", "Vías", "Puntos" y "Clasificación" son hijas
        // de un mismo padre, así la barra inferior y la marca "Finalizada" se conservan al cambiar de pestaña.
        path: 'participante',
        canActivate: [participanteGuard],
        children: [
          { path: '', pathMatch: 'full', component: BienvenidaComponent },
          {
            path: '',
            component: AreaCompeticionComponent,
            children: [
              { path: 'bloques', component: BloquesComponent },
              { path: 'vias', component: ViasParticipanteComponent },
              { path: 'puntos', component: PuntosComponent },
              { path: 'clasificacion', component: ClasificacionParticipanteComponent },
            ],
          },
        ],
      },
    ],
  },
  {
    // Todo lo que cuelga de aquí lleva el marco (barra lateral) y exige sesión de organizador.
    path: '',
    component: MarcoComponent,
    canActivate: [organizadorGuard],
    children: [
      { path: 'competiciones', component: ListaCompeticionesComponent },
      // Una sola pantalla por competición (spec 003) con el apartado (paso o pestaña) en la dirección
      // (spec 006): `competiciones/:id` y `competiciones/:id/:apartado`, incluida la antigua `.../parellas`.
      { matcher: coincidirCompeticion, component: CompeticionComponent },
    ],
  },
  {
    // Área del monitor (móvil, spec 005): marco con su nombre y "Pechar sesión"; solo rol MONITOR.
    path: 'monitor',
    component: MarcoMonitorComponent,
    canActivate: [monitorGuard],
    children: [
      { path: '', component: CompeticionesMonitorComponent },
      // Registro de una vía (RF25 a RF30): buscador y pantalla de registro.
      { path: 'competiciones/:id/vias/:pruebaId', component: ViaMonitorComponent },
    ],
  },
  { path: '**', redirectTo: '' },
];
