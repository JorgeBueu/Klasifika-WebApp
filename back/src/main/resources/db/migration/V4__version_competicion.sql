-- Spec 003: versión de la competición (RF20). Sube con cada guardado de la configuración y
-- cada cambio de estado; el cliente la devuelve al guardar para detectar vistas desactualizadas.
ALTER TABLE competicion ADD COLUMN version INTEGER NOT NULL DEFAULT 0;
ALTER TABLE competicion ADD CONSTRAINT ck_competicion_version CHECK (version >= 0);
