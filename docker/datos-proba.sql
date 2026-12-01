-- Datos de proba: cinco competicións de Bonobo, unha por estado (e EN_CURSO en parellas e individual).
--
-- Uso (desde a raíz do proxecto, coa base levantada). Cópiase o ficheiro ao contedor e psql o le
-- directamente: así non pasa pola canalización de PowerShell, que estraga as tildes.
--   docker compose cp docker/datos-proba.sql postgres:/tmp/datos-proba.sql
--   docker compose exec postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -f /tmp/datos-proba.sql klasifika'
--
-- Pódese executar varias veces: primeiro borra as competicións que empezan por "Proba " e as súas filas.
-- Non toca ningunha outra competición (por exemplo, "San Granito 2027").
-- Os nomes son inventados. Todos os participantes teñen o PIN 1234.
-- Ao final amosa as competicións creadas e os códigos dos equipos para entrar como participante.

SET client_encoding = 'UTF8';

BEGIN;

-- 1. Limpeza das competicións de proba anteriores (orde polas claves foráneas)
DELETE FROM resultado WHERE prueba_id IN (
    SELECT pr.id FROM prueba pr JOIN competicion c ON c.id = pr.competicion_id WHERE c.nombre LIKE 'Proba %');
DELETE FROM participante WHERE equipo_id IN (
    SELECT e.id FROM equipo e JOIN competicion c ON c.id = e.competicion_id WHERE c.nombre LIKE 'Proba %');
DELETE FROM equipo      WHERE competicion_id IN (SELECT id FROM competicion WHERE nombre LIKE 'Proba %');
DELETE FROM prueba      WHERE competicion_id IN (SELECT id FROM competicion WHERE nombre LIKE 'Proba %');
DELETE FROM puntuacion  WHERE competicion_id IN (SELECT id FROM competicion WHERE nombre LIKE 'Proba %');
DELETE FROM categoria   WHERE competicion_id IN (SELECT id FROM competicion WHERE nombre LIKE 'Proba %');
DELETE FROM competicion WHERE nombre LIKE 'Proba %';

-- 2. Funcións auxiliares (temporais: desaparecen ao pechar a conexión)

-- Código aleatorio co alfabeto da aplicación (sen I, L, O, 0 nin 1)
CREATE FUNCTION pg_temp.codigo(n int) RETURNS text LANGUAGE sql VOLATILE AS $$
    SELECT string_agg(substr('ABCDEFGHJKMNPQRSTUVWXYZ23456789', 1 + floor(random() * 31)::int, 1), '')
    FROM generate_series(1, n)
$$;

-- Competición con 4 bloques, 3 vías e 3 niveis de puntuación por tipo
CREATE FUNCTION pg_temp.competicion(p_nombre text, p_estado text, p_personas int, p_evento date,
                                    p_inicio timestamptz, p_fin timestamptz) RETURNS bigint
LANGUAGE plpgsql AS $$
DECLARE
    v_id bigint;
BEGIN
    INSERT INTO competicion (organizacion_id, nombre, fecha_evento, estado, personas_por_equipo,
                             clasificacion_oculta, fecha_inicio, fecha_fin, codigo_publico)
    VALUES ((SELECT id FROM organizacion WHERE nombre = 'Bonobo'), p_nombre, p_evento, p_estado, p_personas,
            false, p_inicio, p_fin, pg_temp.codigo(12))
    RETURNING id INTO v_id;

    INSERT INTO prueba (competicion_id, tipo, numero)
    SELECT v_id, 'BLOQUE', n FROM generate_series(1, 4) n
    UNION ALL
    SELECT v_id, 'VIA', n FROM generate_series(1, 3) n;

    INSERT INTO puntuacion (competicion_id, tipo_prueba, etiqueta, puntos, orden) VALUES
        (v_id, 'BLOQUE', 'BLOQUE_INTENTO_1', 100, 1),
        (v_id, 'BLOQUE', 'BLOQUE_INTENTO_2', 80, 2),
        (v_id, 'BLOQUE', 'BLOQUE_INTENTO_3', 60, 3),
        (v_id, 'VIA', 'VIA_ZONA_1', 100, 1),
        (v_id, 'VIA', 'VIA_ZONA_2', 70, 2),
        (v_id, 'VIA', 'VIA_ZONA_3', 40, 3),
        (v_id, 'VIA', 'VIA_SIN_ZONA', 0, 4);
    RETURN v_id;
END $$;

CREATE FUNCTION pg_temp.categoria(p_competicion bigint, p_nombre text) RETURNS bigint
LANGUAGE sql AS $$
    INSERT INTO categoria (competicion_id, nombre) VALUES (p_competicion, p_nombre) RETURNING id
$$;

-- Equipo co seu código; devolve o id
CREATE FUNCTION pg_temp.equipo(p_competicion bigint, p_categoria bigint, p_nombre text) RETURNS bigint
LANGUAGE sql AS $$
    INSERT INTO equipo (competicion_id, categoria_id, nombre, codigo)
    VALUES (p_competicion, p_categoria, p_nombre, pg_temp.codigo(6)) RETURNING id
$$;

-- Participante co PIN 1234 (BCrypt); devolve o id
CREATE FUNCTION pg_temp.participante(p_equipo bigint, p_nombre text, p_talla text) RETURNS bigint
LANGUAGE sql AS $$
    INSERT INTO participante (equipo_id, nombre, talla_camiseta, hash_pin)
    VALUES (p_equipo, p_nombre, p_talla,
            '$2a$10$LrnrbQVVnh7offwMmwm6meUMHxo63KeLbni7Bm0G288k4H5U/.6si')
    RETURNING id
$$;

-- Resultados ao chou: cada participante fai cada proba coa probabilidade indicada,
-- cun nivel aleatorio do tipo da proba. Rexistrados polo propio participante.
CREATE FUNCTION pg_temp.resultados(p_competicion bigint, p_probabilidad float) RETURNS void
LANGUAGE sql AS $$
    INSERT INTO resultado (participante_id, prueba_id, puntuacion_id, registrado_por_usuario_id, fecha_registro)
    SELECT p.id, pr.id,
           (SELECT pu.id FROM puntuacion pu
             WHERE pu.competicion_id = p_competicion AND pu.tipo_prueba = pr.tipo
               AND pr.id > 0 AND p.id > 0          -- fai que se escolla un nivel por fila
             ORDER BY random() LIMIT 1),
           NULL, now() - (random() * interval '3 hours')
    FROM participante p
    JOIN equipo e ON e.id = p.equipo_id
    JOIN prueba pr ON pr.competicion_id = e.competicion_id
    WHERE e.competicion_id = p_competicion AND random() < p_probabilidad
$$;

-- Parellas: tres por categoría, cos dous integrantes dentro
CREATE FUNCTION pg_temp.parellas(p_competicion bigint) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_fem bigint := pg_temp.categoria(p_competicion, 'Feminina');
    v_mas bigint := pg_temp.categoria(p_competicion, 'Masculina');
    v_mix bigint := pg_temp.categoria(p_competicion, 'Mixta');
    v_e bigint;
BEGIN
    v_e := pg_temp.equipo(p_competicion, v_fem, 'Rocainómanas');
    PERFORM pg_temp.participante(v_e, 'Uxía Lorenzo', 'S');
    PERFORM pg_temp.participante(v_e, 'Antía Bouzas', 'M');
    v_e := pg_temp.equipo(p_competicion, v_fem, 'Gatas do Granito');
    PERFORM pg_temp.participante(v_e, 'Sabela Rial', 'S');
    PERFORM pg_temp.participante(v_e, 'Noa Piñeiro', 'XS');
    v_e := pg_temp.equipo(p_competicion, v_fem, 'As do Bloque');
    PERFORM pg_temp.participante(v_e, 'Iria Costas', 'M');
    PERFORM pg_temp.participante(v_e, 'Lúa Cendón', 'S');

    v_e := pg_temp.equipo(p_competicion, v_mas, 'Os Presas');
    PERFORM pg_temp.participante(v_e, 'Brais Pérez', 'L');
    PERFORM pg_temp.participante(v_e, 'Xián Outeiral', 'M');
    v_e := pg_temp.equipo(p_competicion, v_mas, 'Magnesio Atlántico');
    PERFORM pg_temp.participante(v_e, 'Iago Dacosta', 'XL');
    PERFORM pg_temp.participante(v_e, 'Roi Abal', 'L');
    v_e := pg_temp.equipo(p_competicion, v_mas, 'Pés de Gato');
    PERFORM pg_temp.participante(v_e, 'Anxo Vilas', 'M');
    PERFORM pg_temp.participante(v_e, 'Martiño Seoane', 'L');

    v_e := pg_temp.equipo(p_competicion, v_mix, 'Cordada Morracense');
    PERFORM pg_temp.participante(v_e, 'Carme Lois', 'S');
    PERFORM pg_temp.participante(v_e, 'Damián Rey', 'L');
    v_e := pg_temp.equipo(p_competicion, v_mix, 'Bueu Vertical');
    PERFORM pg_temp.participante(v_e, 'Olalla Mouriño', 'M');
    PERFORM pg_temp.participante(v_e, 'Pablo Freire', 'XL');
    v_e := pg_temp.equipo(p_competicion, v_mix, 'Agarre e Tira');
    PERFORM pg_temp.participante(v_e, 'Tareixa Gil', 'S');
    PERFORM pg_temp.participante(v_e, 'Hugo Barreiro', 'M');
END $$;

-- Nomes para xerar moitos equipos e persoas sen repetir dentro dunha competición.
-- Mulleres e homes van por separado para que cada persoa estea na súa categoría
-- (Feminina: dúas mulleres; Masculina: dous homes; Mixta: unha muller e un home).
-- Con 15 nomes e 25 apelidos hai 375 combinacións de cada.
CREATE FUNCTION pg_temp.apelido(i int) RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT (ARRAY['Lorenzo','Bouzas','Rial','Piñeiro','Costas','Cendón','Lois','Mouriño','Gil','Barreiro',
                  'Pérez','Outeiral','Dacosta','Abal','Vilas','Seoane','Rey','Freire','Otero','Castiñeira',
                  'Fariña','Bermúdez','Agulla','Doval','Iglesias'])[1 + (i / 15) % 25]
$$;

CREATE FUNCTION pg_temp.nome_muller(i int) RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT (ARRAY['Uxía','Antía','Sabela','Noa','Iria','Lúa','Carme','Olalla','Tareixa','Xiana',
                  'Aldara','Icía','Maruxa','Rosalía','Mariña'])[1 + i % 15] || ' ' || pg_temp.apelido(i)
$$;

CREATE FUNCTION pg_temp.nome_home(i int) RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT (ARRAY['Brais','Xián','Iago','Roi','Anxo','Martiño','Damián','Pablo','Hugo','Breogán',
                  'Uxío','Xurxo','Fiz','Nuno','Sindo'])[1 + i % 15] || ' ' || pg_temp.apelido(i)
$$;

CREATE FUNCTION pg_temp.nome_equipo(i int) RETURNS text LANGUAGE sql IMMUTABLE AS $$
    SELECT (ARRAY['Cordada','Bloque','Presa','Reunión','Fisura','Chapa','Diedro','Placa','Laxe','Pedra'])[1 + i % 10]
        || ' ' ||
           (ARRAY['Morracense','Atlántica','do Granito','Vertical','de Bueu','de Cangas','da Ría','Salgada',
                  'de Ons','do Facho','de Beluso','de Aldán'])[1 + (i / 10) % 12]
$$;

-- Moitas parellas por categoría: Feminina, Masculina e Mixta, cos dous integrantes dentro
CREATE FUNCTION pg_temp.moitas_parellas(p_competicion bigint, p_por_categoria int) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_cat bigint;
    v_e   bigint;
    v_i   int := 0;   -- contador de equipos na competición
    v_m   int := 0;   -- contador de mulleres na competición
    v_h   int := 0;   -- contador de homes na competición
    v_tallas text[] := ARRAY['XS','S','M','L','XL','XXL'];
    v_nome_cat text;
BEGIN
    FOREACH v_nome_cat IN ARRAY ARRAY['Feminina','Masculina','Mixta'] LOOP
        v_cat := pg_temp.categoria(p_competicion, v_nome_cat);
        FOR k IN 1..p_por_categoria LOOP
            v_e := pg_temp.equipo(p_competicion, v_cat, pg_temp.nome_equipo(v_i));
            v_i := v_i + 1;
            IF v_nome_cat = 'Feminina' THEN
                PERFORM pg_temp.participante(v_e, pg_temp.nome_muller(v_m), v_tallas[1 + v_m % 3]);
                PERFORM pg_temp.participante(v_e, pg_temp.nome_muller(v_m + 1), v_tallas[1 + (v_m + 1) % 3]);
                v_m := v_m + 2;
            ELSIF v_nome_cat = 'Masculina' THEN
                PERFORM pg_temp.participante(v_e, pg_temp.nome_home(v_h), v_tallas[3 + v_h % 4]);
                PERFORM pg_temp.participante(v_e, pg_temp.nome_home(v_h + 1), v_tallas[3 + (v_h + 1) % 4]);
                v_h := v_h + 2;
            ELSE
                PERFORM pg_temp.participante(v_e, pg_temp.nome_muller(v_m), v_tallas[1 + v_m % 3]);
                PERFORM pg_temp.participante(v_e, pg_temp.nome_home(v_h), v_tallas[3 + v_h % 4]);
                v_m := v_m + 1;
                v_h := v_h + 1;
            END IF;
        END LOOP;
    END LOOP;
END $$;

-- Moitas persoas por categoría en individual (o nome do equipo é o da persoa).
-- As últimas p_pendentes de cada categoría quedan sen entrar ("Pendente").
CREATE FUNCTION pg_temp.moitas_individuais(p_competicion bigint, p_por_categoria int, p_pendentes int)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_cat bigint;
    v_e   bigint;
    v_p   int := 0;
    v_nome text;
    v_tallas text[] := ARRAY['XS','S','M','L','XL','XXL'];
    v_nome_cat text;
BEGIN
    FOREACH v_nome_cat IN ARRAY ARRAY['Feminina','Masculina'] LOOP
        v_cat := pg_temp.categoria(p_competicion, v_nome_cat);
        FOR k IN 1..p_por_categoria LOOP
            IF v_nome_cat = 'Feminina' THEN
                v_nome := pg_temp.nome_muller(v_p);
            ELSE
                v_nome := pg_temp.nome_home(v_p);
            END IF;
            v_e := pg_temp.equipo(p_competicion, v_cat, v_nome);
            IF k <= p_por_categoria - p_pendentes THEN
                PERFORM pg_temp.participante(v_e, v_nome, v_tallas[1 + v_p % 6]);
            END IF;
            v_p := v_p + 1;
        END LOOP;
    END LOOP;
END $$;

-- 3. As competicións
DO $$
DECLARE
    v_c   bigint;
    v_fem bigint;
    v_mas bigint;
    v_mix bigint;
    v_e   bigint;
    v_hoxe date := (now() AT TIME ZONE 'Europe/Madrid')::date;
BEGIN
    -- BORRADOR: só configuración
    v_c := pg_temp.competicion('Proba Borrador', 'BORRADOR', 2, v_hoxe + 60, NULL, NULL);
    PERFORM pg_temp.categoria(v_c, 'Feminina');
    PERFORM pg_temp.categoria(v_c, 'Masculina');
    PERFORM pg_temp.categoria(v_c, 'Mixta');

    -- INSCRIPCION_ABIERTA: parellas completas, con un só integrante e sen ninguén ("Pendente")
    v_c := pg_temp.competicion('Proba Inscrición', 'INSCRIPCION_ABIERTA', 2, v_hoxe + 30, NULL, NULL);
    v_fem := pg_temp.categoria(v_c, 'Feminina');
    v_mas := pg_temp.categoria(v_c, 'Masculina');
    v_mix := pg_temp.categoria(v_c, 'Mixta');
    v_e := pg_temp.equipo(v_c, v_fem, 'Rocainómanas');
    PERFORM pg_temp.participante(v_e, 'Uxía Lorenzo', 'S');
    PERFORM pg_temp.participante(v_e, 'Antía Bouzas', 'M');
    v_e := pg_temp.equipo(v_c, v_fem, 'Gatas do Granito');
    PERFORM pg_temp.participante(v_e, 'Sabela Rial', 'S');
    v_e := pg_temp.equipo(v_c, v_mas, 'Os Presas');
    PERFORM pg_temp.participante(v_e, 'Brais Pérez', 'L');
    PERFORM pg_temp.participante(v_e, 'Xián Outeiral', 'M');
    v_e := pg_temp.equipo(v_c, v_mas, 'Magnesio Atlántico');
    PERFORM pg_temp.equipo(v_c, v_mix, 'Cordada Morracense');
    v_e := pg_temp.equipo(v_c, v_mix, 'Bueu Vertical');
    PERFORM pg_temp.participante(v_e, 'Olalla Mouriño', 'M');
    PERFORM pg_temp.participante(v_e, 'Pablo Freire', 'XL');

    -- EN_CURSO en parellas: empezou hai 2 horas, con resultados en marcha
    v_c := pg_temp.competicion('Proba En curso', 'EN_CURSO', 2, v_hoxe, now() - interval '2 hours', NULL);
    -- 25 parellas por categoría (75 equipos, 150 persoas): varias páxinas no modo pantalla
    PERFORM pg_temp.moitas_parellas(v_c, 25);
    PERFORM pg_temp.resultados(v_c, 0.55);

    -- EN_CURSO individual: 30 persoas por categoría, 2 de cada unha aínda sen entrar ("Pendente")
    v_c := pg_temp.competicion('Proba En curso individual', 'EN_CURSO', 1, v_hoxe,
                               now() - interval '90 minutes', NULL);
    PERFORM pg_temp.moitas_individuais(v_c, 30, 2);
    PERFORM pg_temp.resultados(v_c, 0.6);

    -- FINALIZADA hoxe: dentro do prazo de 15 días, coa clasificación publicada
    v_c := pg_temp.competicion('Proba Finalizada', 'FINALIZADA', 2, v_hoxe, now() - interval '5 hours', now());
    PERFORM pg_temp.parellas(v_c);
    PERFORM pg_temp.resultados(v_c, 0.85);
END $$;

-- 4. Resumo
SELECT c.nombre, c.estado, c.personas_por_equipo AS persoas, c.codigo_publico,
       (SELECT count(*) FROM equipo e WHERE e.competicion_id = c.id) AS equipos,
       (SELECT count(*) FROM participante p JOIN equipo e ON e.id = p.equipo_id
         WHERE e.competicion_id = c.id) AS participantes,
       (SELECT count(*) FROM resultado r JOIN prueba pr ON pr.id = r.prueba_id
         WHERE pr.competicion_id = c.id) AS resultados
FROM competicion c WHERE c.nombre LIKE 'Proba %' ORDER BY c.id;

SELECT c.nombre AS competicion, e.nombre AS equipo, e.codigo
FROM equipo e JOIN competicion c ON c.id = e.competicion_id
WHERE c.nombre LIKE 'Proba %' ORDER BY c.id, e.id;

COMMIT;
