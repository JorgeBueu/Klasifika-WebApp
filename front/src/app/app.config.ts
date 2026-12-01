import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth.interceptor';
import { participanteInterceptor } from './core/participante/participante.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // withComponentInputBinding: los parámetros de la ruta (:id) llegan como input() al componente.
    provideRouter(routes, withComponentInputBinding()),
    // HttpClient con dos interceptores, cada uno solo en sus rutas (D7): el del organizador
    // y el del participante (/api/participante/**).
    provideHttpClient(withInterceptors([authInterceptor, participanteInterceptor])),
  ],
};
