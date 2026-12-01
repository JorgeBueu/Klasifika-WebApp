# Plan - 010-clasificacion-participante

Spec: `specs/010-clasificacion-participante/spec.md` (v5, aprobada por Jorge el 23/11/2026). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/010-clasificacion-participante`, desde `develop`.

**Cambian el back y el front.** Back: periodo de solo lectura de 15 días, lectura de la clasificación del participante, interruptor y "Publicar clasificación", casilla de "Finalizar" y canal en directo del participante. Front: barra inferior y pestaña "Clasificación" del participante, directo del participante, periodo de solo lectura en las entradas y, en el organizador, interruptor, casilla y publicación. **No hay migraciones** (D10: `clasificacion_oculta` y `fecha_fin` ya existen desde V1; el índice único `uk_participante_hash_token_sesion` ya existe). **Un código de error nuevo:** COMPETICION_FINALIZADA (409).

Sigue los patrones de la 002 a la 009:
- **back**: controlador fino → servicio con `@Transactional` → componentes; errores como `NegocioException` con un código de `CodigoError`; lógica sin base de datos en clases estáticas puras (como `OrdenClasificacion`); cuerpos que exigen tipos exactos leídos a mano con `JsonNode` (como `LectorConfiguracion`); avisos del canal con `ApplicationEventPublisher` + `@TransactionalEventListener(AFTER_COMMIT)` (T-5 de la 009); tests de integración con `@SpringBootTest` + MockMvc contra `klasifika_test`, con `DatosPrueba`, `ClienteApi`, `ClienteParticipante` y `RelojPrueba`;
- **front**: componentes *standalone* con signals; contenedores que hacen las llamadas e hijos de presentación (salvo los de "efecto inmediato", como `CategoriasComponent`, que llaman ellos y emiten el resultado); lógica pura en funciones `*.util.ts`; textos en `gl.ts`; colores con las variables de `styles.css`; tests con Vitest + jsdom y `HttpTestingController`; `fetch` inyectable con el token `FETCH` (009).

Sin Testcontainers, k6 ni GitHub Actions.

## 0. Decisiones de Jorge sobre el plan

Dos decisiones que la spec no fija y que cambian lo que ve el usuario. Jorge aceptó las dos propuestas el 23/11/2026; afectan a T3 (PA2) y T4 (PA1). **No quedan preguntas abiertas en el plan.**

- **PA1 - decisión de Jorge (23/11/2026) (pantalla del código en el periodo, sin ninguna entrada posible).** En el periodo de solo lectura, si el código es de una pareja sin nadie dentro o de una inscripción individual "Pendente", no queda ningún botón válido: "Unirme ao equipo" / "Entrar" están cerrados (RF18) y "Xa estou no equipo" / "Xa entrei antes" no tiene a quién elegir. La spec no dice qué se ve. **Decisión:** se muestra el equipo (nombre y categoría, como siempre) y, en lugar de los botones, el texto gris ya existente "A competición rematou e xa non se pode entrar." (`sesion.rematada`) con "Escribir outro código" (y "Continuar como <nome>" si el móvil tiene sesión). Alternativa descartada: que la consulta del código responda ENTRADA_CERRADA en ese caso, porque RF18 dice que la consulta funciona en el periodo.
- **PA2 - decisión de Jorge (23/11/2026) (sitio exacto del interruptor en "Datos básicos" y del error).** RF24 dice "en Datos básicos, fuera del formulario", sin decir arriba o abajo, ni dónde va el error de D36. **Decisión:** la misma tarjeta que en BORRADOR (D42, paso 1), **arriba del formulario**, justo debajo de la navegación de pestañas, también en INSCRIPCION_ABIERTA ("Datos básicos"); el error traducido, dentro de esa tarjeta, debajo del interruptor. En EN_CURSO, el interruptor va a la derecha del título "Clasificación en directo · <categoría>" de "Resultados" y, en 375 px, pasa a la línea de abajo. Si el cambio falla, el interruptor vuelve a su posición (solo cambia cuando el servidor confirma, D36) y el error sale junto a él. Alternativa descartada: ponerlo debajo de "Gardar", porque se confunde con un campo más del formulario.

## 1. Decisiones técnicas

### Back

- **P1. El plazo de 15 días en una clase pura** `PlazoLectura` (`service/PlazoLectura.java`), sin Spring ni base de datos, con el reloj como parámetro (como `CalendarioMadrid`):
  ```java
  public final class PlazoLectura {
      /** D34: primer instante en que ya NO vale: 00:00 (Europe/Madrid) del día fecha_local(fechaFin) + 16. */
      public static Instant cierre(Instant fechaFin);
      /** RF17, D57: FINALIZADA, fecha_fin no vacía y ahora < cierre(fechaFin). */
      public static boolean vigente(EstadoCompeticion estado, Instant fechaFin, Instant ahora);
      /** SESION_FINALIZADA (401) si la competición está FINALIZADA y el periodo no está vigente. */
      public static void comprobarSesion(Competicion c, Clock reloj);
  }
  ```
  `cierre` = `LocalDate.ofInstant(fechaFin, CalendarioMadrid.ZONA).plusDays(16).atStartOfDay(CalendarioMadrid.ZONA).toInstant()`. Contar en días de calendario de Madrid y no sumar 15 × 24 h hace que el cambio de hora y la medianoche en UTC salgan solos (casos límite del 12/06 a las 23:58, del 13/06 a las 00:30 y del 20/10/2027). "Hasta las 23:59:59" = estrictamente antes de las 00:00:00 del día siguiente. Alternativa descartada: una columna nueva con la fecha de cierre (D10: sin columnas nuevas).
- **P2. La sesión en el filtro.** `SesionEncontrada` añade `Instant fechaFin` (la consulta `buscarSesion` lo selecciona). `SesionParticipanteProvider` recibe el `Clock` (SecurityConfig ya puede inyectarlo; en los IT es el `RelojPrueba`) y lanza `SesionFinalizadaException` solo si `estado == FINALIZADA && !PlazoLectura.vigente(...)`. Así, en el periodo, todas las rutas `/api/participante/**` llegan al servicio, que decide lectura sí / escritura no. Los servicios vuelven a comprobar con `PlazoLectura.comprobarSesion(c, reloj)` (el plazo puede vencer entre el filtro y el bloqueo).
- **P3. Lecturas y escrituras del participante en el periodo** (RF17, orden de "Códigos de error"):
  - `ResultadosParticipanteService.consultar`: SESION_NO_VALIDA → `comprobarSesion` → RESULTADOS_CERRADOS salvo EN_CURSO o FINALIZADA (vigente). `registrar` y `borrar`: SESION_NO_VALIDA → `comprobarSesion` → `comprobarEnCurso` (RESULTADOS_CERRADOS en el periodo) → el resto como hoy.
  - `ParticipanteService.bienvenida`: `comprobarSesion` (en el periodo responde 200: la usa el cliente para la cabecera y para decidir la pantalla). `corregirDatos`: `comprobarSesion` → EDICION_PARTICIPANTE_CERRADA (ya sale de `edicionParticipante()`).
  - DTO: `ResultadosParticipanteDto` + `String estadoCompeticion` (al final; para RF16 "estado en cualquier lectura" y la marca "Finalizada"); `BienvenidaDto` + `boolean clasificacionOculta` (al final; para D38: el cliente solo abre el canal en FINALIZADA si sigue oculta). No revela nada nuevo: el participante ya sabe si ve la lista o el texto de RF9.
- **P4. Entradas con código en el periodo** (RF18, D44). En `EntradaService`, `comprobarEntradaAbierta(Equipo e)` pasa a `comprobarEntrada(Equipo e, boolean admiteSoloLectura)`: abierta si `inscripcionAbierta()` o (`admiteSoloLectura` y `PlazoLectura.vigente(...)`). `consultar`, `xaEstou` y `elegirPinNovo` pasan `true`; `unirse` (también "Entrar" en individual, que usa la misma operación) pasa `false` → ENTRADA_CERRADA. `EquipoPublicoDto` + `String estadoCompeticion` (al final) para que el cliente no ofrezca "Unirme" ni las plazas en FINALIZADA. `xaEstou` y `elegirPinNovo` siguen sin publicar evento (D46). "Restablecer PIN" no cambia (INSCRIPCION_CERRADA en FINALIZADA).
- **P5. Clasificación del participante sin "Pendente"** (RF4, D45, D70). `CalculoClasificacion` añade:
  ```java
  /** RF4, D70: como calcular(c), pero sin las inscripciones individuales sin nadie dentro, antes de ordenar. */
  public List<CategoriaParticipanteDto> calcularParaParticipante(Competicion c);
  ```
  Las cuatro consultas de hoy se mueven a un método privado común que devuelve, por categoría, las entradas con sus integrantes; `calcular` sigue igual y `calcularParaParticipante` filtra `personasPorEquipo == 1 && integrantes.isEmpty()` **antes** de `OrdenClasificacion.ordenar`, así las posiciones salen sin huecos. Las parejas sin nadie dentro se quedan (RF8). Las filas solo llevan `equipoId, nombre, posicion, empate, puntos` (D5, D15): ni integrantes ni `sinNadieDentro`. Alternativa descartada: filtrar las filas de `calcular` después de ordenar (dejaría huecos, D70).
- **P6. Lectura y canal del participante en un servicio propio** `ClasificacionParticipanteService` (`service/`), con `@Transactional(readOnly = true, isolation = REPEATABLE_READ)` en la lectura (como la 009, T-3). Con la clasificación oculta devuelve `oculta: true` y nada más (D21): `equipoId`, `categoriaId` a `null` y `categorias` vacía. Controlador nuevo `ClasificacionParticipanteController` bajo `/api/participante` (ya exige el rol PARTICIPANTE: un JWT de organizador o de monitor da 403 NO_AUTORIZADO).
- **P7. Dos operaciones de visibilidad en un servicio propio** `VisibilidadClasificacionService` (D41), con `acceso.cargarParaModificar` (el mismo `FOR UPDATE` que "Finalizar" y que los registros: RF22). **No** llama a `incrementarVersion()` (D43) ni a `comprobarEditable` (D11). Pedir el valor que ya tiene no escribe ni publica (D58). Alternativa descartada: meterlo en el guardado de la configuración, que exige versión y está bloqueado en EN_CURSO.
- **P8. Cuerpos leídos a mano para exigir booleanos de verdad** (D64, D65). Con un `record` con `Boolean`, Jackson acepta `"true"` o `1` como verdadero y, con `"si"`, falla **antes** del servicio (PETICION_INVALIDA antes de COMPETICION_NO_ENCONTRADA o de TRANSICION_NO_PERMITIDA, en contra del orden de la spec). Se leen como `JsonNode` y se acepta solo `isBoolean()`:
  - interruptor: el controlador valida el cuerpo **antes** de llamar al servicio → PETICION_INVALIDA justo después de NO_AUTORIZADO (como RF20 de la 003);
  - cambio de estado: `LectorCambioEstado.leer(JsonNode)` (nuevo, `controller/`) devuelve `CambiarEstadoRequest(String estado, Boolean ocultarClasificacion)` con `null` si no es booleano; el servicio exige el valor **después** de comprobar la transición (D65). Un cuerpo que no es un objeto JSON sigue siendo PETICION_INVALIDA, como hoy.
- **P9. Eventos con el equipo y la visibilidad.** `CambioCompeticion` pasa a:
  ```java
  public record CambioCompeticion(Long competicionId, Long equipoId, boolean oculta, Tipo tipo) {
      public enum Tipo { CAMBIO, VISIBILIDAD, PUBLICADA, FINALIZADA }
      public static CambioCompeticion cambio(Competicion c, Long equipoId);   // equipoId: el equipo afectado
      public static CambioCompeticion visibilidad(Competicion c);
      public static CambioCompeticion publicada(Competicion c);
      public static CambioCompeticion finalizada(Competicion c);
  }
  ```
  `oculta` es la foto de `clasificacion_oculta` en esa transacción. Es coherente porque todos los que publican tienen tomado el bloqueo de la fila de COMPETICION, igual que el interruptor. Quién pasa qué `equipoId`:
  - `RegistroResultados.registrar` / `borrar`: `participante.getEquipo().getId()` (hay que pasar el `Participante` a `avisar`);
  - `EntradaService.unirse`: `e.getId()`; `ParticipanteService.corregirDatos`: el equipo de `p`;
  - `InscripcionService`: `crearEquipo`, `editarEquipo` y `eliminarEquipo` → el equipo; `editarParticipante` y `eliminarParticipante` → el equipo de la persona. El `avisar(Competicion)` privado pasa a `avisar(Competicion, Long equipoId)`;
  - `CompeticionService.cambiarEstado` → `finalizada(c)`; `VisibilidadClasificacionService` → `visibilidad(c)` (solo si cambia y está EN_CURSO) o `publicada(c)` (solo si cambia, en FINALIZADA).

  `CanalDirecto` (organizador) ignora VISIBILIDAD y PUBLICADA (D10: al organizador no le cambia nada) y sigue igual con CAMBIO y FINALIZADA.
- **P10. Canal del participante en una clase nueva** `CanalParticipante` (`directo/CanalParticipante.java`), separada de `CanalDirecto`. Las reglas son otras: filtro por equipo y por visibilidad, agrupación de 1 s, validación de la sesión en cada envío y cierre al publicar. Mezclarlas en `CanalDirecto` pondría en riesgo los tests de la 009. Alternativa descartada: generalizar `CanalDirecto` con un tipo de suscripción. Se explica en 2.4.
- **P11. Validación de la sesión en el canal** (RF14): antes de cada aviso agrupado y en cada latido (25 s), `CanalParticipante` comprueba con un `Predicate<String>` (`SesionesVigentes.vigente(resumen)`, un `@Component` nuevo en `directo/` que usa `buscarSesion` + `PlazoLectura.vigente` con el `Clock`) que la sesión sigue valiendo. Si no, cierra sin enviar. Es una consulta por suscripción y por envío sobre un índice único: con unos 70 móviles, unas pocas decenas de consultas ligeras por segundo como mucho. Alternativa descartada: publicar un evento en cada "Xa estou", "Restablecer PIN" o "Eliminar" para cerrar el canal viejo; hay más sitios que tocar y se olvidaría alguno (también el fin del plazo, que no tiene evento).

### Front

- **P12. Una ruta padre para las pestañas del participante** `AreaCompeticionComponent` (`features/participante/area-competicion.component.ts`): `participante/bloques`, `participante/vias`, `participante/puntos` y `participante/clasificacion` pasan a ser hijas de una ruta `participante` con este componente. Así, al cambiar de pestaña, Angular **reutiliza** el padre: la barra inferior, la marca "Finalizada", el estado y el canal en directo viven en él y no se reabren en cada pestaña. Alternativa descartada: barra y canal en cada pantalla, que cerraría y volvería a abrir el canal en cada cambio de pestaña.
- **P13. Estado compartido del área** en un servicio provisto por el padre, `ContextoParticipanteService` (`features/participante/contexto-participante.service.ts`, `@Injectable()` en `providers` del área): signals `estado: EstadoCompeticion | null` y `oculta: boolean | null`, y `informar(estado, oculta?)`, que llaman el área (con `/yo`) y las pantallas (con su lectura). El área reacciona a los cambios con un `effect` (navegación, barra, canal).
- **P14. Canal del participante** `DirectoParticipanteService` (`features/participante/directo-participante.service.ts`, `@Injectable()` en `providers` del área), con el mismo esqueleto que `DirectoResultadosService` (`fetch` + `parsearSse`, consulta cada 10 s, reintentos a los 2, 5 y 10 s, `sinConexion`). Cambia en:
  - sesión del participante en `Authorization`, puesta por él (no pasa por el interceptor);
  - avisos con tipos y retardo aleatorio de 0 a 500 ms, inyectable con el token `ALEATORIO` (por defecto `Math.random`) (D67);
  - reacción a los cierres (3.4).

  `FETCH` y `parsearSse` se mueven de `features/competiciones/resultados/` a `core/directo/` (`fetch.token.ts`, `sse.util.ts` + spec) y se actualizan los imports del organizador. Así el participante no importa nada de una carpeta del organizador.
- **P15. Pulsación en curso** (RF12, D50): `BloquesComponent` guarda `relecturaPendiente = false`. Si llega una relectura (aviso o sondeo) con `enviando() !== null`, solo marca `relecturaPendiente = true`. En `next` y `error` de la pulsación, si estaba marcada, la desmarca y llama una vez a `cargar()`.
- **P16. Conservar categoría, desplazamiento y foco** (RF11): la relectura sustituye los datos sin vaciar la vista (`datos.set(nuevo)` solo al llegar la respuesta); las tarjetas llevan `track f.equipoId` / `track b.pruebaId`, así Angular no recrea los nodos y el desplazamiento y el foco se conservan solos. La categoría elegida es un signal del contenedor. Sin `aria-live` en la lista; solo la línea "Sen conexión…" con `role="status"`.
- **P17. Interruptor y publicación como componentes de efecto inmediato** (como `CategoriasComponent`): `InterruptorClasificacionComponent` y `PublicacionClasificacionComponent` hacen su propia petición y emiten el resultado (`cambiado(VisibilidadDto)`) o el rechazo de vista desactualizada (`rechazado(codigos)`). El contenedor actualiza `detalle` con `detalle.update(d => ({ ...d, clasificacionOculta }))`, **sin tocar `version`**, así el formulario no se reinicia (su `clave` solo depende de `valoresGardados`, la versión y `reinicio`; comprobar con grep que `valoresGardados` no lee `clasificacionOculta`).
- **P18. El diálogo de confirmación acepta contenido y textos propios.** `DialogoConfirmacionComponent` añade `<ng-content />` debajo del mensaje y los inputs opcionales `textoConfirmar` y `textoCancelar` (por defecto `comun.confirmar` y `comun.cancelar`). Lo usan la casilla de "Finalizar" y la confirmación de "Publicar". Alternativa descartada: un diálogo nuevo, que duplicaría el `<dialog>` nativo y su foco.
- **P19. Iconos de la barra inferior**: SVG en línea dentro de `BarraInferiorComponent`, de 24 px y con `aria-hidden="true"`, con formas sencillas que imitan las del boceto (bloque: presa; vías: línea con presas; puntos: estrella; clasificación: podio), en `currentColor`. Sin librería de iconos.
- **P20. Barra fija sin tapar el contenido** (RF1): `position: fixed; bottom: 0; left: 0; right: 0` con `padding-bottom: env(safe-area-inset-bottom)`. En `styles.css`, `.area-participante:has(app-barra-inferior) { padding-bottom: calc(64px + env(safe-area-inset-bottom)); }`: el contenido y el logotipo del pie (que está en `MarcoParticipanteComponent`, fuera del área) quedan encima de la barra.

## 2. Back

### 2.1 Estructura (`back/src/main/java/com/klasifika` y tests)

```
service/PlazoLectura.java                      NUEVO  (P1)
repository/SesionEncontrada.java               + Instant fechaFin
repository/ParticipanteRepository.java         buscarSesion selecciona c.fechaFin
config/SesionParticipanteProvider.java         + Clock; FINALIZADA vigente deja pasar (P2)
config/SecurityConfig.java                     pasa el Clock al proveedor
service/ResultadosParticipanteService.java     lecturas en el periodo; escrituras RESULTADOS_CERRADOS (P3)
service/ParticipanteService.java               bienvenida en el periodo; corregirDatos (P3); evento con equipo (P9)
service/DatosParticipante.java                 bienvenida(...) con clasificacionOculta
service/CalculoPuntos.java                     ResultadosParticipanteDto con estadoCompeticion
service/EntradaService.java                    comprobarEntrada(e, admiteSoloLectura) (P4); evento con equipo
dto/ResultadosParticipanteDto.java             + estadoCompeticion
dto/BienvenidaDto.java                         + clasificacionOculta
dto/EquipoPublicoDto.java                      + estadoCompeticion
dto/ClasificacionParticipanteDto.java          NUEVO  (estadoCompeticion, oculta, equipoId, categoriaId, categorias)
dto/CategoriaParticipanteDto.java              NUEVO  (categoriaId, nombre, List<FilaParticipanteDto> equipos)
dto/FilaParticipanteDto.java                   NUEVO  (equipoId, nombre, posicion, empate, puntos)
dto/VisibilidadDto.java                        NUEVO  (estadoCompeticion, clasificacionOculta)
dto/CambiarEstadoRequest.java                  + Boolean ocultarClasificacion
service/CalculoClasificacion.java              + calcularParaParticipante (P5)
service/ClasificacionParticipanteService.java  NUEVO  leer(), abrirDirecto() (P6)
service/VisibilidadClasificacionService.java   NUEVO  cambiar(), publicar() (P7)
service/CompeticionService.java                cambiarEstado con la casilla (P8)
service/CambioCompeticion.java                 equipoId, oculta, tipos nuevos (P9)
service/RegistroResultados.java, InscripcionService.java   eventos con equipo (P9)
error/CodigoError.java                         + COMPETICION_FINALIZADA
controller/LectorCambioEstado.java             NUEVO  (P8)
controller/CompeticionController.java          POST /estado con JsonNode; PUT /visibilidad-clasificacion; POST /publicar-clasificacion
controller/ClasificacionParticipanteController.java   NUEVO  GET /api/participante/clasificacion, GET /api/participante/directo
directo/CanalDirecto.java                      ignora VISIBILIDAD y PUBLICADA
directo/CanalParticipante.java                 NUEVO  (P10, 2.4)
directo/SesionesVigentes.java                  NUEVO  (P11)
test: service/PlazoLecturaTest.java (NUEVO), PeriodoLecturaIT.java (NUEVO), ClasificacionParticipanteIT.java (NUEVO),
      VisibilidadClasificacionIT.java (NUEVO), directo/CanalParticipanteTest.java (NUEVO), DirectoParticipanteIT.java (NUEVO),
      ClienteApi.java / ClienteParticipante.java / DatosPrueba.java (+ atajos), IT existentes adaptados (2.6)
```

### 2.2 Contratos de API nuevos o modificados

| Operación | Petición | Respuesta 2xx | Errores, en orden |
| --- | --- | --- | --- |
| **Clasificación del participante** (nueva) | `GET /api/participante/clasificacion` con la sesión en `Authorization` | 200 `ClasificacionParticipanteDto` | 401 SESION_NO_VALIDA → 401 SESION_FINALIZADA → 409 RESULTADOS_CERRADOS (BORRADOR, INSCRIPCION_ABIERTA). Organizador o monitor: 403 NO_AUTORIZADO |
| **Canal del participante** (nueva) | `GET /api/participante/directo`, `Accept: text/event-stream, application/json` | 200 `text/event-stream` | 401 SESION_NO_VALIDA → 401 SESION_FINALIZADA → 409 RESULTADOS_CERRADOS (BORRADOR, INSCRIPCION_ABIERTA o FINALIZADA ya publicada, D66). Sin cabecera: 401. Token en la dirección: no se lee (401) |
| **Interruptor** (nueva) | `PUT /api/competiciones/{id}/visibilidad-clasificacion` con `{"oculta": true \| false}` | 200 `VisibilidadDto` | 401 NO_AUTENTICADO → 403 NO_AUTORIZADO (monitor, participante) → 400 PETICION_INVALIDA (sin cuerpo, sin `oculta` o no booleano) → 404 COMPETICION_NO_ENCONTRADA → 409 COMPETICION_FINALIZADA. Nunca CONFIGURACION_BLOQUEADA |
| **Publicar clasificación** (nueva) | `POST /api/competiciones/{id}/publicar-clasificacion`, sin cuerpo | 200 `VisibilidadDto` | 401 → 403 → 404 COMPETICION_NO_ENCONTRADA → 409 TRANSICION_NO_PERMITIDA (fuera de FINALIZADA) |
| **Cambio de estado** (modificada) | `POST /api/competiciones/{id}/estado` con `{"estado":"FINALIZADA","ocultarClasificacion": true \| false}`; con `EN_CURSO` el campo se ignora | 200 `CompeticionDetalleDto` (con `clasificacionOculta` según la casilla) | Como hoy (400 PETICION_INVALIDA si el cuerpo no es un objeto → 404 → 409 TRANSICION_NO_PERMITIDA → requisitos de EN_CURSO) **y**, solo para FINALIZADA, 400 PETICION_INVALIDA si falta `ocultarClasificacion` o no es booleano, después de TRANSICION_NO_PERMITIDA (D65) |
| Bienvenida (modificada) | `GET /api/participante/yo` | 200 `BienvenidaDto` + `clasificacionOculta`; ahora también en el periodo | SESION_FINALIZADA solo pasado el plazo o con `fecha_fin` vacía |
| Resultados del participante (modificada) | `GET`, `PUT`, `DELETE /api/participante/resultados[/{pruebaId}]` | `ResultadosParticipanteDto` + `estadoCompeticion`; el GET también en el periodo | En el periodo, PUT y DELETE: 409 RESULTADOS_CERRADOS |
| Corregir datos (modificada) | `PUT /api/participante/yo` | — | En el periodo: 409 EDICION_PARTICIPANTE_CERRADA |
| Entradas (modificadas) | `POST /api/entrada/consulta`, `/xa-estou`, `/pin-novo` | `EquipoPublicoDto` + `estadoCompeticion`; las tres funcionan en el periodo | Pasado el plazo o con `fecha_fin` vacía: 409 ENTRADA_CERRADA (en el orden de hoy, RF34 de la 002). `POST /api/entrada/unirse` ("Unirme" y "Entrar"): ENTRADA_CERRADA en toda la FINALIZADA |

Cuerpos JSON:
```json
// ClasificacionParticipanteDto, visible
{ "estadoCompeticion": "EN_CURSO", "oculta": false, "equipoId": 12, "categoriaId": 3,
  "categorias": [ { "categoriaId": 3, "nombre": "Mixta",
                    "equipos": [ { "equipoId": 12, "nombre": "Rocainómanas", "posicion": 1, "empate": false, "puntos": 61 } ] } ] }
// oculta (RF5, D21)
{ "estadoCompeticion": "EN_CURSO", "oculta": true, "equipoId": null, "categoriaId": null, "categorias": [] }
// VisibilidadDto
{ "estadoCompeticion": "EN_CURSO", "clasificacionOculta": true }
```

`ClasificacionParticipanteService`:
```java
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public ClasificacionParticipanteDto leer(ParticipanteSesion sesion) {
    Participante p = participantes.findById(sesion.participanteId()).orElseThrow(/* SESION_NO_VALIDA */);
    Competicion c = p.getEquipo().getCompeticion();
    PlazoLectura.comprobarSesion(c, reloj);                       // SESION_FINALIZADA
    if (c.getEstado() != EN_CURSO && c.getEstado() != FINALIZADA)   // RESULTADOS_CERRADOS (409)
    if (c.isClasificacionOculta()) return new ClasificacionParticipanteDto(estado, true, null, null, List.of());
    return new ClasificacionParticipanteDto(estado, false, p.getEquipo().getId(),
            p.getEquipo().getCategoria().getId(), calculo.calcularParaParticipante(c));
}

@Transactional
public SseEmitter abrirDirecto(ParticipanteSesion sesion) {
    Competicion c = acceso.bloquear(sesion.competicionId()).orElseThrow(/* SESION_NO_VALIDA */);  // mismo FOR UPDATE que "Finalizar" y "Publicar"
    Participante p = /* findById + hash igual a sesion.resumenSesion(), si no SESION_NO_VALIDA */;
    PlazoLectura.comprobarSesion(c, reloj);
    boolean abierto = c.getEstado() == EN_CURSO
            || (c.getEstado() == FINALIZADA && c.isClasificacionOculta());
    if (!abierto) throw RESULTADOS_CERRADOS (409);
    Instant fin = c.getEstado() == FINALIZADA ? PlazoLectura.cierre(c.getFechaFin()) : null;
    return canal.abrir(c.getId(), p.getId(), p.getEquipo().getId(), sesion.resumenSesion(), fin);
}
```
Con el bloqueo de la fila, abrir el canal y "Finalizar" o "Publicar" van uno detrás de otro: o la suscripción entra antes y recibe el aviso y el cierre, o llega después y recibe RESULTADOS_CERRADOS (si ya está publicada). El controlador del canal pone `Cache-Control: no-cache, no-transform` y `X-Accel-Buffering: no` y no declara `produces` (como la 009).

`VisibilidadClasificacionService`:
```java
@Transactional
public VisibilidadDto cambiar(Long organizacionId, Long competicionId, boolean oculta) {
    Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);   // 404
    if (c.getEstado() == FINALIZADA) throw COMPETICION_FINALIZADA (409);           // siempre, también con el mismo valor (D62)
    if (c.isClasificacionOculta() != oculta) {
        c.setClasificacionOculta(oculta);
        competiciones.saveAndFlush(c);                     // sin incrementarVersion (D43)
        if (c.getEstado() == EN_CURSO) eventos.publishEvent(CambioCompeticion.visibilidad(c));
    }
    return new VisibilidadDto(c.getEstado().name(), c.isClasificacionOculta());
}

@Transactional
public VisibilidadDto publicar(Long organizacionId, Long competicionId) {
    Competicion c = acceso.cargarParaModificar(organizacionId, competicionId);   // 404
    if (c.getEstado() != FINALIZADA) throw TRANSICION_NO_PERMITIDA (409);         // D63
    if (c.isClasificacionOculta()) {                                             // ya publicada: sin cambios ni aviso (D35, D58)
        c.setClasificacionOculta(false);
        competiciones.saveAndFlush(c);
        eventos.publishEvent(CambioCompeticion.publicada(c));
    }
    return new VisibilidadDto(c.getEstado().name(), c.isClasificacionOculta());
}
```
También funciona pasado el periodo (D59): no mira `PlazoLectura`.

En el controlador:
```java
@PutMapping("/{id}/visibilidad-clasificacion")
public VisibilidadDto visibilidad(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @RequestBody(required = false) JsonNode cuerpo) {
    JsonNode v = cuerpo == null || !cuerpo.isObject() ? null : cuerpo.get("oculta");
    if (v == null || !v.isBoolean()) throw PETICION_INVALIDA (400);   // antes de cargar la competición (D64)
    return visibilidad.cambiar(UsuarioToken.organizacionId(jwt), id, v.booleanValue());
}
```

`CompeticionService.cambiarEstado`: tras el `if` de TRANSICION_NO_PERMITIDA, en la rama FINALIZADA:
```java
if (req.ocultarClasificacion() == null) throw PETICION_INVALIDA (400);   // D65, antes de cambiar nada
c.setFechaFin(reloj.instant());
c.setClasificacionOculta(req.ocultarClasificacion());                    // D27: en la misma operación
```

### 2.3 Periodo de solo lectura: resumen por operación

| Operación | EN_CURSO | FINALIZADA, en el periodo | FINALIZADA, pasado el plazo o `fecha_fin` vacía |
| --- | --- | --- | --- |
| `GET /participante/yo`, `GET /participante/resultados`, `GET /participante/clasificacion` | 200 | 200 | 401 SESION_FINALIZADA |
| `PUT`/`DELETE /participante/resultados/{p}` | como hoy | 409 RESULTADOS_CERRADOS | 401 SESION_FINALIZADA |
| `PUT /participante/yo` | 409 EDICION_PARTICIPANTE_CERRADA | 409 EDICION_PARTICIPANTE_CERRADA | 401 SESION_FINALIZADA |
| `GET /participante/directo` | 200 | 200 si oculta; 409 RESULTADOS_CERRADOS si publicada | 401 SESION_FINALIZADA |
| `POST /entrada/consulta`, `/xa-estou`, `/pin-novo` | como hoy | como en EN_CURSO (bloqueos de PIN, PIN temporal) | 409 ENTRADA_CERRADA |
| `POST /entrada/unirse` | como hoy | 409 ENTRADA_CERRADA | 409 ENTRADA_CERRADA |

Competición eliminada en el periodo (RF21): sus participantes se borran, así que la sesión da SESION_NO_VALIDA y el código, CODIGO_NO_VALIDO. Ya funciona así; solo se añade el test.

### 2.4 Canal del participante (`CanalParticipante`): cómo funciona, explicado

**Quién se suscribe.** Solo un participante con sesión válida, con su token en la cabecera `Authorization` (D26 de la 009). El filtro de seguridad comprueba la sesión (SESION_NO_VALIDA / SESION_FINALIZADA) y `ClasificacionParticipanteService.abrirDirecto` comprueba el estado con el bloqueo de la fila (2.2). Después:

```java
@Component
public class CanalParticipante {
    SseEmitter abrir(long competicionId, long participanteId, long equipoId, String resumenSesion, Instant fin);
    @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)
    void alCambiar(CambioCompeticion e);
    @Scheduled(fixedRate = 25_000) void latido();
    int suscriptores(long competicionId);                 // para los tests
}
```
Constructor público (Spring) y uno de paquete para los tests, con `Executor envios`, `ScheduledExecutorService programador`, `LongFunction<SseEmitter> fabrica`, `LongSupplier milis` (reloj de los tests) y `Predicate<String> sesionVigente` (`SesionesVigentes::vigente`).

**Suscripción.** `{ participanteId, equipoId, resumen, emisor, EnumSet<TipoAviso> pendientes, long ultimoEnvio, ScheduledFuture<?> envioProgramado, ScheduledFuture<?> cierre }`, en `ConcurrentHashMap<Long competicionId, Set<Suscripcion>>`. Al abrir:
- envía `listo`;
- el emisor tiene un tiempo máximo de 1 h (red de seguridad: el cliente reconecta solo);
- si `fin != null` (periodo de solo lectura), programa el cierre para `fin` (RF14, fin del plazo).

**Qué tipos recibe cada suscripción** (`TipoAviso { EQUIPO, COMPETICION, VISIBILIDAD }`, en JSON `"equipo"`, `"competicion"`, `"visibilidad"`):

| Evento | Suscripción de ese equipo | Resto de suscripciones de la competición |
| --- | --- | --- |
| CAMBIO, visible | EQUIPO + COMPETICION | COMPETICION |
| CAMBIO, oculta (D51) | EQUIPO + COMPETICION | nada |
| VISIBILIDAD (EN_CURSO) | VISIBILIDAD | VISIBILIDAD |
| PUBLICADA | `cambio` con VISIBILIDAD **sin esperar** y cierre de todas (D66) | igual |
| FINALIZADA | `estado` `{"estado":"FINALIZADA"}` **sin esperar** (lo pendiente se descarta: el cliente relee todo) y cierre de todas | igual |

**Agrupación (RF33, D67).** Al llegar un tipo, se añade a `pendientes`. Si no hay envío programado, se programa para `max(0, ultimoEnvio + 1000 − ahora)` ms. El primer aviso sale enseguida y los siguientes, como mucho uno por segundo, juntos. Al enviar (con `synchronized` sobre la suscripción): se sacan los pendientes, `ultimoEnvio = ahora` y, **si `sesionVigente(resumen)`**, se envía `event: cambio` / `data: {"tipos":["equipo","competicion"]}`; si no, se cierra sin enviar (RF14). PUBLICADA y FINALIZADA cancelan el envío programado.

**Latido.** Cada 25 s: por cada suscripción, si la sesión ya no vale, se cierra; si vale, comentario `:`. Así una sesión sustituida ("Xa estou" en otro móvil), eliminada, con el PIN restablecido o con el plazo vencido se cierra como mucho en el siguiente aviso o latido (RF14).

**Aislamiento.** Solo se registra tras comprobar la sesión, y la sesión es de una competición. Los avisos se reparten por id de competición y no llevan datos de nadie: solo tipos. Lo que se ve lo trae la lectura normal (`/participante/clasificacion`, `/participante/resultados`), que vuelve a comprobar todo.

**Mensajes del canal:**

| Evento | Datos | Cuándo |
| --- | --- | --- |
| `listo` | `{}` | Al abrir (el cliente relee una vez con el retardo aleatorio, D71) |
| `cambio` | `{"tipos":[...]}` | Aviso agrupado (≤ 1 por segundo); al publicar, `["visibilidad"]` y cierre |
| `estado` | `{"estado":"FINALIZADA"}` | Al finalizar; justo después el servidor cierra |
| comentario `:` | — | Cada 25 s, si la sesión sigue valiendo |

Envíos en hilos virtuales y retirada de las suscripciones que fallan: igual que `CanalDirecto`.

Plazo de 3 s (D19): *commit* → ≤ 1 s de agrupación → 0 a 0,5 s de retardo en el cliente → una lectura (decenas de ms en local).

### 2.5 Tests del back

- **`PlazoLecturaTest`** (JUnit puro):
  - `fin` 12/06/2027 21:00 Madrid (19:00Z) → `cierre` = 2027-06-27T22:00:00Z (28/06 00:00 Madrid, horario de verano);
  - 12/06/2027 23:58 Madrid (21:58Z) → mismo cierre;
  - 13/06/2027 00:30 Madrid (12/06 22:30Z) → 2027-06-28T22:00:00Z;
  - 20/10/2027 20:00 Madrid → 2027-11-04T23:00:00Z (05/11 00:00 en horario de invierno);
  - `vigente` justo antes del cierre (true) y en el cierre (false); EN_CURSO (false); `fechaFin` null (false);
  - `comprobarSesion` lanza SESION_FINALIZADA (401) solo en FINALIZADA no vigente.
- **`PeriodoLecturaIT`** (nuevo, `@Import(RelojPrueba.Config)`): San Granito por parejas con Rocainómanas (Marta y Lucía con sesión), otro equipo con plaza libre y uno vacío; y una individual con Lucía dentro y Antón "Pendente". Se finaliza por la API con el reloj fijado el 12/06/2027 a las 19:00Z.
  - **Lecturas:** `/yo`, `/resultados` y `/clasificacion` dan 200 con `estadoCompeticion: FINALIZADA`.
  - **Escrituras:** PUT/DELETE de un bloque → RESULTADOS_CERRADOS; `PUT /yo` → EDICION_PARTICIPANTE_CERRADA.
  - **Entradas:** consulta del código 200 con `estadoCompeticion` e integrantes; "Xa estou" con PIN correcto → sesión nueva y la vieja da SESION_NO_VALIDA; PIN temporal pendiente (restablecido antes de finalizar) → `debeElegirPin` y `pin-novo` abre sesión; 5 PIN mal → PIN_BLOQUEADO; `unirse` → ENTRADA_CERRADA; en individual, "Xa entrei antes" funciona y "Entrar" de Antón da ENTRADA_CERRADA.
  - **Límite del plazo:** reloj a 2027-06-27T21:59:59Z → 200; a 2027-06-27T22:00:00Z → `/yo` SESION_FINALIZADA, consulta y "Xa estou" ENTRADA_CERRADA.
  - **Finalización entre las 00:00 y las 02:00 locales** (12/06 22:30Z) → vale el 28/06 a las 21:59:59Z.
  - **`fecha_fin` vacía** (`DatosPrueba.ponerFechaFin(c, null)`) → SESION_FINALIZADA y ENTRADA_CERRADA.
  - **RF21:** se elimina la competición en el periodo → `/yo` SESION_NO_VALIDA y consulta CODIGO_NO_VALIDO.
- **`ClasificacionParticipanteIT`** (nuevo): Mixta con Rocainómanas (Marta), As Xabarinas y Os do Morrazo (nadie dentro), Feminina con Gatas do Granito, Masculina vacía.
  - **Contenido:** todas las categorías en orden; `equipoId` y `categoriaId` de Marta; puntos y posiciones iguales a los de la clasificación del organizador; Os do Morrazo con posición y 0 pts. El JSON **no** contiene `integrantes`, `sinNadieDentro` ni el nombre "Lucía" (se busca en el texto de la respuesta).
  - **Empates:** 61/48/48 → 1, 2, 2 con `empate`.
  - **D70:** individual con Antón (Pendente), Brais y Carla a 0 → el participante ve "1.º Brais · 2.º Carla" y el organizador sigue viendo a Antón 1.º; cuando Antón entra, cuenta.
  - **Oculta:** `oculta: true`, `categorias: []`, `equipoId: null`, sin nombres en el texto.
  - **Estados y errores:** INSCRIPCION_ABIERTA → RESULTADOS_CERRADOS; sin sesión y sesión sustituida → SESION_NO_VALIDA; token de organizador → 403.
- **`VisibilidadClasificacionIT`** (nuevo):
  - **Interruptor:** BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO → 200 y `GET /competiciones/{id}` lo refleja; la `version` no cambia; después de tocarlo, "Gardar" con la versión vieja no da COMPETICION_MODIFICADA; nunca CONFIGURACION_BLOQUEADA en EN_CURSO; mismo valor → 200 sin cambios.
  - **Interruptor en FINALIZADA:** COMPETICION_FINALIZADA con `true` y con `false`, oculta y publicada.
  - **PETICION_INVALIDA:** sin cuerpo, `{}`, `{"oculta":"si"}`, `{"oculta":"true"}` y `{"oculta":1}`; con un id de otra organización y un cuerpo malo → 400 (PETICION_INVALIDA va antes de 404).
  - **Credenciales:** sin token 401; monitor y participante 403; otra organización 404.
  - **Publicar:** en FINALIZADA oculta → 200 `clasificacionOculta: false`; ya publicada → 200 sin cambios; EN_CURSO → TRANSICION_NO_PERMITIDA; pasado el plazo (reloj adelantado) → 200; la versión no cambia.
  - **Finalizar con la casilla:** `true` → FINALIZADA y oculta; `false` → publicada; sin el campo, `"si"` o `1` → PETICION_INVALIDA y sigue EN_CURSO con la visibilidad intacta; FINALIZADA sobre FINALIZADA sin el campo → TRANSICION_NO_PERMITIDA (va antes); EN_CURSO sin el campo → 200 (se ignora).
- **`CanalParticipanteTest`** (JUnit puro, con emisores falsos, programador manual y reloj de milisegundos controlado):
  - `abrir` envía `listo` y cuenta 1;
  - CAMBIO del propio equipo → `["equipo","competicion"]`; de otro → `["competicion"]`; de otro con oculta → nada;
  - dos CAMBIO en el mismo segundo → un aviso inmediato y otro al cumplirse el segundo, con los tipos juntos;
  - VISIBILIDAD → `["visibilidad"]`;
  - PUBLICADA → aviso inmediato y 0 suscriptores;
  - FINALIZADA → `estado`, cierre y lo pendiente descartado;
  - sesión no vigente → en el siguiente aviso se cierra sin enviar, y en el latido también;
  - cierre programado en `fin`;
  - competiciones aisladas.
- **`DirectoParticipanteIT`** (nuevo, MockMvc asíncrono como `DirectoIT`, con espera activa de hasta 3 s):
  - con la cabecera → `listo`;
  - registro de Lucía → `cambio` con `equipo` en el canal de Marta y solo `competicion` en el de Gatas;
  - con la clasificación oculta, un registro de Gatas no llega a Marta y el de Lucía sí;
  - interruptor en EN_CURSO → `visibilidad`; mismo valor → ningún aviso nuevo;
  - "Finalizar" → `estado` y 0 suscriptores; en FINALIZADA oculta se vuelve a abrir (200), "Publicar" → `cambio` `visibilidad` y 0 suscriptores; abrir ya publicada → RESULTADOS_CERRADOS;
  - "Xa estou" en FINALIZADA no genera aviso, y el canal viejo se cierra en el latido (llamado a mano: `canal.latido()`);
  - eliminar a Marta → su canal se cierra en el siguiente aviso;
  - reloj pasado el plazo + `latido()` → 0 suscriptores;
  - un registro en otra competición no llega;
  - errores: sin cabecera 401, `?access_token=` 401, organizador 403, INSCRIPCION_ABIERTA 409, sesión sustituida 401 SESION_NO_VALIDA.
- **`DirectoIT`** (adaptado): el interruptor y "Publicar" no envían nada al canal del organizador.

### 2.6 Tests existentes que cambian

- `ClienteApi.estado(id, "FINALIZADA")` añade `"ocultarClasificacion":false` (el comportamiento de hoy: publicada). Nuevo `estado(id, destino, String cuerpoCrudo)` para los casos de PETICION_INVALIDA.
- **Ojo:** los IT que finalizan **por la API** y después esperan SESION_FINALIZADA o ENTRADA_CERRADA (buscar en `SesionParticipanteIT`, `XaEstouIT`, `UnirseIT`, `ResultadosParticipanteIT`, `OrdenErroresResultadosIT`, `EdicionParticipanteIT`, `CodigoEquipoIT`…) ahora caen dentro del periodo. Se adaptan con `DatosPrueba.ponerFechaFin(c, Instant)` (nuevo) a un instante de hace 30 días, o esperando el comportamiento nuevo cuando el caso sea justo ese. Los que usan `DatosPrueba.ponerEstado(c, FINALIZADA)` dejan `fecha_fin` vacía y siguen dando SESION_FINALIZADA (D57): no cambian.
- `CambioCompeticion.cambio(Long)` desaparece: `CanalDirectoTest` y `DirectoIT` usan las fábricas nuevas.

## 3. Front

### 3.1 Estructura (`front/src/app` y `front/src/styles.css`)

```
core/directo/fetch.token.ts                       MOVIDO  FETCH (desde resultados/directo-resultados.service.ts)
core/directo/sse.util.ts (+ .spec)                MOVIDO  desde features/competiciones/resultados/
core/api/modelos.ts                               ClasificacionParticipante, CategoriaParticipante, FilaParticipante, VisibilidadDto;
                                                  + estadoCompeticion en ResultadosParticipanteDto y EquipoPublicoDto; + clasificacionOculta en BienvenidaDto
core/api/entrada.service.ts                       + clasificacion()
core/api/competiciones.service.ts                 cambiarEstado(id, estado, ocultarClasificacion?); + cambiarVisibilidad(id, oculta); + publicarClasificacion(id)
app.routes.ts                                     ruta padre del área (P12) + participante/clasificacion
shared/dialogo-confirmacion.component.ts (+spec)  ng-content, textoConfirmar, textoCancelar (P18)
features/participante/
  area-competicion.component.ts (+ .spec)          NUEVO  padre de las 4 pestañas (P12, 3.3)
  contexto-participante.service.ts                 NUEVO  (P13)
  barra-inferior.component.ts (+ .spec)            NUEVO  sustituye a pestanas-participante (sale con su spec)
  clasificacion-participante.component.ts (+ .spec) NUEVO  (3.3)
  clasificacion-participante.util.ts (+ .spec)     NUEVO  categoriaVisible(...)
  directo-participante.service.ts (+ .spec)        NUEVO  (P14, 3.4)
  bloques.component.ts, vias-participante.component.ts, puntos.component.ts (+ specs)   sin pestañas; directo; RF12 en Bloques
  bienvenida.component.ts (+ spec)                 FINALIZADA → clasificación; aviso solo si se queda
  entrada.component.ts / .html (+ spec)            opciones y resumen según estadoCompeticion (RF18, PA1)
  unirse.component.ts (+ spec)                     texto de RF31
features/competiciones/competicion/
  interruptor-clasificacion.component.ts (+ spec)  NUEVO  (P17)
  casilla-finalizar.component.ts (+ spec)          NUEVO  casilla + línea gris (D40)
  competicion.component.ts (+ spec)                tarjeta del interruptor (paso 1, datos), "Finalizar" con relectura y casilla, visibilidad → detalle
  competicion.util.ts (+ spec)                     DESACTUALIZADOS + COMPETICION_FINALIZADA
features/competiciones/resultados/
  publicacion-clasificacion.component.ts (+ spec)  NUEVO  aviso + "Publicar clasificación" + confirmación, o "Clasificación publicada"
  clasificacion.component.ts                       ranura <ng-content select="[accion-titulo]"> junto al <h2>
  resultados.component.ts (+ spec)                 input clasificacionOculta; interruptor (EN_CURSO) y publicación (FINALIZADA); outputs nuevos
  directo-resultados.service.ts                    importa FETCH y parsearSse de core/directo
core/i18n/gl.ts                                   apartado 3.6
styles.css                                        P20; .fila-propia
```

### 3.2 Organizador (T3)

**Servicio** (`CompeticionesService`):
```ts
cambiarEstado(id: number, estado: EstadoCompeticion, ocultarClasificacion?: boolean): Observable<CompeticionDetalle>;
// cuerpo: { estado } o { estado, ocultarClasificacion } si viene definido
cambiarVisibilidad(id: number, oculta: boolean): Observable<VisibilidadDto>;   // PUT …/visibilidad-clasificacion
publicarClasificacion(id: number): Observable<VisibilidadDto>;                 // POST …/publicar-clasificacion
```

**`InterruptorClasificacionComponent`** (`app-interruptor-clasificacion`). Inputs `competicionId`, `oculta: boolean`; outputs `cambiado(VisibilidadDto)` y `rechazado(string[])`. Plantilla:
```html
<div class="interruptor">
  <button type="button" role="switch" [attr.aria-checked]="!oculta()" [disabled]="enviando()" (click)="alternar()"
          aria-describedby="estado-visibilidad">…pista y botón…</button>
  <span class="etiqueta-interruptor">{{ 'visibilidade.mostrar' | t }}</span>
  <span id="estado-visibilidad" class="estado">{{ (oculta() ? 'visibilidade.oculta' : 'visibilidade.visible') | t }}</span>
</div>
<app-mensajes-error [codigos]="errores()" />
```
- `role="switch"` + `aria-checked`: el lector lo anuncia como interruptor con su estado (RF24). Mínimo 44 px de alto.
- `alternar()`: `enviando=true`, `cambiarVisibilidad(id, !oculta())`. Éxito → `cambiado.emit(v)`, y el padre actualiza `detalle`, así el interruptor solo cambia cuando el servidor confirma (D36). Error → si `clasificarRechazo(codigos) !== 'datos'` (COMPETICION_FINALIZADA, COMPETICION_NO_ENCONTRADA), `rechazado.emit(codigos)`; si no, `errores.set(codigos)` (sin red: "SEN_CONEXION" traducido).
- No es un control del formulario ni está dentro del `<form>`, así que no cuenta para `haiCambios()` (RF24).

**Dónde va** (`CompeticionComponent`, PA2, decisión de Jorge):
- `@case ('paso-1')`: `<section class="tarjeta tarjeta-visibilidade">` con el interruptor, **antes** de `<app-formulario-configuracion>`;
- `@case ('datos')` con INSCRIPCION_ABIERTA: la misma tarjeta, antes del formulario;
- EN_CURSO: dentro de `ResultadosComponent` (abajo).

Manejadores:
```ts
protected visibilidadCambiada(v: VisibilidadDto): void {
  this.detalle.update((d) => (d ? { ...d, clasificacionOculta: v.clasificacionOculta } : d));   // sin tocar version (P17)
}
protected visibilidadRechazada(codigos: string[]): void { this.reaccionar(codigos, () => this.codigos.set(codigos)); }
```
`competicion.util.ts`: `'COMPETICION_FINALIZADA'` entra en `DESACTUALIZADOS`, así que el rechazo hace `recargar('aviso.COMPETICION_FINALIZADA')` (RF6 de la 006, D62).

**"Finalizar" con relectura y casilla** (RF25, D47, D68):
```ts
protected pedirEstado(destino: 'FINALIZADA'): void {
  this.codigosEstado.set([]);
  this.enviando.set(true);
  this.servicio.obtener(Number(this.id())).subscribe({
    next: (d) => {
      this.enviando.set(false);
      this.detalle.set(d);
      if (d.estado !== 'EN_CURSO') { this.recargar('aviso.TRANSICION_NO_PERMITIDA'); return; }   // D68 → RF6 de la 006
      this.ocultarAlFinalizar.set(d.clasificacionOculta);
      this.confirmacion.set({ tipo: destino });
    },
    error: (err) => {
      this.enviando.set(false);
      const codigos = extraerCodigos(err);
      this.reaccionar(codigos, () => this.codigosEstado.set(codigos));   // debajo de la cabecera (RF12 de la 006)
    },
  });
}
```
- En el diálogo, `@if (confirmacion()?.tipo === 'FINALIZADA') { <app-casilla-finalizar [marcada]="ocultarAlFinalizar()" (cambiada)="ocultarAlFinalizar.set($event)" /> }` como contenido proyectado.
- `cambiarEstado('FINALIZADA')` envía `ocultarAlFinalizar()`; `EN_CURSO` no envía el campo.
- Cancelar no envía nada.

**`CasillaFinalizarComponent`** (presentación): `<label><input type="checkbox" [checked]="marcada()" (change)="cambiada.emit(…)"> {{ 'finalizar.ocultar' | t }}</label>` y `<p class="axuda" id="axuda-ocultar">` con `finalizar.ocultar.si` (marcada) o `finalizar.ocultar.non` (sin marcar). El `input` lleva `aria-describedby="axuda-ocultar"`. Cambiarla no emite nada al servidor.

**`ResultadosComponent`**: input `clasificacionOculta: boolean`; outputs `visibilidadCambiada(VisibilidadDto)` y `visibilidadRechazada(string[])`. El contenedor de la competición le pasa `[clasificacionOculta]="d.clasificacionOculta"` y los dos manejadores de arriba.
- **EN_CURSO, nivel clasificación:** `<app-clasificacion>` recibe como contenido `<app-interruptor-clasificacion accion-titulo …/>`. `ClasificacionComponent` pone el `<h2>` y la ranura en una fila `display:flex; flex-wrap:wrap; justify-content:space-between; gap:12px`.
- **FINALIZADA, niveles clasificación y ficha:** arriba, `<app-publicacion-clasificacion [competicionId] [oculta]="clasificacionOculta()" (cambiado) (rechazado) />`.
- No cambia lo que ve el organizador de la clasificación ni de la ficha (D10).

**`PublicacionClasificacionComponent`**:
- si `oculta()`: `<section class="aviso-atencion">` con `publicacion.pendente` y el botón "Publicar clasificación". El botón abre `<app-dialogo-confirmacion [mensaje]="'publicacion.confirmar' | t" textoConfirmar="publicacion.publicar">`; al confirmar llama a `publicarClasificacion(id)` (nunca al interruptor, D41); éxito → `cambiado.emit(v)`; rechazo → igual que el interruptor;
- si no: `<p class="suave">` con `publicacion.feita`, sin control.

### 3.3 Participante: área, barra, clasificación y periodo (T4)

**Rutas** (`app.routes.ts`, dentro de los hijos de `MarcoParticipanteComponent`):
```ts
{ path: 'participante', canActivate: [participanteGuard], children: [
    { path: '', pathMatch: 'full', component: BienvenidaComponent },
    { path: '', component: AreaCompeticionComponent, children: [
        { path: 'bloques', component: BloquesComponent },
        { path: 'vias', component: ViasParticipanteComponent },
        { path: 'puntos', component: PuntosComponent },
        { path: 'clasificacion', component: ClasificacionParticipanteComponent },
    ] },
] },
```
Las direcciones de hoy no cambian; se añade `/participante/clasificacion`.

**`AreaCompeticionComponent`** (`providers: [ContextoParticipanteService, DirectoParticipanteService]`). Plantilla:
```html
@if (contexto.estado() === 'FINALIZADA') { <app-marca-estado estado="FINALIZADA" class="marca-area" /> }
<router-outlet />
@if (contexto.estado(); as e) { <app-barra-inferior [finalizada]="e === 'FINALIZADA'" /> }
```
- **Al iniciar:** `entrada.yo()`. Éxito → `sesion.actualizarDatos(b)` + `contexto.informar(b.estadoCompeticion, b.clasificacionOculta)`. SESION_FINALIZADA → `/participante/competicion-rematada`; SESION_NO_VALIDA → `/participante/sesion-non-valida` (el interceptor ya borró la sesión).
- **`effect` sobre `contexto.estado()` y la URL hija** (con `Router.events` → signal de la última parte de la dirección):
  - INSCRIPCION_ABIERTA o BORRADOR → `navigate(['/participante'], { replaceUrl: true })` sin aviso (RF32, D69);
  - FINALIZADA y la hija es `bloques` o `vias` → `navigate(['/participante/clasificacion'], { replaceUrl: true })` (RF2);
  - transición EN_CURSO → FINALIZADA vista en esta sesión de pantalla → `navigate(['/participante/clasificacion'])` (RF16).
- **Canal:** EN_CURSO → `directo.iniciar()`; FINALIZADA con `oculta() === true` → `directo.iniciar()`; FINALIZADA publicada → `directo.detener()` (D38). `DestroyRef` → `detener()`.
- **`effect` sobre `directo.cierre()`** (sube con 409, `estado` FINALIZADA o 401 del canal): vuelve a leer `/yo` y aplica lo de arriba.
- **`effect` sobre `directo.releer()`** con el tipo `equipo` (o `sondeo`): vuelve a leer `/yo` y `actualizarDatos` (cabecera en directo, D55).

**`BarraInferiorComponent`** (`app-barra-inferior`, presentación, input `finalizada`):
```html
<nav class="barra-inferior" [attr.aria-label]="'participante.barra' | t">
  @for (p of pestanas(); track p.ruta) {
    <a [routerLink]="p.ruta" routerLinkActive="activa" ariaCurrentWhenActive="page">
      <svg aria-hidden="true" …></svg><span>{{ p.clave | t }}</span>
    </a>
  }
</nav>
```
- `pestanas()`: EN_CURSO → bloques, vías, puntos, clasificación; FINALIZADA → puntos, clasificación (D25).
- Estilo:
  - `display:flex`, cada `a` con `flex:1; min-height:56px; flex-direction:column; align-items:center; justify-content:center; gap:2px; font-size:12px; color:var(--texto-suave)`;
  - `.activa { color: var(--principal); font-weight:700; box-shadow: inset 0 3px 0 var(--principal); }` (línea arriba, como en el boceto);
  - fondo blanco con borde superior `1px solid var(--borde)`;
  - P19 y P20.

**`ClasificacionParticipanteComponent`** (contenedor). Signals:
- `datos: ClasificacionParticipante | null`;
- `elegida: number | null` (categoría elegida a mano);
- `propiaAnterior: number | null`;
- `errores`, `aviso` (`avisos.tomar()` al iniciar: RESULTADOS_CERRADOS de Bloques, RF16).

`clasificacion-participante.util.ts`:
```ts
/** RF6, D3, D54: la categoría a mostrar. Por defecto la propia; si la propia cambió desde la lectura anterior, la nueva;
 *  si la elegida ya no existe, la propia; sin propia (o inexistente), la primera; sin categorías, null. */
export function categoriaVisible(c: ClasificacionParticipante, elegida: number | null, propiaAnterior: number | null): number | null;
```
Al aplicar una lectura: si `c.categoriaId !== propiaAnterior && propiaAnterior !== null`, entonces `elegida = null` (salta a la nueva); después `propiaAnterior = c.categoriaId`.

Plantilla (estilo de la 008: `.tarjeta`, `.etiqueta.total`):
- `@if (datos()?.oculta)` → `<section class="tarjeta oculta"><p>` con `participante.clasificacion.oculta.EN_CURSO` o `.FINALIZADA` (RF9);
- si no:
  - `<h1>` con `participante.clasificacion.directo` o `participante.clasificacion.final` (D22);
  - el selector `role="group"` con un `<button aria-pressed>` por categoría (al menos 44 px, `flex-wrap: wrap`, estilo del control segmentado de la 008: fondo `var(--gris-boton)`, la elegida en blanco y en negrita; D23), que no se pinta con una categoría;
  - la lista `<ol class="clasificacion-movil">` con `@for (f of filas(); track f.equipoId)` y `<li class="tarjeta fila" [class.fila-propia]="f.equipoId === datos()!.equipoId" [attr.aria-label]="…">`:
    - `posición` `clasificacion.posicion` + `<span class="etiqueta empate">` si `f.empate`;
    - el nombre (sin `text-overflow`, con `overflow-wrap:anywhere`);
    - en la propia, `<span class="suave">` `participante.vos` / `participante.ti`;
    - `<span class="etiqueta total">` `puntos.pts`;
  - la fila propia lleva un `aria-label` "<nome>, Vós" (D24), y ninguna fila es pulsable (sin `button` ni `tabindex`, RF8);
  - vacía: `clasificacion.vacia` / `clasificacion.vacia_individual`.
- Encima de todo: `@if (directo.sinConexion()) <p class="sen-conexion" role="status">` con `directo.sen_conexion` (la de la 009).
- **Errores de la lectura:**
  - RESULTADOS_CERRADOS → `navigate(['/participante'], { replaceUrl: true })` sin aviso (D69);
  - SESION_* → `rutaPorError`;
  - SEN_CONEXION → `directo.lecturaFallida(true)`;
  - el resto → `errores`.
- **Cada lectura correcta:**
  - `contexto.informar(c.estadoCompeticion, c.oculta)` + `directo.lecturaOk()`;
  - si `estadoCompeticion === 'FINALIZADA' && !c.oculta`, `directo.detener()` (D38).

`.fila-propia` en `styles.css`: `background: var(--acento-claro); border: 2px solid var(--acento);` (el naranja de la 008, D46). `--acento-claro` no existe todavía: se añade en `:root` junto a `--acento` (`#fbeee2`, un naranja muy claro con el contraste suficiente para el texto oscuro).

**Bloques, Vías y Puntos.**
- Sale `<app-pestanas-participante />`, y `pestanas-participante.component.ts` y su spec se borran (grep antes).
- Cada lectura correcta → `contexto.informar(d.estadoCompeticion)`. `rutaPorError` no cambia: RESULTADOS_CERRADOS → `/participante` con aviso; la bienvenida reenvía por estado.
- Puntos y Vías se ven igual que en la 008 (RF10: sin posición).

**`BienvenidaComponent`** (RF3, RF19, D49, D52):
- en `ngOnInit` y en `releer()`, `EN_CURSO` → `/participante/bloques` y `FINALIZADA` → `/participante/clasificacion`, los dos con `replaceUrl`;
- el aviso pendiente (`avisos.tomar()`) **solo se toma si la pantalla se queda** (INSCRIPCION_ABIERTA): con EN_CURSO o FINALIZADA se deja para la pantalla de destino (Bloques ya lo toma; Clasificación también). Así el aviso de RESULTADOS_CERRADOS de RF16 llega a "Clasificación".

**`EntradaComponent`** (RF18, D44, PA1, decisión de Jorge):
- `opcionesEquipo(info, sesion)` lee `info.estadoCompeticion`: en FINALIZADA nunca `unirse`;
- el `resumen` en FINALIZADA solo lleva la parte "Lucía xa entrou" (sin plazas);
- si en FINALIZADA no queda ninguna opción de entrada (`xaEstou` ni `outraPersoa`), se muestra `sesion.rematada` en gris (PA1);
- "Continuar como" sigue yendo a `/participante` (la bienvenida reenvía).

**`UnirseComponent`** (RF31): debajo de `.privacidade`, `<p class="privacidade">` con `entrada.clasificacion_publica` o `entrada.clasificacion_publica.individual`. No se muestra en "Xa estou" ni en "Xa entrei antes", que son otro componente.

### 3.4 Directo del participante (T5)

`DirectoParticipanteService`:
```ts
export type TipoAviso = 'equipo' | 'competicion' | 'visibilidad' | 'sondeo';
export interface Relectura { n: number; tipos: ReadonlySet<TipoAviso>; }
readonly releer = signal<Relectura>({ n: 0, tipos: new Set() });
readonly sinConexion = signal(false);
/** Sube cuando el canal se cierra por un motivo que el área debe comprobar releyendo /yo (409, 401, estado FINALIZADA). */
readonly cierre = signal(0);
iniciar(): void; detener(): void; lecturaOk(): void; lecturaFallida(sinRed: boolean): void;
```
1. **Apertura:** `fetch('/api/participante/directo', { headers: { Authorization: 'Bearer ' + sesion.sesion()!.token, Accept: 'text/event-stream, application/json' }, signal })` con `FETCH` (de `core/directo`).
2. **Respuesta no 200:**
   - 401 → `detener()` + `sesion.borrar()` + `cierre` sube;
   - 409 RESULTADOS_CERRADOS → `detener()` (sin reintentos, D66) + `cierre` sube + una `releer` con `sondeo`;
   - otro 4xx → `detener()`;
   - 5xx → canal caído (paso 4).
3. **200:**
   - `listo` → para la consulta y los reintentos y añade `sondeo` a los tipos pendientes con la misma espera aleatoria que `cambio` (D71): una relectura completa al abrirse o reabrirse el canal, que se junta con los `cambio` que lleguen durante la espera;
   - `cambio` → se juntan los `tipos` y, si no hay espera en marcha, `setTimeout(…, Math.floor(aleatorio() * 500))` y luego `releer.update(r => ({ n: r.n + 1, tipos: juntados }))` (RF33, D67);
   - `estado` FINALIZADA → `detener()` + `cierre` sube.
4. **El flujo termina o falla la red:** como la 009: `releer` con `sondeo` enseguida y cada 10 s; reintentos a los 2, 5 y 10 s y después cada 10 s. Cada reintento pasa por el paso 2, así el motivo del cierre (sesión sustituida, publicada, plazo vencido) sale de la respuesta (RF14, RF30).
5. **`sinConexion`:** como la 009 (canal no abierto y la última `lecturaFallida(true)` sin una `lecturaOk()` posterior).

**Reacción de cada pantalla** (`effect` sobre `directo.releer()`, saltándose el valor inicial `n === 0`):
- **Bloques, Vías y Puntos:** releen si `tipos` tiene `equipo` o `sondeo` (no con solo `competicion` ni `visibilidad`, RF11). Bloques aplica P15.
- **Clasificación:** relee con cualquier tipo.
- Todas informan `lecturaOk` / `lecturaFallida(status === 0)` y pintan `participante.sen_conexion_datos` (Bloques, Vías, Puntos) o `directo.sen_conexion` (Clasificación) con `role="status"` cuando `directo.sinConexion()` (D20).

### 3.5 Pruebas y casos del front que cambian

- `pestanas-participante.component.spec.ts` sale. `bloques`, `vias-participante` y `puntos` `.spec` dejan de buscar las pestañas y se proveen `ContextoParticipanteService` y un `DirectoParticipanteService` falso.
- `entrada.component.spec.ts`: `opcionesEquipo` con `estadoCompeticion`.
- `boton-estado` y `competicion.component.spec.ts`: "Finalizar" ahora hace un `GET` antes del diálogo.

### 3.6 Textos (`gl.ts`)

| Clave | Valor | Tarea |
| --- | --- | --- |
| `participante.pestana.clasificacion` | `Clasificación` | T4 |
| `participante.barra` | `Pantallas da competición` (nombre accesible de la barra) | T4 |
| `participante.clasificacion.directo` / `.final` | `Clasificación en directo` / `Clasificación final` | T4 |
| `participante.clasificacion.oculta.EN_CURSO` | `A organización ocultou a clasificación` | T4 |
| `participante.clasificacion.oculta.FINALIZADA` | `A clasificación final publicarase na entrega de premios` | T4 |
| `participante.vos` / `participante.ti` | `Vós` / `Ti` | T4 |
| `participante.fila_propia` | `{nome}, {vos}` (nombre accesible de la fila propia) | T4 |
| `participante.categorias` | `Categorías` (nombre del grupo del selector) | T4 |
| `entrada.clasificacion_publica` | `O nome do equipo e os seus puntos aparecerán na clasificación, á vista do resto de participantes da competición.` | T4 |
| `entrada.clasificacion_publica.individual` | `O teu nome e os teus puntos aparecerán na clasificación, á vista do resto de participantes da competición.` | T4 |
| `participante.sen_conexion_datos` | `Sen conexión. Os datos poden non estar ao día.` | T5 |
| `visibilidade.mostrar` | `Mostrar clasificación` | T3 |
| `visibilidade.visible` / `visibilidade.oculta` | `Visible` / `Oculta` | T3 |
| `finalizar.ocultar` | `Ocultar a clasificación ata publicala` | T3 |
| `finalizar.ocultar.non` | `A clasificación final quedará publicada e non se poderá volver ocultar.` | T3 |
| `finalizar.ocultar.si` | `Poderás publicala despois desde «Resultados».` | T3 |
| `publicacion.pendente` | `A clasificación final aínda non está publicada` | T3 |
| `publicacion.boton` | `Publicar clasificación` | T3 |
| `publicacion.confirmar` | `Publicar a clasificación final? Todo o mundo poderá vela e non se poderá volver ocultar.` | T3 |
| `publicacion.publicar` | `Publicar` (botón del diálogo; "Cancelar" es `comun.cancelar`) | T3 |
| `publicacion.feita` | `Clasificación publicada` | T3 |
| `aviso.COMPETICION_FINALIZADA` / `erro.COMPETICION_FINALIZADA` | `A competición xa rematou: a clasificación só se pode publicar desde «Resultados». Cargouse de novo co seu estado actual.` | T3 |

Se reutilizan: `participante.pestana.bloques|vias|puntos`, `estado.FINALIZADA`, `clasificacion.posicion`, `clasificacion.empate`, `clasificacion.vacia(_individual)`, `puntos.pts`, `directo.sen_conexion`, `sesion.rematada`, `comun.cancelar`, `aviso.TRANSICION_NO_PERMITIDA`, `erro.RESULTADOS_CERRADOS`.

## 4. Cómo se prueba cada RF

| RF | Back (JUnit / IT) | Front (Vitest) |
| --- | --- | --- |
| RF1, RF2 | — | `barra-inferior.spec` (4 y 2 pestañas, orden, `aria-current`, `aria-label`, iconos `aria-hidden`); `area-competicion.spec` (marca "Finalizada", sin barra sin estado, `bloques`/`vias` en FINALIZADA → clasificación con `replaceUrl`) |
| RF3, RF19 | `PeriodoLecturaIT` (`/yo` 200 en el periodo) | `bienvenida.spec` (EN_CURSO → bloques, FINALIZADA → clasificación, en `ngOnInit`, "Comprobar de novo" y tras EDICION_PARTICIPANTE_CERRADA; el aviso no se consume al redirigir); `entrada.spec` ("Continuar como" va a `/participante`) |
| RF4, RF5, RF8 (servidor), D70 | `ClasificacionParticipanteIT` | — |
| RF6, RF7, RF8, RF9 | — | `clasificacion-participante.util.spec` (`categoriaVisible`: propia por defecto, elegida, elegida inexistente, salto D54); `clasificacion-participante.spec` (título por estado, selector con `aria-pressed` y oculto con una, "Empate", "0 pts", fila propia con clase, "Vós"/"Ti" y `aria-label`, otra categoría sin resaltar y sin petición, ninguna fila pulsable, textos de oculta por estado, vacía) |
| RF10 | — | `puntos.spec` (sin "º" ni posición) |
| RF11, RF12, RF33 (cliente) | — | `directo-participante.service.spec` (cabecera, retardo aleatorio con `ALEATORIO` falso y temporizadores falsos, tipos juntados); `bloques.spec` (relee con `equipo`, no con `competicion`; ninguna relectura durante una pulsación, ni por aviso ni por `sondeo`, y una sola después); `puntos.spec` / `vias.spec` (relee con `equipo`); `clasificacion-participante.spec` (relee con `competicion`, conserva la categoría elegida y salta si cambia la propia); `area-competicion.spec` (`equipo` → `/yo` y cabecera nueva) |
| RF13, RF14, RF30, RF33 (servidor) | `CanalParticipanteTest`, `DirectoParticipanteIT` | — |
| RF14, RF15, RF16, RF30 (cliente) | — | `directo-participante.service.spec` (401 → borra sesión y `cierre`; 409 → sin reintento, `cierre` y una relectura; flujo cortado → sondeo cada 10 s y reintento a 2 s; `sinConexion`); `area-competicion.spec` (`cierre` → relee `/yo`; EN_CURSO → FINALIZADA → clasificación; FINALIZADA publicada no inicia el canal); `clasificacion-participante.spec` (FINALIZADA publicada → `detener`; aviso de RESULTADOS_CERRADOS mostrado); línea "Sen conexión…" con su texto en las cuatro pantallas |
| RF17, RF18, RF20, RF21 | `PlazoLecturaTest`, `PeriodoLecturaIT` | `entrada.spec` (FINALIZADA: sin "Unirme"/"Entrar", sin plazas, PA1); `bienvenida.spec` / `area-competicion.spec` (SESION_FINALIZADA → rematada) |
| RF22, RF23 | `VisibilidadClasificacionIT`, `DirectoParticipanteIT` | — |
| RF24 | — | `interruptor-clasificacion.spec` (`role="switch"`, `aria-checked`, texto "Visible"/"Oculta", desactivado mientras envía, sin cambio hasta la respuesta, error en sitio, COMPETICION_FINALIZADA → `rechazado`); `competicion.component.spec` (tarjeta arriba del paso 1, no en el paso 2, en "Datos básicos" fuera del `<form>`, no activa `haiCambios`, `detalle` actualizado sin cambiar `version`, COMPETICION_FINALIZADA → aviso y recarga); `resultados.component.spec` (interruptor junto al título en EN_CURSO, no en FINALIZADA) |
| RF25 | `VisibilidadClasificacionIT` (casilla) | `casilla-finalizar.spec` (línea gris según la casilla); `competicion.component.spec` (GET antes del diálogo; casilla según la relectura; el envío lleva `ocultarClasificacion`; cancelar no envía nada; relectura fallida → error debajo de la cabecera y sin diálogo; relectura con FINALIZADA → aviso y recarga) |
| RF26 | `VisibilidadClasificacionIT` (publicar) | `publicacion-clasificacion.spec` (aviso + botón; confirmación con "Publicar"/"Cancelar"; confirmar → POST `publicar-clasificacion`, nunca PUT; cancelar no envía nada; "Clasificación publicada" sin control); `dialogo-confirmacion.spec` (contenido proyectado y textos propios) |
| RF27, RF28 | — | Comprobación manual (375 px); los puntos solo salen del servidor (los specs pintan lo que llega) |
| RF29 | — | Las claves de 3.6 existen en `gl.ts` (los specs buscan los textos) |
| RF31 | — | `unirse.spec` (texto por parejas e individual) |
| RF32 | — | `area-competicion.spec` (INSCRIPCION_ABIERTA → bienvenida con `replaceUrl`); `clasificacion-participante.spec` (RESULTADOS_CERRADOS → bienvenida sin aviso) |

## 5. Riesgos

- **Contrato de "Finalizar".** Desde T1 el servidor exige `ocultarClasificacion`: el cliente de hoy recibiría PETICION_INVALIDA. Por eso T1 incluye el cambio de una línea en `CompeticionesService.cambiarEstado` (envía `false` con FINALIZADA, como se comporta hoy) con su test, hasta que T3 ponga la casilla. Hay que adaptar `ClienteApi.estado` y los IT de 2.6.
- **IT que suponían "FINALIZADA = sesión muerta".** Con el periodo, los que finalizan por la API caen dentro de él. El implementer debe buscarlos todos (grep de SESION_FINALIZADA y ENTRADA_CERRADA en los IT) y adaptarlos (2.6) sin perder lo que probaban.
- **Validación de la sesión en el canal.** Una consulta por suscripción en cada envío y latido. Con unos 70 móviles va sobrado; si en el piloto hubiese muchos más, se podría pasar a una consulta por competición. Se anota, no se hace.
- **Temporizadores y concurrencia en `CanalParticipante`.** La agrupación por suscripción tiene estado mutable: todo acceso a `pendientes`, `ultimoEnvio` y `envioProgramado` va con `synchronized` sobre la suscripción. Los tests usan un programador manual para no depender del tiempo real.
- **Conexiones abiertas.** Cada móvil mantiene una petición asíncrona abierta (sin hilo dedicado). Nginx en producción necesita `proxy_buffering off` y un `proxy_read_timeout` mayor que 25 s en `/api/` (configuración del despliegue, como en la 009). Con el proxy de desarrollo de Angular los eventos podrían llegar en bloque: se anota en la comprobación manual.
- **Relecturas encadenadas.** El área relee `/yo` con `equipo` y la pantalla relee lo suyo: son dos lecturas por aviso del propio equipo. Es aceptable (ligeras), y la agrupación de 1 s lo limita.
- **Rutas anidadas del participante.** Al mover las cuatro pantallas bajo un padre, `participanteGuard` y `withComponentInputBinding` siguen valiendo, pero hay que comprobar que `/participante` (bienvenida) sigue resolviéndose antes que el área (orden de las rutas y `pathMatch: 'full'`).
- **`:has()` en CSS** (P20): lo admiten los navegadores móviles actuales. En uno antiguo, el logotipo quedaría tapado por la barra, sin perder funcionalidad.
- **El organizador no ve en directo el interruptor de otro organizador** (D37). Lo cubre COMPETICION_FINALIZADA + la recarga.

## 6. Comprobación manual (no es tarea de código)

Al terminar T5, Jorge comprueba en http://localhost:4200, con su sesión iniciada y una competición de prueba EN_CURSO con dos o tres categorías (y otra individual con alguien "Pendente"). Usa un móvil (o la vista de 375 px de las herramientas del navegador) y otra ventana privada para la compañera, y compara con `bocetos/pantallas/ClasificacionMovil.png` (salvo las diferencias anotadas en "Contexto" de la spec):
- **Barra inferior:** 4 pestañas con icono y texto, activa en verde con la línea arriba, sin desplazamiento horizontal; la última tarjeta y el logotipo se ven encima de la barra.
- **Clasificación:** la categoría propia abierta, la fila naranja con "Vós", "Empate", el cambio de categoría sin recarga y nombres largos en dos líneas.
- **Directo:** la compañera marca un bloque y en menos de 3 s cambian "Clasificación" y "Puntos"; durante una pulsación en "Bloques" no se pisa el botón.
- **Ocultar:** el organizador apaga el interruptor en "Resultados" y el móvil pasa a "A organización ocultou a clasificación"; "Puntos" sigue igual.
- **Finalizar:** la casilla aparece marcada y la línea gris cambia con ella; tras finalizar con la casilla marcada, el móvil (con "Clasificación" abierta) muestra "A clasificación final publicarase…" con la barra de dos pestañas y la marca "Finalizada"; "Publicar clasificación" pide confirmación y el móvil muestra la clasificación final sin recargar.
- **Periodo:** en otro navegador, el código del equipo → "Xa estou no equipo" → "Clasificación"; sin "Unirme ao equipo".
- **Herramientas del navegador (Red):** la petición `directo` lleva `Authorization` y la dirección no lleva el token.
