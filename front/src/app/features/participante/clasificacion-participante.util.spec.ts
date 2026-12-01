import { clasificacionParticipantePrueba } from '../../testing/datos-prueba';
import { categoriaVisible } from './clasificacion-participante.util';

describe('categoriaVisible (RF6, D3, D54)', () => {
  const c = clasificacionParticipantePrueba(); // propia: Mixta (1); también Feminina (2)

  it('por defecto, la categoría propia', () => {
    expect(categoriaVisible(c, null, null)).toBe(1);
    expect(categoriaVisible(c, null, 1)).toBe(1);
  });

  it('la categoría elegida a mano manda mientras exista y la propia no haya cambiado', () => {
    expect(categoriaVisible(c, 2, 1)).toBe(2);
  });

  it('una elegida que ya no existe vuelve a la propia', () => {
    expect(categoriaVisible(c, 99, 1)).toBe(1);
  });

  it('si la propia cambió desde la lectura anterior, salta a la nueva aunque hubiera otra elegida (D54)', () => {
    expect(categoriaVisible(c, 2, 2)).toBe(1);
  });

  it('sin propia (o inexistente), la primera', () => {
    expect(categoriaVisible({ ...c, categoriaId: null }, null, null)).toBe(1);
    expect(categoriaVisible({ ...c, categoriaId: 99 }, null, null)).toBe(1);
  });

  it('sin categorías, null', () => {
    expect(categoriaVisible({ ...c, categorias: [] }, 2, 1)).toBeNull();
  });
});
