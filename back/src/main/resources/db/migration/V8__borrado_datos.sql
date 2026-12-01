-- Spec 012: borrado de los datos personales a los 15 días (RF8, RF20; D23, D34).
ALTER TABLE competicion ADD COLUMN fecha_borrado_datos TIMESTAMPTZ NULL;   -- vacío = sin borrar
-- solo una competición finalizada puede tener los datos borrados
ALTER TABLE competicion ADD CONSTRAINT ck_competicion_borrado_finalizada
    CHECK (fecha_borrado_datos IS NULL OR estado = 'FINALIZADA');
-- tras el borrado no queda resumen del PIN (D34): sin valor de relleno
ALTER TABLE participante ALTER COLUMN hash_pin DROP NOT NULL;
