# Tareas - 009-clasificacion-directo

Tareas de la spec aprobada el 19/11/2026. **Orden obligatorio.** Cada tarea:
- incluye sus tests (TDD: primero el test, después el código);
- deja la aplicación funcionando y la suite afectada en verde;
- se revisa y se commitea por separado en la rama `feature/009-clasificacion-directo` (desde `develop`).

El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados). No hay preguntas abiertas.

**Back y front.** T1 y T2 son solo back; T3 a T5, solo front. Para el "Hecho cuando":
- base de datos de Docker en marcha (`docker compose up -d`), el back como siempre y http://localhost:4200;
- Jorge inicia sesión él mismo y usa competiciones de prueba: una de parejas EN_CURSO con dos o tres categorías, un equipo sin nadie dentro y un participante que haya entrado con su código y su PIN; y otra individual;
- en T1 y T2 la comprobación se hace con Swagger (http://localhost:8080/swagger-ui.html) o con las herramientas del navegador, porque el front todavía no usa lo nuevo.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta:
- back: `cd back && ./mvnw test -Dtest=...`;
- front: `cd front && npx ng test --include=...`.

Al final de la tarea, ejecuta una vez la suite completa de su lado, en primer plano: `cd back && ./mvnw test` (T1, T2) o `cd front && npm test` (T3 a T5). El coordinador no la repite.

- [x] T1 - Back: clasificación por categoría con empates y ficha del equipo ampliada, también en FINALIZADA:
  - `OrdenClasificacion` (nuevo, T-1): orden por puntos, clave alfabética de D32 e id; posiciones compartidas y empate solo con más de 0 puntos; equipos a 0 con posición consecutiva;
  - `PuntosEquipo` y `ResultadoRepository.sumarPorEquipo` (T-2); `CalculoClasificacion` (nuevo, T-2, 2.2);
  - DTO nuevos `ClasificacionDto`, `CategoriaClasificacionDto`, `FilaClasificacionDto` (con `sinNadieDentro`) y `ResumenPersonaDto`; `FichaEquipoDto` con `estadoCompeticion`, `categoriaId`, `categoriaNombre`, `posicion`, `empate`, `puntos` y `personas` (2.1);
  - `ConsultaResultados.ficha` con la fila de la clasificación y el resumen por persona (2.2);
  - `ResultadosOrganizadorService`: `clasificacion()` y `ficha()` con `REPEATABLE_READ` (T-3) y `paraClasificacion` (EN_CURSO y FINALIZADA, si no RESULTADOS_CERRADOS; T-4). La edición, el registro y el borrado siguen solo en EN_CURSO;
  - `ResultadosOrganizadorController`: `GET /api/competiciones/{id}/resultados/clasificacion` (T-7).

  Tests (primero):
  - `OrdenClasificacionTest` (nuevo, 2.4);
  - `ClasificacionIT` (nuevo, 2.4: cálculo, empates, sin nadie dentro, individual "Pendente", ficha ampliada coherente con la clasificación, estados, credenciales y orden de errores);
  - `ResultadosOrganizadorIT` adaptado (ficha 200 en FINALIZADA);
  - `ClienteApi` con los atajos `resultadosClasificacion` y, para T2, `resultadosDirecto`.

  (RF1, RF2, RF3, RF4, RF5, RF10; D21, D28, D30, D32, D35, D36)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - en Swagger, con el token de Jorge, `GET /api/competiciones/{id}/resultados/clasificacion` de la competición de prueba EN_CURSO devuelve `estadoCompeticion: "EN_CURSO"` y las categorías en orden, con los equipos ordenados por puntos, los de 0 con posición consecutiva y sin empate, y el equipo vacío con `sinNadieDentro: true`;
  - tras marcar un bloque como participante, los puntos de su equipo suben;
  - la ficha (`GET …/resultados/equipos/{equipoId}`) trae la categoría, la posición, los puntos (iguales a los de la clasificación) y el resumen por persona;
  - con la competición FINALIZADA (otra de prueba), las dos lecturas responden 200 y el registro responde 409 RESULTADOS_CERRADOS.

  Commit: `Back: clasificación por categoría con empates e ficha do equipo ampliada, tamén en FINALIZADA`

- [x] T2 - Back: canal en directo (SSE) de la clasificación para el organizador:
  - evento `CambioCompeticion` (nuevo, T-5), publicado en `RegistroResultados.registrar` (solo si cambia) y `borrar`, `EntradaService.unirse`, `ParticipanteService.corregirDatos`, `InscripcionService` (`crearEquipo`, `editarEquipo`, `eliminarEquipo`, `editarParticipante`, `eliminarParticipante`) y `CompeticionService.cambiarEstado` (FINALIZADA). Avisa también con cambios solo de talla (decisión de T-5);
  - `CanalDirecto` (nuevo, T-6, 2.3): suscripciones por competición, `listo` al abrir, `cambio` tras el *commit* (`@TransactionalEventListener(AFTER_COMMIT)`) enviado en hilo virtual, `estado` + cierre de todas las suscripciones al finalizar, cierre programado al caducar el JWT, latido cada 25 s y retirada de las suscripciones caídas;
  - `DirectoConfig` (nuevo) con `@EnableScheduling`;
  - `ResultadosOrganizadorService.abrirDirecto` con `cargarParaModificar` (organización del token y bloqueo frente a "Finalizar") y solo en EN_CURSO (si no, RESULTADOS_CERRADOS);
  - `ResultadosOrganizadorController`: `GET …/resultados/directo` → `SseEmitter`, sin `produces`, con las cabeceras `Cache-Control: no-cache, no-transform` y `X-Accel-Buffering: no` (T-7);
  - `SecurityConfig`: `dispatcherTypeMatchers(ASYNC, ERROR).permitAll()` (2.3). El token en la dirección sigue sin aceptarse (no se activa `allowUriQueryParameter`).

  Tests (primero):
  - `CanalDirectoTest` (nuevo, 2.4);
  - `DirectoIT` (nuevo, 2.4: avisos de cada tipo de cambio y ninguno con el mismo nivel; aislamiento entre competiciones y organizaciones; cierre al finalizar y al caducar el token; errores 401 sin cabecera y con `?access_token=`, 403 monitor y participante, 404 otra organización, 409 en INSCRIPCION_ABIERTA y FINALIZADA).

  (RF15, RF18 en la parte del servidor; D26, D30, D31, D33)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - con el back en marcha, Jorge abre el canal desde la consola del navegador (o con `curl -N -H "Authorization: Bearer <token>" http://localhost:8080/api/competiciones/{id}/resultados/directo`) y ve `event:listo`;
  - al marcar un bloque como participante en otra ventana, aparece `event:cambio` en menos de un segundo;
  - pasados unos 30 s se ve el latido (`:`);
  - al pulsar "Finalizar" llegan `event:estado` y el cierre;
  - la misma petición sin cabecera, o con el token en la dirección, responde 401.

  Commit: `Back: canle en directo (SSE) da clasificación para o organizador`

- [x] T3 - Front: direcciones por nivel, pestaña "Resultados" también en FINALIZADA y vista de la clasificación:
  - `competicion.routes.ts` (T-8): *matcher* con `equipoId` y `pruebaId`; `apartados.ts`: "resultados" en FINALIZADA y como pestaña por defecto;
  - `CompeticionComponent` (3.2): inputs `equipoId` y `pruebaId`, `[estado]` y `(competicionFinalizada)` a `<app-resultados>`, y `releerDetalle` `protected`;
  - `modelos.ts` y `ResultadosService.clasificacion()` (3.1); sale `buscar()` del servicio del organizador (grep antes);
  - `clasificacion.util.ts` (nuevo, 3.3) y `ClasificacionComponent` (nuevo, 3.3): título, selector, buscador y tabla con "Empate", "Sen ninguén dentro", "Pendente", "Ver ficha" y los mensajes vacíos;
  - `ResultadosComponent` reescrito como contenedor de los tres niveles (3.2). La ficha y la edición usan todavía los componentes de hoy, abiertos por su dirección; RESULTADOS_CERRADOS, EQUIPO_NO_ENCONTRADO y PRUEBA_NO_ENCONTRADA llevan a la clasificación con `replaceUrl`;
  - `styles.css`: etiquetas compartidas con `.vista-resultados` (T-10) y los estilos de la clasificación (T-9);
  - `gl.ts` (3.6, filas T3); salen `resultados.titulo`, `resultados.buscar`, `resultados.buscar_individual` y `resultados.volver_busca` si nadie más las usa (grep antes).

  Tests (primero): los de T3 del apartado 4 (`competicion.routes`, `apartados`, `clasificacion.util` y `clasificacion.component` nuevos o ampliados; `resultados.component` reescrito; `competicion.component` ampliado).

  (RF6, RF7, RF8, RF9, RF21, RF22, RF23 y RF24 de esta parte; RF14 en las reacciones a errores; D3, D16, D17, D22, D24, D29, D36, D37)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, en la competición de prueba EN_CURSO, "Resultados" muestra "Clasificación en directo · <primera categoría>", el selector (que cambia de categoría sin recargar), el buscador (filtra por equipo y por persona dentro de la categoría, con el contador "Equipos (N de M)"), las posiciones con "Empate" solo con puntos, los equipos a 0 con posición, "Sen ninguén dentro" sin "Ver ficha" y el efecto al pasar el ratón por las filas;
  - al pulsar una fila se abre la ficha (aún con el aspecto de hoy) con su propia dirección, y "Atrás" vuelve a la clasificación con la misma categoría y búsqueda;
  - recargar en la ficha la mantiene;
  - en individual, sin "Integrantes" y con "Pendente";
  - en la competición FINALIZADA, la pestaña "Resultados" se abre por defecto con "Clasificación final".

  Commit: `Front: clasificación por categorías na pestana Resultados, con enderezos por nivel e tamén en FINALIZADA`

- [x] T4 - Front: ficha del equipo nueva y edición con el estilo de las otras dos vistas:
  - `FichaEquipoComponent` reescrito (3.4): una sola cabecera con nombre, categoría, posición, "Empate", "Puntos totais" y el resumen por persona en líneas (individual: solo "Bloques · Vías"), y dos columnas con una tarjeta por prueba (nivel + "+N pts" o "Sen rexistrar"); tarjetas pulsables (botón) solo en EN_CURSO;
  - `ResultadosComponent`: "← Volver á clasificación" en la ficha; en la edición, "← Volver á ficha", título visible y ayuda en gris pequeño (3.2, 3.4); `editable` = EN_CURSO;
  - `EdicionBloqueComponent`: solo estilos (3.4, D18);
  - `styles.css` / estilos de componente: densidad de la ficha (T-9);
  - `gl.ts` (3.6, filas T4): entran las claves `ficha.*`; cambia `resultados.volver_ficha`; sale `resultados.ficha_axuda` (grep antes).

  Tests (primero): los de T4 del apartado 4 (`ficha-equipo.component` reescrito; `resultados.component` ampliado con la edición).

  (RF10 en el cliente, RF11, RF12, RF13, RF14, RF20 y RF23 de esta parte; D6, D10, D11, D18, D19)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, la ficha de un equipo de la competición de prueba EN_CURSO muestra un único bloque arriba con el nombre, la categoría, la posición, los puntos totales y una línea por persona (sin parecer cabecera de las columnas), y debajo "Bloques" y "Vías" en dos columnas con todas las pruebas: "1.º intento +10 pts", "Sen zona +0 pts" o "Sen rexistrar";
  - al pasar el ratón por una tarjeta se resalta y al pulsarla se abre la edición, con "← Volver á ficha", el título "Equipo · B3" y la ayuda en gris;
  - al marcar un nivel y volver, la ficha está al día;
  - con el tabulador se llega a las tarjetas y se abren con Intro;
  - en la competición FINALIZADA la ficha se ve igual pero las tarjetas no se resaltan ni se abren;
  - a menos de 960 px de ancho, las columnas se apilan.

  Commit: `Front: ficha do equipo nova (cabeceira única e tarxetas por proba) e edición co estilo novo`

- [x] T5 - Front: directo con `fetch`, consulta periódica de reserva y aviso sin conexión:
  - `sse.util.ts` (nuevo, `parsearSse`) y `DirectoResultadosService` (nuevo, T-11, 3.5): `fetch` con `Authorization: Bearer` (token `FETCH` inyectable), `listo` / `cambio` (agrupado 300 ms) / `estado`, consulta cada 10 s y reintentos (2, 5, 10 s…) sin canal, 401 → `logout`, 409 → finalizada, 404 → no encontrada, `sinConexion`;
  - `ResultadosComponent` (3.5): inicia el directo solo en EN_CURSO, en la clasificación y la ficha (no en la edición); relee sin vaciar la vista y conserva categoría, búsqueda, desplazamiento y foco (T-12); la línea `directo.sen_conexion` con `role="status"`; FINALIZADA → `competicionFinalizada`;
  - `gl.ts` (3.6, fila T5).

  Tests (primero): los de T5 del apartado 4 (`sse.util` y `directo-resultados.service` nuevos; `resultados.component` ampliado con el directo).

  (RF16, RF17, RF18, RF19 en el cliente; D23, D25, D26, D27, D28, D34)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, con la clasificación abierta en el ordenador y un participante marcando un bloque desde otra ventana, los puntos y el orden cambian solos en menos de 3 s, sin perder la categoría, la búsqueda ni el foco;
  - con la ficha abierta, igual;
  - en la edición no cambia nada solo;
  - en las herramientas del navegador (Red), la petición `directo` lleva la cabecera `Authorization` y no lleva el token en la dirección;
  - al parar el back, a los pocos segundos aparece "Sen conexión. A clasificación pode non estar ao día."; al arrancarlo, desaparece y la clasificación se pone al día;
  - al finalizar la competición desde otra pestaña, la primera pasa sola a "Clasificación final".

  Commit: `Front: clasificación e ficha en directo (SSE con fetch e consulta periódica de reserva)`

## Comprobación final en el navegador (no es tarea de código)

Tras T5 y antes de la validación final de `reviewer`, Jorge repasa la lista del apartado 5 de `plan.md` en el ordenador, comparando con los bocetos de esta carpeta (salvo las diferencias que la spec dice que no valen): clasificación, ficha, edición, "Atrás" y recarga en cada nivel, directo con dos navegadores (menos de 3 s), "Sen conexión…", finalizar desde otra pestaña y la pestaña por defecto en FINALIZADA. Lo que no cuadre se anota como corrección de la tarea que corresponda.

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 009, y antes de fusionar en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria" de `spec.md`: 6.2 (SSE con cabecera y reserva cada 10 s), 6.4 (clasificación, empates, desempate fuera de la aplicación), 6.5 (figura de la clasificación y la ficha, si cabe) y 6.6 (casos "Clasificación en directo" con plazo de 3 s y "Empate na clasificación"). Después: `cd memoria && python merge_completa.py && python build_completa.py`.
