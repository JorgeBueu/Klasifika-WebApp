-- Spec 005: registro de resultados (RF1) y monitores (RF2, RF39).

-- El nombre de usuario es único sin distinguir mayúsculas ni espacios de los extremos:
-- "uxia" y "Uxia " son el mismo. Mismo nombre de restricción para ManejadorErrores.
ALTER TABLE usuario DROP CONSTRAINT uk_usuario_nombre_usuario;
CREATE UNIQUE INDEX uk_usuario_nombre_usuario ON usuario (lower(trim(nombre_usuario)));

-- Un resultado guarda el NIVEL alcanzado (puntuacion_id), nunca los puntos (se calculan).
CREATE TABLE resultado (
    id                        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    participante_id           BIGINT      NOT NULL CONSTRAINT fk_resultado_participante REFERENCES participante (id),
    prueba_id                 BIGINT      NOT NULL CONSTRAINT fk_resultado_prueba REFERENCES prueba (id),
    puntuacion_id             BIGINT      NOT NULL CONSTRAINT fk_resultado_puntuacion REFERENCES puntuacion (id),
    registrado_por_usuario_id BIGINT      NULL     CONSTRAINT fk_resultado_usuario REFERENCES usuario (id), -- vacío = el propio participante
    fecha_registro            TIMESTAMPTZ NOT NULL,   -- último cambio
    -- un único resultado por participante y prueba
    CONSTRAINT uk_resultado_participante_prueba UNIQUE (participante_id, prueba_id)
);
CREATE INDEX ix_resultado_prueba ON resultado (prueba_id);
CREATE INDEX ix_resultado_registrado_por ON resultado (registrado_por_usuario_id);
