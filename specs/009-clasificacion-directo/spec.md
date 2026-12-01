# 009 - Clasificación en directo do organizador: clasificación, ficha do equipo e edición dunha proba

Estado: aprobada

## Versiones

- **v1** (19/11/2026): borrador. Parte de los bocetos de Jorge de esta carpeta (`bocetos/Clasificacion.jpg`, `bocetos/FichaEquipo.jpg`, `bocetos/EdicionProba.png`) y de sus decisiones del 19/11/2026 (D1 a D13). Las preguntas P1 a P5 ya están respondidas por Jorge (19/11/2026) y pasan a D21 a D25; los criterios del planner D14 a D20 quedan aceptados.
- **v1, revisión QA** (19/11/2026): la revisión de `reviewer` (18 puntos, NECESITA CAMBIOS) se aplica como decisiones D26 a D38: dos de Jorge (D26 autenticación del canal, D27 plazos) y el resto con los criterios que fijó. No queda ninguna pregunta abierta.
- **Aprobada por Jorge (19/11/2026).** `plan.md` y `tasks.md` en esta carpeta.

## Contexto

Con las specs 005, 006 y 008, la pestaña "Resultados" del organizador (solo en EN_CURSO) tiene tres pasos: un **buscador** de equipos (el mismo que el del monitor), la **ficha del equipo** (una lista de botones, uno por prueba, con "Marta: 1.º intento · 10 pts · Lucía: Sen rexistrar") y la **edición de una prueba** (los botones de nivel de un bloque con "Borrar resultado", o la pantalla de registro de vía del monitor). No hay clasificación: ni posiciones ni totales por equipo (RF16 de la 006), y nada se actualiza en directo (RF19 de la 005). En FINALIZADA no hay pestaña "Resultados" (RF2 de la 006).

La clasificación en directo es la tercera funcionalidad imprescindible de la fase 1 (memoria 4.3; `LEEME_traspaso.md`). Jorge quiere empezar por la del organizador, con sus palabras: "primero muestra esa clasificación en vivo pudiendo elegir la categoría que quieres ver. Y una vez pinches en un equipo muestre la otra que es como un desglose de los puntos del equipo… un bloque único donde ver los datos del equipo, puntos totales y Marta y Lucía con esos datos pero que no dé pie a confusión pensando que los bloques de abajo sean los propios resultados de cada una… aprovecha el diseño tan limpio que tenemos en las vistas de participantes… teniendo en cuenta que el organizador va a trabajar desde un PC, no un móvil, y que va a usar ratón, no el dedo". Y: "pinchas en un equipo y ves el equipo con sus datos y los puntos de cada persona en cada bloque, y si pinchas en uno de esos bloques o vías te lleve a esta última que ya tenemos donde puedes modificar".

Ejemplo del San Granito (Rocainómanas está en Mixta, como en la 008; todos los ejemplos de esta spec usan esos números salvo que digan otra cosa): el día de la prueba, el organizador abre "Resultados" en el portátil de recepción. Ve "Clasificación en directo · Mixta" (la primera categoría): "1.º Rocainómanas · Marta · Lucía · 61 pts", "2.º As Xabarinas da Rocha · Noa · Antía · 48 pts", "3.º Gatas do Granito · Clara · Sara · 36 pts"… Marta marca el B5 al primer intento (10 pts) desde su móvil y, en menos de 3 segundos, Rocainómanas pasa a 71 pts sin que el organizador recargue. Pulsa en Rocainómanas: ve la cabecera con "Rocainómanas", "Mixta", "Posición: 1.º", "Puntos totais 71 pts" y el resumen de Marta (43 pts) y Lucía (28 pts); debajo, Bloques y Vías en dos columnas, una tarjeta por prueba. Lucía le dice que el B3 lo hizo al segundo intento, no al primero: pulsa la tarjeta del B3, se abre la edición, marca "2.º" para Lucía y pulsa "← Volver á ficha": el B3 de Lucía dice "2.º intento +8 pts", Lucía tiene 26 pts y el equipo 69 pts.

Los puntos de los ejemplos (10, 8 y 5 en los bloques; 5, 10, 20… en las vías) son ilustrativos: siempre salen de PUNTUACION. Los nombres y puntos de los bocetos ("proba 3", "Bueunobo", "Jorge", "Dani", la categoría "Feminina" de Rocainómanas) son solo ejemplos.

Diferencias de los bocetos que **no** se siguen (D6, D13, QA4):
- `FichaEquipo.jpg`:
  - repite personas ("Marta" dos veces) y junta B2 con B3 y V2 con V3 en una misma tarjeta: cada prueba va en su propia tarjeta con una fila por persona;
  - el resumen de las personas va en **dos tarjetas alineadas con las columnas** "Bloques" y "Vías": es justo lo que RF11 prohíbe (el resumen va dentro del único bloque de cabecera y no se alinea con las columnas);
  - faltan V6, V7 y V9: se muestran todas las pruebas, por número;
  - "Zona 1" con dos puntuaciones distintas (+10 y +7): un nivel vale siempre lo mismo en una competición (PUNTUACION);
  - la V1 de Lucía con "Top": en las vías no existe "Top" (D33 de la 008);
  - "4 - Finalizado" en la barra de estados: es "Finalizada" (RF1 de la 006).
- `Clasificacion.jpg`:
  - cabecera de columna "ACCIÓNS": la columna no lleva ese título (RF9);
  - título "Clasificación en vivo - Feminina" dentro de la tarjeta con guion: es "Clasificación en directo · <categoría>" como título de la vista (RF6);
  - "Perellas" → "Parellas"; "Finalizado" → "Finalizada".
- "Puntos totais" se mantiene.

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 008):
- Los puntos **no se guardan**: se calculan desde PUNTUACION; una prueba sin resultado cuenta 0; "Sen zona" es un resultado que vale 0 (RF12 de la 005). El servidor calcula todos los puntos y las posiciones; el cliente no calcula puntos (memoria 6.8).
- Stack cerrado: directo con Server-Sent Events y consulta periódica (*polling*) como plan B (memoria 6.2). No se reabre.
- Los resultados solo se registran, corrigen y borran en EN_CURSO (RF10 de la 005). Un único resultado por participante y prueba; si dos personas editan el mismo resultado, vale el último (RF13 de la 005).
- Solo existen para los resultados los participantes que han entrado con código y PIN (RF15 de la 005).
- En la edición de un bloque del organizador, pulsar el nivel marcado **no borra**: para borrar, "Borrar resultado" con confirmación (RF32 de la 005). La edición de una vía es la pantalla de registro de vía del monitor (RF25, RF26 de la 005).
- Botones de nivel sin puntos, en píldora, en filas de como máximo 3 (RF11 y RF13 de la 008); nombres cortos de RF37 de la 005 en los botones y nombres completos de la 004 fuera de ellos; en las vías no hay "Top".
- En individual no se habla de equipos, parejas ni integrantes (RF5 y RF9 de la 004). Una inscripción individual "Pendente" no tiene participante; su nombre es el de la inscripción (RF7 y RF8 de la 004).
- Las categorías son obligatorias (RF1 de la 004) y su orden es el de la configuración (el de creación); en EN_CURSO la configuración, categorías incluidas, está bloqueada (RF34 de la 001). Cambiar la categoría de un equipo en EN_CURSO conserva sus resultados (RF36 de la 005).
- JWT de 12 horas sin revocación; cuando caduca, el cliente vuelve a la pantalla de acceso (RF6 a RF12 de la 001). El token nunca viaja en la dirección.
- Orden de errores y credenciales de RF33 de la 005: una sesión de participante en una operación de usuario da NO_AUTORIZADO.
- El desempate está pendiente de Bonobo (`LEEME_traspaso.md`, pendiente 4): esta spec no inventa ningún criterio.
- Textos en gallego desde el catálogo (RF37 de la 001), con formas neutras.

Tablas afectadas: **ninguna** (no hay columnas ni tablas nuevas; `COMPETICION.clasificacion_oculta` existe pero no se usa aquí, D14).

**Qué ofrece hoy el servidor (comprobado en el código):**
- El apartado "Resultados" del organizador ya tiene el buscador, la ficha de un equipo (pruebas con el nivel y los puntos de cada integrante, sin totales, sin categoría y sin posición), la pantalla de edición de una prueba y el registro y borrado. Todas esas lecturas exigen EN_CURSO: fuera de él responden RESULTADOS_CERRADOS (RF10 de la 005).
- La ficha y la edición solo existen para equipos con alguien dentro (EQUIPO_NO_ENCONTRADO si no).
- El cálculo de puntos existe solo para un equipo y desde el participante ("Puntos"): no hay ningún cálculo de la competición entera, ni posiciones, ni orden.
- No hay nada de directo: ni SSE ni ningún aviso de cambios.

Por eso **el servidor cambia**: debe calcular la clasificación de cada categoría (RF1 a RF4), ampliar la ficha con la categoría, la posición, los totales y el resumen por persona (RF10), permitir esas dos lecturas también en FINALIZADA (RF5) y ofrecer un canal en directo con avisos de cambios (RF15 a RF19).

### Decisiones tomadas

Decisiones de Jorge (19/11/2026), ya cerradas:
- D1 (alcance): entran (A) las dos vistas nuevas del organizador (clasificación y ficha del equipo) y la adaptación de la edición existente; (B) el directo de verdad: la clasificación y la ficha se actualizan solas cuando cambian los resultados (SSE, *polling* como plan B); (C) la clasificación final en FINALIZADA. Quedan **fuera**, para una spec 010: la posición del participante en su pantalla "Puntos" y la pantalla pública (`bocetos/pantallas/PantallaPublica.png`).
- D2 (navegación en tres niveles dentro de "Resultados"): Clasificación → (clic en un equipo o en "Ver ficha") Ficha del equipo → (clic en la tarjeta de un bloque o una vía, toda la tarjeta, con efecto al pasar el ratón) Edición de esa prueba, con "Volver á ficha". El buscador de la 005 desaparece: lo sustituye el buscador de la clasificación (RF8).
- D3 (selector de categoría): botones, uno por categoría, **sin "Todas"**; por defecto, la primera en el orden de la configuración.
- D4 (buscador): por nombre de equipo o de persona, solo dentro de la categoría elegida.
- D5 (tabla de la clasificación): columnas "Pos." · "Equipo" · "Integrantes" · "Puntos" · "Ver ficha"; contador en la cabecera de la columna del equipo con el formato de la 007: "Equipos (3)" y, al buscar, "Equipos (2 de 3)". Los equipos sin resultados o sin nadie dentro aparecen, con 0 pts.
- D6 (ficha del equipo): **un único bloque de cabecera** con el nombre del equipo, la categoría, la posición y los puntos totales ("Puntos totais"), y dentro un resumen por persona (sus puntos, bloques hechos N/M y vías hechas N/M), diseñado para que no parezca el encabezado de las columnas de abajo. Debajo, "Bloques" y "Vías" en dos columnas; una tarjeta por prueba con una fila por persona: nivel + "+N pts", o "Sen rexistrar". Vías con nombres de zona, nunca "Top".
- D7 (empates): mismos puntos, misma posición ("2.º", "2.º" y el siguiente "4.º"), etiqueta "Empate" en los empatados y orden alfabético dentro del empate. El desempate lo decide Bonobo fuera de la aplicación (aún sin definir); registrar en la aplicación quién gana el desempate queda fuera de alcance. (Precisada por D21: solo con puntos iguales mayores que 0; los equipos a 0 no empatan. El orden alfabético lo concreta D32.)
- D8 (individual): sin columna "Integrantes", "Persoa" en lugar de "Equipo", ficha de una sola persona y sin la palabra "equipo".
- D9 (directo en la ficha): con la ficha abierta, también se actualiza en directo. Si dos personas editan el mismo resultado, vale el último (RF13 de la 005).
- D10 (FINALIZADA): la misma vista con el título "Clasificación final"; la ficha, en solo lectura (sin clic para editar); la etiqueta "Empate" si la hay.
- D11 (edición): la pantalla existente (personas, botones de nivel, "Borrar resultado", "Volver á ficha") se adapta ligeramente al estilo nuevo: título más visible y la ayuda en gris pequeño. Se mantiene RF32 de la 005: pulsar el nivel marcado no borra.
- D12 (estilo): el del participante de la 008 (tarjetas, etiquetas "pts" verde y gris), adaptado a escritorio con ratón: más denso, dos columnas, controles más pequeños, efecto visible al pasar el ratón y foco visible con el teclado.
- D13 (textos): "Clasificación en directo" (no "en vivo"), "Puntos totais", "Parellas". Todo en gallego en el catálogo.

Criterios del planner, aceptados por Jorge (19/11/2026):
- D14 (`clasificacion_oculta`): ocultar la clasificación es de la pantalla pública (Figura 6 de la memoria): no afecta a lo que ve el organizador y no se gestiona aquí.
- D15 (posición dentro de la categoría): la posición es siempre dentro de la categoría del equipo; no hay clasificación general mezclando categorías.
- D16 (selector con una categoría): si la competición tiene una sola categoría, el selector no se muestra (como el filtro de la 007); el título sigue diciendo su nombre.
- D17 (conservación): la categoría elegida y el texto del buscador se conservan mientras el organizador siga en la pestaña "Resultados" (al ir a la ficha y volver, y con cada actualización en directo) y empiezan de cero al cambiar de pestaña o salir de la competición (como D4 de la 007 y RF10 de la 006). No van en la dirección (D24).
- D18 (botones de nivel): la adaptación de la edición no cambia los botones de nivel ni "Borrar resultado" ni la pantalla de registro de vía: son componentes compartidos con el monitor y el participante (RF13 de la 008) y siguen igual, también en tamaño.
- D19 (individual en la ficha): con una sola persona, el resumen de la cabecera no repite sus puntos (ya son los "Puntos totais"): solo "Bloques N / M · Vías N / M"; y las filas de las tarjetas no llevan el nombre, solo el nivel y la etiqueta.
- D20 (cambio de estado en directo): si otro organizador pulsa "Finalizar" con la pestaña abierta, el cliente lo trata como una vista desactualizada (RF6 de la 006): vuelve a leer la competición y, como en FINALIZADA la pestaña "Resultados" existe, se queda en ella mostrando la "Clasificación final" (o la ficha en solo lectura). El nivel exacto al que llega lo fijan RF18 y D29.

Respuestas de Jorge a las preguntas de la v1 (19/11/2026), ya cerradas:
- D21 (P1, equipos a 0 pts; precisa D7): los equipos con 0 pts **sí tienen posición**, consecutiva tras los que puntúan y por orden alfabético entre ellos, **sin la etiqueta "Empate"**. La misma posición y "Empate" solo se dan con puntos iguales mayores que 0. Ejemplo: Rocainómanas 20 → "1.º"; As Xabarinas da Rocha, Desplome y Gatas do Granito a 0 → "2.º", "3.º", "4.º". Descartados: "—" sin posición (propuesta del planner) y todos "1.º · Empate".
- D22 (P2, equipo sin nadie dentro e inscripción "Pendente"): en "Integrantes" se muestra "Sen ninguén dentro" en gris (en individual no hay columna; la persona "Pendente" aparece con su nombre y el indicador de D36). La fila no tiene "Ver ficha", no responde al clic, no tiene efecto de ratón ni es enfocable. Un equipo a medias ("Desplome", solo Hugo) muestra solo a quien entró. La ficha sigue sin existir para un equipo sin nadie dentro (EQUIPO_NO_ENCONTRADO).
- D23 (P3, sin directo en la edición): la pantalla de edición de una prueba no se actualiza en directo: refleja la lectura al abrirla y se relee tras cada registro o borrado del organizador, como hoy, para no perder las marcas sin confirmar de una vía. Si otra persona cambió algo, vale el último (D9) y al volver a la ficha se ve el estado actual.
- D24 (P4, direcciones y pestaña por defecto): cada nivel tiene su propia dirección (clasificación, ficha de un equipo y edición de una prueba de un equipo; las exactas las fija el plan), de modo que "Atrás" del navegador y recargar la página funcionan. La categoría elegida y la búsqueda no van en la dirección (D17): al recargar la clasificación vuelve a la primera categoría. En FINALIZADA, la pestaña por defecto pasa a ser "Resultados", también tras "Finalizar".
- D25 (P5, aviso sin conexión): solo si fallan a la vez el directo y la consulta periódica, una línea gris pequeña encima de la tabla o de la ficha: "Sen conexión. A clasificación pode non estar ao día.", que desaparece sola al recuperar la conexión. Mientras funciona el directo o la consulta periódica, no se muestra nada.

Decisiones tras la revisión QA (19/11/2026). D26 y D27, de Jorge; D28 a D38, del planner con los criterios que fijó Jorge:
- D26 (QA1, autenticación del canal en directo; Jorge): el cliente lee el canal con una petición de lectura continua (*streaming*) que envía la cabecera `Authorization: Bearer <token>`, igual que el resto de la API. **No** se usa el objeto `EventSource` del navegador ni se pone el token en la dirección (prohibido el token en la URL, también en los registros del servidor y del proxy). El servidor comprueba la sesión y la organización al conectar y **cierra el canal** cuando la sesión del organizador caduca (12 horas, RF12 de la 001) o deja de valer; el cliente reacciona entonces como ante cualquier sesión no válida del organizador (vuelve a la pantalla de acceso).
- D27 (QA8, plazos medibles; Jorge): con el directo, **como máximo 3 segundos** desde que el servidor confirma un registro, corrección o borrado de un resultado hasta que cambia la vista del organizador (clasificación o ficha), en condiciones normales de red; si se agrupan varios cambios seguidos, la agrupación cabe dentro de esos 3 segundos. Con el plan B, **consulta periódica cada 10 segundos**. Sustituye a "pocos segundos".
- D28 (QA2, estado en las lecturas): la respuesta de la clasificación y la de la ficha incluyen el estado de la competición. Si una lectura (también la consulta periódica) devuelve FINALIZADA, el cliente pasa a "Clasificación final" (o a la ficha en solo lectura) y deja de consultar y de escuchar el canal, sin esperar a ningún aviso.
- D29 (QA3, RESULTADOS_CERRADOS en la edición): si una operación o lectura de la edición recibe RESULTADOS_CERRADOS, el cliente muestra el aviso, vuelve a leer la competición y lleva **siempre** a la "Clasificación final" (no a la ficha). Unifica RF14, RF18 y la anotación sobre RF30 de la 005.
- D30 (QA5, credenciales alineadas con RF33 de la 005): en la clasificación, la ficha y el canal, sin credencial o con un token no válido o caducado → NO_AUTENTICADO; con la sesión de un participante o un token de monitor → NO_AUTORIZADO. SESION_NO_VALIDA no se usa en estas operaciones (es de las operaciones del participante).
- D31 (QA6, canal solo en EN_CURSO): el canal solo se puede abrir con la competición en EN_CURSO; en BORRADOR, INSCRIPCION_ABIERTA y FINALIZADA se rechaza con RESULTADOS_CERRADOS (en el orden de errores, después de COMPETICION_NO_ENCONTRADA). Al pasar la competición a FINALIZADA, el servidor envía el aviso del cambio de estado y **cierra** todos los canales abiertos de esa competición.
- D32 (QA7, orden alfabético determinista): para ordenar entre equipos con los mismos puntos, los nombres se comparan con un orden fijo, independiente del sistema: sin los espacios de los extremos, sin distinguir mayúsculas, sin tildes ni diéresis ("á" = "a", "ü" = "u"), con la "ñ" como letra propia **detrás de la "n"** (orden del gallego y del español), y el resto de caracteres por su código. Si dos nombres quedan iguales con esa comparación, decide el id del equipo (el más antiguo primero). El buscador del cliente usa la misma normalización (sin mayúsculas ni tildes), y la "ñ" no equivale a la "n".
- D33 (QA9, qué genera aviso en directo): cualquier cambio que altere la clasificación o la ficha de la competición: registro, corrección o borrado de un resultado (por el participante, el monitor o un organizador); entrada de un participante (código y PIN, o "Xa estou"); cambio del nombre de un participante desde "Editar" (008) o por el organizador; alta, edición (nombre, categoría) o eliminación de un equipo o de una persona; eliminación de resultados en cascada; y el paso a FINALIZADA. **No** se incluye "eliminación de una categoría": en EN_CURSO la configuración está bloqueada. Si la competición se elimina (solo posible fuera de EN_CURSO, RF1 de la 003), los canales ya estarían cerrados; si por cualquier motivo una lectura o el canal devuelven COMPETICION_NO_ENCONTRADA, el cliente actúa como en el resto de la aplicación: aviso y vuelta a la lista (RF6 de la 006). Un cambio que no afecta a lo que se ve (por ejemplo, la talla de un participante) puede generar aviso o no; lo decide el plan (confirmado por Jorge, 19/11/2026).
- D34 (QA10, foco y lector de pantalla): al actualizarse la clasificación, si el foco estaba en la fila (o en "Ver ficha") de un equipo que sigue visible, se mantiene en ese mismo equipo aunque haya cambiado de posición; si el equipo desaparece de la vista, el foco pasa al contenedor de la tabla. En la ficha, el foco se mantiene en la misma tarjeta de prueba. Los cambios en directo **no** se anuncian uno a uno al lector de pantalla; solo se anuncia la línea "Sen conexión…" (región de estado, `role="status"`).
- D35 (QA11, ficha coherente): la ficha se lee con una lectura coherente, como la clasificación (RF4): la posición, el empate, los totales, el resumen por persona y las tarjetas corresponden al mismo momento.
- D36 (QA12, identificador de fila e indicador explícito): cada fila de la clasificación se identifica por el id del equipo (o de la inscripción, en individual), nunca por su nombre ni por su posición: es lo que usan el foco (D34), la navegación a la ficha y las actualizaciones. La respuesta del servidor indica de forma explícita, por cada equipo, si no tiene a nadie dentro (no se deduce de la lista de integrantes vacía). En individual, la inscripción "Pendente" muestra junto al nombre la etiqueta gris "Pendente" (el texto de la columna Estado de RF7 de la 004), para que no se distinga solo por no tener "Ver ficha". La etiqueta visible la confirmó Jorge (19/11/2026); la fila sigue sin poder pulsarse (D22).
- D37 (QA12, direcciones no válidas): cuando el cliente lleva a la clasificación desde una dirección que no vale (RF24), **sustituye** esa entrada del historial del navegador (no añade otra), de modo que "Atrás" no vuelve a la dirección no válida. Con aviso: EQUIPO_NO_ENCONTRADO o PRUEBA_NO_ENCONTRADA traducidos si el servidor los devolvió; sin aviso: la edición de una prueba con la competición ya FINALIZADA (el cliente ya sabe el estado y muestra la clasificación final).
- D38 (QA18, densidad y tamaños): los valores concretos de densidad (alto de filas, tamaño de letra, tamaño mínimo de los controles y del área de clic, espacios) los fija el plan, con la condición de RF20: más densos que en el móvil, todo lo pulsable con efecto de ratón y foco visibles.

## Requisitos funcionales (EARS)

### Cálculo de la clasificación (servidor)

- RF1: El sistema deberá calcular, para cada categoría de la competición, la clasificación de todos sus equipos (en individual, de todas sus inscripciones), **también los que no tienen resultados y los que no tienen a nadie dentro** (o la inscripción "Pendente"), que suman 0 (D5). Los puntos de un equipo son la suma de los puntos de los resultados de sus participantes, cada uno con los puntos de su nivel en PUNTUACION; nada se guarda (RF12 de la 005).
- RF2: El sistema deberá ordenar cada categoría por puntos de mayor a menor y asignar la posición así (D7, D21, D32):
  - equipos con más de 0 puntos: los que tienen los mismos puntos comparten posición y quedan marcados como empate; el siguiente equipo con menos puntos toma la posición igual a 1 + el número de equipos que tiene por delante (por ejemplo, 61, 48, 48, 36 → "1.º", "2.º", "2.º", "4.º");
  - equipos con 0 puntos: van detrás de todos los que puntúan, cada uno con su propia posición consecutiva (1 + el número de equipos que tiene por delante) y **nunca** marcados como empate (por ejemplo, 20, 0, 0, 0 → "1.º", "2.º", "3.º", "4.º");
  - el orden entre equipos con los mismos puntos (empatados o a 0) es el alfabético de D32 por el nombre completo, artículo incluido ("As Xabarinas da Rocha" antes que "Gatas do Granito"; "Nube" antes que "Ñandú"), y, si los nombres coinciden con esa comparación, el id del equipo; así el orden es siempre el mismo.
- RF3: El sistema deberá devolver, con el estado de la competición (D28) y, por cada categoría en el orden de la configuración (también las que no tienen equipos, con la lista vacía), por cada equipo: su id, su posición, si está empatado, su nombre, si no tiene a nadie dentro (D36), sus integrantes que han entrado (en el orden de entrada) y sus puntos totales.
- RF4: Cuando el sistema calcule la clasificación o la ficha, deberá hacerlo con una lectura coherente de los resultados (todos los datos de la respuesta del mismo momento), de modo que un registro simultáneo se vea entero o no se vea, nunca a medias (D35).
- RF5: El sistema deberá permitir al organizador de la competición leer la clasificación y la ficha de un equipo (RF10) en **EN_CURSO y en FINALIZADA**; en BORRADOR e INSCRIPCION_ABIERTA deberá rechazarlo con RESULTADOS_CERRADOS. El registro, la corrección, el borrado y la pantalla de edición de una prueba siguen solo en EN_CURSO (RF10 de la 005). Credenciales y organización, con el orden de errores de "Códigos de error" (D30).

### Clasificación (cliente)

- RF6: Mientras la competición esté en EN_CURSO o FINALIZADA, el cliente deberá ofrecer al organizador la pestaña "Resultados", que se abre en la **clasificación** (D2). En EN_CURSO, el título de la vista es "Clasificación en directo · <categoría>" ("Clasificación en directo · Mixta"); en FINALIZADA, "Clasificación final · <categoría>" (D10). En FINALIZADA, "Resultados" es la pestaña por defecto: al entrar en la competición y tras "Finalizar" (D24).
- RF7: El cliente deberá mostrar encima de la tabla, a la izquierda, el **selector de categoría**: un botón por categoría, en el orden de la configuración, sin "Todas", con la elegida resaltada (y anunciada como seleccionada al lector de pantalla, no solo con el color) y, por defecto, la primera (D3). Con una sola categoría, el selector no se muestra (D16). Cambiar de categoría no envía nada al servidor si la clasificación ya está leída.
- RF8: El cliente deberá mostrar encima de la tabla, a la derecha, el **buscador** "Buscar equipo ou persoa" (en individual, "Buscar persoa"), que filtra mientras se escribe, sin distinguir mayúsculas ni tildes (D32), los equipos de la categoría elegida cuyo nombre o el de alguno de sus integrantes contiene el texto (D4). Filtrar no cambia la posición de ningún equipo: un equipo que es 4.º sigue diciendo "4.º" aunque sea el único que se muestra.
- RF9: El cliente deberá mostrar la clasificación de la categoría elegida en una tabla con estas columnas (D5, D8):
  - "Pos.": "1.º", "2.º"…; en los empatados (solo con más de 0 puntos), la posición y la etiqueta "Empate"; los equipos a 0 llevan su posición sin "Empate" (D7, D21);
  - "Equipos (N)", con el contador en la cabecera ("Equipos (3)"; con texto en el buscador, "Equipos (2 de 3)"), y en cada fila el nombre del equipo; en individual, "Persoas (N)" / "Persoas (2 de 3)" y el nombre de la persona, con la etiqueta gris "Pendente" si aún no ha entrado (D36);
  - "Integrantes": los nombres de quienes han entrado separados por " · " ("Marta · Lucía"; un equipo a medias, solo quien entró: "Hugo"); sin nadie dentro, "Sen ninguén dentro" en gris (D22). No existe en individual;
  - "Puntos": etiqueta sin signo, "61 pts", "0 pts" (abreviatura invariable);
  - una última columna sin título visible (nombre accesible "Accións"; no "ACCIÓNS" como en el boceto) con el enlace "Ver ficha", que abre la ficha del equipo (RF10); no aparece en un equipo sin nadie dentro ni en una inscripción "Pendente" (D22).
  Toda la fila de un equipo con alguien dentro responde al clic y abre la ficha, con efecto visible al pasar el ratón y cursor de enlace; "Ver ficha" se puede alcanzar y activar con el teclado, con foco visible (D2, D12). La fila de un equipo sin nadie dentro (o de una inscripción "Pendente") no responde al clic, no tiene efecto de ratón ni es enfocable (D22). Cada fila se identifica por el id del equipo (D36). Sin equipos en la categoría: "Aínda non hai ningún equipo nesta categoría." (individual: "Aínda non hai ninguén nesta categoría."); con búsqueda sin coincidencias: la cabecera con "(0 de N)" y "Ningún equipo coincide coa busca." (individual: "Ningunha persoa coincide coa busca."). Textos finales en el catálogo.

### Ficha del equipo (cliente y servidor)

- RF10: El sistema deberá devolver, en la ficha de un equipo, además de lo que ya devuelve (pruebas con el nivel y los puntos de cada integrante que ha entrado): el estado de la competición (D28), el nombre de su categoría, su posición y si está empatado (los mismos de RF2), sus puntos totales y, por cada integrante que ha entrado, sus puntos, cuántos bloques tiene hechos sobre el total de bloques y cuántas vías sobre el total de vías ("hecho" = con resultado, también "Sen zona" o un nivel que vale 0, como en la 008), todo de la misma lectura (RF4).
- RF11: Cuando el organizador abra la ficha de un equipo, el cliente deberá mostrar arriba "← Volver á clasificación" y, debajo, **un único bloque de cabecera** (D6) con:
  - el nombre del equipo en grande y una etiqueta con su categoría;
  - "Posición: 1.º" (con "Empate" si lo está) y "Puntos totais" con una etiqueta destacada ("61 pts");
  - dentro del mismo bloque, separado visualmente pero **sin formar columnas alineadas con las de debajo** (no dos tarjetas, una sobre "Bloques" y otra sobre "Vías", como en el boceto), un resumen por persona: su nombre, sus puntos ("33 pts"), "Bloques: 4 / 10" y "Vías: 3 / 10". El diseño exacto lo fija el plan (por ejemplo, las personas en líneas dentro de la cabecera, con otro fondo que el de las tarjetas de abajo).
  En individual: sin la palabra "equipo", con el nombre de la persona como título y el resumen de D19.
- RF12: El cliente deberá mostrar, debajo de la cabecera, dos columnas: "Bloques" a la izquierda y "Vías" a la derecha, con una **tarjeta por prueba**, todas (B1, B2… y V1, V2…, por número, sin saltarse ninguna), cada una con su número a la izquierda y una fila por integrante que ha entrado (D6):
  - el nombre de la persona (en individual, sin nombre, D19);
  - a la derecha, si tiene resultado, el nombre completo del nivel en gris ("1.º intento", "3.º intento ou máis", "Top (calquera intento)", "Zona 2", "Sen zona") y una etiqueta verde "+<puntos> pts" ("+10 pts"; "+0 pts" en verde si vale 0, D38 de la 008); si no, una etiqueta gris "Sen rexistrar".
  En las vías nunca aparece "Top". Con 0 bloques o 0 vías, su columna muestra "Esta competición non ten bloques" / "Esta competición non ten vías". En ventanas estrechas las dos columnas se apilan (RF22). Sustituye a la ficha de la 005 y a RF12 de la 008 ("Marta: 1.º intento · 10 pts").
- RF13: Mientras la competición esté en EN_CURSO, cada tarjeta de prueba de la ficha deberá responder al clic **en toda la tarjeta** (con efecto visible al pasar el ratón, cursor de enlace, y accesible y activable con el teclado con foco visible) y abrir la **edición** de esa prueba para ese equipo (D2). En FINALIZADA, las tarjetas no responden al clic, no tienen efecto de ratón ni son enfocables (D10).

### Edición de una prueba (cliente)

- RF14: Cuando el organizador abra la edición de una prueba desde la ficha, el cliente deberá mostrar la pantalla de edición existente (bloque: botones de nivel por persona y "Borrar resultado" con confirmación, donde pulsar el nivel marcado no borra; vía: la pantalla de registro de vía con "Non intentada", confirmación final y "Borrar resultado"; RF32 de la 005), con estos cambios de estilo (D11):
  - "← Volver á ficha" arriba, con el mismo aspecto que "← Volver á clasificación";
  - el título "<equipo> · B1" (en individual, "<persoa> · B1") más visible, como título de la vista;
  - la ayuda ("Tocar un nivel rexistrao ou cámbiao. Para desfacelo, usa «Borrar resultado».") en una línea gris de letra pequeña, como la ayuda de "Bloques" de la 008;
  - las tarjetas de cada persona con el mismo estilo de tarjeta que la ficha.
  Los botones de nivel, "Borrar resultado", "Non intentada" y la confirmación de la vía no cambian (D18). Al volver a la ficha, esta se muestra con los datos actuales. Reacciones a los errores: PARTICIPANTE_NO_ENCONTRADO y RESULTADO_NO_ENCONTRADO recargan la ficha con el aviso (RF30 de la 005, con la ficha en lugar de la búsqueda); EQUIPO_NO_ENCONTRADO lleva a la clasificación con el aviso; **RESULTADOS_CERRADOS lleva siempre a la "Clasificación final"** con el aviso (D29). Esta pantalla **no se actualiza en directo**: refleja la lectura al abrirla y se vuelve a leer tras cada registro o borrado del organizador, como hoy, para no perder las marcas sin confirmar de una vía (D23).

### Directo

- RF15: Mientras la competición esté en EN_CURSO, el sistema deberá ofrecer a los organizadores de su organización un **canal en directo** (Server-Sent Events) por el que avisa de cualquier cambio de D33. El canal (D26, D30, D31):
  - se abre con la cabecera `Authorization: Bearer <token>`, como el resto de la API; el sistema nunca acepta el token en la dirección;
  - al conectar, comprueba la sesión, el rol ORGANIZADOR, la organización y el estado EN_CURSO, con el orden de errores de "Códigos de error";
  - solo envía avisos de esa competición; nunca llegan a monitores, participantes ni a otra organización;
  - se cierra desde el servidor cuando la sesión del organizador caduca o deja de valer, y cuando la competición pasa a FINALIZADA (tras enviar ese aviso).
- RF16: Cuando llegue un aviso de cambio, el cliente deberá volver a leer y mostrar la clasificación (o la ficha abierta) con los datos actuales en **3 segundos como máximo** desde que el servidor confirmó el cambio (D27), sin recargar la página y sin que el organizador haga nada, conservando la categoría elegida, el texto del buscador, la ficha abierta, la posición de desplazamiento de la página (D17) y el foco (D34). Varios cambios seguidos pueden agruparse en una sola actualización dentro de esos 3 segundos. Los cambios no se anuncian uno a uno al lector de pantalla (D34).
- RF17: Si el canal en directo no se puede abrir o se corta por la red, entonces el cliente deberá intentar reconectarlo y, mientras no lo consiga, **consultar la clasificación o la ficha abierta cada 10 segundos** (plan B, D27); cuando el canal vuelva, dejará de consultar periódicamente. Si fallan a la vez el canal y la consulta periódica, el cliente deberá mostrar, encima de la tabla o de la ficha, una línea gris pequeña con "Sen conexión. A clasificación pode non estar ao día." en una región de estado (`role="status"`), que desaparece sola en cuanto uno de los dos vuelve a funcionar; mientras funciona alguno, no se muestra nada (D25, D34). El canal y la consulta periódica solo se usan en la clasificación y la ficha, no en la edición (D23).
- RF18: Cuando el cliente sepa que la competición está en FINALIZADA (aviso del canal, estado FINALIZADA en cualquier lectura, también la periódica, D28, o RESULTADOS_CERRADOS en la edición, D29), deberá volver a leer la competición, cerrar el canal, dejar de consultar periódicamente y quedarse en "Resultados": desde la clasificación, la "Clasificación final" de la misma categoría; desde la ficha, la misma ficha en solo lectura; desde la edición, la "Clasificación final" (D20, D29; RF6 de la 006). Mientras la competición esté en FINALIZADA, el cliente no abre el canal ni consulta periódicamente: la clasificación final ya no cambia.
- RF19: Cuando, con la ficha abierta, el equipo deje de existir (otro organizador lo elimina, o elimina a todos sus integrantes y se queda sin nadie dentro, D22), el cliente deberá volver a la clasificación con el aviso EQUIPO_NO_ENCONTRADO traducido. Si el equipo cambia de categoría, la ficha muestra la categoría nueva y su posición en ella; al volver, la clasificación sigue en la categoría que estaba elegida. Si el canal se cierra por sesión caducada o no válida, el cliente actúa como ante cualquier sesión no válida del organizador (pantalla de acceso, RF12 de la 001); ante COMPETICION_NO_ENCONTRADA, aviso y vuelta a la lista (RF6 de la 006; D33).

### Direcciones

- RF24: El cliente deberá dar a cada nivel de "Resultados" su propia dirección dentro de la competición (clasificación, ficha de un equipo y edición de una prueba de un equipo; las exactas las fija el plan), de modo que "Atrás" del navegador vuelve al nivel anterior y recargar la página sigue en el mismo nivel (D24). La categoría elegida y la búsqueda no van en la dirección: al recargar la clasificación, vuelve a la primera categoría y sin búsqueda. Si la dirección no vale en el estado actual, el cliente deberá llevar a la clasificación **sustituyendo** la entrada del historial (D37), sin pantalla de error:
  - un equipo que no existe o no tiene a nadie dentro: con el aviso EQUIPO_NO_ENCONTRADO;
  - una prueba que no existe: con el aviso PRUEBA_NO_ENCONTRADA;
  - la edición de una prueba con la competición en FINALIZADA: a la "Clasificación final", sin aviso.
  Fuera de EN_CURSO y FINALIZADA se aplica RF4 de la 006 (pestaña por defecto del estado).

### Interfaz

- RF20: Las tres vistas deberán usar el estilo del participante de la 008 (tarjetas blancas con bordes redondeados, etiquetas "pts" verde para lo hecho y gris para lo pendiente, verde oscuro principal) adaptado a escritorio con ratón (D12): más densas que en el móvil, con controles más pequeños que los 44 px del móvil (los valores, en el plan, D38; los botones de nivel de la edición no cambian, D18), efecto visible al pasar el ratón por todo lo que se puede pulsar y foco visible con el teclado en el mismo orden visual.
- RF21: Los puntos que muestre el cliente (filas de la clasificación, "Puntos totais", resumen por persona, etiquetas de las tarjetas) deberán salir de los datos del servidor, con la abreviatura invariable "pts", el signo "+" solo en la etiqueta de una prueba hecha y sin signo en los totales (D37 de la 008). El cliente no calcula puntos ni posiciones; el filtro del buscador sí es del cliente.
- RF22: Las tres vistas deberán poder usarse en un ordenador con una ventana de 1280 px de ancho o más sin desplazamiento horizontal; en ventanas más estrechas, las dos columnas de la ficha se apilan (primero "Bloques") y la tabla de la clasificación no provoca desplazamiento horizontal de la página. El uso en el móvil no es un objetivo de estas vistas (D12), pero no deben romperse en él.
- RF23: Todos los textos nuevos deberán estar en gallego en el catálogo (RF37 de la 001), con formas neutras y, en individual, sin "equipo", "parella" ni "integrantes" (RF9 de la 004):
  - clasificación: "Clasificación en directo · <categoría>", "Clasificación final · <categoría>", "Pos.", "<n>.º", "Empate", "Equipos (N)", "Equipos (N de M)", "Persoas (N)", "Persoas (N de M)", "Integrantes", "Puntos", "<n> pts", "Ver ficha", el nombre accesible "Accións", "Sen ninguén dentro", "Buscar equipo ou persoa", "Buscar persoa", "Aínda non hai ningún equipo nesta categoría.", "Aínda non hai ninguén nesta categoría.", "Ningún equipo coincide coa busca.", "Ningunha persoa coincide coa busca.";
  - ficha: "← Volver á clasificación", "Posición: <n>.º", "Puntos totais", "Bloques: N / M", "Vías: N / M", "Bloques", "Vías", "+<n> pts";
  - edición: "← Volver á ficha" (antes "Volver á ficha");
  - directo: "Sen conexión. A clasificación pode non estar ao día.".
  Se reutilizan los existentes: "Pendente" (004), "Sen rexistrar", los nombres completos de los niveles, "Esta competición non ten bloques" / "… vías" y los textos de los códigos de error. Desaparecen del uso los textos del buscador de la 005 en el organizador ("Volver á busca", sus marcadores) y el formato "<nome>: <nivel> · <puntos> pts" de la ficha.

## Casos límite

Clasificación (todos en Mixta salvo que se diga otra cosa):
- San Granito en EN_CURSO, categorías Mixta, Feminina y Masculina (en ese orden de configuración): al abrir "Resultados", el selector tiene "Mixta" resaltada y el título es "Clasificación en directo · Mixta" (RF6, RF7).
- Rocainómanas 61, As Xabarinas da Rocha 48, Gatas do Granito 36: "1.º", "2.º", "3.º", sin "Empate"; cabecera "Equipos (3)" (RF2, RF9).
- Otro momento: Rocainómanas 61, As Xabarinas da Rocha 48, Gatas do Granito 48 y Croquis 36: "1.º Rocainómanas", "2.º As Xabarinas da Rocha · Empate", "2.º Gatas do Granito · Empate" (orden alfabético por el nombre completo, artículo incluido), "4.º Croquis" (RF2).
- Otro momento: Rocainómanas 20 y As Xabarinas da Rocha, Desplome y Gatas do Granito a 0: "1.º Rocainómanas", "2.º As Xabarinas da Rocha", "3.º Desplome", "4.º Gatas do Granito", sin ninguna etiqueta "Empate" (RF2, D21).
- Al empezar la competición, los 15 equipos de Mixta están a 0: la tabla es la lista alfabética con "1.º" a "15.º", sin "Empate"; cuando Rocainómanas registra 10 pts, pasa a "1.º" y el resto, a 0, va de "2.º" a "15.º" en orden alfabético (RF2, D21).
- Rocainómanas 30, Croquis 30 y el resto a 0: "1.º Croquis · Empate", "1.º Rocainómanas · Empate" y, a 0, "3.º", "4.º"… sin "Empate" (RF2, D21).
- Equipos a 0 llamados "Ñandú", "Nube" y "ánima": orden "ánima", "Nube", "Ñandú" (sin tildes ni mayúsculas, "ñ" detrás de "n"); dos equipos llamados "Croquis" y "croquis " a 0: primero el de id menor (RF2, D32).
- "Os do Morrazo" no tiene a nadie dentro: aparece con su posición, "0 pts", "Sen ninguén dentro" en gris en "Integrantes" y sin "Ver ficha"; al pasar el ratón no se resalta, no responde al clic y el tabulador no se para en ella (RF1, RF9, D22, D36).
- "Desplome" solo tiene a Hugo dentro: "Integrantes" dice "Hugo" y la fila abre su ficha (RF9, D22).
- El organizador escribe "lucia" en el buscador: aparece Rocainómanas (Lucía) con "1.º" y la cabecera "Equipos (1 de 3)". Escribe "clara", que está en un equipo de Feminina: no aparece nada, porque se busca solo en la categoría elegida (RF8).
- Busca "zzz": cabecera "Equipos (0 de 3)" y "Ningún equipo coincide coa busca." (RF9).
- Masculina no tiene equipos todavía: "Aínda non hai ningún equipo nesta categoría." (RF9).
- "Bloque de iniciación" (individual) con una sola categoría: no hay selector; la tabla tiene "Pos.", "Persoas (12)", "Puntos" y "Ver ficha", sin "Integrantes"; Antón aparece con su nombre, la etiqueta gris "Pendente", su posición, "0 pts" y sin "Ver ficha"; su fila no se puede pulsar (RF7, RF9, D8, D16, D22, D36).
- Pasa el ratón por la fila de Rocainómanas: la fila cambia de fondo y el cursor es de enlace; con el tabulador llega a "Ver ficha" con foco visible y lo abre con Intro (RF9, RF20).

Directo:
- Marta marca el B5 al primer intento desde su móvil: en 3 segundos como máximo, Rocainómanas pasa de 61 a 71 pts en la clasificación del organizador sin recargar (RF15, RF16, D27).
- La monitora Uxía confirma la vía 4 de Gatas do Granito con 20 pts (de 36 a 56) y las pone por delante de As Xabarinas da Rocha (48): las filas se reordenan solas; si el organizador tenía "gat" en el buscador, sigue así, y si tenía el foco en "Ver ficha" de Gatas do Granito, el foco sigue en esa fila, ahora 2.ª (RF16, D17, D34).
- El organizador tiene abierta la ficha de Rocainómanas (71 pts) y Lucía corrige su B3 de "1.º" a "2.º" desde el móvil: la tarjeta del B3, el resumen de Lucía (28 → 26 pts) y los "Puntos totais" (71 → 69 pts) se actualizan solos, en la misma lectura (RF16, D9, D35).
- Marta, que tenía la bienvenida abierta, cambia su nombre a "Marta R." desde "Editar" en INSCRIPCION_ABIERTA: no hay canal (no está EN_CURSO). En EN_CURSO, el organizador cambia el nombre de Marta desde "Parellas": la clasificación, abierta en otro navegador, muestra "Marta R. · Lucía" en 3 segundos como máximo (D33).
- Iago entra con el código de su equipo durante la competición: su equipo deja de mostrar "Sen ninguén dentro" y aparece con "Iago" y "Ver ficha" (D33).
- Otro organizador elimina "Croquis" mientras está abierta su ficha: vuelve a la clasificación con el aviso de equipo no encontrado (RF19).
- Otro organizador pasa Rocainómanas de Mixta a Feminina con su ficha abierta: la etiqueta dice "Feminina" y la posición es la de Feminina; al volver, la clasificación sigue en Mixta, donde Rocainómanas ya no está (RF19; RF36 de la 005).
- Otro organizador elimina a Marta y a Lucía con la ficha de Rocainómanas abierta: el equipo se queda sin nadie dentro y el cliente vuelve a la clasificación con el aviso de equipo no encontrado; allí Rocainómanas aparece con "Sen ninguén dentro" y "0 pts" (RF19, D22).
- La wifi del rocódromo corta el canal: el cliente consulta cada 10 segundos, sin ningún aviso, y vuelve al directo cuando el canal se recupera (RF17, D27).
- El portátil se queda sin red: fallan el canal y la consulta periódica; aparece "Sen conexión. A clasificación pode non estar ao día." en gris encima de la tabla y el lector de pantalla lo anuncia una vez; al volver la red, la clasificación se actualiza y la línea desaparece sola (RF17, D25, D34).
- Con el canal caído y la consulta periódica funcionando, otro organizador pulsa "Finalizar": la siguiente consulta (como mucho 10 s después) trae FINALIZADA y el cliente pasa a "Clasificación final" y deja de consultar (RF18, D28).
- El organizador tiene abierta la edición de la V4 de Rocainómanas con marcas sin confirmar y Lucía registra otra cosa desde el móvil: la edición no cambia sola (no se pierden las marcas); al volver a la ficha se ve el estado actual (RF14, D23).
- La sesión del organizador cumple 12 horas con la clasificación abierta: el servidor cierra el canal y el cliente lleva a la pantalla de acceso (RF15, RF19, D26).
- Al abrir el canal, la petición lleva el token en la cabecera; una petición al canal con el token en la dirección y sin cabecera: NO_AUTENTICADO (RF15, D26).
- Un monitor o un participante intenta abrir el canal: NO_AUTORIZADO; sin credencial: NO_AUTENTICADO; otra organización: COMPETICION_NO_ENCONTRADA; "San Granito 2026" (FINALIZADA): RESULTADOS_CERRADOS (RF15, D30, D31).

Paso a FINALIZADA:
- Otro organizador pulsa "Finalizar" con la **clasificación** abierta en Feminina: llega el aviso; el título pasa a "Clasificación final · Feminina", con la misma categoría y búsqueda; el canal se cierra y no se consulta más (RF18, D31).
- Otro organizador pulsa "Finalizar" con la **ficha** de Rocainómanas abierta: la misma ficha pasa a solo lectura (las tarjetas dejan de resaltarse y de responder al clic) y el canal se cierra (RF13, RF18).
- Con la **edición** abierta, otro organizador finaliza: al marcar un nivel recibe RESULTADOS_CERRADOS, ve el aviso y llega a la "Clasificación final" (no a la ficha) (RF14, RF18, D29).

Ficha:
- Rocainómanas (Mixta, 1.º, 61 pts; Marta 33 pts, 4 de 10 bloques y 3 de 10 vías; Lucía 28 pts, 4 de 10 bloques y 3 de 10 vías): un único bloque arriba con "Rocainómanas", la etiqueta "Mixta", "Posición: 1.º", "Puntos totais 61 pts" y, dentro, "Marta · 33 pts · Bloques: 4 / 10 · Vías: 3 / 10" y "Lucía · 28 pts · Bloques: 4 / 10 · Vías: 3 / 10", sin alinearse con las columnas; debajo, "Bloques" (B1 a B10) y "Vías" (V1 a V10, sin saltarse ninguna) en dos columnas (RF11, RF12).
- B1: "Marta · 1.º intento · +10 pts" y "Lucía · 1.º intento · +10 pts"; B5: "Marta · Sen rexistrar" y "Lucía · Sen rexistrar"; V2 con "Sen zona" para Lucía: "Sen zona · +0 pts" en verde; "Zona 1" vale lo mismo en todas las vías y para las dos; ninguna vía dice "Top" (RF12).
- "Desplome" solo tiene a Hugo dentro: cada tarjeta tiene una sola fila, la de Hugo, y el resumen solo a Hugo (RF10, RF12).
- Lucía (individual, "Bloque de iniciación"): la cabecera dice "Lucía", la categoría, la posición, "Puntos totais" y "Bloques: 7 / 12 · Vías: 0 / 0" sin repetir sus puntos; las tarjetas solo muestran el nivel y la etiqueta, sin nombre; la columna "Vías" dice "Esta competición non ten vías" (RF11, RF12, D19).
- En EN_CURSO, el organizador pasa el ratón por la tarjeta del B3: toda la tarjeta se resalta; al pulsar, abre la edición del B3 de Rocainómanas (RF13).
- En FINALIZADA, la tarjeta del B3 no se resalta ni responde; con el tabulador no se llega a ella (RF13).
- Otro momento: Rocainómanas empatada a 48 con Gatas do Granito: "Posición: 2.º · Empate" (RF11).

Edición:
- El organizador abre el B3 de Rocainómanas: arriba "← Volver á ficha", el título "Rocainómanas · B3" bien visible, la ayuda en gris pequeño y una tarjeta por persona con "1.º", "2.º", "3.º+" y "Borrar resultado" como hoy (RF14).
- Marca "2.º" para Lucía, que tenía "1.º": se guarda; vuelve a la ficha y el B3 de Lucía dice "2.º intento +8 pts", Lucía 26 pts y el equipo 69 pts (RF14).
- Pulsa otra vez "2.º" de Lucía: no se borra nada (RF32 de la 005); para borrar, "Borrar resultado" con confirmación (RF14).
- La V4 de Rocainómanas: la pantalla de registro de vía del monitor con "Non intentada" y la confirmación final, con el título y la ayuda nuevos (RF14).
- Mientras el organizador edita el B3, Lucía cambia el B3 desde su móvil y luego el organizador marca "3.º+": vale el último, "3.º+" (D9; RF13 de la 005).

Direcciones y pestaña por defecto:
- El organizador está en la edición del B3 de Rocainómanas y pulsa "Atrás" en el navegador: vuelve a la ficha; otra vez "Atrás": a la clasificación (RF24).
- Recarga la página con la ficha de Rocainómanas abierta: sigue en esa ficha. Recarga en la clasificación con Masculina elegida y "gat" en el buscador: vuelve a la clasificación en Mixta (la primera) y sin búsqueda (RF24, D17).
- Abre un enlace guardado a la edición del B3 con la competición ya FINALIZADA: llega a la "Clasificación final", sin aviso; "Atrás" no vuelve a la dirección de la edición (RF24, D37).
- Abre un enlace guardado a la ficha de "Croquis", ya eliminado: llega a la clasificación con el aviso de equipo no encontrado; a la edición del B17 (hay 10 bloques): clasificación con el aviso de prueba no encontrada (RF24, D37).
- Pulsa "Finalizar": tras confirmar, la competición se abre en "Resultados" con la "Clasificación final"; al entrar otro día en "San Granito 2027" (FINALIZADA), también se abre en "Resultados" (RF6, D24).

Servidor:
- "San Granito 2027" en INSCRIPCION_ABIERTA: pedir la clasificación da RESULTADOS_CERRADOS (RF5).
- En FINALIZADA: la clasificación y la ficha se leen y traen el estado FINALIZADA; registrar o abrir la edición de una prueba da RESULTADOS_CERRADOS (RF5, D28).
- Un registro de Marta llega mientras se calcula la clasificación o la ficha: la respuesta lo incluye entero o no lo incluye, y la posición, los totales y las tarjetas cuadran entre sí (RF4, D35).
- Un registro en "San Granito 2027" no genera aviso en los canales abiertos de otra competición ni de otra organización (RF15).

## Fuera de alcance

- Posición del participante en su pantalla "Puntos" ("4.º en mixta") y cualquier directo en las pantallas del participante y del monitor: spec 010.
- Pantalla pública (`bocetos/pantallas/PantallaPublica.png`, Figura 7) y ocultar la clasificación (`clasificacion_oculta`, Figura 6): spec 010 o posterior.
- Criterio de desempate y registrar en la aplicación quién gana un desempate (pendiente de Bonobo; D7).
- Clasificación general mezclando categorías (D15).
- Exportar la clasificación final (PDF u hoja de cálculo; memoria 7) e imprimirla.
- Panel en directo del organizador con colas y registro de cambios (Figura 6; fase 2), e historial de quién cambió cada resultado (HISTORIAL, fase 2).
- Cambiar los botones de nivel, "Borrar resultado", "Non intentada" o la confirmación del registro de vía (D18), y las pantallas del monitor y del participante.
- Directo en la pantalla de edición (D23) y en otras pestañas del organizador ("Parellas", "Vías e monitores").
- Revocar tokens (RF12 de la 001): el canal se cierra al caducar la sesión, no antes.
- Editar resultados en FINALIZADA.
- Guardar puntos o posiciones en la base de datos.

## Criterios de aceptación

- El servidor calcula la clasificación de cada categoría con todos sus equipos (también sin resultados o sin nadie, a 0), ordenada por puntos, con posiciones compartidas y marca de empate solo con puntos iguales mayores que 0 ("2.º", "2.º", "4.º"), los equipos a 0 detrás con posiciones consecutivas y sin empate, y orden alfabético determinista entre equipos con los mismos puntos (sin mayúsculas ni tildes, "ñ" tras "n", id como último criterio), sin guardar puntos (RF1 a RF4, D21, D32).
- La clasificación y la ficha traen el estado de la competición, el id de cada equipo y el indicador de "sin nadie dentro", y se calculan con una lectura coherente (RF3, RF4, RF10, D28, D35, D36).
- La clasificación y la ficha se leen en EN_CURSO y FINALIZADA; en BORRADOR e INSCRIPCION_ABIERTA, RESULTADOS_CERRADOS; las escrituras y la edición, solo en EN_CURSO (RF5).
- La pestaña "Resultados" abre la clasificación con el selector de categorías (la primera por defecto, sin "Todas", oculto con una sola), el buscador por equipo o persona dentro de la categoría, la tabla Pos. · Equipos (N) · Integrantes · Puntos · "Ver ficha" (sin título "ACCIÓNS"), "Empate" en los empatados y los mensajes de categoría vacía y sin coincidencias; los equipos sin nadie dentro con "Sen ninguén dentro" y sin poder pulsarse; en individual, sin "Integrantes", con "Persoas (N)" y la etiqueta "Pendente" (RF6 a RF9, D22, D36).
- Cada nivel de "Resultados" tiene su dirección ("Atrás" y recargar funcionan; direcciones no válidas llevan a la clasificación con el aviso que corresponda y sin dejar la dirección no válida en el historial) y en FINALIZADA "Resultados" es la pestaña por defecto, también tras "Finalizar" (RF6, RF24, D37).
- La ficha muestra un único bloque de cabecera (nombre, categoría, posición, "Puntos totais" y el resumen por persona, que no se alinea con las columnas) y debajo Bloques y Vías en dos columnas, con todas las pruebas, una tarjeta por prueba y una fila por persona: nivel + "+N pts" o "Sen rexistrar"; sin "Top" en vías (RF10 a RF12).
- En EN_CURSO, toda la tarjeta de una prueba abre su edición, con efecto de ratón y teclado; en FINALIZADA, no (RF13).
- La edición conserva su funcionamiento (el nivel marcado no borra; "Borrar resultado" con confirmación; registro de vía del monitor) con "← Volver á ficha", título visible y ayuda en gris pequeño; no se actualiza en directo; RESULTADOS_CERRADOS lleva siempre a la "Clasificación final" (RF14, D23, D29).
- El canal en directo se abre con la cabecera `Authorization` (nunca con el token en la dirección ni con `EventSource`), solo para organizadores de la organización y solo en EN_CURSO; se cierra al caducar la sesión y al pasar a FINALIZADA (RF15, D26, D30, D31).
- La clasificación y la ficha se actualizan solas en 3 segundos como máximo ante cualquier cambio de D33, conservando categoría, búsqueda, ficha, desplazamiento y foco, sin anuncios al lector de pantalla; sin canal, consultan cada 10 segundos; si fallan los dos, se ve la línea "Sen conexión…" (anunciada como estado), que desaparece al recuperarla; al detectar FINALIZADA (aviso, lectura o edición), pasan a la clasificación final y dejan de escuchar y consultar (RF16 a RF19, D27, D28, D34).
- Las vistas siguen el estilo del participante adaptado a escritorio (más densas, hover y foco visibles; valores en el plan) y se usan sin desplazamiento horizontal desde 1280 px; los puntos vienen del servidor con "pts" (RF20 a RF22, D38).
- Los textos nuevos de RF23 están en el catálogo, en gallego y sin palabras de equipo en individual (RF23).
- Comprobado a mano en el navegador del ordenador: aspecto como en los bocetos salvo las diferencias que no valen (ver "Contexto": tarjetas juntas B2/B3 y V2/V3, personas repetidas, resumen en dos tarjetas alineadas con las columnas, V6/V7/V9 que faltan, "Zona 1" con dos puntuaciones, "Top" en vía, cabecera "ACCIÓNS", título dentro de la tarjeta con guion, "4 - Finalizado"); hover y foco con teclado; el directo con dos navegadores (uno registra como participante, el otro mira la clasificación), midiendo que la vista cambia en 3 segundos como máximo; y la consulta cada 10 segundos cortando el canal.
- Los tests automáticos del servidor (JUnit) cubren al menos:
  - cálculo de la clasificación por categoría: equipos sin resultados y sin nadie a 0 con su indicador, "Sen zona" a 0, varios niveles; posiciones con empates ("2.º, 2.º, 4.º"); equipos a 0 con posiciones consecutivas y sin empate (todos a 0; uno con puntos y el resto a 0; empate con puntos más equipos a 0); orden alfabético con mayúsculas, tildes, "ñ" y nombres iguales (desempate por id); categorías vacías y orden de categorías; estado de la competición en la respuesta;
  - ficha ampliada (estado, categoría, posición, empate, totales, hechos N/M por persona) y coherente con la clasificación;
  - estados: lecturas en EN_CURSO y FINALIZADA, RESULTADOS_CERRADOS en BORRADOR e INSCRIPCION_ABIERTA; edición y escrituras solo en EN_CURSO;
  - credenciales y orden de errores (D30) en la clasificación, la ficha y el canal: sin credencial y token caducado (NO_AUTENTICADO), monitor y sesión de participante (NO_AUTORIZADO), otra organización (COMPETICION_NO_ENCONTRADA), estado (RESULTADOS_CERRADOS), equipo o prueba inexistentes;
  - canal: que solo se abre con la cabecera (el token en la dirección no vale), solo en EN_CURSO; que se cierra al caducar la sesión y al pasar a FINALIZADA (tras enviar el aviso); que generan aviso un registro, una corrección, un borrado, la entrada de un participante, un cambio de nombre de un participante o de un equipo, un cambio de categoría de un equipo y la eliminación de un participante o un equipo; y que el aviso llega a los organizadores de esa competición y no a los de otra competición u organización.
- Los tests automáticos del cliente cubren al menos:
  - selector (primera categoría por defecto, sin "Todas", oculto con una), buscador (equipo y persona, sin tildes, solo en la categoría, contador "N de M", sin coincidencias), tabla en parejas e individual (etiqueta "Pendente"), "Empate" y su ausencia en los equipos a 0, fila y "Ver ficha" abren la ficha, fila sin nadie dentro con "Sen ninguén dentro", sin "Ver ficha" y sin clic;
  - direcciones de cada nivel, "Atrás", recarga, direcciones no válidas (equipo, prueba, edición en FINALIZADA) con su aviso y sustitución del historial; pestaña por defecto en FINALIZADA y tras "Finalizar";
  - ficha (cabecera, resumen por persona, todas las pruebas, tarjetas con nivel + "+N pts" o "Sen rexistrar", "+0 pts" verde, individual sin nombres); clic en tarjeta abre la edición en EN_CURSO y no en FINALIZADA;
  - edición con "← Volver á ficha", sin cambios al recibir un aviso, y RESULTADOS_CERRADOS que lleva a la "Clasificación final";
  - canal abierto con la cabecera `Authorization` (sin token en la dirección); actualización al recibir un aviso conservando categoría, búsqueda y foco en el mismo equipo (o en el contenedor si desaparece), sin anuncio al lector; paso a consulta cada 10 segundos sin canal y vuelta al canal; línea "Sen conexión…" con `role="status"` solo cuando fallan los dos y que desaparece al recuperarse; paso a "Clasificación final" al recibir el aviso, al leer FINALIZADA en una consulta periódica y desde la ficha (solo lectura); sin canal ni consultas en FINALIZADA; cierre del canal por sesión caducada (pantalla de acceso); equipo eliminado con la ficha abierta; COMPETICION_NO_ENCONTRADA (vuelta a la lista).

### Requisitos de specs anteriores que cambian

Las specs anteriores no se editan; esta spec deja anotado qué sustituye:

**Spec 005**
- **RF10** (consultar resultados solo en EN_CURSO): el organizador puede leer la clasificación y la ficha también en FINALIZADA (RF5). Registrar, corregir, borrar y la edición de una prueba siguen solo en EN_CURSO.
- **RF32** (apartado "Resultados": buscador → ficha → edición): el buscador se sustituye por la clasificación con su buscador (RF6 a RF9); la ficha pasa al diseño nuevo con cabecera, resumen y tarjetas (RF10 a RF12); la edición se mantiene con ajustes de estilo (RF14). La ficha sigue mostrando solo a los integrantes que han entrado.
- **RF30** (reacciones del organizador): PARTICIPANTE_NO_ENCONTRADO y RESULTADO_NO_ENCONTRADO recargan la ficha como hasta ahora; RESULTADOS_CERRADOS ya no lleva a otra pestaña: lleva siempre a la "Clasificación final" en "Resultados" (RF14, RF18, D29).
- **RF33** (orden de errores): se amplía con la clasificación, la ficha ampliada y el canal en directo, con las mismas reglas de credenciales (D30; ver "Códigos de error").
- **Fuera de alcance de la 005** ("clasificación por categoría, difusión en directo, desempate"): la clasificación por categoría y el directo del organizador pasan a esta spec; el desempate sigue fuera.

**Spec 006**
- **RF2** (FINALIZADA sin pestaña "Resultados"): en FINALIZADA hay pestañas "Datos básicos · Vías e monitores · Parellas · Resultados" (RF6).
- **RF3 y RF5** (pestaña por defecto en FINALIZADA y tras "Finalizar": "Datos básicos"): pasa a ser "Resultados" (RF6, D24).
- **RF4** (una dirección por pestaña): "Resultados" tiene además una dirección por nivel (clasificación, ficha, edición), con su propio tratamiento de direcciones no válidas (RF24, D24, D37).
- **RF6** (RESULTADOS_CERRADOS desde "Resultados" lleva a la pestaña por defecto de FINALIZADA): ahora la pestaña existe y se queda en ella, en la "Clasificación final" (RF18, D29).
- **RF16** ("Resultados" sin nada de clasificación): sustituida por esta spec.
- **RF17** (44 px en el móvil): no se aplica a las vistas de "Resultados", pensadas para el ordenador con ratón (RF20, RF22; D12, D38). Sí sigue para la cabecera, las pestañas y el botón de estado.

**Spec 008**
- **RF12 y D40** (ficha del organizador con "Marta: 1.º intento · 10 pts"): sustituidas por las tarjetas de RF12 (nivel en gris + "+10 pts" en verde o "Sen rexistrar").

**No cambian:** las reglas de registro, corrección y borrado (RF13, RF14 de la 005), la pantalla de registro de vía y los botones de nivel (RF13 de la 008), las pantallas del participante y del monitor (que no tienen directo), la lista de parejas, la duración y la no revocación de los tokens (RF12 de la 001) y los códigos de error existentes.

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que revisar (`memoria2.md`):
- **6.4, punto de la clasificación** ("cada resultado envíase ao servidor, que recalcula a clasificación por categoría e a difunde de inmediato a todos os móbiles e á pantalla pública"): de momento la difusión llega al organizador; móviles y pantalla pública, en la 010. Añadir que los empates con puntos comparten posición, que los equipos a 0 van detrás en orden alfabético y que el desempate lo decide la organización fuera de la aplicación.
- **6.2, comunicación en directo**: el directo se implementa con SSE leído con la cabecera de autorización (sin el token en la dirección) y consulta periódica cada 10 segundos de reserva; los avisos solo llegan a los organizadores de la competición; plazo de 3 segundos.
- **6.5, figuras**: valorar una figura con la clasificación del organizador y la ficha del equipo (bocetos de esta carpeta, con las diferencias anotadas), si cabe en el límite de páginas.
- **6.6, casos de prueba**: "Clasificación en directo" (hoy con la pantalla pública, "en poucos segundos") puede probarse ya con la vista del organizador y con un plazo medible (3 s); valorar "Empate na clasificación" (2.º, 2.º, 4.º) y "Canle en directo sen sesión" (NO_AUTENTICADO).
- **Ao premer "Finalizar"**: la clasificación final queda disponible en la pestaña "Resultados", que pasa a ser la de por defecto.

### Códigos de error

No hay códigos nuevos. Se usan los existentes:

| Código | Cuándo | RF |
| --- | --- | --- |
| NO_AUTENTICADO (001) | Sin credencial, con un token no válido o caducado, o con el token solo en la dirección, en la clasificación, la ficha, la edición o el canal | RF5, RF15, D26, D30 |
| NO_AUTORIZADO (001) | Token de monitor o sesión de participante en la clasificación, la ficha, la edición o el canal | RF5, RF15, D30 |
| COMPETICION_NO_ENCONTRADA (001) | Competición inexistente o de otra organización, también en el canal | RF5, RF15, RF19 |
| RESULTADOS_CERRADOS (005) | Leer la clasificación o la ficha en BORRADOR o INSCRIPCION_ABIERTA; abrir el canal fuera de EN_CURSO (también en FINALIZADA); abrir la edición, registrar o borrar fuera de EN_CURSO | RF5, RF14, RF15, RF18, D29, D31 |
| PRUEBA_NO_ENCONTRADA (005) | Edición, registro o borrado de una prueba que no existe o es de otra competición (también por una dirección guardada) | RF14, RF24 |
| EQUIPO_NO_ENCONTRADO (005) | Ficha o edición de un equipo que no existe, es de otra competición o no tiene a nadie dentro (D22) | RF10, RF19, RF24 |
| PARTICIPANTE_NO_ENCONTRADO (002) | Registro o borrado en la edición de un participante que ya no existe (RF30 de la 005: recarga la ficha) | RF14 |
| RESULTADO_NO_ENCONTRADO (005) | Borrado en la edición de un resultado que ya no existe (recarga la ficha) | RF14 |

Orden de errores (D30; amplía RF33 de la 005). Una sesión de participante en cualquiera de estas operaciones da NO_AUTORIZADO; SESION_NO_VALIDA no se usa en ellas.
- Clasificación y canal en directo: NO_AUTENTICADO → NO_AUTORIZADO → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS.
- Ficha: NO_AUTENTICADO → NO_AUTORIZADO → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → EQUIPO_NO_ENCONTRADO.
- Edición (lectura de la prueba para un equipo): NO_AUTENTICADO → NO_AUTORIZADO → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → EQUIPO_NO_ENCONTRADO.
- Registro y borrado del organizador: sin cambios (RF33 de la 005): NO_AUTENTICADO → NO_AUTORIZADO → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → PARTICIPANTE_NO_ENCONTRADO → NIVEL_NO_VALIDO o RESULTADO_NO_ENCONTRADO.
- Con el canal ya abierto, la caducidad de la sesión y el paso a FINALIZADA no devuelven un código: el servidor cierra el canal (tras el aviso, en el segundo caso) y el cliente reacciona según RF18 y RF19.

## Preguntas de la v1

Todas respondidas por Jorge (19/11/2026): P1 → D21 (cambia la propuesta), P2 → D22, P3 → D23, P4 → D24, P5 → D25 (propuestas aceptadas). La revisión QA no deja preguntas: D26 a D38; las dos dudas surgidas al aplicarla (etiqueta "Pendente" visible en individual y aviso de cambios que no se ven) quedaron cerradas por Jorge el 19/11/2026 en D36 y D33. No queda ninguna abierta.

Registro:
- **P1 (empates a 0 puntos):** propuesta del planner ("—" sin posición) descartada; ver D21.
- **P2 (equipo sin nadie dentro e inscripción "Pendente"):** propuesta aceptada; ver D22.
- **P3 (directo en la edición):** propuesta aceptada (sin directo); ver D23.
- **P4 (direcciones y pestaña por defecto):** propuesta aceptada; ver D24.
- **P5 (aviso de falta de conexión):** propuesta aceptada; ver D25.
