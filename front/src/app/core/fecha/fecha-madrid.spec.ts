import { formatearData, formatearDataHora, horaEnMadrid, hoyEnMadrid } from './fecha-madrid';

describe('fecha-madrid', () => {
  it('hoyEnMadrid usa el dia de Madrid, no el del dispositivo (organizador en Canarias, RF9)', () => {
    // 23:30 UTC del 12/11/2026: en Madrid (UTC+1 en invierno) ya son las 00:30 del 13/11.
    expect(hoyEnMadrid(new Date('2026-11-12T23:30:00Z'))).toBe('2026-11-13');
    // 22:30 UTC: en Madrid son las 23:30 del 12/11.
    expect(hoyEnMadrid(new Date('2026-11-12T22:30:00Z'))).toBe('2026-11-12');
  });

  it('hoyEnMadrid tiene en cuenta el horario de verano (UTC+2)', () => {
    expect(hoyEnMadrid(new Date('2027-06-12T22:30:00Z'))).toBe('2027-06-13');
  });

  it('formatearData pasa AAAA-MM-DD a dd/mm/aaaa', () => {
    expect(formatearData('2027-06-13')).toBe('13/06/2027');
  });

  it('formatearDataHora muestra la hora de Madrid', () => {
    expect(formatearDataHora('2027-06-19T08:00:00Z')).toBe('19/06/2027 10:00');
    expect(formatearDataHora('2026-11-12T23:30:00Z')).toBe('13/11/2026 00:30');
  });

  it('horaEnMadrid da HH:MM en la hora de Madrid, no la del dispositivo (D41)', () => {
    expect(horaEnMadrid(new Date('2027-06-12T08:05:00Z'))).toBe('10:05'); // verano, UTC+2
    expect(horaEnMadrid(new Date('2027-01-15T10:00:00Z'))).toBe('11:00'); // invierno, UTC+1
  });

  it('horaEnMadrid usa 00:30 y no 24:30 a medianoche', () => {
    expect(horaEnMadrid(new Date('2026-11-12T23:30:00Z'))).toBe('00:30');
  });

  it('horaEnMadrid sigue el cambio de hora (28/03/2027: a las 02:00 pasan a ser las 03:00)', () => {
    expect(horaEnMadrid(new Date('2027-03-28T00:59:00Z'))).toBe('01:59');
    expect(horaEnMadrid(new Date('2027-03-28T01:00:00Z'))).toBe('03:00');
  });
});
