import { describe, expect, it } from 'vitest';
import { px, textoEstilosGlobales, token } from './testing/estilos';

/** Cuántas veces aparece un selector al principio de una regla de `styles.css`. */
function veces(selector: string): number {
  const css = textoEstilosGlobales();
  let total = 0;
  for (const linea of css.split('\n')) {
    if (linea.startsWith(selector + ' {') || linea.startsWith(selector + ',')) total++;
  }
  return total;
}

describe('estilos globales (spec 013)', () => {
  it('RF1: la paleta de siempre y las nuevas variables de color existen con su valor', () => {
    expect(token('principal')).toBe('#0e5a61');
    expect(token('barra')).toBe('#17212b');
    expect(token('superficie')).toBe('#ffffff');
    expect(token('atencion')).toBe('#a4561a');
    expect(token('atencion-fondo')).toBe('#fdeedd');
    expect(token('atencion-borde')).toBe('#f0cfa8');
    expect(token('campo-desactivado')).toBe('#eef1f3');
    expect(token('texto-apagado')).toBe('#6b6b6b');
    expect(token('error-oscuro')).toBe('#831e14');
  });

  it('D6: el QR conserva blanco y negro y el televisor su paleta', () => {
    expect(token('qr-claro')).toBe('#ffffff');
    expect(token('qr-oscuro')).toBe('#000000');
    expect(token('tv-fondo')).not.toBe('');
    expect(token('tv-tarjeta')).not.toBe('');
    expect(token('tv-ouro')).not.toBe('');
    expect(token('tv-apagado')).toBe('#6b7a85');
    expect(token('tv-fondo-podio')).toBe('#243a48');
  });

  it('D1: escala de letra 13 / 15 / 18 / 22 / 28 / 36', () => {
    expect(token('letra-pequena')).toBe('13px');
    expect(token('letra-base')).toBe('15px');
    expect(token('letra-media')).toBe('18px');
    expect(token('letra-titulo')).toBe('22px');
    expect(token('letra-pantalla')).toBe('28px');
    expect(token('letra-destacada')).toBe('36px');
  });

  it('D18 y PB1: texto base 15 en escritorio y 18 en el móvil; botones del móvil a 18', () => {
    expect(token('letra-texto')).toBe('var(--letra-base)');
    expect(token('letra-boton-movil')).toBe('var(--letra-media)');
    const css = textoEstilosGlobales();
    expect(css).toMatch(/\.area-participante\s*\{[^}]*--letra-texto:\s*var\(--letra-media\)/);
  });

  it('D11 y D14: cifras y logotipo', () => {
    expect(token('cifra-codigo')).toBe('40px');
    expect(token('cifra-pin')).toBe('48px');
    expect(token('marca-pequena')).toBe('24px');
    expect(token('marca-media')).toBe('40px');
    expect(token('marca-grande')).toBe('200px');
  });

  it('D19: escala de letra del televisor', () => {
    const esperado: Record<string, string> = {
      '22': '22px',
      '24': '24px',
      '28': '28px',
      '36': '36px',
      '40': '40px',
      '48': '48px',
      '56': '56px',
      '64': '64px',
      '160': '160px',
    };
    for (const [numero, valor] of Object.entries(esperado)) {
      expect(token(`tv-letra-${numero}`)).toBe(valor);
    }
  });

  it('D3 y D21: radios', () => {
    expect(token('radio-pequeno')).toBe('8px');
    expect(token('radio-medio')).toBe('10px');
    expect(token('radio-grande')).toBe('14px');
    expect(token('radio-pildora')).toBe('999px');
    expect(token('radio-circulo')).toBe('50%');
  });

  it('D20: espaciado en múltiplos de 4 y espaciados del televisor', () => {
    expect(token('esp-1')).toBe('4px');
    expect(token('esp-2')).toBe('8px');
    expect(token('esp-3')).toBe('12px');
    expect(token('esp-4')).toBe('16px');
    expect(token('esp-6')).toBe('24px');
    expect(token('esp-8')).toBe('32px');
    expect(token('tv-esp-inferior')).toBe('44px');
    expect(token('tv-esp-lateral')).toBe('64px');
  });

  it('D13: altos de lo pulsable, con los valores de siempre', () => {
    expect(token('alto-compacto')).toBe('30px');
    expect(token('alto-tactil')).toBe('44px');
    expect(token('alto-tactil-grande')).toBe('48px');
    expect(token('alto-barra')).toBe('56px');
    expect(token('alto-campo')).toBe('42px');
    expect(token('alto-campo-compacto')).toBe('36px');
    expect(token('alto-mini')).toBe('34px');
    expect(token('alto-enlace')).toBe('32px');
  });

  it('RF7: cada pieza común aparece una sola vez', () => {
    for (const selector of [
      '.boton',
      '.boton.secundario',
      '.boton.peligro',
      '.boton.secundario.peligro',
      '.boton.grande',
      '.boton.ancho',
      'a.boton',
      '.tarjeta',
      '.campo',
      '.tabla',
      'table.tabla-datos',
      'dialog.dialogo',
    ]) {
      expect(veces(selector), selector).toBe(1);
    }
  });

  it('RF14: el botón usa min-height con el alto táctil de 44 px y el radio medio', () => {
    const css = textoEstilosGlobales();
    const regla = /(?:^|\n)\.boton \{([^}]*)\}/.exec(css);
    expect(regla).not.toBeNull();
    expect(regla![1]).toMatch(/min-height:\s*var\(--alto-tactil\)/);
    expect(regla![1]).toMatch(/border-radius:\s*var\(--radio-medio\)/);
    expect(token('alto-tactil')).toBe('44px');
  });

  it('F3: avisos, diálogo y etiqueta existen con sus variantes', () => {
    const css = textoEstilosGlobales();
    for (const clase of ['aviso-info', 'aviso-atencion', 'aviso-error', 'aviso-exito']) {
      expect(css).toContain(`.${clase}`);
    }
    expect(css).toMatch(/dialog\.dialogo::backdrop/);
    expect(css).toMatch(/\.boton\[aria-pressed='true'\]/);
    expect(css).toMatch(/@media \(max-width: 599px\)/);
  });

  it('D13: la regla .ver-ficha de styles.css usa el token --alto-enlace', () => {
    const regla = /^\.vista-resultados \.ver-ficha \{[^}]*\}/m.exec(textoEstilosGlobales());
    expect(regla).not.toBeNull();
    expect(regla![0]).toMatch(/min-height:\s*var\(--alto-enlace\)/);
    expect(token('alto-enlace')).toBe('32px');
  });

  it('px() resuelve var() con los tokens, también anidados', () => {
    const el = document.createElement('div');
    el.style.setProperty('min-height', 'var(--alto-tactil)');
    document.body.appendChild(el);
    expect(px(el, 'min-height')).toBe(44);
    el.style.setProperty('font-size', 'var(--letra-texto)');
    expect(px(el, 'font-size')).toBe(15);
    el.remove();
  });
});
