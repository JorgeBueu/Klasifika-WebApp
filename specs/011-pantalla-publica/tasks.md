# Tareas - 011-pantalla-publica

Tareas de la spec aprobada el 23/11/2026 (v4). T1 a T5 están hechas. **T6 a T10** son los cambios de la v7 (aprobada el 24/11/2026, D71 a D78): solo de front, pequeñas y detalladas en `plan.md`, apartado 7. **Orden obligatorio.** Cada tarea:
- incluye sus tests (TDD: primero el test, después el código);
- deja la aplicación funcionando y la suite afectada en verde;
- se revisa y se commitea por separado en la rama `feature/011-pantalla-publica` (desde `develop`).

El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados y decisiones). **Decisiones de Jorge (23/11/2026):** PA1 a PA4 (`plan.md`, apartado 0), aplicadas en T3 (PA1, PA2), T4 (PA4) y T5 (PA3). No quedan preguntas abiertas.

**Back y front.** T1 y T2 son de back; T3 a T5, de front. Para el "Hecho cuando":
- base de datos de Docker en marcha (`docker compose up -d`), el back como siempre y http://localhost:4200;
- Jorge inicia sesión él mismo y usa competiciones de prueba:
  - una por parejas con tres categorías (una sin equipos) que pueda pasar por INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, con dos participantes que hayan entrado con su código y su PIN (otro navegador o una ventana privada);
  - otra individual con alguien "Pendente";
- en T1 y T2 la comprobación se hace con `curl` o con el navegador (las rutas públicas no necesitan token), porque el front todavía no usa lo nuevo.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta:
- back: `cd back && ./mvnw test -Dtest=...`;
- front: `cd front && npx ng test --include=...`.

Al final de la tarea, ejecuta una vez la suite completa de su lado, en primer plano: `cd back && ./mvnw test` (T1, T2) o `cd front && npm test` (T3 a T5). El coordinador no la repite.

- [x] T1 - Back: código público, migración V7, lectura pública sin credencial y datos de la ligazón para el organizador:
  - `CodigoPublico` (nuevo, P1) y `codigoPublico` en `Competicion`, asignado en el constructor y sin setter;
  - `db/migration/V7__codigo_publico.java` (nueva, P2): columna, relleno de las existentes con `CodigoPublico.nuevo()`, NOT NULL, `uk_competicion_codigo_publico` y `ck_competicion_codigo_publico`;
  - `CompeticionRepository.findByCodigoPublico` (con la organización) y `findParaModificarPorCodigoPublico` (FOR UPDATE; la usa T2);
  - `CodigoError`: CLASIFICACION_PUBLICA_NO_ENCONTRADA, CLASIFICACION_PUBLICA_CADUCADA y DIRECTO_COMPLETO (este último lo usa T2);
  - `ClasificacionPublicaDto` y `ClasificacionPublicaService.leer` (P3, P4, 2.2) con `calcularParaParticipante`;
  - `ClasificacionPublicaController` con `GET /api/publica/{codigo}/clasificacion`;
  - `SecurityConfig`: `permitAll` de `GET /api/publica/**` y el resolutor que ignora la cabecera en `/api/publica/` (P5, 2.3);
  - `FiltroNoIndexar` con `X-Robots-Tag: noindex` en `/api/publica/*` (P6);
  - `LigazonPublicaDto` y `ligazonPublica` al final de `CompeticionDetalleDto`; `DetalleCompeticion` con `Clock` (P10).

  Tests (primero):
  - `CodigoPublicoTest`, `MigracionCodigoPublicoIT` y `ClasificacionPublicaIT` (nuevos, 2.5);
  - `ClientePublico` (atajos: `clasificacion(codigo)` con y sin cabecera);
  - `MigracionInscripcionIT`, `MigracionVersionIT` y `MigracionesIT` con `codigo_publico` en el `INSERT` (2.6).

  (RF1, RF2, RF3, RF4, RF5, RF8, RF32 sin el canal; D15, D35, D36, D39, D44, D45, D47, D57, D59 en el servidor, D61, D65)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - al arrancar el back sobre la base de desarrollo, Flyway aplica V7 y `SELECT id, codigo_publico FROM competicion` muestra un código de 12 caracteres distinto en cada competición que ya existía;
  - en Swagger, con el token de Jorge, `GET /api/competiciones/{id}` trae `ligazonPublica.codigo`;
  - `curl -i http://localhost:8080/api/publica/<codigo>/clasificacion`, sin cabecera:
    - INSCRIPCION_ABIERTA → 200 con `categorias: []` y `X-Robots-Tag: noindex`;
    - EN_CURSO → las categorías con posición, nombre y puntos, sin ningún nombre de integrante;
    - con la clasificación oculta → sin categorías;
  - la misma petición con `-H "Authorization: Bearer basura"` responde igual;
  - con un código inventado, 404 CLASIFICACION_PUBLICA_NO_ENCONTRADA (también con `X-Robots-Tag`).

  Commit: `Back: código público da competición (V7), clasificación pública sen credencial e ligazón para o organizador`

- [x] T2 - Back: canal público (SSE) con agrupación, máximo de 500 y cierre al eliminar la competición:
  - `CambioCompeticion` con `Tipo.ELIMINADA` y `eliminada(Long)`; `CompeticionService.eliminar` lo publica (P8);
  - `CanalPublico` (nuevo, P7, 2.4): tipos `clasificacion` y `visibilidad`, agrupación de 1 s, latido de 25 s, `estado` y cierre al finalizar, aviso y cierre al publicar, cierre sin aviso al eliminar, cierre programado en `fin` y máximo por competición con DIRECTO_COMPLETO (503);
  - `ClasificacionPublicaService.abrirDirecto` con el bloqueo de la fila (P9) y `GET /api/publica/{codigo}/directo` con `Cache-Control: no-cache, no-transform` y `X-Accel-Buffering: no`, sin `produces`.

  Tests (primero):
  - `CanalPublicoTest` y `DirectoPublicoIT` (nuevos, 2.5);
  - `CanalDirectoTest` y `CanalParticipanteTest`: ELIMINADA no hace nada;
  - `ClientePublico` con el atajo del canal.

  (RF6, RF7, RF31, RF32 del canal; D16, D18, D46, D50 en el servidor, D54, D55, D60, D67 en el servidor)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - con la competición EN_CURSO, `curl -N http://localhost:8080/api/publica/<codigo>/directo` (sin cabecera) muestra `event:listo`;
  - al marcar un bloque con la sesión de un participante llega `event:cambio` con `"clasificacion"` en menos de un segundo, y dos seguidos dan como mucho un aviso por segundo;
  - al ocultar desde "Resultados" llega `"visibilidad"`, y con la clasificación oculta un bloque nuevo no envía nada;
  - pasados unos 30 s se ve el latido (`:`);
  - al finalizar con la casilla marcada llegan `event:estado` y el cierre; al volver a abrir, `listo`; al publicar, `cambio` con `"visibilidad"` y el cierre; abrir otra vez da 409 RESULTADOS_CERRADOS;
  - con la competición en INSCRIPCION_ABIERTA, 409.

  Commit: `Back: canle en directo pública (SSE) con agrupación, máximo de 500 e peche ao eliminar a competición`

- [x] T3 - Front (organizador e inscripción): tarjeta "Clasificación pública" y textos de privacidad:
  - `modelos.ts`: `LigazonPublica` y `ligazonPublica` en `CompeticionDetalle`; fixtures de los specs al día (riesgo 1 de `plan.md`);
  - `core/publica/enlace-publico.ts` (nuevo, P11);
  - `LigazonPublicaComponent` (nuevo, 3.2): dirección, "Copiar ligazón" con "Ligazón copiada" o selección del texto si no se puede copiar, "Abrir" en pestaña nueva, y caducada con fecha (D59) o sin ella (PA1);
  - `CompeticionComponent`: tarjeta debajo de la del interruptor en "Datos básicos" (INSCRIPCION_ABIERTA), fuera del formulario; no en BORRADOR (PA2);
  - `ResultadosComponent`: input `ligazonPublica` y tarjeta en el nivel de la clasificación en EN_CURSO y FINALIZADA (PA2);
  - `gl.ts`: filas T3 de 3.6, incluidos los dos textos de privacidad que cambian.

  Tests (primero):
  - `ligazon-publica.spec` y `enlace-publico.spec` (nuevos);
  - `competicion.component.spec`, `resultados.component.spec` y `unirse.spec` ampliados o adaptados (apartado 4, filas RF26 y RF28).

  (RF26, RF28, RF30 de esta parte; D2, D33, D38, D40, D42, D59; PA1, PA2)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, en una competición en INSCRIPCION_ABIERTA, "Datos básicos" muestra debajo del interruptor la tarjeta "Clasificación pública" con la dirección `…/p/<código>`; tocarla no hace saltar la pregunta de cambios sin guardar;
  - "Copiar ligazón" la copia (se ve "Ligazón copiada") y "Abrir" la abre en otra pestaña (de momento, la página pública aún no existe: lleva al inicio);
  - en BORRADOR no hay tarjeta; en EN_CURSO y FINALIZADA está en "Resultados", encima de la tabla;
  - en "Unirme ao equipo" se ve el texto nuevo que menciona al público.

  Commit: `Front: tarxeta «Clasificación pública» do organizador e textos de privacidade que mencionan ao público`

- [x] T4 - Front (público, móvil): página pública con directo sin token, consulta según el estado, hora y punto:
  - `authInterceptor` excluye `/api/publica/` (P12); `PublicaService` (nuevo) y `ClasificacionPublica` en `modelos.ts`;
  - `horaEnMadrid` en `fecha-madrid.ts` (P24);
  - rutas `p/:codigo` y `p/:codigo/pantalla` (P11; la segunda con un componente vacío que completa T5);
  - `DirectoPublicoService` (nuevo, P14): sin `Authorization`, retardo aleatorio, relectura con `listo`, vigilante de 60 s, DIRECTO_COMPLETO con consulta de 10 s y reintento de 60 s, RESULTADOS_CERRADOS con una relectura, 404/410 con `cierre`;
  - `SeguimientoPublicoService` (nuevo, P13, 3.3): qué hacer en cada estado, `caducaEn`, relectura cada 10 min en FINALIZADA publicada, `hora`, `conPunto` y `sinConexion`;
  - `SelectorCategoriasComponent` y `ListaClasificacionMovilComponent` en `shared/clasificacion/` (P15), y `ClasificacionParticipanteComponent` pasa a usarlos sin cambios visibles;
  - `ClasificacionPublicaComponent` (nuevo, 3.4): cabecera con "Modo pantalla", textos por estado con la prioridad de D47, primera categoría con equipos por defecto (D63), lista sin "Vós" ni animación, textos de D31 y `meta robots` (P23);
  - `gl.ts`: filas T4 de 3.6.

  Tests (primero):
  - `directo-publico.service`, `seguimiento-publico.service`, `publica.service`, `clasificacion-publica`, `selector-categorias` y `lista-clasificacion-movil` (nuevos);
  - `auth.interceptor` y `fecha-madrid` ampliados;
  - `clasificacion-participante` sigue en verde (apartado 4, filas RF9 a RF16, RF27 y RF32 del cliente).

  (RF9, RF10, RF11, RF12, RF13, RF14, RF15, RF16, RF27, RF30 de esta parte; D3, D7, D8, D17, D18, D34, D41, D43, D45, D46, D47, D50, D51, D54, D63, D67; PA4)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en una ventana privada, a 375 px, `http://localhost:4200/p/<código>` muestra la competición y "A competición aínda non empezou" en INSCRIPCION_ABIERTA (también con la clasificación oculta);
  - al pulsar "Empezar competición" en otra ventana, en 10 s como mucho aparece la lista con la primera categoría con equipos, sin "Vós", y "● Clasificación en directo · HH:MM" con la hora avanzando;
  - un bloque registrado como participante cambia la lista en menos de 3 s, sin perder la categoría elegida;
  - al ocultar, el texto de la 010 sin punto ni hora; al finalizar con la casilla marcada, "A clasificación final publicarase…"; al publicar, "Clasificación final";
  - con la pestaña sin red (herramientas del navegador), el punto pasa a gris y la hora se para, y al volver se recupera;
  - un código inventado muestra "Non atopamos esta clasificación. Revisa a ligazón.";
  - en Red, ni la lectura ni el canal llevan `Authorization` aunque Jorge tenga la sesión abierta, y su sesión no se cierra.

  Commit: `Front: clasificación pública no móbil, con directo sen token, consulta segundo o estado e hora en directo`

- [x] T5 - Front (público, televisor): modo pantalla con carrusel, cortinilla, animaciones, QR y controles:
  - `qrcode-generator` en `package.json` y `QrComponent` (nuevo, P20, SVG en línea);
  - `publica.tokens.ts` (nuevo): `MENOS_MOVIMIENTO`, `OBSERVAR_TAMANO` y `BLOQUEO_PANTALLA` (P17, P18, P21);
  - `carrusel.util.ts` y `animaciones.util.ts` (nuevos, P16, P18);
  - `PantallaPublicaComponent` (3.5), con:
    - cabecera con la zona del QR;
    - textos en grande por estado, "Aínda non hai ninguén inscrito" y los de D31 (sin QR, D62);
    - carrusel con cortinilla al arrancar y entre categorías;
    - páginas medidas, con repaginación al cambiar el tamaño o la pantalla completa;
    - animaciones de deslizamiento, cuenta y destello según D53, y ninguna con reducir movimiento;
    - naranja en el 1.º con más de 0;
    - controles que se ocultan, "Pantalla completa", pantalla encendida y `meta robots`;
    - medidas y colores de P19 (filas uniformes, PA3);
  - `gl.ts`: filas T5 de 3.6.

  Tests (primero): `carrusel.util`, `animaciones.util`, `qr.component` y `pantalla-publica` (nuevos; apartado 4, filas RF17 a RF25).

  (RF17, RF18, RF19, RF20, RF21, RF22, RF23, RF24, RF25, RF29, RF30 de esta parte; D4, D9 a D12, D20 a D29, D37, D48, D49, D52, D53, D62, D64, D68; PA3)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200/p/<código>/pantalla, con la ventana a 1920 × 1080 (herramientas del navegador, escalado al 100 %):
    - cortinilla de unos 2 s con la primera categoría con equipos y luego entre 10 y 14 filas por página, cada página 10 s;
    - la categoría vacía no aparece; el QR se escanea con el móvil y abre la página pública;
    - los controles se ocultan con el cursor a los 3 s y vuelven al mover el ratón;
    - "Pantalla completa" vuelve a la página 1 de la categoría;
  - a 1280 × 720, entre 6 y 9 filas con la misma letra;
  - al registrar un bloque, la fila sube deslizándose, cuenta los puntos y destella, y las que adelanta solo se deslizan;
  - con "reducir movimiento" activado (Windows: Configuración → Accesibilidad → Efectos visuales → Efectos de animación desactivados), cortes y cortinilla fija;
  - al ocultar: texto en grande sin carrusel ni punto; al volver a mostrar: cortinilla;
  - con todas las categorías vacías, "Aínda non hai ninguén inscrito";
  - "Saír do modo pantalla" vuelve a la lista.

  Commit: `Front: modo pantalla con carrusel por categorías, cortina, animacións, QR e controis`

## Cambios de la v7 (T6 a T10, solo front)

Las cinco tareas se prueban con `cd front && npx ng test --include=...` durante la tarea y, al final, con `cd front && npm test` una vez. Para el "Hecho cuando", las mismas competiciones de prueba de arriba, más una en BORRADOR.

- [x] T6 - Front (organizador): pestaña "Público" con el interruptor, la publicación y la tarjeta, y aviso sin botón en "Resultados":
  - `apartados.ts`: `'publico'` la última en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, no en BORRADOR (P25);
  - `NavegacionCompeticionComponent`: nombre `apartado.publico`;
  - `CompeticionComponent`: `vista()` con `'publico'`; fuera la tarjeta del interruptor del paso 1 (sin sustituto, D76) y la del interruptor y `<app-ligazon-publica>` de "Datos básicos"; nuevo `@case ('publico')` (P27);
  - `PublicoComponent` (nuevo, P26): interruptor (INSCRIPCION_ABIERTA, EN_CURSO) o publicación (FINALIZADA), y debajo la tarjeta;
  - `ResultadosComponent`: fuera el interruptor, la publicación, la tarjeta, el input `ligazonPublica` y los outputs de visibilidad; aviso fijo sin botón con "Ir a «Público»" en FINALIZADA oculta, en la clasificación y en la ficha (P28);
  - `gl.ts`: `apartado.publico` y `publicacion.ir_publico`.

  Tests (primero):
  - `publico.component.spec` (nuevo);
  - `apartados.spec`, `navegacion-competicion.spec`, `competicion.component.spec` y `resultados.component.spec` adaptados (plan 7.3, filas RF35/D72/D76 y RF35/D78);
  - los tests de la 010 sobre el interruptor y la publicación se mueven a `publico.component.spec` o salen solo por D76, sin perder lo que comprobaban (plan 7.4).

  (RF35, RF26 en cuanto a dónde va la tarjeta; D72, D76, D78; cambios sobre la 006 RF2/RF4/RF7/RF13 y sobre la 010 RF24/RF26)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200:
    - en una competición en BORRADOR, el asistente es "Paso 1 · Paso 2", sin "Público", y el paso 1 ya no tiene la tarjeta "Mostrar clasificación";
    - en INSCRIPCION_ABIERTA, la última pestaña es "Público", con el interruptor y la tarjeta "Clasificación pública"; "Datos básicos" ya no los tiene; tocar el interruptor sigue sin subir la versión (guardar "Datos básicos" después no da COMPETICION_MODIFICADA);
    - en EN_CURSO, "Resultados" no tiene el interruptor junto al título;
    - tras finalizar con la casilla marcada, "Resultados" muestra "A clasificación final aínda non está publicada" con "Ir a «Público»" (sin botón); el enlace lleva a "Público", donde está "Publicar clasificación"; tras publicar, el aviso de "Resultados" ya no está;
    - escribir a mano `…/competiciones/<id>/publico` en BORRADOR lleva al paso 1.

  Commit: `Front: pestana «Público» do organizador co interruptor, a publicación e a ligazón; aviso sen botón en «Resultados»`

- [x] T7 - Front (organizador): descripciones del interruptor y de la publicación, y dos ligazóns en la tarjeta:
  - `InterruptorClasificacionComponent`: descripción gris de D71, enlazada con `aria-describedby` (P29);
  - `PublicacionClasificacionComponent`: descripción oculta o publicada de D77 (P29);
  - `enlacePantalla(codigo)` en `core/publica/enlace-publico.ts`;
  - `LigazonPublicaComponent`: dos bloques ("Ligazón para os móbiles" y "Ligazón para a pantalla (televisor ou proxector)"), cada uno con su dirección, "Copiar ligazón" (con "Ligazón copiada" solo en ese bloque) y "Abrir"; caducada sin cambios (P30);
  - `gl.ts`: filas T7 de 7.2.

  Tests (primero): `interruptor-clasificacion.spec`, `publicacion-clasificacion.spec`, `ligazon-publica.spec` y `enlace-publico.spec` ampliados (plan 7.3, filas RF36 y RF26/D73).

  (RF26, RF36; D71, D73 en el organizador, D77)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en "Público" (INSCRIPCION_ABIERTA o EN_CURSO), debajo del interruptor se lee en gris «Se a ocultas, nin os participantes nin o público verán a clasificación ata que a volvas mostrar. Ti vela sempre.»;
  - en FINALIZADA oculta, debajo de "Publicar clasificación", «Nin os participantes nin o público verán a clasificación final ata que a publiques. Ti vela sempre.»; publicada, «Os participantes e o público xa ven a clasificación final.»;
  - la tarjeta tiene las dos ligazóns: copiar la de la pantalla y pegarla en el navegador abre `/p/<código>/pantalla`; "Abrir" de la del móvil abre `/p/<código>`; "Ligazón copiada" sale solo en el bloque copiado.

  Commit: `Front: descricións do interruptor e da publicación e dúas ligazóns (móbiles e pantalla) na tarxeta`

- [x] T8 - Front (público): móvil sin "Modo pantalla" y pantalla sin "Saír do modo pantalla":
  - `ClasificacionPublicaComponent` sin el enlace "Modo pantalla"; `PantallaPublicaComponent` sin "Saír do modo pantalla" (solo "Pantalla completa") (P31);
  - `gl.ts`: salen `publica.modo_pantalla` y `publica.sair_modo_pantalla` (grep antes).

  Tests (primero): `clasificacion-publica.spec` y `pantalla-publica.spec` adaptados (plan 7.3, fila RF9…/D73).

  (RF9, RF11, RF17, RF18; D73 en el público)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - a 375 px, `/p/<código>` no tiene ningún botón "Modo pantalla";
  - `/p/<código>/pantalla`, al mover el ratón, muestra solo "Pantalla completa", y su QR sigue abriendo `/p/<código>` en el móvil.

  Commit: `Front: o móbil sen «Modo pantalla» e a pantalla sen «Saír do modo pantalla» (ligazóns separadas)`

- [x] T9 - Front (público, televisor): entrada de las filas una tras otra:
  - `PantallaPublicaComponent`: `entradaPagina`, clase `entrada` y `--i` por fila, la animación `entrada-fila` (300 ms, 60 ms entre filas), la lista recreada en cada entrada y fuera el fundido alterno de página (P32);
  - relecturas durante la entrada guardadas y aplicadas al terminar; nada con `MENOS_MOVIMIENTO`.

  Tests (primero): `pantalla-publica.spec` ampliado (plan 7.3, fila RF33/D74).

  (RF33, RF23 de la entrada, RF24 tras repaginar; D74)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en `/p/<código>/pantalla` a 1920 × 1080, tras la cortinilla y en cada cambio de página las filas aparecen de una en una de arriba abajo, y las 12 están en menos de 1 s (grabación de pantalla o panel "Animations" de las herramientas del navegador);
  - un registro en directo con la página a la vista solo anima la fila que cambia (no vuelven a entrar todas);
  - al entrar en pantalla completa vuelven a entrar desde la página 1;
  - con "reducir movimiento" activado, la página aparece entera de golpe.

  Commit: `Front: entrada das filas unha tras outra no modo pantalla`

- [x] T10 - Front (público, televisor): pantalla del logotipo tras cada vuelta del carrusel:
  - `carrusel.util.ts`: paso `{ tipo: 'logo' }`, `cierraVuelta`, `siguiente`, `trasLectura` y `duracionMs` (P33);
  - `PantallaPublicaComponent`: la pantalla del logotipo (marca "Klasifika" en grande, en la zona de las filas, entrada como la cortinilla, fija con `MENOS_MOVIMIENTO`, `aria-label`);
  - `gl.ts`: `publica.logotipo`.

  Tests (primero): `carrusel.util.spec` y `pantalla-publica.spec` ampliados (plan 7.3, fila RF34/D75).

  (RF34, RF20, RF23 del logotipo; D75)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en `/p/<código>/pantalla` con dos categorías con equipos, tras la última página de la segunda se ve el logotipo de Klasifika unos 2 s, después la cortinilla de la primera, y el QR sigue visible;
  - con una sola categoría de dos páginas: página 2 → logotipo → página 1, sin cortinilla; con una sola categoría de una página, el logotipo no sale nunca;
  - al ocultar y volver a mostrar, el carrusel arranca con la cortinilla, sin logotipo.

  Commit: `Front: pantalla do logotipo de Klasifika tras cada volta do carrusel`

## Comprobación final en el navegador (no es tarea de código)

Tras T10 y antes de la validación final de `reviewer`, Jorge repasa las listas de los apartados 6 y 7.5 de `plan.md` en un móvil de 375 px, en el ordenador y, si puede, en el televisor de Bonobo o en uno de casa, comparando con `bocetos/pantallas/PantallaPublica.png` (salvo las diferencias que la spec dice que no valen: tres columnas, top 8, quendas y puntos sin "pts"). Lo que no cuadre se anota como corrección de la tarea que corresponda.

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 011, Jorge actualiza la memoria siguiendo "Impacto en la memoria" de `spec.md`: Figura 7 y su pie, 6.4, 6.2 (hardware y 500 conexiones), 6.6, 6.8 (texto informativo, riesgo de nombres de equipo personales, inscritos con el texto anterior, no indexar y caducidad) y "Líneas futuras" (el QR de la pantalla no es el QR del participante). Después: `cd memoria && python merge_completa.py && python build_completa.py`.
