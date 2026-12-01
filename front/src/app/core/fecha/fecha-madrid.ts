/**
 * Fechas en la hora de Europe/Madrid, sea cual sea la zona del dispositivo (RF9, RF17).
 * Se usa `Intl` y no `new Date().getDate()` porque este último usa la zona del dispositivo:
 * un organizador en Canarias a las 23:30 del 12/11 vería "hoy = 12/11" cuando en Madrid ya es el 13.
 */
const ZONA = 'Europe/Madrid';

function partes(formato: Intl.DateTimeFormat, fecha: Date): (tipo: string) => string {
  const lista = formato.formatToParts(fecha);
  return (tipo) => lista.find((p) => p.type === tipo)?.value ?? '';
}

/** El día de hoy en Madrid como `AAAA-MM-DD` (el formato del `<input type="date">` y del `min`). */
export function hoyEnMadrid(ahora: Date = new Date()): string {
  const formato = new Intl.DateTimeFormat('en-GB', {
    timeZone: ZONA,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  });
  const p = partes(formato, ahora);
  return `${p('year')}-${p('month')}-${p('day')}`;
}

/** `'2027-06-13'` -> `'13/06/2027'`. Se parte el texto a mano: sin `Date`, no hay zonas horarias que estropeen el día. */
export function formatearData(fecha: string): string {
  const [anho, mes, dia] = fecha.split('-');
  return `${dia}/${mes}/${anho}`;
}

/** `'2027-06-19T08:00:00Z'` -> `'19/06/2027 10:00'` (hora de Madrid, 24 horas). */
export function formatearDataHora(iso: string): string {
  const formato = new Intl.DateTimeFormat('en-GB', {
    timeZone: ZONA,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  });
  const p = partes(formato, new Date(iso));
  return `${p('day')}/${p('month')}/${p('year')} ${p('hour')}:${p('minute')}`;
}

/** `new Date('2027-06-12T08:05:00Z')` -> `'10:05'`: la hora de Madrid en `HH:MM`, de 00:00 a 23:59 (spec 011, D41, P24). */
export function horaEnMadrid(fecha: Date = new Date()): string {
  const formato = new Intl.DateTimeFormat('en-GB', {
    timeZone: ZONA,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  });
  const p = partes(formato, fecha);
  return `${p('hour')}:${p('minute')}`;
}
