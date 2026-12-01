# Plan - 004-modalidade-e-niveis

Spec: `specs/004-modalidade-e-niveis/spec.md` (aprobada). Este plan dice CÓMO se implementa; no cambia ningún requisito.

Parte del código de la 001, la 002 y la 003 y sigue sus patrones: capas por paquete, DTO como `record`, sin Lombok ni `@OneToMany`, `AccesoCompeticion` como punto único de carga y bloqueo (`SELECT ... FOR UPDATE`), guardado único con `ConfiguracionService.guardar` + `LectorConfiguracion` + `ErroresDatos`, `saveAndFlush`, `NegocioException` con códigos estables; en el front, componentes *standalone* con signals, contenedor + hijos de presentación, todos los textos en `gl.ts`. Sin Testcontainers, k6 ni GitHub Actions.

## 0. Decisiones que Jorge debería conocer

No hay preguntas abiertas de requisitos. Estas decisiones de plan se pueden cambiar antes de empezar T1 si Jorge prefiere la alternativa:

- **D1 (claves de los niveles)**: `BLOQUE_INTENTO_1` … `BLOQUE_INTENTO_5`, `VIA_ZONA_1` … `VIA_ZONA_5` y `VIA_SIN_ZONA`. La migración V5 solo renombra `BLOQUE_INTENTO_3_O_MAS` → `BLOQUE_INTENTO_3`; el resto de claves de las competiciones existentes ya siguen la identidad de RF15.
- **D2 (comprobaciones nuevas en PUNTUACION)**: V5 añade `ck_puntuacion_etiqueta` (solo las 11 claves) y `ck_puntuacion_orden` (1 a 6). Hay que anotarlas en el anexo I (nota final de `tasks.md`). Alternativa: no añadirlas (menos que anotar, pero sin red si el código guarda una clave mala).
- **D8 ("Editar competición" vuelve a leer la competición)**: para decidir el selector de modalidad (RF14) con datos del servidor, al pulsar "Editar competición" el cliente hace `GET /api/competiciones/{id}` y abre el formulario con lo que llega (incluido `hayInscripciones`).
- **D10 (formulario sin `<form>` exterior)**: para meter las categorías dentro del formulario (RF3, RF4) sin anidar formularios HTML, el contenedor exterior del formulario de configuración pasa de `<form>` a `<section [formGroup]>`.
- **Texto "Sen zona"**: el nivel `VIA_SIN_ZONA` pasa a llamarse "Sen zona" (hoy "Intentada, sen zona"), como en la spec.

## 1. Decisiones técnicas

- **D1. Claves e identidad de los niveles (RF15, RF16).**
  - `NivelPuntuacion` deja de ser "los 7 niveles fijos" y pasa a ser el **catálogo de los 11 niveles posibles**: `BLOQUE_INTENTO_1..5` (tipo BLOQUE, posición 1..5), `VIA_ZONA_1..5` (tipo VIA, posición 1..5) y `VIA_SIN_ZONA` (tipo VIA, posición 0 = "Sen zona"). La clave es la identidad: el intento k es siempre `BLOQUE_INTENTO_k`, sea o no el último; "ou máis" no está en la clave (lo pone el cliente al nombrar el intento N.º).
  - El **número de niveles no se guarda**: es el número de filas de cada tipo (`numIntentos` = filas BLOQUE; `numZonas` = filas VIA − 1).
  - **`orden`** guardado = posición en pantalla: intento k → k; zona k → k; "Sen zona" → M + 1. Se recalcula en cada guardado (al pasar de 3 a 5 zonas, "Sen zona" pasa de orden 4 a 6). Así `findByCompeticionIdOrderByTipoPruebaAscOrdenAsc` sigue devolviendo los niveles en el orden de pantalla.
  - **Competiciones existentes**: tienen `BLOQUE_INTENTO_1`, `BLOQUE_INTENTO_2`, `BLOQUE_INTENTO_3_O_MAS`, `VIA_ZONA_1..3`, `VIA_SIN_ZONA` (orden 4). V5 renombra la tercera a `BLOQUE_INTENTO_3`; puntos y órdenes no cambian (siguen siendo 3 + 3 con los mismos puntos y el mismo significado: el 3.º intento es el último, "3.º intento ou máis").
  - Alternativa descartada: guardar `numIntentos` / `numZonas` en COMPETICION. La spec no admite columnas nuevas y el número ya se deduce de las filas.
  - Alternativa descartada: sustituir el enum por un `record NivelPuntuacion(tipo, k)` que se analiza a partir del texto. El enum da la lista cerrada de claves (la misma que la CHECK de D2) y se prueba entero en un test unitario.
- **D2. Migración `V5__niveles_configurables.sql`** (siguiente versión libre; existen V1 a V4): renombra la clave y añade dos CHECK (contenido en 2.1). No crea tablas ni columnas.
- **D3. Guardado de los niveles (RF18, RF19).**
  - El cuerpo de los tres guardados gana `numIntentos` y `numZonas` (enteros JSON); `LectorConfiguracion` los lee con `entero()` como el resto (tipo malo = ausente = NUMERO_NIVELES_INVALIDO).
  - Campos nuevos en `ErroresDatos`: `numIntentos` y `numZonas`. Orden fijo de la respuesta: `nombre`, `fechaEvento`, `personasPorEquipo`, `numBloques`, `numVias`, `numIntentos`, `numZonas`, `puntos`. Así se indica a qué dato corresponde cada NUMERO_NIVELES_INVALIDO (`campos.numIntentos`, `campos.numZonas`) y el código sale una sola vez en `codigos` aunque fallen los dos.
  - Validación de los puntos (campo `puntos`, un solo código, NIVEL_PUNTUACION_DESCONOCIDO antes que PUNTOS_INVALIDOS, como en la 003):
    1. Tipos con número válido (1 a 5). Si ninguno lo es, no se mira `puntos`.
    2. Mapa `puntos` ausente o que no es un objeto → PUNTOS_INVALIDOS.
    3. Cada clave recibida: si no es ninguna de las 11 → NIVEL_PUNTUACION_DESCONOCIDO; si es de un tipo con número inválido → se ignora; si es un intento o una zona de posición mayor que N o M → NIVEL_PUNTUACION_DESCONOCIDO.
    4. Cada nivel esperado (`NivelPuntuacion.activos(tipo, n)` de los tipos válidos): falta, es null o < 0 → PUNTOS_INVALIDOS.
  - Aplicar (con la fila bloqueada, después del `saveAndFlush` de la competición): se leen las filas actuales; se **borran** las que no están entre los niveles esperados; se **actualizan** puntos y `orden` de las que siguen (emparejadas por clave = identidad, RF18); se **crean** las que faltan con los puntos enviados. `puntuaciones.flush()`. Como la clave es la identidad, al subir de 3 a 5 el `BLOQUE_INTENTO_3` conserva su fila y al cambiar de zonas `VIA_SIN_ZONA` se empareja consigo misma.
  - RF19 sale solo: el guardado ya da CONFIGURACION_BLOQUEADA en EN_CURSO/FINALIZADA y COMPETICION_MODIFICADA con versión vieja antes de validar nada, y sube la versión una vez.
- **D4. Detalle de la competición.** `CompeticionDetalleDto` gana `int numIntentos`, `int numZonas` (D1) y `boolean hayInscripciones` (`equipos.existsByCompeticionId`, para el selector de modalidad, RF14). `numZonas = max(0, filasVia − 1)` (las competiciones de test creadas por repositorio no tienen filas: 0 y 0).
- **D5. SIN_CATEGORIAS en "Abrir inscricións" (RF1, RF2).** En `ConfiguracionService.validar`, solo en modo ABRIR_INSCRIPCION: `categorias.countByCompeticionId(id) == 0` → `errores.anadirGeneral(SIN_CATEGORIAS)`. Va junto a los códigos de los datos, **sin campo** (no aparece en `campos`) y después de ellos en `codigos`. Como `guardar` ya tiene la fila bloqueada y `CategoriaService` bloquea la misma fila, la apertura y la eliminación de la última categoría se ejecutan de una en una (RF1). `ErroresDatos`: SIN_CATEGORIAS se suma al conjunto de conflictos (409 si todos los códigos son conflictos).
- **D6. ULTIMA_CATEGORIA (RF4).** `CategoriaService.eliminar`, tras CATEGORIA_CON_EQUIPOS: si el estado es INSCRIPCION_ABIERTA y `categorias.countByCompeticionId(compId) == 1` → 409 ULTIMA_CATEGORIA. El bloqueo de la fila (`cargarEditable`) ya serializa dos eliminaciones simultáneas: la segunda cuenta 1 y se rechaza.
- **D7. MODALIDAD_CON_EQUIPOS ampliado (RF14).** En `ConfiguracionService.validar`: si la modalidad es válida, **distinta** de `c.getPersonasPorEquipo()` y `equipos.existsByCompeticionId(id)` → MODALIDAD_CON_EQUIPOS (en los dos sentidos). Se retira `ParticipanteRepository.hayEquipoConVarios` (queda sin uso). Concurrencia: `InscripcionService.crearEquipo` ya bloquea la misma fila.
- **D8. Selector de modalidad en el cliente (RF14).** El formulario lo desactiva si `modo === 'edicion' && detalle().hayInscripciones`, con el aviso `config.modalidade.bloqueada`. Para que tras eliminar todas las inscripciones el selector aparezca activo al volver a "Editar competición", `CompeticionComponent.editar()` hace `GET /api/competiciones/{id}` y abre el formulario con el detalle recibido. Alternativa descartada: que `ParejasComponent` avise al contenedor del total con un `output`: no ve las altas de otro organizador y la spec pide decidirlo "con los datos del servidor al abrir".
- **D9. Modalidad individual en el servidor (RF6, RF8, RF10, RF12, RF13).** Se decide siempre con `competicion.personasPorEquipo == 1` en el momento de la petición (ya bloqueada).
  - **Alta**: sin cambios (`crearEquipo` ya aplica RF1-RF4 y RF7 de la 002).
  - **"Editar" de la inscripción**: `EquipoRequest` gana `tallaCamiseta` (opcional). En individual, `editarEquipo` aplica nombre y categoría al equipo y, si hay participante, el mismo nombre y la talla al participante, todo en la misma transacción. Orden: competición (404) → equipo (404) → INSCRIPCION_CERRADA → nombre (NOMBRE_EQUIPO_VACIO / NOMBRE_EQUIPO_DEMASIADO_LARGO) → CATEGORIA_NO_ENCONTRADA → TALLA_INVALIDA → PARTICIPANTE_PENDIENTE (sin participante y talla no vacía) → EQUIPO_DUPLICADO. Con participante, talla null o "" = sin talla (el cliente siempre envía el campo; una petición sin él deja la talla vacía, como "dejarla vacía" de RF8). En parejas, `tallaCamiseta` se ignora y todo sigue como en la 002.
  - **ACCION_NO_PERMITIDA_INDIVIDUAL** (409): `editarParticipante` y `eliminarParticipante`, en individual, después de competición → equipo → participante → INSCRIPCION_CERRADA y antes de leer el cuerpo (como en el orden de la 002). `restablecerPin` no cambia.
  - **Eliminar**: `eliminarEquipo` ya borra equipo y participante (sin cambios).
  - **"Entrar"** (`EntradaService.unirse`): en individual no se valida ni se usa `req.nombre()`: el participante se crea con `e.getNombre()`. EQUIPO_COMPLETO sigue como está (1 plaza). La talla y el PIN se validan igual.
  - **Bienvenida** (`ParticipanteService.corregirDatos`): en individual se ignora `req.nombre()` (ni se valida) y solo se aplica la talla.
  - **DTO**: `EquipoPublicoDto`, `BienvenidaDto` y `CompeticionResumenDto` ganan `int personasPorEquipo` (el cliente decide los textos en cuanto conoce la competición). `ListaEquiposDto` ya lo lleva.
- **D10. Categorías dentro del formulario (RF3, RF4).** `FormularioConfiguracionComponent` proyecta las categorías con `<ng-content select="[categorias]" />` entre los puntos y los botones, y el contenedor pone ahí `<app-categorias categorias ...>`. Como `CategoriasComponent` tiene sus propios `<form>`, el elemento exterior del formulario pasa de `<form [formGroup]>` a `<section class="tarjeta" [formGroup]>` (los botones ya son `type="button"` con `(click)`, no necesitan *submit*). El aviso de "sin categorías" y el botón desactivado dependen de `detalle().categorias.length` (las operaciones de categorías hacen `detalle.set` con la misma versión, así que el formulario no se pisa, D9 de la 003).
- **D11. Niveles en el formulario y puntos recordados (RF17).**
  - El subgrupo `puntos` tiene **siempre los 11 controles**; solo se pintan los visibles según `numIntentos` y `numZonas` (dos `<select>` 1..5). Un nivel oculto conserva su valor en su control: eso es "recordar".
  - El `effect` de relleno (clave = valores guardados + versión + `reinicio`, D9 de la 003) hace `form.reset` con los 11 valores: los guardados y **0** en los que no existen. Con eso salen solas las reglas de RF17: guardado aceptado (cambia la versión) o "Cancelar" / recarga (sube `reinicio`) → los ocultos vuelven a 0; error de datos (no cambia `detalle`) → se conservan.
  - `valores()` envía `numIntentos`, `numZonas` y en `puntos` **solo** las claves visibles.
  - `haiCambios` compara `numIntentos`, `numZonas` y los puntos de las claves visibles con los números del formulario (los ocultos no cuentan).
- **D12. Nombres de los niveles en el cliente (RF15, RF21, RF22).** `nombreNivel(etiqueta, numIntentos, t)` en `niveles.ts`: `BLOQUE_INTENTO_k` → `nivel.bloque.unico` si N == 1 (cambio del 13/11/2026, D15), `nivel.bloque.ultimo` si k == N, si no `nivel.bloque.intento`; `VIA_ZONA_k` → `nivel.via.zona`; `VIA_SIN_ZONA` → `nivel.via.sen_zona`. Se retiran las 7 claves `nivel.<ETIQUETA>`.
- **D13. Textos individuales (RF5, RF9, RF22).**
  - **Errores**: `TraduccionService.traducirError(codigo, params?, individual = false)` busca primero `erro.individual.<CODIGO>` si `individual` es true y, si no existe, `erro.<CODIGO>`. `MensajesErrorComponent` gana `individual = input(false)`. Cada pantalla le pasa si la competición es individual.
  - **Pantalla del organizador**: en `ParejasComponent`, `individual = computed(() => lista()?.personasPorEquipo === 1)` y `clave(base)` devuelve `individual.<base>` o `parellas.<base>`; la tabla individual es un bloque `@if` propio (columnas distintas, sin fila de personas).
  - Alternativa descartada: un componente nuevo para la lista individual. Duplicaría toda la lógica de acciones, confirmaciones y errores que ya tiene `ParejasComponent` (y sus tests).
- **D15. Cambio del 13/11/2026: nombre con 1 intento y ayuda del selector (RF15, RF17, RF21, RF22).** Solo front; el servidor, las claves (`BLOQUE_INTENTO_1`) y los datos no cambian.
  - `nombreNivel`: si `numIntentos === 1` y la clave es un intento, devuelve `t('nivel.bloque.unico')` ("Top (calquera intento)"); se comprueba **antes** de `k === numIntentos`. Como el formulario (`nombre(e)`) y el resumen (`textoPuntos`) ya pasan por `nombreNivel`, los dos cambian a la vez sin tocar sus plantillas.
  - Ayuda fija bajo el `<select id="f-intentos">`: `<p class="axuda" id="axuda-intentos" data-axuda="intentos">{{ 'config.niveis.intentos.axuda' | t }}</p>`, con `aria-describedby="axuda-intentos"` en el `<select>`. Siempre visible (no depende de `nIntentos()`, del modo ni de que el selector esté desactivado). Va antes del posible `mensaje('numIntentos')`.
  - Alternativa descartada: un nivel nuevo "Só ao primeiro intento" o una opción "Top ao primeiro" en el selector. Cambiaría las claves, la CHECK de V5 y el servidor; con 2 intentos y 0 puntos al segundo se consigue lo mismo.
  - Alternativa descartada: mostrar la ayuda solo con 1 intento. Jorge la quiere siempre.
- **D14. Cliente del participante en individual (RF10 a RF12, RF23).** La modalidad llega en `EquipoPublicoDto.personasPorEquipo` (tras el código) y en `BienvenidaDto.personasPorEquipo`. `opcionesEquipo` no cambia: con 1 plaza ya da "unirse" si nadie ha entrado, "xaEstou" si ya entró y solo "continuar" con su propio código; solo cambian los textos y los formularios. La sesión guardada gana `competicionNombre` e `individual` (opcionales: las sesiones antiguas se completan en la siguiente carga con `actualizarDatos`).

## 2. Back

### 2.1 Migración Flyway `V5__niveles_configurables.sql`

```sql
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
```
El comentario de `etiqueta` en V1 ("nombre del NivelPuntuacion") sigue siendo cierto.

### 2.2 Entidades y repositorios

- **`NivelPuntuacion`** (reescrito, D1):
  - 11 valores con `(TipoPrueba tipo, int posicion)`; `VIA_SIN_ZONA` con posición 0.
  - `public static final int MIN_NIVELES = 1, MAX_NIVELES = 5, NIVELES_POR_DEFECTO = 3;`
  - `TipoPrueba getTipo()`, `int getPosicion()`, `boolean esSinZona()`.
  - `static Optional<NivelPuntuacion> desde(String clave)` (sin excepción; `"BLOQUE_INTENTO_3_O_MAS"` → vacío).
  - `static List<NivelPuntuacion> activos(TipoPrueba tipo, int n)`: BLOQUE → intentos 1..n; VIA → zonas 1..n y al final `VIA_SIN_ZONA`.
  - `int orden(int n)`: posición; para `VIA_SIN_ZONA`, `n + 1`.
  - `boolean existeCon(int n)`: `esSinZona() || posicion <= n`.
- **`Puntuacion`**: constructor `Puntuacion(Competicion c, NivelPuntuacion nivel, int puntos, int orden)` (sustituye al de 3 argumentos); `setOrden(int)`; `Optional<NivelPuntuacion> getNivel()` (`NivelPuntuacion.desde(etiqueta)`). Comentario de `etiqueta`: "clave de un NivelPuntuacion (identidad del nivel, D1 de la 004)".
- **`EquipoRepository`**: `boolean existsByCompeticionId(Long competicionId)`.
- **`ParticipanteRepository`**: se quita `hayEquipoConVarios` (D7).
- **`CategoriaRepository`**: `countByCompeticionId` ya existe (lo usa `CompeticionService`).

### 2.3 DTO, errores y lector

| Pieza | Cambio |
| --- | --- |
| `ConfiguracionRequest` | `(String nombre, String fechaEvento, Integer personasPorEquipo, Integer numBloques, Integer numVias, Integer numIntentos, Integer numZonas, Map<String,Integer> puntos, long version)` |
| `LectorConfiguracion.leer` | + `entero(cuerpo.get("numIntentos"))`, `entero(cuerpo.get("numZonas"))` |
| `CompeticionDetalleDto` | + `int numIntentos`, `int numZonas` (después de `numVias`) y `boolean hayInscripciones` (al final) (D4) |
| `CompeticionResumenDto` | + `int personasPorEquipo` (después de `estado`) |
| `EquipoPublicoDto` | + `int personasPorEquipo` (al final) |
| `BienvenidaDto` | + `int personasPorEquipo` (al final) |
| `EquipoRequest` | `(String nombre, Long categoriaId, String tallaCamiseta)` |
| `CodigoError` | + `NUMERO_NIVELES_INVALIDO`, `ULTIMA_CATEGORIA`, `ACCION_NO_PERMITIDA_INDIVIDUAL`, `PARTICIPANTE_PENDIENTE` (bloque "Spec 004") |

- **`ErroresDatos`**: constantes `INTENTOS = "numIntentos"`, `ZONAS = "numZonas"`; `ORDEN = List.of(NOMBRE, FECHA, MODALIDAD, BLOQUES, VIAS, INTENTOS, ZONAS, PUNTOS)`; `void anadirGeneral(String codigo)` (un `LinkedHashSet` aparte: van en `codigos` después de los de campo, sin entrada en `campos`); `CONFLICTOS` = COMPETICION_DUPLICADA, MODALIDAD_CON_EQUIPOS, SIN_CATEGORIAS. `lanzarSiHay()` también lanza si solo hay generales.
- Estados HTTP: NUMERO_NIVELES_INVALIDO 400 (vía `ErroresDatos`); ULTIMA_CATEGORIA, ACCION_NO_PERMITIDA_INDIVIDUAL y PARTICIPANTE_PENDIENTE 409.

Ejemplo de cuerpo de los tres guardados:
```json
{"nombre":"San Granito 2027","fechaEvento":"2027-06-13","personasPorEquipo":2,
 "numBloques":16,"numVias":10,"numIntentos":5,"numZonas":3,
 "puntos":{"BLOQUE_INTENTO_1":10,"BLOQUE_INTENTO_2":8,"BLOQUE_INTENTO_3":6,"BLOQUE_INTENTO_4":4,"BLOQUE_INTENTO_5":2,
           "VIA_ZONA_1":5,"VIA_ZONA_2":10,"VIA_ZONA_3":20,"VIA_SIN_ZONA":0},
 "version":3}
```

### 2.4 Endpoints

Ninguna ruta nueva ni retirada. Cambian cuerpos y respuestas:

| Método y ruta | Cambio | RF |
| --- | --- | --- |
| PUT `/api/competiciones/{id}/borrador`, PUT `/{id}/configuracion`, POST `/{id}/abrir-inscripcion` | cuerpo con `numIntentos`, `numZonas`; códigos NUMERO_NIVELES_INVALIDO; MODALIDAD_CON_EQUIPOS ampliado; SIN_CATEGORIAS solo en `/abrir-inscripcion`. Orden: 400 PETICION_INVALIDA → 404 → 409 CONFIGURACION_BLOQUEADA → 409 COMPETICION_NO_EN_BORRADOR / TRANSICION_NO_PERMITIDA → 409 COMPETICION_MODIFICADA → códigos de los datos y SIN_CATEGORIAS juntos | RF1, RF2, RF14, RF18, RF19 |
| GET `/api/competiciones`, GET `/{id}` y todas las respuestas de detalle | `personasPorEquipo` en el resumen; `numIntentos`, `numZonas`, `hayInscripciones` en el detalle | RF5, RF14, RF15 |
| DELETE `/api/competiciones/{id}/categorias/{catId}` | 409 ULTIMA_CATEGORIA (después de CATEGORIA_CON_EQUIPOS) | RF4 |
| PUT `/api/competiciones/{id}/equipos/{equipoId}` | `tallaCamiseta` opcional; en individual, nombre + categoría + talla todo o nada; 409 PARTICIPANTE_PENDIENTE | RF8 |
| PUT y DELETE `/api/competiciones/{id}/equipos/{equipoId}/participantes/{pid}` | en individual, 409 ACCION_NO_PERMITIDA_INDIVIDUAL | RF8 |
| POST `/api/entrada/consulta`, `/unirse`; GET y PUT `/api/participante/yo` | `personasPorEquipo` en la respuesta; en individual el nombre recibido se ignora | RF10, RF12, RF13 |

### 2.5 Lógica de negocio

**`ConfiguracionService`** (+ dependencias `CategoriaRepository`, `EquipoRepository`; se quita el uso de `ParticipanteRepository`):
- `guardar`: sin cambios en los pasos 1-4; el paso 5 llama a `validar(orgId, c, modo, req)`; el paso 6 sustituye `guardarPuntos` por `guardarNiveles(c, d.numIntentos(), d.numZonas(), d.puntos())` (D3).
- `DatosValidos` + `int numIntentos, int numZonas`; `puntos` pasa a `Map<NivelPuntuacion,Integer>` solo con los niveles esperados.
- `validar`:
  - modalidad: `modalidad == null || (modalidad != 1 && modalidad != 2)` → MODALIDAD_INVALIDA; si no, `modalidad != c.getPersonasPorEquipo() && equipos.existsByCompeticionId(c.getId())` → MODALIDAD_CON_EQUIPOS (D7);
  - `Integer nI = validarNumeroNiveles(req.numIntentos(), ErroresDatos.INTENTOS, errores)` y lo mismo con zonas (null, < 1 o > 5 → NUMERO_NIVELES_INVALIDO; devuelve el número válido o null);
  - `puntos = validarPuntos(req.puntos(), nI, nZ, errores)` (D3, pasos 1-4);
  - si `modo == ABRIR_INSCRIPCION && categorias.countByCompeticionId(c.getId()) == 0` → `errores.anadirGeneral(SIN_CATEGORIAS)` (D5);
  - `errores.lanzarSiHay()`.
- `private void guardarNiveles(Competicion c, int nI, int nZ, Map<NivelPuntuacion,Integer> puntos)`: lee las filas; `delete` de las que no tienen nivel o cuyo nivel no está en `puntos`; `setPuntos` + `setOrden(nivel.orden(n del tipo))` en las que siguen; `save(new Puntuacion(c, nivel, puntos, orden))` en las que faltan; `flush()` tras los borrados (para no chocar con `uk_puntuacion_competicion_etiqueta`) y al final.

**`CompeticionService.crear`**: crea `activos(BLOQUE, 3)` y `activos(VIA, 3)` a 0 con su orden (RF16). `comprobarRequisitosParaEmpezar` no cambia (ya mira todas las filas de cada tipo, RF20); solo se actualiza el comentario. `listar` pasa `c.getPersonasPorEquipo()`.

**`DetalleCompeticion`** (+ `EquipoRepository`): calcula `numIntentos` y `numZonas` a partir de la lista de puntuaciones ya leída y `hayInscripciones` con `existsByCompeticionId` (D4).

**`CategoriaService.eliminar`**: `Competicion c = cargarEditable(...)` → `buscar` → CATEGORIA_CON_EQUIPOS → `if (c.getEstado() == INSCRIPCION_ABIERTA && categorias.countByCompeticionId(competicionId) == 1)` 409 ULTIMA_CATEGORIA (D6) → `delete`.

**`InscripcionService`** (D9):
- `editarEquipo`, en el orden de D9: `cargarParaModificar` → `buscarEquipo` → `comprobarInscripcion` → `validarNombre` → `buscarCategoria` → si `individual(c)`: `Optional<Participante> p` (el único del equipo); `TallaCamiseta talla = DatosParticipante.validarTalla(req.tallaCamiseta())`; si `p` vacío y `talla != null` → 409 PARTICIPANTE_PENDIENTE → `comprobarDuplicado` → aplicar a equipo y, si hay `p`, `p.setNombre(nombre)`, `p.setTallaCamiseta(talla)`, `participantes.saveAndFlush(p)`. Devuelve el `EquipoDto` con sus participantes.
- `editarParticipante` y `eliminarParticipante`: tras `acceso.comprobarInscripcion(c)`, `if (individual(c))` 409 ACCION_NO_PERMITIDA_INDIVIDUAL.
- `private static boolean individual(Competicion c) { return c.getPersonasPorEquipo() == 1; }`.

**`EntradaService.unirse`**: `String nombre = individual ? e.getNombre() : DatosParticipante.validarNombre(req.nombre());` y la comprobación de nombre duplicado solo en parejas. `consultar` y `DatosParticipante.bienvenida` añaden `personasPorEquipo`.

**`ParticipanteService.corregirDatos`**: si la competición es individual, `nombre = p.getNombre()` (sin validar `req.nombre()`) y no se comprueba duplicado; la talla se valida y se aplica como hoy.

### 2.6 Controladores

Sin cambios de firma: `CompeticionController`, `CategoriaController`, `InscripcionController`, `EntradaController` y `ParticipanteController` ya pasan los cuerpos a los servicios.

## 3. Front

### 3.1 Estructura (`front/src/app`)

```
core/api/modelos.ts                          + numIntentos, numZonas, hayInscripciones en CompeticionDetalle;
                                             + personasPorEquipo en CompeticionResumen, EquipoPublicoDto, BienvenidaDto;
                                             + numIntentos, numZonas en ValoresConfiguracion; EquipoRequest.tallaCamiseta?;
                                             UnirseRequest.nombre: string | null
core/i18n/traduccion.service.ts              traducirError(codigo, params?, individual = false) (D13)
shared/mensajes-error.component.ts           + individual = input(false)
core/participante/sesion-participante.service.ts   + competicionNombre?, individual? en SesionParticipante (D14)
features/competiciones/competicion/niveles.ts            NUEVO (3.2)
features/competiciones/competicion/competicion.util.ts   valoresGardados, haiCambios, textoPuntos (3.2)
features/competiciones/competicion/formulario-configuracion.component.{ts,css}   (3.3)
features/competiciones/competicion/resumen-configuracion.component.ts            nombres generados (RF21)
features/competiciones/competicion/categorias.component.ts                       + input individual
features/competiciones/competicion/competicion.component.ts                      categorías dentro, editar() con GET, título (3.4)
features/competiciones/parejas/parejas.component.{ts,css}, alta-equipo.component.ts, parejas.util.ts   (3.5)
features/competiciones/dialogo-eliminar-competicion.component.ts                 cifras individuales (3.5)
features/participante/entrada.component.{ts,html}, unirse.component.ts, xa-estou.component.ts,
  bienvenida.component.ts, cabecera-participante.component.ts                    (3.6)
testing/datos-prueba.ts                      claves nuevas y campos nuevos; + detalleIndividual, listaIndividualPrueba
```

### 3.2 `niveles.ts` y `competicion.util.ts`

`niveles.ts`:
- `export const MAX_NIVELES = 5;` `export const OPCIONES_NIVELES = [1, 2, 3, 4, 5];`
- `etiquetasBloque(n: number): string[]` → `BLOQUE_INTENTO_1..n`; `etiquetasVia(m: number): string[]` → `VIA_ZONA_1..m`, `VIA_SIN_ZONA`; `TODAS_ETIQUETAS` (las 11, en ese orden).
- `nombreNivel(etiqueta: string, numIntentos: number, t: (clave: string, params?: ParamsTexto) => string): string` (D12). Ejemplos: `('BLOQUE_INTENTO_3', 3)` → "3.º intento ou máis"; `('BLOQUE_INTENTO_3', 5)` → "3.º intento"; `('BLOQUE_INTENTO_1', 1)` → "Top (calquera intento)" (cambio del 13/11/2026, D15; antes "1.º intento ou máis"); `('BLOQUE_INTENTO_1', 2)` → "1.º intento"; `('BLOQUE_INTENTO_2', 2)` → "2.º intento ou máis"; `('VIA_SIN_ZONA', …)` → "Sen zona".

`competicion.util.ts`:
- `ValoresFormulario` + `numIntentos: number | null`, `numZonas: number | null`.
- `valoresGardados(d)`: + `numIntentos`, `numZonas`; `puntos` con las 11 claves (las que no existen, 0) (D11).
- `haiCambios(f, d)`: compara también `numIntentos` y `numZonas`; los puntos solo en `[...etiquetasBloque(g.numIntentos), ...etiquetasVia(g.numZonas)]` (si los números son iguales a los guardados; si no, ya hay cambios).
- `textoPuntos(niveles, numIntentos, t)`: usa `nombreNivel` (RF21).

### 3.3 `FormularioConfiguracionComponent` (RF3, RF4, RF14, RF17)

- Elemento exterior `<section class="tarjeta" [formGroup]="form">` (D10).
- Controles nuevos: `numIntentos`, `numZonas` (`FormControl<number | null>(3)`); `puntos` con `TODAS_ETIQUETAS`.
- Signals `nIntentos` / `nZonas` alimentadas por `valueChanges` de esos controles (`takeUntilDestroyed`), y `visiblesBloque = computed(() => etiquetasBloque(nIntentos()))`, `visiblesVia = computed(() => etiquetasVia(nZonas()))`.
- Plantilla del apartado de puntos: junto a "Bloques: puntos…", `<label for="f-intentos">{{ 'config.niveis.intentos' | t }}</label><select id="f-intentos" formControlName="numIntentos">` con `OPCIONES_NIVELES` (`[ngValue]`); igual "Zonas por vía" (`f-zonas`); cada uno con su `mensaje('numIntentos')` / `mensaje('numZonas')`; bajo "Intentos que puntúan", la ayuda fija `config.niveis.intentos.axuda` (D15, T7). Los campos de puntos con `@for (e of visiblesBloque(); track e)` y etiqueta `nombre(e)` (= `nombreNivel(e, nIntentos(), t)`).
- Después de los puntos y antes de los botones: `<ng-content select="[categorias]" />` y, solo en `modo === 'borrador'` y con `detalle().categorias.length === 0`, `<p class="aviso" data-aviso="sen-categorias">{{ 'config.categorias.aviso' | t }}</p>`.
- "Abrir inscricións": `[disabled]="enviando() || sinCategorias()"` con `sinCategorias = computed(() => detalle().categorias.length === 0)`. "Gardar borrador" sin cambios.
- Modalidad: `modalidadeBloqueada = computed(() => modo() === 'edicion' && detalle().hayInscripciones)`; un `effect` hace `disable()` / `enable()` del control (`emitEvent: false`); debajo, si está bloqueada, `<p class="aviso">{{ 'config.modalidade.bloqueada' | t }}</p>`. `valores()` usa `getRawValue()`, así que se envía la modalidad actual.
- `valores()`: + `numIntentos`, `numZonas`; `puntos` solo con las claves visibles (D11).

### 3.4 `CompeticionComponent`

- BORRADOR y edición: `<app-formulario-configuracion ...><app-categorias categorias [detalle]="d" [individual]="individual()" (actualizado)=... (rechazado)=... /></app-formulario-configuracion>` (las categorías dejan de ir debajo del formulario).
- `individual = computed(() => this.detalle()?.personasPorEquipo === 1)`; título de la lista: `individual() ? 'competicion.participantes' : 'competicion.parellas'`.
- `editar()`: `enviando` a true, `servicio.obtener(id)` → `detalle.set(d)`; si `d.estado === 'INSCRIPCION_ABIERTA'`, `editando.set(true)`; error → `reaccionar(codigos, () => this.codigos.set(codigos))` (D8).
- ULTIMA_CATEGORIA y CATEGORIA_CON_EQUIPOS son "datos" para `clasificarRechazo`: los pinta `CategoriasComponent` (sin cambios de lógica).

### 3.5 Organizador en individual (RF5 a RF9)

- **`parejas.util.ts`**: `totalIndividual(t, inscritas, entraron)` → "12 participantes · 9 entraron" (singulares `individual.participante_un` / `individual.participantes_n`, `individual.entrou_un` / `individual.entraron_n`); `entrou(e: EquipoDto) = e.participantes.length > 0`; `tallaIndividual(e)` → talla o "—"; `textoCompartir(t, clave, competicion, nombre, codigo)` (la clave elige `parellas.whatsapp` o `individual.whatsapp`).
- **`ParejasComponent`**:
  - `individual`, `clave(base)` (D13); cabecera: en individual `totalIndividual(...)` con `entraron = equipos.filter(entrou).length`; el resto (`filtro`, `baleira`, `sen_resultados`, `pechada`, `creado`) con `clave(...)`.
  - Tabla individual (`@if (individual())`): columnas `individual.col.nome`, `col.categoria`, `col.codigo`, `col.talla`, `col.estado` y, si no es solo lectura, `col.accions`. Estado: `individual.estado.entrou` / `individual.estado.pendente`. Acciones: Copiar, WhatsApp, Cambiar código, Editar, Restablecer PIN (solo `@if (entrou(e))`, con el `id` de `e.participantes[0]`) y Eliminar (= `eliminarEquipo`). Sin fila de personas.
  - Edición individual: `formEquipo` + control `talla`; el `<select>` de talla solo `@if (entrou(e))`; `guardarEquipo` envía `tallaCamiseta: talla || null` solo en individual con participante (si no, sin el campo).
  - Confirmaciones en individual: `confirmar.individual.cambiar_codigo` y `confirmar.individual.eliminar` (con `{nome}`); restablecer PIN con la de siempre.
  - `<app-mensajes-error [individual]="individual()">` en `codigosCarga` y `codigosAccion`.
- **`AltaEquipoComponent`**: + `individual = input(false)`: textos `individual.alta.*` y errores con `[individual]`.
- **`CategoriasComponent`**: + `individual = input(false)` → `<app-mensajes-error [individual]>` (CATEGORIA_CON_EQUIPOS "…que ten participantes").
- **`DialogoEliminarCompeticionComponent`**: si `c.personasPorEquipo === 1`, `eliminar.cifras_individual` con `totalIndividual(t, totalEquipos, totalParticipantes)`; si no, como en la 003.

### 3.6 Participante (RF10 a RF13, RF23)

- **`EntradaComponent`**: `individual = computed(() => this.info()?.personasPorEquipo === 1)`. En `paso === 'equipo'` y en individual: `h1` con el nombre de la persona (`equipoNombre`), categoría, sin línea de integrantes ni plazas. `textoOpcion`: `unirse` → `entrada.individual.entrar`, `xaEstou` → `entrada.individual.xa_entrei`. `textoEstasComo` en individual siempre `entrada.estas_como` (sin equipo). `erroresTpl` con `[individual]="individual()"` (antes de conocer la modalidad `info` es null → textos neutros). `alUnirse` envía `nombre: null` en individual.
- **`UnirseComponent`**: + `individual = input(false)`: sin campo de nombre, título `entrada.individual.entrar`, privacidad `entrada.privacidade.individual`; `DatosUnirse.nombre: string | null`.
- **`XaEstouComponent`**: + `individual = input(false)`: sin lista de nombres (la única persona va preseleccionada, como ya hace `seleccionado`), título `entrada.individual.pin_titulo`.
- **`BienvenidaComponent`**: `individual = computed(() => datos()?.personasPorEquipo === 1)`: sin "Equipo" ni "Integrantes"; el nombre en solo lectura (`readonly`) con `benvida.nome_organizacion`; `corregirYo` envía el nombre actual (el servidor lo ignora) y la talla; errores con `[individual]`.
- **`SesionParticipanteService`**: `guardar` y `actualizarDatos` guardan `competicionNombre` y `individual = personasPorEquipo === 1`.
- **`CabeceraParticipanteComponent`**: `{{ s.nombre }} · {{ s.individual ? s.competicionNombre : s.equipoNombre }}` (RF11).
- **Textos neutros (RF23)**: solo cambian valores de claves existentes (`entrada.titulo`, `entrada.explicacion`, `entrada.codigo`, `entrada.buscar`, `sesion.non_valida`, `sesion.non_valida.boton`).

### 3.7 Textos (`gl.ts`)

Propuestas (Jorge las revisa en T4 a T6). Ningún literal en las plantillas.

- **Niveles** (se retiran `nivel.BLOQUE_*` y `nivel.VIA_*`): `nivel.bloque.intento` ("{n}.º intento"), `nivel.bloque.ultimo` ("{n}.º intento ou máis"), `nivel.bloque.unico` ("Top (calquera intento)", T7), `nivel.via.zona` ("Zona {n}"), `nivel.via.sen_zona` ("Sen zona").
- **Configuración**: `config.niveis.intentos` ("Intentos que puntúan"), `config.niveis.zonas` ("Zonas por vía"), `config.niveis.intentos.axuda` ("Para que só puntúe o top ao primeiro intento, elixe 2 e pon 0 puntos ao segundo.", T7), `config.categorias.aviso` ("Engade polo menos unha categoría para poder abrir as inscricións."), `config.modalidade.bloqueada` ("Non se pode cambiar a modalidade porque xa hai inscricións."), `competicion.participantes` ("Participantes").
- **Organizador individual**: `individual.participante_un` ("1 participante"), `individual.participantes_n` ("{n} participantes"), `individual.entrou_un` ("1 entrou"), `individual.entraron_n` ("{n} entraron"), `individual.filtro` ("Buscar persoa ou código"), `individual.baleira` ("Aínda non hai ningunha persoa inscrita."), `individual.sen_resultados` ("Ningunha persoa coincide coa busca."), `individual.pechada` ("A inscrición está pechada porque a competición rematou. Só podes consultar as persoas inscritas."), `individual.alta.titulo` ("Nova persoa"), `individual.alta.nome` ("Nome"), `individual.alta.categoria` ("Categoría"), `individual.alta.escolle`, `individual.alta.boton` ("Engadir"), `individual.alta.creando` ("Engadindo…"), `individual.creado` ("Engadiuse «{equipo}» · {codigo}"), `individual.col.nome` ("Nome"), `individual.col.categoria`, `individual.col.codigo`, `individual.col.talla` ("Talla camiseta"), `individual.col.estado` ("Estado"), `individual.col.accions`, `individual.estado.entrou` ("Entrou"), `individual.estado.pendente` ("Pendente"), `individual.talla` ("Talla"), `individual.whatsapp` ("Ola, {equipo}! Xa podes entrar en {competicion}. O teu código: {codigo}. Abre {ligazon} ou escribe o código en Klasifika e elixe «Entrar»."), `confirmar.individual.cambiar_codigo` ("O código anterior de «{equipo}» e as ligazóns e mensaxes xa enviados deixarán de servir. Se xa entrou, non perde a sesión. Seguro que queres cambialo?"), `confirmar.individual.eliminar` ("Vas eliminar a «{equipo}» da competición. O seu código deixará de servir e pecharase a súa sesión. Non se pode desfacer. Seguro que queres continuar?"), `eliminar.cifras_individual` ("Eliminaranse tamén {cifras}.").
- **Participante individual**: `entrada.individual.entrar` ("Entrar"), `entrada.individual.xa_entrei` ("Xa entrei antes"), `entrada.individual.pin_titulo` ("Escribe o teu PIN"), `entrada.privacidade.individual` ("{organizacion} trata o teu nome e a túa talla para xestionar a inscrición e os teus resultados. Eliminaranse 15 días despois de que remate a competición; os teus resultados consérvanse sen eles."), `benvida.nome_organizacion` ("Se o teu nome non está ben, avisa á organización.").
- **Neutros (RF23)**: `entrada.titulo` ("Entra na competición"), `entrada.explicacion` ("Escribe o teu código de inscrición. Non fai falta crear conta nin instalar nada."), `entrada.codigo` ("Código de inscrición"), `entrada.buscar` ("Buscar"), `sesion.non_valida` ("A túa sesión xa non é válida. Se segues participando, entra co teu código de inscrición e o teu PIN; se non funciona, fala coa organización."), `sesion.non_valida.boton` ("Escribir o código de inscrición").
- **Errores nuevos**: `erro.NUMERO_NIVELES_INVALIDO` ("O número de intentos ou de zonas debe estar entre 1 e 5."), `erro.ULTIMA_CATEGORIA` ("Coa inscrición aberta ten que quedar polo menos unha categoría."), `erro.ACCION_NO_PERMITIDA_INDIVIDUAL` ("Nunha competición individual, os datos da persoa cámbianse con «Editar» da inscrición."), `erro.PARTICIPANTE_PENDIENTE` ("Esta persoa aínda non entrou: a talla só se pode indicar despois de que entre."), `erro.MODALIDAD_CON_EQUIPOS` (nuevo texto: "Non se pode cambiar a modalidade porque xa hai inscricións.").
- **Errores en individual** (`erro.individual.*`, RF9): `NOMBRE_EQUIPO_VACIO` ("O nome non pode estar baleiro."), `NOMBRE_EQUIPO_DEMASIADO_LARGO` ("O nome é demasiado longo (máximo 50 caracteres)."), `EQUIPO_DUPLICADO` ("Xa hai unha persoa con ese nome nesta competición."), `EQUIPO_NO_ENCONTRADO` ("Esta persoa xa non está inscrita."), `PARTICIPANTE_NO_ENCONTRADO` ("Non se atopou a persoa."), `INSCRIPCION_CERRADA` ("A inscrición non está aberta: só se poden modificar participantes coa inscrición aberta ou coa competición en curso."), `CATEGORIA_CON_EQUIPOS` ("Non se pode eliminar unha categoría que ten participantes."), `EQUIPO_COMPLETO` ("Esta inscrición xa está en uso. Se é túa, usa «Xa entrei antes»."), `NOMBRE_PARTICIPANTE_DUPLICADO` ("Xa hai unha persoa con ese nome."). Los demás códigos de RF9 (CATEGORIA_NO_ENCONTRADA, TALLA_INVALIDA, SESION_NO_VALIDA, CODIGO_NO_VALIDO, ULTIMA_CATEGORIA, MODALIDAD_CON_EQUIPOS, ACCION_NO_PERMITIDA_INDIVIDUAL, PARTICIPANTE_PENDIENTE) ya no mencionan el equipo: usan su texto único.

## 4. Estrategia de tests

**Back** (`docker compose up -d` y `cd back && ./mvnw test`, contra `klasifika_test`; nada de Testcontainers). Primero el test, después el código.

- **Apoyo de test**:
  - `ClienteApi.config(...)` (7 argumentos) añade siempre `"numIntentos":3,"numZonas":3`; nuevo `configNiveles(nombre, fecha, personas, bloques, vias, Integer intentos, Integer zonas, puntosJson, version)` (null = se omite del JSON); `puntosCompletos(parcial)` usa las claves 3 + 3 nuevas y nuevo `puntosCompletos(parcial, intentos, zonas)`; `PUNTOS_SAN_GRANITO_MAPA` con `BLOQUE_INTENTO_3`; `static Map<String,Integer> puntosACero(int intentos, int zonas)` para los tests que construyen `ConfiguracionRequest` a mano; `editarEquipo(id, equipoId, nombre, categoriaId, talla)`.
  - `ClienteApi.abrirInscripcionCon(...)`: si la competición no tiene ninguna categoría, crea "Mixta" antes de abrir (RF1). Lo dice su comentario.
  - `DatosPrueba.ponerModalidad(Competicion, int)` (por repositorio, para preparar competiciones individuales con equipos ya dados de alta).
- **Unitarios**: `NivelPuntuacionTest` (reescrito), `LectorConfiguracionTest` y `ErroresDatosTest` (ampliados).
- **Integración** (nuevas): `MigracionNivelesIT`, `NivelesPuntuacionIT`, `CategoriasObligatoriasIT`, `ModalidadConInscripcionesIT`, `IndividualOrganizadorIT`, `IndividualParticipanteIT`; ampliadas: `ListadoCompeticionesIT`, `InscripcionConcurrenciaIT`, `GuardadoConcurrenciaIT`. Contenido en cada tarea.
- **`MigracionNivelesIT`**: con un `Flyway` propio (`Flyway.configure().configuration(flyway.getConfiguration()).target("4").load()`) limpia y migra hasta V4, inserta una competición con las 7 filas antiguas (10/8/5 y 5/10/20/0), migra hasta la última versión y comprueba las claves, puntos y órdenes; también que las CHECK rechazan `BLOQUE_INTENTO_6`, `BLOQUE_INTENTO_3_O_MAS` y `orden = 7`. Al terminar la base queda en la última versión (como hace `LimpiezaFlywayTest`).

**Front** (Vitest, `cd front && npm test`, con `HttpTestingController`, `provideRouter([])` y el polyfill de `<dialog>`): `niveles.spec` (nuevo), `competicion.util.spec`, `formulario-configuracion.component.spec`, `resumen-configuracion.component.spec`, `competicion.component.spec`, `categorias.component.spec`, `traduccion.service.spec`, `parejas.util.spec`, `parejas.component.spec`, `dialogo-eliminar-competicion.component.spec`, `entrada.component.spec`, `unirse.component.spec` (nuevo), `xa-estou.component.spec` (nuevo), `bienvenida.component.spec`, `cabecera-participante.component.spec`, `sesion-participante.service.spec`, `sesion-non-valida.component.spec`.

### 4.1 Tests existentes que cambian porque cambian requisitos

No se deja ningún test en rojo ni se borra ninguno sin motivo.

**Back**

| Test | Qué se hace | Motivo |
| --- | --- | --- |
| `NivelPuntuacionTest` | **Se reescribe**: 11 valores; `activos(BLOQUE,1)` = [INTENTO_1]; `activos(VIA,5)` = 5 zonas + SIN_ZONA; `VIA_SIN_ZONA.orden(1)` = 2 y `orden(5)` = 6; `desde("BLOQUE_INTENTO_3_O_MAS")` vacío | RF15 sustituye a RF30-RF32 de la 001 |
| `CompeticionIT` (línea 94: etiqueta `BLOQUE_INTENTO_3_O_MAS`) | Espera `BLOQUE_INTENTO_3` y además `numIntentos` 3 y `numZonas` 3 | RF16, D1 |
| `ConcurrenciaIT`, `EliminacionConcurrenciaIT`, `GuardadoConcurrenciaIT`, `InscripcionConcurrenciaIT`, `EstadosIT`, `GuardadoConfiguracionIT` (mapas con `BLOQUE_INTENTO_3_O_MAS` y `new ConfiguracionRequest(...)`) | Claves nuevas y los dos argumentos `numIntentos`, `numZonas` (3, 3) | D1, D3 |
| `GuardadoConfiguracionIT`: "cuerpo solo con la versión" | Ahora 7 campos en `campos` (+ `numIntentos`, `numZonas` con NUMERO_NIVELES_INVALIDO) y **sin** `puntos` (con los dos números inválidos no se miran los puntos); 6 códigos distintos | RF18 |
| `GuardadoConfiguracionIT`: "siguen siendo 7 niveles", "falta un nivel" | Pasan a "3 + 4 niveles con 3 intentos y 3 zonas"; "falta un nivel" sigue igual con las claves nuevas | RF18 |
| `GuardadoConfiguracionIT` (línea 366, individual con equipo de 2) y `OrdenErroresConfiguracionIT` (línea 164) | Siguen esperando MODALIDAD_CON_EQUIPOS (ahora basta con que haya un equipo) | RF14 |
| `AbrirInscripcionIT.noExigeCategoriasNiPruebasNiPuntos` | **Se reescribe**: sin categorías → SIN_CATEGORIAS, nada guardado y sigue en BORRADOR; con una categoría, 0 pruebas y puntos a 0 → 200 | RF1 cambia RF12 de la 003 |
| `EstadosIT.abrirLaInscripcionNoExigeNadaDeLaConfiguracion` | Igual que el anterior (con "Mixta") | RF1 |
| `EstadosIT.sinCategoriasNiPruebas…`, `sinCategoriasPeroConPruebas…` | Preparan INSCRIPCION_ABIERTA con `DatosPrueba.ponerEstado` (por la API ya no se puede abrir sin categorías) y siguen esperando SIN_CATEGORIAS al empezar | RF1, RF4 |
| `GuardadoConcurrenciaIT.abrirPrimeroYEliminarCategoriaDespues` / `eliminarCategoriaPrimeroYAbrirDespues` | Pasan a la carrera de RF1 con la **única** categoría: abrir primero → la eliminación da ULTIMA_CATEGORIA; eliminar primero → la apertura da SIN_CATEGORIAS y sigue en BORRADOR | RF1, RF4 |
| `EfectoInscripcionIT`: `pasarAIndividualConEquiposDeCeroOUnoEstaPermitido`, `conUnEquipoDeDosPasarDeIndividualAParejasSigueSiendoPosible` | **Se sustituyen** por "con un equipo vacío → MODALIDAD_CON_EQUIPOS" y "de individual a parejas con un equipo → MODALIDAD_CON_EQUIPOS" (en `ModalidadConInscripcionesIT`); `volverAParejasEstaPermitido` sigue (sin equipos) | RF14 sustituye a RF25 de la 002 |
| `InscripcionConcurrenciaIT.pasoAIndividualPrimeroYSegundaEntradaDespuesEsEquipoCompleto` | **Se sustituye** por "cambio de modalidad sin equipos primero y alta después → el alta se hace con la modalidad nueva"; `segundaEntradaPrimeroYPasoAIndividual…` pasa a "alta primero y cambio después → MODALIDAD_CON_EQUIPOS" | RF14 (ya hay equipo, el paso a individual no se admite) |
| `UnirseIT.trasPasarDeIndividualAParejasLaPlazaNuevaSeOcupaConElCodigoVigente` | **Se retira**: el paso de individual a parejas con equipos ya no existe. Lo que probaba de individual (EQUIPO_COMPLETO con 1 plaza) pasa a `IndividualParticipanteIT` | RF14 sustituye a RF25 de la 002 |
| Tests que eliminan la única categoría en INSCRIPCION_ABIERTA o abren la inscripción sin categorías (p. ej. `CategoriaIT.bajaEliminaLaCategoria`, `inscripcionAbiertaPermiteCambiarCategorias`, `EfectoInscripcionIT.borrarUnaCategoriaSinEquiposSigueFuncionando`, `InscripcionConcurrenciaIT.eliminarMixtaPrimero…`) | Regla: si fallan **solo** por ULTIMA_CATEGORIA o SIN_CATEGORIAS, se añade una segunda categoría en su preparación; lo que comprueban no cambia. Cada uno se lista en el commit de T2 | RF1, RF4 |
| `MigracionesIT`, `MigracionVersionIT`, `MigracionInscripcionIT` | Sin cambios (`volverAMigrar…` sigue valiendo con V5) | - |

**Front**

| Test | Qué se hace | Motivo |
| --- | --- | --- |
| `testing/datos-prueba.ts` | `BLOQUE_INTENTO_3`; `numIntentos: 3`, `numZonas: 3`, `hayInscripciones: false` en `detallePrueba`; `personasPorEquipo: 2` en `resumenPrueba`, `equipoPublicoPrueba` y `bienvenidaPrueba` | D1, D4, D9 |
| `formulario-configuracion.component.spec` ("los 7 niveles con su etiqueta") | Pasa a "3 + 4 niveles con sus nombres generados"; los demás casos siguen | RF15 |
| `competicion.util.spec` (`textoPuntos`, `haiCambios`) | `textoPuntos` con `numIntentos` y "3.º intento ou máis"; `haiCambios` con los números de niveles | RF17, RF21 |
| `resumen-configuracion.component.spec` | Nombres generados ("Sen zona") | RF21 |
| `competicion.component.spec` (categorías debajo del formulario; "Editar competición" sin petición) | Categorías dentro del formulario; "Editar competición" hace `GET` antes de mostrar el formulario | RF3, RF4, RF14 |
| `entrada.component.spec`, `sesion-non-valida.component.spec` | Los que comparan con `GL[...]` siguen; los que buscan "equipo" en los textos de entrada o sesión no válida pasan a comprobar el texto neutro | RF23 |
| `niveles.spec` ("con 1 intento, el unico es '1.º intento ou máis'") y `formulario-configuracion.component.spec` ("con 1 intento el unico nivel es '1.º intento ou máis'") (T7) | Pasan a esperar "Top (calquera intento)"; se renombra el `it` | Cambio del 13/11/2026 (RF15) |

### 4.2 Cambio del 13/11/2026 (T7, D15)

Solo front. Archivos:
- `front/src/app/features/competiciones/competicion/niveles.ts`: en `nombreNivel`, dentro de la rama `BLOQUE_INTENTO_k`, antes del ternario actual: `if (numIntentos === 1) return t('nivel.bloque.unico');`. Actualizar el comentario JSDoc (con 1 intento, "Top (calquera intento)").
- `front/src/app/core/i18n/gl.ts`: `'nivel.bloque.unico': 'Top (calquera intento)'` (junto a `nivel.bloque.ultimo`) y `'config.niveis.intentos.axuda': 'Para que só puntúe o top ao primeiro intento, elixe 2 e pon 0 puntos ao segundo.'` (junto a `config.niveis.intentos`).
- `front/src/app/features/competiciones/competicion/formulario-configuracion.component.ts`: en el `<div class="campo">` de `f-intentos`, después del `<select>` y antes del `@if (mensaje('numIntentos'))`, la `<p class="axuda" id="axuda-intentos" data-axuda="intentos">`; en el `<select>`, `aria-describedby="axuda-intentos"`. Sin cambios de lógica.
- `formulario-configuracion.component.css`: `.axuda { margin: 4px 0 0; font-size: 0.85rem; color: #6b6b6b; font-weight: 400; }` (texto de ayuda, no aviso: no usa `.aviso`).
- `resumen-configuracion.component.ts` y `competicion.util.ts`: **sin cambios** (ya usan `nombreNivel`).

Tests (primero el test):
- `niveles.spec`: `bloque(1, 1)` → "Top (calquera intento)" (sustituye al actual); `bloque(1, 2)` → "1.º intento" y `bloque(2, 2)` → "2.º intento ou máis"; los casos de 3, 4 y 5 intentos siguen.
- `formulario-configuracion.component.spec`: con 1 intento la etiqueta de `BLOQUE_INTENTO_1` es "Top (calquera intento)" (sustituye al actual); de 1 a 2 intentos, `BLOQUE_INTENTO_1` pasa a "1.º intento" conservando su valor y aparece "2.º intento ou máis"; `[data-axuda="intentos"]` existe con `GL['config.niveis.intentos.axuda']` con 3 intentos y sigue tras elegir 1 y 5, también en modo `edicion` con `hayInscripciones: true`; el `<select id="f-intentos">` tiene `aria-describedby="axuda-intentos"`.
- `resumen-configuracion.component.spec`: con `numIntentos: 1` y una sola puntuación `BLOQUE_INTENTO_1` = 10, el texto contiene "Top (calquera intento): 10" y no "1.º intento ou máis".

## 5. Riesgos y notas

- **Front y back entre T1 y T4**: tras T1 el front de la 003 envía la clave `BLOQUE_INTENTO_3_O_MAS` y no envía `numIntentos` / `numZonas`, así que los guardados fallan con NUMERO_NIVELES_INVALIDO hasta T4. Se prueba con Swagger.
- **`MigracionNivelesIT`** limpia la base de test (como `LimpiezaFlywayTest`); los demás tests ya preparan sus datos.
- **Sesiones antiguas del participante** sin `competicionNombre` / `individual`: la cabecera muestra el equipo hasta la siguiente carga de la bienvenida o de la entrada (que llaman a `actualizarDatos`).

## 6. Cobertura de los RF

| RF | Dónde | Tarea |
| --- | --- | --- |
| RF1 | SIN_CATEGORIAS en `ConfiguracionService.validar` (D5) | T2 |
| RF2 | sin comprobación en BORRADOR y EDICION (T2); "Gardar borrador" activo (T4) | T2, T4 |
| RF3 | categorías dentro del formulario, aviso, botón (D10) | T4 |
| RF4 | ULTIMA_CATEGORIA (T2); categorías en "Editar competición" y error traducido (T4) | T2, T4 |
| RF5 | `personasPorEquipo` en el resumen (T3); título, total, diálogo (T5) | T3, T5 |
| RF6 | alta en individual (T3, sin cambios de código); textos (T5) | T3, T5 |
| RF7 | tabla individual | T5 |
| RF8 | `editarEquipo`, ACCION_NO_PERMITIDA_INDIVIDUAL, PARTICIPANTE_PENDIENTE (T3); edición y acciones (T5) | T3, T5 |
| RF9 | `erro.individual.*` y `MensajesErrorComponent.individual` (T4 mecanismo; T5 organizador; T6 participante) | T4, T5, T6 |
| RF10 | `unirse` ignora el nombre (T3); entrada individual (T6) | T3, T6 |
| RF11 | cabecera | T6 |
| RF12 | `corregirDatos` ignora el nombre (T3); bienvenida (T6) | T3, T6 |
| RF13 | reglas de la 002 en individual (`IndividualParticipanteIT`) | T3 |
| RF14 | MODALIDAD_CON_EQUIPOS (D7), `hayInscripciones` (T2); selector y `editar()` con GET (T4) | T2, T4 |
| RF15 | `NivelPuntuacion`, V5 (T1); `niveles.ts` (T4); nombre con 1 intento (T7) | T1, T4, T7 |
| RF16 | `crear`, V5 | T1 |
| RF17 | formulario (D11); ayuda bajo "Intentos que puntúan" (D15) | T4, T7 |
| RF18 | `validarPuntos`, `guardarNiveles` | T1 |
| RF19 | guardado único (sin código nuevo; tests) | T1 |
| RF20 | `comprobarRequisitosParaEmpezar` (tests con 1 y 5 niveles) | T1 |
| RF21 | resumen con `nombreNivel` (T4); "Top (calquera intento)" en el resumen (T7) | T4, T7 |
| RF22 | `gl.ts` | T4, T5, T6, T7 |
| RF23 | textos neutros | T6 |

## 7. Memoria y modelo

Esta spec no toca la memoria ni el modelo. Lo que hay que revisar al cerrarla está en "Impacto en la memoria y en el modelo" de `spec.md` y se resume como nota final en `tasks.md` (incluidas las dos CHECK de V5 para el anexo I).
