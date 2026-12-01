import { ComponentFixture, TestBed } from '@angular/core/testing';
import { textoEstilosComponente, token } from '../testing/estilos';
import { QrComponent } from './qr.component';

describe('QrComponent (spec 011, T5: RF25, P20)', () => {
  let fixture: ComponentFixture<QrComponent>;

  function crear(texto: string): SVGElement {
    fixture = TestBed.createComponent(QrComponent);
    fixture.componentRef.setInput('texto', texto);
    fixture.detectChanges();
    return fixture.nativeElement.querySelector('svg');
  }

  it('dibuja un SVG en linea con un cuadrado por modulo oscuro y fondo blanco', () => {
    const svg = crear('https://klasifika.example/p/K7M4XQ2ABCDE');
    const rects = svg.querySelectorAll('rect');
    expect(rects.length).toBeGreaterThan(100); // el fondo + cientos de modulos
    expect(rects[0].classList.contains('qr-fondo')).toBe(true);
    expect(Array.from(rects).slice(1).every((r) => r.classList.contains('qr-modulo'))).toBe(true);
  });

  // El lector necesita negro sobre blanco (D6, D15): el color sale de los tokens, leidos en su sitio.
  it('el QR es negro sobre blanco: las clases usan --qr-claro y --qr-oscuro, que valen blanco y negro', () => {
    crear('https://klasifika.example/p/K7M4XQ2ABCDE');
    const estilos = textoEstilosComponente();
    expect(estilos).toMatch(/\.qr-fondo\S*\s*\{\s*fill:\s*var\(--qr-claro\)/);
    expect(estilos).toMatch(/\.qr-modulo\S*\s*\{\s*fill:\s*var\(--qr-oscuro\)/);
    expect(token('qr-claro')).toBe('#ffffff');
    expect(token('qr-oscuro')).toBe('#000000');
  });

  it('el viewBox es cuadrado y deja un margen de 4 modulos a cada lado', () => {
    const svg = crear('https://klasifika.example/p/K7M4XQ2ABCDE');
    const [, , ancho, alto] = svg.getAttribute('viewBox')!.split(' ').map(Number);
    expect(ancho).toBe(alto);
    // Version 1 = 21 modulos; el menor QR posible ya supera 21 + 8.
    expect(ancho).toBeGreaterThanOrEqual(29);
    const maximo = Math.max(...Array.from(svg.querySelectorAll('rect[width="1"]')).map((r) => Number(r.getAttribute('x'))));
    expect(maximo).toBeLessThan(ancho - 4);
    const minimo = Math.min(...Array.from(svg.querySelectorAll('rect[width="1"]')).map((r) => Number(r.getAttribute('x'))));
    expect(minimo).toBeGreaterThanOrEqual(4);
  });

  it('tiene role="img" y un nombre accesible con la direccion', () => {
    const svg = crear('https://klasifika.example/p/ABC');
    expect(svg.getAttribute('role')).toBe('img');
    expect(svg.getAttribute('aria-label')).toBe('Código QR da clasificación: https://klasifika.example/p/ABC');
  });

  it('otro texto da otro dibujo', () => {
    const a = crear('https://klasifika.example/p/AAAAAAAAAAAA').innerHTML;
    const b = crear('https://klasifika.example/p/BBBBBBBBBBBB').innerHTML;
    expect(a).not.toBe(b);
  });

  it('se genera en el navegador: no hace ninguna peticion de red', () => {
    const peticion = vi.fn();
    const original = globalThis.fetch;
    globalThis.fetch = peticion as unknown as typeof fetch;
    try {
      crear('https://klasifika.example/p/K7M4XQ2ABCDE');
      expect(peticion).not.toHaveBeenCalled();
    } finally {
      globalThis.fetch = original;
    }
  });
});
