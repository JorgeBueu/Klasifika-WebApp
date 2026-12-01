# Plan - 003-ajustes-configuracion

Spec: `specs/003-ajustes-configuracion/spec.md` (aprobada). Este plan dice CÓMO se implementa; no cambia ningún requisito.

Parte del código de la 001 y la 002 y sigue sus patrones: capas por paquete, DTO como `record`, sin Lombok ni `@OneToMany`, `AccesoCompeticion` como punto único de carga y bloqueo (`SELECT ... FOR UPDATE`), comprobación previa + índice único como garantía final, `saveAndFlush`, reloj inyectable (`RelojConfig` / `RelojPrueba`); en el front, componentes *standalone* con signals, contenedor + hijos de presentación, `DialogoConfirmacionComponent` y todos los textos en `gl.ts`. Sin Testcontainers, k6 ni GitHub Actions.

## 0. Preguntas para Jorge (pendientes)

El plan está escrito con la opción recomendada. Si Jorge elige otra, se ajusta antes de empezar T1 (o T2 en PQ2 y PQ3).

- **PQ1. Cómo se guarda y se incrementa la versión (RF20).**
  - a) **(recomendada)** Columna normal `version` (`@Column`, no `@Version`) y un método `incrementarVersion()` en la entidad que se llama **a mano** en los tres guardados, en "Empezar" y en "Finalizar". La seguridad ante peticiones simultáneas la da el bloqueo pesimista que ya existe (la versión se compara con la fila bloqueada). Ventaja: se ve en el código exactamente qué operaciones cambian la versión, y RF20 exige incrementarla aunque solo cambien los puntos o las pruebas (que están en otras tablas) o aunque no cambie nada.
  - b) `@Version` de JPA. Hibernate solo sube la versión cuando cambia algún campo de la fila de COMPETICION, así que un guardado que solo toca puntos no la subiría. Para forzarla habría que usar `LockModeType.OPTIMISTIC_FORCE_INCREMENT` (sube al confirmar, así que la respuesta devolvería la versión vieja) o `PESSIMISTIC_FORCE_INCREMENT` (sube al momento y vuelve a subir si además cambia la fila: saltos de 2). Más "estándar" en el nombre, pero más difícil de explicar y de probar.
- **PQ2. Eliminación en cascada (RF1).**
  - a) **(recomendada)** En el código, dentro de la transacción con el bloqueo, con 6 borrados en orden (D5). Sigue la decisión de la 002 (D13: "sin ON DELETE CASCADE") y el comentario de V3; no hay que rehacer las claves foráneas, y un `DELETE FROM competicion` escrito a mano en `psql` no se lleva por delante los datos de una competición por error. Las claves sin cascada son además una red: si la spec de resultados olvida borrar RESULTADO, la eliminación falla (y no borra nada) en vez de dejar filas huérfanas.
  - b) `ON DELETE CASCADE` en las 5 claves (migración V4 que las quita y las vuelve a crear con nombre). Un solo `DELETE` y la base de datos se encarga, pero es "magia" que no se ve en el código y cambia la decisión de la 002.
- **PQ3. Cifras de equipos y participantes del diálogo de eliminar (RF3).**
  - a) **(recomendada)** En la propia lista (`CompeticionResumenDto` gana `totalEquipos` y `totalParticipantes`, con dos consultas agrupadas). Sin endpoint nuevo ni espera al abrir el diálogo. La spec acepta los datos "al cargar la lista" y las cifras son solo informativas.
  - b) Consulta al abrir el diálogo (`GET /api/competiciones/{id}/recuento`): cifras más frescas, pero un endpoint más y un estado "cargando" en el diálogo.

## 1. Decisiones técnicas

- **D1. Versión de la competición (RF20, PQ1-a).**
  - Migración V4: `version INTEGER NOT NULL DEFAULT 0` (las competiciones existentes empiezan en 0). En la entidad, `private int version` con `getVersion()` e `incrementarVersion()` (sin setter).
  - Viaja: en `CompeticionDetalleDto.version` (crear, obtener, los tres guardados y cambiar estado: todas las respuestas que devuelven "los datos de la competición"). La lista y la lista de equipos no la llevan, porque desde ellas no se guarda la configuración. El cliente la devuelve en el cuerpo de los tres guardados (`"version": 3`).
  - **La incrementan** (llamada explícita): `ConfiguracionService.guardar` en sus tres modos (D2) y `CompeticionService.cambiarEstado` (EN_CURSO y FINALIZADA). **No la tocan**: `CategoriaService`, `InscripcionService`, `EntradaService`, `ParticipanteService` (ninguno modifica la entidad `Competicion`; un test lo comprueba).
  - **Convivencia con el `FOR UPDATE`** (orden fijo en los tres guardados): 1) bloquear la fila (`cargarParaModificar`: 404 si no existe o es de otra organización); 2) comprobar el estado (CONFIGURACION_BLOQUEADA; después COMPETICION_NO_EN_BORRADOR o TRANSICION_NO_PERMITIDA según el modo); 3) comparar la versión (COMPETICION_MODIFICADA); 4) validar todos los datos; 5) guardar e incrementar. Como la comparación se hace con la fila bloqueada, la segunda de dos peticiones simultáneas espera, lee la versión que dejó la primera y falla: el bloqueo pesimista **ordena** y la versión **detecta** la vista vieja.
  - La versión ausente o mal formada se rechaza antes de tocar la base de datos (PETICION_INVALIDA, D3).
- **D2. Guardado único: un servicio, tres endpoints (RF11, RF12, RF21).**
  - `enum ModoGuardado { BORRADOR, EDICION, ABRIR_INSCRIPCION }` y un único método `ConfiguracionService.guardar(orgId, id, modo, req)`. Así las reglas (todo o nada, orden de errores, versión) están en un solo sitio.
  - Cada botón tiene su ruta, para que el modo no dependa de un campo que se pueda olvidar: `PUT /{id}/borrador` ("Gardar borrador"), `PUT /{id}/configuracion` ("Gardar" de "Editar competición") y `POST /{id}/abrir-inscripcion` ("Abrir inscricións"). Los tres reciben el mismo cuerpo.
  - Diferencias por modo, solo en el paso 2 de D1: BORRADOR exige estado BORRADOR (si no, 409 COMPETICION_NO_EN_BORRADOR); EDICION acepta BORRADOR e INSCRIPCION_ABIERTA; ABRIR_INSCRIPCION exige BORRADOR (si no, 409 TRANSICION_NO_PERMITIDA) y, al guardar, pone INSCRIPCION_ABIERTA. Los tres incrementan la versión **una vez**.
  - Se retiran `PUT /{id}`, `PUT /{id}/pruebas` y `PUT /{id}/puntuaciones` (con sus DTO y métodos de servicio). `POST /{id}/estado` con `INSCRIPCION_ABIERTA` responde 409 TRANSICION_NO_PERMITIDA en cualquier estado (RF21); con EN_CURSO y FINALIZADA sigue como en la 001.
  - Alternativa descartada: un solo endpoint con `?modo=borrador`. Funciona igual, pero una petición sin el parámetro tendría que tener un modo por defecto, y es más fácil equivocarse.
- **D3. Lectura tolerante del cuerpo para devolver todos los códigos (RF11, RF20).**
  - Problema: con un `record` tipado, Jackson falla en el **primer** campo con un tipo malo (`"numBloques": "abc"`) y responde un solo código, antes incluso de mirar la versión. RF11 pide todos los códigos a la vez y RF20 pide PETICION_INVALIDA **sola** si la versión está mal.
  - Solución: los tres endpoints reciben `@RequestBody JsonNode` y `LectorConfiguracion.leer(JsonNode)` lo convierte en `ConfiguracionRequest`:
    - cuerpo que no es un objeto JSON, `version` ausente o que no es un número entero JSON (`"abc"`, `"3"`, `3.5`, `true`, `null`) → 400 PETICION_INVALIDA sola, sin tocar la base de datos;
    - el resto de campos, con un tipo inesperado, se leen como **ausentes** (`null`) y el validador da el código de su dato (RF11, "Datos obligatorios"): `"numBloques": "abc"` o `2.5` → NUMERO_PRUEBAS_INVALIDO; `"nombre": 123` → NOMBRE_COMPETICION_VACIO; `"fechaEvento": 5` → FECHA_EVENTO_INVALIDA; `"puntos": []` → PUNTOS_INVALIDOS.
  - Un JSON roto o un cuerpo vacío siguen saliendo por `ManejadorErrores.cuerpoIlegible` → PETICION_INVALIDA.
  - Matiz del orden: un id de la URL que no es un número (`/api/competiciones/abc/borrador`) da 404 COMPETICION_NO_ENCONTRADA antes de leer el cuerpo, como en la 001 (Spring convierte la ruta antes de llamar al método). El orden PETICION_INVALIDA → COMPETICION_NO_ENCONTRADA de RF11 se cumple para ids numéricos.
  - Alternativa descartada: mantener el `record` tipado y traducir el error de Jackson. Devolvería un solo código, que además dependería del orden de los campos en el JSON.
- **D4. Errores de los datos: uno por dato, todos juntos, con el campo (RF11).**
  - Clase `ErroresDatos` (`service`): `anadir(campo, codigo)` solo guarda el **primer** código de cada campo (así se cumple "dentro de cada dato, solo el primero de su orden"); `tiene(campo)`; `lanzarSiHay()`.
  - Campos y orden fijo de la respuesta: `nombre`, `fechaEvento`, `personasPorEquipo`, `numBloques`, `numVias`, `puntos`. La lista `codigos` va en ese orden y sin repetidos (si bloques y vías dan los dos NUMERO_PRUEBAS_INVALIDO, sale una vez).
  - **Cómo se indica el dato de cada código** (lo deja la spec al plan): `ErrorRespuesta` gana un campo opcional `campos` (`{"numVias": "NUMERO_PRUEBAS_EXCEDE_MAXIMO", "puntos": "PUNTOS_INVALIDOS", "fechaEvento": "FECHA_EVENTO_PASADA"}`), que solo aparece en estos errores. El cliente pinta cada mensaje junto a su campo.
  - Estado HTTP: 409 si todos los códigos son de conflicto (COMPETICION_DUPLICADA, MODALIDAD_CON_EQUIPOS); 400 en cualquier otro caso. El cliente solo mira los códigos.
  - COMPETICION_DUPLICADA: consulta previa `existsNombreEnOrganizacion(org, nombre, id)` solo si el nombre es válido (no vacío ni demasiado largo), junto al resto de validaciones. Carrera (dos competiciones renombradas a la vez al mismo nombre, que no comparten bloqueo): las dos pasan la consulta y la segunda choca con `uk_competicion_organizacion_nombre` en el `saveAndFlush`; la transacción entera se deshace (no se guarda nada) y `ManejadorErrores` responde 409 `{"codigos":["COMPETICION_DUPLICADA"],"campos":{"nombre":"COMPETICION_DUPLICADA"}}`, solo, como pide RF11.
- **D5. Eliminación en el código, con el mismo bloqueo (RF1, RF2, RF5, PQ2-a).**
  - `CompeticionService.eliminar`: `cargarParaModificar` (404) → si EN_CURSO, 409 COMPETICION_NO_ELIMINABLE → borrados en bloque (JPQL `@Modifying`) en este orden: participantes de sus equipos, equipos, puntuaciones, pruebas, categorías y, al final, la competición. El orden lo marcan las claves foráneas (sin cascada): nunca se borra una fila a la que otra todavía apunte.
  - Todo dentro de un `@Transactional`: si algo falla, no se borra nada.
  - Las operaciones que llegan a la vez esperan en el `FOR UPDATE`; al despertar, PostgreSQL ve que la fila ya no existe y `findParaModificar` devuelve vacío → COMPETICION_NO_ENCONTRADA (organizador), CODIGO_NO_VALIDO (entradas, `EntradaService.cargarBloqueado` ya lo hace) o SESION_NO_VALIDA (`ParticipanteService.corregirDatos` ya lo hace). No hace falta tocar esos servicios.
  - Códigos y sesiones: al borrarse los equipos desaparecen sus códigos (CODIGO_NO_VALIDO) y al borrarse los participantes desaparecen sus `hash_token_sesion`, así que el filtro de seguridad ya no encuentra la sesión (SESION_NO_VALIDA, RF20 de la 002). No hay código nuevo para esto.
  - Índices: los seis borrados usan índices que ya existen (`uk_*` con `competicion_id` o `equipo_id` como primera columna). No hace falta ninguno nuevo.
  - La eliminación no usa la versión (RF4) y no necesita cuerpo.
- **D6. Cifras para el diálogo en la lista (RF3, PQ3-a).** `CompeticionResumenDto` gana `long totalEquipos` y `long totalParticipantes`, calculadas con dos consultas agrupadas por competición de la organización (sin N+1). Son informativas: el borrado no depende de ellas.
- **D7. "Hoy" en Europe/Madrid (RF7, RF8, RF9).**
  - Servidor: clase `CalendarioMadrid` (`service`, estática) con `ZONA = ZoneId.of("Europe/Madrid")` y `LocalDate hoy(Clock reloj) = LocalDate.ofInstant(reloj.instant(), ZONA)`. Se usa el `Clock` de `RelojConfig` (UTC), así que los tests fijan el instante con `RelojPrueba` y prueban el cambio de día en Madrid sin depender del reloj del ordenador.
  - Regla al crear: `fecha < hoy` → FECHA_EVENTO_PASADA. Regla al guardar: `fecha < hoy && !fecha.equals(c.getFechaEvento())` → FECHA_EVENTO_PASADA (si no cambia una fecha ya pasada, se acepta; si la cambia por otra pasada, no).
  - Cliente: `hoyEnMadrid(ahora = new Date())` con `Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/Madrid', year, month, day })` y `formatToParts` para montar `AAAA-MM-DD`; es el `min` del `<input type="date">` al crear y en el formulario. No bloquea el envío (los formularios de Angular llevan `novalidate`), así que una fecha guardada ya pasada se sigue mostrando y se puede enviar sin cambiarla (RF8, RF9).
  - `cambiarEstado` pasa a usar el mismo `Clock` para `fecha_inicio` y `fecha_fin` (hoy usa `Instant.now()`); así los tests pueden fijar la hora.
- **D8. Front: una pantalla contenedora por estado (RF10, RF15-RF18).**
  - `CompeticionComponent` (ruta `competiciones/:id`) sustituye a `ConfiguracionComponent`. Guarda `detalle`, decide qué se ve según `detalle().estado` y hace **todas** las peticiones de la competición (guardados, abrir, empezar, finalizar), así que las reacciones de RF13 están en un solo sitio.
  - Hijos de presentación: `CabeceraCompeticionComponent` (nombre, fecha, `BarraEstadosComponent` sin botones), `FormularioConfiguracionComponent` (un único `FormGroup` con los datos, el número de pruebas y los 7 niveles), `ResumenConfiguracionComponent`, `CategoriasComponent` (de la 001) y `ParejasComponent` (de la 002, adaptada para ir dentro: D10).
  - Desaparecen `ConfiguracionComponent`, `DatosComponent`, `PruebasPuntosComponent` y `EstadoComponent` (sus partes útiles pasan al formulario y a la barra).
- **D9. Descartar lo escrito y recargar (RF13).** El formulario se rellena con un `effect` que solo se repite cuando cambia la "clave" de lo guardado: los valores del formulario + `detalle().version` + un contador `reinicio` que sube el contenedor. Así:
  - una operación de categorías (no cambia la versión) **no** pisa lo que se está escribiendo (RF20, caso "Mixta");
  - un error de datos no cambia `detalle`, así que lo escrito **se conserva** (RF13);
  - al recargar tras una vista desactualizada, o al pulsar "Cancelar", el contenedor sube `reinicio` y el formulario **vuelve** a los valores guardados aunque la versión fuese la misma.
- **D10. Lista de parejas integrada reutilizando `ParejasComponent` (RF18).** En vez de extraer su contenido a otro componente, `ParejasComponent` deja de ser una página: recibe `competicionId`, `estado` y `refresco` como inputs, pierde el enlace "Volver á competición", el título y el estado de su cabecera (conserva el total y el filtro), y avisa con `competicionNoEncontrada`. Toda su lógica y sus tests de la 002 se conservan. La ruta `competiciones/:id/parellas` pasa a ser una redirección.
- **D11. Aviso que sobrevive a la navegación (RF13, COMPETICION_NO_ENCONTRADA).** `AvisoService` (raíz) con una signal `pendiente`: la pantalla de la competición deja `'erro.COMPETICION_NO_ENCONTRADA'` y navega a la lista; la lista lo toma (y lo borra) al iniciarse y lo muestra arriba. Más fácil de probar que `history.state`.

## 2. Back

### 2.1 Migración Flyway `V4__version_competicion.sql`

```sql
-- Spec 003: versión de la competición (RF20). Sube con cada guardado de la configuración y
-- cada cambio de estado; el cliente la devuelve al guardar para detectar vistas desactualizadas.
ALTER TABLE competicion ADD COLUMN version INTEGER NOT NULL DEFAULT 0;
ALTER TABLE competicion ADD CONSTRAINT ck_competicion_version CHECK (version >= 0);
```
Sin cambios en las claves foráneas (PQ2-a).

### 2.2 Entidad y repositorios

- **`Competicion`**: `@Column(nullable = false) private int version;` + `getVersion()` + `incrementarVersion()` (`version++`). Comentario: se sube a mano en los guardados y cambios de estado (D1).
- **`CompeticionRepository`**: `@Modifying @Query("delete from Competicion c where c.id = :id") int borrarPorId(Long id)`.
- **`CategoriaRepository`**: `@Modifying @Query("delete from Categoria c where c.competicion.id = :compId") int borrarDeCompeticion(Long compId)`.
- **`PruebaRepository`**: `borrarDeCompeticion(Long compId)` (igual).
- **`PuntuacionRepository`**: `borrarDeCompeticion(Long compId)` (igual).
- **`EquipoRepository`**:
  - `borrarDeCompeticion(Long compId)`;
  - `@Query("select new com.klasifika.repository.Recuento(e.competicion.id, count(e)) from Equipo e where e.competicion.organizacion.id = :orgId group by e.competicion.id") List<Recuento> contarPorCompeticion(Long orgId)`.
- **`ParticipanteRepository`**:
  - `@Modifying @Query("delete from Participante p where p.equipo.id in (select e.id from Equipo e where e.competicion.id = :compId)") int borrarDeCompeticion(Long compId)`;
  - `contarPorCompeticion(Long orgId)` (como el de equipos, con `join p.equipo e`).
- **`Recuento`** (`record` en `repository`): `Long competicionId, long total`.
- Los `@Modifying` llevan `flushAutomatically = true` para que lo pendiente se envíe antes del borrado.

### 2.3 Piezas de apoyo

| Clase | Paquete | Contenido |
| --- | --- | --- |
| `CalendarioMadrid` | `service` | `final`, estática: `ZONA`; `LocalDate hoy(Clock)` (D7). |
| `ModoGuardado` | `service` | `enum { BORRADOR, EDICION, ABRIR_INSCRIPCION }` (D2). |
| `ErroresDatos` | `service` | Constantes de campo (`NOMBRE = "nombre"`, `FECHA = "fechaEvento"`, `MODALIDAD = "personasPorEquipo"`, `BLOQUES = "numBloques"`, `VIAS = "numVias"`, `PUNTOS = "puntos"`); `LinkedHashMap<String,String>`; `anadir`, `tiene`, `lanzarSiHay()` → `NegocioException(estado, codigos sin repetir, campos)` con el estado de D4. Conflictos: `Set.of(COMPETICION_DUPLICADA, MODALIDAD_CON_EQUIPOS)`. |
| `LectorConfiguracion` | `controller` | `final`, estática: `static ConfiguracionRequest leer(JsonNode cuerpo)` (D3). Ayudas privadas: `texto(nodo)` (`isTextual()` o `null`), `entero(nodo)` (`isIntegralNumber() && canConvertToInt()` o `null`), `puntos(nodo)` (`isObject()`: mapa etiqueta → `entero(valor)`, que puede tener valores `null`; si no es objeto, `null`). Versión: `isIntegralNumber() && canConvertToLong()`, si no 400 PETICION_INVALIDA. |
| `DetalleCompeticion` | `service` | `@Component` con los repositorios de categorías, pruebas y puntuaciones: `CompeticionDetalleDto de(Competicion c)` (el `detalle()` privado de hoy, extraído para que lo usen `CompeticionService` y `ConfiguracionService`). |

### 2.4 DTO y errores

| DTO | Cambio |
| --- | --- |
| `CompeticionDetalleDto` | + `int version` (al final) |
| `CompeticionResumenDto` | + `long totalEquipos`, `long totalParticipantes` (D6) |
| `ConfiguracionRequest` (nuevo) | `String nombre, String fechaEvento, Integer personasPorEquipo, Integer numBloques, Integer numVias, Map<String, Integer> puntos, long version`. La fecha va como texto: se interpreta en el servicio (ISO `AAAA-MM-DD`; si no se puede, FECHA_EVENTO_INVALIDA). Los tests de servicio la construyen directamente. |
| `ActualizarCompeticionRequest`, `PruebasRequest`, `PuntuacionesRequest` | **se borran** (RF21) |

- `CodigoError`: + `FECHA_EVENTO_PASADA`, `COMPETICION_NO_ELIMINABLE`, `COMPETICION_NO_EN_BORRADOR`, `COMPETICION_MODIFICADA`.
- Estados HTTP: FECHA_EVENTO_PASADA 400 (409 solo si va con otros conflictos, D4); COMPETICION_NO_ELIMINABLE, COMPETICION_NO_EN_BORRADOR y COMPETICION_MODIFICADA 409.
- `NegocioException`: + campo `Map<String, String> campos` (null por defecto) y constructor `(HttpStatus, List<String> codigos, Map<String, String> campos)`.
- `ErrorRespuesta`: `record ErrorRespuesta(List<String> codigos, @JsonInclude(NON_NULL) Instant reintentarDesde, @JsonInclude(NON_NULL) Map<String, String> campos)`, conservando los constructores de uno y dos argumentos.
- `ManejadorErrores`: `negocio` pasa `campos`; en `integridad`, `uk_competicion_organizacion_nombre` → 409 con `campos = {nombre: COMPETICION_DUPLICADA}` (D4).

### 2.5 Endpoints REST (`CompeticionController`, `/api/competiciones`, ORGANIZADOR)

| Método y ruta | Entrada | Salida OK | Errores (en orden) | RF |
| --- | --- | --- | --- | --- |
| GET `` | - | 200 `List<CompeticionResumenDto>` (con cifras) | - | RF3, RF6 |
| POST `` | `CrearCompeticionRequest` | 201 detalle (`version` 0) | los de la 001 + 400 FECHA_EVENTO_PASADA | RF7 |
| GET `/{id}` | - | 200 detalle (con `version`) | 404 | RF20 |
| PUT `/{id}/borrador` | JSON (D3) | 200 detalle | 400 PETICION_INVALIDA → 404 → 409 CONFIGURACION_BLOQUEADA → 409 COMPETICION_NO_EN_BORRADOR → 409 COMPETICION_MODIFICADA → 400/409 códigos de los datos | RF11, RF20 |
| PUT `/{id}/configuracion` | JSON (D3) | 200 detalle | igual, sin COMPETICION_NO_EN_BORRADOR | RF11, RF15, RF20 |
| POST `/{id}/abrir-inscripcion` | JSON (D3) | 200 detalle (INSCRIPCION_ABIERTA) | igual, con 409 TRANSICION_NO_PERMITIDA en lugar de COMPETICION_NO_EN_BORRADOR | RF12, RF20 |
| POST `/{id}/estado` | `CambiarEstadoRequest` | 200 detalle | 404 → 409 TRANSICION_NO_PERMITIDA (también siempre para INSCRIPCION_ABIERTA) → 409 SIN_CATEGORIAS… (001) | RF20, RF21 |
| DELETE `/{id}` | - | 204 | 404 → 409 COMPETICION_NO_ELIMINABLE | RF1, RF2, RF4 |
| ~~PUT `/{id}`~~, ~~PUT `/{id}/pruebas`~~, ~~PUT `/{id}/puntuaciones`~~ | | **retirados** | | RF21 |

NO_AUTENTICADO (401) y NO_AUTORIZADO (403) los pone `SecurityConfig` antes de todo, como en la 001 y la 002 (`/api/competiciones/**` ya exige ORGANIZADOR para cualquier método, también DELETE). Una sesión de participante en estas rutas → 403 (RF32 de la 002).

Ejemplo de cuerpo de los tres guardados:
```json
{"nombre":"San Granito 2027","fechaEvento":"2027-06-13","personasPorEquipo":2,
 "numBloques":16,"numVias":10,
 "puntos":{"BLOQUE_INTENTO_1":10,"BLOQUE_INTENTO_2":8,"BLOQUE_INTENTO_3_O_MAS":5,
           "VIA_ZONA_1":5,"VIA_ZONA_2":10,"VIA_ZONA_3":20,"VIA_SIN_ZONA":0},
 "version":3}
```

### 2.6 Lógica de negocio

**`ConfiguracionService`** (nuevo, `@Service`): dependencias `AccesoCompeticion`, `CompeticionRepository`, `PruebaRepository`, `PuntuacionRepository`, `ParticipanteRepository`, `DetalleCompeticion`, `Clock`.

`@Transactional public CompeticionDetalleDto guardar(Long orgId, Long id, ModoGuardado modo, ConfiguracionRequest req)`:
1. `c = acceso.cargarParaModificar(orgId, id)` → 404.
2. `acceso.comprobarEditable(c)` → 409 CONFIGURACION_BLOQUEADA.
3. Si `c.getEstado() != BORRADOR`: modo BORRADOR → 409 COMPETICION_NO_EN_BORRADOR; modo ABRIR_INSCRIPCION → 409 TRANSICION_NO_PERMITIDA.
4. Si `req.version() != c.getVersion()` → 409 COMPETICION_MODIFICADA.
5. `DatosValidos d = validar(orgId, c, req)` (abajo); si hay errores, `lanzarSiHay()`.
6. Aplicar, en este orden (el `saveAndFlush` primero, para que un choque con el índice de nombre salte antes de tocar pruebas y puntos):
   - `c.setNombre`, `setFechaEvento`, `setPersonasPorEquipo`; si ABRIR_INSCRIPCION, `c.setEstado(INSCRIPCION_ABIERTA)`; `c.incrementarVersion()`; `competiciones.saveAndFlush(c)`;
   - `ajustarPruebas(c, BLOQUE, d.numBloques())` y `ajustarPruebas(c, VIA, d.numVias())` (el método de la 001 se mueve aquí sin cambios: borra las de número mayor que N y crea desde actual + 1 hasta N);
   - puntos: para cada `NivelPuntuacion`, si la fila existe `setPuntos`, si no existe se crea con `new Puntuacion(c, nivel, puntos)` (las competiciones de test creadas por repositorio no tienen las 7 filas);
   - `pruebas.flush()`; `puntuaciones.flush()`.
7. Devuelve `detalle.de(c)`.

`private DatosValidos validar(...)` (con `ErroresDatos e`, `hoy = CalendarioMadrid.hoy(reloj)`):
- **nombre**: `strip()`; vacío o null → NOMBRE_COMPETICION_VACIO; > 100 → NOMBRE_COMPETICION_DEMASIADO_LARGO; si no, `existsNombreEnOrganizacion(orgId, nombre, id)` → COMPETICION_DUPLICADA.
- **fecha**: null o no se puede leer con `LocalDate.parse` → FECHA_EVENTO_INVALIDA; si no, `fecha.isBefore(hoy) && !fecha.equals(c.getFechaEvento())` → FECHA_EVENTO_PASADA (RF8).
- **modalidad**: null o distinta de 1 y 2 → MODALIDAD_INVALIDA; si es 1 y `participantes.hayEquipoConVarios(id)` → MODALIDAD_CON_EQUIPOS (de 2 a 2 o de 1 a 2 no se comprueba nada, como en la 002).
- **numBloques** y **numVias**, cada uno en su campo: null o < 0 → NUMERO_PRUEBAS_INVALIDO; > 50 → NUMERO_PRUEBAS_EXCEDE_MAXIMO.
- **puntos**: mapa null → PUNTOS_INVALIDOS; alguna clave que no es un `NivelPuntuacion` → NIVEL_PUNTUACION_DESCONOCIDO; si no, falta alguno de los 7 niveles, o un valor es null o < 0 → PUNTOS_INVALIDOS. Una sola vez aunque fallen varios niveles.
- `DatosValidos` es un `record` privado con los valores ya normalizados (`String nombre`, `LocalDate fecha`, `short modalidad`, `int numBloques`, `int numVias`, `Map<NivelPuntuacion, Integer> puntos`).

**`CompeticionService`** (001), cambios:
- Constructor: + `Clock reloj`, `EquipoRepository`, `DetalleCompeticion`; se quitan `actualizar`, `fijarPruebas`, `actualizarPuntuaciones`, `validarNumeroPruebas`, `ajustarPruebas`, `esNivelConocido` y `detalle` (pasan a `ConfiguracionService` / `DetalleCompeticion`).
- `listar`: añade las cifras con `equipos.contarPorCompeticion(orgId)` y `participantes.contarPorCompeticion(orgId)` (mapas id → total; 0 si no aparece).
- `crear`: en `validarNombreYFecha`, si `fecha != null && fecha.isBefore(CalendarioMadrid.hoy(reloj))` → FECHA_EVENTO_PASADA (se acumula con los códigos de nombre, como en la 001; COMPETICION_DUPLICADA sigue comprobándose después, como en la 001).
- `cambiarEstado`: si `destino == INSCRIPCION_ABIERTA` → 409 TRANSICION_NO_PERMITIDA (RF21) antes de la comprobación de la 001; `setFechaInicio` / `setFechaFin` con `reloj.instant()`; `c.incrementarVersion()` antes del `saveAndFlush`.
- `@Transactional public void eliminar(Long orgId, Long id)` (D5): `cargarParaModificar` → `if (c.getEstado() == EN_CURSO) 409 COMPETICION_NO_ELIMINABLE` → `participantes.borrarDeCompeticion(id)` → `equipos.borrarDeCompeticion(id)` → `puntuaciones.borrarDeCompeticion(id)` → `pruebas.borrarDeCompeticion(id)` → `categorias.borrarDeCompeticion(id)` → `competiciones.borrarPorId(id)`. Comentario en el método: "Cuando existan RESULTADO, TURNO e HISTORIAL, se borran aquí, antes que lo que referencian (spec 003, Fuera de alcance)".

**Sin cambios**: `CategoriaService` (sigue con su bloqueo y sin tocar la versión), `InscripcionService`, `EntradaService`, `ParticipanteService`, `SecurityConfig`.

### 2.7 Controlador

`CompeticionController`:
- `@PutMapping("/{id}/borrador") gardarBorrador(jwt, @PathVariable Long id, @RequestBody JsonNode cuerpo)` → `configuracion.guardar(org, id, BORRADOR, LectorConfiguracion.leer(cuerpo))`.
- `@PutMapping("/{id}/configuracion") gardarEdicion(...)` → modo EDICION.
- `@PostMapping("/{id}/abrir-inscripcion") abrirInscripcion(...)` → modo ABRIR_INSCRIPCION.
- `@DeleteMapping("/{id}") @ResponseStatus(NO_CONTENT) eliminar(jwt, id)`.
- Se quitan `actualizar`, `fijarPruebas` y `actualizarPuntuaciones`.

## 3. Front

### 3.1 Estructura (`front/src/app`)

```
app.routes.ts                                   competiciones/:id → CompeticionComponent; redirección de /parellas (3.4)
core/api/modelos.ts                             + version en CompeticionDetalle; + totalEquipos, totalParticipantes en CompeticionResumen;
                                                + ConfiguracionRequest; - ActualizarCompeticionRequest, PruebasRequest, PuntuacionesRequest
core/api/competiciones.service.ts               - actualizar, fijarPruebas, actualizarPuntuaciones;
                                                + gardarBorrador, gardarEdicion, abrirInscricions (ConfiguracionRequest), eliminar(id)
core/api/errores.ts                             + extraerCampos(err): Record<string, string>
core/fecha/fecha-madrid.ts                      hoyEnMadrid(ahora?), formatearData('2027-06-13') → '13/06/2027',
                                                formatearDataHora(iso) → '19/06/2027 10:00' (Europe/Madrid)
core/avisos/aviso.service.ts                    D11: pendiente (signal), poner(clave), tomar()
features/competiciones/competicion/competicion.component.{ts,css}            contenedor (3.2)
features/competiciones/competicion/cabecera-competicion.component.ts         nombre, data, barra
features/competiciones/competicion/barra-estados.component.ts                4 pasos, actual resaltado, sin botones
features/competiciones/competicion/formulario-configuracion.component.{ts,css}
features/competiciones/competicion/resumen-configuracion.component.ts
features/competiciones/competicion/categorias.component.{ts,css}             movido desde configuracion/ (3.3)
features/competiciones/competicion/competicion.util.ts                       clasificarRechazo, valoresGardados, haiCambios,
                                                                             nivelesVisibles, textoPuntos
features/competiciones/configuracion/                                        SE BORRA la carpeta (configuracion, datos, estado,
                                                                             pruebas-puntos y sus specs; categorias se mueve)
features/competiciones/parejas/parejas.component.ts   adaptado (D10, 3.5); alta-equipo.component.ts con competicionNoEncontrada
features/competiciones/lista-competiciones.component.{ts,html}   Eliminar, diálogo, aviso, min de la fecha (3.6)
features/competiciones/dialogo-eliminar-competicion.component.ts             (3.6)
testing/datos-prueba.ts                         detallePrueba con version: 3; resumenPrueba(estado, cambios)
```

### 3.2 `CompeticionComponent` (contenedor, ruta `competiciones/:id`)

Estado (signals): `detalle`, `codigosCarga`, `codigos` (errores generales de la pantalla: empezar/finalizar y códigos sin campo), `errores: { codigos: string[]; campos: Record<string,string> }` (los del formulario), `enviando`, `editando` (solo INSCRIPCION_ABIERTA), `reinicio` (contador, D9), `refrescoParejas` (contador), `aviso` (clave de `gl.ts` de un aviso breve: vista desactualizada o `competicion.gardado`), `confirmacion: 'EN_CURSO' | 'FINALIZADA' | 'SAIR' | null`.

Plantilla, en este orden:
1. Botón "← Volver" (`competicion.volver`) → `volver()` (RF14).
2. `<app-cabecera-competicion [detalle]>`: nombre (`h1`), fecha `formatearData` y `<app-barra-estados [estado]>` (RF10, RF15, RF16; sin botones).
3. `aviso()` (`role="status"`) y `<app-mensajes-error [codigos]="codigos()">`.
4. Según el estado:
   - **BORRADOR** (RF10): `<app-formulario-configuracion [detalle] [errores] [reinicio] [enviando] modo="borrador" (gardarBorrador) (abrirInscricions)>` + `<app-categorias [detalle] (actualizado) (rechazado)>`. Sin lista de parejas.
   - **INSCRIPCION_ABIERTA** (RF15): si `!editando()`: `<app-resumen-configuracion [detalle]>` y los botones "Editar competición" y "Empezar competición"; si `editando()`: formulario con `modo="edicion"` `(gardar)` `(cancelar)` + categorías, sin "Empezar competición". Debajo, siempre, `<h2>Parellas</h2>` y `<app-parejas [competicionId] [estado] [refresco]="refrescoParejas()" (competicionNoEncontrada)="noEncontrada()">`.
   - **EN_CURSO / FINALIZADA** (RF16): aviso `config.bloqueada.<ESTADO>`, resumen, en EN_CURSO el botón "Finalizar", y la lista de parejas. Ningún campo de configuración.
5. `<app-dialogo-confirmacion>` con el mensaje según `confirmacion()`: `config.confirmar.EN_CURSO`, `config.confirmar.FINALIZADA` o `competicion.sair_sen_gardar`.

Métodos:
- `cargar(id)` (effect sobre `id`): `obtener` → `detalle.set`; error → si `clasificarRechazo` es `noEncontrada` → `noEncontrada()`; si no, `codigosCarga`.
- `recargar(clave)`: `aviso.set(clave)`, `errores` vacío, `editando.set(false)`, `reinicio.update(n => n + 1)`, `refrescoParejas.update(...)`, `obtener` → `detalle.set` (RF13, sin preguntar).
- `noEncontrada()`: `avisos.poner('erro.COMPETICION_NO_ENCONTRADA')`, `router.navigate(['/competiciones'])` (sin preguntar por cambios).
- `enviarConfiguracion(peticion$, alExito)`: común a los tres guardados; añade `version: detalle().version` al cuerpo; en error decide con `clasificarRechazo(codigos)`:
  - `noEncontrada` → `noEncontrada()`;
  - `desactualizada` → `recargar('aviso.<CODIGO>')` (el primer código de la lista que sea de vista desactualizada);
  - `datos` → `errores.set({ codigos, campos: extraerCampos(err) })` y **no** se toca `detalle` (lo escrito se conserva).
- `gardarBorrador(v)`: `servicio.gardarBorrador(id, {...v, version})` → éxito: `router.navigate(['/competiciones'])` (RF13).
- `abrirInscricions(v)`: `servicio.abrirInscricions(...)` → éxito: `detalle.set(nuevo)`, `errores` vacío (la pantalla pasa sola a la vista de INSCRIPCION_ABIERTA con la lista vacía).
- `gardarEdicion(v)`: `servicio.gardarEdicion(...)` → éxito: `detalle.set(nuevo)`, `editando.set(false)`, `aviso.set('competicion.gardado')`.
- `cancelarEdicion()`: `editando.set(false)`, `reinicio` + 1, `errores` vacío. **Ninguna petición** (RF15).
- `categoriasActualizadas(d)`: `detalle.set(d)` (misma versión, el formulario no se pisa) y `refrescoParejas` + 1 (el alta de equipos ve las categorías nuevas).
- `categoriasRechazadas(codigos)`: lo emite `CategoriasComponent` solo para códigos que no son de datos: `noEncontrada` → `noEncontrada()`; `desactualizada` (CONFIGURACION_BLOQUEADA) → `recargar(...)`.
- `pedirEstado(destino)` / `confirmar()`: "Empezar competición" y "Finalizar" con diálogo (RF39 de la 001); al confirmar, `cambiarEstado` → `detalle.set`; error: `noEncontrada` → `noEncontrada()`; `desactualizada` (TRANSICION_NO_PERMITIDA) → `recargar`; si no, `codigos.set` (SIN_CATEGORIAS, PUNTOS_A_CERO_*… se ven todos).
- `volver()`: si el formulario está visible y `formulario().haiCambios()` (vía `viewChild(FormularioConfiguracionComponent)`) → `confirmacion.set('SAIR')`; si no, navega a la lista. Al confirmar `SAIR`, navega sin guardar; al cancelar, se queda con lo escrito (RF14).

`competicion.util.ts`:
- `clasificarRechazo(codigos): 'noEncontrada' | 'desactualizada' | 'datos'`: contiene COMPETICION_NO_ENCONTRADA → `noEncontrada`; contiene COMPETICION_NO_EN_BORRADOR, TRANSICION_NO_PERMITIDA, COMPETICION_MODIFICADA o CONFIGURACION_BLOQUEADA → `desactualizada`; si no, `datos` (incluidos CATEGORIA_CON_EQUIPOS y los demás no listados en RF13).
- `valoresGardados(d)`: `{ nombre, fechaEvento, personasPorEquipo, numBloques, numVias, puntos: Record<etiqueta, puntos> }`.
- `haiCambios(formulario, d)`: compara con `valoresGardados(d)` (las categorías no cuentan).
- `nivelesVisibles(d)`: niveles ordenados, sin los de BLOQUE si `numBloques === 0` ni los de VIA si `numVias === 0` (RF17).
- `textoPuntos(niveles, t)`: `"1.º intento: 10 · 2.º intento: 8 · 3.º ou máis: 5"` con `nivel.<ETIQUETA>`.

### 3.3 Formulario, resumen, barra y categorías

- **`FormularioConfiguracionComponent`** (presentación, RF10, RF11, RF15):
  - inputs: `detalle`, `modo: 'borrador' | 'edicion'`, `errores`, `reinicio`, `enviando`; outputs: `gardarBorrador`, `abrirInscricions`, `gardar`, `cancelar` (los tres primeros emiten los valores del formulario, sin la versión).
  - Un único `FormGroup`: `nombre`, `fechaEvento` (`<input type="date" [min]="hoy">`, con `hoy = hoyEnMadrid()` calculado al crear el componente), `personasPorEquipo` (`<select>` Parellas/Individual), `numBloques`, `numVias` y un subgrupo `puntos` con los 7 niveles (etiquetas `nivel.*`, separados en bloques y vías como en el boceto).
  - `effect` de relleno con la clave de D9 (`valoresGardados(detalle())`, `detalle().version`, `reinicio()`), comparada con `equal` por JSON.
  - Junto a cada campo, el mensaje de `errores().campos[campo]` (traducido con `traducirError`); debajo del formulario, `<app-mensajes-error>` con los códigos que no tienen campo.
  - Botones: en `borrador`, "Gardar borrador" (secundario) y "Abrir inscricións" (principal); en `edicion`, "Gardar" y "Cancelar". Todos desactivados mientras `enviando()`. Valores vacíos viajan como `null` (el servidor da el código del dato).
  - `haiCambios(): boolean` público (lo usa el contenedor para RF14).
- **`ResumenConfiguracionComponent`** (RF17): lista de definición con nombre, fecha (`formatearData`), modalidad (`modalidade.<n>`), bloques y vías, una línea de puntos de bloques y otra de vías con `textoPuntos(nivelesVisibles(...))` (no aparece la de un tipo con 0 pruebas), categorías unidas con ", " o `resumo.sen_categorias`; en EN_CURSO, `resumo.inicio` con `formatearDataHora(fechaInicio)`; en FINALIZADA, inicio y `resumo.fin`.
- **`BarraEstadosComponent`**: los 4 pasos de `EstadoComponent` (001) con el actual resaltado; input `estado`; sin botones ni peticiones.
- **`CabeceraCompeticionComponent`**: input `detalle`; `h1` con el nombre, la fecha y la barra.
- **`CategoriasComponent`** (001), cambios: se quita el input `bloqueada` (en EN_CURSO y FINALIZADA ya no se muestra, RF16); nuevo output `rechazado = output<string[]>()`: en el `error` de `ejecutar`, si `clasificarRechazo(codigos) !== 'datos'` emite y no pinta nada; si no, pinta los códigos como hoy.

### 3.4 Rutas

```ts
{ path: 'competiciones/:id', component: CompeticionComponent },
// RF18: la pantalla "Parellas" ya no existe; la dirección antigua lleva a la competición
{ path: 'competiciones/:id/parellas', redirectTo: redirigirParellas },
```
`redirigirParellas: RedirectFunction = ({ params }) => \`/competiciones/${params['id']}\`` en `competicion/competicion.routes.ts` (exportada para probarla sola). Se quita el import de `ParejasComponent` de las rutas.

### 3.5 `ParejasComponent` integrada (D10, RF18)

- Inputs: `competicionId = input.required<number>()`, `estado = input.required<EstadoCompeticion>()`, `refresco = input(0)`; output `competicionNoEncontrada = output<void>()`.
- `effect(() => this.cargar(this.competicionId(), this.estado(), this.refresco()))`: vuelve a pedir la lista al cambiar el estado (tras "Empezar" o "Finalizar") o las categorías.
- `soloLectura = computed(() => this.estado() === 'FINALIZADA')`.
- Se quitan: el enlace "Volver á competición", el `h1`, el estado de la cabecera (queda el total y el filtro) y la redirección en BORRADOR.
- En `cargar`, `recargar` y `ejecutar`: si los códigos incluyen COMPETICION_NO_ENCONTRADA, `competicionNoEncontrada.emit()` y no se pinta nada. `AltaEquipoComponent` gana el mismo output y `ParejasComponent` lo reenvía.

### 3.6 Lista de competiciones (RF3, RF6, RF9, D11)

- Columna de acciones: botón "Eliminar" (`lista.eliminar`, estilo peligro) solo si `c.estado !== 'EN_CURSO'`.
- **`DialogoEliminarCompeticionComponent`** (`<dialog>` nativo como `DialogoConfirmacionComponent`):
  - input `competicion: CompeticionResumen | null` (abierto si no es null); outputs `confirmado`, `cancelado` (también con Esc);
  - texto `eliminar.titulo` con `{nome}`, `eliminar.aviso` (definitiva, no se puede deshacer), y si `totalEquipos > 0`, `eliminar.cifras` con `{equipos}` y `{persoas}`; `eliminar.escribe` y un campo de texto (`autocomplete="off"`);
  - `coincide = computed(() => texto().trim() === competicion()!.nombre)` (exacto: mayúsculas, tildes y espacios intermedios; solo se ignoran los extremos); botón `eliminar.confirmar` con `[disabled]="!coincide()"`; el campo se vacía cada vez que se abre.
- En la lista: `eliminando = signal<CompeticionResumen | null>`; "Eliminar" solo abre el diálogo (sin petición); cancelar → `null` y nada más; confirmar → `servicio.eliminar(id)`:
  - éxito: `competiciones.update(l => l.filter(...))` (sin recargar);
  - COMPETICION_NO_ENCONTRADA: mensaje + quitarla igual;
  - COMPETICION_NO_ELIMINABLE: mensaje + `cargar()` (aparece en EN_CURSO, sin "Eliminar");
  - cualquier otro: mensaje.
  Los mensajes van en `codigosLista`.
- Al iniciar, `avisos.tomar()` y, si hay, se muestra arriba (`role="status"`).
- Crear: `<input type="date" [min]="hoy">` con `hoy = hoyEnMadrid()` (RF9).

### 3.7 Sesión no válida (RF22)

Solo cambia el texto de `sesion.non_valida` en `gl.ts` (lo usan `SesionNonValidaComponent` y el aviso de `EntradaComponent`): "A túa sesión xa non é válida. Se segues participando, entra co código do equipo e o teu PIN; se non funciona, fala coa organización.". El botón `sesion.non_valida.boton` no cambia.

### 3.8 Textos (`gl.ts`)

Nuevas claves (gallego normativo; ningún literal en las plantillas):
- `competicion.volver` ("← Volver"), `competicion.gardar_borrador` ("Gardar borrador"), `competicion.abrir_inscricions` ("Abrir inscricións"), `competicion.editar` ("Editar competición"), `competicion.empezar` ("Empezar competición"), `competicion.finalizar` ("Finalizar"), `competicion.gardar` ("Gardar"), `competicion.cancelar` ("Cancelar"), `competicion.gardado` ("Gardáronse os cambios."), `competicion.parellas` ("Parellas"), `competicion.sair_sen_gardar` ("Tes cambios sen gardar. Saír igualmente?").
- `aviso.COMPETICION_NO_EN_BORRADOR` ("A competición xa non está en borrador. Cargouse de novo co seu estado actual."), `aviso.COMPETICION_MODIFICADA` ("Alguén cambiou a competición mentres editabas. Cargouse de novo cos datos actuais."), `aviso.TRANSICION_NO_PERMITIDA`, `aviso.CONFIGURACION_BLOQUEADA`.
- `resumo.nome`, `resumo.data`, `resumo.modalidade`, `resumo.bloques`, `resumo.vias`, `resumo.puntos_bloques`, `resumo.puntos_vias`, `resumo.categorias`, `resumo.sen_categorias` ("Sen categorías"), `resumo.inicio`, `resumo.fin`.
- `lista.eliminar` ("Eliminar"), `lista.accions`, `eliminar.titulo` ("Eliminar «{nome}»"), `eliminar.aviso` ("A eliminación é definitiva e non se pode desfacer."), `eliminar.cifras` ("Eliminaranse tamén {equipos} equipos e {persoas} participantes."), `eliminar.escribe` ("Para confirmar, escribe o nome da competición:"), `eliminar.confirmar` ("Eliminar definitivamente").
- `erro.FECHA_EVENTO_PASADA` ("A data do evento non pode ser anterior a hoxe."), `erro.COMPETICION_NO_ELIMINABLE` ("Non se pode eliminar unha competición en curso."), `erro.COMPETICION_NO_EN_BORRADOR`, `erro.COMPETICION_MODIFICADA`.
- Se retiran las que dejan de usarse: `config.titulo`, `config.parellas`, `config.avanzar.*`, `config.pruebas.gardar`, `config.puntos.gardar`, `parellas.volver`. Se conservan `config.bloqueada.*`, `config.confirmar.*`, `config.datos.*`, `config.pruebas.*`, `config.puntos.bloque/via`, `config.categorias.*` (las usan el formulario, el resumen y las categorías).
Los textos son propuestas; Jorge los revisa en T3 y T4.

## 4. Estrategia de tests

**Back** (`docker compose up -d` y `cd back && ./mvnw test`, contra `klasifika_test`; nada de Testcontainers). Primero el test, después el código.

- **Apoyo de test**:
  - `RelojPrueba`: + `fijar(Instant)` para poner un instante concreto (por ejemplo `2026-11-12T23:30:00Z`, que en Madrid ya es el 13/11).
  - `ClienteApi`: + `gardarBorrador(id, json)`, `gardarEdicion(id, json)`, `abrirInscripcion(id, json)`, `eliminar(id)`, `version(id)` (lee `GET /{id}`), `static String config(nombre, fecha, personas, bloques, vias, puntosJson, version)` y `PUNTOS_SAN_GRANITO_MAPA` (los 7 niveles como objeto `puntos`). Se quitan `pruebas()` y `puntuaciones()`.
  - `CoordinadorBloqueo`: + `coordinarTrasCambio(competicionId, cambioDeA, operacionB)`: A bloquea la fila, **aplica su cambio** y espera sin confirmar; B se lanza y se espera a que quede parado en un bloqueo (de fila o de índice único); se suelta A. Lo necesita la carrera del nombre (D4), en la que B espera en el índice, no en la fila.
  - `DatosPrueba`: + `ponerFechaEvento(Competicion, LocalDate)` (para preparar una fecha ya pasada por repositorio).
- **Fechas en los tests**: los tests nuevos que dependen de "hoy" importan `RelojPrueba.Config` y fijan el instante. Los de la 001 y la 002 que crean competiciones por la API con `2027-06-19` siguen valiendo hasta esa fecha; queda anotado como riesgo (5).
- **Unitarios**: `CalendarioMadridTest`, `LectorConfiguracionTest`, `ErroresDatosTest` (contenido en T1).
- **Integración** (una clase por área; contenido en cada tarea): `FechaEventoIT`, `GuardadoConfiguracionIT`, `AbrirInscripcionIT`, `VersionIT`, `OrdenErroresConfiguracionIT`, `SinGuardadosPorPartesIT`, `GuardadoConcurrenciaIT`, `EliminarCompeticionIT`, `EliminacionConcurrenciaIT`, `ListadoCompeticionesIT` (ampliado), `MigracionVersionIT`.
- **Front** (Vitest, `cd front && npm test`, con `HttpTestingController`, `provideRouter([])` y el polyfill de `<dialog>`): `fecha-madrid.spec`, `errores.spec` (ampliado), `competicion.util.spec`, `formulario-configuracion.component.spec`, `resumen-configuracion.component.spec`, `competicion.component.spec`, `competicion.routes.spec`, `categorias.component.spec` (adaptado), `parejas.component.spec` (adaptado), `dialogo-eliminar-competicion.component.spec`, `lista-competiciones.component.spec` y `sesion-non-valida.component.spec`.

### 4.1 Tests existentes que cambian porque cambian requisitos

No se deja ningún test en rojo ni se borra ninguno sin motivo. Lo que prueba un test retirado pasa a otro test, salvo que la regla haya desaparecido (se indica).

**Back**

| Test (001/002) | Qué se hace | Motivo |
| --- | --- | --- |
| `PruebasIT` (entera) | **Se retira**; sus casos pasan a `GuardadoConfiguracionIT` por el endpoint nuevo: 16 bloques y 10 vías sin monitor; bajar y subir sin huecos; 0 borra las de ese tipo; 50 sí y 51 no; negativo, ausente, 2.5 y "abc" → NUMERO_PRUEBAS_INVALIDO; los dos números fallan → los dos códigos (ahora con `campos`); otra organización → 404 | RF21: `PUT /{id}/pruebas` ya no existe |
| `PuntuacionesIT` (entera) | **Se retira**; pasan a `GuardadoConfiguracionIT`: puntos del San Granito guardados y visibles; siguen siendo 7 niveles con etiqueta y orden; más puntos al 2.º que al 1.º se acepta; negativo, nulo o no entero → PUNTOS_INVALIDOS sin guardar nada; etiqueta desconocida → NIVEL_PUNTUACION_DESCONOCIDO; sin puntos → PUNTOS_INVALIDOS; otra organización → 404. `aceptaUnSubconjuntoYDejaElRestoIgual` **se sustituye** por "falta un nivel → PUNTOS_INVALIDOS" | RF21; RF11 "Datos obligatorios" exige los 7 niveles |
| `CompeticionIT`: `otraOrganizacionRecibe404EnGetYPut`, `actualizarCambiaNombreFechaYModalidad`, `editarEnInscripcionAbiertaEstaPermitido`, `modalidadDistintaDeUnoODosEsInvalida`, `actualizarValidaNombreYFechaComoCrear`, `renombrarAOtraExistenteDaDuplicadaPeroConservarElPropioNombreNo`, `enCursoYFinalizadaBloqueanElPutAunqueLosDatosSeanInvalidos` | **Se reescriben** contra `PUT /{id}/configuracion` (y `/borrador` donde aplique) con el cuerpo completo y la versión. `actualizarValidaNombreYFecha…` pasa a esperar los códigos con `campos`; `renombrar…` sigue esperando COMPETICION_DUPLICADA (ahora 409 con `campos`) y permite conservar el propio nombre | RF11, RF21 |
| `CompeticionIT` (resto) | Sin cambios (crear, listar, obtener, 404, bloqueo pesimista). Se **añaden** los casos de FECHA_EVENTO_PASADA en `FechaEventoIT` | - |
| `EstadosIT`: `inscripcionAbierta(...)` (ayuda), `sinCategoriasNiPruebas…`, `sinCategoriasPeroConPruebas…` | La ayuda prepara con `POST /abrir-inscripcion` (cuerpo completo) en vez de `/pruebas` + `/puntuaciones` + `/estado` | RF21 |
| `EstadosIT`: `abrirLaInscripcionNoExigeNadaDeLaConfiguracion` | **Se reescribe**: `/abrir-inscripcion` con 0 bloques, 0 vías, puntos a 0 y sin categorías → 200 INSCRIPCION_ABIERTA; y `POST /estado` con INSCRIPCION_ABIERTA → 409 TRANSICION_NO_PERMITIDA y sigue en BORRADOR | RF12, RF21 |
| `EstadosIT`: `laSecuenciaCompleta…`, `retrocederOQuedarse…` | El primer paso se hace con `/abrir-inscripcion`; las demás comprobaciones no cambian | RF21 |
| `BloqueoIT` (preparación y los 5 casos) | Preparan con `/abrir-inscripcion`. `todasLasOperacionesDeConfiguracionDan409` prueba los tres guardados (`/borrador`, `/configuracion`, `/abrir-inscripcion`) y las categorías; `elBloqueoGanaAUnaEntradaInvalida` y `nadaCambiaEnLaBaseDeDatos` con cuerpos inválidos o con versión vieja; `enInscripcionAbiertaLaConfiguracionSigueEditable` con `/configuracion` | RF11, RF12, RF21 |
| `ConcurrenciaIT` | Preparación con `ConfiguracionService.guardar(…, BORRADOR, …)`. Los tres casos "cambio de puntos / de número de pruebas / de datos mientras empieza" pasan a usar `guardar(…, EDICION, …)` con la versión leída antes (siguen esperando CONFIGURACION_BLOQUEADA y nada cambia). `empezarEsperaAUnCambioDePuntos…` pasa a INSCRIPCION_ABIERTA con `datos.ponerEstado` | RF11, RF21 |
| `InscripcionConcurrenciaIT`: `pasarAIndividual()` | Usa `configuracionService.guardar(…, EDICION, …)` con todos los datos y la versión actual; los dos casos siguen esperando lo mismo | RF11 |
| `EfectoInscripcionIT`: `cambiarModalidad(...)`; `UnirseIT` (ayuda de la línea 341) | Usan `PUT /{id}/configuracion` con todos los datos y la versión (`ClienteApi.version`) | RF11, RF21 |
| `MigracionesIT`, `MigracionInscripcionIT` | Sin cambios (`volverAMigrar…` sigue valiendo con V4). La columna nueva se prueba en `MigracionVersionIT` | - |

**Front**

| Test (001/002) | Qué se hace | Motivo |
| --- | --- | --- |
| `configuracion.component.spec.ts` (4 casos) | **Se retira** con el componente. Sus casos pasan a `competicion.component.spec`: EN_CURSO con aviso y "Finalizar"; FINALIZADA sin "Finalizar"; el enlace a "Parellas" se sustituye por "no hay enlace ni botón Parellas y la lista está integrada"; BORRADOR editable | RF16 sustituye a RF35 (001); RF18 |
| `estado.component.spec.ts` | **Se retira** con `EstadoComponent`. "Muestra todos los códigos de RF20" y la confirmación de Empezar/Finalizar (abrir diálogo sin enviar, cancelar, confirmar envía) pasan a `competicion.component.spec`. "Abrir inscrición envía directamente" se sustituye por los tests de "Abrir inscricións" | RF12, RF21 |
| `pruebas-puntos.component.spec.ts` | **Se retira**; sus 4 casos pasan a `formulario-configuracion.component.spec` (7 niveles traducidos; tras un error se conserva lo escrito y salen los errores; con respuesta correcta se usa el detalle nuevo) | RF11 (guardado único) |
| `categorias.component.spec.ts` | Se adaptan los 5 primeros a la ruta nueva del archivo; "en solo lectura los botones y el campo están desactivados" **se retira** (las categorías ya no se muestran en EN_CURSO ni FINALIZADA) y se añade "CONFIGURACION_BLOQUEADA y COMPETICION_NO_ENCONTRADA se emiten en `rechazado` y no se pintan" | RF16, RF13 |
| `parejas.component.spec.ts` | Se adaptan a los inputs nuevos. "La cabecera muestra estado y total" → "muestra el total y no repite nombre ni estado". **Se retiran** "tiene un enlace para volver a la competición" y "en BORRADOR lleva a la configuración" (los sustituyen la redirección de `competicion.routes.spec` y "en BORRADOR no hay lista" de `competicion.component.spec`). Se añade "COMPETICION_NO_ENCONTRADA emite `competicionNoEncontrada`" y "al cambiar `estado` a FINALIZADA vuelve a cargar y queda en solo lectura" | RF18 |
| `entrada.component.spec.ts` | Sin cambios (compara con `GL['sesion.non_valida']`, que cambia de texto pero no de clave) | - |

## 5. Riesgos y notas

- **Fechas fijas en tests antiguos**: a partir del 20/06/2027, crear por la API con `2027-06-19` dará FECHA_EVENTO_PASADA y fallarán tests de la 001 y la 002 que la usan (`ClienteApi.crearCompeticion`, `CompeticionIT`). No afecta a esta spec; conviene moverlos a una fecha relativa (`LocalDate.now(Madrid).plusYears(1)`) en una tarea de mantenimiento antes del piloto.
- **Front y back entre T1 y T3**: tras T1 el front de la 001 llama a endpoints retirados; la aplicación no se puede usar de punta a punta hasta T3. Se prueba con Swagger.
- **Cifras del diálogo**: son las de la última carga de la lista (PQ3-a); el caso límite "1 equipo → se eliminan 2" es el comportamiento esperado.

## 6. Cobertura de los RF

| RF | Dónde | Tarea |
| --- | --- | --- |
| RF1 | `CompeticionService.eliminar`, repositorios `borrarDeCompeticion` (T2); quitar de la lista (T4) | T2, T4 |
| RF2 | COMPETICION_NO_ELIMINABLE (T2); sin botón en EN_CURSO (T4) | T2, T4 |
| RF3 | cifras en `CompeticionResumenDto` (T2); `DialogoEliminarCompeticionComponent` (T4) | T2, T4 |
| RF4 | `SecurityConfig` + orden en `eliminar` | T2 |
| RF5 | bloqueo en `eliminar`; `EliminacionConcurrenciaIT` | T2 |
| RF6 | lista: botón, quitar, recargar | T4 |
| RF7, RF8 | `CalendarioMadrid`, `crear`, `ConfiguracionService.validar` | T1 |
| RF9 | `hoyEnMadrid` en el formulario (T3) y al crear (T4) | T3, T4 |
| RF10 | `CompeticionComponent` en BORRADOR, `FormularioConfiguracionComponent` | T3 |
| RF11 | `ConfiguracionService.guardar`, `LectorConfiguracion`, `ErroresDatos` (T1); formulario y errores por campo (T3) | T1, T3 |
| RF12 | modo ABRIR_INSCRIPCION (T1); "Abrir inscricións" (T3) | T1, T3 |
| RF13 | `clasificarRechazo`, `recargar`, `noEncontrada`, `AvisoService` (T3); aviso en la lista (T3) | T3 |
| RF14 | `volver()`, `haiCambios` | T3 |
| RF15 | vista INSCRIPCION_ABIERTA, edición, Cancelar | T3 |
| RF16 | vista EN_CURSO / FINALIZADA | T3 |
| RF17 | `ResumenConfiguracionComponent`, `fecha-madrid.ts` | T3 |
| RF18 | `ParejasComponent` integrada, `redirigirParellas` | T3 |
| RF19 | `gl.ts` | T3, T4 |
| RF20 | V4, `Competicion.version`, D1 (T1); envío de la versión y uso de la nueva (T3) | T1, T3 |
| RF21 | endpoints retirados, TRANSICION_NO_PERMITIDA en `/estado` | T1 |
| RF22 | texto `sesion.non_valida` | T4 |

## 7. Memoria y modelo

Esta spec no toca la memoria ni el modelo. Lo que hay que revisar al cerrarla está en "Impacto en la memoria y en el modelo" de `spec.md` y se resume como nota final en `tasks.md`.
