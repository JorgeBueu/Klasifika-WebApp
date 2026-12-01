# Tareas - 004-modalidade-e-niveis

Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código), deja en verde las suites que indica y se revisa y se commitea por separado en la rama `feature/004-modalidade-e-niveis`. El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados). Antes de T1, Jorge revisa las decisiones del apartado 0 del plan.

**Tareas de back (T1 a T3):** antes de `./mvnw test` hay que ejecutar `docker compose up -d` desde la raíz. Los tests de integración usan la base de datos `klasifika_test` de ese contenedor.
**Tareas de front (T4 a T7):** `cd front && npm test`; para el "Hecho cuando", el back en marcha y http://localhost:4200.

**Regla de ejecución de tests (back y front):** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta (p. ej. `cd back && ./mvnw test -Dtest=CategoriasObligatoriasIT,AbrirInscripcionIT` o `cd front && npx ng test --include=src/app/.../niveles.spec.ts`). La suite completa (línea "Suite:") la ejecuta el coordinador una vez al terminar la tarea, antes del commit; si algo falla ahí, vuelve a implementer con el fallo concreto.

- [x] T1 - Back: niveles de puntuación configurables:
  - migración `V5__niveles_configurables.sql` (2.1, D2);
  - `NivelPuntuacion` reescrito con los 11 niveles, `activos`, `orden`, `desde`, `existeCon`; `Puntuacion` con `orden` en el constructor y `setOrden` (2.2, D1);
  - `ConfiguracionRequest` con `numIntentos` y `numZonas`; `LectorConfiguracion`; `NUMERO_NIVELES_INVALIDO` en `CodigoError`; campos `numIntentos` y `numZonas` en `ErroresDatos` (2.3, D3);
  - `ConfiguracionService`: `validarNumeroNiveles`, `validarPuntos` nuevo, `guardarNiveles` (2.5, D3);
  - `CompeticionService.crear` con 3 + 3 niveles a 0 y su orden; `DetalleCompeticion` y `CompeticionDetalleDto` con `numIntentos` y `numZonas` (2.5, D4);
  - apoyo de test: `ClienteApi.config` con 3/3, `configNiveles`, `puntosCompletos(parcial, intentos, zonas)`, `puntosACero`, `PUNTOS_SAN_GRANITO_MAPA` con `BLOQUE_INTENTO_3` (4);
  - adaptar los tests de la tabla 4.1 (back) que tocan claves, `ConfiguracionRequest` y el "cuerpo solo con la versión".
  Tests:
  - `NivelPuntuacionTest` (reescrito, 4.1).
  - `LectorConfiguracionTest` (ampliado): `numIntentos` y `numZonas` con `"3"`, `2.5`, `true` y `null` → `null`; con `5` → 5.
  - `ErroresDatosTest` (ampliado): orden `numVias` → `numIntentos` → `numZonas` → `puntos`; NUMERO_NIVELES_INVALIDO en los dos campos sale una vez en `codigos` y dos en `campos`.
  - `MigracionNivelesIT` (4): las 7 filas antiguas (10/8/5 y 5/10/20/0) quedan como `BLOQUE_INTENTO_1/2/3` y `VIA_ZONA_1/2/3`, `VIA_SIN_ZONA` con los mismos puntos y órdenes; `ck_puntuacion_etiqueta` rechaza `BLOQUE_INTENTO_6` y `BLOQUE_INTENTO_3_O_MAS`; `ck_puntuacion_orden` rechaza 7; volver a migrar ejecuta 0.
  - `NivelesPuntuacionIT`:
    - crear → 3 niveles de bloque y 4 de vía a 0, con `numIntentos` 3 y `numZonas` 3 en el detalle;
    - con 10/8/5, subir a 5 intentos con 10/8/5/40/20 → 5 filas de bloque, `BLOQUE_INTENTO_3` es **la misma fila** (mismo id) con 5 puntos, orden 1..5;
    - bajar de 5 a 3 → desaparecen `BLOQUE_INTENTO_4` y `_5`, el 3.º conserva su id;
    - 1 intento → una sola fila `BLOQUE_INTENTO_1`;
    - zonas: con "Sen zona" = 2, subir a 5 → `VIA_SIN_ZONA` mismo id, orden 6, puntos 2; bajar a 1 → orden 2; 2 zonas → `VIA_ZONA_1`, `VIA_ZONA_2`, `VIA_SIN_ZONA`;
    - 0 bloques y 2 intentos → se guardan los 2 niveles; 0 vías y 4 zonas → 5 niveles de vía;
    - 6 intentos, 0 zonas, `numIntentos` ausente o `"3"` → NUMERO_NIVELES_INVALIDO en `campos.numIntentos` / `campos.numZonas`; los puntos de ese tipo no se comprueban (un `BLOQUE_INTENTO_9` con intentos inválidos no da NIVEL_PUNTUACION_DESCONOCIDO, pero `XYZ` sí); junto a NUMERO_PRUEBAS_EXCEDE_MAXIMO (51 vías) salen los dos y no se guarda nada;
    - 3 intentos con puntos para `BLOQUE_INTENTO_4` → NIVEL_PUNTUACION_DESCONOCIDO; 2 zonas con `VIA_ZONA_3` → NIVEL_PUNTUACION_DESCONOCIDO; `BLOQUE_INTENTO_3_O_MAS` → NIVEL_PUNTUACION_DESCONOCIDO; 3 intentos sin el 2.º → PUNTOS_INVALIDOS; un valor −1 → PUNTOS_INVALIDOS; más puntos al 4.º que al 1.º se acepta;
    - versión vieja que cambia el número de niveles → COMPETICION_MODIFICADA y no cambia nada; un guardado aceptado que solo cambia el número sube la versión 1;
    - EN_CURSO y FINALIZADA: pasar a 4 intentos → CONFIGURACION_BLOQUEADA, sin cambios;
    - "Empezar": 5 intentos con solo el 5.º > 0 → se puede; 1 intento a 0 con bloques → PUNTOS_A_CERO_BLOQUE; 1 zona con "Zona 1" y "Sen zona" a 0 y 10 vías → PUNTOS_A_CERO_VIA; 5 zonas con solo "Sen zona" > 0 → se puede.
  (RF15, RF16, RF18, RF19, RF20)
  Suite: `cd back && ./mvnw test`.
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde (incluidos los tests adaptados según 4.1) y, desde Swagger, con "Proba Bonobo" recién creada: `GET /{id}` devuelve `numIntentos` 3, `numZonas` 3 y la etiqueta `BLOQUE_INTENTO_3`; `PUT /borrador` con `numIntentos` 5 y los 5 intentos guardados devuelve 5 niveles de bloque; con `numIntentos` 6 devuelve 400 con `campos.numIntentos` = NUMERO_NIVELES_INVALIDO.
  Commit: `Back: niveis de puntuación configurables (1 a 5 intentos e 1 a 5 zonas) e migración V5`

- [x] T2 - Back: categorías obligatorias y modalidad bloqueada con inscripciones:
  - `ErroresDatos.anadirGeneral` y SIN_CATEGORIAS como conflicto; SIN_CATEGORIAS en `ConfiguracionService.validar` solo al abrir (D5);
  - ULTIMA_CATEGORIA en `CategoriaService.eliminar` (D6); ULTIMA_CATEGORIA en `CodigoError` (2.3);
  - MODALIDAD_CON_EQUIPOS con `EquipoRepository.existsByCompeticionId`; fuera `hayEquipoConVarios` (D7);
  - `hayInscripciones` en `DetalleCompeticion` y `CompeticionDetalleDto` (D4);
  - apoyo de test: `ClienteApi.abrirInscripcionCon` crea "Mixta" si no hay categorías (4);
  - adaptar los tests de la tabla 4.1 (back) de categorías y modalidad: `AbrirInscripcionIT.noExigeCategoriasNiPruebasNiPuntos`, `EstadosIT` (los tres casos de categorías), `GuardadoConcurrenciaIT` (abrir/eliminar categoría), `GuardadoConfiguracionIT` (línea 366) y `OrdenErroresConfiguracionIT` (línea 164), `EfectoInscripcionIT` (los dos casos que pasan a `ModalidadConInscripcionesIT`), `InscripcionConcurrenciaIT` (los dos casos de modalidad), `UnirseIT.trasPasarDeIndividualAParejas…` (se retira; su parte de EQUIPO_COMPLETO con 1 plaza la recoge `IndividualParticipanteIT` en T3) y la regla de la "segunda categoría"; listar en el mensaje del commit los que solo necesitaron una segunda categoría.
  Tests:
  - `ErroresDatosTest` (ampliado): SIN_CATEGORIAS va en `codigos` después de los de campo y no aparece en `campos`; solo SIN_CATEGORIAS → 409; SIN_CATEGORIAS + NUMERO_PRUEBAS_EXCEDE_MAXIMO → 400.
  - `CategoriasObligatoriasIT`: `/abrir-inscripcion` sin categorías → SIN_CATEGORIAS, nada guardado, sigue en BORRADOR y la versión no sube; sin categorías y 51 vías → los dos códigos a la vez; la misma con versión vieja → solo COMPETICION_MODIFICADA; `/borrador` y `/configuracion` sin categorías → 200 (RF2); con "Mixta" → abre; en INSCRIPCION_ABIERTA con "Mixta" y "Feminina", eliminar "Feminina" → 204 y después eliminar "Mixta" → 409 ULTIMA_CATEGORIA y sigue; "Mixta" única con un equipo → CATEGORIA_CON_EQUIPOS; en BORRADOR eliminar la única → 204; en EN_CURSO → CONFIGURACION_BLOQUEADA; otra organización → 404.
  - `GuardadoConcurrenciaIT` (casos de 4.1) y nuevo caso con `CoordinadorBloqueo`: dos eliminaciones simultáneas de las dos únicas categorías sin equipos en INSCRIPCION_ABIERTA → una 204 y la otra ULTIMA_CATEGORIA, queda una.
  - `ModalidadConInscripcionesIT`: parejas → individual con un equipo vacío → MODALIDAD_CON_EQUIPOS; individual → parejas con una inscripción → MODALIDAD_CON_EQUIPOS; junto a 51 vías → los dos códigos y no se guarda nada; misma modalidad con 30 equipos → 200; sin equipos, cambio en los dos sentidos → 200; tras eliminar el único equipo → se puede cambiar; `hayInscripciones` false/true en `GET /{id}` según haya equipos.
  - `InscripcionConcurrenciaIT` (casos de 4.1): alta primero y cambio de modalidad después → MODALIDAD_CON_EQUIPOS; cambio primero (sin equipos) y alta después → alta creada con la modalidad nueva.
  (RF1, RF2, RF4 en el servidor, RF14 en el servidor)
  Tests de la tarea: los nuevos y los adaptados de arriba (`-Dtest=ErroresDatosTest,CategoriasObligatoriasIT,ModalidadConInscripcionesIT,GuardadoConcurrenciaIT,InscripcionConcurrenciaIT,…`).
  Suite (coordinador, al terminar la tarea): `cd back && ./mvnw test`.
  Hecho cuando: tras `docker compose up -d`, la suite completa pasa en verde y, desde Swagger: `POST /abrir-inscripcion` de una competición sin categorías devuelve 409 SIN_CATEGORIAS; en INSCRIPCION_ABIERTA, `DELETE` de la única categoría devuelve 409 ULTIMA_CATEGORIA; con un equipo dado de alta, `GET /{id}` devuelve `hayInscripciones` true y `PUT /configuracion` cambiando la modalidad devuelve MODALIDAD_CON_EQUIPOS.
  Commit: `Back: categorías obrigatorias para abrir as inscricións e modalidade bloqueada con inscricións`

- [x] T3 - Back: modalidad individual:
  - `personasPorEquipo` en `CompeticionResumenDto`, `EquipoPublicoDto` y `BienvenidaDto` (D9);
  - `EquipoRequest.tallaCamiseta`; `InscripcionService.editarEquipo` en individual; ACCION_NO_PERMITIDA_INDIVIDUAL en `editarParticipante` y `eliminarParticipante`; `EntradaService.unirse` y `ParticipanteService.corregirDatos` ignoran el nombre en individual; ACCION_NO_PERMITIDA_INDIVIDUAL y PARTICIPANTE_PENDIENTE en `CodigoError` (2.3, 2.5, D9);
  - apoyo de test: `ClienteApi.editarEquipo` con talla, `DatosPrueba.ponerModalidad` (4);
  - adaptar los tests que construyen `EquipoRequest` a mano o llaman a `editarEquipo` (talla `null`; en parejas se ignora); ningún otro caso de la tabla 4.1 depende de esta tarea.
  Tests:
  - `IndividualOrganizadorIT` (competición individual "Bloque de iniciación" con "Feminina" y "Masculina"):
    - alta de "Lucía" en INSCRIPCION_ABIERTA y de "Antón" en EN_CURSO → 201 con código; "lucía " → EQUIPO_DUPLICADO;
    - "Editar" de Lucía (ya entró, talla M) con "Lucía R.", "Masculina" y S → equipo y participante con "Lucía R.", categoría y talla S; su sesión sigue valiendo (`GET /api/participante/yo` 200) y su PIN no cambia;
    - el mismo con el nombre de otra persona inscrita y talla S → EQUIPO_DUPLICADO y nada cambia (tampoco la talla); con talla "m" → TALLA_INVALIDA y nada cambia; con talla vacía → queda sin talla;
    - "Editar" de Antón (pendiente) con "Antón P." y talla L → PARTICIPANTE_PENDIENTE y no cambia el nombre; sin talla → 200;
    - `PUT .../participantes/{id}` de Lucía (con nombre "Pepe", con solo talla L) y `DELETE .../participantes/{id}` → 409 ACCION_NO_PERMITIDA_INDIVIDUAL y nada cambia; con participante inexistente → PARTICIPANTE_NO_ENCONTRADO (va antes); en FINALIZADA → INSCRIPCION_CERRADA (va antes);
    - "Restablecer PIN" de Lucía → 200 con PIN temporal;
    - `DELETE` del equipo de Lucía → 204, su código da CODIGO_NO_VALIDO y su sesión SESION_NO_VALIDA;
    - en parejas, `PUT .../participantes/{id}` y su `DELETE` siguen funcionando y `tallaCamiseta` en "Editar" del equipo se ignora;
    - `GET /api/competiciones` devuelve `personasPorEquipo` 1.
  - `IndividualParticipanteIT`: consulta con el código de Lucía → `personasPorEquipo` 1, `plazasLibres` 1; `unirse` con nombre "Pepe" (y con nombre ausente o vacío) → participante "Lucía", talla M; segundo `unirse` con su código → EQUIPO_COMPLETO; `xa-estou` con su id y PIN → sesión; `PUT /api/participante/yo` con nombre "Pepe" y talla S → solo cambia la talla; con nombre vacío y talla vacía → 200, sin talla; la bienvenida trae `personasPorEquipo` 1.
  - `ListadoCompeticionesIT` (ampliado): `personasPorEquipo` en cada fila.
  (RF5 y RF6 en el servidor, RF8 en el servidor, RF10 y RF12 en el servidor, RF13)
  Tests de la tarea: `-Dtest=IndividualOrganizadorIT,IndividualParticipanteIT,ListadoCompeticionesIT` y los adaptados.
  Suite (coordinador, al terminar la tarea): `cd back && ./mvnw test`.
  Hecho cuando: tras `docker compose up -d`, la suite completa pasa en verde y, desde Swagger, en una competición individual "Bloque de iniciación" con "Lucía" dada de alta y sin entrar: `PUT .../equipos/{id}` con talla devuelve 409 PARTICIPANTE_PENDIENTE; `PUT .../participantes/{id}` devuelve 409 ACCION_NO_PERMITIDA_INDIVIDUAL; `GET /api/competiciones` devuelve `personasPorEquipo` 1.
  Commit: `Back: modalidade individual (edición da inscrición con talla e nome só desde a organización)`

- [x] T4 - Front: niveles configurables, categorías dentro del formulario y selector de modalidad:
  - `modelos.ts` (campos de detalle y configuración), `niveles.ts`, `competicion.util.ts` (3.1, 3.2, D12);
  - `FormularioConfiguracionComponent`: `<section [formGroup]>`, selectores de intentos y zonas, 11 controles de puntos, `valores()` solo con los visibles, hueco `[categorias]`, aviso y botón "Abrir inscricións" desactivado sin categorías, selector de modalidad bloqueado (3.3, D10, D11);
  - `ResumenConfiguracionComponent` con nombres generados (RF21);
  - `CompeticionComponent`: categorías dentro del formulario en BORRADOR y edición, `editar()` con `GET`, título "Participantes"/"Parellas" (3.4, D8);
  - `TraduccionService.traducirError(…, individual)`, `MensajesErrorComponent.individual`, `CategoriasComponent.individual` (D13);
  - `datos-prueba.ts` (4.1, front); textos de 3.7: niveles, configuración, errores nuevos, `MODALIDAD_CON_EQUIPOS` y `erro.individual.CATEGORIA_CON_EQUIPOS`; se retiran las 7 claves `nivel.<ETIQUETA>`.
  Tests:
  - `niveles.spec`: `nombreNivel` para 1 a 5 intentos (con 1, "1.º intento ou máis"; con 3, el 3.º "ou máis"; con 5, el 3.º sin "ou máis"), zonas 1 a 5 y "Sen zona"; `etiquetasVia(1)` = `VIA_ZONA_1`, `VIA_SIN_ZONA`.
  - `competicion.util.spec` (adaptado, 4.1): `valoresGardados` pone 0 en los 8 niveles que no existen; `haiCambios` es true al cambiar `numIntentos` y false si se sube y se vuelve a bajar sin tocar los visibles.
  - `formulario-configuracion.component.spec`:
    - con 10/8/5, subir a 5 intentos muestra al momento "1.º intento: 10", "2.º intento: 8", "3.º intento: 5", "4.º intento: 0", "5.º intento ou máis: 0" sin ninguna petición;
    - 4.º = 40 y 5.º = 20, bajar a 3 y subir a 5 → recuperan 40 y 20; el 3.º se llama "3.º intento ou máis" mientras hay 3;
    - zonas: "Sen zona" = 2 se conserva al subir a 5 y al bajar a 1, siempre al final;
    - `abrirInscricions` emite `numIntentos`, `numZonas` y en `puntos` solo las claves visibles (no las ocultas con 40 y 20);
    - con `errores` (NUMERO_PRUEBAS_EXCEDE_MAXIMO) se conservan los puntos recordados; tras un `detalle` con versión nueva (guardado aceptado) o subir `reinicio` (Cancelar), al subir a 5 el 4.º y el 5.º aparecen con 0;
    - errores `campos.numIntentos` / `campos.numZonas` junto a su selector;
    - en BORRADOR sin categorías: aviso visible y "Abrir inscricións" desactivado, "Gardar borrador" activo; con un `detalle` con una categoría y la misma versión: aviso oculto, botón activo y lo escrito se conserva; el contenido proyectado `[categorias]` aparece antes de los botones;
    - en `edicion` con `hayInscripciones` true: selector de modalidad desactivado con su valor y el aviso, y `gardar` emite la modalidad actual; con false, activo; en `borrador`, siempre activo.
  - `resumen-configuracion.component.spec` (adaptado): con 5 intentos, "1.º intento: 10 · … · 5.º intento ou máis: 2"; "Sen zona"; con 0 bloques no hay línea de bloques.
  - `competicion.component.spec` (adaptado y ampliado): en BORRADOR y en "Editar competición" las categorías están dentro del formulario, antes de los botones; "Editar competición" hace `GET /api/competiciones/1` y con `hayInscripciones: false` el selector está activo aunque al cargar fuera true; "Cancelar" no deshace una categoría añadida; envío de `numIntentos` y `numZonas` en `PUT /borrador`; título "Participantes" con `personasPorEquipo` 1 y "Parellas" con 2.
  - `categorias.component.spec` (ampliado): el botón eliminar de la única categoría está activo; un 409 ULTIMA_CATEGORIA muestra su texto y la categoría sigue; con `individual` true, CATEGORIA_CON_EQUIPOS muestra "…que ten participantes".
  - `traduccion.service.spec` (ampliado): con `individual` usa `erro.individual.X` si existe y si no `erro.X`; sin `individual`, siempre `erro.X`.
  (RF2 y RF3 en el cliente, RF4 en el cliente, RF14 en el cliente, RF15 en el cliente, RF17, RF21, RF22 para estos textos)
  Tests de la tarea: los `.spec` de arriba con `npx ng test --include=...`.
  Suite (coordinador, al terminar la tarea): `cd front && npm test`.
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200:
  - en "Proba Bonobo" (BORRADOR, sin categorías) las categorías salen dentro del formulario antes de los botones, con el aviso y "Abrir inscricións" desactivado; al añadir "Mixta" el botón se activa sin perder lo escrito;
  - subir "Intentos que puntúan" a 5 muestra al momento los 5 niveles con sus nombres; bajar a 3, volver a 5 recupera los puntos; "Gardar borrador" y volver a entrar muestra 5 niveles; el resumen tras abrir muestra "5.º intento ou máis";
  - en INSCRIPCION_ABIERTA con una pareja dada de alta, "Editar competición" muestra el selector de modalidad desactivado con el aviso; eliminando la pareja y volviendo a "Editar competición", activo;
  - eliminar la única categoría en "Editar competición" muestra el error de ULTIMA_CATEGORIA y la categoría sigue;
  - ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: niveis configurables, categorías dentro do formulario e selector de modalidade`

- [x] T5 - Front: lista de participantes en individual y diálogo de eliminar:
  - `modelos.ts` (`personasPorEquipo` en `CompeticionResumen`; `EquipoRequest.tallaCamiseta`);
  - `parejas.util.ts`: `totalIndividual`, `entrou`, `tallaIndividual`, `textoCompartir` con clave (3.5);
  - `ParejasComponent` con `individual`, `clave()`, tabla individual, edición con talla, confirmaciones y errores individuales; `AltaEquipoComponent.individual` (3.5, D13);
  - `DialogoEliminarCompeticionComponent` con cifras individuales (3.5);
  - `datos-prueba.ts`: `listaIndividualPrueba()` (Lucía entrou con M, Antón pendente) y `resumenPrueba` con `personasPorEquipo`;
  - textos de 3.7: organizador individual y `erro.individual.*` del organizador.
  Tests:
  - `parejas.util.spec` (ampliado): `totalIndividual` con 12/9 → "12 participantes · 9 entraron", 1/0 → "1 participante · 0 entraron", 1/1 → "1 participante · 1 entrou"; `textoCompartir` individual se dirige a la persona, lleva código, enlace y «Entrar».
  - `parejas.component.spec` (ampliado):
    - individual: cabecera "2 participantes · 1 entrou"; columnas Nome · Categoría · Código · Talla camiseta · Estado · Accións; filas "Lucía · … · M · Entrou" y "Antón · … · — · Pendente"; sin "Integrantes", plazas libres ni desplegable de personas; ningún texto de la pantalla contiene "equipo", "parella", "integrantes" ni "praza";
    - "Restablecer PIN" solo en la fila de Lucía y llama a `.../participantes/1000/restablecer-pin`;
    - "Editar" de Lucía muestra nombre, categoría y talla y envía `PUT .../equipos/{id}` con `tallaCamiseta`; el de Antón no muestra la talla y no envía `tallaCamiseta`; 409 PARTICIPANTE_PENDIENTE y EQUIPO_DUPLICADO muestran los textos individuales;
    - "Eliminar" de Lucía pide la confirmación individual con su nombre y envía `DELETE .../equipos/{id}`;
    - alta: título "Nova persoa", campo "Nome", botón "Engadir"; mensaje de creada con el código;
    - FINALIZADA: mismas columnas con Estado, sin alta ni acciones;
    - parejas: todo como en la 003 (los casos existentes siguen en verde).
  - `dialogo-eliminar-competicion.component.spec` (ampliado): competición individual con 12/9 → "12 participantes · 9 entraron" sin "equipo"; sin inscripciones, sin cifras; parejas como en la 003.
  (RF5 a RF9 en el cliente del organizador, RF22 para estos textos)
  Tests de la tarea: los `.spec` de arriba con `npx ng test --include=...`.
  Suite (coordinador, al terminar la tarea): `cd front && npm test`.
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con una competición individual "Bloque de iniciación" en INSCRIPCION_ABIERTA:
  - la pantalla muestra "Participantes", "0 participantes · 0 entraron" y el alta "Nova persoa"; dar de alta a "Lucía" la muestra "Pendente" con "—" en talla y sin "Restablecer PIN";
  - "Enviar por WhatsApp" abre un mensaje dirigido a Lucía con su código y el enlace;
  - "Editar" de una persona pendiente no muestra la talla;
  - en la lista de competiciones, el diálogo de eliminar "Bloque de iniciación" muestra "1 participante · 0 entraron";
  - en una competición por parejas, todo sigue como antes;
  - ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: lista de participantes na modalidade individual e diálogo de eliminar sen equipos`

- [x] T6 - Front: entrada, bienvenida y cabecera del participante en individual y textos neutros:
  - `modelos.ts` (`personasPorEquipo` en `EquipoPublicoDto` y `BienvenidaDto`; `UnirseRequest.nombre: string | null`);
  - `EntradaComponent`, `UnirseComponent`, `XaEstouComponent`, `BienvenidaComponent`, `SesionParticipanteService`, `CabeceraParticipanteComponent` (3.6, D14);
  - `datos-prueba.ts`: `equipoPublicoPrueba` y `bienvenidaPrueba` con `personasPorEquipo`, y variantes individuales;
  - textos de 3.7: participante individual, neutros de RF23 y `erro.individual.*` del participante (EQUIPO_COMPLETO, PARTICIPANTE_NO_ENCONTRADO, NOMBRE_PARTICIPANTE_DUPLICADO).
  Tests:
  - `entrada.component.spec` (ampliado): la pantalla del código muestra "Entra na competición", "Código de inscrición" y "Buscar"; CODIGO_NO_VALIDO sin "equipo"; individual sin sesión y sin nadie dentro: nombre de la persona, categoría, sin integrantes ni plazas y solo "Entrar"; ya entrou: solo "Xa entrei antes"; con su propia sesión: solo "Continuar como Lucía"; con la sesión de otra persona: "Neste móbil estás como Pepe" sin paréntesis, "Continuar como Pepe" y la opción que corresponda, con confirmación; "Entrar" envía `POST /api/entrada/unirse` con `nombre: null`, talla y PIN; EQUIPO_COMPLETO muestra "Esta inscrición xa está en uso. Se é túa, usa «Xa entrei antes»."; en parejas, todo como en la 002.
  - `unirse.component.spec` (nuevo): con `individual` no hay campo de nombre y la privacidad habla de "os teus resultados"; sin `individual`, como hoy.
  - `xa-estou.component.spec` (nuevo): con `individual` no hay lista de nombres y emite el id de la única persona con el PIN.
  - `bienvenida.component.spec` (ampliado): individual sin "Equipo" ni "Integrantes", nombre en solo lectura con el aviso de la organización, "Gardar" envía la talla nueva; parejas como en la 002.
  - `cabecera-participante.component.spec` (ampliado): individual "Lucía · Bloque de iniciación"; parejas "Lucía · Rocainómanas"; una sesión antigua sin `individual` muestra el equipo.
  - `sesion-participante.service.spec` (ampliado): `guardar` y `actualizarDatos` guardan `competicionNombre` e `individual`.
  - `sesion-non-valida.component.spec` (adaptado, 4.1): texto neutro sin "equipo" y botón "Escribir o código de inscrición".
  (RF9 en el cliente del participante, RF10 a RF12 en el cliente, RF22 para estos textos, RF23)
  Tests de la tarea: los `.spec` de arriba con `npx ng test --include=...`.
  Suite (coordinador, al terminar la tarea): `cd front && npm test`.
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200 (Jorge con la sesión de organizador ya iniciada y otro navegador para el participante):
  - `/entrar` muestra "Entra na competición", "Código de inscrición" y "Buscar";
  - con el código de Lucía ("Bloque de iniciación"): su nombre, la categoría y "Entrar"; entrar pide solo talla y PIN; la cabecera dice "Lucía · Bloque de iniciación"; la bienvenida no habla de equipo y el nombre no se puede cambiar; cambiar la talla se guarda;
  - en la lista del organizador, al recargar, Lucía aparece "Entrou" con su talla;
  - en otro navegador, el código de Lucía ofrece "Xa entrei antes" y entra solo con el PIN;
  - con un código de una competición por parejas, todo sigue como en la 002;
  - ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: entrada e benvida individuais e textos neutros antes de coñecer a modalidade`

- [x] T7 - Front: nombre del nivel con 1 intento y ayuda del selector "Intentos que puntúan" (cambio del 13/11/2026; plan D15 y 4.2):
  - `niveles.ts`: `nombreNivel` devuelve `nivel.bloque.unico` cuando `numIntentos === 1` (antes de la regla del último intento); comentario actualizado;
  - `gl.ts`: `nivel.bloque.unico` ("Top (calquera intento)") y `config.niveis.intentos.axuda` ("Para que só puntúe o top ao primeiro intento, elixe 2 e pon 0 puntos ao segundo.");
  - `formulario-configuracion.component.{ts,css}`: ayuda fija bajo el `<select id="f-intentos">` (`p.axuda#axuda-intentos[data-axuda="intentos"]`, `aria-describedby` en el `<select>`) y estilo `.axuda`;
  - sin cambios en el back, en `competicion.util.ts` ni en `resumen-configuracion.component.ts` (ya usan `nombreNivel`).
  Tests:
  - `niveles.spec` (adaptado, 4.1): con 1 intento, "Top (calquera intento)"; con 2, "1.º intento" y "2.º intento ou máis"; el resto sigue.
  - `formulario-configuracion.component.spec` (adaptado y ampliado): con 1 intento la etiqueta es "Top (calquera intento)"; al pasar de 1 a 2, "1.º intento" con su valor y "2.º intento ou máis" con 0; la ayuda se ve con 1, 3 y 5 intentos y en `edicion` con inscripciones; `aria-describedby="axuda-intentos"`.
  - `resumen-configuracion.component.spec` (ampliado): con 1 intento a 10, "Top (calquera intento): 10".
  (RF15, RF17, RF21, RF22)
  Tests de la tarea: `cd front && npx ng test --include=src/app/features/competiciones/competicion/niveles.spec.ts --include=src/app/features/competiciones/competicion/formulario-configuracion.component.spec.ts --include=src/app/features/competiciones/competicion/resumen-configuracion.component.spec.ts`.
  Suite (coordinador, al terminar la tarea): `cd front && npm test`.
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200 (Jorge con la sesión de organizador ya iniciada), en una competición de prueba en BORRADOR:
  - bajo "Intentos que puntúan" se ve la ayuda "Para que só puntúe o top ao primeiro intento, elixe 2 e pon 0 puntos ao segundo." con cualquier número de intentos;
  - con 1 intento, el único nivel se llama "Top (calquera intento)"; con 2, "1.º intento" y "2.º intento ou máis"; con 3 a 5, como antes;
  - tras guardar con 1 intento y abrir las inscripciones, el resumen muestra "Top (calquera intento): <puntos>";
  - en "Editar competición" (INSCRIPCION_ABIERTA) la ayuda también se ve;
  - ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: nivel «Top (calquera intento)» cun só intento e axuda para puntuar só o top ao primeiro intento`

## Nota final: memoria y modelo (no es tarea del implementer)

Al cerrar la 004, y antes de fusionar `feature/004-modalidade-e-niveis` en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria y en el modelo" de `spec.md`. Resumen:
- **Modelo y anexo I**: ninguna tabla ni columna nueva. Anotar en PUNTUACION las comprobaciones de V5: `ck_puntuacion_etiqueta` (solo las 11 claves: `BLOQUE_INTENTO_1..5`, `VIA_ZONA_1..5`, `VIA_SIN_ZONA`) y `ck_puntuacion_orden` (1 a 6), y que `etiqueta` identifica o nivel pola súa posición (o último intento xa non leva "ou máis" na clave).
- **6.4, puntos 1 e 2, e 3.4**: intentos (1 a 5) e zonas (1 a 5) con nomes xerados; sen categorías non se abren as inscricións; modalidade individual ("Participantes", quen entrou, o nome só o cambia a organización); a modalidade non se cambia con inscricións; coa inscrición aberta sempre queda unha categoría.
- **6.5 (Figuras 4 e 5)**, **6.6 (casos de proba)** e **anexo de códigos de erro** (NUMERO_NIVELES_INVALIDO, ULTIMA_CATEGORIA, ACCION_NO_PERMITIDA_INDIVIDUAL, PARTICIPANTE_PENDIENTE e o novo significado de MODALIDAD_CON_EQUIPOS).
- Después: `cd memoria && python merge_completa.py && python build_completa.py`.
