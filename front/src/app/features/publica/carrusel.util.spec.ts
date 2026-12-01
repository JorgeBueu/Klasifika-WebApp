import { CategoriaParticipante } from '../../core/api/modelos';
import {
  arrancar,
  categoriaPorDefecto,
  conEquipos,
  duracionMs,
  filasDePagina,
  paginas,
  Paso,
  siguiente,
  trasLectura,
} from './carrusel.util';

const fila = { equipoId: 1, nombre: 'Rocainómanas', posicion: 1, empate: false, puntos: 10 };
const cat = (categoriaId: number, equipos: number): CategoriaParticipante => ({
  categoriaId,
  nombre: `Cat ${categoriaId}`,
  equipos: Array.from({ length: equipos }, (_, i) => ({ ...fila, equipoId: categoriaId * 100 + i })),
});
const pagina = (categoriaId: number, n: number): Paso => ({ tipo: 'pagina', categoriaId, pagina: n });
const cortinilla = (categoriaId: number): Paso => ({ tipo: 'cortinilla', categoriaId });
const logo: Paso = { tipo: 'logo' };

describe('carrusel.util: categoriaPorDefecto (spec 011, D63)', () => {
  it('la primera categoria con equipos, en el orden de la configuracion', () => {
    expect(categoriaPorDefecto([cat(1, 0), cat(2, 3), cat(3, 5)])).toBe(2);
  });

  it('si todas estan vacias, la primera', () => {
    expect(categoriaPorDefecto([cat(1, 0), cat(2, 0)])).toBe(1);
  });

  it('sin categorias, null', () => {
    expect(categoriaPorDefecto([])).toBeNull();
  });
});

describe('carrusel.util: conEquipos, paginas y filasDePagina (C2, C3, D49)', () => {
  it('conEquipos quita las categorias vacias y conserva el orden', () => {
    expect(conEquipos([cat(1, 2), cat(2, 0), cat(3, 1)]).map((c) => c.categoriaId)).toEqual([1, 3]);
  });

  it('paginas: ceil con minimo de una (Mixta 15 en 12 = 2; vacia = 1)', () => {
    expect(paginas(15, 12)).toBe(2);
    expect(paginas(12, 12)).toBe(1);
    expect(paginas(13, 12)).toBe(2);
    expect(paginas(0, 12)).toBe(1);
  });

  it('filasDePagina: la ultima pagina queda parcial (C3) y una categoria inexistente da vacio', () => {
    const cats = [cat(1, 15)];
    expect(filasDePagina(cats, 1, 0, 12).length).toBe(12);
    expect(filasDePagina(cats, 1, 1, 12).length).toBe(3);
    expect(filasDePagina(cats, 9, 0, 12)).toEqual([]);
  });
});

describe('carrusel.util: arrancar (D48, C8)', () => {
  it('nunca devuelve el logotipo (D48, D75)', () => {
    expect(arrancar([cat(1, 15), cat(2, 9)])).toEqual(cortinilla(1));
    expect(arrancar([cat(1, 15)])).toEqual(pagina(1, 0));
  });

  it('con varias categorias con equipos, cortinilla de la primera con equipos', () => {
    expect(arrancar([cat(1, 0), cat(2, 4), cat(3, 2)])).toEqual(cortinilla(2));
  });

  it('con una sola categoria con equipos, directamente su pagina 0, sin cortinilla (C8, D49)', () => {
    expect(arrancar([cat(1, 0), cat(2, 4), cat(3, 0)])).toEqual(pagina(2, 0));
  });

  it('con todas vacias o sin categorias, null (sin carrusel)', () => {
    expect(arrancar([cat(1, 0), cat(2, 0)])).toBeNull();
    expect(arrancar([])).toBeNull();
  });
});

describe('carrusel.util: siguiente (C1, C3, RF20)', () => {
  const san = [cat(1, 15), cat(2, 9), cat(3, 0)]; // Mixta 15, Feminina 9, Masculina 0 (12 filas)

  it('recorre el ejemplo del San Granito: cortinilla, Mixta 1/2, Mixta 2/2, cortinilla Feminina, Feminina, cortinilla Mixta', () => {
    let p: Paso | null = cortinilla(1);
    const vistos: Paso[] = [];
    for (let i = 0; i < 6; i++) {
      vistos.push(p!);
      p = siguiente(p!, san, 12);
    }
    expect(vistos).toEqual([cortinilla(1), pagina(1, 0), pagina(1, 1), cortinilla(2), pagina(2, 0), logo]);
  });

  it('con varias categorias, tras la ultima pagina de la ultima viene el logotipo y despues la cortinilla de la primera (D75)', () => {
    expect(siguiente(pagina(2, 0), san, 12)).toEqual(logo);
    expect(siguiente(logo, san, 12)).toEqual(cortinilla(1));
    // Entre categorias que no cierran la vuelta no hay logotipo.
    expect(siguiente(pagina(1, 1), san, 12)).toEqual(cortinilla(2));
  });

  it('la categoria vacia no aparece nunca (Masculina)', () => {
    let p: Paso | null = cortinilla(1);
    for (let i = 0; i < 20; i++) {
      expect(p!.tipo === 'logo' ? null : p!.categoriaId).not.toBe(3);
      p = siguiente(p!, san, 12);
    }
  });

  it('una sola categoria con equipos y varias paginas: pagina 1, pagina 2, logotipo, pagina 1, sin cortinilla (C4, C8, D75)', () => {
    const cats = [cat(1, 15), cat(2, 0)];
    expect(siguiente(pagina(1, 0), cats, 12)).toEqual(pagina(1, 1));
    expect(siguiente(pagina(1, 1), cats, 12)).toEqual(logo);
    expect(siguiente(logo, cats, 12)).toEqual(pagina(1, 0));
  });

  it('una sola categoria con equipos y una sola pagina: se queda fija (devuelve el mismo paso)', () => {
    const p = pagina(1, 0);
    expect(siguiente(p, [cat(1, 8)], 12)).toBe(p);
  });

  it('el logotipo no sale si la ultima categoria con equipos queda antes de otra vacia: la vuelta se cierra en la ultima con equipos', () => {
    expect(siguiente(pagina(2, 0), [cat(1, 3), cat(2, 4), cat(3, 0)], 12)).toEqual(logo);
    expect(siguiente(pagina(1, 0), [cat(1, 3), cat(2, 4), cat(3, 0)], 12)).toEqual(cortinilla(2));
  });

  it('tras el logotipo con una sola categoria de varias paginas, su pagina 0; sin categorias con equipos, null', () => {
    expect(siguiente(logo, [cat(1, 15)], 12)).toEqual(pagina(1, 0));
    expect(siguiente(logo, [cat(1, 0)], 12)).toBeNull();
  });

  it('con 1280 x 720 (8 por pagina), Mixta pasa a 2 paginas de 8 y 7', () => {
    const cats = [cat(1, 15), cat(2, 9)];
    expect(siguiente(pagina(1, 0), cats, 8)).toEqual(pagina(1, 1));
    expect(siguiente(pagina(1, 1), cats, 8)).toEqual(cortinilla(2));
    expect(siguiente(pagina(2, 1), cats, 8)).toEqual(logo);
  });

  it('sin categorias con equipos, null', () => {
    expect(siguiente(pagina(1, 0), [cat(1, 0)], 12)).toBeNull();
  });

  it('una categoria que recibe su primer equipo entra en la siguiente vuelta (D49)', () => {
    const antes = [cat(1, 15), cat(2, 9), cat(3, 0)];
    const despues = [cat(1, 15), cat(2, 9), cat(3, 1)];
    // Estando en Feminina, tras su pagina viene la nueva Masculina y despues Mixta.
    expect(siguiente(pagina(2, 0), antes, 12)).toEqual(logo);
    expect(siguiente(pagina(2, 0), despues, 12)).toEqual(cortinilla(3));
    expect(siguiente(cortinilla(3), despues, 12)).toEqual(pagina(3, 0));
    expect(siguiente(pagina(3, 0), despues, 12)).toEqual(logo);
  });
});

describe('carrusel.util: trasLectura (D26, D49)', () => {
  const san = [cat(1, 15), cat(2, 9), cat(3, 0)];

  it('si el paso sigue existiendo devuelve el mismo objeto (conserva la pagina y su tiempo)', () => {
    const p = pagina(1, 1);
    expect(trasLectura(p, san, 12)).toBe(p);
    const c = cortinilla(2);
    expect(trasLectura(c, san, 12)).toBe(c);
  });

  it('si la categoria visible se queda vacia, pasa a la siguiente con equipos, con cortinilla si queda mas de una', () => {
    expect(trasLectura(pagina(2, 0), [cat(1, 15), cat(2, 0), cat(3, 0)], 12)).toEqual(logo); // cierra la vuelta (D75)
    expect(trasLectura(pagina(2, 0), [cat(1, 15), cat(2, 0), cat(3, 4)], 12)).toEqual(cortinilla(3));
  });

  it('si la categoria visible se queda vacia y el salto completa la vuelta, logotipo (D75); si no hay vueltas que cerrar, no', () => {
    expect(trasLectura(pagina(3, 0), [cat(1, 4), cat(2, 5), cat(3, 0)], 12)).toEqual(logo);
    expect(trasLectura(pagina(1, 0), [cat(1, 0), cat(2, 5), cat(3, 4)], 12)).toEqual(cortinilla(2));
    // Una sola categoria con una sola pagina: nunca logotipo.
    expect(trasLectura(pagina(2, 0), [cat(1, 4), cat(2, 0)], 12)).toEqual(pagina(1, 0));
  });

  it('el logotipo se conserva (mismo objeto) si hay alguna categoria con equipos; si no, null (D75)', () => {
    expect(trasLectura(logo, san, 12)).toBe(logo);
    expect(trasLectura(logo, [cat(1, 0), cat(2, 0)], 12)).toBeNull();
  });

  it('si hay menos paginas y la actual ya no existe, pasa a la siguiente categoria', () => {
    expect(trasLectura(pagina(1, 1), [cat(1, 10), cat(2, 9)], 12)).toEqual(cortinilla(2));
  });

  it('si hay menos paginas y es la unica categoria con equipos, vuelve a la primera pagina', () => {
    expect(trasLectura(pagina(1, 1), [cat(1, 10), cat(2, 0)], 12)).toEqual(pagina(1, 0)); // sin logotipo
  });

  it('una cortinilla que se queda con una sola categoria con equipos pasa a su pagina 0 (C8)', () => {
    expect(trasLectura(cortinilla(1), [cat(1, 4), cat(2, 0)], 12)).toEqual(pagina(1, 0));
  });

  it('todas vacias: null (sin carrusel)', () => {
    expect(trasLectura(pagina(1, 0), [cat(1, 0), cat(2, 0)], 12)).toBeNull();
  });
});

describe('carrusel.util: duracionMs (C1, C7)', () => {
  it('cortinilla con animacion: 400 ms de entrada + 2 s a la vista (D52); pagina 10 s', () => {
    expect(duracionMs(cortinilla(1))).toBe(2400);
    expect(duracionMs(cortinilla(1), true)).toBe(2400);
    expect(duracionMs(pagina(1, 0))).toBe(10000);
  });

  it('cortinilla con "reducir movimiento": fija, 2 s', () => {
    expect(duracionMs(cortinilla(1), false)).toBe(2000);
    expect(duracionMs(pagina(1, 0), false)).toBe(10000);
  });

  it('el logotipo dura como la cortinilla: 2400 ms con animacion y 2000 ms fijo (D75)', () => {
    expect(duracionMs(logo)).toBe(2400);
    expect(duracionMs(logo, true)).toBe(2400);
    expect(duracionMs(logo, false)).toBe(2000);
  });
});
