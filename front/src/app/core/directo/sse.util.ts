export interface EventoSse {
  evento: string;
  datos: string;
}

/**
 * Separa el texto recibido del canal en eventos completos. Un evento SSE son líneas `campo: valor`
 * terminadas por una línea en blanco; lo que aún no la tiene (porque el trozo se cortó a medias) se
 * devuelve en `resto` para pegarle el trozo siguiente. Ignora los comentarios (líneas con ":" al
 * principio, como el latido) y acepta `\n` y `\r\n`.
 */
export function parsearSse(buffer: string): { eventos: EventoSse[]; resto: string } {
  const bloques = buffer.replace(/\r\n/g, '\n').split('\n\n');
  // El último trozo no acaba en línea en blanco: está incompleto (o vacío).
  const resto = bloques.pop() ?? '';
  const eventos: EventoSse[] = [];
  for (const bloque of bloques) {
    let evento = 'message';
    const datos: string[] = [];
    let hay = false;
    for (const linea of bloque.split('\n')) {
      if (linea === '' || linea.startsWith(':')) {
        continue;
      }
      const i = linea.indexOf(':');
      const campo = i < 0 ? linea : linea.slice(0, i);
      const valor = i < 0 ? '' : linea.slice(i + 1).replace(/^ /, '');
      if (campo === 'event') {
        evento = valor;
        hay = true;
      } else if (campo === 'data') {
        datos.push(valor);
        hay = true;
      }
    }
    if (hay) {
      eventos.push({ evento, datos: datos.join('\n') });
    }
  }
  // Si el buffer original usaba \r\n, el resto ya está normalizado salvo que lo devolvamos tal cual.
  return { eventos, resto: buffer.includes('\r\n') ? resto.replace(/\n/g, '\r\n') : resto };
}
