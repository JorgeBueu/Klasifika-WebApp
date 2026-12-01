# Tareas - 010-clasificacion-participante

Tareas de la spec aprobada el 23/11/2026. **Orden obligatorio.** Cada tarea:
- incluye sus tests (TDD: primero el test, después el código);
- deja la aplicación funcionando y la suite afectada en verde;
- se revisa y se commitea por separado en la rama `feature/010-clasificacion-participante` (desde `develop`).

El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados y decisiones). **Decisiones de Jorge (23/11/2026):** PA1 y PA2 (`plan.md`, apartado 0), aplicadas en T4 (PA1) y T3 (PA2). No quedan preguntas abiertas.

**Back y front.** T1 y T2 son de back (T1 lleva además una línea del front para no romper "Finalizar"); T3 a T5, de front. Para el "Hecho cuando":
- base de datos de Docker en marcha (`docker compose up -d`), el back como siempre y http://localhost:4200;
- Jorge inicia sesión él mismo y usa competiciones de prueba:
  - una por parejas EN_CURSO con dos o tres categorías, un equipo sin nadie dentro y dos participantes que hayan entrado con su código y su PIN (dos navegadores o una ventana privada);
  - otra individual con alguien "Pendente";
  - para el periodo de solo lectura, una que se pueda finalizar;
- en T1 y T2 la comprobación se hace con Swagger (http://localhost:8080/swagger-ui.html), `curl` o las herramientas del navegador, porque el front todavía no usa lo nuevo.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta:
- back: `cd back && ./mvnw test -Dtest=...`;
- front: `cd front && npx ng test --include=...`.

Al final de la tarea, ejecuta una vez la suite completa de su lado, en primer plano: `cd back && ./mvnw test` (T1, T2; en T1 también `cd front && npm test`) o `cd front && npm test` (T3 a T5). El coordinador no la repite.

- [x] T1 - Back: periodo de solo lectura de 15 días, clasificación del participante, interruptor, "Publicar clasificación" y casilla de "Finalizar":
  - `PlazoLectura` (nuevo, P1);
  - `SesionEncontrada` + `fechaFin`, `buscarSesion`, `SesionParticipanteProvider` con `Clock` y `SecurityConfig` (P2);
  - `ResultadosParticipanteService`, `ParticipanteService`, `DatosParticipante` y `CalculoPuntos` en el periodo (P3, 2.3), con `estadoCompeticion` en `ResultadosParticipanteDto` y `clasificacionOculta` en `BienvenidaDto`;
  - `EntradaService.comprobarEntrada(e, admiteSoloLectura)` y `estadoCompeticion` en `EquipoPublicoDto` (P4);
  - `CalculoClasificacion.calcularParaParticipante` (P5), DTO nuevos `ClasificacionParticipanteDto`, `CategoriaParticipanteDto` y `FilaParticipanteDto`;
  - `ClasificacionParticipanteService.leer` (sin `abrirDirecto`, que es de T2) y `ClasificacionParticipanteController` con `GET /api/participante/clasificacion` (P6, 2.2);
  - `VisibilidadClasificacionService` (nuevo, P7), `VisibilidadDto` y, en `CompeticionController`, `PUT /{id}/visibilidad-clasificacion` (cuerpo leído a mano, P8) y `POST /{id}/publicar-clasificacion`. Sin eventos todavía: los publica T2;
  - `CodigoError.COMPETICION_FINALIZADA`;
  - `LectorCambioEstado` (nuevo), `CambiarEstadoRequest` + `ocultarClasificacion`, `POST /{id}/estado` con `JsonNode` y `CompeticionService.cambiarEstado` con la casilla (P8, D65);
  - **front, una línea:** `CompeticionesService.cambiarEstado` envía `ocultarClasificacion: false` con FINALIZADA (riesgo 1 de `plan.md`), con su test.

  Tests (primero):
  - `PlazoLecturaTest`, `PeriodoLecturaIT`, `ClasificacionParticipanteIT` y `VisibilidadClasificacionIT` (nuevos, 2.5);
  - `ClienteApi.estado` con la casilla y `estado(id, destino, cuerpoCrudo)`; `ClienteParticipante` con `clasificacion()`; `DatosPrueba.ponerFechaFin`;
  - IT existentes adaptados según 2.6 (grep de SESION_FINALIZADA y ENTRADA_CERRADA);
  - en el front, el spec de `competiciones.service` (o del componente que lo use) con el cuerpo nuevo.

  (RF4, RF5, RF8 en el servidor, RF17, RF18, RF20 y RF21 en el servidor, RF22 sin avisos, RF25 en el servidor; D21, D34, D41, D43, D45, D57, D59, D62 a D65, D70)

  Hecho cuando:
  - `cd back && ./mvnw test` y `cd front && npm test` pasan en verde;
  - en Swagger, con la sesión de un participante de la competición EN_CURSO, `GET /api/participante/clasificacion` trae todas las categorías con posición, nombre y puntos, su `equipoId` y ningún integrante; en la individual no aparece el "Pendente" y las posiciones empiezan en 1.º sin huecos;
  - con el token de Jorge, `PUT /api/competiciones/{id}/visibilidad-clasificacion` con `{"oculta":true}` responde 200 en EN_CURSO (sin CONFIGURACION_BLOQUEADA) y `GET /api/competiciones/{id}` mantiene la misma `version`; la lectura del participante pasa a `oculta: true` sin categorías; con `{"oculta":"si"}`, PETICION_INVALIDA;
  - "Finalizar" desde la pantalla de la competición sigue funcionando (queda publicada); en Swagger, `POST …/estado` con FINALIZADA sin `ocultarClasificacion` sobre otra competición EN_CURSO da PETICION_INVALIDA y la deja EN_CURSO;
  - en la competición ya finalizada, el participante sigue leyendo `/participante/yo`, `/participante/resultados` y `/participante/clasificacion`; registrar un bloque da RESULTADOS_CERRADOS; con el código del equipo, `consulta` y `xa-estou` funcionan y `unirse` da ENTRADA_CERRADA;
  - el interruptor sobre la finalizada da COMPETICION_FINALIZADA y `publicar-clasificacion` responde 200.

  Commit: `Back: período de só lectura de 15 días, clasificación do participante, interruptor de visibilidade e casa de «Finalizar»`

- [x] T2 - Back: canal en directo (SSE) del participante, con avisos por equipo, agrupación y publicación:
  - `CambioCompeticion` con `equipoId`, `oculta` y los tipos VISIBILIDAD y PUBLICADA (P9); publicado con el equipo en `RegistroResultados` (registrar y borrar), `EntradaService.unirse`, `ParticipanteService.corregirDatos` e `InscripcionService` (`avisar(c, equipoId)`); `CompeticionService.cambiarEstado` → `finalizada(c)`; `VisibilidadClasificacionService` → `visibilidad(c)` (solo si cambia y está EN_CURSO) y `publicada(c)` (solo si cambia);
  - `CanalDirecto` ignora VISIBILIDAD y PUBLICADA (el organizador no cambia);
  - `SesionesVigentes` (nuevo, P11) y `CanalParticipante` (nuevo, P10, 2.4): tipos por suscripción y visibilidad, agrupación de 1 s, envío sin esperar y cierre con PUBLICADA y FINALIZADA, validación de la sesión en cada envío y en el latido, cierre programado al acabar el plazo, tiempo máximo de 1 h;
  - `ClasificacionParticipanteService.abrirDirecto` (bloqueo de la fila; RESULTADOS_CERRADOS fuera de EN_CURSO y de FINALIZADA oculta, 2.2) y `GET /api/participante/directo` con `Cache-Control: no-cache, no-transform` y `X-Accel-Buffering: no`, sin `produces`.

  Tests (primero):
  - `CanalParticipanteTest` y `DirectoParticipanteIT` (nuevos, 2.5);
  - `CanalDirectoTest` y `DirectoIT` adaptados a las fábricas nuevas de `CambioCompeticion`, más el caso "el interruptor y publicar no llegan al organizador";
  - `ClienteParticipante` con el atajo del canal.

  (RF13, RF14, RF23, RF30 y RF33 en el servidor; D46, D51, D58, D66, D67)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - con el back en marcha, `curl -N -H "Authorization: Bearer <sesión de Marta>" http://localhost:8080/api/participante/directo` muestra `event:listo`;
  - al marcar un bloque con la sesión de Lucía llega `event:cambio` con `"equipo"` en menos de un segundo; uno de otro equipo llega solo con `"competicion"`, y con la clasificación oculta no llega;
  - dos bloques seguidos dan como mucho un aviso por segundo;
  - al apagar el interruptor llega `"visibilidad"`;
  - pasados unos 30 s se ve el latido (`:`);
  - al finalizar con la casilla marcada llegan `event:estado` y el cierre; al volver a abrir, `listo`; al publicar, `event:cambio` con `"visibilidad"` y el cierre; abrir otra vez da 409 RESULTADOS_CERRADOS;
  - la misma petición sin cabecera, o con el token en la dirección, responde 401.

  Commit: `Back: canle en directo (SSE) do participante, con avisos por equipo, agrupación e publicación`

- [x] T3 - Front (organizador): interruptor "Mostrar clasificación", casilla de "Finalizar" y "Publicar clasificación":
  - `CompeticionesService`: `cambiarEstado(id, estado, ocultarClasificacion?)`, `cambiarVisibilidad` y `publicarClasificacion`; `VisibilidadDto` en `modelos.ts` (3.2);
  - `DialogoConfirmacionComponent` con `<ng-content />`, `textoConfirmar` y `textoCancelar` (P18);
  - `InterruptorClasificacionComponent` y `CasillaFinalizarComponent` (nuevos, 3.2);
  - `CompeticionComponent`:
    - tarjeta del interruptor arriba del paso 1 y arriba del formulario de "Datos básicos" en INSCRIPCION_ABIERTA, con el error dentro de la tarjeta; en EN_CURSO, a la derecha del título de la clasificación de "Resultados" (línea de abajo en 375 px), y si falla vuelve a su posición con el error junto a él (PA2, decisión de Jorge);
    - `visibilidadCambiada` sin tocar la versión;
    - "Finalizar" con relectura previa, casilla y `ocultarClasificacion` (D47, D68);
  - `competicion.util.ts`: COMPETICION_FINALIZADA de vista desactualizada;
  - `PublicacionClasificacionComponent` (nuevo, 3.2);
  - `ClasificacionComponent` con la ranura `[accion-titulo]`;
  - `ResultadosComponent`:
    - input `clasificacionOculta` y sus outputs;
    - interruptor junto al título en EN_CURSO;
    - publicación encima de la clasificación final y de la ficha en FINALIZADA;
  - `gl.ts` (3.6, filas T3).

  Tests (primero):
  - `interruptor-clasificacion`, `casilla-finalizar` y `publicacion-clasificacion` (nuevos);
  - `dialogo-confirmacion`, `competicion.component`, `competicion.util` y `resultados.component` ampliados (apartado 4, filas RF24 a RF26).

  (RF24, RF25 y RF26 en el cliente; RF27 y RF29 de esta parte; D28, D36, D39, D40, D42, D43, D47, D62, D68)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, en una competición en BORRADOR, el paso 1 tiene arriba la tarjeta "Mostrar clasificación · Visible"; al apagarla pasa a "Oculta" sin recargar; con un cambio sin guardar en el formulario, "Seguinte" guarda sin COMPETICION_MODIFICADA; en el paso 2 no hay interruptor;
  - en INSCRIPCION_ABIERTA, en "Datos básicos", el interruptor no hace saltar la pregunta de cambios sin guardar;
  - en EN_CURSO, "Resultados" lo tiene a la derecha del título y la tabla sigue completa al ocultar;
  - sin red (back parado), el interruptor vuelve a su estado y se ve el error;
  - "Finalizar" abre el diálogo con la casilla marcada según la visibilidad actual y la línea gris cambia al marcarla; tras finalizar con la casilla marcada, "Resultados" muestra "A clasificación final aínda non está publicada" con "Publicar clasificación", que pide confirmación ("Publicar" / "Cancelar") y deja "Clasificación publicada";
  - con dos pestañas, finalizar en una y tocar el interruptor en la otra muestra el aviso de COMPETICION_FINALIZADA y recarga.

  Commit: `Front: interruptor «Mostrar clasificación», casa de «Finalizar» e «Publicar clasificación» para o organizador`

- [x] T4 - Front (participante): barra inferior, pestaña "Clasificación" y periodo de solo lectura:
  - `core/directo/` con `FETCH` y `sse.util.ts` movidos (P14; el organizador importa de allí);
  - `modelos.ts` y `EntradaService.clasificacion()` (3.1);
  - rutas anidadas (3.3);
  - `ContextoParticipanteService` y `AreaCompeticionComponent` (nuevos, P12, P13; en esta tarea, sin canal: `/yo` al iniciar, marca "Finalizada", redirecciones de RF2 y RF32);
  - `BarraInferiorComponent` (nuevo, P19, P20); sale `PestanasParticipanteComponent`;
  - `ClasificacionParticipanteComponent` y `clasificacion-participante.util.ts` (nuevos, 3.3);
  - `.fila-propia` y `--acento-claro` en `styles.css`;
  - `BloquesComponent`, `ViasParticipanteComponent` y `PuntosComponent` sin las pestañas e informando del estado;
  - `BienvenidaComponent`: FINALIZADA → clasificación y aviso solo si se queda;
  - `EntradaComponent`: opciones y resumen en FINALIZADA; sin ninguna entrada posible, el equipo con el texto gris "A competición rematou e xa non se pode entrar." y "Escribir outro código" (PA1, decisión de Jorge);
  - `UnirseComponent`: RF31;
  - `gl.ts` (3.6, filas T4).

  Tests (primero): `barra-inferior`, `area-competicion`, `clasificacion-participante` y `clasificacion-participante.util` (nuevos); `bloques`, `vias-participante`, `puntos`, `bienvenida`, `entrada` y `unirse` adaptados (apartado 4, filas RF1 a RF10, RF17 a RF21, RF31 y RF32); `sse.util.spec` movido.

  (RF1, RF2, RF3, RF6, RF7, RF8, RF9, RF10, RF19, RF20, RF27, RF28, RF29 de esta parte, RF31, RF32; RF18 en el cliente; D2 a D5, D18, D22 a D25, D44, D49, D52, D53, D69)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, en el móvil (o 375 px), con la competición de prueba EN_CURSO, el participante ve abajo "Bloques · Vías · Puntos · Clasificación" con iconos, sin desplazamiento horizontal y con el logotipo visible encima de la barra;
  - "Clasificación" se abre en su categoría, con su fila en naranja y "Vós", "Empate" donde toca y el selector cambiando sin recarga (sin selector en la individual, con "Ti" y sin el "Pendente");
  - con la clasificación oculta (interruptor de T3), el texto "A organización ocultou a clasificación" y "Puntos" sin cambios;
  - en "Unirme ao equipo" aparece el texto nuevo de la clasificación;
  - tras finalizar, el móvil con sesión va a "Clasificación" con "Finalizada" y la barra "Puntos · Clasificación"; la dirección de "Bloques" lleva a "Clasificación";
  - en otro navegador, con el código del equipo, solo "Xa estou no equipo" (sin plazas) y entra a "Clasificación".

  Commit: `Front: barra inferior, pestana Clasificación do participante e período de só lectura`

- [x] T5 - Front (participante): directo con `fetch`, retardo aleatorio, consulta de reserva y aviso sin conexión:
  - `DirectoParticipanteService` (nuevo, P14, 3.4) con `ALEATORIO` inyectable;
  - `AreaCompeticionComponent`: inicia o detiene el canal según el estado y la visibilidad (D38); `cierre` → relee `/yo`; `equipo` → cabecera al día (D55); EN_CURSO → FINALIZADA → "Clasificación" (RF16);
  - `BloquesComponent` (relectura con `equipo` o `sondeo` y P15), `ViasParticipanteComponent` y `PuntosComponent` (relectura con `equipo` o `sondeo`), y `ClasificacionParticipanteComponent` (relectura con cualquier tipo, salto de categoría D54, `detener()` al leer la final publicada), cada una con su línea "Sen conexión…" (D20) y `lecturaOk` / `lecturaFallida`;
  - `gl.ts` (3.6, fila T5).

  Tests (primero): `directo-participante.service` (nuevo); `area-competicion`, `bloques`, `vias-participante`, `puntos` y `clasificacion-participante` ampliados (apartado 4, filas RF11 a RF16, RF30 y RF33 del cliente).

  (RF11, RF12, RF14, RF15, RF16 y RF30 en el cliente, RF33 en el cliente; D9, D19, D20, D26, D38, D48, D50, D54, D55, D56)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, con Marta en "Clasificación" y Lucía marcando un bloque en otra ventana, los puntos y el orden cambian solos en menos de 3 s, sin perder la categoría elegida ni el desplazamiento; igual en "Puntos";
  - con un bloque enviándose (red lenta en las herramientas del navegador), no se aplica ninguna relectura hasta la respuesta;
  - el organizador cambia el nombre de Lucía y la cabecera de su móvil se actualiza sola;
  - al ocultar y mostrar desde "Resultados", el móvil cambia solo;
  - al parar el back aparece "Sen conexión…" y al arrancarlo desaparece;
  - al finalizar con la casilla marcada, el móvil pasa solo a "Clasificación" con "Finalizada" y el texto de la entrega de premios; al publicar, muestra la clasificación final sin recargar y, en Red, el canal no se vuelve a abrir;
  - la petición `directo` lleva `Authorization` y la dirección no lleva el token.

  Commit: `Front: directo do participante (SSE con fetch, atraso aleatorio e consulta periódica de reserva)`

## Comprobación final en el navegador (no es tarea de código)

Tras T5 y antes de la validación final de `reviewer`, Jorge repasa la lista del apartado 6 de `plan.md` en un móvil de 375 px y en el ordenador, comparando con `bocetos/pantallas/ClasificacionMovil.png` (salvo las diferencias que la spec dice que no valen): barra inferior, fila propia, directo con dos navegadores, ocultar, finalizar con la casilla, publicar con el móvil abierto y entrada en el periodo de solo lectura. Lo que no cuadre se anota como corrección de la tarea que corresponda.

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 010, y antes de fusionar en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria" de `spec.md`:
- 6.4: difusión a organizador y participantes (la pantalla pública, en la 011); ocultar y publicar definitivo; "Puntos" siempre visible;
- Figura 2: diferencias con el boceto;
- Figura 6: interruptor antes de finalizar, casilla y "Publicar clasificación";
- punto 5 del despliegue: consulta hasta el final del día 15 y entrada con código, nombre y PIN;
- 6.2 o 6.4: agrupación de avisos y retardo aleatorio;
- 6.8: texto informativo de la clasificación, mismo plazo que el borrado e inscripciones "Pendente" ocultas;
- 6.6: casos "Clasificación oculta", "Publicación definitiva" y "Acceso tras finalizar".

Después: `cd memoria && python merge_completa.py && python build_completa.py`.
