// Comprobación de estilos de la spec 013 (sin dependencias).
// Uso: npm run estilos -- [archivos o carpetas]   (sin argumentos revisa src/app y src/styles.css)
// Escribe "archivo:línea: regla" por cada hallazgo y termina con código 1 si hay alguno.
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

const raiz = process.cwd();
const hallazgos = [];

// Nombres de color en CSS que no deben escribirse a mano (usar una variable).
const NOMBRES_COLOR =
  'white|black|red|green|blue|gray|grey|orange|yellow|purple|pink|brown|silver|gold|teal|navy|maroon|olive|lime|aqua|cyan|magenta';
const PROPIEDADES_COLOR =
  'color|background|background-color|border|border-color|border-top|border-bottom|border-left|border-right|outline|outline-color|fill|stroke|box-shadow';
const PROPIEDADES_MEDIDA =
  'font-size|border-radius|margin|margin-top|margin-right|margin-bottom|margin-left|padding|padding-top|padding-right|padding-bottom|padding-left|gap|row-gap|column-gap|inset|top|right|bottom|left|min-height|height';

const reColorNombre = new RegExp(`(?:^|[\\s;{])(?:${PROPIEDADES_COLOR})\\s*:[^;]*\\b(?:${NOMBRES_COLOR})\\b`, 'i');
const reMedida = new RegExp(`(?:^|[\\s;{])(${PROPIEDADES_MEDIDA})\\s*:\\s*([^;]+)`);

function archivosDe(ruta) {
  const info = statSync(ruta);
  if (info.isFile()) return [ruta];
  const salida = [];
  for (const nombre of readdirSync(ruta)) {
    const completa = join(ruta, nombre);
    if (statSync(completa).isDirectory()) salida.push(...archivosDe(completa));
    else salida.push(completa);
  }
  return salida;
}

// Sustituye los comentarios por espacios (conserva los saltos de línea para no perder los números de línea).
function sinComentarios(texto, esTs) {
  let t = texto.replace(/\/\*[\s\S]*?\*\//g, (m) => m.replace(/[^\n]/g, ' '));
  if (esTs) t = t.replace(/(^|[^:'"`])\/\/.*$/gm, (m, p) => p);
  return t;
}

function avisar(archivo, linea, regla) {
  hallazgos.push(`${relative(raiz, archivo).replaceAll(String.fromCharCode(92), '/')}:${linea}: ${regla}`);
}

function revisar(archivo) {
  const nombre = archivo.replaceAll(String.fromCharCode(92), '/');
  const esCss = nombre.endsWith('.css');
  const esTs = nombre.endsWith('.ts') && !nombre.endsWith('.spec.ts') && !nombre.includes('/testing/');
  if (!esCss && !esTs) return;

  const original = readFileSync(archivo, 'utf8');
  const lineasOriginales = original.split('\n');
  const lineas = sinComentarios(original, esTs).split('\n');
  const esStylesGlobal = nombre.endsWith('src/styles.css');
  let dentroDeRoot = false;

  lineas.forEach((linea, i) => {
    const n = i + 1;

    if (esTs && nombre.endsWith('.component.ts') && /^\s*styles\s*:/.test(linea)) {
      avisar(archivo, n, 'styles: en el componente (usar styleUrl con un .css)');
    }

    if (esStylesGlobal) {
      if (/^\s*:root\s*\{/.test(linea)) dentroDeRoot = true;
      else if (dentroDeRoot && /^\s*\}/.test(linea)) {
        dentroDeRoot = false;
        return;
      }
      if (dentroDeRoot) return;
    }

    if (/#[0-9a-fA-F]{3,8}(?![\w-])/.test(linea.replace(/&#\d+;/g, '')) && /(^|[^\w&])#[0-9a-fA-F]{3,8}(?![\w-])/.test(linea)) {
      avisar(archivo, n, 'color hexadecimal escrito a mano (usar una variable)');
    }
    if (/\brgba?\(/.test(linea)) avisar(archivo, n, 'rgb()/rgba() escrito a mano (usar una variable)');
    if (reColorNombre.test(linea)) avisar(archivo, n, 'nombre de color escrito a mano (usar una variable)');

    if (esCss && !/\/\*\s*medida\s*\*\//.test(lineasOriginales[i])) {
      const m = reMedida.exec(linea);
      if (m) {
        const valor = m[2];
        const numeros = [...valor.matchAll(/(-?\d*\.?\d+)(px|rem|em)\b/g)];
        const malos = numeros.filter((x) => {
          const v = parseFloat(x[1]);
          if (v === 0) return false;
          if (m[1].startsWith('margin') && (x[1] === '-1' || x[1] === '-1.5')) return false;
          return true;
        });
        if (malos.length > 0) avisar(archivo, n, `${m[1]}: medida escrita a mano (usar un token o marcar con /* medida */)`);
      }
    }
  });
}

const argumentos = process.argv.slice(2);
const rutas = argumentos.length > 0 ? argumentos : ['src/app', 'src/styles.css'];
for (const ruta of rutas) {
  for (const archivo of archivosDe(ruta)) revisar(archivo);
}

if (hallazgos.length > 0) {
  console.log(hallazgos.join('\n'));
  console.log(`\n${hallazgos.length} aviso(s).`);
  process.exit(1);
}
console.log('Estilos: sin avisos.');
