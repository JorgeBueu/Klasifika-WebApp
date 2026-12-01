-- Spec 004: niveles de puntuación configurables (RF15 y RF16). La clave identifica el nivel por
-- su posición: el intento k es siempre BLOQUE_INTENTO_k, sea o no el último ("ou máis" lo pone
-- el cliente). Las competiciones existentes conservan sus 3 + 3 niveles con los mismos puntos.
UPDATE puntuacion SET etiqueta = 'BLOQUE_INTENTO_3' WHERE etiqueta = 'BLOQUE_INTENTO_3_O_MAS';

-- solo las claves de los 11 niveles posibles (1 a 5 intentos, 1 a 5 zonas y "Sen zona")
ALTER TABLE puntuacion ADD CONSTRAINT ck_puntuacion_etiqueta CHECK (etiqueta IN (
    'BLOQUE_INTENTO_1', 'BLOQUE_INTENTO_2', 'BLOQUE_INTENTO_3', 'BLOQUE_INTENTO_4', 'BLOQUE_INTENTO_5',
    'VIA_ZONA_1', 'VIA_ZONA_2', 'VIA_ZONA_3', 'VIA_ZONA_4', 'VIA_ZONA_5', 'VIA_SIN_ZONA'));
-- orden en pantalla: como mucho 5 zonas + "Sen zona"
ALTER TABLE puntuacion ADD CONSTRAINT ck_puntuacion_orden CHECK (orden BETWEEN 1 AND 6);
