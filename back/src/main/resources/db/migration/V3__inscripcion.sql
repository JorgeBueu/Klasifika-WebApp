-- Inscripción (spec 002): equipos con código de acceso y participantes con PIN.

CREATE TABLE equipo (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    competicion_id BIGINT      NOT NULL REFERENCES competicion (id),
    categoria_id   BIGINT      NOT NULL,
    nombre         VARCHAR(50) NOT NULL,
    codigo         VARCHAR(6)  NOT NULL,   -- código vigente, en claro y sin guion (K7M4XQ)
    pagado         BOOLEAN     NOT NULL DEFAULT false,   -- se crea ya; no se gestiona en la 002
    fecha_pago     TIMESTAMPTZ NULL,
    -- sin ON DELETE: no se puede borrar una categoría con equipos (RF24)
    CONSTRAINT fk_equipo_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id),
    -- único en TODO el sistema, no solo en la competición (RF7)
    CONSTRAINT uk_equipo_codigo UNIQUE (codigo),
    -- 6 símbolos del alfabeto sin O, 0, I, 1 ni L
    CONSTRAINT ck_equipo_codigo CHECK (codigo ~ '^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{6}$')
);
-- "Rocainómanas" y " rocainómanas" chocan en la misma competición (RF3)
CREATE UNIQUE INDEX uk_equipo_competicion_nombre ON equipo (competicion_id, lower(trim(nombre)));
-- para comprobar rápido si una categoría tiene equipos (RF24)
CREATE INDEX ix_equipo_categoria ON equipo (categoria_id);

CREATE TABLE participante (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    equipo_id             BIGINT       NOT NULL REFERENCES equipo (id),   -- sin cascada (D13)
    nombre                VARCHAR(50)  NOT NULL,
    talla_camiseta        VARCHAR(3)   NULL,
    hash_token_sesion     VARCHAR(64)  NULL,      -- SHA-256 de la sesión vigente (vacío = ninguna)
    hash_pin              VARCHAR(100) NOT NULL,  -- BCrypt del PIN vigente (propio o temporal)
    pin_temporal          BOOLEAN      NOT NULL DEFAULT false,
    intentos_pin_fallidos SMALLINT     NOT NULL DEFAULT 0,
    bloqueos_pin_seguidos SMALLINT     NOT NULL DEFAULT 0,
    fecha_bloqueo_pin     TIMESTAMPTZ  NULL,      -- inicio del bloqueo vigente
    fecha_alta            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_participante_talla
        CHECK (talla_camiseta IS NULL OR talla_camiseta IN ('XS', 'S', 'M', 'L', 'XL', 'XXL')),
    CONSTRAINT ck_participante_intentos CHECK (intentos_pin_fallidos >= 0),
    -- al tercer bloqueo seguido, el bloqueo es definitivo (RF37)
    CONSTRAINT ck_participante_bloqueos CHECK (bloqueos_pin_seguidos BETWEEN 0 AND 3),
    -- UNIQUE admite varios NULL en PostgreSQL: muchos participantes sin sesión
    CONSTRAINT uk_participante_hash_token_sesion UNIQUE (hash_token_sesion)
);
-- "Lucía" y " lucía" chocan en el mismo equipo (RF16); también sirve de índice por equipo_id
CREATE UNIQUE INDEX uk_participante_equipo_nombre ON participante (equipo_id, lower(trim(nombre)));
