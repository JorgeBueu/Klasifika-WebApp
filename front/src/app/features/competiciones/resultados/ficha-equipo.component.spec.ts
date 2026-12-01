import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FichaEquipo } from '../../../core/api/modelos';
import { fichaEquipoPrueba } from '../../../testing/datos-prueba';
import { FichaEquipoComponent } from './ficha-equipo.component';

describe('FichaEquipoComponent (spec 009, T4)', () => {
  let fixture: ComponentFixture<FichaEquipoComponent>;
  let el: HTMLElement;

  function pintar(ficha: FichaEquipo = fichaEquipoPrueba(), editable = true, individual = false) {
    fixture = TestBed.createComponent(FichaEquipoComponent);
    fixture.componentRef.setInput('ficha', ficha);
    fixture.componentRef.setInput('editable', editable);
    fixture.componentRef.setInput('individual', individual);
    fixture.detectChanges();
    el = fixture.nativeElement;
  }

  const prueba = (id: number) => el.querySelector(`[data-prueba="${id}"]`) as HTMLElement;
  /** Texto visible con un espacio entre elementos (Angular quita los blancos entre etiquetas). */
  const limpio = (e: Element | null) => e?.innerHTML.replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim();

  describe('cabecera única (RF11)', () => {
    it('es una sola .cabecera-ficha con nombre, categoría, posición y puntos totales', () => {
      pintar();
      expect(el.querySelectorAll('.cabecera-ficha').length).toBe(1);
      const c = el.querySelector('.cabecera-ficha')!;
      expect(c.querySelector('h2')!.textContent!.trim()).toBe('Rocainómanas');
      expect(limpio(c.querySelector('.categoria'))).toBe('Mixta');
      expect(limpio(c)).toContain('Posición: 1.º');
      expect(limpio(c)).toContain('Puntos totais');
      expect(limpio(c.querySelector('.etiqueta.total.grande'))).toBe('20 pts');
      expect(c.querySelector('.empate')).toBeNull();
    });

    it('con empate muestra la etiqueta "Empate"', () => {
      pintar(fichaEquipoPrueba({ empate: true }));
      expect(limpio(el.querySelector('.cabecera-ficha .empate'))).toBe('Empate');
    });

    it('"Empate" va en la línea de "Puntos totais", antes de la etiqueta de puntos, y no junto a la posición', () => {
      pintar(fichaEquipoPrueba({ empate: true }));
      expect(el.querySelector('.cabecera-ficha .posicion .empate')).toBeNull();
      expect(limpio(el.querySelector('.cabecera-ficha .posicion'))).toBe('Posición: 1.º');
      expect(limpio(el.querySelector('.cabecera-ficha .total-fila'))).toBe('Puntos totais Empate 20 pts');
    });

    it('el resumen por persona va dentro de la cabecera, una línea por persona', () => {
      pintar();
      const lineas = Array.from(el.querySelectorAll('.cabecera-ficha .personas li'));
      expect(lineas.map((l) => limpio(l))).toEqual([
        'Marta 20 pts Bloques: 1 / 2 Vías: 1 / 1',
        'Lucía 0 pts Bloques: 0 / 2 Vías: 0 / 1',
      ]);
      expect(el.querySelector('.columnas .personas')).toBeNull();
    });

    it('en individual: sin nombre ni puntos en el resumen, solo "Bloques · Vías"', () => {
      pintar(
        fichaEquipoPrueba({
          equipoNombre: 'Marta Vidal',
          personas: [
            { participanteId: 1001, nombre: 'Marta Vidal', puntos: 20, bloquesHechos: 7, totalBloques: 12, viasHechas: 0, totalVias: 0 },
          ],
        }),
        true,
        true,
      );
      const lineas = el.querySelectorAll('.cabecera-ficha .personas li');
      expect(lineas.length).toBe(1);
      expect(limpio(lineas[0])).toBe('Bloques: 7 / 12 · Vías: 0 / 0');
      expect(el.querySelector('.cabecera-ficha h2')!.textContent!.trim()).toBe('Marta Vidal');
    });
  });

  describe('tras el borrado de datos personales (spec 012)', () => {
    it('en parejas pinta "Integrante 1" e "Integrante 2" tal como llegan del servidor, con sus niveles y puntos', () => {
      pintar(
        fichaEquipoPrueba({
          equipoNombre: 'Rocainómanas',
          integrantes: [
            { id: 1001, nombre: 'Integrante 1' },
            { id: 1000, nombre: 'Integrante 2' },
          ],
          personas: [
            { participanteId: 1001, nombre: 'Integrante 1', puntos: 20, bloquesHechos: 1, totalBloques: 2, viasHechas: 1, totalVias: 1 },
            { participanteId: 1000, nombre: 'Integrante 2', puntos: 0, bloquesHechos: 0, totalBloques: 2, viasHechas: 0, totalVias: 1 },
          ],
          pruebas: [
            {
              pruebaId: 12,
              tipo: 'BLOQUE',
              numero: 2,
              integrantes: [
                { participanteId: 1001, nombre: 'Integrante 1', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 },
                { participanteId: 1000, nombre: 'Integrante 2', etiqueta: null, puntos: null },
              ],
            },
          ],
        }),
      );
      expect(el.querySelector('.cabecera-ficha h2')!.textContent!.trim()).toBe('Rocainómanas');
      expect(Array.from(el.querySelectorAll('.cabecera-ficha .personas li')).map((l) => limpio(l))).toEqual([
        'Integrante 1 20 pts Bloques: 1 / 2 Vías: 1 / 1',
        'Integrante 2 0 pts Bloques: 0 / 2 Vías: 0 / 1',
      ]);
      expect(Array.from(prueba(12).querySelectorAll('.fila')).map((f) => limpio(f))).toEqual([
        'Integrante 1 1.º intento +10 pts',
        'Integrante 2 Sen rexistrar',
      ]);
    });

    it('en individual pinta "Participante N" como nombre de la inscripción, sin nombres de personas', () => {
      pintar(
        fichaEquipoPrueba({
          equipoNombre: 'Participante 3',
          personas: [
            { participanteId: 1001, nombre: 'Participante 3', puntos: 10, bloquesHechos: 1, totalBloques: 2, viasHechas: 0, totalVias: 1 },
          ],
          pruebas: [
            {
              pruebaId: 12,
              tipo: 'BLOQUE',
              numero: 2,
              integrantes: [{ participanteId: 1001, nombre: 'Participante 3', etiqueta: 'BLOQUE_INTENTO_1', puntos: 10 }],
            },
          ],
        }),
        true,
        true,
      );
      expect(el.querySelector('.cabecera-ficha h2')!.textContent!.trim()).toBe('Participante 3');
      expect(limpio(el.querySelector('.cabecera-ficha .personas li'))).toBe('Bloques: 1 / 2 · Vías: 0 / 1');
      expect(limpio(prueba(12).querySelector('.fila'))).toBe('1.º intento +10 pts');
    });
  });

  describe('columnas con una tarjeta por prueba (RF12)', () => {
    it('Bloques y Vías en dos columnas, con todas las pruebas por número', () => {
      pintar();
      const cols = el.querySelectorAll('.columnas > section');
      expect(cols.length).toBe(2);
      expect(cols[0].querySelector('h3')!.textContent!.trim()).toBe('Bloques');
      expect(cols[1].querySelector('h3')!.textContent!.trim()).toBe('Vías');
      expect(Array.from(cols[0].querySelectorAll('[data-prueba]')).map((p) => p.getAttribute('data-prueba'))).toEqual(['11', '12']);
      expect(Array.from(cols[1].querySelectorAll('[data-prueba]')).map((p) => p.getAttribute('data-prueba'))).toEqual(['24']);
    });

    it('cada tarjeta lleva el número y una fila por integrante con nivel y puntos o "Sen rexistrar"', () => {
      pintar();
      const b2 = prueba(12);
      expect(limpio(b2.querySelector('.numero'))).toBe('B2');
      const filas = Array.from(b2.querySelectorAll('.fila'));
      expect(filas.map((f) => limpio(f))).toEqual(['Marta 1.º intento +10 pts', 'Lucía Sen rexistrar']);
      expect(filas[0].querySelector('.etiqueta.hecha')).not.toBeNull();
      expect(filas[1].querySelector('.etiqueta.pendente')).not.toBeNull();
    });

    it('una vía en "Sen zona" vale +0 pts y va en verde; nunca aparece "Top" en las vías', () => {
      const f = fichaEquipoPrueba();
      f.pruebas[2].integrantes[1] = { participanteId: 1000, nombre: 'Lucía', etiqueta: 'VIA_SEN_ZONA', puntos: 0 };
      pintar(f);
      const v4 = prueba(24);
      expect(limpio(v4.querySelectorAll('.fila')[1])).toBe('Lucía Sen zona +0 pts');
      expect(v4.querySelectorAll('.fila')[1].querySelector('.etiqueta.hecha')).not.toBeNull();
      expect(limpio(v4)).not.toContain('Top');
    });

    it('en individual las filas no llevan nombre', () => {
      const f = fichaEquipoPrueba({ equipoNombre: 'Marta' });
      f.pruebas.forEach((p) => (p.integrantes = [p.integrantes[0]]));
      pintar(f, true, true);
      expect(limpio(prueba(12).querySelector('.fila'))).toBe('1.º intento +10 pts');
    });

    it('con 0 bloques o 0 vías, su columna muestra el aviso', () => {
      const f = fichaEquipoPrueba();
      f.pruebas = f.pruebas.filter((p) => p.tipo === 'BLOQUE');
      pintar(f);
      const cols = el.querySelectorAll('.columnas > section');
      expect(limpio(cols[1])).toContain('Esta competición non ten vías');
      expect(limpio(cols[0])).not.toContain('non ten');
    });
  });

  describe('tarjetas pulsables (RF13)', () => {
    it('con editable, cada tarjeta es un botón con nombre accesible que emite la prueba', () => {
      pintar();
      expect(el.querySelectorAll('button.prueba-boton').length).toBe(3);
      expect(prueba(24).tagName).toBe('BUTTON');
      expect(prueba(24).getAttribute('aria-label')).toBe('V4, editar');
      const elegidas: number[] = [];
      fixture.componentInstance.elegida.subscribe((id) => elegidas.push(id));
      prueba(24).click();
      expect(elegidas).toEqual([24]);
    });

    it('sin editable (FINALIZADA) no hay botones ni tabindex ni clase pulsable', () => {
      pintar(fichaEquipoPrueba(), false);
      expect(el.querySelectorAll('button').length).toBe(0);
      expect(el.querySelectorAll('[tabindex]').length).toBe(0);
      expect(el.querySelectorAll('.pulsable').length).toBe(0);
      expect(el.querySelectorAll('[data-prueba]').length).toBe(3);
    });
  });
});
