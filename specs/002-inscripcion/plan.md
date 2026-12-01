# Plan - 002-inscripcion

Spec: `specs/002-inscripcion/spec.md` (aprobada, versión con código de equipo + PIN). Este plan dice CÓMO se implementa; no cambia ningún requisito. Sustituye por completo al plan anterior (enlaces con token en el fragmento `#`, enlace personal, "Nuevo acceso"), que ya no aplica.

Parte del código de la 001 y sigue sus patrones: capas por paquete (`entity`, `repository`, `service`, `controller`, `dto`, `config`, `error`), DTO como `record`, sin Lombok, sin `@OneToMany`, comprobación previa + índice único como garantía final, `saveAndFlush`, `AccesoCompeticion` como punto único de carga y bloqueo; en el front, componentes *standalone* con signals, contenedor + hijos de presentación, `DialogoConfirmacionComponent` y todos los textos en `gl.ts`.

## 0. Preguntas para Jorge (pendientes)

El plan está escrito con la opción recomendada. Si Jorge elige otra, se ajustan los valores antes de empezar T1 (solo cambian constantes y los tests que las usan).

- **PQ1. Límite de códigos fallidos por origen (RF39).**
  - a) **(recomendada)** 30 códigos fallidos en una ventana de 10 minutos bloquean ese origen 15 minutos. Ejemplo: en el San Granito, 120 participantes en la misma wifi con un 10 % de códigos mal escritos suman ~12 fallos: no llegan. Un atacante prueba como mucho 30 códigos cada 25 minutos; con ~890 millones de combinaciones (D1) y unos cientos de equipos vivos, acertar uno es prácticamente imposible, y aun así le faltaría el PIN.
  - b) 60 fallos en 10 minutos y 15 minutos de bloqueo: más margen para rocódromos con wifi abierta y muchos participantes, a cambio del doble de intentos para un atacante (sigue siendo despreciable).
  - c) 10 fallos: demasiado justo para una red compartida; descartada.
- **PQ2. Alfabeto del código (RF7).**
  - a) **(recomendada)** `ABCDEFGHJKMNPQRSTUVWXYZ23456789`: 23 letras (sin I, L, O) + 8 cifras (sin 0, 1) = 31 símbolos; 31^6 ≈ 887 millones de códigos. Es exactamente lo que pide la spec.
  - b) Quitar además pares que se confunden al dictar o con mala letra (S/5, Z/2, B/8, U/V): 23 símbolos, 23^6 ≈ 148 millones. Más cómodo de dictar, pero menos combinaciones y la spec habla de "cientos de millones": habría que revisar el texto de RF7.

Ya decidido (no se reabre): la sesión del participante se guarda en `localStorage`, en una clave propia separada de la del organizador (D7).

## 1. Decisiones técnicas

- **D1. Código de equipo: generación, formato y normalización (RF7, RF13).**
  - Alfabeto (PQ2-a): `ABCDEFGHJKMNPQRSTUVWXYZ23456789` (31 símbolos). 6 caracteres; se guarda **sin guion** en `EQUIPO.codigo` (`K7M4XQ`) y el cliente lo muestra con guion (`K7M-4XQ`).
  - Aleatoriedad segura: `SecureRandom`, un carácter por posición con `ALFABETO.charAt(random.nextInt(31))` (`nextInt(n)` no tiene sesgo, a diferencia de `random.nextInt() % 31`).
  - Normalización al escribirlo: se quitan **todos** los espacios y guiones, se pasa a mayúsculas con `Locale.ROOT` y se comprueba `^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{6}$`. "k7m 4xq", "K7M-4XQ" y "K7M4XQ" dan `K7M4XQ`; "K7M-4X0" (con cero) o "K7M4X" no pasan el formato y dan CODIGO_NO_VALIDO **sin consultar la base de datos** (pero cuentan como fallo para RF39).
  - La base de datos garantiza unicidad (índice único `uk_equipo_codigo`) y formato (CHECK `ck_equipo_codigo`, con la misma expresión regular).
- **D2. Colisión de códigos: comprobación previa + reintento de la transacción completa (RF7).**
  - Dentro de la transacción, `nuevoCodigoLibre()` genera un código y mira `existsByCodigo`; si ya existe, genera otro (hasta 10 veces). Esto cubre el caso normal y el test que fuerza un código repetido.
  - Si dos altas simultáneas (de competiciones distintas, que no comparten bloqueo) generan el mismo código, las dos pasan la comprobación previa y la segunda choca con el índice único al hacer `saveAndFlush`. En PostgreSQL, un error dentro de una transacción la deja inservible (y la sesión de Hibernate también), así que **no se reintenta dentro**: el `ReintentoCodigoEquipo` (2.4), que envuelve la llamada al servicio desde el controlador, captura ese `DataIntegrityViolationException` concreto (`uk_equipo_codigo`) y repite la operación entera (bloqueo, comprobaciones y código nuevo), hasta 3 veces. El organizador no ve ningún error.
  - Alternativa descartada: *savepoints* (transacción anidada) dentro del servicio. `JpaTransactionManager` con Hibernate no los admite de forma fiable y la sesión de Hibernate queda en mal estado tras el error.
- **D3. PIN: validación, BCrypt y PIN temporal (RF10, RF11, RF12, RF40).**
  - Formato: `^[0-9]{4}$` sobre el texto recibido (el PIN viaja como `String` en el JSON, para conservar el 0 inicial de "0123" y para que "12a4" dé PIN_INVALIDO y no un error de Jackson).
  - Triviales (`ReglasPin.esTrivial`), exactamente los de RF11: 4 cifras iguales; cada cifra = anterior + 1 (0123…6789); cada cifra = anterior − 1 (9876…3210); patrón ABAB con A ≠ B (1212, 6969, 9090). Sin vuelta: 8901 y 2109 no son triviales. Son 10 + 7 + 7 + 90 = 114 PIN.
  - Resumen: el `PasswordEncoder` BCrypt que ya existe (001), con su coste por defecto (10, unos 60-100 ms por comprobación). Explicación para la defensa: con solo 10.000 PIN posibles, BCrypt no impide un ataque *offline* si alguien robase la base de datos; lo que protege de verdad es el bloqueo *online* (D5). BCrypt evita que el PIN se lea directamente y cumple RF12. Subir el coste a 12 cuadruplicaría el tiempo de cada entrada sin ganar seguridad real.
  - Comparación sin fugas por tiempo: `BCrypt.matches` ya compara en tiempo constante. No hace falta un "hash señuelo" para participantes inexistentes porque la spec ya responde PARTICIPANTE_NO_ENCONTRADO de forma explícita (no hay nada que ocultar con el tiempo). Un PIN mal formado en "Xa estou no equipo" cuenta como fallo sin llamar a BCrypt.
  - PIN temporal (`GeneradorPin`): `SecureRandom.nextInt(10000)`, con ceros a la izquierda (`"%04d"`), repetido mientras sea trivial. Se devuelve solo en la respuesta de "Restablecer PIN".
- **D4. Sesión del participante: token aleatorio + SHA-256 comprobado en BD (RF20, RF27).** Se mantiene del plan anterior.
  - Token: 32 bytes de `SecureRandom` (256 bits, por encima de los 128 de RF20) en Base64URL sin relleno: 43 caracteres `A-Z a-z 0-9 - _`.
  - Resumen: SHA-256 en hexadecimal (64 caracteres), **determinista**, para buscar con `WHERE hash_token_sesion = ?` sobre su índice único.
  - Alternativas descartadas: BCrypt (sal aleatoria: no se puede buscar por el resumen); JWT como el del organizador (no se puede anular al momento, y la sesión tiene que dejar de valer al entrar en otro móvil, al restablecer el PIN, al eliminar o al finalizar).
  - Viaja en la misma cabecera `Authorization: Bearer`. El servidor distingue: un JWT tiene exactamente dos puntos (`cabecera.datos.firma`); el token de sesión no tiene ninguno (2.8).
- **D5. Contadores de PIN atómicos: el mismo bloqueo de COMPETICION (RF33, RF37).**
  - Todas las operaciones de inscripción que escriben (organizador, entradas y participante) toman, dentro de su `@Transactional`, el `SELECT ... FOR UPDATE` de la fila de COMPETICION, igual que los cambios de estado y de configuración de la 001. Así, 20 intentos de PIN simultáneos sobre Marta se ejecutan de uno en uno: cada uno ve el contador que dejó el anterior y nunca se comprueban más de 5 PIN antes del bloqueo.
  - **Los fallos tienen que quedar guardados aunque la respuesta sea un error.** Por defecto, una `RuntimeException` (como `NegocioException`) deshace la transacción, y el contador volvería atrás. Por eso "Xa estou no equipo" y "elegir PIN nuevo" llevan `@Transactional(noRollbackFor = NegocioException.class)`: los cambios del contador (o el acierto del paso 2 de RF38 antes de que falle el PIN nuevo) se confirman y después sale el error. Regla para el implementer: en esos dos métodos no se escribe nada antes de la comprobación del PIN.
  - Alternativa descartada: bloquear solo la fila del participante o del equipo. Más fino, pero no protege frente al paso a FINALIZADA o a individual (que cambian la fila de COMPETICION) y obligaría a explicar dos niveles de bloqueo. Con el volumen del San Granito (120 participantes), serializar por competición sobra.
- **D6. Patrón "ids → bloquear → cargar" en las entradas.**
  - Con el código se buscan **solo los ids** del equipo y de su competición (proyección `IdsEquipo`, sin cargar entidades); después se bloquea la competición (`AccesoCompeticion.bloquear`); y después se carga el equipo por el código, ya con el bloqueo. Si mientras se esperaba el organizador cambió el código o eliminó el equipo, esa segunda búsqueda no lo encuentra: CODIGO_NO_VALIDO (RF33, "Cambiar código a la vez que una entrada").
  - Por qué solo ids: si la entidad `Competicion` ya estuviera cargada en la sesión de Hibernate antes del `FOR UPDATE`, Hibernate devolvería la copia vieja (por ejemplo, aún en EN_CURSO cuando otro acaba de finalizar). Cargándola por primera vez con el bloqueo, siempre está fresca.
  - La sesión del participante se valida en el filtro de seguridad, fuera de la transacción. Por eso la única operación del participante que escribe (corregir sus datos, RF30) vuelve a comprobar la sesión después de bloquear.
- **D7. Convivencia con la sesión del organizador (RF29).**
  - En el navegador: dos claves de `localStorage` distintas, `klasifika.token` (organizador, 001) y `klasifika.participante` (participante: token, ids y nombres).
  - Cada interceptor HTTP actúa solo sobre sus rutas: el del organizador, sobre todo salvo `/api/participante/**` y `/api/entrada/**`; el del participante, solo sobre `/api/participante/**`. Así nunca se mezclan cabeceras y un 401 de un lado no cierra la sesión del otro (por ejemplo, PIN_INCORRECTO es 401 y no debe cerrar la sesión del organizador).
  - En el servidor: el mismo `Authorization: Bearer`, con un `AuthenticationManager` propio que reparte entre el validador de JWT de la 001 y el nuevo `SesionParticipanteProvider` (2.8). Así RF32 sale solo: una sesión de participante válida en `/api/competiciones/**` es una identidad sin el rol ORGANIZADOR (403 NO_AUTORIZADO), y una que ya no existe es un token desconocido (401 NO_AUTENTICADO).
- **D8. FINALIZADA no borra nada: se comprueba al usar (RF19, RF20).** El paso a FINALIZADA no vacía `hash_token_sesion`. El filtro encuentra la sesión, ve la competición en FINALIZADA y responde SESION_FINALIZADA (no SESION_NO_VALIDA). Un código válido de una competición FINALIZADA da ENTRADA_CERRADA. Así `cambiarEstado` de la 001 no cambia.
- **D9. Límite de códigos fallidos en memoria (RF39).**
  - "Origen" = IP del cliente. IPv4 tal cual; IPv6 agrupada por su prefijo /64 (un móvil recibe un /64 entero y podría ir cambiando de dirección dentro de él).
  - Mecanismo: un `ConcurrentHashMap<String, Registro>` en el bean `LimiteIntentosCodigo`, con `compute` para que cada actualización sea atómica. Ventana fija: el primer fallo abre una ventana de 10 minutos; al llegar a 30 fallos dentro de ella, el origen queda bloqueado 15 minutos desde ese fallo (PQ1-a). Durante el bloqueo se rechaza sin mirar el código y sin contar; al terminar, se borra el registro (empieza de cero). Los códigos válidos no tocan nada.
  - Por qué en memoria y no en una tabla: el modelo de datos está cerrado (11 tablas) y no hay que añadir una tabla para esto; el back es una sola instancia (un contenedor), así que la memoria del proceso basta. Si el back se reinicia, los contadores se pierden: aceptable (como mucho, un atacante gana 30 intentos más). Sin dependencias nuevas (ni Bucket4j ni Redis).
  - Limpieza: cuando el mapa supera 5.000 entradas, al registrar un fallo se borran las caducadas.
  - Proxy: en producción el back estará detrás de Nginx (memoria 6.2), así que `request.getRemoteAddr()` sería la IP de Nginx y todos compartirían origen. Se activa `server.forward-headers-strategy: native`: Tomcat lee `X-Forwarded-For` **solo si la petición viene de una IP interna** (redes privadas y localhost, que es donde estará Nginx dentro de Docker Compose), así que un cliente de internet no puede falsificar su origen. Para la spec de despliegue queda anotado que Nginx debe poner `proxy_set_header X-Forwarded-For $remote_addr;` (sobrescribe la cabecera que mande el cliente).
- **D10. Reloj inyectable.** Un bean `Clock` (`RelojConfig`) que usan `LimiteIntentosCodigo` y las comprobaciones de PIN. En los tests se sustituye por un `RelojPrueba` que se puede adelantar ("pasan 15 minutos") sin ningún `sleep`.
- **D11. Un único código por respuesta (RF34), con hora de reintento cuando toca.** Cada servicio lanza la excepción en la primera comprobación que falla, en el orden de RF34. El formato sigue siendo `{"codigos": ["..."]}` y, solo para PIN_BLOQUEADO y DEMASIADOS_INTENTOS_CODIGO, un campo más `"reintentarDesde": "2027-06-19T10:42:00Z"`. DEMASIADOS_INTENTOS_CODIGO responde 429 con la cabecera estándar `Retry-After` (segundos).
- **D12. Ningún PIN ni token en registros (RF27).** Spring Boot no registra cuerpos ni cabeceras por defecto, y no se activa `CommonsRequestLoggingFilter`. Además, los `record` de petición que llevan PIN sobrescriben `toString()` para mostrar `****`, por si algún día se registrase una petición o apareciese en una traza. Los PIN nunca van en URL: todas las entradas son POST con cuerpo JSON. El código de equipo sí puede ir en la URL (`/c/K7M4XQ`) y en los registros.
- **D13. Baja de un equipo: se borran sus participantes en el servicio, sin `ON DELETE CASCADE`.** Es explícito y deja abierta la decisión de la 003 sobre equipos con resultados.
- **D14. Lista sin N+1.** La lista del organizador se arma con dos consultas: equipos con su categoría (`join fetch`) y todos los participantes de la competición; el servicio los agrupa por equipo en memoria.

## 2. Back

### 2.1 Migración Flyway `V3__inscripcion.sql`

```sql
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
```
- `VARCHAR(64)` y no `CHAR(64)`: `ddl-auto: validate` espera `varchar` para un `String`. `SMALLINT` ↔ `short`, como `personas_por_equipo` en la 001.
- `hash_pin` con `VARCHAR(100)`, como `usuario.hash_contrasena` (un BCrypt ocupa 60).
- Los comentarios del SQL explican cada restricción, como en V1 (Jorge las tiene que defender).

### 2.2 Entidades y enums (`entity`)

- **`Equipo`**: id; `@ManyToOne(LAZY, optional=false) competicion`; `@ManyToOne(LAZY, optional=false) categoria`; nombre; codigo; `boolean pagado`; `Instant fechaPago`. Constructor `Equipo(Competicion, Categoria, String nombre, String codigo)`. Setters `setNombre`, `setCategoria`, `cambiarCodigo(String)`. Sin `@OneToMany`.
- **`Participante`**: id; `@ManyToOne(LAZY, optional=false) equipo`; nombre; `@Enumerated(STRING) TallaCamiseta tallaCamiseta` (nullable); `hashTokenSesion`; `hashPin`; `boolean pinTemporal`; `short intentosPinFallidos`; `short bloqueosPinSeguidos`; `Instant fechaBloqueoPin`; `Instant fechaAlta`. Constructor `Participante(Equipo, String nombre, TallaCamiseta talla, String hashPin, Instant fechaAlta)`. La lógica del PIN vive en la entidad (se prueba sin Spring):
  - `EstadoPin estadoPin(Instant ahora)`: `DEFINITIVO` si `bloqueosPinSeguidos >= 3`; `BLOQUEADO` si `fechaBloqueoPin != null` y `ahora < fechaBloqueoPin + 15 min`; si no, `LIBRE` (y si había un bloqueo vencido, vacía `fechaBloqueoPin`).
  - `Instant finBloqueo()`: `fechaBloqueoPin + 15 min`.
  - `void registrarAcierto()`: los dos contadores a 0 y `fechaBloqueoPin = null`.
  - `EstadoPin registrarFallo(Instant ahora)`: `intentos++`; si llega a 5: `bloqueos++`, `intentos = 0`, `fechaBloqueoPin = ahora` y devuelve `BLOQUEADO` o `DEFINITIVO` (si `bloqueos == 3`); si no, `LIBRE` (= PIN_INCORRECTO).
  - `void restablecerPin(String hashTemporal)`: `hashPin`, `pinTemporal = true`, `hashTokenSesion = null`, contadores a 0, `fechaBloqueoPin = null` (RF40).
  - `void fijarPinPropio(String hash)`: `hashPin = hash`, `pinTemporal = false` (RF38).
  - `void abrirSesion(String hashSesion)`; `setNombre`, `setTallaCamiseta`.
- **`enum EstadoPin { LIBRE, BLOQUEADO, DEFINITIVO }`**.
- **`enum TallaCamiseta { XS, S, M, L, XL, XXL }`** con `static Optional<TallaCamiseta> desde(String)`: comparación **exacta** con `name()` ("m" no vale, RF17).
- **`EstadoCompeticion`** (001), dos métodos nuevos:
  - `boolean inscripcionAbierta()`: INSCRIPCION_ABIERTA o EN_CURSO (RF6, RF19);
  - `boolean edicionParticipante()`: solo INSCRIPCION_ABIERTA (RF30).
- Constantes del PIN en `ReglasPin` (2.4): `MAX_FALLOS = 5`, `DURACION_BLOQUEO = Duration.ofMinutes(15)`, `MAX_BLOQUEOS = 3`.

### 2.3 Repositorios

- **`EquipoRepository`**:
  - `@Query("select e from Equipo e join fetch e.categoria where e.competicion.id = :compId order by e.id") List<Equipo> listarConCategoria(Long compId)` (orden de alta);
  - `Optional<Equipo> findByIdAndCompeticionId(Long id, Long compId)`;
  - `boolean existsByCodigo(String codigo)`;
  - `@Query("select new com.klasifika.repository.IdsEquipo(e.id, e.competicion.id) from Equipo e where e.codigo = :codigo") Optional<IdsEquipo> buscarIds(String codigo)` (D6; `IdsEquipo` es un `record` del paquete `repository`);
  - `@Query("select e from Equipo e join fetch e.categoria join fetch e.competicion c join fetch c.organizacion where e.codigo = :codigo") Optional<Equipo> buscarPorCodigo(String codigo)`;
  - `boolean existsByCategoriaId(Long categoriaId)` (RF24);
  - `boolean existsNombreEnCompeticion(Long compId, String nombre, Long excluirId)` (JPQL `lower(trim(e.nombre)) = lower(:nombre)`, igual que `CategoriaRepository`).
- **`ParticipanteRepository`**:
  - `List<Participante> findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(Long compId)` (D14);
  - `List<Participante> findByEquipoIdOrderByFechaAltaAscIdAsc(Long equipoId)` (orden de entrada);
  - `long countByEquipoId(Long equipoId)`;
  - `Optional<Participante> findByIdAndEquipoId(Long id, Long equipoId)`;
  - `@Query("select new com.klasifika.repository.SesionEncontrada(p.id, e.id, c.id, c.estado) from Participante p join p.equipo e join e.competicion c where p.hashTokenSesion = :hash") Optional<SesionEncontrada> buscarSesion(String hash)` (filtro de seguridad, 2.8);
  - `boolean existsNombreEnEquipo(Long equipoId, String nombre, Long excluirId)`;
  - `@Query("select count(e) > 0 from Equipo e where e.competicion.id = :compId and (select count(p) from Participante p where p.equipo = e) > 1") boolean hayEquipoConVarios(Long compId)` (RF25);
  - `@Modifying @Query("delete from Participante p where p.equipo.id = :equipoId") int borrarDelEquipo(Long equipoId)` (D13).
- **`CompeticionRepository`** (001), uno nuevo: `@Lock(PESSIMISTIC_WRITE) @Query("select c from Competicion c where c.id = :id") Optional<Competicion> findParaModificarPorId(Long id)` (D5, D6).

### 2.4 Piezas de apoyo

| Clase | Paquete | Contenido |
| --- | --- | --- |
| `CodigoEquipo` | `service` | `final`, estática. `ALFABETO`; `Optional<String> normalizar(String crudo)` (D1: quita espacios y guiones, mayúsculas `Locale.ROOT`, formato; vacío si no vale). |
| `GeneradorCodigoEquipo` | `service` | `@Component` con `SecureRandom`; `String nuevo()` (D1). Bean propio para poder sustituirlo con `@MockitoBean` en los tests de colisión. |
| `ReintentoCodigoEquipo` | `service` | `@Component`, **sin** `@Transactional`; `<T> T ejecutar(Supplier<T>)`: hasta 3 intentos; captura solo `DataIntegrityViolationException` cuya restricción sea `uk_equipo_codigo` (con `Restricciones.nombre`, abajo); cualquier otra excepción sale tal cual (D2). |
| `Restricciones` | `error` | `final`, estática: `static String nombre(Throwable)` recorre las causas hasta `ConstraintViolationException` y devuelve `getConstraintName()`. Se extrae de `ManejadorErrores` para usarla en los dos sitios. |
| `ReglasPin` | `service` | `final`, estática. Constantes (2.2); `boolean bienFormado(String)`; `boolean esTrivial(String)`; `void validarNuevo(String pin)`: 400 PIN_INVALIDO o 400 PIN_DEMASIADO_FACIL (D3). |
| `GeneradorPin` | `service` | `@Component`; `String temporal()` (D3). |
| `TokenSesion` | `service` | `@Component` con `SecureRandom`; `record Generado(String claro, String resumen)`; `Generado generar()`; `String resumen(String)` (SHA-256 hex); `boolean formatoValido(String)` (`^[A-Za-z0-9_-]{43}$`) (D4). Nunca escribe un token en el registro ni en el mensaje de una excepción. |
| `LimiteIntentosCodigo` | `service` | `@Component` (D9). Valores de `application.yml` (2.11). `record Registro(Instant inicioVentana, int fallos, Instant bloqueadoHasta)`. `void comprobar(String origen)`: si hay bloqueo vigente → 429 DEMASIADOS_INTENTOS_CODIGO con `reintentarDesde = bloqueadoHasta`; si estaba vencido, borra el registro. `void registrarFallo(String origen)`: `compute` atómico (ventana nueva si no hay o ha pasado; si llega al máximo, `bloqueadoHasta = ahora + bloqueo`); limpieza si hay más de 5.000 entradas. |
| `OrigenPeticion` | `config` | `final`, estática: `static String clave(HttpServletRequest)`: `getRemoteAddr()`; IPv6 → `"v6:" +` los 8 primeros bytes en hexadecimal (/64) (D9). |
| `RelojConfig` | `config` | `@Bean Clock reloj()` = `Clock.systemUTC()` (D10). |

### 2.5 DTO (`dto`, todos `record`)

| DTO | Campos |
| --- | --- |
| `EquipoRequest` | String nombre, Long categoriaId |
| `ParticipanteRequest` | String nombre, String tallaCamiseta (null o "" = sin talla) |
| `ParticipanteOrgDto` | Long id, String nombre, String tallaCamiseta |
| `EquipoDto` | Long id, String nombre, Long categoriaId, String categoriaNombre, String codigo (sin guion), List<ParticipanteOrgDto> participantes (orden de entrada) |
| `ListaEquiposDto` | Long competicionId, String competicionNombre, String estado, int personasPorEquipo, int totalEquipos, List<CategoriaDto> categorias, List<EquipoDto> equipos |
| `PinTemporalDto` | String pinTemporal (`toString()` enmascarado) |
| `CodigoRequest` | String codigo |
| `UnirseRequest` | String codigo, String nombre, String tallaCamiseta, String pin (`toString()` enmascarado) |
| `XaEstouRequest` | String codigo, Long participanteId, String pin (`toString()` enmascarado) |
| `PinNovoRequest` | String codigo, Long participanteId, String pinActual, String pinNovo (`toString()` enmascarado) |
| `IntegranteDto` | Long id, String nombre |
| `EquipoPublicoDto` | String competicionNombre, String organizacionNombre, Long equipoId, String equipoNombre, String categoriaNombre, List<IntegranteDto> integrantes, int plazasLibres |
| `BienvenidaDto` | Long participanteId, String nombre, String tallaCamiseta, Long equipoId, String equipoNombre, String categoriaNombre, String competicionNombre, String organizacionNombre, String estadoCompeticion, List<IntegranteDto> integrantes, int plazasLibres, boolean edicionPermitida |
| `EntradaDto` | boolean debeElegirPin, String tokenSesion, BienvenidaDto participante. Con PIN temporal correcto: `debeElegirPin = true` y los otros dos `null` (RF38) |

Ningún DTO lleva resúmenes, la marca `pin_temporal`, contadores ni estado de bloqueo (RF5, RF14). El único PIN que sale del servidor es `PinTemporalDto`, y el único token, `EntradaDto.tokenSesion`.

`ErrorRespuesta` (001) pasa a `record ErrorRespuesta(List<String> codigos, @JsonInclude(NON_NULL) Instant reintentarDesde)`, con un constructor de un argumento para no tocar el código existente. `NegocioException` gana un campo opcional `Instant reintentarDesde` y el constructor `(HttpStatus, String codigo, Instant reintentarDesde)` (D11).

### 2.6 Endpoints REST

**Organizador** (bajo `/api/competiciones/**`, que ya exige ORGANIZADOR). `InscripcionController`, `@RequestMapping("/api/competiciones/{id}/equipos")`:

| Método y ruta | Entrada | Salida OK | Errores propios (además de 401/403/404 competición) | RF |
| --- | --- | --- | --- | --- |
| GET `` | - | 200 ListaEquiposDto | - | RF5, RF6 |
| POST `` | EquipoRequest | 201 EquipoDto | 409 INSCRIPCION_CERRADA; 400 NOMBRE_EQUIPO_VACIO, NOMBRE_EQUIPO_DEMASIADO_LARGO; 404 CATEGORIA_NO_ENCONTRADA; 409 EQUIPO_DUPLICADO | RF1-RF4, RF7 |
| PUT `/{equipoId}` | EquipoRequest | 200 EquipoDto | 404 EQUIPO_NO_ENCONTRADO + los del alta | RF22 |
| DELETE `/{equipoId}` | - | 204 | 404 EQUIPO_NO_ENCONTRADO; 409 INSCRIPCION_CERRADA | RF22 |
| POST `/{equipoId}/codigo` | - | 200 EquipoDto (código nuevo) | 404 EQUIPO_NO_ENCONTRADO; 409 INSCRIPCION_CERRADA | RF41 |
| PUT `/{equipoId}/participantes/{participanteId}` | ParticipanteRequest | 200 ParticipanteOrgDto | 404 EQUIPO_NO_ENCONTRADO, PARTICIPANTE_NO_ENCONTRADO; 409 INSCRIPCION_CERRADA; 400 NOMBRE_PARTICIPANTE_*, TALLA_INVALIDA; 409 NOMBRE_PARTICIPANTE_DUPLICADO | RF31 |
| DELETE `/{equipoId}/participantes/{participanteId}` | - | 204 | 404 EQUIPO_NO_ENCONTRADO, PARTICIPANTE_NO_ENCONTRADO; 409 INSCRIPCION_CERRADA | RF22 |
| POST `/{equipoId}/participantes/{participanteId}/restablecer-pin` | - | 200 PinTemporalDto | 404 EQUIPO_NO_ENCONTRADO, PARTICIPANTE_NO_ENCONTRADO; 409 INSCRIPCION_CERRADA | RF40 |

**Entrada** (pública; el código y los PIN van en el cuerpo). `EntradaController`, `@RequestMapping("/api/entrada")`. Todas reciben el origen con `OrigenPeticion.clave(request)`:

| Método y ruta | Entrada | Salida OK | Errores (en el orden de RF34) | RF |
| --- | --- | --- | --- | --- |
| POST `/consulta` | CodigoRequest | 200 EquipoPublicoDto | 429 DEMASIADOS_INTENTOS_CODIGO; 404 CODIGO_NO_VALIDO; 409 ENTRADA_CERRADA | RF13, RF14, RF19, RF39 |
| POST `/unirse` | UnirseRequest | 201 EntradaDto | los anteriores; 409 EQUIPO_COMPLETO; 400 NOMBRE_PARTICIPANTE_*, TALLA_INVALIDA, PIN_INVALIDO, PIN_DEMASIADO_FACIL; 409 NOMBRE_PARTICIPANTE_DUPLICADO | RF14-RF17, RF20 |
| POST `/xa-estou` | XaEstouRequest | 200 EntradaDto | los de consulta; 404 PARTICIPANTE_NO_ENCONTRADO; 423 PIN_BLOQUEADO_DEFINITIVO, PIN_BLOQUEADO; 401 PIN_INCORRECTO | RF36, RF37, RF38 (paso 1) |
| POST `/pin-novo` | PinNovoRequest | 200 EntradaDto | los de xa-estou; 409 CAMBIO_PIN_NO_PERMITIDO; 400 PIN_INVALIDO, PIN_DEMASIADO_FACIL, PIN_IGUAL_AL_TEMPORAL | RF38 (paso 2) |

La consulta es un POST, aunque no crea nada, porque sí cambia algo en el servidor (un código fallido suma en el límite de RF39) y así las cuatro operaciones reciben el código igual.

**Participante** (exige sesión de participante). `ParticipanteController`, `@RequestMapping("/api/participante")`:

| Método y ruta | Entrada | Salida OK | Errores | RF |
| --- | --- | --- | --- | --- |
| GET `/yo` | - | 200 BienvenidaDto | 401 SESION_NO_VALIDA, SESION_FINALIZADA | RF20, RF21, RF29, RF42 |
| PUT `/yo` | ParticipanteRequest | 200 BienvenidaDto | 401 SESION_NO_VALIDA, SESION_FINALIZADA; 409 EDICION_PARTICIPANTE_CERRADA; 400 NOMBRE_PARTICIPANTE_*, TALLA_INVALIDA; 409 NOMBRE_PARTICIPANTE_DUPLICADO | RF30 |

No hay ningún id en estas rutas: siempre se actúa sobre el participante de la sesión (RF21).

**Estados HTTP de los códigos nuevos:**
- 400: NOMBRE_EQUIPO_*, NOMBRE_PARTICIPANTE_VACIO/DEMASIADO_LARGO, TALLA_INVALIDA, PIN_INVALIDO, PIN_DEMASIADO_FACIL, PIN_IGUAL_AL_TEMPORAL.
- 401: SESION_NO_VALIDA, SESION_FINALIZADA, PIN_INCORRECTO.
- 404: EQUIPO_NO_ENCONTRADO, PARTICIPANTE_NO_ENCONTRADO, CODIGO_NO_VALIDO.
- 409: INSCRIPCION_CERRADA, EQUIPO_DUPLICADO, NOMBRE_PARTICIPANTE_DUPLICADO, EQUIPO_COMPLETO, ENTRADA_CERRADA, EDICION_PARTICIPANTE_CERRADA, CATEGORIA_CON_EQUIPOS, MODALIDAD_CON_EQUIPOS, CAMBIO_PIN_NO_PERMITIDO.
- 423 (*Locked*): PIN_BLOQUEADO (con `reintentarDesde`), PIN_BLOQUEADO_DEFINITIVO (sin él).
- 429 (*Too Many Requests*): DEMASIADOS_INTENTOS_CODIGO (con `reintentarDesde` y `Retry-After`).

### 2.7 Lógica de negocio (`service`)

**`AccesoCompeticion`** (001), dos métodos nuevos:
- `Optional<Competicion> bloquear(Long competicionId)`: `findParaModificarPorId`, sin filtrar por organización. `Optional` porque el código de error lo decide quien llama (CODIGO_NO_VALIDO en la entrada, SESION_NO_VALIDA en el participante).
- `void comprobarInscripcion(Competicion c)`: si `!c.getEstado().inscripcionAbierta()` → 409 INSCRIPCION_CERRADA.

**`DatosParticipante`** (clase `final` con métodos estáticos, la usan los tres servicios):
- `String validarNombre(String crudo)`: `strip()`; vacío → 400 NOMBRE_PARTICIPANTE_VACIO; > 50 → 400 NOMBRE_PARTICIPANTE_DEMASIADO_LARGO.
- `TallaCamiseta validarTalla(String texto)`: null o "" → `null`; si `TallaCamiseta.desde` no la reconoce → 400 TALLA_INVALIDA.
- `int plazasLibres(Competicion c, long ocupadas)` = `max(0, personasPorEquipo - ocupadas)`.
- `List<IntegranteDto> integrantes(List<Participante>)`; `BienvenidaDto bienvenida(Participante p, List<Participante> delEquipo)`.

**`InscripcionService`** (organizador). Todas `@Transactional` salvo `listar` (`readOnly`). Orden fijo (RF34): `cargarParaModificar` (404 competición) → equipo (`findByIdAndCompeticionId`, 404 EQUIPO_NO_ENCONTRADO) → participante (`findByIdAndEquipoId`, 404 PARTICIPANTE_NO_ENCONTRADO) → `comprobarInscripcion` (409) → validación (400 / 404 categoría) → unicidad (409).
- `ListaEquiposDto listar(Long orgId, Long compId)`: `cargarParaLeer`; cualquier estado (RF6); D14.
- `EquipoDto crearEquipo(Long orgId, Long compId, EquipoRequest req)`:
  - nombre: `strip()`; vacío → NOMBRE_EQUIPO_VACIO; > 50 → NOMBRE_EQUIPO_DEMASIADO_LARGO (RF2);
  - categoría: `categoriaId` nulo o `categorias.findByIdAndCompeticionId` vacío → 404 CATEGORIA_NO_ENCONTRADA (RF4);
  - `existsNombreEnCompeticion(compId, nombre, null)` → 409 EQUIPO_DUPLICADO (RF3);
  - `saveAndFlush(new Equipo(c, cat, nombre, nuevoCodigoLibre()))` (RF1, RF7).
- `EquipoDto editarEquipo(..., Long equipoId, EquipoRequest req)`: mismas validaciones; duplicado excluyendo el propio equipo ("Croquis" → "CROQUIS" vale); cambia nombre y categoría; **no** toca el código (RF22).
- `void eliminarEquipo(..., Long equipoId)`: `participantes.borrarDelEquipo(equipoId)` y `equipos.delete(e)` (D13). Desaparecen el código y las sesiones de sus participantes (RF22).
- `EquipoDto cambiarCodigo(..., Long equipoId)`: `e.cambiarCodigo(nuevoCodigoLibre())`; `saveAndFlush`; **no** toca sesiones ni PIN (RF41).
- `private String nuevoCodigoLibre()`: hasta 10 veces `generador.nuevo()` mientras `existsByCodigo`; si se agotan, `IllegalStateException` (no ocurrirá en la práctica) (D2).
- `ParticipanteOrgDto editarParticipante(..., Long participanteId, ParticipanteRequest req)`: `validarNombre`, `validarTalla`, `existsNombreEnEquipo(equipoId, nombre, participanteId)` → NOMBRE_PARTICIPANTE_DUPLICADO; no toca sesión ni PIN (RF31).
- `void eliminarParticipante(...)`: `participantes.delete(p)` (RF22).
- `PinTemporalDto restablecerPin(...)`: `pin = generadorPin.temporal()`; `p.restablecerPin(encoder.encode(pin))`; `saveAndFlush`; devuelve `new PinTemporalDto(pin)` (RF40).

`InscripcionController` llama a `crearEquipo` y `cambiarCodigo` a través de `reintento.ejecutar(() -> ...)` (D2).

**`EntradaService`** (público). Pasos comunes:
- `private IdsEquipo localizar(String codigoCrudo, String origen)`: `limite.comprobar(origen)` (429) → `CodigoEquipo.normalizar` → `equipos.buscarIds` → si falla algo: `limite.registrarFallo(origen)` y 404 CODIGO_NO_VALIDO (mismo código para inexistente, eliminado, sustituido o mal formado, RF13).
- `private Equipo cargarBloqueado(IdsEquipo ids, String codigo, String origen)`: `acceso.bloquear(ids.competicionId())` → `equipos.buscarPorCodigo(codigo)` con el bloqueo; si ya no está o su id cambió → fallo + CODIGO_NO_VALIDO (D6); si `!estado.inscripcionAbierta()` → 409 ENTRADA_CERRADA (RF19).
- `private Participante comprobarPin(Equipo e, Long participanteId, String pin)`: `findByIdAndEquipoId` → 404 PARTICIPANTE_NO_ENCONTRADO; `estadoPin(ahora)`: `DEFINITIVO` → 423 PIN_BLOQUEADO_DEFINITIVO; `BLOQUEADO` → 423 PIN_BLOQUEADO con `finBloqueo()`; si `!bienFormado(pin) || !encoder.matches(pin, hashPin)` → `registrarFallo(ahora)` y 401 PIN_INCORRECTO, o 423 según lo que devuelva; si no, `registrarAcierto()` (RF37).
- `private EntradaDto abrirSesion(Participante p)`: `tokens.generar()`; `p.abrirSesion(resumen)` (sustituye la anterior: el otro móvil la pierde); `saveAndFlush`; devuelve `EntradaDto(false, claro, bienvenida)` (RF20).

Operaciones:
- `EquipoPublicoDto consultar(CodigoRequest req, String origen)` (`readOnly`, **sin** bloqueo: solo lee): `localizar` → `buscarPorCodigo` → FINALIZADA → 409 ENTRADA_CERRADA → datos, integrantes `{id, nombre}` en orden de entrada y plazas libres (RF14). Nada indica PIN temporal ni bloqueos.
- `EntradaDto unirse(UnirseRequest req, String origen)` (`@Transactional`), orden de RF34: `localizar` → `cargarBloqueado` → `countByEquipoId >= personasPorEquipo` → 409 EQUIPO_COMPLETO (RF15) → `validarNombre` → `validarTalla` → `ReglasPin.validarNuevo(pin)` → `existsNombreEnEquipo` → 409 NOMBRE_PARTICIPANTE_DUPLICADO (RF16) → `saveAndFlush(new Participante(e, nombre, talla, encoder.encode(pin), reloj.instant()))` → `abrirSesion`.
- `EntradaDto xaEstou(XaEstouRequest req, String origen)` (`@Transactional(noRollbackFor = NegocioException.class)`, D5): `localizar` → `cargarBloqueado` → `comprobarPin` → si `p.isPinTemporal()` → `EntradaDto(true, null, null)` sin sesión (RF38 paso 1); si no → `abrirSesion` (RF36).
- `EntradaDto elegirPinNovo(PinNovoRequest req, String origen)` (`@Transactional(noRollbackFor = NegocioException.class)`): `localizar` → `cargarBloqueado` → `comprobarPin(pinActual)` (el acierto queda guardado aunque falle lo siguiente) → `!p.isPinTemporal()` → 409 CAMBIO_PIN_NO_PERMITIDO → `validarNuevo(pinNovo)` → `pinNovo.equals(pinActual)` → 400 PIN_IGUAL_AL_TEMPORAL → `p.fijarPinPropio(encoder.encode(pinNovo))` → `abrirSesion` (RF38 paso 2). Dos elecciones simultáneas: la segunda espera el bloqueo, su `pinActual` ya no coincide y cuenta como fallo (PIN_INCORRECTO).

**`ParticipanteService`** (con sesión):
- `BienvenidaDto bienvenida(ParticipanteSesion s)` (`readOnly`): carga el participante por `s.participanteId()` y su equipo; `edicionPermitida = estado.edicionParticipante()`.
- `BienvenidaDto corregirDatos(ParticipanteSesion s, ParticipanteRequest req)` (`@Transactional`):
  1. `acceso.bloquear(s.competicionId())`;
  2. vuelve a comprobar la sesión con el bloqueo: el participante existe y su `hashTokenSesion` sigue siendo `s.resumenSesion()`, si no 401 SESION_NO_VALIDA; competición en FINALIZADA → 401 SESION_FINALIZADA (D6);
  3. estado distinto de INSCRIPCION_ABIERTA → 409 EDICION_PARTICIPANTE_CERRADA (RF30);
  4. `validarNombre`, `validarTalla`, duplicado excluyéndose a sí mismo;
  5. guarda y devuelve la bienvenida (el cliente actualiza la cabecera, RF42).

**Cambios en código de la 001 (ampliación de la RF34 de la 001, RF33 de esta spec):**
- **Bloqueo**: no hay que tocar cómo se bloquea. En el código actual, `CompeticionService.cambiarEstado` ya llama a `cargarParaModificar` (el `FOR UPDATE`) en **todas** las transiciones, también a FINALIZADA, y `CategoriaService.eliminar` y `CompeticionService.actualizar` también lo toman. Lo nuevo es que ahora el resto de operaciones (las de inscripción) toman el mismo bloqueo, y que dos operaciones de la 001 comprueban los equipos **dentro** de esa transacción bloqueada:
- `CategoriaService.eliminar`: tras `cargarEditable` y `buscar`, si `equipos.existsByCategoriaId(catId)` → 409 CATEGORIA_CON_EQUIPOS (RF24). Orden: CONFIGURACION_BLOQUEADA → CATEGORIA_NO_ENCONTRADA → CATEGORIA_CON_EQUIPOS. Renombrar no cambia.
- `CompeticionService.actualizar`: tras `lanzarSiHayErrores` y antes de `comprobarDuplicado`, si `modalidad == 1` y `participantes.hayEquipoConVarios(id)` → 409 MODALIDAD_CON_EQUIPOS (RF25). De 1 a 2 no se comprueba nada.
- Los tests de `ConcurrenciaIT` de la 001 siguen igual (su mecánica se extrae a `CoordinadorBloqueo`, 4).

### 2.8 Seguridad (`config`)

- **`ParticipanteSesion`** (`record`): `Long participanteId, Long equipoId, Long competicionId, String resumenSesion`. Es el *principal* de la sesión; los controladores lo reciben con `@AuthenticationPrincipal ParticipanteSesion sesion`.
- **`SesionParticipanteAuthentication extends AbstractAuthenticationToken`**: guarda el `ParticipanteSesion`, autoridad `ROLE_PARTICIPANTE`, `setAuthenticated(true)`.
- **`SesionFinalizadaException extends AuthenticationException`**: distingue SESION_FINALIZADA (D8).
- **`SesionParticipanteProvider`** (`@Component`, `AuthenticationProvider`):
  - recibe el `BearerTokenAuthenticationToken`; si `!tokens.formatoValido(token)` → `InvalidBearerTokenException`;
  - `participantes.buscarSesion(tokens.resumen(token))`; si no existe → `InvalidBearerTokenException`; si la competición está en FINALIZADA → `SesionFinalizadaException`;
  - si no, devuelve `SesionParticipanteAuthentication`.
- **`SecurityConfig`** (001), cambios:
  - `requestMatchers(HttpMethod.POST, "/api/entrada/**").permitAll()`;
  - `requestMatchers("/api/participante/**").hasRole("PARTICIPANTE")`;
  - en `oauth2ResourceServer`, `.jwt(...)` se sustituye por `.authenticationManagerResolver(req -> gestor)` (son incompatibles entre sí), con:
    ```java
    JwtAuthenticationProvider proveedorJwt = new JwtAuthenticationProvider(jwtDecoder);
    proveedorJwt.setJwtAuthenticationConverter(convertidorDeRoles());
    AuthenticationManager gestor = auth -> {
        String token = ((BearerTokenAuthenticationToken) auth).getToken();
        return esJwt(token) ? proveedorJwt.authenticate(auth) : proveedorSesion.authenticate(auth);
    };
    ```
    `esJwt` = el token tiene exactamente dos `.`; `jwtDecoder` y `proveedorSesion` se inyectan en el método `filtros`;
  - `bearerTokenResolver`: el `DefaultBearerTokenResolver` de siempre, pero devuelve `null` en `/api/entrada/**`, para que una cabecera sobrante (por ejemplo, una sesión vieja) no haga fallar una ruta pública.
- **`RespuestaNoAutenticado`** (001): si la ruta empieza por `/api/participante/` responde 401 `SESION_FINALIZADA` cuando la excepción (o su causa) es `SesionFinalizadaException`, y 401 `SESION_NO_VALIDA` en cualquier otro caso (sin token, token desconocido). En el resto de rutas, 401 NO_AUTENTICADO como en la 001 (una sesión finalizada en una ruta del organizador es "ya no válida", RF32).
- **`RespuestaNoAutorizado`** (001): en `/api/participante/**` (un JWT de organizador, que no tiene el rol PARTICIPANTE) responde **401 SESION_NO_VALIDA** (RF32); en el resto, igual que en la 001.

### 2.9 Errores (`error`)

- `CodigoError`: añadir NOMBRE_EQUIPO_VACIO, NOMBRE_EQUIPO_DEMASIADO_LARGO, EQUIPO_DUPLICADO, EQUIPO_NO_ENCONTRADO, PARTICIPANTE_NO_ENCONTRADO, INSCRIPCION_CERRADA, CATEGORIA_CON_EQUIPOS, MODALIDAD_CON_EQUIPOS, CODIGO_NO_VALIDO, DEMASIADOS_INTENTOS_CODIGO, ENTRADA_CERRADA, NOMBRE_PARTICIPANTE_VACIO, NOMBRE_PARTICIPANTE_DEMASIADO_LARGO, NOMBRE_PARTICIPANTE_DUPLICADO, EQUIPO_COMPLETO, TALLA_INVALIDA, PIN_INVALIDO, PIN_DEMASIADO_FACIL, PIN_IGUAL_AL_TEMPORAL, PIN_INCORRECTO, PIN_BLOQUEADO, PIN_BLOQUEADO_DEFINITIVO, CAMBIO_PIN_NO_PERMITIDO, SESION_NO_VALIDA, SESION_FINALIZADA, EDICION_PARTICIPANTE_CERRADA (26 códigos).
- `ManejadorErrores` (001):
  - `negocio`: si la excepción trae `reintentarDesde`, lo incluye en el cuerpo; con 429 añade `Retry-After` en segundos (D11).
  - `DataIntegrityViolationException`: usa `Restricciones.nombre` y pasa de "nombre → código" a "nombre → (estado, código)":
    - `uk_equipo_competicion_nombre` → 409 EQUIPO_DUPLICADO;
    - `uk_participante_equipo_nombre` → 409 NOMBRE_PARTICIPANTE_DUPLICADO;
    - `ck_participante_talla` → 400 TALLA_INVALIDA;
    - `fk_equipo_categoria` → 409 CATEGORIA_CON_EQUIPOS (red de seguridad del borrado de categorías);
    - los de la 001 siguen igual; cualquier otra (incluido `uk_equipo_codigo` si se agotan los reintentos) → 409 PETICION_INVALIDA.
  - `HttpMessageNotReadableException`: campo `categoriaId` → 404 CATEGORIA_NO_ENCONTRADA; `participanteId` → 404 PARTICIPANTE_NO_ENCONTRADO.
  - `MethodArgumentTypeMismatchException`: `equipoId` → 404 EQUIPO_NO_ENCONTRADO; `participanteId` → 404 PARTICIPANTE_NO_ENCONTRADO.

### 2.10 Controladores

Finos, como en la 001:
- `InscripcionController`: `orgId` con `UsuarioToken.organizacionId(jwt)`; `crearEquipo` y `cambiarCodigo` por `ReintentoCodigoEquipo` (D2).
- `EntradaController`: sin autenticación; pasa `OrigenPeticion.clave(request)` al servicio.
- `ParticipanteController`: `@AuthenticationPrincipal ParticipanteSesion`.

### 2.11 Configuración (`application.yml`)

```yaml
server:
  forward-headers-strategy: native   # detrás de Nginx: IP real del cliente (D9)
klasifika:
  intentos-codigo:                   # RF39 (PQ1-a)
    max-fallos: 30
    ventana: PT10M
    bloqueo: PT15M
```
Los 5 fallos y los 15 minutos del PIN son reglas de la spec y van como constantes en `ReglasPin`, no en configuración.

## 3. Front

### 3.1 Estructura nueva (`front/src/app`)

```
app.config.ts                                (001) withInterceptors([authInterceptor, participanteInterceptor])
app.routes.ts                                (001) rutas nuevas (3.4)
core/api/modelos.ts                          (001) + interfaces de 2.5 y TALLAS = ['XS','S','M','L','XL','XXL']
core/api/errores.ts                          (001) + extraerReintento(err): string | null
core/api/inscripcion.service.ts              endpoints del organizador (2.6)
core/api/entrada.service.ts                  /api/entrada/** y /api/participante/yo
core/auth/auth.interceptor.ts                (001) ignora /api/participante/** y /api/entrada/**
core/i18n/traduccion.service.ts              (001) t(clave, params?) con marcadores {nombre}
core/i18n/traducir.pipe.ts                   (001) transform(clave, params?)
core/i18n/gl.ts                              (001) + textos nuevos (3.5)
core/participante/codigo-equipo.ts           normalizarCodigo, formatearCodigo, enlaceCodigo, urlWhatsApp
core/participante/sesion-participante.service.ts
core/participante/participante.interceptor.ts
core/participante/participante.guard.ts
core/inicio/inicio.ts                        redirigirInicio (RedirectFunction, RF29)
shared/mensajes-error.component.ts           (001) + input opcional reintentarDesde (hora en {hora})
features/competiciones/configuracion/configuracion.component.ts   (001) + enlace a "Parellas" salvo en BORRADOR
features/competiciones/parejas/parejas.component.{ts,css}
features/competiciones/parejas/alta-equipo.component.ts
features/competiciones/parejas/pin-temporal-dialogo.component.ts
features/competiciones/parejas/parejas.util.ts      columnaIntegrantes, columnaTallas, filtrarEquipos, textoCompartir
features/participante/marco-participante.component.ts  cabecera fija + <router-outlet>
features/participante/cabecera-participante.component.ts
features/participante/entrada.component.{ts,css}       código → equipo → formularios
features/participante/unirse.component.ts
features/participante/xa-estou.component.ts
features/participante/pin-novo.component.ts
features/participante/pin-dobre.component.ts           dos campos de PIN, emite solo si coinciden (RF10)
features/participante/bienvenida.component.{ts,css}
features/participante/sesion-non-valida.component.ts
features/participante/competicion-rematada.component.ts
testing/datos-prueba.ts                      (001) + listaEquiposPrueba(), equipoPublicoPrueba(), bienvenidaPrueba()
```

### 3.2 Núcleo

- **`codigo-equipo.ts`** (funciones puras):
  - `normalizarCodigo(texto)`: igual que el servidor (quita espacios y guiones, mayúsculas); se usa para el filtro de "Parellas" y para el enlace. La validación de verdad la hace el servidor.
  - `formatearCodigo('K7M4XQ') = 'K7M-4XQ'`.
  - `enlaceCodigo(codigo) = \`${location.origin}/c/${codigo}\`` (RF9).
  - `urlWhatsApp(texto) = 'https://wa.me/?text=' + encodeURIComponent(texto)` (abre WhatsApp sin destinatario, RF8).
- **`SesionParticipanteService`** (D7):
  - clave `localStorage` `klasifika.participante` con `{ token, participanteId, equipoId, nombre, equipoNombre }`;
  - `sesion` (signal de solo lectura), `tieneSesion` (computed);
  - `guardar(e: EntradaDto)` sustituye la anterior (una sola sesión por dispositivo, RF28); `actualizarDatos(b: BienvenidaDto)` refresca nombre y equipo (RF42); `borrar()`.
- **`participanteInterceptor`**: solo en URLs que empiezan por `/api/participante/`: añade `Authorization: Bearer <token de participante>`; si la respuesta es 401 SESION_NO_VALIDA o SESION_FINALIZADA, llama a `borrar()` y reenvía el error. No navega: decide cada pantalla.
- **`authInterceptor`** (001): no añade el token del organizador ni hace `logout()` en `/api/participante/**` ni en `/api/entrada/**`.
- **`participanteGuard`**: sin sesión de participante → `/entrar`.
- **`TraduccionService.t(clave, params?)`**: sustituye `{nombre}` por `params.nombre`; el pipe acepta el mismo segundo argumento. Necesario para "Lucía xa entrou · queda 1 praza", "Neste móbil estás como {nome}", el texto de WhatsApp y las horas de reintento.
- **Hora de reintento**: `extraerReintento(err)` lee `reintentarDesde`; `MensajesErrorComponent` recibe un input opcional `reintentarDesde` y lo formatea con `Intl.DateTimeFormat('gl', { hour: '2-digit', minute: '2-digit' })` en el marcador `{hora}` ("Poderás tentalo de novo ás 10:42").

### 3.3 Pantalla "Parellas" (organizador)

- Ruta `competiciones/:id/parellas` (hija de `MarcoComponent`, con `authGuard`). Enlace desde `ConfiguracionComponent` solo si el estado no es BORRADOR (RF35).
- **`ParejasComponent`** (contenedor):
  - carga `inscripcion.listar(id)` en una signal `lista`; si el estado es BORRADOR → `router.navigate(['/competiciones', id])` (RF35);
  - `soloLectura = computed(() => estado === 'FINALIZADA')`: oculta alta, Copiar, Enviar por WhatsApp, Cambiar código, Restablecer PIN, edición y eliminación, y muestra `parellas.pechada` (RF35);
  - cabecera: nombre de la competición, estado traducido (`estado.<ESTADO>`) y `totalEquipos` (RF5);
  - filtro (signal `filtro`) y `equiposFiltrados = computed(() => filtrarEquipos(...))`: coincide por nombre de equipo, de participante o por código, sin distinguir mayúsculas (el código, normalizado) (RF5);
  - `AltaEquipoComponent` (hijo): nombre + `<select>` de categorías. Si va bien, recarga la lista y muestra un aviso "Creado «Croquis» · K7M-4XQ" con "Copiar" y "Enviar por WhatsApp" (RF1, RF8);
  - tabla como el boceto: Nome, Categoría, Código (`formatearCodigo`), Integrantes (`columnaIntegrantes`), Talla camiseta (`columnaTallas`) y acciones. Sin columna de pagos;
  - acciones del equipo: "Copiar" (`navigator.clipboard.writeText(textoCompartir(...))`, con un "Copiado" breve), "Enviar por WhatsApp" (`window.open(urlWhatsApp(...), '_blank', 'noopener')`), "Cambiar código", "Editar" (en línea: nombre y categoría), "Eliminar";
  - bajo cada fila, un `<details>` "Persoas" con cada participante y sus acciones: "Editar" (nombre y talla), "Restablecer PIN", "Eliminar" (RF22, RF31, RF40);
  - **confirmaciones** (RF23, RF40, RF41) con el `DialogoConfirmacionComponent` de la 001: una signal `confirmacion = signal<{ mensaje: string; accion: () => void } | null>`; solo al confirmar se llama al servidor; al cancelar, ninguna petición. Textos: `confirmar.cambiar_codigo` (el código anterior y los mensajes enviados dejan de servir; quien ya está dentro no pierde la sesión), `confirmar.restablecer_pin` (se cierra su sesión; recibirás un PIN temporal para decírselo en persona), `confirmar.eliminar_equipo`, `confirmar.eliminar_persoa`;
  - tras "Restablecer PIN", abre `PinTemporalDialogoComponent` con el PIN; el PIN solo vive en la signal mientras el diálogo está abierto y se borra al cerrarlo (RF40);
  - los errores se muestran con `MensajesErrorComponent` y no reinician lo escrito.
- **`parejas.util.ts`**:
  - `columnaIntegrantes(eq, personas)`: nombres en orden + `"(pendente)"` por plaza libre, unidos con `" · "` ("Lucía · (pendente)");
  - `columnaTallas(eq, personas)`: tallas en el mismo orden, `"—"` sin talla o plaza libre ("M · —");
  - `filtrarEquipos(equipos, texto)`;
  - `textoCompartir(competicion, equipo, codigo)`: el texto de `parellas.whatsapp` con `{equipo}`, `{competicion}`, `{codigo}` (con guion) y `{ligazon}` (`enlaceCodigo`). Lo usan "Copiar" y "Enviar por WhatsApp".
- **`PinTemporalDialogoComponent`**: `<dialog>` nativo como el de la 001; muestra el PIN en grande, el aviso `pin_temporal.aviso` (dáselo en persona; tendrá que elegir uno nuevo al entrar; no se podrá volver a ver) y un botón "Pechar".

### 3.4 Área del participante (móvil)

Rutas (`app.routes.ts`), en este orden:
```
{ path: '', pathMatch: 'full', redirectTo: redirigirInicio },                 // RF29
{ path: 'acceso', component: AccesoComponent },
{ path: '', component: MarcoParticipanteComponent, children: [                // cabecera RF42
    { path: 'entrar', component: EntradaComponent },
    { path: 'c/:codigo', component: EntradaComponent },                      // RF9
    { path: 'participante', canActivate: [participanteGuard], component: BienvenidaComponent },
    { path: 'participante/sesion-non-valida', component: SesionNonValidaComponent },
    { path: 'participante/competicion-rematada', component: CompeticionRematadaComponent } ] },
{ path: '', component: MarcoComponent, canActivate: [authGuard], children: [
    competiciones, competiciones/:id, competiciones/:id/parellas ] },
{ path: '**', redirectTo: '' },
```
(Se quita el `redirectTo: 'competiciones'` hijo del marco: lo sustituye `redirigirInicio`.)

- **`redirigirInicio`**: hay sesión de organizador → `/competiciones`; si no, hay sesión de participante → `/participante`; si no, `/entrar` (RF29). No borra ninguna sesión.
- **`MarcoParticipanteComponent`** + **`CabeceraParticipanteComponent`**: cabecera `position: sticky; top: 0` con "{nombre} · {equipoNombre}" de `SesionParticipanteService.sesion()`; sin sesión no se pinta (RF42). Como lee la signal, cambia sola al guardar, actualizar o borrar la sesión.
- **`EntradaComponent`** (contenedor, `/entrar` y `/c/:codigo`). Signal `paso`: `codigo | equipo | unirse | xaEstou | pinNovo`.
  1. Al abrir, si hay sesión guardada: `GET /api/participante/yo` → `actualizarDatos` (nombres al día, RF42). Si da 401, la sesión ya está borrada por el interceptor: se muestra el aviso correspondiente (`sesion.non_valida` o `sesion.rematada`) encima del formulario y se sigue sin sesión.
  2. Paso `codigo`: un campo de texto (`autocapitalize="characters"`, `autocomplete="off"`) y el enlace "Acceso da organización" a `/acceso` (RF29). Con `:codigo` en la ruta, se rellena y se consulta solo (RF9; no se envía ninguna entrada).
  3. `POST /api/entrada/consulta` → paso `equipo`. Error: se muestra traducido (con hora si la hay); si hay sesión, botón "Volver á miña benvida" y la sesión **no se toca** (RF28).
  4. Paso `equipo`: competición, organización, equipo, categoría; "Lucía xa entrou · queda 1 praza" (RF14). Si hay sesión, antes de los botones, `entrada.estas_como` ("Neste móbil estás como {nome}") o `entrada.estas_como_outro` ("… como {nome} ({equipo})") si `sesion.equipoId !== info.equipoId`. Botones (función pura `opcionesEquipo(info, sesion)`, probada aparte):
     - sin sesión: "Unirme ao equipo" si `plazasLibres > 0`; "Xa estou no equipo" si hay integrantes;
     - con sesión del mismo equipo: "Continuar como {nome}" (siempre, navega a `/participante` sin POST); "Entrar como outra persoa do equipo" si hay otro integrante; "Unirme ao equipo" si `plazasLibres > 0`;
     - con sesión de otro equipo: "Continuar como {nome}" + las opciones sin sesión.
  5. `UnirseComponent` (hijo): nombre, `<select>` de talla con opción vacía y las 6 tallas (RF17), `PinDobreComponent`, y antes del botón "Entrar" el aviso `entrada.lembra_pin` y el texto de protección de datos `entrada.privacidade` con el nombre de la organización (RF18).
  6. `XaEstouComponent` (hijo): lista de integrantes para elegir (sin el propio participante si viene de "Entrar como outra persoa"), un campo de PIN (`type="password" inputmode="numeric" maxlength="4" autocomplete="off"`) y "Entrar". Sin texto de protección de datos (RF18). Con PARTICIPANTE_NO_ENCONTRADO, el mensaje invita a volver a cargar el equipo y un botón repite la consulta (RF36).
  7. Antes de enviar `unirse` o `xa-estou`, si hay sesión guardada: `DialogoConfirmacionComponent` con `entrada.confirmar_cambio` ("Neste móbil pecharase a sesión de {nome}…"); cancelar no envía nada (RF28).
  8. Respuesta:
     - `debeElegirPin` → paso `pinNovo`, guardando el PIN escrito y el participante **solo en una signal del componente** (nunca en `localStorage`);
     - con sesión → `sesion.guardar(respuesta)` (sustituye la anterior) y navega a `/participante`;
     - error → se muestra y la sesión anterior **se conserva** (RF28). NOMBRE_PARTICIPANTE_DUPLICADO lleva en su texto la indicación de usar "Xa estou no equipo" (RF16); PIN_BLOQUEADO_DEFINITIVO, la de hablar con la organización (RF37).
  9. `PinNovoComponent` (hijo): aviso `entrada.lembra_pin` + `PinDobreComponent`; envía `POST /api/entrada/pin-novo` con código, participante, PIN temporal y PIN nuevo; sin segunda confirmación (ya se confirmó en el paso 7). Si cierra la aplicación, vuelve a empezar con el temporal (RF38).
- **`PinDobreComponent`** (presentación): dos campos `type="password" inputmode="numeric" pattern="[0-9]*" maxlength="4" autocomplete="off"`; al enviar, si no coinciden muestra `pin.non_coinciden` y **no emite** (RF10); si coinciden, emite el PIN. La validez (4 cifras, trivial) la decide el servidor.
- **`BienvenidaComponent`** (`/participante`):
  - `GET /api/participante/yo` → `actualizarDatos`; 401 SESION_NO_VALIDA → `/participante/sesion-non-valida`; 401 SESION_FINALIZADA → `/participante/competicion-rematada` (RF29);
  - muestra competición, equipo, categoría e integrantes, y un formulario con nombre y talla;
  - si `edicionPermitida` es falso, solo lectura con el aviso `benvida.so_lectura` (RF30); si no, "Gardar" → `PUT /api/participante/yo` → `actualizarDatos` (la cabecera cambia al momento, RF42).
- **`SesionNonValidaComponent`**: `sesion.non_valida` ("A túa sesión xa non é válida neste móbil, quizais porque entraches noutro. Podes volver entrar co código do equipo, o teu nome e o teu PIN; se non o lembras, pide á organización que o restableza.") y un botón a `/entrar` (RF29).
- **`CompeticionRematadaComponent`**: `sesion.rematada` ("A competición rematou e xa non se pode entrar."), sin botón al código (RF29).
- **Móvil (RF26)**: botones, campos y `<select>` con `min-height: 44px`, una columna, ancho máximo ~480 px, colores del boceto `Main`; teclado numérico para el PIN (`inputmode="numeric"`).

### 3.5 Textos (`gl.ts`)

Claves nuevas por pantalla: `parellas.*` (incluido `parellas.whatsapp` con `{equipo}`, `{competicion}`, `{codigo}`, `{ligazon}` y una indicación breve de cómo entrar), `pin_temporal.*`, `confirmar.cambiar_codigo`, `confirmar.restablecer_pin`, `confirmar.eliminar_equipo`, `confirmar.eliminar_persoa`, `entrada.*` (incluidos `estas_como`, `estas_como_outro`, `confirmar_cambio`, `lembra_pin`, `privacidade`), `pin.*`, `benvida.*`, `sesion.*`, `cabeceira.*`, y `erro.<CODIGO>` para los 26 códigos de 2.9 (PIN_BLOQUEADO y DEMASIADOS_INTENTOS_CODIGO con `{hora}`). Gallego normativo ("praza", "parella", "inscrición", "código", "rematou") y **formas neutras** al dirigirse al participante ("Xa estás dentro", no "Benvido/a"). Ningún texto literal en las plantillas.

## 4. Estrategia de tests

**Back** (TDD como en la 001: primero `docker compose up -d`, después `cd back && ./mvnw test`; nada de Testcontainers).
- **Unitarios** (sin Spring):
  - `CodigoEquipoTest`: "k7m 4xq", "K7M-4XQ" y "K7M4XQ" → `K7M4XQ`; "K7M-4X0", "K7M4X", "K7M4XQZ", "I7M4XQ", null → vacío. `GeneradorCodigoEquipoTest`: 10.000 códigos con 6 símbolos del alfabeto (nunca O, 0, I, 1, L).
  - `ReglasPinTest`: 0000, 7777, 1234, 3456, 6789, 6543, 3210, 1212, 6969, 9090 triviales; 8901, 2109, 1122, 2580, 1990 no; "123", "12345", "12a4", "" y null → PIN_INVALIDO. `GeneradorPinTest`: 1.000 PIN de 4 cifras, ninguno trivial.
  - `ParticipantePinTest` (entidad, con `Instant` fijos): fallos 1-4 → LIBRE; 5.º → BLOQUEADO con contador a 0 y `bloqueos = 1`; durante 15 min `estadoPin` = BLOQUEADO; a los 15 min, LIBRE; tercer bloqueo → DEFINITIVO aunque pasen días; acierto pone todo a 0; `restablecerPin` quita el definitivo y vacía la sesión.
  - `TokenSesionTest`: 43 caracteres Base64URL; 1.000 sin repetidos; resumen determinista de 64 hex; `formatoValido` rechaza null, 42 y 44 caracteres y un carácter fuera del alfabeto.
  - `LimiteIntentosCodigoTest` (con `RelojPrueba`): 29 fallos no bloquean; el 30.º sí, con `reintentarDesde = ahora + 15 min`; durante el bloqueo `comprobar` lanza siempre la misma hora y `registrarFallo` no la alarga; pasados 15 min, de cero; una ventana vencida (11 min después del primer fallo) vuelve a empezar; orígenes distintos no se afectan.
  - `OrigenPeticionTest`: IPv4 tal cual; dos IPv6 del mismo /64 dan la misma clave.
  - `TallaCamisetaTest`: "M" sí; "m", "XXXL" y " M" no. `EstadoCompeticionTest` (001): `inscripcionAbierta()` y `edicionParticipante()` en los 4 estados.
  - `ReintentoCodigoEquipoTest` (Mockito): reintenta ante `uk_equipo_codigo` y devuelve el segundo resultado; no reintenta ante otra restricción; tras 3 fallos relanza.
- **Integración** (`@SpringBootTest` + MockMvc + `klasifika_test`, con `LimpiezaFlywayTest` y `DatosPrueba`):
  - `DatosPrueba` (001) crece con `crearCategoria(Competicion, nombre)`, `ponerEstado(Competicion, EstadoCompeticion)` y `crearParticipanteDirecto(Equipo, nombre, pin)` (por repositorio, para preparar casos; nunca en migraciones).
  - `ClienteApi` (001) crece con los atajos del organizador (`crearEquipo`, `cambiarCodigo`, `restablecerPin`, …). Nuevo `ClienteParticipante`: `consultar`, `unirse`, `xaEstou`, `pinNovo`, `yo(token)`, `corregirYo(token, json)`; cada instancia usa **un origen aleatorio** (`request.setRemoteAddr("10.x.y.z")`) para que el límite de RF39 de un test no afecte a otro (el bean es único en el contexto de Spring).
  - `RelojPrueba` (test): `Clock` con `avanzar(Duration)`, registrado como `@Primary` en una `@TestConfiguration` que importan solo las clases que necesitan mover el tiempo.
  - Una clase por área (contenido en cada tarea): `MigracionInscripcionIT`, `EquiposIT`, `CodigoEquipoIT`, `EfectoInscripcionIT`, `UnirseIT`, `LimiteCodigosIT`, `SesionParticipanteIT`, `EdicionParticipanteIT`, `XaEstouIT`, `RestablecerPinIT`, `ParticipantesOrganizadorIT`, `OrdenErroresInscripcionIT`, `InscripcionConcurrenciaIT`, `RegistroSinSecretosIT`.
  - **Concurrencia** (`InscripcionConcurrenciaIT`, RF15 y RF33): se extrae de `ConcurrenciaIT` la mecánica `coordinar(bloqueoDeA, cambioDeA, operacionB)` a una clase de test `CoordinadorBloqueo` (latches + `pg_stat_activity`, sin `sleep`), que usan las dos clases. Además, pruebas "a lo bruto" con un `CountDownLatch` de salida: dos entradas en la última plaza (exactamente 2 participantes) y 20 PIN erróneos a la vez para Marta (exactamente 4 PIN_INCORRECTO y 16 PIN_BLOQUEADO; en la BD `bloqueos = 1`, `intentos = 0`).
  - **Registros** (`RegistroSinSecretosIT`, RF27): `@ExtendWith(OutputCaptureExtension.class)` y `logging.level.org.springframework.web=DEBUG` solo en esa clase; se crea un equipo, se une Lucía, se restablece el PIN, se elige uno nuevo y se entra con "Xa estou no equipo"; ni el token de sesión, ni `"pin`, ni el PIN temporal en JSON aparecen en la salida; en `participante` solo hay resúmenes (64 hex de sesión, `$2a$` de BCrypt).
- **Front** (Vitest, `cd front && npm test`, con `HttpTestingController` y `provideRouter([])`):
  - `codigo-equipo.spec`: normalizar, formatear, enlace y URL de WhatsApp codificada.
  - `traduccion.service.spec` (001, ampliado): marcadores `{nombre}`.
  - `sesion-participante.service.spec`: guardar sustituye; `actualizarDatos`; borrar; lee lo guardado al crear el servicio.
  - `auth.interceptor.spec` (001, ampliado): no pone el token del organizador en `/api/participante/**` ni en `/api/entrada/**`; un 401 PIN_INCORRECTO no llama a `logout`.
  - `participante.interceptor.spec`: token del participante solo en `/api/participante/**`; un 401 SESION_NO_VALIDA o SESION_FINALIZADA borra la sesión.
  - `inicio.spec`: organizador → `/competiciones`; solo participante → `/participante`; los dos → `/competiciones` y la sesión de participante sigue guardada; ninguno → `/entrar`.
  - `parejas.util.spec`: "Lucía · (pendente)", "M · —", individual con una plaza, filtro por "Lucía" y por "k7m-4xq", texto de WhatsApp con código y enlace.
  - `parejas.component.spec`: cabecera con estado y total; "Cambiar código" y "Restablecer PIN" abren la confirmación sin petición; cancelar → `expectNone`; confirmar → POST y (en restablecer) diálogo con el PIN; FINALIZADA con el código visible y sin acciones; BORRADOR navega a la configuración.
  - `pin-dobre.component.spec` (RF10): PIN distintos → mensaje y ninguna emisión; iguales → emite.
  - `entrada.component.spec` (RF28): `opcionesEquipo` en los casos de la spec (sin sesión; mismo equipo con/sin otro integrante y con/sin plaza; otro equipo); "Continuar como" navega sin POST; "Unirme" con sesión abre la confirmación y cancelar → `expectNone`; entrada fallida conserva la sesión anterior; código erróneo con sesión ofrece volver y no la borra; `debeElegirPin` lleva al paso `pinNovo` sin guardar sesión; `/c/K7M4XQ` consulta solo sin enviar entrada (RF9).
  - `cabecera-participante.component.spec` (RF42): con sesión "Lucía · Rocainómanas"; cambia al guardar otra sesión o al `actualizarDatos`; desaparece al borrar.
  - `bienvenida.component.spec`: 401 SESION_NO_VALIDA → `sesion-non-valida`; 401 SESION_FINALIZADA → `competicion-rematada`; `edicionPermitida: false` → campos desactivados; guardar actualiza la cabecera.
- **Prueba manual** al final de T4 y T5 (ver su "Hecho cuando"), en el navegador del portátil y en un móvil de la misma red (`ng serve --host 0.0.0.0`).

## 5. Cobertura de los RF

| RF | Dónde | Tarea |
| --- | --- | --- |
| RF1-RF4 | `InscripcionService.crearEquipo`, V3 (T1); `AltaEquipoComponent` (T4) | T1, T4 |
| RF5 | `listar` (T1); tabla, cabecera y filtro (T4) | T1, T4 |
| RF6 | `comprobarInscripcion`, orden de comprobaciones | T1, T3 |
| RF7 | `CodigoEquipo`, `GeneradorCodigoEquipo`, `ReintentoCodigoEquipo`, V3 | T1, T3 (carrera real) |
| RF8 | Copiar y WhatsApp en `ParejasComponent`, `textoCompartir` | T4 |
| RF9 | ruta `/c/:codigo` en `EntradaComponent` | T5 |
| RF10, RF11 | `ReglasPin` (T2); `PinDobreComponent` (T5) | T2, T5 |
| RF12 | BCrypt en `unirse` (T2), `restablecerPin` y `elegirPinNovo` (T3); `RegistroSinSecretosIT` | T2, T3 |
| RF13 | `CodigoEquipo.normalizar`, `localizar` | T2 |
| RF14-RF17 | `consultar`, `unirse`, `DatosParticipante`, CHECK de talla (T1 BD, T2); `UnirseComponent` (T5) | T1, T2, T5 |
| RF18 | `UnirseComponent`, `PinNovoComponent` | T5 |
| RF19 | ENTRADA_CERRADA en `cargarBloqueado` y `consultar` | T2 |
| RF20 | `TokenSesion`, `SesionParticipanteProvider`, `abrirSesion` (T2); cierre al restablecer, eliminar y nueva entrada (T3); reconocimiento en el cliente (T5) | T2, T3, T5 |
| RF21 | `ParticipanteController` sin ids, `ParticipanteSesion` | T2 |
| RF22 | editar/eliminar equipo (T1); eliminar participante (T3); pantalla (T4) | T1, T3, T4 |
| RF23 | confirmaciones en `ParejasComponent` | T4 |
| RF24, RF25 | `CategoriaService.eliminar`, `CompeticionService.actualizar` | T1 |
| RF26 | `ParejasComponent` (T4); área del participante (T5); `gl.ts` | T4, T5 |
| RF27 | D4, D12; `RegistroSinSecretosIT` (T3); PIN solo en signals del componente (T5) | T2, T3, T5 |
| RF28 | `EntradaComponent`, `opcionesEquipo`, `SesionParticipanteService` | T5 |
| RF29 | `redirigirInicio`, `participanteGuard`, pantallas de sesión, interceptores (T5); códigos en el servidor (T2) | T2, T5 |
| RF30 | `ParticipanteService.corregirDatos` (T2); `BienvenidaComponent` (T5) | T2, T5 |
| RF31 | `editarParticipante` (T3); pantalla (T4) | T3, T4 |
| RF32 | `SecurityConfig`, gestor JWT/sesión, `Respuesta*` | T1 (MONITOR y sin token), T2 (participante) |
| RF33 | bloqueo D5/D6 (T1-T3); `InscripcionConcurrenciaIT` (T3) | T1-T3 |
| RF34 | orden de comprobaciones en cada servicio; `OrdenErroresInscripcionIT` | T1-T3 |
| RF35 | `ParejasComponent` y enlace desde la configuración | T4 |
| RF36-RF38 | `xaEstou`, `elegirPinNovo`, `Participante` (T3); `XaEstouComponent`, `PinNovoComponent` (T5) | T3, T5 |
| RF39 | `LimiteIntentosCodigo`, `OrigenPeticion`, `forward-headers-strategy` | T2 |
| RF40 | `restablecerPin` (T3); "Restablecer PIN" y `PinTemporalDialogoComponent` (T4) | T3, T4 |
| RF41 | `cambiarCodigo` (T1); "Cambiar código" (T4) | T1, T4 |
| RF42 | `MarcoParticipanteComponent`, `CabeceraParticipanteComponent` | T5 |

## 6. Memoria y modelo

Esta spec no toca la memoria ni el modelo. Lo que hay que revisar al cerrar la 002 está en "Impacto en la memoria" de `spec.md` y se resume como nota final en `tasks.md`.
