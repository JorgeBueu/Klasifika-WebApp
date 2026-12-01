-- Esquema inicial de la fase 1 (RF1): configuración de la competición.
-- Los tipos y estados se guardan como VARCHAR + CHECK (y no como ENUM de PostgreSQL)
-- para que el mapeo con JPA (@Enumerated STRING) y las migraciones futuras sean sencillos.

CREATE TABLE organizacion (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre         VARCHAR(100) NOT NULL,
    fecha_creacion TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE usuario (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organizacion_id BIGINT       NOT NULL REFERENCES organizacion (id),
    nombre_usuario  VARCHAR(50)  NOT NULL,
    hash_contrasena VARCHAR(100) NOT NULL,   -- hash BCrypt, nunca la contraseña
    nombre_completo VARCHAR(100) NOT NULL,
    rol             VARCHAR(20)  NOT NULL,
    activo          BOOLEAN      NOT NULL DEFAULT true,
    -- el nombre de usuario es único en toda la aplicación (el login no pide organización)
    CONSTRAINT uk_usuario_nombre_usuario UNIQUE (nombre_usuario),
    -- solo existen estos dos roles
    CONSTRAINT ck_usuario_rol CHECK (rol IN ('ORGANIZADOR', 'MONITOR'))
);

CREATE TABLE competicion (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organizacion_id      BIGINT       NOT NULL REFERENCES organizacion (id),
    nombre               VARCHAR(100) NOT NULL,
    fecha_evento         DATE         NOT NULL,
    estado               VARCHAR(20)  NOT NULL DEFAULT 'BORRADOR',
    personas_por_equipo  SMALLINT     NOT NULL DEFAULT 2,
    clasificacion_oculta BOOLEAN      NOT NULL DEFAULT false,
    fecha_inicio         TIMESTAMPTZ  NULL,   -- se rellena al pasar a EN_CURSO
    fecha_fin            TIMESTAMPTZ  NULL,   -- se rellena al pasar a FINALIZADA
    -- los 4 estados del ciclo de vida
    CONSTRAINT ck_competicion_estado
        CHECK (estado IN ('BORRADOR', 'INSCRIPCION_ABIERTA', 'EN_CURSO', 'FINALIZADA')),
    -- modalidad: individual (1) o parejas (2)
    CONSTRAINT ck_competicion_personas CHECK (personas_por_equipo IN (1, 2))
);

CREATE TABLE categoria (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    competicion_id BIGINT      NOT NULL REFERENCES competicion (id),
    nombre         VARCHAR(50) NOT NULL
);

CREATE TABLE prueba (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    competicion_id BIGINT      NOT NULL REFERENCES competicion (id),
    tipo           VARCHAR(10) NOT NULL,
    numero         INTEGER     NOT NULL,
    monitor_id     BIGINT      NULL REFERENCES usuario (id),   -- como máximo un monitor por vía
    CONSTRAINT ck_prueba_tipo CHECK (tipo IN ('BLOQUE', 'VIA')),
    -- máximo 50 pruebas de cada tipo
    CONSTRAINT ck_prueba_numero CHECK (numero BETWEEN 1 AND 50),
    -- no puede haber dos "Bloque 7" en la misma competición
    CONSTRAINT uk_prueba_competicion_tipo_numero UNIQUE (competicion_id, tipo, numero)
);

CREATE TABLE puntuacion (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    competicion_id BIGINT      NOT NULL REFERENCES competicion (id),
    tipo_prueba    VARCHAR(10) NOT NULL,
    etiqueta       VARCHAR(30) NOT NULL,   -- nombre del NivelPuntuacion, p. ej. BLOQUE_INTENTO_1
    puntos         INTEGER     NOT NULL,
    orden          SMALLINT    NOT NULL,
    CONSTRAINT ck_puntuacion_tipo_prueba CHECK (tipo_prueba IN ('BLOQUE', 'VIA')),
    -- los puntos pueden valer 0 pero nunca ser negativos
    CONSTRAINT ck_puntuacion_puntos CHECK (puntos >= 0),
    -- cada nivel aparece una sola vez por competición
    CONSTRAINT uk_puntuacion_competicion_etiqueta UNIQUE (competicion_id, etiqueta)
);

-- Unicidad de nombres sin distinguir mayúsculas ni espacios de los extremos:
-- "San Granito 2027" y " san granito 2027 " son la misma competición (RF23).
-- Se hace con un índice sobre la expresión porque un UNIQUE normal no admite funciones.
CREATE UNIQUE INDEX uk_competicion_organizacion_nombre ON competicion (organizacion_id, lower(trim(nombre)));
-- Igual para categorías: "Mixta" y " mixta " chocan, pero "Míxta" (con tilde) no.
CREATE UNIQUE INDEX uk_categoria_competicion_nombre ON categoria (competicion_id, lower(trim(nombre)));
