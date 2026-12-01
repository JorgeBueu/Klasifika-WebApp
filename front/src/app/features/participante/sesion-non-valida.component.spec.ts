import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { GL } from '../../core/i18n/gl';
import { SesionNonValidaComponent } from './sesion-non-valida.component';

describe('SesionNonValidaComponent', () => {
  function abrir(): HTMLElement {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(SesionNonValidaComponent);
    fixture.detectChanges();
    return fixture.nativeElement;
  }

  it('muestra el texto neutro (RF23): codigo de inscricion, PIN y organizacion, sin "equipo"', () => {
    const texto = GL['sesion.non_valida'];
    expect(texto).toContain('código de inscrición');
    expect(texto.toLowerCase()).not.toContain('equipo');
    expect(texto).toContain('PIN');
    expect(texto).toContain('organización');
    expect(abrir().querySelector('.texto')!.textContent).toContain(texto);
  });

  it('no atribuye la causa a un solo motivo (no habla de "outro móbil")', () => {
    expect(GL['sesion.non_valida']).not.toContain('noutro');
  });

  it('tiene el boton que lleva a /entrar', () => {
    const enlace = abrir().querySelector('a')!;
    expect(enlace.getAttribute('href')).toBe('/entrar');
    expect(enlace.textContent).toContain('Escribir o código de inscrición');
  });
});
