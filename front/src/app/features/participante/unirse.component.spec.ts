import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GL } from '../../core/i18n/gl';
import { DatosUnirse, UnirseComponent } from './unirse.component';

describe('UnirseComponent', () => {
  let fixture: ComponentFixture<UnirseComponent>;
  let el: HTMLElement;

  const escribir = (input: HTMLInputElement, valor: string) => {
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  };

  function abrir(individual?: boolean) {
    fixture = TestBed.createComponent(UnirseComponent);
    fixture.componentRef.setInput('organizacion', 'Bonobo');
    if (individual !== undefined) {
      fixture.componentRef.setInput('individual', individual);
    }
    el = fixture.nativeElement;
    fixture.detectChanges();
  }

  it('con individual no hay campo de nombre y la privacidad habla de "os teus resultados"', () => {
    abrir(true);
    expect(el.querySelector('#nome')).toBeNull();
    expect(el.querySelector('h2')!.textContent).toContain(GL['entrada.individual.entrar']);
    expect(el.querySelector('.privacidade')!.textContent).toContain('os teus resultados');
    expect(el.querySelector('.privacidade')!.textContent).toContain('Bonobo trata o teu nome');
  });

  it('avisa de que el nombre y los puntos saldrán en la clasificación, por parejas (RF31)', () => {
    abrir();
    const textos = Array.from(el.querySelectorAll('.privacidade')).map((p) => p.textContent!.trim());
    expect(textos).toContain(GL['entrada.clasificacion_publica']);
    expect(textos).not.toContain(GL['entrada.clasificacion_publica.individual']);
  });

  it('por parejas, el texto menciona al público, la proyección y la ligazón pública (spec 011, RF28)', () => {
    abrir();
    const textos = Array.from(el.querySelectorAll('.privacidade')).map((p) => p.textContent!.trim());
    expect(textos).toContain(
      'O nome do equipo e os seus puntos aparecerán na clasificación, á vista do resto de participantes e do público: proxéctase no rocódromo e pódese consultar cunha ligazón pública.',
    );
  });

  it('en individual, el texto menciona al público y no habla de equipo (spec 011, RF28)', () => {
    abrir(true);
    const textos = Array.from(el.querySelectorAll('.privacidade')).map((p) => p.textContent!.trim());
    const nuevo = textos.find((t) => t.startsWith('O teu nome e os teus puntos'))!;
    expect(nuevo).toBe(
      'O teu nome e os teus puntos aparecerán na clasificación, á vista do resto de participantes e do público: proxéctase no rocódromo e pódese consultar cunha ligazón pública.',
    );
    expect(nuevo).not.toMatch(/equipo|parella/i);
  });

  it('y en individual, con el texto de "O teu nome e os teus puntos" (RF31)', () => {
    abrir(true);
    const textos = Array.from(el.querySelectorAll('.privacidade')).map((p) => p.textContent!.trim());
    expect(textos).toContain(GL['entrada.clasificacion_publica.individual']);
    expect(textos).not.toContain(GL['entrada.clasificacion_publica']);
  });

  it('con individual envia nombre null, la talla y el PIN', () => {
    abrir(true);
    const enviados: DatosUnirse[] = [];
    fixture.componentInstance.enviar.subscribe((d) => enviados.push(d));
    const select = el.querySelector<HTMLSelectElement>('#talla')!;
    select.value = 'M';
    select.dispatchEvent(new Event('change'));
    escribir(el.querySelector<HTMLInputElement>('input.pin-a')!, '4827');
    escribir(el.querySelector<HTMLInputElement>('input.pin-b')!, '4827');
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect(enviados).toEqual([{ nombre: null, tallaCamiseta: 'M', pin: '4827' }]);
  });

  it('sin individual, como hoy: campo de nombre y privacidad del equipo', () => {
    abrir();
    expect(el.querySelector('#nome')).toBeTruthy();
    expect(el.querySelector('h2')!.textContent).toContain(GL['entrada.unirme']);
    expect(el.querySelector('.privacidade')!.textContent).toContain('os resultados do equipo');
  });
});
