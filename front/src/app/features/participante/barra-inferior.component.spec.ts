import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { BarraInferiorComponent } from './barra-inferior.component';

@Component({ template: '' })
class VaciaComponent {}

describe('BarraInferiorComponent (RF1, RF2)', () => {
  async function pintar(ruta: string, finalizada = false): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'participante/bloques', component: VaciaComponent },
          { path: 'participante/vias', component: VaciaComponent },
          { path: 'participante/puntos', component: VaciaComponent },
          { path: 'participante/clasificacion', component: VaciaComponent },
        ]),
      ],
    });
    await TestBed.inject(Router).navigateByUrl(ruta);
    const fixture = TestBed.createComponent(BarraInferiorComponent);
    fixture.componentRef.setInput('finalizada', finalizada);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const enlaces = (el: HTMLElement) => Array.from(el.querySelectorAll('a'));

  it('en EN_CURSO, cuatro pestañas en orden: Bloques, Vías, Puntos, Clasificación', async () => {
    const el = await pintar('/participante/bloques');
    expect(enlaces(el).map((a) => a.getAttribute('href'))).toEqual([
      '/participante/bloques',
      '/participante/vias',
      '/participante/puntos',
      '/participante/clasificacion',
    ]);
    expect(enlaces(el).map((a) => a.textContent!.trim())).toEqual(['Bloques', 'Vías', 'Puntos', 'Clasificación']);
  });

  it('en FINALIZADA, solo Puntos y Clasificación (D25)', async () => {
    const el = await pintar('/participante/clasificacion', true);
    expect(enlaces(el).map((a) => a.textContent!.trim())).toEqual(['Puntos', 'Clasificación']);
  });

  it('solo la pestaña de la ruta actual lleva la clase activa y aria-current="page"', async () => {
    const el = await pintar('/participante/puntos');
    expect(enlaces(el).map((a) => a.classList.contains('activa'))).toEqual([false, false, true, false]);
    expect(enlaces(el).map((a) => a.getAttribute('aria-current'))).toEqual([null, null, 'page', null]);
  });

  it('la barra tiene nombre accesible y cada icono va oculto a los lectores', async () => {
    const el = await pintar('/participante/bloques');
    expect(el.querySelector('nav')!.getAttribute('aria-label')).toBe('Pantallas da competición');
    const iconos = Array.from(el.querySelectorAll('svg'));
    expect(iconos.length).toBe(4);
    expect(iconos.every((s) => s.getAttribute('aria-hidden') === 'true')).toBe(true);
  });
});
