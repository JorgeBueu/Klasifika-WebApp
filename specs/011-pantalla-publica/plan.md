# Plan - 011-pantalla-publica

Spec: `specs/011-pantalla-publica/spec.md` (v4, aprobada por Jorge el 23/11/2026; **v7, aprobada el 24/11/2026**). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/011-pantalla-publica`, desde `develop`.

**v7:** los cambios D71 a D78 (pestaña "Público", dos ligazóns, descripciones, entrada de las filas y pantalla del logotipo) son **solo de front** y van en el **apartado 7**, con las tareas T6 a T10. Los apartados 0 a 6 describen T1 a T5, ya hechas. Lo que la v7 deja sin efecto en ellos se anota allí con "(v7: …)".

**Cambian el back y el front.**
- **Back:** código público por competición, lectura pública sin credencial, canal público (SSE) con máximo de 500 por competición, cierre de los canales al eliminar la competición, `X-Robots-Tag` y datos de la ligazón para el organizador.
- **Front:** página pública del móvil, modo pantalla (carrusel, cortinilla, animaciones, QR, controles, pantalla encendida), tarjeta "Clasificación pública" del organizador y textos de privacidad.
- **Una migración:** `V7__codigo_publico` (Java, P2).
- **Tres códigos de error nuevos:** CLASIFICACION_PUBLICA_NO_ENCONTRADA (404), CLASIFICACION_PUBLICA_CADUCADA (410) y DIRECTO_COMPLETO (503).
- **Una dependencia nueva en el front:** `qrcode-generator` (P20).

Sigue los patrones de la 009 y la 010:
- **back:** controlador fino → servicio con `@Transactional` → componentes; errores como `NegocioException` con un código de `CodigoError`; lógica sin base de datos en clases estáticas puras (como `PlazoLectura`); avisos con `ApplicationEventPublisher` + `@TransactionalEventListener(AFTER_COMMIT)` sobre `CambioCompeticion`; un canal por tipo de público (`CanalDirecto`, `CanalParticipante` y ahora `CanalPublico`), con constructor de paquete para los tests; IT con `@SpringBootTest` + MockMvc contra `klasifika_test`, con `DatosPrueba`, `ClienteApi` y `RelojPrueba`;
- **front:** componentes *standalone* con signals; contenedores que llaman y hijos de presentación; lógica pura en `*.util.ts`; textos en `gl.ts`; `fetch` inyectable con `FETCH` y `parsearSse` de `core/directo`; azar inyectable (`ALEATORIO`, 010); tests con Vitest + jsdom, `HttpTestingController` y temporizadores falsos.

Sin Testcontainers, k6 ni GitHub Actions. La memoria del TFC no se toca en esta spec (D14).

## 0. Decisiones de Jorge sobre el plan

La spec no fija estas cuatro cosas, que cambian lo que se ve. **Jorge aceptó las cuatro propuestas el 23/11/2026**; se aplican en T3 (PA1, PA2), T4 (PA4) y T5 (PA3). **No quedan preguntas abiertas en el plan.**

- **PA1 - decisión de Jorge (23/11/2026) (tarjeta del organizador en FINALIZADA con `fecha_fin` vacía).** D59 dice "A ligazón pública caducou o DD/MM/AAAA", pero con `fecha_fin` vacía (dato anómalo, D57 de la 010) no hay fecha. **Propuesta:** "A ligazón pública caducou.", sin fecha (texto nuevo `ligazon.caducada_sen_data`). Alternativa: no mostrar la tarjeta.
- (v7: PA2 queda sustituida por la pestaña "Público", D72, apartado 7.)
- **PA2 - decisión de Jorge (23/11/2026) (sitio exacto de la tarjeta).** RF26 dice "en Datos básicos, junto al interruptor" y "en Resultados". **Propuesta:**
  - en "Datos básicos" (INSCRIPCION_ABIERTA), una tarjeta propia justo debajo de la del interruptor, también fuera del formulario;
  - en "Resultados" (EN_CURSO y FINALIZADA), solo en el nivel de la clasificación, encima de la tabla (debajo del aviso de publicación en FINALIZADA); no en la ficha ni en la edición.

  Alternativa: dentro de la misma tarjeta del interruptor, y en todos los niveles de "Resultados".
- **PA3 - decisión de Jorge (23/11/2026) (filas del 1.º al 3.º con fondo más claro, como el boceto).** La spec toma del boceto la primera posición en naranja, pero no dice nada del fondo más claro de las tres primeras filas. **Propuesta:** todas las filas iguales (no se inventa nada que la spec no pida). Alternativa: las tres primeras posiciones con el fondo más claro del boceto.
- **PA4 - decisión de Jorge (23/11/2026) (forma de la dirección).** **Propuesta:** `https://<servidor>/p/K7M4XQ2ABCDE` y `…/p/K7M4XQ2ABCDE/pantalla` (corta: el QR sale menos denso y cabe mejor en Instagram), como la del código de equipo (`/c/K7M4XQ`). Alternativa: `/clasificacion/<código>`.

## 1. Decisiones técnicas

### Back

- **P1. El código público en una clase pura** `CodigoPublico` (`service/CodigoPublico.java`):
  ```java
  public final class CodigoPublico {
      public static final int LONGITUD = 12;                       // D35
      /** 12 caracteres de CodigoEquipo.ALFABETO con SecureRandom (nextInt(31), sin sesgo). */
      public static String nuevo();
      /** true si son 12 caracteres del alfabeto (mayúsculas exactas). */
      public static boolean valido(String codigo);
  }
  ```
  **El constructor de `Competicion` lo asigna** (`this.codigoPublico = CodigoPublico.nuevo()`). Así cualquier competición nueva lo tiene: la de `CompeticionService.crear` y también las de `DatosPrueba`, `CategoriaIT` y `GuardadoConfiguracionIT`, que crean entidades a mano y no cambian. Columna `codigo_publico` con getter y **sin setter** (no cambia nunca, D38).
  - Un solo intento, sin reintentar si choca con otro código: con 31¹² (unos 8·10¹⁷) combinaciones, un choque entre miles de competiciones es prácticamente imposible. Si ocurriera, la restricción única haría fallar "Crear" con el error genérico, sin guardar nada.
  - Alternativa descartada: un bean generador con reintentos, como `GeneradorCodigoEquipo` + `ReintentoCodigoEquipo`. Allí se justifica por los 6 caracteres; aquí sería código sin uso.
- **P2. Migración en Java** `V7__codigo_publico` (`back/src/main/java/db/migration/V7__codigo_publico.java`, `extends BaseJavaMigration`). Flyway encuentra las clases Java del paquete `db.migration` en la misma ubicación por defecto que los `.sql`. Pasos, en la misma transacción:
  1. `ALTER TABLE competicion ADD COLUMN codigo_publico VARCHAR(12)`;
  2. por cada `id` existente, `UPDATE … SET codigo_publico = ?` con `CodigoPublico.nuevo()`;
  3. `ALTER … SET NOT NULL`;
  4. `ADD CONSTRAINT uk_competicion_codigo_publico UNIQUE (codigo_publico)`;
  5. `ADD CONSTRAINT ck_competicion_codigo_publico CHECK (codigo_publico ~ '^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{12}$')`.

  Así las competiciones existentes reciben un código igual de aleatorio que las nuevas (RF1).

  Alternativa descartada: una migración SQL con `random()` de PostgreSQL. No es un generador seguro, y `gen_random_bytes` necesita la extensión `pgcrypto`.
- **P3. Lectura pública en un servicio propio** `ClasificacionPublicaService` (`service/`):
  - `leer(String codigo)` con `@Transactional(readOnly = true, isolation = REPEATABLE_READ)`, como la 009 y la 010 (RF3, lectura coherente);
  - reutiliza `CalculoClasificacion.calcularParaParticipante(c)` (sin "Pendente" y sin huecos, D15, D39) y los DTO `CategoriaParticipanteDto` / `FilaParticipanteDto` (id, nombre, posición, empate, puntos; D65);
  - no recibe nada de la sesión: no hay "equipo propio".
- **P4. Validez de la dirección con `PlazoLectura`** (RF8, D36):
  - CLASIFICACION_PUBLICA_CADUCADA si `estado == FINALIZADA && !PlazoLectura.vigente(estado, fechaFin, ahora)`; eso incluye `fecha_fin` vacía (D57 de la 010);
  - `caducaEn = PlazoLectura.cierre(fechaFin)` (primer instante que ya no vale), solo en FINALIZADA con `fecha_fin` (D45).

  Sin clases nuevas para el plazo.
- **P5. Ruta pública y seguridad** (RF32, D54). Rutas `GET /api/publica/{codigo}/clasificacion` y `GET /api/publica/{codigo}/directo`. En `SecurityConfig`:
  - `.requestMatchers(HttpMethod.GET, "/api/publica/**").permitAll()`;
  - `resolutorDeToken()` devuelve `null` también para `/api/publica/`, como para `/api/entrada/`. Así una cabecera `Authorization` válida, caducada o basura se ignora y nunca da 401 ni 403.
- **P6. `X-Robots-Tag: noindex` con un filtro** `FiltroNoIndexar` (`config/`, `OncePerRequestFilter`, registrado con `FilterRegistrationBean` para `/api/publica/*`). Pone la cabecera **antes** de seguir la cadena, así la llevan también las respuestas de error (404, 410, 503) (RF32, D61). Alternativa descartada: ponerla en el controlador, porque los errores salen del `ManejadorErrores` sin ella.
- **P7. Canal público en una clase nueva** `CanalPublico` (`directo/CanalPublico.java`), separada de las otras dos. Las reglas son otras:
  - sin sesión que validar;
  - tipos `clasificacion` / `visibilidad`;
  - máximo de 500 suscripciones por competición;
  - cierre al eliminar la competición.

  Copia de `CanalParticipante` la agrupación de 1 s, el latido de 25 s, los hilos virtuales y el cierre programado. Se explica en 2.4. Alternativa descartada: generalizar `CanalParticipante`, que pondría en riesgo los tests de la 010.
- **P8. Evento de competición eliminada.** `CambioCompeticion.Tipo` añade `ELIMINADA`, con la fábrica `eliminada(Long competicionId)` (`equipoId` null, `oculta` false). `CompeticionService.eliminar` lo publica al final (llega tras el commit). `CanalPublico` cierra todas las suscripciones de esa competición **sin enviar nada** (RF7, D60): el cliente ve el flujo cortado, relee y recibe 404. `CanalDirecto` y `CanalParticipante` lo ignoran (sus `switch` son sentencias sobre el enum: un caso nuevo no les obliga a nada; se comprueba en sus tests que no cambia nada).
- **P9. Apertura del canal con el bloqueo de la fila** (como `abrirDirecto` de la 010). `CompeticionRepository.findParaModificarPorCodigoPublico(codigo)` (`FOR UPDATE`) hace que abrir y "Finalizar"/"Publicar"/"Eliminar" vayan uno detrás de otro. O la suscripción entra antes y recibe el aviso y el cierre, o llega después y recibe RESULTADOS_CERRADOS o 404. Con 500 aperturas a la vez, cada bloqueo dura milisegundos (riesgo 2).
- **P10. Datos de la ligazón para el organizador** (RF2, D59, PA1). Record nuevo `LigazonPublicaDto(String codigo, Instant caducaEn, LocalDate ultimoDia, boolean caducada)`, añadido **al final** de `CompeticionDetalleDto` como `ligazonPublica`:
  - `caducaEn`: `PlazoLectura.cierre(fechaFin)` en FINALIZADA con `fecha_fin`; si no, `null`;
  - `ultimoDia`: el día local (Europe/Madrid) de `caducaEn` menos uno (el "DD/MM/AAAA" de D59);
  - `caducada`: `estado == FINALIZADA && !vigente(...)`.

  `DetalleCompeticion` recibe el `Clock`. El código está en el DTO del organizador, que ya exige el rol ORGANIZADOR y la organización (ningún otro rol lo recibe, RF2).

### Front

- **P11. Rutas públicas fuera de los marcos** (`app.routes.ts`, antes del bloque de `MarcoParticipanteComponent`):
  ```ts
  { path: 'p/:codigo', component: ClasificacionPublicaComponent },
  { path: 'p/:codigo/pantalla', component: PantallaPublicaComponent },
  ```
  Sin guardas ni marco (ni cabecera del participante ni barra del organizador). El `codigo` llega como input (`withComponentInputBinding`, ya activo). `enlacePublico(codigo)` en `core/publica/enlace-publico.ts` = `${location.origin}/p/${codigo}`, como `enlaceCodigo` de la 002 (PA4).
- **P12. Sin token en lo público** (D54). `authInterceptor` añade `req.url.startsWith('/api/publica/')` a la lista de rutas que no toca (ni pone el token ni cierra la sesión con un 401). `participanteInterceptor` ya solo actúa en `/api/participante/`. El canal se abre con `fetch` sin `Authorization`.
- **P13. Un "seguimiento" por pantalla** `SeguimientoPublicoService` (`features/publica/seguimiento-publico.service.ts`, `@Injectable()` en `providers` de cada uno de los dos componentes). Orquesta qué hacer en cada estado:
  - lecturas;
  - canal (`DirectoPublicoService`);
  - consulta cada 10 s;
  - relectura cada 10 min;
  - temporizador de la fecha límite;
  - hora y punto gris.

  Las dos pantallas solo pintan sus signals. Se detalla en 3.3. Alternativa descartada: meter esa lógica en cada componente (se duplicaría entre el móvil y la pantalla).
- **P14. Canal público** `DirectoPublicoService` (`features/publica/directo-publico.service.ts`, `@Injectable()`), con el esqueleto de `DirectoParticipanteService`: `fetch` + `parsearSse`, reintentos, consulta cada 10 s, retardo aleatorio de 0 a 500 ms con `ALEATORIO` y relectura al recibir `listo` (D71 de la 010). Diferencias:
  - sin cabecera `Authorization`;
  - **vigilante de 60 s**: cualquier trozo recibido (evento o latido) lo reinicia; si salta, se aborta el `fetch` y se trata como canal caído (D50);
  - **503 DIRECTO_COMPLETO**: consulta cada 10 s y reintento del canal cada 60 s, sin contar como "sin red" (D67);
  - **409 RESULTADOS_CERRADOS**: una relectura y sin reintento (D46);
  - **404 / 410**: aviso `fin` al seguimiento, que para todo (RF16).
- **P15. Lista del móvil compartida con el participante.** El selector y la lista de `ClasificacionParticipanteComponent` pasan a dos componentes de presentación en `shared/clasificacion/`:
  - `SelectorCategoriasComponent`: inputs `categorias`, `elegida`; output `elegir`;
  - `ListaClasificacionMovilComponent`: inputs `filas`, `propioId: number | null`, `individual`.

  El participante pasa su `equipoId` y la página pública, `null` (sin fila resaltada, D3). El HTML y las clases no cambian, así los tests de la 010 siguen pasando. Alternativa descartada: copiar el HTML y los estilos en la página pública (dos sitios que mantener iguales).
- **P16. Carrusel como lógica pura** `carrusel.util.ts` (`features/publica/`):
  ```ts
  export type Paso = { tipo: 'cortinilla'; categoriaId: number } | { tipo: 'pagina'; categoriaId: number; pagina: number };
  export function conEquipos(c: CategoriaPublica[]): CategoriaPublica[];                       // D49
  export function paginas(filas: number, porPagina: number): number;                          // ceil, mínimo 1
  export function arrancar(cats: CategoriaPublica[]): Paso | null;                             // D48, C8: null = sin carrusel
  export function siguiente(p: Paso, cats: CategoriaPublica[], porPagina: number): Paso | null; // C1, C3, RF20
  export function trasLectura(p: Paso, cats: CategoriaPublica[], porPagina: number): Paso | null; // D26, D49
  export function duracionMs(p: Paso): number;                                                  // 2000 / 10000
  ```
  El componente solo programa un `setTimeout(duracionMs(paso))` y aplica `siguiente`. Cada regla de C1 a C8 y de D48/D49 es un caso de test sin DOM. Alternativa descartada: la lógica dentro del componente, que solo se podría probar con DOM y temporizadores.
- **P17. Filas por página medidas, no supuestas** (C2, D52). La zona de las filas tiene altura fija en CSS (`calc(100vh - cabecera - título)`) y cada fila, una altura fija en `px` (P19). Un `ResizeObserver` sobre esa zona calcula `porPagina = floor(alto / altoFila)`. Cuando cambia (redimensionar, entrar o salir de pantalla completa), se va a la página 0 de la categoría actual, sin cortinilla, y se reinician los 10 s (RF24). En jsdom el observador se sustituye con el token `OBSERVAR_TAMANO` (función `(el, cb) => desconectar`).
- **P18. Animaciones con FLIP y sin librería** (RF22, D53):
  - **Qué se anima:** antes de aplicar una lectura con la página visible, `cambiosAnimables(anteriores, nuevas)` (función pura en `animaciones.util.ts`) devuelve qué ids cambiaron sus puntos, cuáles entran y cuáles salen de la página.
  - **Deslizar:** se guardan las posiciones (`getBoundingClientRect`) de las filas por `data-equipo`, se pinta y, en `afterNextRender`, cada fila que se movió se anima con `element.animate([{ transform: 'translateY(Δ)' }, { transform: 'none' }], 800 ms)`. Si `element.animate` no existe (jsdom), no se anima.
  - **Contar:** los puntos que cambiaron cuentan del valor viejo al nuevo con `requestAnimationFrame` en 800 ms (≤ 1 s, D28). El valor final es siempre el del servidor (RF29).
  - **Destellar:** la clase `destella` (animación CSS de 2 s en el naranja de acento) solo en los que cambiaron sus puntos.
  - **Entrar y salir:** las filas que entran o salen, con un fundido de 300 ms.
  - **Reducir movimiento:** con `MENOS_MOVIMIENTO()` (token con un signal que escucha `matchMedia('(prefers-reduced-motion: reduce)')`), nada de lo anterior y el cambio de página por corte (RF23).
- **P19. Medidas del modo pantalla en `px` fijos** (D52; escalado del sistema al 100 %):

  | Elemento | 1920 × 1080 y 1280 × 720 |
  | --- | --- |
  | Cabecera (organización, competición, estado, QR, logotipo) | 176 px de alto |
  | Nombre de la competición | 64 px |
  | Título de la categoría + indicador "1/2" | 72 px de alto (48 px de letra) |
  | Fila | 64 px de alto, letra de 40 px (posición, nombre y puntos); "pts" a 24 px (60 %) en `--pp-suave` |
  | Textos de estado de D7, D31 y D49 | 64 px |
  | Cortinilla | categoría 160 px, competición 56 px |
  | QR | 160 × 160 px en la cabecera, a la derecha, antes del logotipo, con "Síguea no teu móbil" (20 px) a la izquierda |

  Cuentas: 1080 − 176 − 72 − 48 (márgenes) = 784 → **12 filas**; 720 − 176 − 72 − 48 = 424 → **6 filas**. Están en los rangos de D52 (10-14 y 6-9). La letra no cambia al repaginar. En 1280 × 720 el QR baja a 120 × 120 px con `@media (max-height: 800px)`, y la letra de las filas sigue en 40 px (≥ 28 px).

  Colores en variables locales del componente, tomados de `bocetos/fuentes/PantallaPublica.dc.html`: `--pp-fondo`, `--pp-tarjeta`, `--pp-texto`, `--pp-suave`, `--pp-naranja` (posición en 1.º, D53), `--pp-verde` (nombre de la categoría).
- **P20. QR con `qrcode-generator`** (MIT, sin dependencias, unos 20 kB). `QrComponent` (`shared/qr.component.ts`, input `texto`) genera la matriz con `qrcode(0, 'M')` y la pinta como **SVG en línea** (un `<rect>` por módulo oscuro, `shape-rendering="crispEdges"`, fondo blanco y margen de 4 módulos). Todo en el navegador: la dirección no sale a ningún servicio (D37). `role="img"` y `aria-label` con la dirección. Alternativa descartada: `qrcode` (más grande y pensado también para Node).
- **P21. Pantalla encendida** (D29, RF18): token `BLOQUEO_PANTALLA` (por defecto `() => navigator.wakeLock?.request('screen')`). Se pide al entrar y otra vez en `visibilitychange` cuando la pestaña vuelve a estar visible (el navegador lo suelta al ocultarla). Si no existe o falla, nada.
- **P22. Controles que se ocultan** (D20, D64): `pointermove`, `pointerdown` y `touchstart` en el componente muestran los controles y reinician un `setTimeout` de 3 s. Al vencer, `controlesVisibles = false` y el anfitrión lleva `cursor: none`. "Pantalla completa" usa `document.documentElement.requestFullscreen()` / `document.exitFullscreen()` y escucha `fullscreenchange` para el texto del botón.
- **P23. `noindex` en la página** (D30, RF11): las dos pantallas añaden `<meta name="robots" content="noindex">` con el servicio `Meta` de Angular al iniciar y lo quitan en `DestroyRef`, así el resto de la aplicación no cambia.
- **P24. La hora** (D41): `horaEnMadrid(fecha: Date): string` (`HH:MM`, `Intl` con `Europe/Madrid`, `hourCycle: 'h23'`) en `core/fecha/fecha-madrid.ts`. El seguimiento tiene un `setInterval` de 1 s que actualiza `ahora`, y `hora = sinConexion() ? ultimaConConexion : ahora`. `ultimaConConexion` se actualiza con cada lectura correcta y con cada trozo recibido del canal.

## 2. Back

### 2.1 Estructura (`back/src/main/java` y tests)

```
db/migration/V7__codigo_publico.java              NUEVO  (P2)
com/klasifika/service/CodigoPublico.java          NUEVO  (P1)
entity/Competicion.java                           + codigoPublico (asignado en el constructor, sin setter)
repository/CompeticionRepository.java             + findByCodigoPublico (join fetch organizacion), + findParaModificarPorCodigoPublico (FOR UPDATE)
dto/ClasificacionPublicaDto.java                  NUEVO  (2.2)
dto/LigazonPublicaDto.java                        NUEVO  (P10)
dto/CompeticionDetalleDto.java                    + LigazonPublicaDto ligazonPublica (al final)
service/DetalleCompeticion.java                   + Clock; rellena ligazonPublica (P10)
service/ClasificacionPublicaService.java          NUEVO  leer(codigo), abrirDirecto(codigo) (P3, P4, P9)
service/CambioCompeticion.java                    + Tipo.ELIMINADA, eliminada(Long) (P8)
service/CompeticionService.java                   eliminar publica ELIMINADA (P8)
controller/ClasificacionPublicaController.java    NUEVO  GET /api/publica/{codigo}/clasificacion y /directo
config/SecurityConfig.java                        permitAll GET /api/publica/**; el resolutor ignora la cabecera (P5)
config/FiltroNoIndexar.java                       NUEVO  (P6) + su FilterRegistrationBean
directo/CanalPublico.java                         NUEVO  (P7, 2.4)
error/CodigoError.java                            + CLASIFICACION_PUBLICA_NO_ENCONTRADA, CLASIFICACION_PUBLICA_CADUCADA, DIRECTO_COMPLETO
test: service/CodigoPublicoTest.java (NUEVO), MigracionCodigoPublicoIT.java (NUEVO), ClasificacionPublicaIT.java (NUEVO),
      directo/CanalPublicoTest.java (NUEVO), DirectoPublicoIT.java (NUEVO), ClientePublico.java (NUEVO, atajos),
      MigracionInscripcionIT / MigracionVersionIT / MigracionesIT (INSERT con codigo_publico, 2.6),
      CanalDirectoTest y CanalParticipanteTest (+ ELIMINADA no hace nada)
```

### 2.2 Contratos de API nuevos o modificados

| Operación | Petición | Respuesta 2xx | Errores, en orden |
| --- | --- | --- | --- |
| **Clasificación pública** (nueva) | `GET /api/publica/{codigo}/clasificacion`, sin credencial (la cabecera, si llega, se ignora) | 200 `ClasificacionPublicaDto`, con `X-Robots-Tag: noindex` | 404 CLASIFICACION_PUBLICA_NO_ENCONTRADA (formato no válido, inexistente o competición eliminada) → 410 CLASIFICACION_PUBLICA_CADUCADA. Sin límite de intentos (D44) |
| **Canal público** (nueva) | `GET /api/publica/{codigo}/directo`, `Accept: text/event-stream, application/json` | 200 `text/event-stream` | 404 → 410 → 409 RESULTADOS_CERRADOS (BORRADOR, INSCRIPCION_ABIERTA o FINALIZADA publicada) → 503 DIRECTO_COMPLETO (500 abiertos) |
| Detalle de la competición (modificada) | `GET /api/competiciones/{id}` y todas las que devuelven `CompeticionDetalleDto` | + `ligazonPublica` | Sin cambios |
| Eliminar competición (modificada) | `DELETE /api/competiciones/{id}` | Sin cambios | Sin cambios; tras el commit, cierra los canales públicos (P8) |

```json
// ClasificacionPublicaDto, EN_CURSO visible
{ "competicion": "San Granito 2027", "organizacion": "Espazo de Escalada Bonobo", "individual": false,
  "estado": "EN_CURSO", "oculta": false, "caducaEn": null,
  "categorias": [ { "categoriaId": 3, "nombre": "Mixta",
                    "equipos": [ { "equipoId": 12, "nombre": "Rocainómanas", "posicion": 1, "empate": false, "puntos": 61 } ] } ] }
// oculta (RF4) o antes de empezar (RF5): categorias = []; en FINALIZADA, caducaEn con el instante de cierre
{ "competicion": "San Granito 2027", "organizacion": "…", "individual": false, "estado": "FINALIZADA",
  "oculta": true, "caducaEn": "2027-06-27T22:00:00Z", "categorias": [] }
// ligazonPublica en CompeticionDetalleDto
{ "codigo": "K7M4XQ2ABCDE", "caducaEn": "2027-06-27T22:00:00Z", "ultimoDia": "2027-06-27", "caducada": false }
```

`ClasificacionPublicaService`:
```java
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public ClasificacionPublicaDto leer(String codigo) {
    Competicion c = cargar(codigo);                                    // 404 si !CodigoPublico.valido o no existe
    comprobarVigente(c);                                               // 410 (P4)
    boolean conDatos = !c.isClasificacionOculta()
            && (c.getEstado() == EN_CURSO || c.getEstado() == FINALIZADA);
    return new ClasificacionPublicaDto(c.getNombre(), c.getOrganizacion().getNombre(),
            c.getPersonasPorEquipo() == 1, c.getEstado().name(), c.isClasificacionOculta(), caducaEn(c),
            conDatos ? calculo.calcularParaParticipante(c) : List.of());
}

@Transactional
public SseEmitter abrirDirecto(String codigo) {
    Competicion c = /* CodigoPublico.valido + findParaModificarPorCodigoPublico, si no 404 */;
    comprobarVigente(c);                                               // 410
    boolean abierto = c.getEstado() == EN_CURSO
            || (c.getEstado() == FINALIZADA && c.isClasificacionOculta());
    if (!abierto) throw RESULTADOS_CERRADOS (409);
    Instant fin = c.getEstado() == FINALIZADA ? PlazoLectura.cierre(c.getFechaFin()) : null;
    return canal.abrir(c.getId(), fin);                                // 503 DIRECTO_COMPLETO si ya hay 500
}
```
El controlador del canal pone `Cache-Control: no-cache, no-transform` y `X-Accel-Buffering: no` y no declara `produces` (como la 009 y la 010). La lectura no toma el bloqueo: es una lectura coherente sin escribir.

### 2.3 Seguridad

- `SecurityConfig`: `.requestMatchers(HttpMethod.GET, "/api/publica/**").permitAll()` antes de `anyRequest()`. El resolutor de token devuelve `null` si la URI empieza por `/api/entrada/` **o** por `/api/publica/`.
- El ASYNC del cierre del SSE ya está permitido (009).
- CORS no cambia: el front se sirve desde el mismo origen (proxy en desarrollo, Nginx en producción).

### 2.4 Canal público (`CanalPublico`): cómo funciona, explicado

```java
@Component
public class CanalPublico {
    public static final int MAXIMO_POR_COMPETICION = 500;          // D55
    public SseEmitter abrir(long competicionId, Instant fin);      // 503 DIRECTO_COMPLETO si ya hay MAXIMO
    @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)
    public void alCambiar(CambioCompeticion e);
    @Scheduled(fixedRate = 25_000) public void latido();
    public int suscriptores(long competicionId);                   // para los tests
}
```
- **Constructores:** el público para Spring y uno de paquete para los tests, con `Executor envios`, `ScheduledExecutorService programador`, `LongFunction<SseEmitter> fabrica`, `LongSupplier milis` e `int maximo` (los tests usan 2).
- **Suscripción:** `{ emisor, EnumSet<TipoAviso> pendientes, ultimoEnvio, envioPendiente, envioProgramado, cierre, cerrada }`, en `ConcurrentHashMap<Long, Set<Suscripcion>>`. Es la misma estructura de `CanalParticipante`, sin participante, equipo ni resumen.
- **Máximo** (RF31): `abrir` comprueba y añade dentro de un `synchronized` sobre el conjunto de esa competición (que se crea con `computeIfAbsent`). Si ya hay `maximo`, lanza `NegocioException(SERVICE_UNAVAILABLE, DIRECTO_COMPLETO)` sin crear el emisor. Las suscripciones abiertas no se tocan, y al cerrarse una vuelve a haber hueco.
- **Al abrir:** envía `listo`, pone un tiempo máximo de 1 h y, si `fin != null` (FINALIZADA oculta), programa el cierre para `fin` (RF6).

**Qué recibe cada suscripción** (`TipoAviso { CLASIFICACION, VISIBILIDAD }`, en JSON `"clasificacion"`, `"visibilidad"`):

| Evento | Qué se envía |
| --- | --- |
| CAMBIO, visible | `clasificacion` (agrupado) |
| CAMBIO, oculta | nada (RF6) |
| VISIBILIDAD (solo EN_CURSO, 010) | `visibilidad` (agrupado) |
| PUBLICADA | `cambio` `{"tipos":["visibilidad"]}` **sin esperar** y cierre de todas (RF6, D46) |
| FINALIZADA | `estado` `{"estado":"FINALIZADA"}` **sin esperar**, se descarta lo pendiente y se cierran todas |
| ELIMINADA | cierre de todas **sin enviar nada** (RF7, D60) |

- **Agrupación** (RF33/D67 de la 010): idéntica a `CanalParticipante.encolar/volcar`, sin la comprobación de sesión.
- **Latido:** comentario `:` cada 25 s a todas (D50: el cliente da el canal por caído a los 60 s sin recibir nada).
- **Aislamiento:** los avisos se reparten por id de competición y solo llevan tipos. Pedir al interruptor el valor que ya tiene no publica evento (010), así que no llega nada (D58 de la 010).

**Mensajes:**

| Evento | Datos | Cuándo |
| --- | --- | --- |
| `listo` | `{}` | Al abrir (el cliente relee una vez con el retardo, D71 de la 010) |
| `cambio` | `{"tipos":[...]}` | Aviso agrupado (≤ 1 por segundo); al publicar, `["visibilidad"]` y cierre |
| `estado` | `{"estado":"FINALIZADA"}` | Al finalizar; justo después se cierra |
| comentario `:` | — | Cada 25 s |

Plazo de 3 s (D51): *commit* → ≤ 1 s de agrupación → 0 a 0,5 s de retardo en el cliente → una lectura → pintado en la página visible.

### 2.5 Tests del back

- **`CodigoPublicoTest`** (JUnit puro): `nuevo()` da 12 caracteres del alfabeto; 10 000 códigos sin repetir; `valido` acepta uno bueno y rechaza 11 o 13 caracteres, minúsculas, "0", "O", "1", "I", "L" y `null`.
- **`MigracionCodigoPublicoIT`** (patrón de `MigracionResultadosIT`):
  - se migra hasta V6, se insertan dos competiciones y se termina de migrar: las dos tienen un código válido y distinto;
  - un `INSERT` sin `codigo_publico` falla (NOT NULL); dos iguales fallan (`uk_competicion_codigo_publico`); uno con "abc" falla (`ck_…`).
- **`ClasificacionPublicaIT`** (nuevo, `@Import(RelojPrueba.Config)`). San Granito por parejas con Mixta (Rocainómanas con Marta y Lucía; As Xabarinas; Os do Morrazo sin nadie), Feminina (Gatas do Granito) y Masculina vacía; y una individual con Antón "Pendente", Brais y Carla.
  - **Sin credencial** en cada estado:
    - BORRADOR e INSCRIPCION_ABIERTA (también ocultas) → 200 con `categorias: []` y `oculta` real;
    - EN_CURSO visible → categorías en orden, con las posiciones y los puntos iguales a los del organizador;
    - EN_CURSO oculta → sin categorías;
    - FINALIZADA oculta y publicada → con `caducaEn`.
  - **Contenido:**
    - el JSON no contiene "Marta", "Lucía", `integrantes` ni `sinNadieDentro`;
    - sí trae `equipoId`;
    - Os do Morrazo aparece con 0 pts;
    - en la individual, "1.º Brais · 2.º Carla", sin Antón.
  - **Cabecera:**
    - con el JWT del organizador, uno caducado, la sesión de Marta o `Bearer basura`, la respuesta es la misma 200 que sin cabecera;
    - todas las respuestas (200, 404 y 410) llevan `X-Robots-Tag: noindex`.
  - **Errores:**
    - "abc", 12 caracteres inexistentes y una competición eliminada → 404;
    - reloj en 2027-06-27T21:59:59Z → 200; 2027-06-27T22:00:00Z → 410 (finalizada el 12/06/2027 19:00Z);
    - FINALIZADA con `fecha_fin` vacía (`DatosPrueba.ponerEstado`) → 410;
    - 50 códigos inexistentes seguidos → 404 los 50 y uno válido después → 200 (D44).
  - **Organizador:** `GET /api/competiciones/{id}` trae `ligazonPublica.codigo` igual al de la competición; en FINALIZADA, `caducaEn`, `ultimoDia` "2027-06-27" y `caducada` false; con el reloj pasado, `caducada` true; con `fecha_fin` vacía, `caducada` true y `ultimoDia` null.
- **`CanalPublicoTest`** (JUnit puro, emisores falsos, programador manual, `maximo = 2`):
  - `abrir` envía `listo`;
  - CAMBIO visible → `["clasificacion"]`; oculta → nada;
  - dos CAMBIO en el mismo segundo → uno enseguida y otro al cumplirse el segundo, juntos;
  - VISIBILIDAD → `["visibilidad"]`;
  - PUBLICADA → aviso inmediato y 0 suscriptores;
  - FINALIZADA → `estado`, cierre y lo pendiente descartado;
  - ELIMINADA → 0 suscriptores sin enviar nada;
  - cierre programado en `fin`;
  - tercer `abrir` → DIRECTO_COMPLETO (503) sin tocar los dos abiertos; al cerrar uno, el siguiente `abrir` funciona;
  - competiciones aisladas.
- **`DirectoPublicoIT`** (MockMvc asíncrono como `DirectoParticipanteIT`):
  - sin cabecera → `listo`; con `Authorization: Bearer basura` → también `listo`;
  - un registro de Lucía → `cambio` `clasificacion`; con la clasificación oculta, nada; el interruptor → `visibilidad`; el mismo valor → nada;
  - "Finalizar" con la casilla marcada → `estado` y 0 suscriptores; abrir en FINALIZADA oculta → 200; "Publicar" → `cambio` `visibilidad` y 0; abrir ya publicada → 409 RESULTADOS_CERRADOS;
  - INSCRIPCION_ABIERTA → 409;
  - eliminar la competición en FINALIZADA oculta con dos canales abiertos → 0 suscriptores y la lectura da 404 (D60);
  - reloj pasado el plazo → abrir da 410;
  - con `CanalPublico` de máximo 2 (bean de test) → el tercero recibe 503 DIRECTO_COMPLETO y la lectura sigue en 200;
  - un registro en otra competición no llega;
  - respuestas con `X-Robots-Tag`.
- **`CanalDirectoTest` y `CanalParticipanteTest`** (ampliados): ELIMINADA no envía nada ni cierra nada.

### 2.6 Tests existentes que cambian

- `MigracionInscripcionIT`, `MigracionVersionIT` y `MigracionesIT` insertan competiciones con SQL **después** de migrarlo todo: hay que añadir `codigo_publico` al `INSERT`, con un código válido (atajo `CodigoPublico.nuevo()`). `MigracionNivelesIT` y `MigracionResultadosIT` insertan antes de V7 y no cambian. Grep de `INSERT INTO competicion` para no dejarse ninguno.
- Los IT que comparan el JSON completo del detalle de la competición (si hay alguno) aceptan el campo nuevo `ligazonPublica`.

## 3. Front

### 3.1 Estructura (`front/src/app`)

```
package.json                                       + qrcode-generator (P20)
core/api/modelos.ts                                ClasificacionPublica, LigazonPublica; CompeticionDetalle + ligazonPublica
core/api/publica.service.ts (+ spec)               NUEVO  clasificacion(codigo)
core/auth/auth.interceptor.ts (+ spec)             excluye /api/publica/ (P12)
core/fecha/fecha-madrid.ts (+ spec)                + horaEnMadrid (P24)
core/publica/enlace-publico.ts (+ spec)            NUEVO  enlacePublico(codigo) (P11)
app.routes.ts                                      p/:codigo y p/:codigo/pantalla (P11)
shared/clasificacion/selector-categorias.component.ts (+ spec)       NUEVO  (P15)
shared/clasificacion/lista-clasificacion-movil.component.ts (+ spec) NUEVO  (P15)
shared/qr.component.ts (+ spec)                    NUEVO  (P20)
features/participante/clasificacion-participante.component.ts        usa los dos compartidos (sin cambios visibles)
features/publica/
  seguimiento-publico.service.ts (+ spec)          NUEVO  (P13, 3.3)
  directo-publico.service.ts (+ spec)              NUEVO  (P14)
  clasificacion-publica.component.ts (+ spec)      NUEVO  página del móvil (3.4)
  pantalla-publica.component.ts (+ spec)           NUEVO  modo pantalla (3.5)
  carrusel.util.ts (+ spec)                        NUEVO  (P16)
  animaciones.util.ts (+ spec)                     NUEVO  cambiosAnimables (P18)
  publica.tokens.ts                                NUEVO  MENOS_MOVIMIENTO, OBSERVAR_TAMANO, BLOQUEO_PANTALLA (P17, P18, P21)
features/competiciones/competicion/
  ligazon-publica.component.ts (+ spec)            NUEVO  tarjeta "Clasificación pública" (3.2)
  competicion.component.ts (+ spec)                tarjeta en "Datos básicos" (INSCRIPCION_ABIERTA), PA2
features/competiciones/resultados/resultados.component.ts (+ spec)   input ligazonPublica; tarjeta en el nivel clasificación (PA2)
core/i18n/gl.ts                                    apartado 3.6
```

### 3.2 Organizador: tarjeta "Clasificación pública" (T3)

**`LigazonPublicaComponent`** (`app-ligazon-publica`, presentación con efecto local; input `ligazon: LigazonPublica`):
```html
<section class="tarjeta ligazon-publica">
  <h2>{{ 'ligazon.titulo' | t }}</h2>
  @if (ligazon().caducada) {
    <p class="suave">{{ ligazon().ultimoDia ? ('ligazon.caducada' | t: { data: formatearData(ligazon().ultimoDia!) }) : ('ligazon.caducada_sen_data' | t) }}</p>
  } @else {
    <input #campo class="direccion" type="text" readonly [value]="url()" [attr.aria-label]="'ligazon.titulo' | t" />
    <div class="acciones">
      <button type="button" class="boton" (click)="copiar(campo)">{{ 'ligazon.copiar' | t }}</button>
      <a class="boton secundario" [href]="url()" target="_blank" rel="noopener">{{ 'ligazon.abrir' | t }}</a>
    </div>
    @if (copiada()) { <p class="suave" role="status">{{ 'ligazon.copiada' | t }}</p> }
  }
</section>
```
- `url = computed(() => enlacePublico(ligazon().codigo))`.
- `copiar(campo)`: `navigator.clipboard?.writeText(url())`. Si funciona, `copiada` pasa a true durante 3 s. Si no existe o falla, `campo.select()` para copiar a mano (D33).
- Botones de al menos 44 px; no es un control del formulario.

**Dónde va** (PA2):
- `CompeticionComponent`, `@case ('datos')` con INSCRIPCION_ABIERTA: `<app-ligazon-publica [ligazon]="d.ligazonPublica" />` justo **después** de la tarjeta del interruptor, fuera del `<form>`. No va en BORRADOR (paso 1) (RF26).
- `ResultadosComponent`: input nuevo `ligazonPublica: LigazonPublica | null` (el contenedor le pasa `d.ligazonPublica`). En `@default` (nivel clasificación), después de `<app-publicacion-clasificacion>` (FINALIZADA) y antes de `<app-clasificacion>`, va `<app-ligazon-publica>` en EN_CURSO y en FINALIZADA.

**Privacidad** (RF28, D40): solo cambian los **valores** de `entrada.clasificacion_publica` y `entrada.clasificacion_publica.individual` en `gl.ts` (3.6). `UnirseComponent` y la pantalla de "Entrar" ya los usan (010).

### 3.3 Seguimiento y canal público (T4)

`SeguimientoPublicoService` (un ejemplar por pantalla):
```ts
readonly datos = signal<ClasificacionPublica | null>(null);
readonly fin = signal<'no_encontrada' | 'caducada' | null>(null);    // RF16
readonly sinConexion = signal(false);
readonly hora = computed(() => horaEnMadrid(this.sinConexion() ? this.ultimaConConexion() : this.ahora()));
readonly conPunto = computed(() => this.datos()?.estado === 'EN_CURSO' && !this.datos()!.oculta);   // D50
readonly relecturas = signal(0);   // sube con cada lectura aplicada (la pantalla anima con ella)
iniciar(codigo: string): void; detener(): void;
```
**Según el estado leído** (se reevalúa después de cada lectura correcta):

| Estado leído | Canal | Consulta | Otros |
| --- | --- | --- | --- |
| BORRADOR, INSCRIPCION_ABIERTA | no | cada 10 s (D17, RF13) | — |
| EN_CURSO (visible u oculta) | sí | solo de reserva (10 s) | punto y hora si visible |
| FINALIZADA oculta | sí, para la publicación (D46) | de reserva (10 s) | temporizador en `caducaEn` |
| FINALIZADA publicada | no (`detener`) | cada **10 min** (D45) | temporizador en `caducaEn` |
| 404 / 410 | no | no | `fin` = `no_encontrada` / `caducada`; todo parado (RF16) |

- **Lectura:** `PublicaService.clasificacion(codigo)`.
  - Correcta → `datos.set`, `ultimaConConexion = ahora`, `directo.lecturaOk()`.
  - Con `status === 0` o ≥ 500 → `directo.lecturaFallida(true)`.
  - 404/410 → `fin`.
  - La respuesta de una lectura vieja se ignora (contador, como `ResultadosComponent`).
- **`sinConexion`:** como la 009 y la 010 (canal no abierto **y** última lectura sin red). Con DIRECTO_COMPLETO el canal no está abierto, pero las lecturas funcionan: no se pone gris (D67).
- **Temporizador de `caducaEn`:** `setTimeout(caducaEn − Date.now())`, que hace una lectura (→ 410 → `fin`). Se cancela y se vuelve a poner con cada lectura (D45).
- **`ahora`:** `setInterval` de 1 s.

`DirectoPublicoService` (P14): `releer` (signal con contador), `cierre`, `iniciar(codigo)`, `detener()`, `lecturaOk()`, `lecturaFallida(sinRed)`, `abierto` (signal) y `recibido` (signal que sube con cada trozo, para `ultimaConConexion`).
1. **Apertura:** `fetch('/api/publica/' + codigo + '/directo', { headers: { Accept: 'text/event-stream, application/json' }, signal })`, sin `Authorization`.
2. **No 200:**
   - 503 con DIRECTO_COMPLETO → modo de reserva (sondeo cada 10 s) y reintento cada **60 s**;
   - 409 RESULTADOS_CERRADOS → `detener()` + una `releer`;
   - 404/410 → `detener()` + `cierre`;
   - otro 5xx o red → canal caído (paso 4).
3. **200:**
   - `listo` → `abierto = true`, para la consulta y los reintentos y añade `sondeo` con el retardo aleatorio;
   - `cambio` → junta los tipos con el retardo aleatorio de 0 a 500 ms y `releer`;
   - `estado` → `releer` inmediato (el seguimiento verá FINALIZADA y decidirá).

   Cada trozo leído reinicia el **vigilante de 60 s** (D50); si salta, `abort()` y paso 4.
4. **Canal caído:** sondeo enseguida y cada 10 s; reintentos a los 2, 5 y 10 s y después cada 10 s (como la 010).

### 3.4 Página del móvil (T4)

**`ClasificacionPublicaComponent`** (`providers: [SeguimientoPublicoService, DirectoPublicoService]`, input `codigo`):
- **Cabecera** (D34): organización en pequeño, competición en `h1` y la línea de estado. Esa línea es "● Clasificación en directo · HH:MM" solo con `conPunto()`, con el punto `var(--acento)` o gris si `sinConexion()`, y `aria-hidden` en el punto. En FINALIZADA visible, "Clasificación final"; en los demás estados, nada en la línea (el texto va en el cuerpo). A la derecha, `<a class="boton" [routerLink]="['/p', codigo(), 'pantalla']">Modo pantalla</a>` (44 px).
- **Cuerpo** (RF9, prioridad D47):
  - con `fin()`, el texto de D31 y nada más (sin cabecera de datos);
  - BORRADOR o INSCRIPCION_ABIERTA → `publica.non_empezou`;
  - oculta → `participante.clasificacion.oculta.<estado>` (los textos de la 010);
  - visible → `<app-selector-categorias>` (oculto con una sola) y `<app-lista-clasificacion-movil [propioId]="null">`.
- **Categoría por defecto** (D63): `categoriaPorDefecto(cats)` en `carrusel.util.ts` (la primera con equipos o, si no hay, la primera). La elegida se conserva entre relecturas si sigue existiendo (como `categoriaElegida` de la 009).
- **Sin animación** (D43): la lista se repinta con `track f.equipoId` (se conservan el desplazamiento y el foco, P16 de la 010).
- Logotipo "Klasifika" al pie, `noindex` (P23), estilo de la 008 (fondo claro, tarjetas blancas) y sin desplazamiento horizontal en 375 px (RF11).

### 3.5 Modo pantalla (T5)

**`PantallaPublicaComponent`** (`providers: [SeguimientoPublicoService, DirectoPublicoService]`, input `codigo`, `host: { class: 'pantalla-publica', '[class.sin-cursor]': '!controlesVisibles()' }`), a toda la ventana (`position: fixed; inset: 0`), fondo `--pp-fondo`.
- **Cabecera** (D22, P19): organización en mayúsculas espaciadas, competición, estado (punto y hora solo con `conPunto()`; "Clasificación final" en FINALIZADA visible), zona del QR (`<app-qr [texto]="enlacePublico(codigo())">` + "Síguea no teu móbil", **solo si `fin()` es null**, D62) y logotipo.
- **Cuerpo, por prioridad:**
  1. `fin()` → texto de D31 (64 px);
  2. antes de EN_CURSO → `publica.non_empezou`;
  3. oculta → texto de ocultar del estado;
  4. `conEquipos(cats).length === 0` → `publica.ninguen_inscrito` (D68);
  5. si no, carrusel.
- **Carrusel** (P16):
  - `paso` signal;
  - un `effect` sobre `paso` programa `setTimeout(duracionMs(paso))` → `paso.set(siguiente(...))`;
  - **Arranque con cortinilla** (D48): `arrancar(conEquipos(cats))` al cargar y cada vez que se pasa de "sin carrusel" a "con carrusel" (antes de empezar → EN_CURSO, oculta → visible, EN_CURSO → FINALIZADA visible, FINALIZADA oculta → publicada, todas vacías → alguna con equipos);
  - **Tras cada relectura** con carrusel: `paso.set(trasLectura(paso, cats, porPagina))`, que conserva la página y su tiempo si sigue existiendo (D26) o salta a la siguiente categoría si la actual se quedó vacía (D49), sin reiniciar el temporizador salvo que cambie el paso.
- **Cortinilla** (RF21): nombre de la categoría (160 px) y de la competición (56 px) en la zona de las filas. Entrada y salida con un fundido + escala de 400 ms; con `MENOS_MOVIMIENTO()`, fija.
- **Página** (RF19):
  - `<h2>` con el nombre de la categoría (`--pp-verde`) e indicador `publica.paxina` ("1/2") si hay más de una;
  - `<ol>` con las filas de `filas.slice(pagina * porPagina, (pagina + 1) * porPagina)`, `track f.equipoId` y `[attr.data-equipo]`;
  - posición con "Empate" y en naranja si `f.posicion === 1 && f.puntos > 0` (D53);
  - nombre con `white-space: nowrap; overflow: hidden; text-overflow: ellipsis` (D23);
  - puntos con `pts` más pequeño;
  - cambio de página: fundido de 400 ms o corte con `MENOS_MOVIMIENTO()` (C6).
- **Animaciones** (P18): solo con `paso.tipo === 'pagina'` y `!MENOS_MOVIMIENTO()`, comparando las filas visibles antes y después de la relectura. Lo que cambia con otra página u otra categoría a la vista, o durante la cortinilla, se pinta sin animar al mostrarse (D27).
- **Controles** (P22): "Pantalla completa" / "Saír de pantalla completa" y "Saír do modo pantalla" (`routerLink` a `/p/:codigo`), abajo a la derecha, fuera de la zona de las filas, con 44 px.
- **Al iniciar:** `BLOQUEO_PANTALLA` (P21), `Meta` noindex (P23) y `OBSERVAR_TAMANO` sobre la zona de las filas (P17).
- **Al destruir:** se para todo (temporizadores, canal, bloqueo, observador).

### 3.6 Textos (`gl.ts`)

| Clave | Valor | Tarea |
| --- | --- | --- |
| `ligazon.titulo` | `Clasificación pública` | T3 |
| `ligazon.copiar` / `ligazon.copiada` | `Copiar ligazón` / `Ligazón copiada` | T3 |
| `ligazon.abrir` | `Abrir` | T3 |
| `ligazon.caducada` | `A ligazón pública caducou o {data}` | T3 |
| `ligazon.caducada_sen_data` | `A ligazón pública caducou.` (PA1) | T3 |
| `entrada.clasificacion_publica` (cambia) | `O nome do equipo e os seus puntos aparecerán na clasificación, á vista do resto de participantes e do público: proxéctase no rocódromo e pódese consultar cunha ligazón pública.` | T3 |
| `entrada.clasificacion_publica.individual` (cambia) | `O teu nome e os teus puntos aparecerán na clasificación, á vista do resto de participantes e do público: proxéctase no rocódromo e pódese consultar cunha ligazón pública.` | T3 |
| `publica.non_empezou` | `A competición aínda non empezou` | T4 |
| `publica.directo` | `Clasificación en directo · {hora}` | T4 |
| `publica.final` | `Clasificación final` | T4 |
| `publica.modo_pantalla` | `Modo pantalla` | T4 |
| `publica.non_atopada` | `Non atopamos esta clasificación. Revisa a ligazón.` | T4 |
| `publica.caducada` | `Esta clasificación xa non está dispoñible.` | T4 |
| `publica.ninguen_inscrito` | `Aínda non hai ninguén inscrito` | T5 |
| `publica.siguea` | `Síguea no teu móbil` | T5 |
| `publica.paxina` | `{n}/{total}` | T5 |
| `publica.pantalla_completa` / `publica.sair_pantalla_completa` | `Pantalla completa` / `Saír de pantalla completa` | T5 |
| `publica.sair_modo_pantalla` | `Saír do modo pantalla` | T5 |
| `publica.qr` | `Código QR da clasificación: {ligazon}` (nombre accesible) | T5 |
| `erro.CLASIFICACION_PUBLICA_NO_ENCONTRADA` / `erro.CLASIFICACION_PUBLICA_CADUCADA` | los mismos textos que `publica.non_atopada` / `publica.caducada`, solo si algún test o `MensajesErrorComponent` exige una clave por código. DIRECTO_COMPLETO no se muestra nunca (D67): sin clave | T4 |

Se reutilizan: `participante.clasificacion.oculta.EN_CURSO|FINALIZADA`, `clasificacion.posicion`, `clasificacion.empate`, `clasificacion.vacia(_individual)`, `puntos.pts`, `participante.categorias`.

## 4. Cómo se prueba cada RF

| RF | Back (JUnit / IT) | Front (Vitest) |
| --- | --- | --- |
| RF1 | `CodigoPublicoTest`, `MigracionCodigoPublicoIT` | — |
| RF2 | `ClasificacionPublicaIT` (organizador: `ligazonPublica`) | — |
| RF3 a RF5, RF8 | `ClasificacionPublicaIT` | `publica.service.spec` (URL, sin cabecera) |
| RF32 | `ClasificacionPublicaIT`, `DirectoPublicoIT` (cabecera ignorada, `X-Robots-Tag`) | `auth.interceptor.spec` (sin `Authorization` en `/api/publica/` con sesión de organizador; un 401 ahí no hace `logout`) |
| RF6, RF7, RF31 | `CanalPublicoTest`, `DirectoPublicoIT` | — |
| RF9 a RF11 | — | `clasificacion-publica.spec` (textos por estado con prioridad D47; punto y hora solo en EN_CURSO visible; selector oculto con una; primera con equipos por defecto; sin "Vós"; sin animación; `meta robots`; "Modo pantalla" lleva a `/p/:codigo/pantalla`); `selector-categorias.spec`, `lista-clasificacion-movil.spec`; `clasificacion-participante.spec` sigue en verde |
| RF12 a RF16 | — | `directo-publico.service.spec` (sin `Authorization`; retardo aleatorio; vigilante de 60 s con temporizadores falsos; 503 → sondeo 10 s y reintento 60 s; 409 → una relectura y sin reintento; 404/410 → `cierre`); `seguimiento-publico.service.spec` (consulta 10 s antes de empezar y paso a canal en EN_CURSO; FINALIZADA oculta con canal; publicada → 10 min; lectura en `caducaEn`; punto gris y hora parada solo si fallan los dos y vuelta al recuperarse; con DIRECTO_COMPLETO no se pone gris; 404/410 → `fin` y todo parado); `fecha-madrid.spec` (`horaEnMadrid`, cambio de hora) |
| RF17, RF18 | — | `pantalla-publica.spec` (textos en grande por estado; controles que se ocultan a los 3 s y vuelven con `pointermove` y `touchstart`; "Pantalla completa" llama a `requestFullscreen`; `BLOQUEO_PANTALLA` pedido al iniciar y al volver a estar visible; sin bloqueo disponible no falla; `meta robots`) |
| RF19, RF20, RF21, RF24 | — | `carrusel.util.spec` (C1 a C8, D48, D49, D26, todas vacías, alta en la siguiente vuelta, categoría visible vaciada, una sola con equipos sin cortinilla); `pantalla-publica.spec` (página de `porPagina` filas con `OBSERVAR_TAMANO` falso, indicador "1/2", naranja solo en 1.º con > 0 y en todos los empatados en 1.º, "…" por CSS, cortinilla de 2 s que no cuenta en los 10 s, cambio de tamaño → página 0 sin cortinilla y 10 s reiniciados) |
| RF22, RF23 | — | `animaciones.util.spec` (puntos cambiados, entran, salen); `pantalla-publica.spec` (clase `destella` solo en los que cambian sus puntos; ninguna con `MENOS_MOVIMIENTO` a `true`; cambios durante la cortinilla o de otra categoría, sin clase) |
| RF25 | — | `qr.component.spec` (SVG con módulos, `aria-label`, sin peticiones de red); `pantalla-publica.spec` (QR con `/p/:codigo`, no con `fin`) |
| RF26 | — | `ligazon-publica.spec` (URL, copiar con `clipboard` falso, "Ligazón copiada", fallo → `select()`, "Abrir" con `target="_blank"`, caducada con fecha y sin ella, sin botones); `competicion.component.spec` (tarjeta en "Datos básicos" en INSCRIPCION_ABIERTA y no en BORRADOR; no activa `haiCambios`); `resultados.component.spec` (tarjeta en el nivel clasificación en EN_CURSO y FINALIZADA, no en la ficha) |
| RF27 | `DirectoPublicoIT` (JWT caducado ignorado) | `seguimiento-publico.spec` / `publica.service.spec` (sin token del organizador; un 401 no cierra su sesión) |
| RF28 | — | `unirse.spec` (textos nuevos por parejas e individual) |
| RF29, RF30 | — | Los specs pintan lo que llega; las claves de 3.6 existen |

## 5. Riesgos

- **Fixtures del front con `CompeticionDetalle`.** `ligazonPublica` es obligatorio en el tipo: los specs que construyen un `CompeticionDetalle` a mano dejarán de compilar. Grep de `clasificacionOculta:` en los `.spec.ts` y añadir `ligazonPublica` (mejor con un atajo común si ya existe uno).
- **500 aperturas a la vez.** Cada apertura toma el bloqueo de la fila unos milisegundos (P9). En la entrega de premios, con cientos de móviles, pueden encadenarse. Es aceptable: el móvil lee primero con la lectura normal (sin bloqueo) y abre el canal después. Se anota para la prueba del piloto.
- **Conexiones abiertas en producción.** Nginx necesita `proxy_buffering off` y `proxy_read_timeout` > 25 s también para `/api/publica/` (como `/api/`). Con 500 conexiones, revisar `worker_connections`. Es configuración del despliegue, no de esta spec.
- **`X-Robots-Tag` de la página.** La etiqueta `meta` solo la ven los buscadores que ejecutan JavaScript. Para la página estática (`index.html` servido en `/p/…`), lo ideal es que Nginx añada también `X-Robots-Tag: noindex` en `location /p/`. Se anota para el despliegue.
- **Migración Java.** Es la primera; si alguien cambia `CodigoPublico` en el futuro, V7 no debe cambiar su comportamiento (las migraciones aplicadas no se repiten). Se documenta en el propio archivo.
- **jsdom.** No tiene `ResizeObserver`, `element.animate`, `requestFullscreen`, `wakeLock` ni `matchMedia` completo. Por eso todo va detrás de tokens (P17, P18, P21) o con comprobación de existencia. Las animaciones y medidas reales se comprueban a mano (apartado 6).
- **Temporizadores largos.** `setTimeout` admite hasta unos 24,8 días: el de `caducaEn` (≤ 16 días) cabe. Si `caducaEn` ya pasó, se lee enseguida.
- **Refactor de la lista del participante** (P15). Los tests de `clasificacion-participante` deben seguir pasando sin cambios; si alguno depende de la estructura interna, se adapta sin cambiar lo que se comprueba.

## 6. Comprobación manual (no es tarea de código)

Al terminar T5, Jorge comprueba en http://localhost:4200 con su sesión, una competición de prueba con tres categorías (una vacía), otra individual y un segundo navegador:
- **Organizador:** en INSCRIPCION_ABIERTA, la tarjeta "Clasificación pública" en "Datos básicos": "Copiar ligazón" y "Abrir"; en BORRADOR no está. En EN_CURSO y FINALIZADA, en "Resultados".
- **Móvil (375 px), abriendo la ligazón en una ventana privada:** "A competición aínda non empezou"; tras "Empezar", la lista sola en 10 s como mucho, sin "Vós", con la primera categoría con equipos y "● Clasificación en directo · hora".
- **Modo pantalla en 1920 × 1080 y 1280 × 720** (herramientas del navegador, escalado al 100 %):
  - contar las filas (10-14 y 6-9);
  - cortinilla de 2 s al cargar y entre categorías;
  - páginas de 10 s;
  - la categoría vacía no sale;
  - QR escaneado con el móvil desde unos 2 m;
  - controles que se ocultan y vuelven;
  - "Pantalla completa" vuelve a la página 1 de la categoría.
- **Directo:** registrar como participante en otro navegador y medir los 3 s en la página visible; la fila se desliza, cuenta y destella; las que adelanta solo se deslizan.
- **Reducir movimiento** activado en el sistema: cortes, cortinilla fija, sin animaciones.
- **Ocultar y mostrar** desde "Resultados" (cortinilla al volver); **finalizar con la casilla** (texto de la entrega de premios, sin punto); **publicar** (cortinilla y "Clasificación final").
- **Sin red** en la ventana de la pantalla (Red → sin conexión): punto gris y hora parada; al volver, se recupera.
- **Sesión del organizador cerrada** en el mismo navegador: la pantalla sigue.
- **Herramientas del navegador (Red):** ni la lectura ni el canal públicos llevan `Authorization`; las respuestas llevan `X-Robots-Tag`; la página lleva `meta robots`.
- **Inscripción:** "Unirme ao equipo" muestra el texto nuevo.

## 7. Cambios de la v7 (D71 a D78): T6 a T10

**Solo front.** No hay cambios en el back: el detalle de la competición ya trae `clasificacionOculta` y `ligazonPublica`, y la operación del interruptor sigue aceptando BORRADOR (D76, confirmado por Jorge). Sin migraciones, códigos de error ni dependencias nuevas. Cada tarea es pequeña y se prueba por separado. No dependen entre sí, salvo T7, que va después de T6 porque toca los componentes de la pestaña nueva.

### 7.1 Decisiones técnicas

- **P25. "Público" es un apartado más.** En `apartados.ts`:
  - `Apartado` añade `'publico'`;
  - `apartadosDe`: INSCRIPCION_ABIERTA → `[datos-basicos, vias-monitores, lista, publico]`; EN_CURSO y FINALIZADA → `[…, resultados, publico]`; BORRADOR no cambia (`[paso-1, paso-2]`, D76);
  - `apartadoPorDefecto` no cambia.

  La dirección es `competiciones/:id/publico`: `coincidirCompeticion` ya acepta cualquier tercer segmento y `resolverApartado` lleva a la pestaña por defecto si no vale en ese estado (en BORRADOR, `publico` lleva al paso 1, RF4 de la 006). `NavegacionCompeticionComponent`: `NOMBRES['publico'] = 'apartado.publico'`. `CompeticionComponent.vista()`: `case 'publico': return 'publico'`. Alternativa descartada: una ruta aparte. La pantalla de la competición se reutiliza al cambiar de pestaña (D1 de la 006), y "Público" necesita el mismo `detalle`.
- **P26. Un componente para la pestaña** `PublicoComponent` (`features/competiciones/competicion/publico.component.ts`), contenedor ligero:
  - input `detalle: CompeticionDetalle`;
  - outputs `visibilidadCambiada(VisibilidadDto)` y `visibilidadRechazada(string[])`, que el padre conecta a sus manejadores de siempre (`visibilidadCambiada`, que actualiza `detalle` sin tocar la versión, y `visibilidadRechazada`, de la 010);
  - plantilla:
  ```html
  <section class="tarjeta tarjeta-visibilidade">
    @if (detalle().estado === 'FINALIZADA') {
      <app-publicacion-clasificacion [competicionId]="detalle().id" [oculta]="detalle().clasificacionOculta"
                                     (cambiado)="visibilidadCambiada.emit($event)" (rechazado)="visibilidadRechazada.emit($event)" />
    } @else {
      <app-interruptor-clasificacion [competicionId]="detalle().id" [oculta]="detalle().clasificacionOculta"
                                     (cambiado)="visibilidadCambiada.emit($event)" (rechazado)="visibilidadRechazada.emit($event)" />
    }
  </section>
  <app-ligazon-publica [ligazon]="detalle().ligazonPublica" />
  ```
  No está en BORRADOR (P25), así que no hace falta comprobarlo dentro.
- **P27. Lo que sale de las otras vistas** (D72, D76):
  - **`CompeticionComponent`**: fuera la `tarjeta-visibilidade` de `@case ('paso-1')` (sin sustituto) y la de `@case ('datos')`, y también `<app-ligazon-publica>` de "Datos básicos". Nuevo `@case ('publico')` con `<app-publico>`.
  - **`ResultadosComponent`**: fuera el interruptor de la ranura `accion-titulo`, `<app-publicacion-clasificacion>` (clasificación y ficha) y `<app-ligazon-publica>`. Fuera también el input `ligazonPublica` y los outputs `visibilidadCambiada` / `visibilidadRechazada`, que ya nadie emite. Se queda el input `clasificacionOculta`, para el aviso de P28. La ranura `accion-titulo` de `ClasificacionComponent` se deja como está, aunque quede sin uso.
- **P28. Aviso sin botón en "Resultados"** (D78). En `ResultadosComponent`, niveles clasificación y ficha, con `finalizada() && clasificacionOculta()`:
  ```html
  <p class="aviso-atencion aviso-publicacion">{{ 'publicacion.pendente' | t }}
    <a [routerLink]="['/competiciones', competicionId(), 'publico']">{{ 'publicacion.ir_publico' | t }}</a></p>
  ```
  Es un enlace normal: al navegar, el `CompeticionComponent` pregunta por los cambios sin guardar como en cualquier pestaña. "Resultados" no tiene formulario, así que no pregunta nada. Al publicar en "Público", el padre actualiza `detalle.clasificacionOculta` y el aviso desaparece solo.
- **P29. Descripciones** (D71, D77):
  - **`InterruptorClasificacionComponent`**: añade debajo `<p class="axuda" id="axuda-visibilidade">{{ 'visibilidade.descricion' | t }}</p>`, y el `button[role=switch]` añade ese id a `aria-describedby` (junto al del estado).
  - **`PublicacionClasificacionComponent`**: añade debajo `<p class="axuda">` con `publicacion.descricion_oculta` (oculta) o `publicacion.descricion_publicada` (publicada).

  Gris pequeño, como las ayudas de la 008 y la 010 (`.axuda`).
- **P30. Dos ligazóns en la tarjeta** (D73). `LigazonPublicaComponent` pinta dos bloques iguales, cada uno con:
  - `<h3>` (`ligazon.movil` / `ligazon.pantalla`);
  - su `<input readonly>` con la dirección;
  - "Copiar ligazón" y "Abrir".

  `enlacePublico(codigo)` (`/p/<código>`) y `enlacePantalla(codigo)` (`/p/<código>/pantalla`, nuevo en `core/publica/enlace-publico.ts`). El estado "Ligazón copiada" va por bloque (`copiada = signal<'movil' | 'pantalla' | null>`), así solo se ve en el que se copió. El `aria-label` de cada campo es el nombre de su ligazón. La tarjeta caducada no cambia (un solo texto).
- **P31. Móvil y pantalla separados** (D73):
  - `ClasificacionPublicaComponent` quita el enlace `publica.modo_pantalla`;
  - `PantallaPublicaComponent` quita el enlace `publica.sair_modo_pantalla`, y los controles se quedan solo con "Pantalla completa";
  - las claves `publica.modo_pantalla` y `publica.sair_modo_pantalla` salen de `gl.ts` (grep antes);
  - la ruta `p/:codigo/pantalla` y el QR no cambian.
- **P32. Entrada fila a fila con CSS** (D74, RF33). En `PantallaPublicaComponent`:
  - una señal `entradaPagina` que sube cada vez que se **muestra** una página: al pasar a un paso `pagina` desde otro paso (cortinilla, logotipo u otra página) y al repaginar (D70, `volverAPrimera`). No sube cuando `trasLectura` devuelve el mismo paso;
  - con `entradaPagina` > 0 y `!menosMovimiento()`, el `<ol>` lleva la clase `entrada`, y cada `<li>` lleva `style="--i: <índice en la página>"`;
  - CSS:
    ```css
    .filas.entrada .fila { animation: entrada-fila 300ms ease-out both; animation-delay: calc(var(--i) * 60ms); }
    @keyframes entrada-fila { from { opacity: 0; transform: translateY(16px); } to { opacity: 1; transform: none; } }
    ```
    Fila 12 (índice 11): 660 ms de espera + 300 ms = 960 ms, menos de 1 s;
  - para que la animación se repita al cambiar de página aunque los nodos se reutilicen (`track f.equipoId`), el `@for` se envuelve en un bloque que cambia de clave con cada entrada: un `@for` exterior sobre `[entradaPagina()]` con `track $index`, que recrea la lista. Así sustituye al fundido alterno de la página (`alterna`, P18 y 3.5), que sale. La página anterior desaparece de golpe (como D69);
  - `ENTRADA_FILAS_MS(n) = (n - 1) * 60 + 300`. Mientras dura (temporizador de ese tiempo), `enEntrada = true`. Si llega una relectura durante la entrada, se guarda (solo la última) y se aplica al terminar, con las animaciones de RF22 (propuesta aceptada en D74). Con `menosMovimiento()`, no hay entrada ni espera;
  - los 10 s de la página empiezan cuando se muestra, como hoy: la entrada cuenta dentro (D74). `duracionMs` no cambia.
- **P33. Paso "logotipo" en el carrusel** (D75, RF34). En `carrusel.util.ts`:
  ```ts
  export type Paso = … | { tipo: 'logo' };
  /** D75: true si pasar de `actual` a `otra` (en el orden de la configuración) vuelve al principio. */
  function cierraVuelta(categorias, actualId, otraId): boolean;   // índice(otra) <= índice(actual)
  ```
  - `siguiente(p)`:
    - tras la última página de una categoría, si la categoría siguiente con equipos cierra la vuelta, devuelve `{ tipo: 'logo' }`. Eso pasa con más de una categoría con equipos (de la última a la primera) y también con **una sola categoría con varias páginas**;
    - con una sola categoría y **una sola página**, devuelve el mismo paso, como hoy: no hay logotipo;
    - tras `logo`, `arrancar(categorias)`: cortinilla de la primera, o su página 0 con una sola categoría;
  - `trasLectura(logo)`: `logo` si hay alguna categoría con equipos; si no, `null`. Si la categoría visible se queda vacía y el salto a la siguiente cierra la vuelta, también `logo` (D75);
  - `arrancar` no devuelve nunca `logo` (D48);
  - `duracionMs(logo)` = la de la cortinilla (con y sin animación, D52).

  En `PantallaPublicaComponent`:
  - `@else if (paso()?.tipo === 'logo')` pinta `<div class="pantalla-logo" [class.animada]="animaciones()">` con la marca de la cabecera (`.marca`, "Klasi" + "fika") a unos 200 px, en la zona de las filas (fuera de la del QR), con `role="img"` y `aria-label` "Klasifika";
  - la entrada es la misma animación de 400 ms que la cortinilla; fija con `MENOS_MOVIMIENTO()`;
  - lo que llega durante el logotipo se aplica al mostrar la página siguiente sin animación en directo (como la cortinilla, D27).

### 7.2 Textos nuevos o que salen (`gl.ts`)

| Clave | Valor | Tarea |
| --- | --- | --- |
| `apartado.publico` | `Público` | T6 |
| `publicacion.ir_publico` | `Ir a «Público»` | T6 |
| `visibilidade.descricion` | `Se a ocultas, nin os participantes nin o público verán a clasificación ata que a volvas mostrar. Ti vela sempre.` | T7 |
| `publicacion.descricion_oculta` | `Nin os participantes nin o público verán a clasificación final ata que a publiques. Ti vela sempre.` | T7 |
| `publicacion.descricion_publicada` | `Os participantes e o público xa ven a clasificación final.` | T7 |
| `ligazon.movil` | `Ligazón para os móbiles` | T7 |
| `ligazon.pantalla` | `Ligazón para a pantalla (televisor ou proxector)` | T7 |
| `publica.logotipo` | `Klasifika` (nombre accesible de la pantalla del logotipo) | T10 |
| `publica.modo_pantalla`, `publica.sair_modo_pantalla` | **salen** | T8 |

### 7.3 Cómo se prueba cada cambio

| RF / D | Front (Vitest) |
| --- | --- |
| RF35, D72, D76 | `apartados.spec`: "Público" la última en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, no en BORRADOR; `publico` en BORRADOR lleva al paso 1. `navegacion-competicion.spec`: la pestaña "Público". `publico.component.spec` (nuevo): interruptor en INSCRIPCION_ABIERTA y EN_CURSO, publicación en FINALIZADA, tarjeta debajo, eventos reenviados. `competicion.component.spec`: paso 1 sin interruptor; "Datos básicos" sin interruptor ni tarjeta; `.../publico` pinta `app-publico`; el cambio de visibilidad desde "Público" actualiza `detalle` sin tocar la versión; COMPETICION_FINALIZADA desde "Público" muestra el aviso y recarga (los tests de la 010 que buscaban el interruptor en paso 1 o "Datos básicos" pasan a "Público" o salen por D76) |
| RF35, D78 | `resultados.component.spec`: sin interruptor, publicación ni tarjeta en ningún estado; en FINALIZADA oculta, aviso con "Ir a «Público»" en la clasificación y en la ficha y enlace a `/competiciones/:id/publico`; publicada o EN_CURSO, sin aviso |
| RF36, D71, D77 | `interruptor-clasificacion.spec`: descripción y `aria-describedby`; `publicacion-clasificacion.spec`: descripción oculta y publicada |
| RF26, D73 | `ligazon-publica.spec`: dos bloques con su nombre y su dirección (`/p/X` y `/p/X/pantalla`); copiar cada uno copia su dirección y muestra "Ligazón copiada" solo en ese bloque; fallo → selecciona su campo; dos "Abrir" con `target="_blank"`; caducada sin cambios. `enlace-publico.spec`: `enlacePantalla` |
| RF9, RF11, RF17, RF18, D73 | `clasificacion-publica.spec`: sin enlace "Modo pantalla". `pantalla-publica.spec`: sin "Saír do modo pantalla"; solo "Pantalla completa" en los controles; el QR sigue apuntando a `/p/:codigo` |
| RF33, D74 | `pantalla-publica.spec`: tras la cortinilla y en cada cambio de página, el `<ol>` lleva `entrada` y cada fila su `--i` (0, 1, 2…); tras repaginar, también; una relectura con la página a la vista no vuelve a poner `entrada` y anima solo lo que cambia; una relectura durante la entrada se aplica al terminar (temporizadores falsos); con `MENOS_MOVIMIENTO` a `true`, sin `entrada`; la página sigue durando 10 s desde que se muestra |
| RF34, D75 | `carrusel.util.spec`: varias categorías → tras la última página de la última, `logo`, y después la cortinilla de la primera; una sola categoría con 2 páginas → `logo` y luego página 0, sin cortinilla; una sola con 1 página → nunca `logo`; `arrancar` nunca `logo`; `trasLectura(logo)`; categoría vaciada cuyo salto cierra la vuelta → `logo`; `duracionMs(logo)` igual a la cortinilla. `pantalla-publica.spec`: se pinta la marca en grande con `aria-label`, sin tapar el QR, fija con `MENOS_MOVIMIENTO` |

### 7.4 Riesgos de la v7

- **Tests de la 010 que se mueven.** Los specs de `competicion.component` y `resultados.component` que comprobaban el interruptor o la publicación en paso 1, "Datos básicos" y "Resultados" cambian de sitio (a `publico.component.spec`) o salen (el de paso 1, por D76). No se debe perder lo que comprobaban: efecto inmediato, versión intacta, COMPETICION_FINALIZADA, confirmación de publicar.
- **Recrear la lista en cada entrada** (P32) rompe el FLIP de RF22 si coincide con una relectura. Por eso las relecturas esperan al final de la entrada.
- **`aria-current` y desplazamiento de la fila de pestañas** (RF17 de la 006): con cinco pestañas, en un móvil estrecho la fila se desplaza en horizontal, como ya pasa con cuatro.

### 7.5 Comprobación manual de la v7

- En BORRADOR, no hay "Público" ni interruptor en el paso 1. En INSCRIPCION_ABIERTA, "Público" es la última pestaña, con el interruptor, su descripción y las dos ligazóns; "Datos básicos" ya no los tiene.
- En EN_CURSO, "Resultados" no tiene interruptor; ocultar desde "Público" cambia el televisor y los móviles.
- Al finalizar con la casilla marcada, "Resultados" muestra el aviso con "Ir a «Público»"; el enlace lleva a "Público", con "Publicar clasificación" y su descripción. Tras publicar, "Clasificación publicada" con su descripción, y el aviso de "Resultados" desaparece.
- "Copiar ligazón" de cada bloque copia la suya. La del móvil no tiene "Modo pantalla"; la de la pantalla no tiene "Saír do modo pantalla" y su QR abre la del móvil.
- En el televisor, las filas aparecen una tras otra al cambiar de página y tras la cortinilla, y no en el directo. Tras la última categoría, el logotipo de Klasifika unos 2 s y luego la cortinilla de la primera. Con reducir movimiento, nada se anima.
