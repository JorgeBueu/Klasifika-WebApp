# Plan - 001-base-y-configuracion

Spec: `specs/001-base-y-configuracion/spec.md` (aprobada). Este plan dice CÓMO se implementa; no cambia ningún requisito.

## 0. Decisiones de Jorge sobre el plan

- **PQ1 = a) Base de datos de los tests del back:** PostgreSQL del `docker-compose`, base `klasifika_test`. **Antes de `./mvnw test` hay que ejecutar `docker compose up -d`** (desde la raíz). Justificación: es la misma base de datos que en producción, sin dependencias nuevas. Alternativas descartadas:
  - PostgreSQL embebido (zonky): una dependencia más y un arranque más lento;
  - H2: no admite índices sobre `lower(trim(nombre))` y su bloqueo de filas no se comporta igual que el de PostgreSQL, así que no probaría RF23 ni RF34.
- **PQ2 = a) i18n con un servicio propio:** `gl.ts`, `TraduccionService` y el pipe `t`, sin dependencias. Alternativas descartadas:
  - `@ngx-translate/core`: una dependencia para un solo idioma;
  - `@angular/localize`: traduce al compilar y no sirve para los códigos de error que llegan en tiempo de ejecución.
- **PQ3 = b) Confirmación antes de "Empezar" y "Finalizar":** es el RF39 de la spec, solo en el cliente.
- **PQ4: tareas pequeñas.** Son 7 tareas en total: T1 es el esqueleto, T2 a T5 el back y T6 y T7 el front. Cada una lleva sus tests.

## 1. Estructura del repositorio

```
/ (raíz)
├── docker-compose.yml              PostgreSQL 16 para desarrollo y tests
├── .env.example                    variables de docker-compose (sin valores reales)
├── docker/postgres/init/01-crear-bd-test.sql   crea la base de datos klasifika_test (PQ1-a)
├── back/                           Spring Boot (Maven, con ./mvnw)
└── front/                          Angular 22 (standalone)
```

`.gitignore` ya excluye `.env` y `.env.*` (salvo `.env.example`): no hay que tocarlo.

**docker-compose.yml:** un único servicio, `postgres`:
- imagen `postgres:16-alpine`, puerto `5433:5432` (5433 en el host porque el 5432 lo ocupa un PostgreSQL local de Windows);
- volumen con nombre `klasifika-datos`;
- `POSTGRES_DB=klasifika`; `POSTGRES_USER` y `POSTGRES_PASSWORD` se leen del `.env` de la raíz;
- monta `./docker/postgres/init` en `/docker-entrypoint-initdb.d`;
- justificación: solo la base de datos va en contenedor durante el desarrollo; el back y el front se ejecutan en VS Code para depurar con comodidad. Contenerizar back y front es tarea del despliegue (fuera de alcance).

## 2. Back

### 2.1 Proyecto

- Spring Boot 3.5.x, Java 21, Maven con wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`).
- `groupId` `com.klasifika`, `artifactId` `klasifika-back`, paquete raíz `com.klasifika`, clase `KlasifikaApplication`.
- Dependencias:
  - `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`;
  - `spring-boot-starter-oauth2-resource-server`: valida JWT sin escribir un filtro propio (ver decisión D2);
  - `flyway-core` y `flyway-database-postgresql`;
  - `postgresql` (runtime);
  - `springdoc-openapi-starter-webmvc-ui`: Swagger, que ya está en el stack; sirve para probar la API a mano;
  - test: `spring-boot-starter-test` (JUnit 5, Mockito, MockMvc) y `spring-security-test`.
- No se usa Lombok, para que Jorge vea el código Java tal cual y no haya que explicar la magia de las anotaciones. Los DTO son `record`.

### 2.2 Configuración

`back/src/main/resources/application.yml`:
```yaml
spring:
  config.import: optional:file:.env[.properties]     # back/.env, ignorado por git
  datasource:
    url: ${KLASIFIKA_DB_URL:jdbc:postgresql://localhost:5433/klasifika}
    username: ${KLASIFIKA_DB_USUARIO}
    password: ${KLASIFIKA_DB_PASSWORD}
  jpa:
    hibernate.ddl-auto: validate      # el esquema lo crea Flyway; Hibernate solo comprueba que encaja
    open-in-view: false
  jackson:
    deserialization:
      accept-float-as-int: false      # 2.5 puntos debe dar error, no truncarse a 2
klasifika:
  admin:
    usuario: ${KLASIFIKA_ADMIN_USUARIO:}
    password: ${KLASIFIKA_ADMIN_PASSWORD:}
  jwt:
    secreto: ${KLASIFIKA_JWT_SECRET}  # mínimo 32 bytes (HS256)
    duracion: PT12H
```
- `back/.env.example` documenta `KLASIFIKA_DB_USUARIO`, `KLASIFIKA_DB_PASSWORD`, `KLASIFIKA_ADMIN_USUARIO`, `KLASIFIKA_ADMIN_PASSWORD` y `KLASIFIKA_JWT_SECRET`, sin valores reales.
- Justificación de `config.import` con `.env`: los secretos quedan fuera del repositorio (RF4) sin tener que configurar variables en Windows ni en `launch.json`. En producción se usarán variables de entorno de verdad.
- `back/src/test/resources/application-test.yml`:
  - `url: jdbc:postgresql://localhost:5433/klasifika_test`;
  - valores **de prueba** para `klasifika.admin.*` y `klasifika.jwt.secreto` (no son secretos reales; RF4 se refiere a la contraseña real).

### 2.3 Paquetes (arquitectura en capas, memoria 6.2)

```
com.klasifika
├── KlasifikaApplication
├── config        SecurityConfig, JwtConfig, InicializadorOrganizador
├── controller    AuthController, CompeticionController, CategoriaController
├── service       AuthService, TokenService, CompeticionService, CategoriaService, AccesoCompeticion
├── repository    OrganizacionRepository, UsuarioRepository, CompeticionRepository,
│                 CategoriaRepository, PruebaRepository, PuntuacionRepository
├── entity        Organizacion, Usuario, Competicion, Categoria, Prueba, Puntuacion
│                 + enums Rol, EstadoCompeticion, TipoPrueba, NivelPuntuacion
├── dto           records de entrada y salida (2.6)
└── error         CodigoError, NegocioException, ErrorRespuesta, ManejadorErrores,
                  RespuestaNoAutenticado, RespuestaNoAutorizado
```
Justificación: es la estructura de capas que describe la memoria; se organiza por capa y no por funcionalidad porque hay pocas clases y es la forma más fácil de explicar en el tribunal.

### 2.4 Migraciones Flyway (`back/src/main/resources/db/migration`)

**`V1__esquema_inicial.sql`** (RF1). Todos los `id` son `BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`.

| Tabla | Columnas y restricciones |
| --- | --- |
| organizacion | nombre VARCHAR(100) NOT NULL; fecha_creacion TIMESTAMPTZ NOT NULL DEFAULT now() |
| usuario | organizacion_id BIGINT NOT NULL FK; nombre_usuario VARCHAR(50) NOT NULL, con `CONSTRAINT uk_usuario_nombre_usuario UNIQUE`; hash_contrasena VARCHAR(100) NOT NULL; nombre_completo VARCHAR(100) NOT NULL; rol VARCHAR(20) NOT NULL, con `CONSTRAINT ck_usuario_rol CHECK (rol IN ('ORGANIZADOR','MONITOR'))`; activo BOOLEAN NOT NULL DEFAULT true |
| competicion | organizacion_id BIGINT NOT NULL FK; nombre VARCHAR(100) NOT NULL; fecha_evento DATE NOT NULL; estado VARCHAR(20) NOT NULL DEFAULT 'BORRADOR', con CHECK de los 4 estados; personas_por_equipo SMALLINT NOT NULL DEFAULT 2, con CHECK IN (1,2); clasificacion_oculta BOOLEAN NOT NULL DEFAULT false; fecha_inicio TIMESTAMPTZ NULL; fecha_fin TIMESTAMPTZ NULL. **Sin** tiempo_llamada_segundos |
| categoria | competicion_id BIGINT NOT NULL FK; nombre VARCHAR(50) NOT NULL |
| prueba | competicion_id BIGINT NOT NULL FK; tipo VARCHAR(10) NOT NULL, con CHECK IN ('BLOQUE','VIA'); numero INTEGER NOT NULL, con CHECK (numero BETWEEN 1 AND 50); monitor_id BIGINT NULL FK a usuario; `CONSTRAINT uk_prueba_competicion_tipo_numero UNIQUE (competicion_id, tipo, numero)` |
| puntuacion | competicion_id BIGINT NOT NULL FK; tipo_prueba VARCHAR(10) NOT NULL, con CHECK IN ('BLOQUE','VIA'); etiqueta VARCHAR(30) NOT NULL; puntos INTEGER NOT NULL, con `CONSTRAINT ck_puntuacion_puntos CHECK (puntos >= 0)`; orden SMALLINT NOT NULL; `CONSTRAINT uk_puntuacion_competicion_etiqueta UNIQUE (competicion_id, etiqueta)` |

Índices únicos sobre expresiones:
- `CREATE UNIQUE INDEX uk_competicion_organizacion_nombre ON competicion (organizacion_id, lower(trim(nombre)));`
- `CREATE UNIQUE INDEX uk_categoria_competicion_nombre ON categoria (competicion_id, lower(trim(nombre)));`

**`V2__organizacion_bonobo.sql`** (RF3): `INSERT INTO organizacion (nombre) VALUES ('Bonobo');`. No crea usuarios.

Decisión D1: los nombres de tipos y estados se guardan como VARCHAR con CHECK, y en Java como `@Enumerated(EnumType.STRING)`. Alternativa descartada: los tipos ENUM de PostgreSQL, que complican el mapeo con JPA y las migraciones futuras.

### 2.5 Entidades y enums (`entity`)

- `Organizacion`: id, nombre, fechaCreacion (`Instant`).
- `Usuario`: id, `@ManyToOne(fetch = LAZY) organizacion`, nombreUsuario, hashContrasena, nombreCompleto, `Rol rol`, `boolean activo`.
- `Competicion`: id, organizacion (LAZY), nombre, `LocalDate fechaEvento`, `EstadoCompeticion estado`, `short personasPorEquipo`, `boolean clasificacionOculta`, `Instant fechaInicio`, `Instant fechaFin`. Sin colecciones `@OneToMany`: las categorías, pruebas y puntuaciones se consultan con sus repositorios, que es más explícito y evita cargas perezosas sorpresa.
- `Categoria`: id, competicion (LAZY), nombre.
- `Prueba`: id, competicion (LAZY), `TipoPrueba tipo`, `int numero`, `Usuario monitor` (LAZY, nullable; no se usa en esta spec).
- `Puntuacion`: id, competicion (LAZY), `TipoPrueba tipoPrueba`, `String etiqueta`, `int puntos`, `short orden`.
- `enum Rol { ORGANIZADOR, MONITOR }`.
- `enum EstadoCompeticion { BORRADOR, INSCRIPCION_ABIERTA, EN_CURSO, FINALIZADA }` con:
  - `EstadoCompeticion siguiente()`, que devuelve `null` en FINALIZADA (RF18);
  - `boolean configuracionEditable()`, que es verdadero en BORRADOR e INSCRIPCION_ABIERTA (RF34).
- `enum TipoPrueba { BLOQUE, VIA }`.
- `enum NivelPuntuacion`, fuente única de los 7 niveles fijos (RF30): `BLOQUE_INTENTO_1(BLOQUE,1)`, `BLOQUE_INTENTO_2(BLOQUE,2)`, `BLOQUE_INTENTO_3_O_MAS(BLOQUE,3)`, `VIA_ZONA_1(VIA,1)`, `VIA_ZONA_2(VIA,2)`, `VIA_ZONA_3(VIA,3)`, `VIA_SIN_ZONA(VIA,4)`, con `getTipo()` y `getOrden()`. La etiqueta guardada es `name()`.

### 2.6 DTO (`dto`, todos `record`)

| DTO | Campos |
| --- | --- |
| `LoginRequest` | String nombreUsuario, String contrasena |
| `LoginResponse` | String token, Instant expiraEn, String nombreCompleto, String rol |
| `CompeticionResumenDto` | Long id, String nombre, LocalDate fechaEvento, String estado |
| `CrearCompeticionRequest` | String nombre, LocalDate fechaEvento |
| `ActualizarCompeticionRequest` | String nombre, LocalDate fechaEvento, Integer personasPorEquipo |
| `CambiarEstadoRequest` | String estado (estado destino) |
| `CategoriaRequest` | String nombre |
| `CategoriaDto` | Long id, String nombre |
| `PruebasRequest` | Integer numBloques, Integer numVias |
| `PuntuacionesRequest` | Map<String, Integer> puntos (clave = etiqueta; por ejemplo `{"BLOQUE_INTENTO_1": 10}`) |
| `PuntuacionDto` | String tipoPrueba, String etiqueta, int puntos, int orden |
| `CompeticionDetalleDto` | Long id, String nombre, LocalDate fechaEvento, String estado, int personasPorEquipo, boolean clasificacionOculta, Instant fechaInicio, Instant fechaFin, int numBloques, int numVias, List<CategoriaDto> categorias (ordenadas por id), List<PuntuacionDto> puntuaciones (ordenadas por tipo y orden) |
| `ErrorRespuesta` | List<String> codigos |

Decisión D3: todas las respuestas de error tienen la forma `{"codigos": [...]}`, siempre como lista, porque RF20 puede devolver varios códigos a la vez y así el cliente trata todos los errores igual.

### 2.7 Endpoints REST (prefijo `/api`)

Todos, salvo el login y Swagger, exigen token. Los de `/api/competiciones/**` exigen además el rol ORGANIZADOR (RF11).

| Método y ruta | Entrada | Salida OK | Errores | RF |
| --- | --- | --- | --- | --- |
| POST `/api/auth/login` | LoginRequest | 200 LoginResponse | 401 CREDENCIALES_INVALIDAS | RF6-RF9 |
| GET `/api/competiciones` | - | 200 List<CompeticionResumenDto>, de la organización del token, ordenadas por fechaEvento descendente | 401, 403 | RF14 |
| POST `/api/competiciones` | CrearCompeticionRequest | 201 CompeticionDetalleDto | 400 NOMBRE_COMPETICION_VACIO, NOMBRE_COMPETICION_DEMASIADO_LARGO, FECHA_EVENTO_INVALIDA; 409 COMPETICION_DUPLICADA | RF13, RF31 |
| GET `/api/competiciones/{id}` | - | 200 CompeticionDetalleDto | 404 COMPETICION_NO_ENCONTRADA | RF15, RF17 |
| PUT `/api/competiciones/{id}` | ActualizarCompeticionRequest | 200 CompeticionDetalleDto | 404; 409 CONFIGURACION_BLOQUEADA; 400 los de nombre y fecha y MODALIDAD_INVALIDA; 409 COMPETICION_DUPLICADA | RF16, RF34 |
| POST `/api/competiciones/{id}/estado` | CambiarEstadoRequest | 200 CompeticionDetalleDto | 404; 409 TRANSICION_NO_PERMITIDA; 409 SIN_CATEGORIAS, SIN_PRUEBAS, PUNTOS_A_CERO_BLOQUE, PUNTOS_A_CERO_VIA (todos los que fallen) | RF18-RF21 |
| POST `/api/competiciones/{id}/categorias` | CategoriaRequest | 201 CategoriaDto | 404; 409 CONFIGURACION_BLOQUEADA; 400 NOMBRE_CATEGORIA_VACIO, NOMBRE_CATEGORIA_DEMASIADO_LARGO; 409 CATEGORIA_DUPLICADA | RF22-RF24 |
| PUT `/api/competiciones/{id}/categorias/{categoriaId}` | CategoriaRequest | 200 CategoriaDto | los anteriores + 404 CATEGORIA_NO_ENCONTRADA | RF22-RF24 |
| DELETE `/api/competiciones/{id}/categorias/{categoriaId}` | - | 204 | 404; 404 CATEGORIA_NO_ENCONTRADA; 409 CONFIGURACION_BLOQUEADA | RF22 |
| PUT `/api/competiciones/{id}/pruebas` | PruebasRequest | 200 CompeticionDetalleDto | 404; 409 CONFIGURACION_BLOQUEADA; 400 NUMERO_PRUEBAS_INVALIDO, NUMERO_PRUEBAS_EXCEDE_MAXIMO | RF25-RF29 |
| PUT `/api/competiciones/{id}/puntuaciones` | PuntuacionesRequest | 200 CompeticionDetalleDto | 404; 409 CONFIGURACION_BLOQUEADA; 400 PUNTOS_INVALIDOS, NIVEL_PUNTUACION_DESCONOCIDO | RF32, RF33 |

Comunes a todos los protegidos: 401 NO_AUTENTICADO y 403 NO_AUTORIZADO.

No existe ningún endpoint para añadir, borrar o renombrar niveles de puntuación (RF32). Si se envía una etiqueta que no es una de las 7, la respuesta es NIVEL_PUNTUACION_DESCONOCIDO. Se aceptan subconjuntos de etiquetas, aunque el front siempre envía las 7.

**Códigos añadidos por el plan.** La spec permite ajustar códigos siempre que cada caso tenga el suyo:
- CATEGORIA_NO_ENCONTRADA (404): categoría inexistente o de otra competición;
- NIVEL_PUNTUACION_DESCONOCIDO (400);
- PETICION_INVALIDA (400): cuerpo ilegible que no se puede asociar a ningún campo conocido. El front lo muestra con el mensaje genérico de RF38.

**Orden de las comprobaciones** en cada operación de configuración:
1. cargar la competición con bloqueo (404 si no existe o es de otra organización);
2. comprobar que la configuración es editable (409 CONFIGURACION_BLOQUEADA);
3. validar la entrada (400, devolviendo todos los códigos que fallen);
4. comprobar la unicidad (409).

### 2.8 Lógica de negocio (`service`)

**`AccesoCompeticion`** (`@Component`), pieza común para que el bloqueo sea igual en todas las operaciones (RF34):
- `Competicion cargarParaModificar(Long organizacionId, Long competicionId)`. Usa `CompeticionRepository.findParaModificar`, que lleva `@Lock(LockModeType.PESSIMISTIC_WRITE)` y `@Query("select c from Competicion c where c.id = :id and c.organizacion.id = :orgId")`, es decir, `SELECT ... FOR UPDATE`. Si no la encuentra, lanza 404 COMPETICION_NO_ENCONTRADA.
- `Competicion cargarParaLeer(Long organizacionId, Long competicionId)`: `findByIdAndOrganizacionId`, sin bloqueo.
- `void comprobarEditable(Competicion c)`: si `!c.getEstado().configuracionEditable()`, lanza 409 CONFIGURACION_BLOQUEADA.

Decisión D4 (concurrencia, RF34): bloqueo pesimista de la fila de COMPETICION. Todas las operaciones de configuración y de cambio de estado empiezan con `cargarParaModificar` dentro de un `@Transactional`, de modo que se ejecutan de una en una por competición. Si "Empezar" entra primero, el cambio de puntos espera, ve EN_CURSO y se rechaza. Alternativa descartada: bloqueo optimista con `@Version`, que obligaría a reintentar y a gestionar otro tipo de error en el cliente.

**`AuthService`**: `LoginResponse login(LoginRequest req)`.
- Busca con `UsuarioRepository.findByNombreUsuario`.
- Si no existe, la contraseña no coincide (`PasswordEncoder.matches`) o `!activo`, lanza 401 CREDENCIALES_INVALIDAS, la misma respuesta en los tres casos (RF7, RF8).
- Si todo va bien, devuelve `TokenService.generar(usuario)`.

**`TokenService`**:
- `LoginResponse generar(Usuario u)`, con `JwtEncoder` HS256.
- *Claims*: `sub` = id del usuario, `organizacion_id`, `rol`, `nombre_usuario`, `iat`, y `exp` = ahora + `klasifika.jwt.duracion` (12 h, RF6).
- No hay lista de tokens revocados (RF12).

**`CompeticionService`**:
- `List<CompeticionResumenDto> listar(Long orgId)`.
- `CompeticionDetalleDto crear(Long orgId, CrearCompeticionRequest req)` (`@Transactional`):
  - recorta el nombre (`strip()`) y lo valida: vacío, más de 100 caracteres o `fechaEvento == null` dan códigos acumulados;
  - comprueba con `existsNombreEnOrganizacion` (JPQL `lower(trim(c.nombre)) = lower(:nombre)`) y da 409 COMPETICION_DUPLICADA;
  - guarda con estado BORRADOR, personasPorEquipo 2 y clasificacionOculta false;
  - crea las 7 `Puntuacion` desde `NivelPuntuacion.values()` con puntos 0 (RF31);
  - hace `saveAndFlush`.
- `CompeticionDetalleDto obtener(Long orgId, Long id)`.
- `CompeticionDetalleDto actualizar(Long orgId, Long id, ActualizarCompeticionRequest req)`:
  - `cargarParaModificar` y después `comprobarEditable`;
  - mismas validaciones que en `crear`, más `personasPorEquipo` ∉ {1, 2} (o nulo), que da MODALIDAD_INVALIDA;
  - unicidad excluyendo la propia competición (RF16).
- `CompeticionDetalleDto cambiarEstado(Long orgId, Long id, CambiarEstadoRequest req)`:
  - `cargarParaModificar`, **sin** `comprobarEditable`: de EN_CURSO a FINALIZADA se puede pasar (RF34);
  - si el destino no es un estado válido o no coincide con `actual.siguiente()`, lanza 409 TRANSICION_NO_PERMITIDA (RF18, RF19);
  - si el destino es EN_CURSO, acumula los códigos de RF20:
    - `categoriaRepository.countByCompeticionId == 0` da SIN_CATEGORIAS;
    - bloques + vías == 0 da SIN_PRUEBAS;
    - si hay bloques y todas las puntuaciones BLOQUE son 0, PUNTOS_A_CERO_BLOQUE;
    - lo mismo para las vías: PUNTOS_A_CERO_VIA;
    - si hay alguno, lanza 409 con todos;
  - al pasar a EN_CURSO pone `fechaInicio = Instant.now()`; al pasar a FINALIZADA, `fechaFin = Instant.now()` (RF21).
  - No hay restricción de fecha.
- `CompeticionDetalleDto fijarPruebas(Long orgId, Long id, PruebasRequest req)`:
  - bloqueo y después `comprobarEditable`;
  - cada número tiene que ser no nulo y >= 0 (si no, NUMERO_PRUEBAS_INVALIDO) y <= 50 (si no, NUMERO_PRUEBAS_EXCEDE_MAXIMO) (RF27);
  - para cada tipo, `actual = countByCompeticionIdAndTipo`:
    - si N < actual, `deleteByCompeticionIdAndTipoAndNumeroGreaterThan(id, tipo, N)` (RF28);
    - si N > actual, crea las pruebas de actual + 1 a N con `monitor = null` (RF26, RF29).
  - Los valores no enteros, como 2.5 o "abc", los rechaza Jackson y el manejador de errores los traduce a NUMERO_PRUEBAS_INVALIDO (2.9).
- `CompeticionDetalleDto actualizarPuntuaciones(Long orgId, Long id, PuntuacionesRequest req)`:
  - bloqueo y después `comprobarEditable`;
  - cada clave debe existir en `NivelPuntuacion` (si no, NIVEL_PUNTUACION_DESCONOCIDO);
  - cada valor, no nulo y >= 0 (si no, PUNTOS_INVALIDOS) (RF33);
  - actualiza solo `puntos` de las filas existentes, nunca etiqueta ni orden (RF32).

**`CategoriaService`**:
- `CategoriaDto crear(Long orgId, Long compId, CategoriaRequest req)`;
- `CategoriaDto renombrar(Long orgId, Long compId, Long catId, CategoriaRequest req)`;
- `void eliminar(Long orgId, Long compId, Long catId)`.
- Las tres operaciones empiezan con bloqueo y `comprobarEditable`.
- El nombre se recorta con `strip()` y se guarda tal cual; si queda vacío, NOMBRE_CATEGORIA_VACIO; si pasa de 50 caracteres, NOMBRE_CATEGORIA_DEMASIADO_LARGO (RF24).
- Unicidad: comprobación previa con JPQL `lower(trim(nombre))`, excluyendo la propia categoría al renombrar, que da CATEGORIA_DUPLICADA. El índice único de la base de datos es la garantía final (RF23).
- Una categoría de otra competición da CATEGORIA_NO_ENCONTRADA.

**Repositorios** (`JpaRepository<Entidad, Long>`). Métodos necesarios:
- `OrganizacionRepository.findByNombre(String)`.
- `UsuarioRepository`:
  - `findByNombreUsuario(String)`;
  - `existsByOrganizacionIdAndRol(Long, Rol)`.
- `CompeticionRepository`:
  - `findByOrganizacionIdOrderByFechaEventoDesc(Long)`;
  - `findByIdAndOrganizacionId(Long, Long)`;
  - `findParaModificar(Long id, Long orgId)` (con bloqueo);
  - `existsNombreEnOrganizacion(Long orgId, String nombre, Long excluirId)` (JPQL; `excluirId` puede ser nulo).
- `CategoriaRepository`:
  - `findByCompeticionIdOrderByIdAsc`;
  - `findByIdAndCompeticionId`;
  - `countByCompeticionId`;
  - `existsNombreEnCompeticion(Long compId, String nombre, Long excluirId)`.
- `PruebaRepository`:
  - `countByCompeticionIdAndTipo`;
  - `deleteByCompeticionIdAndTipoAndNumeroGreaterThan` (con `@Modifying`).
- `PuntuacionRepository`:
  - `findByCompeticionIdOrderByTipoPruebaAscOrdenAsc`;
  - `findByCompeticionIdAndTipoPrueba`.

### 2.9 Errores (`error`)

- `NegocioException extends RuntimeException`, con `HttpStatus estado` y `List<String> codigos`. Tiene constructores de conveniencia para un código y para una lista.
- `CodigoError`: constantes `String` con todos los códigos de la spec y los del plan, para no escribirlos a mano en cada sitio.
- `ManejadorErrores` (`@RestControllerAdvice`):
  - `NegocioException`: devuelve su estado y `ErrorRespuesta(codigos)`.
  - `HttpMessageNotReadableException` con causa `InvalidFormatException` o `MismatchedInputException`: mira el nombre del campo en `getPath()`:
    - `fechaEvento` da 400 FECHA_EVENTO_INVALIDA (por ejemplo, "2027-06-31");
    - `numBloques` o `numVias` dan NUMERO_PRUEBAS_INVALIDO;
    - `puntos` (o una clave dentro de ese mapa) da PUNTOS_INVALIDOS;
    - `personasPorEquipo` da MODALIDAD_INVALIDA;
    - cualquier otro, PETICION_INVALIDA.
  - `DataIntegrityViolationException`: busca el nombre de la restricción en el mensaje de la causa:
    - `uk_categoria_competicion_nombre` da 409 CATEGORIA_DUPLICADA;
    - `uk_competicion_organizacion_nombre` da 409 COMPETICION_DUPLICADA;
    - cualquier otra, 409 PETICION_INVALIDA.
    - Esto cubre la carrera que se cuele entre la comprobación previa y el INSERT. Los servicios usan `saveAndFlush` para que la excepción salte dentro del método.
  - `MethodArgumentTypeMismatchException` (por ejemplo, `/api/competiciones/abc`): 404 COMPETICION_NO_ENCONTRADA.
- `RespuestaNoAutenticado` (`AuthenticationEntryPoint`): 401 con `{"codigos":["NO_AUTENTICADO"]}` (RF10).
- `RespuestaNoAutorizado` (`AccessDeniedHandler`): 403 con `{"codigos":["NO_AUTORIZADO"]}` (RF11).

### 2.10 Seguridad (`config`)

**`SecurityConfig`** (`SecurityFilterChain`):
- `csrf` desactivado. El token va en la cabecera `Authorization` y no en una cookie, así que no hay CSRF que proteger.
- Sesiones `STATELESS`.
- `permitAll` para POST `/api/auth/login`, `/v3/api-docs/**` y `/swagger-ui/**`.
- `/api/competiciones/**` exige `hasRole("ORGANIZADOR")`; cualquier otra petición, `authenticated()`.
- `oauth2ResourceServer(jwt)`, con un `JwtAuthenticationConverter` que convierte el *claim* `rol` en la autoridad `ROLE_<rol>`.
- `exceptionHandling` usa `RespuestaNoAutenticado` y `RespuestaNoAutorizado`.
- `PasswordEncoder` = `BCryptPasswordEncoder` (RF9).
- Sin CORS: en desarrollo el front usa el proxy de `ng serve` (3.1), y en producción irán bajo el mismo dominio detrás de Nginx.

**`JwtConfig`**: beans `JwtEncoder` (`NimbusJwtEncoder` con `ImmutableSecret`) y `JwtDecoder` (`NimbusJwtDecoder.withSecretKey(...).macAlgorithm(HS256)`), los dos a partir de `klasifika.jwt.secreto`.

Decisión D2: JWT con el *resource server* de Spring Security. Firma y caducidad las valida Spring, y un token manipulado o caducado da 401 sin código propio (RF10). Alternativa descartada: la librería jjwt con un filtro escrito a mano, que es más código que mantener y que defender, y más fácil de hacer mal.

**Organización del usuario en los controladores:** `@AuthenticationPrincipal Jwt jwt` y `Long orgId = ((Number) jwt.getClaim("organizacion_id")).longValue()`, encapsulado en un método estático `UsuarioToken.organizacionId(Jwt)` en `config`. Toda consulta filtra por `orgId` (RF15).

**`InicializadorOrganizador implements ApplicationRunner`** (RF4, RF5):
- Busca la organización `Bonobo` con `findByNombre`.
- Si `existsByOrganizacionIdAndRol(bonoboId, ORGANIZADOR)`, no hace nada: ni lee ni exige las variables.
- Si no:
  - si `klasifika.admin.usuario` está vacío, lanza `IllegalStateException("Falta la variable de entorno KLASIFIKA_ADMIN_USUARIO")`;
  - igual con `KLASIFIKA_ADMIN_PASSWORD`;
  - si el usuario tiene más de 50 caracteres, `IllegalStateException("KLASIFIKA_ADMIN_USUARIO supera 50 caracteres")`.
  - Una excepción en un `ApplicationRunner` detiene el arranque y Spring la escribe en el registro.
- Si todo es correcto, crea el usuario: activo, `nombreCompleto` "Organización Bonobo", rol ORGANIZADOR, con `hash` = `passwordEncoder.encode(password)`. La contraseña nunca se escribe en el registro.
- Decisión: el usuario se crea al arrancar y no en una migración, porque una migración SQL no puede leer la variable de entorno ni calcular el hash BCrypt.

### 2.11 Controladores (`controller`)

Son finos: leen `orgId` del token, llaman al servicio y devuelven `ResponseEntity` con el código HTTP de la tabla 2.7. No contienen lógica de negocio.
- `AuthController`: `/api/auth`.
- `CompeticionController`: `/api/competiciones`, incluidos `/estado`, `/pruebas` y `/puntuaciones`.
- `CategoriaController`: `/api/competiciones/{id}/categorias`.

## 3. Front

### 3.1 Proyecto

- `ng new front --routing --style=css --ssr=false`, con componentes *standalone*, que son el estándar de Angular 22, sin NgModules.
- Signals para el estado de las pantallas y formularios reactivos.
- Sin librería de componentes: CSS propio con los colores del boceto (#0E5A61 principal, #17212B barra lateral, #F4F6F7 fondo, #A4561A vías). Son pocas pantallas, y Angular Material no se parece al boceto validado.
- `front/proxy.conf.json`, que redirige `/api` a `http://localhost:8080`, y `ng serve` configurado para usarlo en `angular.json`. Justificación: el front llama a rutas relativas `/api/...`, igual que hará en producción detrás de Nginx, y el back no necesita CORS.

### 3.2 Estructura (`front/src/app`)

```
app.config.ts          provideRouter, provideHttpClient(withInterceptors([authInterceptor]))
app.routes.ts          rutas
core/
  auth/auth.service.ts           login(), logout(), token(), estaAutenticado (signal)
  auth/auth.interceptor.ts       HttpInterceptorFn
  auth/auth.guard.ts             CanActivateFn
  api/competiciones.service.ts   llamadas HTTP de la tabla 2.7
  api/modelos.ts                 interfaces TS que reflejan los DTO de 2.6
  api/errores.ts                 extraerCodigos(err: HttpErrorResponse): string[]
  i18n/gl.ts                     catálogo gallego (Record<string, string>)
  i18n/traduccion.service.ts     t(clave), traducirError(codigo)
  i18n/traducir.pipe.ts          pipe `t`
  layout/marco.component.ts      barra lateral como el boceto + botón "Pechar sesión"
features/
  acceso/acceso.component.ts                    pantalla de acceso
  competiciones/lista-competiciones.component.ts   lista + formulario de creación
  competiciones/configuracion/configuracion.component.ts      página contenedora
  competiciones/configuracion/datos.component.ts              nombre, fecha, modalidad
  competiciones/configuracion/estado.component.ts             4 pasos + botón de avance
  competiciones/configuracion/pruebas-puntos.component.ts     nº bloques/vías + 7 niveles
  competiciones/configuracion/categorias.component.ts         chips + añadir/renombrar/eliminar
shared/mensajes-error.component.ts        muestra la lista de códigos traducidos
shared/dialogo-confirmacion.component.ts  diálogo <dialog> en gallego (RF39)
```

Rutas:
- `acceso` lleva a `AccesoComponent`.
- `''`, con `MarcoComponent` y `canActivate: [authGuard]`, tiene como hijas:
  - `competiciones` (`ListaCompeticionesComponent`);
  - `competiciones/:id` (`ConfiguracionComponent`).
- `**` redirige a `competiciones`.

### 3.3 Detalle

- **`AuthService`:**
  - guarda el token en `localStorage` (clave `klasifika.token`). Decisión: así sobrevive a una recarga durante una jornada larga; con `sessionStorage` se perdería al cerrar la pestaña. El riesgo de XSS es bajo porque Angular escapa las plantillas por defecto.
  - `logout()` borra el token y navega a `/acceso`. No llama al servidor (RF12).
- **`authInterceptor`:**
  - añade `Authorization: Bearer <token>` si existe;
  - si recibe un 401 cuyo código es `NO_AUTENTICADO` (no CREDENCIALES_INVALIDAS), llama a `logout()` (RF12);
  - reenvía siempre el error.
- **`authGuard`:** si no hay token, redirige a `/acceso`. No comprueba la caducidad en el cliente: la detecta la siguiente petición (RF12).
- **`errores.ts`:** `extraerCodigos` devuelve `err.error.codigos` si existe; si el estado es 0, `['SEN_CONEXION']`; en otro caso, `['PETICION_INVALIDA']`.
- **i18n** (PQ2-a, RF37):
  - `gl.ts` contiene todos los textos con claves por pantalla (`acceso.titulo`, `config.datos.nome`…), `estado.<ESTADO>`, `nivel.<ETIQUETA>` (por ejemplo, `nivel.VIA_SIN_ZONA` = "Intentada, sen zona"), `modalidade.1` y `modalidade.2`, y `erro.<CODIGO>` para todos los códigos de 2.7 y SEN_CONEXION.
  - `TraduccionService.t(clave)` devuelve el texto o, si falta, la propia clave.
  - `traducirError(codigo)` devuelve `erro.<codigo>`; si no existe, `erro.XENERICO` + ` (<codigo>)` (RF38). Las claves son solo ASCII.
  - Ninguna plantilla tiene texto literal: todo pasa por `| t`.
- **`MensajesErrorComponent`:** `input codigos: string[]`, que pinta una lista de mensajes traducidos (RF38, varios códigos a la vez en RF20).
- **`AccesoComponent`:** formulario con usuario y contraseña. Si falla, muestra los errores y conserva lo escrito (RF38). Si va bien, navega a `/competiciones`.
- **`ListaCompeticionesComponent`:**
  - tabla con nombre, fecha y estado traducido (RF14); cada fila enlaza a `/competiciones/:id`;
  - formulario de creación (nombre y fecha con `<input type="date">`). Si va bien, navega a la configuración de la nueva competición (RF13).
- **`ConfiguracionComponent`:**
  - carga el detalle en una signal `detalle`;
  - `bloqueada = computed(() => estado === 'EN_CURSO' || estado === 'FINALIZADA')`;
  - pasa `detalle` y `bloqueada` a los hijos. Los hijos llaman al servicio y emiten `(actualizado)` con el nuevo `CompeticionDetalleDto`, que sustituye a `detalle`;
  - si está bloqueada, muestra el aviso `config.bloqueada.EN_CURSO` o `config.bloqueada.FINALIZADA` (RF35).
- **`DatosComponent`:** nombre, fecha y modalidad (*select* 2 o 1). Botón "Gardar". Todo se desactiva si está bloqueada (RF16, RF35).
- **`EstadoComponent`:**
  - los 4 pasos del boceto, con el actual resaltado (RF17);
  - botón según el estado: BORRADOR, "Abrir inscrición"; INSCRIPCION_ABIERTA, "Empezar"; EN_CURSO, "Finalizar"; FINALIZADA, ninguno;
  - "Finalizar" sigue activo aunque la configuración esté bloqueada (RF34, RF35);
  - muestra todos los códigos de RF20 si se rechaza;
  - **confirmación (RF39):** "Empezar" y "Finalizar" no llaman al servidor directamente. Abren `DialogoConfirmacionComponent` con el texto `config.confirmar.EN_CURSO` o `config.confirmar.FINALIZADA` (por ejemplo, "Unha vez empezada, a configuración queda bloqueada e non se pode desfacer") y los botones `comun.confirmar` y `comun.cancelar`;
    - solo con "Confirmar" se hace POST `/estado`; con "Cancelar" se cierra el diálogo y no se envía nada;
    - "Abrir inscrición" envía la petición directamente, sin diálogo.
- **`shared/dialogo-confirmacion.component.ts`** (RF39): componente reutilizable basado en el elemento HTML nativo `<dialog>` (`showModal()`), con `input mensaje`, `output confirmado` y `output cancelado`, y todos los textos sacados de `gl.ts`. Decisión: no se usa `window.confirm()` porque sus botones salen en el idioma del navegador, no en gallego, y RF39 pide el diálogo en gallego. Alternativa descartada: Angular Material Dialog, que obligaría a añadir una librería entera para un solo diálogo.
- **`PruebasPuntosComponent`:**
  - dos campos numéricos (bloques y vías, `min=0`, `max=50`) con botón "Gardar", que llama a PUT pruebas;
  - una cuadrícula con los 3 niveles de bloques y los 4 de vías (etiqueta traducida con `nivel.<ETIQUETA>` y un campo de puntos) y botón "Gardar puntos", que envía las 7 claves a PUT puntuaciones;
  - las validaciones solo las hace el servidor: el cliente no calcula ni impone reglas (memoria 6.8), y así los errores salen siempre del mismo sitio.
- **`CategoriasComponent`:**
  - *chips* como en el boceto, cada uno con renombrar (edición en línea) y eliminar, y un campo "+ Engadir" (RF22);
  - si está bloqueada, solo lectura.
- **Conservar lo editado:** en todos los formularios, un error del servidor no reinicia el formulario. Solo se actualiza `detalle` cuando la respuesta es correcta (RF38).

## 4. Estrategia de tests

**Back.** TDD: en cada tarea se escriben primero los tests de los RF de esa tarea.
- **Unitarios** (JUnit 5 y Mockito, sin Spring, muy rápidos):
  - `EstadoCompeticionTest`: `siguiente()` y `configuracionEditable()`;
  - `NivelPuntuacionTest`: hay 7 niveles, con tipos y orden correctos;
  - `InicializadorOrganizadorTest`, con repositorios simulados:
    - crea el usuario cuando no hay ORGANIZADOR;
    - no hace nada ni exige variables cuando ya existe;
    - falla si falta una variable o si el usuario tiene más de 50 caracteres;
    - guarda el hash, no la contraseña.
- **Integración** (`@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")`), contra la base de datos `klasifika_test` (PQ1-a):
  - En `src/test/java/.../config/LimpiezaFlywayTest.java` hay un bean `FlywayMigrationStrategy` que hace `flyway.clean(); flyway.migrate();`, con `spring.flyway.clean-disabled: false` solo en `application-test.yml`. Cada ejecución de tests empieza desde una base de datos vacía, lo que de paso prueba RF1.
  - `DatosPrueba` (`@Component` de test) crea organizaciones, usuarios (ORGANIZADOR, MONITOR, inactivos) y competiciones mediante repositorios, con nombres únicos (sufijo aleatorio), y devuelve tokens listos para usar. Los datos de prueba **nunca** van en migraciones (criterio de aceptación de la spec).
  - Una clase de test por área: `MigracionesIT`, `AuthIT`, `CompeticionIT`, `CategoriaIT`, `PruebasIT`, `PuntuacionesIT`, `EstadosIT`, `BloqueoIT` y `ConcurrenciaIT`. El contenido de cada una está en las tareas.
  - `ConcurrenciaIT` (RF34) con `TransactionTemplate` y un `CountDownLatch`:
    - el hilo A abre una transacción, bloquea la competición con `findParaModificar`, espera la señal y la pasa a EN_CURSO;
    - el hilo B llama a `actualizarPuntuaciones` mientras A tiene el bloqueo;
    - se comprueba que B termina con CONFIGURACION_BLOQUEADA y que los puntos no han cambiado.
- Comando: **primero `docker compose up -d`** (desde la raíz; levanta PostgreSQL con `klasifika` y `klasifika_test`) y **después `cd back && ./mvnw test`**. Sin el contenedor, los tests de integración fallan al conectar. Esto vale para todas las tareas de back (T1 a T5).
- Nota: el script `01-crear-bd-test.sql` solo se ejecuta la primera vez que se crea el volumen. Si el volumen `klasifika-datos` ya existía sin `klasifika_test`, hay que ejecutar `docker compose down -v` y volver a levantarlo; esto borra los datos de desarrollo.

**Front** (Vitest, el runner que genera `ng new` desde Angular 21; comando `cd front && npm test`):
- `auth.interceptor.spec.ts`: añade la cabecera; con 401 NO_AUTENTICADO llama a `logout`; con 401 CREDENCIALES_INVALIDAS no lo llama.
- `auth.guard.spec.ts`: sin token, redirige a `/acceso`.
- `traduccion.service.spec.ts`: clave existente; código desconocido, que da el mensaje genérico con el código.
- `configuracion.component.spec.ts`: con estado EN_CURSO, los campos están desactivados, aparece el aviso y "Finalizar" está activo; con BORRADOR, son editables.
- `estado.component.spec.ts`:
  - si un 409 trae SIN_CATEGORIAS y PUNTOS_A_CERO_VIA, se muestran los dos mensajes;
  - RF39: al pulsar "Empezar" se abre el diálogo y no hay petición (`httpMock.expectNone`); al cancelar sigue sin haber petición; al confirmar se envía POST `/estado` con `EN_CURSO`; lo mismo con "Finalizar"; "Abrir inscrición" envía la petición sin diálogo.
- `pruebas-puntos.component.spec.ts`: tras un 400, los valores escritos siguen en el formulario.
- Se usan `HttpTestingController` y `provideRouter([])`.
- **Prueba manual** al final de T7: el flujo completo del San Granito en el navegador (ver "Hecho cuando" de T7).

## 5. Cobertura de los RF

| RF | Dónde | Tarea |
| --- | --- | --- |
| RF1, RF2 | V1, Flyway, MigracionesIT | T1 |
| RF3 | V2 | T1 |
| RF4, RF5 | InicializadorOrganizador | T2 |
| RF6-RF9 | AuthService, TokenService, AuthController, BCrypt | T2 |
| RF10, RF11 | SecurityConfig (roles), RespuestaNoAutenticado, RespuestaNoAutorizado | T3 |
| RF12 | Servidor sin lista negra (T3); AuthService e interceptor del front (T6) | T3, T6 |
| RF13 | CompeticionService.crear (T4); formulario de la lista (T6) | T4, T6 |
| RF14 | GET /api/competiciones (T3); lista (T6) | T3, T6 |
| RF15 | Filtro por organización en el listado (T3) y en el detalle y las modificaciones (T4) | T3, T4 |
| RF16 | CompeticionService.actualizar (T4); DatosComponent (T7) | T4, T7 |
| RF17 | Detalle con estado (T4); EstadoComponent (T7) | T4, T7 |
| RF18-RF21 | `cambiarEstado` (T5); botones (T7) | T5, T7 |
| RF22-RF24 | CategoriaService, índice único (T4); CategoriasComponent (T7) | T4, T7 |
| RF25-RF29 | `fijarPruebas` (T5); PruebasPuntosComponent (T7) | T5, T7 |
| RF30 | NivelPuntuacion (T1), niveles en el detalle (T4), edición (T5 y T7) | T1, T4, T5, T7 |
| RF31 | Creación de los 7 niveles a 0 en `crear` | T4 |
| RF32, RF33 | `actualizarPuntuaciones` (T5); cuadrícula de puntos (T7) | T5, T7 |
| RF34 | `comprobarEditable` (T4, en las operaciones de T4); bloqueo pesimista, BloqueoIT y ConcurrenciaIT (T5) | T4, T5 |
| RF35 | ConfiguracionComponent | T7 |
| RF36 | acceso y lista (T6); configuración (T7) | T6, T7 |
| RF37 | catálogo gl.ts, pipe (T6, base); textos de configuración (T7) | T6, T7 |
| RF38 | MensajesErrorComponent, `traducirError` | T6, T7 |
| RF39 | EstadoComponent + DialogoConfirmacionComponent | T7 |

## 6. Puesta en marcha (para el README de la tarea T1)

1. Copiar `.env.example` a `.env` en la raíz y en `back/`, y rellenar los valores.
2. `docker compose up -d`
3. `cd back && ./mvnw spring-boot:run`, con el back en http://localhost:8080 y Swagger en `/swagger-ui.html`.
4. `cd front && npm install && npm start`, con el front en http://localhost:4200.
