"""Genera textura-muro.webp: la rugosidad de la resina de un panel de escalada como baldosa repetible.

Se calcula UNA vez aquí y el navegador solo repite la imagen (plan B de DECISIONES.md: rendimiento primero).

Pasos:
  1. Ruido fino repetible (feTurbulence con stitchTiles) en una baldosa de TAM px.
  2. Se repite 3x3 y se ilumina desde arriba a la izquierda (feDiffuseLighting): cada grano tiene cara clara
     y cara en sombra. Se recorta la baldosa del centro para que los bordes empalmen sin costura.
  3. Se pasa a capa transparente: sombras en negro y brillos en blanco, con opacidad según cuánto se separan
     del gris medio. Así se pone encima de cualquier color del muro sin modos de fusión (lo más barato de pintar).

Uso: python generar_textura.py   (necesita playwright con Chromium, el mismo que usa la memoria)
"""
import base64
from pathlib import Path

from playwright.sync_api import sync_playwright

TAM = 128            # lado de la baldosa en px (con 256 pesaba 69-97 KB)
FRECUENCIA = 0.75    # tamaño del grano: más alto = más fino
RELIEVE = 3          # surfaceScale: altura de los granos
ELEVACION = 45       # altura de la luz en grados: más baja = textura más marcada
INTENSIDAD = 46      # opacidad (0-255) de un grano "típico" (una desviación estándar)
PASO = 16            # la opacidad se redondea a saltos de 16: la transparencia comprime mucho mejor
CALIDAD = 0.85       # calidad WebP

SVG = f"""<svg xmlns="http://www.w3.org/2000/svg" width="{TAM*3}" height="{TAM*3}">
<defs>
  <filter id="ruido" x="0" y="0" width="{TAM}" height="{TAM}" filterUnits="userSpaceOnUse">
    <feTurbulence type="fractalNoise" baseFrequency="{FRECUENCIA}" numOctaves="3" seed="7" stitchTiles="stitch"/>
  </filter>
  <pattern id="baldosa" width="{TAM}" height="{TAM}" patternUnits="userSpaceOnUse">
    <rect width="{TAM}" height="{TAM}" filter="url(#ruido)"/>
  </pattern>
  <filter id="luz" x="0" y="0" width="{TAM*3}" height="{TAM*3}" filterUnits="userSpaceOnUse">
    <feDiffuseLighting in="SourceAlpha" surfaceScale="{RELIEVE}" lighting-color="#fff">
      <feDistantLight azimuth="225" elevation="{ELEVACION}"/>
    </feDiffuseLighting>
  </filter>
</defs>
<g filter="url(#luz)"><rect width="{TAM*3}" height="{TAM*3}" fill="url(#baldosa)"/></g>
</svg>"""

JS = """async ([svg, tam, intensidad, paso, calidad]) => {
  const img = new Image();
  img.src = 'data:image/svg+xml;base64,' + btoa(svg);
  await img.decode();
  const c = document.createElement('canvas');
  c.width = c.height = tam * 3;
  const ctx = c.getContext('2d');
  ctx.drawImage(img, 0, 0);
  const datos = ctx.getImageData(tam, tam, tam, tam);   // baldosa del centro
  const p = datos.data, n = p.length / 4;
  let suma = 0, suma2 = 0;
  for (let i = 0; i < p.length; i += 4) { suma += p[i]; suma2 += p[i] * p[i]; }
  const media = suma / n, desv = Math.sqrt(suma2 / n - media * media) || 1;
  for (let i = 0; i < p.length; i += 4) {
    const d = (p[i] - media) / desv;
    const v = d < 0 ? 0 : 255;
    p[i] = p[i + 1] = p[i + 2] = v;
    p[i + 3] = Math.min(255, Math.round(Math.abs(d) * intensidad / paso) * paso);
  }
  const s = document.createElement('canvas');
  s.width = s.height = tam;
  s.getContext('2d').putImageData(datos, 0, 0);
  return s.toDataURL('image/webp', calidad).split(',')[1];
}"""

def main():
    destino = Path(__file__).with_name("textura-muro.webp")
    with sync_playwright() as pw:
        nav = pw.chromium.launch()
        pagina = nav.new_page()
        b64 = pagina.evaluate(JS, [SVG, TAM, INTENSIDAD, PASO, CALIDAD])
        nav.close()
    destino.write_bytes(base64.b64decode(b64))
    print(f"{destino.name}: {destino.stat().st_size / 1024:.1f} KB")

if __name__ == "__main__":
    main()
