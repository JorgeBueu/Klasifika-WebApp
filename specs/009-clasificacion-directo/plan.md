# Plan - 009-clasificacion-directo

Spec: `specs/009-clasificacion-directo/spec.md` (v1 con la revisión QA, aprobada por Jorge el 19/11/2026). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/009-clasificacion-directo`, desde `develop`.

**Cambian el back y el front.** Back: cálculo de la clasificación, ficha ampliada, lecturas en FINALIZADA y canal en directo (SSE). Front: direcciones por nivel, clasificación, ficha nueva, edición con estilo nuevo y directo con `fetch` y consulta periódica. **No hay migraciones** (ninguna tabla cambia) **ni códigos de error nuevos**.

Sigue los patrones de la 002 a la 008:
- **back**: controlador fino → servicio con `@Transactional` → componentes de cálculo; los errores salen como `NegocioException` con un código de `CodigoError`; la lógica que se puede probar sin base de datos va en funciones estáticas puras (como `CalculoPuntos.calcular`); tests de integración con `@SpringBootTest` + MockMvc contra el PostgreSQL de pruebas (`klasifika_test`, perfil `test`), con `DatosPrueba`, `ClienteApi` y `ClienteParticipante`;
- **front**: componentes *standalone* con signals; el contenedor hace las llamadas y los hijos son **de presentación** (inputs y outputs); la lógica que se puede probar sin pantalla va en **funciones puras**; todos los textos en `gl.ts`; colores con variables de `styles.css`; tests con Vitest + jsdom y `HttpTestingController`.

Sin Testcontainers, k6 ni GitHub Actions.

## 0. Preguntas para Jorge

Ninguna. Las dos decisiones técnicas que la spec dejaba al plan (densidad y tamaños, D38; avisos de cambios que no se ven, D33) se fijan en T-9 y T-11.

## 1. Decisiones técnicas

### Back

- **T-1. Orden de la clasificación en una clase pura** `OrdenClasificacion` (`service/OrdenClasificacion.java`), sin Spring ni base de datos, para probarla con JUnit a mano (como `CalculoPuntos.calcular`):
  ```java
  public final class OrdenClasificacion {
      public record Entrada(Long equipoId, String nombre, int puntos) { }
      public record Puesto(Entrada entrada, int posicion, boolean empate) { }
      /** RF2, D21, D32: ordena y asigna posiciones; no modifica la lista recibida. */
      public static List<Puesto> ordenar(List<Entrada> entradas);
      /** D32: clave de comparación alfabética. */
      static String claveOrden(String nombre);
  }
  ```
  - **Orden:** puntos de mayor a menor → `claveOrden(nombre)` → `equipoId` ascendente (el más antiguo primero).
  - **Posición:** recorriendo la lista ya ordenada, con índice `i` desde 0: si `puntos > 0`, `i > 0` y `puntos == puntosAnterior`, la misma posición que el anterior; si no, `i + 1`.
  - **Empate:** `puntos > 0` y hay al menos otro equipo con esos mismos puntos.
  - **`claveOrden`:** `Normalizer.normalize(nombre.strip(), NFC).toLowerCase(Locale.ROOT)` → `ñ` se sustituye por `"n￿"` → `Normalizer.normalize(…, NFD)` → se quitan las marcas combinantes (`\p{M}`). Así "á" = "a", "ü" = "u", sin mayúsculas, y la "ñ" va detrás de toda la "n" ("nz…" < "ñ…" < "o…").
  - **Alternativa descartada:** `java.text.Collator` en español, porque su orden depende de los datos de idioma del JDK instalado y la spec pide un orden fijo (D32).
- **T-2. Cálculo de toda la competición en un componente** `CalculoClasificacion` (`service/CalculoClasificacion.java`, `@Component`):
  ```java
  /** RF1 a RF3: todas las categorías en orden de configuración, cada una con sus equipos ordenados. */
  public List<CategoriaClasificacionDto> calcular(Competicion c);
  ```
  Hace cuatro consultas, sin N+1, y monta los puestos con `OrdenClasificacion.ordenar` por categoría:
  - `categorias.findByCompeticionIdOrderByIdAsc`;
  - `equipos.listarConCategoria` (ya existe);
  - `participantes.findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc` (ya existe), para los integrantes y `sinNadieDentro`;
  - la consulta agregada nueva de `ResultadoRepository`, con un equipo sin resultados = 0:
    ```java
    @Query("select new com.klasifika.repository.PuntosEquipo(p.equipo.id, sum(pu.puntos)) "
         + "from Resultado r join r.participante p join r.puntuacion pu "
         + "where p.equipo.competicion.id = :compId group by p.equipo.id")
    List<PuntosEquipo> sumarPorEquipo(@Param("compId") Long compId);
    ```
    (`repository/PuntosEquipo.java`: `record PuntosEquipo(Long equipoId, Long puntos)`).

  Los puntos se suman en PostgreSQL desde PUNTUACION; no se guarda nada. Es la "consulta agregada" que anuncia la memoria (6.2). Con unos 35 equipos, 70 personas y 26 pruebas son menos de 2.000 resultados: la consulta es inmediata.
- **T-3. Lectura coherente con una sola instantánea** (RF4, D35): las lecturas nuevas van con `@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)`. En PostgreSQL, REPEATABLE READ hace que todas las consultas de la transacción vean la base de datos del mismo instante: si Marta registra mientras se calcula, se ve entero o no se ve. La ficha calcula la clasificación de toda la competición dentro de la misma transacción y toma de ella la posición, el empate y los puntos del equipo; así la ficha y la tabla siempre cuadran. Alternativa descartada: guardar los puntos o la posición, porque los puntos no se guardan (regla cerrada).
- **T-4. Estados de lectura.** En `ResultadosOrganizadorService`, un método privado `paraClasificacion(org, comp)` hace `acceso.cargarParaLeer` y lanza RESULTADOS_CERRADOS (409) salvo en EN_CURSO y FINALIZADA (RF5). Lo usan `clasificacion()` y `ficha()`. `prueba()`, `registrar()` y `borrar()` siguen con `comprobarEnCurso` (solo EN_CURSO).
  - El orden de errores sale solo:
    - NO_AUTENTICADO y NO_AUTORIZADO: Spring Security, porque `/api/competiciones/**` exige ORGANIZADOR (una sesión de participante o un token de monitor dan 403);
    - luego COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → EQUIPO_NO_ENCONTRADO.
  - El buscador del organizador (`GET …/resultados/busqueda`) se queda en el back sin cambios, aunque el cliente del organizador deja de usarlo. No se borra: tiene sus tests y no molesta.
- **T-5. Avisos de cambio con eventos de Spring tras el *commit*.** Cuando cambia algo que afecta a la clasificación, el servicio publica un evento con `ApplicationEventPublisher`:
  ```java
  /** D33: algo de la competición cambió (CAMBIO) o la competición pasó a FINALIZADA. */
  public record CambioCompeticion(Long competicionId, Tipo tipo) {
      public enum Tipo { CAMBIO, FINALIZADA }
  }
  ```
  El canal (T-6) lo escucha con `@TransactionalEventListener(phase = AFTER_COMMIT)`: el aviso sale **solo si la transacción se guardó**. Un registro rechazado o deshecho (*rollback*) no avisa a nadie, y cuando el cliente vuelve a leer, el dato ya está en la base de datos. Así los servicios no conocen el canal: solo publican "ha cambiado la competición 7".

  Dónde se publica `CAMBIO`:
  - `RegistroResultados.registrar` (salvo cuando el nivel es el mismo y no cambia nada) y `RegistroResultados.borrar`. Es el punto por el que pasan los registros del participante, del monitor y del organizador, así que se cubren los tres con dos líneas;
  - `EntradaService.unirse` (entra un participante nuevo);
  - `ParticipanteService.corregirDatos`;
  - `InscripcionService`: `crearEquipo`, `editarEquipo`, `eliminarEquipo`, `editarParticipante` y `eliminarParticipante` (que borran resultados en cascada).

  Dónde se publica `FINALIZADA`: `CompeticionService.cambiarEstado` con destino FINALIZADA.

  No avisan "Cambiar código", "Restablecer PIN", "PIN novo", "Xa estou", la configuración ni los monitores, porque no cambian nada de la clasificación ni de la ficha.

  **Decisión sobre lo que no se ve (D33):** `editarParticipante` y `corregirDatos` avisan **siempre**, aunque solo cambie la talla. No se compara el antes y el después. Es más simple y más difícil de romper, y el coste de un aviso de más es una lectura de la clasificación de unos pocos KB por organizador conectado. Alternativa descartada: comparar nombre y categoría antes de publicar, que añade código y casos de test por un ahorro despreciable.
- **T-6. Canal en directo: `CanalDirecto`** (`directo/CanalDirecto.java`, `@Component`). Es la pieza que Jorge tiene que poder defender; se explica en el apartado 2.3.
- **T-7. Endpoints nuevos** en `ResultadosOrganizadorController` (bajo `/api/competiciones/{id}/resultados`, que ya exige ORGANIZADOR):
  - `GET /clasificacion` → `ClasificacionDto`;
  - `GET /directo` → `SseEmitter`. Lee el `Jwt` para la organización y la caducidad (`jwt.getExpiresAt()`) y pone las cabeceras `Cache-Control: no-cache, no-transform` y `X-Accel-Buffering: no`, para que ni Nginx ni el proxy de desarrollo guarden los eventos en un búfer.

  `GET /equipos/{equipoId}` devuelve la ficha ampliada (`FichaEquipoDto` con campos nuevos al final; el cliente del monitor no la usa).

### Front

- **T-8. Direcciones por nivel con el *matcher* de la competición** (RF24, D24). `coincidirCompeticion` acepta además, solo si el tercer segmento es `resultados`:
  - `competiciones/:id/resultados/equipos/:equipoId` (ficha);
  - `competiciones/:id/resultados/equipos/:equipoId/pruebas/:pruebaId` (edición).

  Llegan como inputs `equipoId` y `pruebaId` a `CompeticionComponent`, que los pasa a `ResultadosComponent`. Al ser la misma ruta, Angular **reutiliza** `CompeticionComponent` y `ResultadosComponent` al pasar de la clasificación a la ficha y volver: la categoría elegida y la búsqueda (signals del contenedor) se conservan sin guardarlas en la dirección (D17).
  - Otras formas (`…/resultados/xxx`, segmentos de más) no coinciden y van a `**`, como hoy cualquier dirección desconocida.
  - En `apartados.ts`, `apartadosDe('FINALIZADA')` añade `'resultados'` y `apartadoPorDefecto('FINALIZADA')` pasa a `'resultados'` (RF6, D24). `apartadoTrasCambio` ya delega en él.
  - Alternativa descartada: rutas hijas con `<router-outlet>` dentro de la pestaña, que destruyen el componente de la clasificación al abrir la ficha y obligan a guardar la categoría y la búsqueda en un servicio.
- **T-9. Densidad y tamaños de escritorio (D38).** Se fijan aquí (RF20):
  - **Texto:** base 15 px en las tres vistas.
  - **Selector de categoría:** botones de 34 px de alto, `padding: 0 16px`, 15 px; unidos en grupo (bordes redondeados solo en los extremos), con el elegido en `var(--principal)` y el texto blanco, como en el boceto.
  - **Buscador:** 36 px de alto, 300 px de ancho, a la derecha.
  - **Tabla:**
    - filas de 40 px (`padding: 8px 12px`) y cabecera de 13 px en mayúsculas, en `var(--texto-suave)`;
    - al pasar el ratón por una fila pulsable, `background: var(--principal-claro)` y `cursor: pointer`;
    - "Ver ficha", enlace en negrita de 15 px con un área de clic de al menos 32 × 32 px.
  - **Ficha:**
    - tarjetas con `padding: 10px 14px`, filas de 30 px y número de prueba de 20 px en negrita;
    - al pasar el ratón por una tarjeta pulsable: `border-color: var(--principal)`, `box-shadow: 0 2px 8px rgba(23,33,43,.12)` y `cursor: pointer`;
    - columnas con `gap: 24px`, que se apilan por debajo de 960 px de ancho de ventana.
  - **Etiquetas de puntos:** 14 px y `padding: 2px 10px`.
  - **Foco con teclado** en todo lo pulsable: `outline: 2px solid var(--principal); outline-offset: 2px` con `:focus-visible`.
  - La edición conserva los botones de nivel de 44 px (D18).
  - WCAG 2.2 pide al menos 24 px de objetivo; 32 px deja margen con ratón.
- **T-10. Etiquetas de puntos compartidas.** En `styles.css`, las reglas `.etiqueta`, `.hecha`, `.pendente` y `.total` pasan de `.area-participante .etiqueta…` a `:is(.area-participante, .vista-resultados) .etiqueta…`, y `.vista-resultados .etiqueta` reduce el tamaño (T-9). `.vista-resultados` es la clase del `:host` de `ResultadosComponent`. Con eso no se toca la `.etiqueta` de la barra lateral del marco del organizador ("ORGANIZACIÓN"), que usa la misma clase.
- **T-11. Directo con `fetch`, sin `EventSource`** (D26). Es un servicio por pantalla, `DirectoResultadosService` (`features/competiciones/resultados/directo-resultados.service.ts`), en `providers` de `ResultadosComponent`: nace y muere con la pestaña. Detalle en 3.5. Cifras: espera de agrupación 300 ms; consulta periódica cada 10 s (D27); reintentos del canal a los 2, 5 y 10 s y después cada 10 s.
- **T-12. Foco tras actualizar** (D34): antes de aplicar la clasificación nueva, el contenedor guarda el `data-equipo` del elemento con foco (si está dentro de la tabla); con `afterNextRender`, enfoca el "Ver ficha" de ese equipo si sigue en pantalla o, si no, el contenedor de la tabla (`tabindex="-1"`). En la ficha, igual con `data-prueba`. Las filas llevan `track f.equipoId` (D36). No hay `aria-live` en la tabla ni en la ficha; solo la línea "Sen conexión…" lleva `role="status"`.

## 2. Back

### 2.1 Estructura (`back/src/main/java/com/klasifika` y tests)

```
dto/ClasificacionDto.java                 NUEVO  record (estadoCompeticion, List<CategoriaClasificacionDto> categorias)
dto/CategoriaClasificacionDto.java        NUEVO  record (categoriaId, nombre, List<FilaClasificacionDto> equipos)
dto/FilaClasificacionDto.java             NUEVO  record (equipoId, nombre, posicion, empate, sinNadieDentro, List<IntegranteDto> integrantes, puntos)
dto/ResumenPersonaDto.java                NUEVO  record (participanteId, nombre, puntos, bloquesHechos, totalBloques, viasHechas, totalVias)
dto/FichaEquipoDto.java                   + estadoCompeticion, categoriaId, categoriaNombre, posicion, empate, puntos, List<ResumenPersonaDto> personas
repository/PuntosEquipo.java              NUEVO  record (equipoId, Long puntos)
repository/ResultadoRepository.java       + sumarPorEquipo (T-2)
service/OrdenClasificacion.java           NUEVO  (T-1)
service/CalculoClasificacion.java         NUEVO  (T-2)
service/CambioCompeticion.java            NUEVO  evento (T-5)
service/ConsultaResultados.java           ficha(...) recibe la fila de la clasificación y calcula el resumen por persona
service/ResultadosOrganizadorService.java + clasificacion(), ficha ampliada, abrirDirecto(); paraClasificacion (T-4)
service/RegistroResultados.java           publica CAMBIO en registrar (si cambia) y borrar
service/EntradaService.java, ParticipanteService.java, InscripcionService.java, CompeticionService.java   publican (T-5)
directo/CanalDirecto.java                 NUEVO  (T-6, 2.3)
config/DirectoConfig.java                 NUEVO  @EnableScheduling (latido)
config/SecurityConfig.java                + dispatcherTypeMatchers(ASYNC, ERROR).permitAll() (2.3)
controller/ResultadosOrganizadorController.java   + GET /clasificacion, GET /directo
test: service/OrdenClasificacionTest.java (NUEVO), ClasificacionIT.java (NUEVO), directo/CanalDirectoTest.java (NUEVO),
      DirectoIT.java (NUEVO), ResultadosOrganizadorIT.java (adaptado: ficha en FINALIZADA), ClienteApi.java (+ atajos)
```

### 2.2 Clasificación y ficha (T1)

`ResultadosOrganizadorService`:
```java
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public ClasificacionDto clasificacion(Long organizacionId, Long competicionId) {
    Competicion c = paraClasificacion(organizacionId, competicionId);
    return new ClasificacionDto(c.getEstado().name(), calculo.calcular(c));
}

@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public FichaEquipoDto ficha(Long organizacionId, Long competicionId, Long equipoId) {
    Competicion c = paraClasificacion(organizacionId, competicionId);
    // EQUIPO_NO_ENCONTRADO si no existe, es de otra competición o no tiene a nadie (como hoy)
    return consulta.ficha(c, equipoId, calculo.calcular(c));
}
```
`ConsultaResultados.ficha(Competicion c, Long equipoId, List<CategoriaClasificacionDto> clasificacion)`:
- hace lo de hoy (pruebas con los niveles de cada integrante);
- además, busca la fila del equipo en `clasificacion` (posición, empate, puntos y categoría);
- y calcula `personas`: por integrante, sus puntos (suma de los niveles de sus resultados), `bloquesHechos`/`viasHechas` (pruebas de ese tipo con resultado, también "Sen zona" o nivel a 0) y `totalBloques`/`totalVias` (pruebas de la competición).

El resumen por persona lo calcula una función estática `resumenPersona(Participante, Map<Long, Map<Long, Resultado>>, List<Prueba>)`, que se prueba sin base de datos.

`CalculoClasificacion.calcular`:
1. `sumas` = `Map<equipoId, puntos>` de `sumarPorEquipo` (0 si falta);
2. `porEquipo` = participantes agrupados por equipo (orden de entrada);
3. por cada categoría en orden de id, sus equipos → `Entrada(id, nombre, puntos)` → `ordenar` → `FilaClasificacionDto(id, nombre, posicion, empate, integrantes.isEmpty(), integrantes, puntos)`;
4. una categoría sin equipos sale con la lista vacía.

En individual, el "equipo" es la inscripción y su nombre el de la persona (004), así que no hace falta nada especial: la "Pendente" es `sinNadieDentro = true`.

### 2.3 Canal en directo (T2): cómo funciona, explicado

**Qué es SSE.** Server-Sent Events es una respuesta HTTP normal que **no termina**: el servidor deja la conexión abierta y, cada vez que hay algo que contar, escribe unas líneas de texto (`event: cambio` / `data: {...}` y una línea en blanco). Solo va del servidor al navegador; las escrituras (registrar un resultado) siguen siendo peticiones REST normales (memoria 6.2). En Spring MVC, un método de controlador que devuelve `SseEmitter` deja la respuesta abierta sin ocupar un hilo, y luego cualquier parte del servidor puede llamar a `emisor.send(...)`.

**Quién se suscribe.** Solo un organizador, con el JWT en la cabecera `Authorization` (D26):
1. Spring Security comprueba el token, como en cualquier otra petición: sin token, caducado o con el token en la dirección → 401 NO_AUTENTICADO. El lector de token (`DefaultBearerTokenResolver`) **no** acepta `?access_token=` porque no se activa `allowUriQueryParameter`. Si el rol no es ORGANIZADOR (monitor o sesión de participante) → 403 NO_AUTORIZADO.
2. `ResultadosOrganizadorService.abrirDirecto(orgId, compId, expira)`, `@Transactional`:
   - `acceso.cargarParaModificar(orgId, compId)`: la competición tiene que ser de **la organización del token**, si no 404 COMPETICION_NO_ENCONTRADA. La organización sale del token firmado, nunca de la petición;
   - el estado tiene que ser EN_CURSO, si no 409 RESULTADOS_CERRADOS (D31);
   - si todo va bien, `canal.abrir(compId, Duration.between(ahora, expira))` registra la suscripción.

   Se usa el bloqueo de la fila (`FOR UPDATE`) a propósito: "Finalizar" bloquea la misma fila, así que una suscripción y un "Finalizar" simultáneos van uno detrás de otro. O la suscripción entra antes y recibe el aviso de FINALIZADA, o llega después y recibe RESULTADOS_CERRADOS. Nunca queda una suscripción colgada de una competición ya finalizada.

**Cómo se aísla por organización.** `CanalDirecto` guarda las suscripciones en un `ConcurrentHashMap<Long competicionId, Set<Suscripcion>>`. Solo se llega a registrar una suscripción después de comprobar que la competición es de la organización del token (paso 2), y los avisos se reparten **por id de competición**. Un organizador de otra organización nunca está en el conjunto de esa competición, y monitores y participantes no pasan del paso 1. Además, los avisos no llevan datos: solo `{"tipo":"cambio"}`. Lo que se ve lo trae después la lectura normal (`GET /clasificacion`), que vuelve a comprobar todos los permisos. Aunque un aviso llegase a quien no debe, no revelaría nada.

**Cómo se emite.**
```java
@Component
public class CanalDirecto {
    SseEmitter abrir(Long competicionId, Duration vida);           // registra y manda "listo"
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void alCambiar(CambioCompeticion e);                           // reparte el aviso
    @Scheduled(fixedRate = 25_000) void latido();                  // comentario ":" a todos
    int suscriptores(Long competicionId);                          // para los tests
}
```
1. Un servicio guarda un resultado y publica `CambioCompeticion(7, CAMBIO)` (T-5).
2. Cuando la transacción hace *commit*, Spring llama a `alCambiar`.
3. `alCambiar` busca las suscripciones de la competición 7 y, por cada una, envía `event: cambio` / `data: {"tipo":"cambio"}`.
4. El envío se hace en un **hilo virtual** de Java 21 (`Executors.newVirtualThreadPerTaskExecutor()`), para que un navegador lento no retrase la respuesta a quien registró el resultado.
5. Si un envío falla (`IOException`: el navegador se cerró), esa suscripción se quita del mapa.

Con `FINALIZADA`, se envía `event: estado` / `data: {"estado":"FINALIZADA"}`, se cierran **todas** las suscripciones de la competición (`complete()`) y se quita la entrada del mapa (D31).

**Mensajes del canal** (texto SSE):

| Evento | Datos | Cuándo |
| --- | --- | --- |
| `listo` | `{}` | Al abrir: el cliente sabe que el canal funciona y deja de consultar periódicamente |
| `cambio` | `{"tipo":"cambio"}` | Tras el *commit* de cualquier cambio de T-5 |
| `estado` | `{"estado":"FINALIZADA"}` | Al finalizar; justo después el servidor cierra |
| comentario `:` | — | Cada 25 s (latido): mantiene viva la conexión a través de Nginx (cuyo tiempo de espera por defecto es de 60 s) y detecta navegadores que ya no están |

**Cómo se cierra.**
- **Caducidad de la sesión (D26):** al abrir, `CanalDirecto` programa con un `ScheduledExecutorService` el cierre (`complete()`) para el instante en que caduca el JWT (`exp` del token). El `SseEmitter` se crea con un tiempo máximo de `vida + 30 s` como red de seguridad. No se cuenta solo con el tiempo máximo del servidor web porque los tests con MockMvc no lo disparan.
- **FINALIZADA:** el servidor envía el evento `estado` y cierra (arriba).
- **El navegador se va** (cierra la pestaña o el cliente aborta el `fetch`): el siguiente envío o latido falla y la suscripción se quita (`onError`/`onCompletion` también la quitan).
- **Qué hace el cliente cuando se cierra:** intenta reconectar. Esa nueva petición pasa otra vez por todas las comprobaciones, así que la respuesta dice por qué se cerró: 401 (sesión caducada → pantalla de acceso), 409 RESULTADOS_CERRADOS (finalizada) o 404 (competición eliminada). No hace falta un mensaje especial de cierre.

**Seguridad del cierre asíncrono.** Cuando una respuesta asíncrona termina, el servidor web hace un segundo paso interno (*dispatch* ASYNC). Spring Security 6 volvería a comprobar ese paso y, justo al caducar el token, lo rechazaría con un error en el registro. Se añade `.dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()` al principio de `authorizeHttpRequests`. La comprobación de seguridad real es la de la petición inicial (paso 1), que no cambia.

**Errores antes de abrir.** El controlador no declara `produces = text/event-stream`. El cliente pide `Accept: text/event-stream, application/json`: si falla una comprobación, `ManejadorErrores` responde el JSON `{"codigos":[...]}` de siempre. Si todo va bien, `SseEmitter` responde `text/event-stream`.

**Carga.** Pocos organizadores conectados (uno a tres portátiles): cada suscripción es una entrada en un mapa y una conexión abierta sin hilo dedicado. Los avisos no llevan datos y la lectura posterior es la misma consulta de la clasificación.

### 2.4 Tests del back

- **`OrdenClasificacionTest`** (JUnit puro, T1):
  - 61, 48, 48, 36 → 1, 2, 2, 4 con empate en los dos de 48;
  - 20, 0, 0, 0 → 1, 2, 3, 4, sin empate;
  - todos a 0 → 1…n en orden alfabético;
  - 30, 30, 0, 0 → 1, 1, 3, 4 con empate solo en los de 30;
  - alfabético: "As Xabarinas da Rocha" < "Gatas do Granito"; "ánima" < "Nube" < "Ñandú" < "Oso"; mayúsculas y tildes no cuentan;
  - "Croquis" y "croquis " con los mismos puntos → primero el id menor;
  - la lista de entrada no se modifica.
- **`ClasificacionIT`** (T1), con la competición de `ResultadosOrganizadorIT`: San Granito EN_CURSO, Mixta con Rocainómanas (Marta y Lucía), Desplome (solo Hugo) y Os do Morrazo (nadie); más una categoría Feminina vacía.
  - **Clasificación:** estado `EN_CURSO`; categorías en orden con Feminina vacía; Os do Morrazo con `sinNadieDentro: true`, sin integrantes y 0 pts; integrantes en orden de entrada.
  - **Puntos:** tras registrar B1 al 1.º (10) y V1 "Sen zona" (0) para Marta, Rocainómanas tiene 10; con una vía en "Sen zona", la persona tiene esa vía como hecha y 0 puntos de ella.
  - **Empates:** dos equipos empatados con puntos y uno a 0.
  - **Individual:** en "Bloque de iniciación", la inscripción "Pendente" sale con `sinNadieDentro: true`.
  - **Ficha ampliada:** estado, categoría, posición, empate, puntos (igual a la suma de las personas y a la fila de la clasificación) y `personas` con hechos N/M.
  - **Estados:** clasificación y ficha 200 en EN_CURSO y FINALIZADA, 409 RESULTADOS_CERRADOS en BORRADOR e INSCRIPCION_ABIERTA; la edición (`/pruebas/{p}/equipos/{e}`), el registro y el borrado siguen dando 409 en FINALIZADA.
  - **Credenciales y orden de errores (D30):** sin token 401 NO_AUTENTICADO; token caducado (creado con `JwtEncoder` y `exp` pasado) 401; monitor 403 NO_AUTORIZADO; sesión de participante 403 NO_AUTORIZADO; otra organización 404; ficha de equipo inexistente o vacío 404 EQUIPO_NO_ENCONTRADO; edición de prueba inexistente 404 PRUEBA_NO_ENCONTRADA.
- **`ResultadosOrganizadorIT`** (T1): en `fueraDeEnCursoTodoDaResultadosCerrados`, con FINALIZADA la ficha pasa a 200; el buscador, la edición, el registro y el borrado siguen dando 409. Con INSCRIPCION_ABIERTA, todo 409 como hoy.
- **`CanalDirectoTest`** (JUnit puro, T2), con un `SseEmitter` de prueba que guarda lo enviado; `CanalDirecto` recibe la fábrica de emisores y los ejecutores por constructor (un constructor de paquete para el test):
  - `abrir` envía `listo` y cuenta 1 suscriptor;
  - `CAMBIO` llega solo a las suscripciones de esa competición;
  - `FINALIZADA` envía `estado`, cierra y deja 0;
  - un envío con `IOException` quita la suscripción;
  - el cierre programado al acabar la vida;
  - el latido llega a todos.
- **`DirectoIT`** (T2), con MockMvc asíncrono (`request().asyncStarted()`) y espera activa de hasta 3 s sobre `getContentAsString()` o `canal.suscriptores(id)`:
  - abrir con la cabecera → `listo`; un registro del participante, uno del monitor, uno y un borrado del organizador, la entrada de un participante (`unirse`), el cambio de nombre o de categoría de un equipo y la eliminación de un participante generan `cambio`;
  - un registro del mismo nivel no lo genera;
  - un registro en otra competición (de otra organización) no llega;
  - "Finalizar" → `estado` FINALIZADA y 0 suscriptores;
  - token con `exp` a 2 s → 0 suscriptores a los ~3 s;
  - errores: sin cabecera y con `?access_token=` → 401; monitor y participante → 403; otra organización → 404; INSCRIPCION_ABIERTA y FINALIZADA → 409 RESULTADOS_CERRADOS.

## 3. Front

### 3.1 Estructura (`front/src/app` y `front/src/styles.css`)

```
styles.css                                         :is(.area-participante, .vista-resultados) .etiqueta…  (T-10)
core/api/modelos.ts                                Clasificacion, CategoriaClasificacion, FilaClasificacion, ResumenPersona; FichaEquipo ampliada
core/api/resultados.service.ts                     + clasificacion(compId); sale buscar() (grep antes; el monitor usa MonitorService)
features/competiciones/competicion/
  competicion.routes.ts (+ .spec)                  matcher con equipoId y pruebaId (T-8)
  apartados.ts (+ .spec)                           "resultados" en FINALIZADA y por defecto (T-8)
  competicion.component.ts (+ .spec)               inputs equipoId/pruebaId → <app-resultados>; [estado]; (competicionFinalizada)
features/competiciones/resultados/
  clasificacion.util.ts (+ .spec)                  NUEVO: normalizarBusqueda, filtrarFilas, categoriaElegida (3.3)
  clasificacion.component.ts (+ .spec)             NUEVO: selector, buscador, tabla (presentación)
  ficha-equipo.component.ts (+ .spec)              REESCRITO: cabecera única, resumen por persona, tarjetas (T4)
  edicion-bloque.component.ts                      estilo de tarjeta (T4); sin cambios de comportamiento
  resultados.component.ts (+ .spec)                REESCRITO: contenedor de los tres niveles + directo
  directo-resultados.service.ts (+ .spec)          NUEVO (T5, 3.5)
  sse.util.ts (+ .spec)                            NUEVO: parsearSse (T5)
core/i18n/gl.ts                                    apartado 3.6
```
No cambian: `shared/resultados/registro-via.component.ts`, `botones-nivel.component.ts`, `buscador-equipos.component.ts` (los usa el monitor), `edicion-bloque` en su lógica, la pantalla del monitor y la del participante.

### 3.2 Direcciones y contenedor (T3)

`CompeticionComponent`: `readonly equipoId = input<string>()`, `readonly pruebaId = input<string>()`. En `@case ('resultados')`:
```html
<app-resultados [competicionId]="d.id" [individual]="individual()" [estado]="d.estado"
  [equipoId]="equipoId()" [pruebaId]="pruebaId()"
  (competicionNoEncontrada)="noEncontrada()" (resultadosCerrados)="resultadosCerrados()"
  (competicionFinalizada)="releerDetalle()" />
```
`releerDetalle()` pasa de privado a `protected`; vuelve a leer sin aviso.

`ResultadosComponent` (contenedor, `host: { class: 'vista-resultados' }`, `providers: [DirectoResultadosService]`):
- inputs `competicionId`, `individual`, `estado: EstadoCompeticion`, `equipoId?: string`, `pruebaId?: string`; outputs `competicionNoEncontrada`, `resultadosCerrados`, `competicionFinalizada`;
- `nivel = computed(() => pruebaId ? 'edicion' : equipoId ? 'ficha' : 'clasificacion')`;
- signals: `clasificacion`, `categoriaId` (null = la primera, D3), `texto` (búsqueda), `ficha`, `edicion`, `codigos`, `enviando`;
- `finalizada = computed(() => estado() === 'FINALIZADA')`;
- `effect` sobre (`competicionId`, `estado`, `nivel`, `equipoId`, `pruebaId`) que carga lo que toca:
  - clasificación → `cargarClasificacion()`;
  - ficha → `cargarFicha()`;
  - edición → si `finalizada()`, `irAClasificacion({ reemplazar: true })` sin aviso (D37); si no, `cargarEdicion()`;
- navegación con `router.navigate`:
  - `irAFicha(equipoId)` → `['/competiciones', id, 'resultados', 'equipos', equipoId]`;
  - `irAEdicion(pruebaId)` → `[…, 'pruebas', pruebaId]`;
  - `irAClasificacion({ reemplazar })` → `['/competiciones', id, 'resultados']`, con `replaceUrl` cuando es una corrección (D37);
- reacciones a errores (en un único `fallar(codigos, origen)`):
  - COMPETICION_NO_ENCONTRADA → `competicionNoEncontrada.emit()`;
  - EQUIPO_NO_ENCONTRADO o PRUEBA_NO_ENCONTRADA al cargar la ficha o la edición → `codigos.set(codigos)` + `irAClasificacion({ reemplazar: true })`;
  - RESULTADOS_CERRADOS en cualquier nivel → `irAClasificacion({ reemplazar: true })` + `resultadosCerrados.emit()` (el padre recarga con el aviso, D29);
  - PARTICIPANTE_NO_ENCONTRADO o RESULTADO_NO_ENCONTRADO en la edición → aviso + a la ficha recargada (como hoy);
  - el resto, solo se muestra;
- si una lectura (clasificación o ficha) trae `estadoCompeticion === 'FINALIZADA'` con `estado()` aún EN_CURSO → `competicionFinalizada.emit()` (D28);
- `reaccionResultados` ya no se usa en el organizador (lo sigue usando el monitor).

Plantilla por nivel:
- **clasificación:** `<app-clasificacion>` con el título;
- **ficha:** "← Volver á clasificación" + `<app-ficha-equipo>`;
- **edición:** "← Volver á ficha", título `<h2 class="titulo-edicion">` "Rocainómanas · B3", la ayuda `.axuda` y `<app-edicion-bloque>` o `<app-registro-via>` (como hoy).

El `<h2>` "Resultados" de hoy desaparece: cada nivel tiene su título.

### 3.3 Clasificación (T3)

`clasificacion.util.ts` (puras):
```ts
/** D32: minúsculas, sin tildes ni diéresis; la ñ se conserva distinta de la n. */
export function normalizarBusqueda(texto: string): string;
/** RF8: filas de la categoría cuyo nombre o el de algún integrante contiene el texto; texto vacío = todas. */
export function filtrarFilas(filas: FilaClasificacion[], texto: string): FilaClasificacion[];
/** D3, D16: la categoría elegida si existe; si no (null o ya no existe), la primera; sin categorías, null. */
export function categoriaElegida(c: Clasificacion, id: number | null): CategoriaClasificacion | null;
```
`normalizarBusqueda`: `texto.trim().toLowerCase().replace(/ñ/g, '\u0000').normalize('NFD').replace(/\p{M}/gu, '').replace(/\u0000/g, 'ñ')`.

`ClasificacionComponent` (presentación, `app-clasificacion`):
- inputs: `competicionId`, `categoria: CategoriaClasificacion`, `categorias: {categoriaId, nombre}[]`, `texto`, `individual`, `finalizada`;
- outputs: `categoriaCambiada(id)`, `textoCambiado(texto)`, `elegido(equipoId)`;
- de arriba abajo:
  - `<h2>` con `clasificacion.directo` o `clasificacion.final` y `{categoria}`;
  - una fila con el selector a la izquierda y el buscador a la derecha. El selector es `role="group"` con un `<button aria-pressed>` por categoría y no se pinta con una sola (D16). El buscador es `<input type="search">` con `clasificacion.buscar` o `clasificacion.buscar_individual` como `placeholder` y `aria-label`;
  - la tabla `<table class="clasificacion">`;
- columnas:
  - `clasificacion.pos`;
  - `clasificacion.equipos` / `clasificacion.persoas` con `{n}` o `{n} de {m}`;
  - `clasificacion.integrantes` (no en individual);
  - `clasificacion.puntos`;
  - la última con `<th><span class="oculto">Accións</span></th>`;
- cada `<tr [attr.data-equipo]="f.equipoId">`:
  - posición `{n}.º`, y `<span class="etiqueta empate">Empate</span>` si `f.empate`;
  - nombre; en individual con `sinNadieDentro`, además `<span class="etiqueta pendente">Pendente</span>`;
  - integrantes `a · b`, o `<span class="suave">Sen ninguén dentro</span>`;
  - `<span class="etiqueta total">N pts</span>`;
  - `<a class="ver-ficha" [routerLink]="['/competiciones', competicionId(), 'resultados', 'equipos', f.equipoId]" (click)="$event.stopPropagation()">` "Ver ficha", solo si `!f.sinNadieDentro`. Es un enlace de verdad: se abre con Intro y también con clic central en otra pestaña. Necesita el input `competicionId`;
- la fila pulsable lleva `class="pulsable"` y `(click)` → `elegido`. El enlace es el único elemento enfocable de la fila (la fila no lleva `tabindex`, para no duplicar el foco). Las filas sin nadie no llevan `pulsable` ni enlace;
- mensajes vacíos según RF9;
- `<div class="tabla" tabindex="-1">` como contenedor del foco (T-12).

Estilos de T-9.

### 3.4 Ficha y edición (T4)

`FichaEquipoComponent` (reescrito, presentación): inputs `ficha: FichaEquipo`, `individual`, `editable` (= EN_CURSO); output `elegida(pruebaId)`.

- **Cabecera** `<section class="tarjeta cabecera-ficha">`:
  - primera línea: `<h2>` con el nombre del equipo, `<span class="etiqueta categoria">` con la categoría y, a la derecha, "Posición: 1.º" (+ "Empate") y `ficha.puntos_totais` con `<span class="etiqueta total grande">61 pts</span>`;
  - debajo, separado por un borde superior fino y con fondo `var(--fondo)`, la lista `<ul class="personas">` en **una sola columna**: una `<li>` por persona en una línea (nombre en negrita · `<span class="etiqueta total">33 pts</span>` · "Bloques: 4 / 10" · "Vías: 3 / 10"). Ocupa todo el ancho de la cabecera, no media columna, así que no se alinea con "Bloques" y "Vías" (RF11);
  - en individual, una sola línea sin nombre ni puntos: "Bloques: 7 / 12 · Vías: 0 / 0" (D19).
- **Columnas** `<div class="columnas">`, dos (`grid-template-columns: 1fr 1fr`; una por debajo de 960 px):
  - cada columna: `<h3>` `puntos.bloques` / `puntos.vias` y las tarjetas, o el aviso `participante.sen_bloques` / `participante.sen_vias`;
  - tarjeta: `<article class="tarjeta prueba" [class.pulsable]="editable()" [attr.data-prueba]="p.pruebaId">` con el número a la izquierda (`prueba.bloque` / `prueba.via`) y una fila por integrante (nombre si no es individual; nivel en gris con `nombreNivel`; `.etiqueta.hecha` `puntos.mais`, o `.etiqueta.pendente` `vias.sen_rexistrar`);
  - si `editable()`, la tarjeta entera es un `<button type="button" class="prueba-boton">` (enfocable, Intro y espacio de serie) con `aria-label` "B3, editar". Si no, un `<div>` sin rol ni `tabindex` (RF13).

**Edición** (T4): solo estilo (D11, D18):
- "← Volver á ficha" con la clase del botón de volver;
- título `<h2 class="titulo-edicion">` de 22 px en `var(--principal)`;
- `.axuda` de 14 px en `var(--texto-suave)`;
- `edicion-bloque`: las tarjetas por persona ya son `.tarjeta`; se les da el `padding` de T-9 y un ancho máximo de 640 px para que los botones no se estiren en el portátil;
- `registro-via` sin cambios.

### 3.5 Directo (T5)

`sse.util.ts`:
```ts
export interface EventoSse { evento: string; datos: string }
/** Separa el texto recibido en eventos completos (bloques acabados en línea en blanco); `resto` es lo incompleto. Ignora comentarios (":"). */
export function parsearSse(buffer: string): { eventos: EventoSse[]; resto: string };
```

`DirectoResultadosService` (instancia por `ResultadosComponent`):
```ts
/** Sube cada vez que hay que volver a leer (aviso agrupado o turno de la consulta periódica). */
readonly releer = signal(0);
/** D25: true solo si el canal está caído y la última consulta periódica falló por red. */
readonly sinConexion = signal(false);
/** Avisos de cierre que el contenedor convierte en navegación. */
readonly finalizada = signal(false);
readonly noEncontrada = signal(false);
iniciar(compId: number): void;            // abre el canal; idempotente
detener(): void;                           // aborta fetch, temporizadores y consulta
lecturaOk(): void; lecturaFallida(sinRed: boolean): void;   // el contenedor informa del resultado de cada lectura
```
Funcionamiento:
1. **Apertura.** `iniciar` llama a `fetch('/api/competiciones/{id}/resultados/directo', { headers: { Authorization: 'Bearer ' + auth.token(), Accept: 'text/event-stream, application/json' }, signal: abort.signal })`. El `fetch` se inyecta con un `InjectionToken<typeof fetch>` (`FETCH`, por defecto `globalThis.fetch.bind(globalThis)`) para poder darle un falso en los tests. **No** pasa por el interceptor de `HttpClient`: por eso pone él la cabecera y trata él el 401.
2. **Respuesta no 200.** Se lee el JSON de códigos con `extraerCodigos`:
   - 401 → `auth.logout()` (como el interceptor) y fin;
   - 409 RESULTADOS_CERRADOS → `finalizada.set(true)`;
   - 404 → `noEncontrada.set(true)`;
   - otro (403…) → fin, sin reintentos.
3. **200.** Se lee `response.body.getReader()` con `TextDecoder` y `parsearSse`:
   - `listo` → modo directo: se para la consulta periódica, `sinConexion(false)` y el reintento vuelve a empezar;
   - `cambio` → si no hay temporizador de agrupación, se pone uno de 300 ms que hace `releer.update(n => n + 1)`;
   - `estado` con FINALIZADA → `finalizada.set(true)` y `detener()`.
4. **El flujo termina o falla la red.** Modo sondeo:
   - una consulta inmediata y luego cada 10 s (`releer` sube);
   - reintento del canal a los 2, 5 y 10 s y después cada 10 s;
   - cada reintento pasa por el paso 2, así que el motivo del cierre (sesión, finalizada, eliminada) sale de la respuesta.
5. **`sinConexion`** = canal no abierto y la última `lecturaFallida(true)` (status 0) sin una `lecturaOk()` posterior.

`ResultadosComponent`:
- con `estado() === 'EN_CURSO'` y nivel clasificación o ficha → `directo.iniciar()`; con edición o FINALIZADA → `directo.detener()` (D23, RF18). `DestroyRef` → `detener()`;
- `effect` sobre `directo.releer()`: según el nivel, recarga la clasificación o la ficha **sin vaciar lo que se ve** (se sustituye al llegar la respuesta) y con el foco de T-12; informa `lecturaOk` / `lecturaFallida`;
- `effect` sobre `directo.finalizada()` → `competicionFinalizada.emit()`;
- `effect` sobre `directo.noEncontrada()` → `competicionNoEncontrada.emit()`;
- la línea `@if (directo.sinConexion()) { <p class="sen-conexion" role="status">…</p> }` encima de la tabla o de la ficha.

Plazo de RF16: el aviso sale tras el *commit*, unos 300 ms de agrupación y una lectura de la clasificación (decenas de ms en local). Queda muy por debajo de 3 s.

### 3.6 Textos (`gl.ts`)

| Clave | Valor | Cambio | Tarea |
| --- | --- | --- | --- |
| `clasificacion.directo` | `Clasificación en directo · {categoria}` | nueva | T3 |
| `clasificacion.final` | `Clasificación final · {categoria}` | nueva | T3 |
| `clasificacion.pos` | `Pos.` | nueva | T3 |
| `clasificacion.posicion` | `{n}.º` | nueva | T3 |
| `clasificacion.empate` | `Empate` | nueva | T3 |
| `clasificacion.equipos` / `clasificacion.equipos_de` | `Equipos ({n})` / `Equipos ({n} de {m})` | nuevas | T3 |
| `clasificacion.persoas` / `clasificacion.persoas_de` | `Persoas ({n})` / `Persoas ({n} de {m})` | nuevas | T3 |
| `clasificacion.integrantes` / `clasificacion.puntos` | `Integrantes` / `Puntos` | nuevas | T3 |
| `clasificacion.ver_ficha` | `Ver ficha` | nueva | T3 |
| `clasificacion.accions` | `Accións` (oculta, solo lector) | nueva | T3 |
| `clasificacion.sen_ninguen` | `Sen ninguén dentro` | nueva | T3 |
| `clasificacion.buscar` / `clasificacion.buscar_individual` | `Buscar equipo ou persoa` / `Buscar persoa` | nuevas | T3 |
| `clasificacion.categorias` | `Categorías` (nombre del grupo, solo lector) | nueva | T3 |
| `clasificacion.vacia` / `clasificacion.vacia_individual` | `Aínda non hai ningún equipo nesta categoría.` / `Aínda non hai ninguén nesta categoría.` | nuevas | T3 |
| `clasificacion.sen_coincidencias` / `clasificacion.sen_coincidencias_individual` | `Ningún equipo coincide coa busca.` / `Ningunha persoa coincide coa busca.` | nuevas | T3 |
| `ficha.volver` | `← Volver á clasificación` | nueva | T3 (se usa ya en T3) |
| `ficha.posicion` | `Posición: {n}.º` | nueva | T4 |
| `ficha.puntos_totais` | `Puntos totais` | nueva | T4 |
| `ficha.bloques` / `ficha.vias` | `Bloques: {n} / {m}` / `Vías: {n} / {m}` | nuevas | T4 |
| `ficha.editar_proba` | `{proba}, editar` (nombre accesible de la tarjeta) | nueva | T4 |
| `resultados.volver_ficha` | `← Volver á ficha` | cambia | T4 |
| `directo.sen_conexion` | `Sen conexión. A clasificación pode non estar ao día.` | nueva | T5 |
| `resultados.titulo`, `resultados.buscar`, `resultados.buscar_individual`, `resultados.volver_busca`, `resultados.ficha_axuda` | — | salen si nadie más las usa (grep antes) | T3/T4 |

Se reutilizan: `individual.estado.pendente` ("Pendente"), `puntos.pts`, `puntos.mais`, `puntos.bloques`, `puntos.vias`, `vias.sen_rexistrar`, `participante.sen_bloques`, `participante.sen_vias`, `prueba.bloque`, `prueba.via`, `nivel.bloque.*`, `nivel.via.*`, `resultados.bloque_axuda`, `erro.*` y `aviso.RESULTADOS_CERRADOS`.

## 4. Tests del front (Vitest + jsdom; estructura, no aspecto)

- **T3:**
  - `competicion.routes.spec.ts`: el *matcher* con 2, 3, 5 y 7 segmentos (`equipoId`, `pruebaId`) y `null` con `…/resultados/xxx` o `…/parellas/equipos/1`.
  - `apartados.spec.ts`: FINALIZADA con "resultados" y por defecto "resultados"; `apartadoTrasCambio('FINALIZADA')` → "resultados".
  - `clasificacion.util.spec.ts`: `normalizarBusqueda` ("Lucía" → "lucia", "ÑANDÚ" → "ñandu", "ñ" ≠ "n"); `filtrarFilas` por equipo y por integrante, sin tildes, texto vacío = todas; `categoriaElegida` (null → primera, id inexistente → primera, sin categorías → null).
  - `clasificacion.component.spec.ts`:
    - título "Clasificación en directo · Mixta" y "Clasificación final · Mixta";
    - selector con `aria-pressed`, sin "Todas", oculto con una categoría;
    - cabecera "Equipos (3)" y, con texto, "Equipos (1 de 3)"; "Persoas (12)" en individual;
    - "Empate" solo en los empatados y no en los de 0;
    - "Sen ninguén dentro" sin enlace ni `pulsable`; "Pendente" en individual; sin columna "Integrantes" en individual;
    - el clic en la fila emite el `equipoId`; "Ver ficha" es un enlace a `/competiciones/7/resultados/equipos/12` y su clic no emite otra vez;
    - mensajes de categoría vacía y sin coincidencias.
  - `resultados.component.spec.ts` (reescrito, `HttpTestingController` + `Router` espía):
    - carga `GET …/clasificacion` y muestra la primera categoría;
    - cambiar de categoría no hace petición;
    - al ir a la ficha y volver (cambiando el input `equipoId`), la categoría y el texto se conservan;
    - el nivel ficha carga `…/equipos/12` y el nivel edición `…/pruebas/5/equipos/12`;
    - edición con `estado` FINALIZADA → `navigate([... 'resultados'], { replaceUrl: true })` sin petición;
    - EQUIPO_NO_ENCONTRADO y PRUEBA_NO_ENCONTRADA → aviso + navegación con `replaceUrl`;
    - RESULTADOS_CERRADOS → `replaceUrl` a la clasificación + `resultadosCerrados`;
    - una lectura con `estadoCompeticion: 'FINALIZADA'` → `competicionFinalizada`.
  - `competicion.component.spec.ts`: en FINALIZADA abre "Resultados"; los inputs `equipoId` y `pruebaId` llegan a `<app-resultados>`.
- **T4:**
  - `ficha-equipo.component.spec.ts` (reescrito):
    - una sola `.cabecera-ficha` con nombre, categoría, "Posición: 1.º", "Empate" si lo está y "61 pts";
    - `.personas` dentro de la cabecera, con una `<li>` por persona ("33 pts", "Bloques: 4 / 10", "Vías: 3 / 10");
    - individual con una línea sin nombre ni puntos;
    - todas las pruebas por número en dos columnas; filas por integrante con "1.º intento" + "+10 pts" (`.hecha`), "Sen zona" + "+0 pts" (`.hecha`) y "Sen rexistrar" (`.pendente`); ninguna "Top" en vías;
    - individual sin nombres en las filas;
    - con `editable` cada tarjeta es un `button` que emite `elegida`; sin `editable`, ningún `button` ni `tabindex`;
    - 0 vías → aviso.
  - `resultados.component.spec.ts` (ampliado): en la edición, "← Volver á ficha", el título "Rocainómanas · B3" y la ayuda; el registro de un bloque relee la edición (como hoy); PARTICIPANTE_NO_ENCONTRADO → a la ficha recargada.
- **T5:**
  - `sse.util.spec.ts`: un evento, dos eventos en un trozo, un evento partido entre dos trozos (`resto`), comentarios ignorados, `\r\n`.
  - `directo-resultados.service.spec.ts`, con `FETCH` falso (lector controlable) y temporizadores falsos de Vitest:
    - la petición lleva `Authorization: Bearer <token>` y la dirección no lleva el token;
    - `listo` → sin consulta periódica;
    - dos `cambio` en 100 ms → un solo `releer` a los 300 ms;
    - `estado` FINALIZADA → `finalizada`;
    - flujo terminado → `releer` inmediato y cada 10 s, y reintento a los 2 s;
    - al volver `listo`, para la consulta;
    - respuesta 401 → `logout`; 409 → `finalizada`; 404 → `noEncontrada`;
    - `sinConexion` solo con el canal caído y `lecturaFallida(true)`, y vuelve a false con `lecturaOk()`;
    - `detener()` aborta y no deja temporizadores.
  - `resultados.component.spec.ts` (ampliado, con el servicio de directo falso):
    - `releer` en la clasificación vuelve a pedir `…/clasificacion` y conserva la categoría, el texto y el foco en "Ver ficha" del mismo equipo aunque cambie de fila (y, si desaparece, en el contenedor);
    - en la ficha pide la ficha;
    - en la edición no se inicia el directo;
    - en FINALIZADA no se inicia;
    - `finalizada` → `competicionFinalizada`;
    - la línea "Sen conexión…" con `role="status"` aparece y desaparece;
    - la tabla no tiene `aria-live`.

## 5. Comprobación manual (no es tarea de código)

Al terminar T5, Jorge comprueba en http://localhost:4200 en el ordenador (ventana de 1280 px o más), con su sesión iniciada y una competición de prueba EN_CURSO con dos o tres categorías, equipos con y sin nadie dentro y otra individual, comparando con `bocetos/Clasificacion.jpg`, `FichaEquipo.jpg` y `EdicionProba.png` (salvo las diferencias que la spec dice que no valen):
- **Clasificación:** selector de categorías, buscador, tabla con posiciones, "Empate", equipos a 0 con posición, "Sen ninguén dentro", efecto al pasar el ratón y foco con el tabulador.
- **Ficha:** una sola cabecera con el resumen por persona en líneas (no en dos tarjetas alineadas con las columnas), dos columnas con todas las pruebas, tarjetas con efecto al pasar el ratón y abriendo la edición; "Atrás" del navegador y recargar en cada nivel.
- **Edición:** el título visible, la ayuda gris y los botones como siempre.
- **Directo con dos navegadores:**
  - en el móvil (o en otra ventana privada) un participante marca un bloque, y la clasificación y la ficha del organizador cambian en menos de 3 s, sin recargar;
  - parando el back un momento, aparece "Sen conexión…" y, al volver, desaparece y todo se pone al día;
  - en las herramientas del navegador (Red), la petición `directo` lleva la cabecera `Authorization` y la dirección no lleva el token.
- **Finalizar:** desde otra pestaña, la primera pasa a "Clasificación final" sola y la ficha queda en solo lectura; al entrar de nuevo en la competición FINALIZADA se abre "Resultados".

Si con el proxy de desarrollo de Angular los eventos llegasen en bloque (búfer), se anota: en producción lo evita la cabecera `X-Accel-Buffering: no` y, en Nginx, `proxy_buffering off` en la ruta `/api/` (configuración del despliegue, fuera de esta spec).
