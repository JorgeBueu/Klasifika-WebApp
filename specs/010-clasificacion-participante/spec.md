# 010 - Clasificación do participante e ocultar a clasificación

Estado: aprobada

## Versiones

- **v1** (23/11/2026): borrador. Parte de las decisiones de Jorge del 23/11/2026 (D1 a D17), tomadas antes de redactar la spec, y del boceto `bocetos/pantallas/ClasificacionMovil.png` (Figura 2 de la memoria) para el contenido y la barra inferior. Los criterios del planner (D18 a D27) y las preguntas abiertas (P1 a P7) quedaron pendientes de Jorge.
- **v2** (23/11/2026): Jorge responde P1 a P7, que pasan a D28 a D34 (interruptor tipo *toggle*; publicar en FINALIZADA es definitivo; canal del participante en FINALIZADA para avisar de la publicación; PIN sin cambios en los 15 días; "Empate"; texto informativo de la inscripción ya en la 010; plazo hasta el final del día 15 en hora de España). Nuevos criterios del planner D35 a D39, pendientes de Jorge, y una pregunta nueva (P8). Los criterios D18 a D27 siguen pendientes.
- **v3** (23/11/2026): Jorge acepta la propuesta de P8, que pasa a D40 (línea gris bajo la casilla de "Finalizar" que cambia con ella; RF25, RF29), y acepta todos los criterios del planner (D18 a D27 y D35 a D39). No quedan preguntas abiertas.
- **v4** (23/11/2026): revisión QA de la v3 (QA1 a QA21). Jorge acepta todas las respuestas propuestas, que pasan a D41 a D61 (una por QA). Cambian RF3, RF4, RF8, RF11 a RF13, RF17 a RF19, RF22, RF24 a RF26, RF29 a RF31 y se añaden RF32 (direcciones de "Clasificación") y RF33 (agrupación de avisos). El código CLASIFICACION_PUBLICADA de D35 se sustituye por COMPETICION_FINALIZADA (D62). Nuevos criterios del planner D62 a D69, pendientes de Jorge, y una pregunta nueva (P9).
- **v5** (23/11/2026): Jorge acepta la propuesta de P9, que pasa a D70 (la clasificación del participante se calcula sin las inscripciones "Pendente" antes de dar las posiciones, sin huecos; cambian RF4, RF8, un caso límite, los criterios de aceptación y "Cambios sobre specs anteriores"), y acepta todos los criterios del planner D62 a D69 (incluido COMPETICION_FINALIZADA en lugar de CLASIFICACION_PUBLICADA). No quedan preguntas abiertas.
- **Aprobada** (23/11/2026): Jorge aprueba la v5.
- **v6** (23/11/2026): tras revisar la 009, Jorge añade D71 (al abrirse o reabrirse el canal, una relectura completa con el retardo de RF33). Cambian RF15 y un caso límite.

## Contexto

Con las specs 008 y 009 (ya fusionadas en `develop`):
- el participante, en EN_CURSO, tiene "Bloques · Vías · Puntos" como control segmentado (D47 de la 008), sin posición ni clasificación y sin nada en directo (RF42 de la 002, RF19 de la 005);
- en FINALIZADA su sesión deja de valer (SESION_FINALIZADA, RF20 y RF29 de la 002) y ve la pantalla de competición rematada (RF9 de la 008); los códigos dan ENTRADA_CERRADA (RF19 de la 002);
- el organizador ya ve la clasificación en directo y la final en "Resultados" (009), con un canal en directo **solo para organizadores** (RF15 de la 009);
- `COMPETICION.clasificacion_oculta` existe en la base de datos (V1, valor por defecto falso) y llega en los datos de la competición del organizador, pero nada la cambia ni la usa (D14 de la 009). `COMPETICION.fecha_fin` se rellena al pasar a FINALIZADA.

Esta spec hace dos cosas (D1):
1. **Clasificación del participante**: una pestaña nueva "Clasificación" en el móvil, con todas las categorías, la fila propia resaltada y actualización en directo de todas las pestañas; y acceso de solo lectura durante 15 días tras finalizar (hasta el final del día 15, D34).
2. **Ocultar la clasificación**: cada rocódromo decide si su clasificación se ve en directo siempre, nunca hasta anunciarla por megafonía, o a mano. Un único interruptor del organizador que afecta a lo que ven los participantes (y, en la 011, el público y la pantalla). Una vez finalizada la competición, la clasificación solo se puede **publicar**, y publicarla es definitivo (D29).

Ejemplo del San Granito (Rocainómanas en Mixta, con Marta y Lucía, como en la 008 y la 009): el día de la prueba, Marta abre la aplicación y va a "Bloques" como siempre; abajo ve la barra "Bloques · Vías · Puntos · Clasificación". Pulsa "Clasificación": se abre en Mixta, su categoría, con "1.º Rocainómanas · 61 pts" resaltada y "Vós" debajo del nombre; "2.º As Xabarinas da Rocha · 48 pts"… Cambia a Feminina para ver cómo van sus amigas. Lucía encadena el B5 desde su móvil y, sin que Marta haga nada, Rocainómanas pasa a 71 pts en su clasificación y en su pestaña "Puntos". A las 20:00, Bonobo decide ocultar la clasificación para la entrega de premios: el organizador apaga el interruptor "Mostrar clasificación" en "Resultados" (al lado pasa a poner "Oculta") y Marta ve "A organización ocultou a clasificación". Al pulsar "Finalizar" a las 21:00, la casilla "Ocultar a clasificación ata publicala" ya aparece marcada; tras finalizar, Marta ve "A clasificación final publicarase na entrega de premios" y el organizador ve en "Resultados" el aviso "A clasificación final aínda non está publicada" con el botón "Publicar clasificación". En la entrega de premios, el organizador pulsa "Publicar clasificación" y confirma; el móvil de Marta, que tenía "Clasificación" abierta, muestra la clasificación final sin recargar, y en "Resultados" queda el texto "Clasificación publicada". Al día siguiente, Marta, que cambió de móvil, entra con el código de Rocainómanas, "Xa estou no equipo", su nombre y su PIN, y consulta la clasificación final y sus puntos. Como se finalizó el 12/06/2027, el acceso vale hasta el 27/06/2027 a las 23:59:59; desde el 28/06, su sesión ya no vale y ve la pantalla de competición rematada.

Los puntos de los ejemplos (10, 8 y 5 en los bloques; 5, 10, 20… en las vías) son ilustrativos: siempre salen de PUNTUACION. Del boceto `ClasificacionMovil.png` se toman el contenido (selector de categorías, lista de posición, nombre y puntos, fila propia resaltada con "Vós") y la barra inferior de iconos con texto debajo; **no** se toman (D2, D5):
- la cabecera verde con "Clasificación" y "● En directo": se usa la cabecera del participante de la 008 (nombre en grande + etiqueta del equipo, RF8 de la 008);
- "N probas feitas" bajo el nombre (D5);
- los números sin "pts" ("186"): llevan "pts" como en la 008 ("186 pts");
- "Vías e cola" con tres pestañas: son cuatro ("Bloques · Vías · Puntos · Clasificación"); la cola es de la fase 2;
- los colores que choquen con la paleta de la 008 (la fila propia usa el naranja de acento que ya existe, D46 de la 008).

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 009):
- Los puntos **no se guardan**: se calculan desde PUNTUACION; el servidor calcula puntos y posiciones, el cliente no (RF12 de la 005, RF21 de la 009).
- Cálculo, orden, empates y equipos a 0 de la clasificación: los de la 009 sin cambios (RF1 a RF4, D7, D21, D32 de la 009).
- Directo con Server-Sent Events y consulta periódica como plan B (memoria 6.2); el canal se lee con la credencial en la cabecera, nunca en la dirección ni con `EventSource` (D26 de la 009). Los avisos no llevan datos: el cliente vuelve a leer con la API normal, que comprueba los permisos.
- La competición avanza BORRADOR → INSCRIPCION_ABIERTA → EN_CURSO → FINALIZADA sin retroceder (RF19 de la 001); la configuración se bloquea al pasar a EN_CURSO (RF34 de la 001), con la **excepción explícita** del interruptor de esta spec (D11).
- Los resultados solo se registran, corrigen y borran en EN_CURSO (RF10 de la 005).
- La sesión del participante: una sola por participante; solo deja de valer en los casos de RF20 de la 002 (con el cambio de esta spec para FINALIZADA). El participante solo accede a los datos de su equipo y competición (RF21 de la 002), y desde esta spec también a la clasificación pública de su competición (RF4).
- En individual no se habla de equipos, parejas ni integrantes (RF9 de la 004).
- Elementos táctiles de al menos 44 px y sin desplazamiento horizontal en 375 px (memoria 6.5; RF15 de la 008). Textos en gallego desde el catálogo (RF37 de la 001), con formas neutras.
- El desempate sigue pendiente de Bonobo: esta spec no inventa ningún criterio.

Tablas afectadas: **ninguna nueva**. COMPETICION: se empieza a usar `clasificacion_oculta` (ya existe) y `fecha_fin` (ya existe) para el periodo de 15 días. No hay columnas nuevas (D10). "Publicada" no es un dato nuevo: en FINALIZADA, visible = publicada (D29).

**Qué ofrece hoy el servidor (comprobado en el código):**
- La clasificación por categoría (`/api/competiciones/{id}/resultados/clasificacion`) y su canal (`…/resultados/directo`) son solo del organizador.
- Las operaciones del participante (`/api/participante/**`) llevan su sesión en la cabecera `Authorization`; en FINALIZADA responden SESION_FINALIZADA (antes que RESULTADOS_CERRADOS).
- La consulta del código, "Unirme ao equipo" y "Xa estou no equipo" responden ENTRADA_CERRADA en FINALIZADA.
- `clasificacion_oculta` se devuelve en el detalle de la competición, pero ninguna operación la cambia.

Por eso **el servidor cambia**: lectura de la clasificación para el participante que respeta "ocultar" (RF4, RF5), canal en directo del participante en EN_CURSO y, para la publicación, en el periodo de solo lectura (RF13 a RF16, RF30, RF33), periodo de 15 días de solo lectura y reentrada (RF17 a RF21), y el interruptor, la operación "Publicar clasificación", la casilla de "Finalizar" y el rechazo del interruptor en FINALIZADA (RF22 a RF26).

### Decisiones tomadas

Decisiones de Jorge (23/11/2026), ya cerradas:
- D1 (alcance): la 010 es la clasificación del participante y ocultar la clasificación. La pantalla pública y la clasificación para invitados (sin sesión) son la **011**; la 010 deja el interruptor listo para que la 011 lo use.
- D2 (navegación): una **barra inferior** con 4 iconos y el texto debajo: "Bloques · Vías · Puntos · Clasificación", como en el boceto. **Sustituye** al control segmentado de la 008 (D47 de la 008).
- D3 (categorías): la pestaña "Clasificación" muestra todas las categorías con un selector; por defecto, la del participante, con su fila resaltada y "Vós" ("Ti" en individual).
- D4 (estilo): el del participante de la 008 (tarjetas, etiquetas "pts", cabecera con el nombre en grande + etiqueta del equipo, paleta); para el organizador, el de la 009. Del boceto, el contenido y la barra inferior, no la cabecera ni los colores que choquen con la 008.
- D5 (contenido de cada fila): solo posición, nombre y puntos. Sin "N probas feitas". (La etiqueta "Empate" forma parte de la posición: D32.)
- D6 (empates y equipos a 0): las reglas de la 009 sin cambios.
- D7 (FINALIZADA, 15 días): la sesión sigue valiendo **solo para leer** durante 15 días desde `COMPETICION.fecha_fin` (cómo se cuentan: D34); después, SESION_FINALIZADA como ahora.
  - D7a: en ese periodo, solo "Clasificación" y "Puntos", con la marca "Finalizada"; sin "Bloques" ni "Vías".
  - D7b: entra quien ya tenga sesión y también quien no, con "Xa estou no equipo" (código + nombre + PIN); el código vuelve a mostrar los integrantes. "Unirme ao equipo" sigue cerrado. Cambia RF19 de la 002 (ENTRADA_CERRADA) en ese periodo.
  - D7c: el borrado de los datos personales a los 15 días sigue fuera de alcance.
- D8 (posición): la posición solo se ve en "Clasificación"; "Puntos" no la muestra, así ocultar no toca "Puntos".
- D9 (directo): cualquier cambio del equipo (de la compañera, de un monitor, una corrección del organizador) refresca la pestaña abierta ("Bloques", "Vías", "Puntos") sin pisar una pulsación en curso; "Clasificación" se actualiza con cualquier cambio de la competición. Las pantallas del monitor no cambian.
- D10 (interruptor): un único interruptor "Mostrar clasificación" sobre `COMPETICION.clasificacion_oculta`, sin columnas nuevas, utilizable en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO; en FINALIZADA solo se puede publicar (D29). Afecta a los participantes (y en la 011 al público y a la pantalla); el organizador lo ve todo siempre.
- D11 (no es configuración): el interruptor **no cuenta como configuración**: es una excepción explícita a "la configuración se bloquea al pasar a EN_CURSO".
- D12 ("Finalizar"): el diálogo de "Finalizar" lleva la casilla "Ocultar a clasificación ata publicala", marcada o no según el estado del interruptor. "Publicar" = volver a mostrarla, de forma definitiva (D29).
- D13 (aviso al organizador): en FINALIZADA y oculta, aviso fijo en "Resultados": "A clasificación final aínda non está publicada".
- D14 (textos mientras está oculta): en EN_CURSO, "A organización ocultou a clasificación"; en FINALIZADA, "A clasificación final publicarase na entrega de premios". "Puntos" no cambia.
- D15 (canal del participante): solo lleva datos que el participante ya puede ver: la clasificación pública (posición, nombre del equipo y puntos) y los de su propio equipo.
- D16 (textos): textos visibles en gallego, desde el catálogo.
- D17 (spec 011, contexto): la 011 usará el mismo interruptor y los mismos textos de ocultar (en grande en la pantalla).

Respuestas de Jorge a las preguntas de la v1 (23/11/2026), ya cerradas:
- D28 (P1, dónde y cómo es el interruptor): es un **interruptor (*toggle*)**, no un botón: "Mostrar clasificación", encendido = visible, con el estado en texto al lado ("Visible" / "Oculta") para no depender solo del color. Efecto inmediato, sin confirmación (se puede deshacer). Está en "Resultados" en EN_CURSO y en "Datos básicos", fuera del formulario de configuración, en ~~BORRADOR e~~ INSCRIPCION_ABIERTA. (v4: en BORRADOR no hay "Datos básicos", sino el asistente; el interruptor va en una tarjeta propia arriba del paso 1, D42.)
- D29 (P2, publicar en FINALIZADA): en FINALIZADA **el interruptor desaparece**. Si la clasificación está oculta: aviso fijo "A clasificación final aínda non está publicada" con el botón "Publicar clasificación". Publicar es **definitivo** y pide confirmación (estilo RF39 de la 001). Después queda el texto "Clasificación publicada", sin control. Si se finalizó con la casilla sin marcar, queda directamente publicada (también definitivo). En FINALIZADA solo se permite pasar de oculta a visible; el servidor rechaza ocultar.
- D30 (P3, directo en FINALIZADA): el canal del participante sigue abierto en el periodo de solo lectura, solo para avisar de la publicación, con la consulta cada 10 s como plan B.
- D31 (P4, PIN en los 15 días): "Restablecer PIN" sigue cerrado en FINALIZADA (RF40 de la 002 sin cambios); un PIN temporal pendiente funciona como siempre en "Xa estou no equipo" (RF38 de la 002). Quien tenga un bloqueo definitivo u olvidó el PIN no puede volver a entrar en ese periodo.
- D32 (P5, "Empate"): la etiqueta "Empate" aparece junto a la posición en la clasificación del participante, como en la 009.
- D33 (P6, privacidad): el texto informativo de "Unirme ao equipo" (RF18 de la 002) cambia **ya en la 010**: añade que el nombre del equipo (en individual, el de la persona) y sus puntos se muestran en la clasificación al resto de participantes. La 011 lo ampliará al público.
- D34 (P7, cómo se cuentan los 15 días): **hasta el final del día**: el acceso vale hasta las 23:59:59 (hora de España, zona Europe/Madrid) del día que resulta de sumar 15 días a la fecha local (Europe/Madrid) de `fecha_fin`. Ejemplo: finalizada el 12/06/2027 a las 21:00 → vale hasta el 27/06/2027 a las 23:59:59.

Respuesta de Jorge a la pregunta de la v2 (23/11/2026), ya cerrada:
- D40 (P8, aviso en el diálogo de "Finalizar"): debajo de la casilla "Ocultar a clasificación ata publicala", una línea en gris que cambia con ella: sin marcar, "A clasificación final quedará publicada e non se poderá volver ocultar."; marcada, "Poderás publicala despois desde «Resultados»." (RF25).

Criterios del planner, aceptados por Jorge (23/11/2026):
- D18 (cuándo hay "Clasificación"): la pestaña existe en EN_CURSO y en el periodo de 15 días de FINALIZADA, igual que la clasificación del organizador (RF5 de la 009). En INSCRIPCION_ABIERTA el participante sigue en la bienvenida, sin barra inferior.
- D19 (plazos del directo): los de la 009 (D27): como máximo 3 segundos desde que el servidor confirma un cambio hasta que cambia la vista; sin canal, consulta cada 10 segundos.
- D20 (sin conexión): como D25 de la 009: solo si fallan a la vez el canal y la consulta periódica, una línea gris pequeña "Sen conexión. A clasificación pode non estar ao día." (región de estado) en "Clasificación"; en "Bloques", "Vías" y "Puntos", "Sen conexión. Os datos poden non estar ao día.". Mientras funciona alguno, nada.
- D21 (ocultar también en la API): mientras la clasificación está oculta, el servidor **no devuelve** las posiciones ni la lista al participante (solo el estado y que está oculta): ocultar no puede depender de que el cliente no lo pinte.
- D22 (título): "Clasificación en directo" en EN_CURSO y "Clasificación final" en FINALIZADA, los textos de la 009, sin la categoría (ya la dice el selector).
- D23 (selector): botones en el estilo del control segmentado de la 008 (fondo gris, la elegida en blanco y en negrita), en el orden de la configuración; con una sola categoría no se muestra (D16 de la 009); si no caben en 375 px, pasan a otra línea, sin desplazamiento horizontal de la página.
- D24 (fila propia): fondo naranja claro y borde naranja de acento (el de la 008), "Vós" o "Ti" en gris bajo el nombre, y la fila se anuncia al lector de pantalla con ese texto (no solo con el color).
- D25 (barra en FINALIZADA): "Puntos · Clasificación", en ese orden, a partes iguales; al entrar, la pestaña por defecto es "Clasificación".
- D26 (pulsación en curso): si llega un aviso mientras se envía un registro o un borrado en "Bloques", la relectura se aplica cuando el servidor responde a esa pulsación; nunca cambia el botón del bloque que se está enviando antes de la respuesta. (v4, D50: vale para **cualquier** relectura, también la de la consulta cada 10 s, y para toda la pantalla, no solo para ese bloque.)
- D27 (orden de la casilla y de "Finalizar"): la competición pasa a FINALIZADA y la visibilidad queda como diga la casilla en la misma operación; si "Finalizar" falla, la visibilidad no cambia.
- D35 (código para ocultar en FINALIZADA): ~~pedir ocultar una clasificación ya visible en FINALIZADA se rechaza con un código nuevo, **CLASIFICACION_PUBLICADA** (conflicto, 409, como los demás rechazos por estado), sin cambiar nada.~~ (v4: **sustituido por D41 y D62**: en FINALIZADA el interruptor se rechaza siempre con COMPETICION_FINALIZADA y CLASIFICACION_PUBLICADA desaparece.) Pedir el valor que ya tiene se acepta sin cambios para que dos organizadores que publican a la vez no reciban un error: v4, con el interruptor en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO, y con "Publicar clasificación" en FINALIZADA (publicar una ya publicada); nunca genera aviso por el canal (D58).
- D36 (interruptor sin adelantarse): el interruptor y "Publicar clasificación" cambian cuando el servidor confirma; mientras se envía, el control queda desactivado; si falla, queda como estaba y se muestra el error traducido (v4: con COMPETICION_FINALIZADA, el cliente muestra el aviso y vuelve a leer la competición, D41 y D62).
- D37 (otro organizador): el interruptor del organizador no se actualiza en directo si otro organizador lo cambia (como el resto de datos de la competición del organizador); se ve al volver a leer (cambiar de pestaña, recargar o al recibir un error).
- D38 (canal en FINALIZADA, cuándo se abre): en el periodo de solo lectura, el cliente del participante solo mantiene el canal (y la consulta de reserva) mientras la clasificación siga oculta; una vez publicada, ya no puede cambiar nada (los resultados están cerrados y publicar es definitivo), así que lo cierra.
- D39 (texto de confirmación de publicar): el texto propuesto por Jorge se adapta a formas neutras: "Publicar a clasificación final? Todo o mundo poderá vela e non se poderá volver ocultar.", con los botones "Publicar" y "Cancelar".

Decisiones de Jorge tras la revisión QA de la v3 (23/11/2026), ya cerradas (DN = respuesta a QA(N−40)):
- D41 (QA1, publicar solo con confirmación): el servidor tiene **dos operaciones** distintas: el interruptor (mostrar u ocultar, con un valor verdadero o falso) y "Publicar clasificación" (sin valor). En FINALIZADA, la clasificación solo se puede hacer visible con "Publicar clasificación", que en el cliente siempre pasa por la confirmación de D39; una petición del interruptor en FINALIZADA se **rechaza siempre**, pida el valor que pida (código: D62). El cliente, al recibir ese rechazo, muestra el aviso y vuelve a leer la pantalla. Así, un interruptor que quedó abierto desde EN_CURSO no puede publicar sin confirmación.
- D42 (QA2, interruptor en BORRADOR): en BORRADOR no hay "Datos básicos", sino el asistente (`paso-1`, `paso-2`, spec 006). El interruptor va en una **tarjeta propia arriba del paso 1**, fuera del formulario, y se guarda al momento, como en INSCRIPCION_ABIERTA. No aparece en el paso 2.
- D43 (QA3, versión): ni el interruptor ni "Publicar clasificación" suben `COMPETICION.version` (cambio sobre RF20 de la 003); "Finalizar" la sigue subiendo, como todo cambio de estado. Así, tocar el interruptor con cambios sin guardar en el formulario no provoca COMPETICION_MODIFICADA al pulsar después "Gardar", "Gardar borrador" o "Seguinte".
- D44 (QA4, individual): en individual valen las mismas reglas con sus botones (RF10 de la 004): en el periodo de solo lectura, "Entrar" está cerrado (ENTRADA_CERRADA, como "Unirme ao equipo") y "Xa entrei antes" abierto (como "Xa estou no equipo"). El texto de privacidad individual de RF31 va en la pantalla de "Entrar", junto al texto de datos de la 004.
- D45 (QA5, inscripciones "Pendente"): las inscripciones individuales "Pendente" (nadie ha entrado) **no aparecen** en la clasificación del participante. El organizador las sigue viendo como en la 009 (D22 y D36 de la 009). Las parejas sin nadie dentro siguen apareciendo (RF8). Cómo quedan las posiciones: D70.
- D46 (QA6, canal en FINALIZADA): el servidor rechaza abrir el canal del participante en FINALIZADA si la clasificación ya está publicada (código: D66). En FINALIZADA, "Xa estou no equipo" y "Xa entrei antes" no generan avisos por el canal (el dispositivo anterior pierde la sesión y su canal se cierra según RF14).
- D47 (QA7, casilla de "Finalizar"): en "Finalizar", el valor de la casilla es **obligatorio y booleano**; si falta o no es válido, error de datos sin cambiar nada (código y orden: D65). Al abrir el diálogo, el cliente vuelve a leer el estado de visibilidad para marcar la casilla con el valor real, no con el que tenía en pantalla.
- D48 (QA8, avalancha de relecturas): el servidor **agrupa** los avisos de cada canal (como mucho uno por segundo por canal) y cada móvil espera un pequeño **retardo aleatorio** antes de volver a leer, sin superar el plazo de 3 s de D19 (valores: D67).
- D49 (QA9, a dónde llevan las relecturas en el periodo de solo lectura): "Comprobar de novo" de la bienvenida, la relectura tras EDICION_PARTICIPANTE_CERRADA (D19 de la 008) y "Continuar como <nome>" (RF28 de la 002; RF10 de la 004) llevan a "Clasificación" si la competición está en el periodo de solo lectura (en EN_CURSO siguen llevando a "Bloques").
- D50 (QA10, pulsación en curso): se resuelve la contradicción entre RF12 y D26 a favor de D26: mientras haya una pulsación en curso en "Bloques", **cualquier** relectura (por aviso del canal o por la consulta cada 10 s) espera a la respuesta del servidor; después se aplica una sola relectura con el estado actual. El tiempo de espera no cuenta en el plazo de 3 s.
- D51 (QA11, canal con la clasificación oculta): mientras la clasificación está oculta, el canal del participante solo envía los avisos de **su propio equipo**, el cambio de visibilidad y el cambio de estado; no avisa de cambios de otros equipos (no los podría ver).
- D52 (QA12, qué se ve en los 15 días): en el periodo de solo lectura no se ven "Os teus datos" (nombre y talla) ni la bienvenida; solo "Puntos" y "Clasificación" (con la cabecera de la 008).
- D53 (QA13, dirección de "Clasificación" fuera de su estado): si se abre en un estado en que no existe, el cliente lleva a la pantalla que corresponde, como en el resto de direcciones del participante (RF32); la reacción a RESULTADOS_CERRADOS al leer la clasificación: D69.
- D54 (QA14, cambio de categoría): si el equipo del participante cambia de categoría en EN_CURSO (RF36 de la 005), el selector salta a la categoría nueva, con su fila resaltada.
- D55 (QA15, cabecera en directo): la cabecera "<nome> · <equipo>" ("<nome> · <competición>" en individual) también se actualiza en directo cuando cambia el nombre del participante o del equipo.
- D56 (QA16, fin del plazo con la app abierta): si la app sigue abierta al terminar el plazo con la clasificación ya publicada (sin canal ni consulta, D38), sigue mostrando lo que tenía hasta la siguiente acción del participante (cambiar de pestaña, recargar), que recibe SESION_FINALIZADA y lleva a la pantalla de competición rematada. Es aceptable: no muestra nada que no pudiera ver un segundo antes.
- D57 (QA17, `fecha_fin` vacía): una competición en FINALIZADA con `fecha_fin` vacía se trata como si el plazo hubiera vencido: SESION_FINALIZADA y ENTRADA_CERRADA, sin periodo de solo lectura.
- D58 (QA18, códigos del interruptor y mismo valor): los códigos del interruptor y de "Publicar clasificación", incluido el de datos no válidos, son criterios del planner (D62 a D64). Pedir el valor que ya tiene no cambia nada y **no genera aviso** por el canal.
- D59 (QA19, publicar tras los 15 días): "Publicar clasificación" sigue disponible para el organizador pasado el periodo de solo lectura, a propósito: la 011 usará la publicación para la pantalla pública y los invitados.
- D60 (QA20, plazo del borrado): la futura spec del borrado de los datos personales deberá usar el mismo plazo (23:59:59 Europe/Madrid del día 15, D34).
- D61 (QA21, tests): se añaden a los criterios de aceptación los tests que faltaban: servidor, RF21 (competición eliminada en el periodo de solo lectura); cliente, RF20, RF19, RF14 y D20 en "Bloques", "Vías" y "Puntos".

Respuesta de Jorge a la pregunta de la v4 (23/11/2026), ya cerrada:
- D70 (P9, posiciones sin las inscripciones "Pendente"): el servidor calcula la clasificación del participante **sin** las inscripciones "Pendente" antes de asignar las posiciones (mismas reglas de la 009 sobre el resto), así que no quedan huecos. Como una "Pendente" siempre tiene 0 puntos, la diferencia con el organizador solo puede darse en las filas a 0. Ejemplo en "Bloque de iniciación": el organizador ve "1.º Antón (Pendente) · 2.º Brais · 3.º Carla" y Lucía ve "1.º Brais · 2.º Carla". Alternativa descartada: mantener las posiciones del organizador y quitar solo las filas ("2.º Brais · 3.º Carla", sin 1.º), porque los huecos parecen un error.

Decisión de Jorge tras revisar la 009 (23/11/2026), ya cerrada:
- D71 (relectura al recibir `listo`): cuando el canal se abre o se reabre tras un corte, el cliente vuelve a leer una vez la pestaña abierta, igual que en la consulta de 10 segundos, pero pasando por el retardo aleatorio de RF33. Así no se pierde lo que cambió mientras el canal no estaba conectado (un cambio en ese hueco no llega como aviso), y los móviles no leen todos a la vez si el servidor se reinicia. La 009 recibe la misma corrección para el organizador en la rama `bugfix/009-releer-listo`, en su caso sin retardo. Alternativas descartadas: releer solo al reconectar (deja el hueco de la primera apertura) y releer sin retardo (choca con RF33).

Criterios del planner de la v4, aceptados por Jorge (23/11/2026):
- D62 (código del interruptor en FINALIZADA): una petición del interruptor con la competición en FINALIZADA se rechaza siempre (también si pide el valor que ya tiene) con un código nuevo, **COMPETICION_FINALIZADA** (409), que **sustituye** a CLASIFICACION_PUBLICADA de D35 (ese código desaparece: ocultar en FINALIZADA ya solo podría llegar por el interruptor). Es de vista desactualizada (RF6 de la 006): el cliente muestra el aviso "A competición xa rematou: a clasificación só se pode publicar desde «Resultados». Cargouse de novo co seu estado actual." y vuelve a leer la competición. Alternativas descartadas: reutilizar CLASIFICACION_PUBLICADA (sería falso si la clasificación sigue oculta) o RESULTADOS_CERRADOS (en BORRADOR los resultados también están cerrados y el interruptor sí funciona).
- D63 ("Publicar clasificación" fuera de FINALIZADA): la operación no lleva valor; fuera de FINALIZADA se rechaza con TRANSICION_NO_PERMITIDA (409, de la 001, ya de vista desactualizada en la 006); el cliente nunca la envía en otro estado. En FINALIZADA con la clasificación ya publicada se acepta sin cambios (D35).
- D64 (datos no válidos del interruptor): si falta el valor o no es verdadero o falso, PETICION_INVALIDA (400, de la 001), justo después de NO_AUTORIZADO, en el mismo lugar que en RF20 de la 003.
- D65 (casilla de "Finalizar"): el valor solo se exige cuando la petición es pasar a FINALIZADA; en "Empezar competición" se ignora. Si falta o no es booleano, PETICION_INVALIDA, **después** de TRANSICION_NO_PERMITIDA en el orden de errores del cambio de estado (un cliente desactualizado recibe antes el código de vista desactualizada).
- D66 (código del canal en FINALIZADA publicada): abrir el canal del participante en FINALIZADA con la clasificación ya publicada se rechaza con RESULTADOS_CERRADOS (como en BORRADOR e INSCRIPCION_ABIERTA: ya no hay nada de qué avisar), en el mismo lugar del orden. El cliente no reintenta y vuelve a leer la clasificación. Además, al publicar, el servidor envía el aviso y **cierra** los canales de los participantes de esa competición (como al finalizar, RF15 de la 009).
- D67 (agrupación y retardo): el servidor envía como mucho un aviso por segundo por canal; los cambios que llegan dentro de ese segundo se juntan en un solo aviso con todos sus tipos (su equipo, la competición, la visibilidad). El aviso de paso a FINALIZADA se envía sin esperar (con lo pendiente) y cierra el canal. El cliente espera un retardo aleatorio de 0 a 500 ms antes de volver a leer. Con agrupación (≤ 1 s), retardo (≤ 0,5 s) y relectura, se cumple el plazo de 3 s de D19 en condiciones normales de red.
- D68 (relectura al abrir "Finalizar"): si la relectura del estado de visibilidad falla al pulsar "Finalizar", el diálogo no se abre y se muestra el error traducido debajo de la cabecera, como los demás errores del botón de estado (RF12 de la 006); si devuelve que la competición ya no está en EN_CURSO, se aplica RF6 de la 006.
- D69 (RESULTADOS_CERRADOS al leer la clasificación): solo puede darse si la competición aún no ha empezado (por ejemplo, alguien abre la dirección de "Clasificación" en INSCRIPCION_ABIERTA); el cliente lleva a la bienvenida sin aviso, sustituyendo la entrada del historial.

## Requisitos funcionales (EARS)

### Barra inferior (participante)

- RF1: Mientras el participante tenga sesión y la competición esté en EN_CURSO, el cliente deberá mostrar en "Bloques", "Vías", "Puntos" y "Clasificación" una **barra inferior fija** con 4 pestañas a partes iguales, cada una con su icono y el texto debajo: "Bloques", "Vías", "Puntos" y "Clasificación" (D2). La activa en el verde principal con una línea arriba (como en el boceto) y anunciada como página actual al lector de pantalla (no solo con el color); las demás en gris. Cada pestaña mide al menos 44 px de alto, sigue siendo un enlace con su propia dirección y la barra no provoca desplazamiento horizontal en 375 px. Sustituye al control segmentado de RF23 de la 008. El contenido de la página no queda tapado por la barra, y el logotipo "Klasifika" sigue al pie del contenido, encima de la barra (RF22 de la 008).
- RF2: Mientras el participante esté en el periodo de solo lectura de FINALIZADA (RF17), el cliente deberá mostrar la barra con solo "Puntos" y "Clasificación" (D7a, D25), sin "Bloques" ni "Vías", y, arriba del contenido de las dos pestañas, debajo de la cabecera, la marca gris "Finalizada" (RF10 de la 008). Si se abre la dirección de "Bloques" o "Vías" en ese periodo, el cliente llevará a "Clasificación" sustituyendo la entrada del historial.
- RF3: El cliente deberá seguir abriendo "Bloques" al entrar con la competición en EN_CURSO (como hoy) y "Clasificación" al entrar en el periodo de solo lectura de FINALIZADA (D25). Esto vale para todas las formas de llegar (D49): al abrir el dispositivo con sesión, tras "Xa estou no equipo" o "Xa entrei antes", con "Continuar como <nome>" (RF28 de la 002; RF10 de la 004), con "Comprobar de novo" en la bienvenida y en la relectura tras EDICION_PARTICIPANTE_CERRADA (D19 de la 008). En el periodo de solo lectura no se muestran la bienvenida ni "Os teus datos" (nombre y talla) (D52). La cabecera de todas estas pantallas es la de la 008 (nombre en grande + etiqueta del equipo; en individual, de la competición; RF8 de la 008).

### Clasificación del participante

- RF4: Mientras la competición esté en EN_CURSO o en el periodo de solo lectura de FINALIZADA, el sistema deberá permitir al participante con sesión leer la clasificación de **todas las categorías** de su competición, calculada como en la 009 (RF1 a RF4 de la 009) y con, por cada categoría (en el orden de la configuración) y por cada equipo: su id, su posición, si está empatado, su nombre y sus puntos, más el estado de la competición, si la clasificación está oculta y cuál es el equipo (o la inscripción) del participante. **No** deberá devolver los integrantes de otros equipos, si tienen a alguien dentro ni ningún otro dato (D5, D15), ni las inscripciones individuales "Pendente" (D45); las posiciones se calculan **sin** ellas, sin huecos (D70). En BORRADOR e INSCRIPCION_ABIERTA lo rechazará con RESULTADOS_CERRADOS.
- RF5: Mientras la clasificación esté oculta (`clasificacion_oculta` verdadero), el sistema deberá devolver al participante solo el estado de la competición y que está oculta, **sin** categorías, posiciones, nombres ni puntos (D21). Los puntos propios en "Puntos" no cambian (D8, D14).
- RF6: Mientras el participante esté en "Clasificación" y la clasificación no esté oculta, el cliente deberá mostrar (D3, D5, D22, D23):
  - el título "Clasificación en directo" (EN_CURSO) o "Clasificación final" (FINALIZADA);
  - el selector de categorías, con un botón por categoría en el orden de la configuración, la elegida resaltada y anunciada como seleccionada al lector de pantalla; por defecto, **la categoría del participante**; con una sola categoría no se muestra;
  - una tarjeta por equipo, en el orden del servidor, con la posición a la izquierda ("1.º"; en los empatados, la posición y la etiqueta "Empate", D32), el nombre del equipo (en individual, de la persona) y a la derecha los puntos en etiqueta sin signo ("61 pts", "0 pts"). Sin integrantes y sin "N probas feitas" (D5).
  Cambiar de categoría no envía nada al servidor. Sin equipos en la categoría: "Aínda non hai ningún equipo nesta categoría." (individual: "Aínda non hai ninguén nesta categoría."), los textos de la 009.
- RF7: El cliente deberá resaltar la fila del equipo del participante (D3, D24) con el fondo y el borde naranja de acento y el texto "Vós" en gris bajo el nombre del equipo; en individual, "Ti" bajo su nombre. La fila propia se identifica por el id que manda el servidor (RF4), nunca por el nombre. Si el participante elige otra categoría, ninguna fila va resaltada.
- RF8: Los equipos a 0 puntos y los que no tienen a nadie dentro deberán aparecer con su posición y "0 pts", como en la 009 (D6), sin "Sen ninguén dentro" (D5). Las inscripciones individuales "Pendente" no aparecen ni cuentan para las posiciones (D45, D70); el organizador las sigue viendo como en la 009. Ninguna fila responde al pulsarla: el participante no tiene ficha de otros equipos.
- RF9: Mientras la clasificación esté oculta, el cliente deberá mostrar en "Clasificación", en lugar del título, el selector y la lista, una tarjeta con el texto (D14):
  - EN_CURSO: "A organización ocultou a clasificación";
  - FINALIZADA: "A clasificación final publicarase na entrega de premios".
  La pestaña "Clasificación" sigue en la barra. "Puntos" no cambia (D8).
- RF10: El cliente **no** deberá mostrar la posición del equipo en "Puntos" ni en ninguna otra pantalla del participante fuera de "Clasificación" (D8).

### Directo del participante

- RF11: Mientras el participante esté en "Bloques", "Vías", "Puntos" o "Clasificación" con la competición en EN_CURSO, el cliente deberá mantenerse al día sin que el participante haga nada (D9):
  - "Bloques", "Vías" y "Puntos": cuando cambie algo de su equipo (un resultado de la compañera, el registro de un monitor, una corrección o un borrado del organizador, un cambio del nombre de un integrante o del equipo), volverá a leer y mostrará los datos actuales;
  - "Clasificación": cuando cambie cualquier cosa de la competición que afecte a la clasificación (D33 de la 009) o se oculte o se muestre la clasificación (RF23), volverá a leer y mostrará la clasificación actual o el texto de RF9;
  - la cabecera "<nome> · <equipo>" ("<nome> · <competición>" en individual): cuando cambie el nombre del participante o del equipo, en cualquiera de las cuatro pestañas (D55);
  en 3 segundos como máximo desde que el servidor confirmó el cambio (D19), conservando la categoría elegida, la posición de desplazamiento y el foco, sin anunciar cada cambio al lector de pantalla (D34 de la 009). Excepción a conservar la categoría: si el equipo del participante cambia de categoría (RF36 de la 005), el selector salta a la categoría nueva, con su fila resaltada (D54).
- RF12: Mientras el participante tenga una pulsación en curso en "Bloques" (un registro o un borrado enviado y sin respuesta), el cliente no deberá aplicar **ninguna** relectura de la pantalla, ni por un aviso del canal ni por la consulta cada 10 segundos; cuando el servidor responda a esa pulsación, aplicará una sola relectura con el estado actual (D9, D26, D50). El tiempo de espera no cuenta en el plazo de 3 segundos.
- RF13: Mientras la competición esté en EN_CURSO o en el periodo de solo lectura de FINALIZADA (RF30), el sistema deberá ofrecer al participante con sesión válida un **canal en directo** (Server-Sent Events) de su competición:
  - se abre con su sesión en la cabecera `Authorization`, como el resto de sus operaciones; el token nunca va en la dirección;
  - al conectar, comprueba la sesión y el estado, con el orden de errores de "Códigos de error";
  - los avisos no llevan datos de nadie (solo que hubo un cambio, si es de su equipo o del resto de la competición, y el cambio de estado o de visibilidad): el cliente vuelve a leer con sus operaciones normales, que solo devuelven lo que puede ver (RF4, RF5; D15);
  - solo envía avisos de su competición; nunca llegan a otras competiciones ni organizaciones;
  - mientras la clasificación esté oculta, solo envía los avisos de su propio equipo, el cambio de visibilidad y el cambio de estado; nunca los cambios de otros equipos (D51);
  - pedir al interruptor o a "Publicar clasificación" el valor que ya tiene no genera aviso (D58); tampoco "Xa estou no equipo" ni "Xa entrei antes" en FINALIZADA (D46);
  - los avisos se agrupan según RF33;
  - al pasar a FINALIZADA envía ese aviso y se cierra (como RF15 de la 009); el cliente lo vuelve a abrir para el periodo de solo lectura según RF30.
  En FINALIZADA, si la clasificación ya está publicada, el canal no se abre (RESULTADOS_CERRADOS, D46, D66).
  El canal del organizador de la 009 no cambia.
- RF14: Si la sesión del participante deja de valer con el canal abierto (entró en otro móvil, el organizador lo eliminó o le restableció el PIN, terminó el periodo de 15 días), entonces el sistema deberá dejar de enviarle avisos y cerrar el canal como mucho en el siguiente aviso o latido, y el cliente, al volver a leer, irá a la pantalla de sesión no válida o de competición rematada (RF29 de la 002).
- RF15: Si el canal no se puede abrir o se corta por la red, entonces el cliente deberá intentar reconectarlo y, mientras no lo consiga, volver a leer la pestaña abierta cada 10 segundos (D19); cuando el canal se abra o vuelva, dejará de consultar periódicamente y volverá a leer una vez la pestaña abierta, con el retardo aleatorio de RF33 (D71); si fallan los dos, mostrará la línea de D20 en una región de estado, que desaparece sola al recuperarse.
- RF16: Cuando el cliente sepa que la competición pasó a FINALIZADA (aviso del canal, estado en cualquier lectura o RESULTADOS_CERRADOS al registrar en "Bloques"), deberá volver a leer y llevar al participante a "Clasificación" con la barra de RF2 y la marca "Finalizada" (en el periodo de solo lectura; un registro rechazado en ese momento no se guarda y se muestra el aviso de RESULTADOS_CERRADOS).
- RF33: El sistema deberá enviar como mucho **un aviso por segundo** por canal del participante, juntando en un solo aviso los cambios que lleguen dentro de ese segundo; el aviso de paso a FINALIZADA se envía sin esperar. El cliente, al recibir un aviso, deberá esperar un **retardo aleatorio** corto antes de volver a leer, para que los móviles de toda la competición no lean a la vez (D48; valores en D67). Agrupación y retardo caben dentro del plazo de 3 segundos de D19.
- RF30: Mientras la competición esté en el periodo de solo lectura de FINALIZADA, el canal del participante deberá servir **solo para avisar de la publicación** de la clasificación (D30): el sistema enviará un aviso cuando la clasificación pase de oculta a visible, además de los latidos, y ningún otro (en FINALIZADA no cambian resultados). El cliente mantendrá el canal, con la consulta cada 10 segundos como plan B (RF15), solo mientras la clasificación siga oculta (D38); al recibir el aviso o leer que está publicada, mostrará la "Clasificación final" en 3 segundos como máximo (D19) si "Clasificación" está abierta, y cerrará el canal. Al publicar, el servidor envía el aviso y cierra los canales de los participantes de esa competición; si se intenta abrir el canal con la clasificación ya publicada, lo rechaza con RESULTADOS_CERRADOS y el cliente no reintenta, sino que vuelve a leer la clasificación (D46, D66). Al terminar el periodo, el canal se cierra como en RF14; si la clasificación ya estaba publicada (sin canal ni consulta), la app sigue mostrando lo que tenía hasta la siguiente acción del participante, que recibe SESION_FINALIZADA (D56).

### Periodo de solo lectura tras finalizar (15 días)

- RF17: Mientras la competición esté en FINALIZADA y no haya terminado el plazo de acceso, el sistema deberá seguir aceptando la sesión del participante **solo para leer**: sus resultados y puntos ("Puntos"), la clasificación (RF4, RF5) y los datos que necesita la cabecera (D7). El cliente no muestra la bienvenida ni "Os teus datos" (nombre y talla) (D52). El plazo termina a las 23:59:59 (zona Europe/Madrid) del día que resulta de sumar 15 días a la fecha local (Europe/Madrid) de `COMPETICION.fecha_fin` (D34); lo calcula el servidor, nunca el cliente, y tiene en cuenta los cambios de hora. Registrar, corregir o borrar un resultado lo rechazará con RESULTADOS_CERRADOS, y corregir sus datos con EDICION_PARTICIPANTE_CERRADA. Pasado ese plazo, todas las operaciones del participante responderán SESION_FINALIZADA, como hoy (RF20 de la 002). Si la competición está en FINALIZADA con `fecha_fin` vacía, el sistema la tratará como si el plazo ya hubiera terminado (D57).
- RF18: Mientras dure el periodo de RF17, cuando se use un código válido el sistema deberá mostrar otra vez el equipo y sus integrantes (consulta del código) y permitir "Xa estou no equipo" con el nombre y el PIN, con todas sus reglas (una sola sesión: el dispositivo anterior pierde la suya; bloqueos de PIN; PIN temporal pendiente, que pide el PIN nuevo; RF36 a RF38 de la 002), y abrir una sesión de solo lectura (D7b, D31). "Unirme ao equipo" seguirá rechazándose con ENTRADA_CERRADA y el cliente no lo ofrecerá ni mostrará las plazas libres. "Restablecer PIN" sigue cerrado en FINALIZADA (RF40 de la 002, D31). En individual (RF10 de la 004), igual con sus botones: "Xa entrei antes" (solo el PIN) funciona y "Entrar" se rechaza con ENTRADA_CERRADA y el cliente no lo ofrece (D44). Pasado el plazo, la consulta del código y las entradas responderán ENTRADA_CERRADA, como hoy (RF19 de la 002). Entrar en este periodo no genera avisos por el canal (D46).
- RF19: Cuando un dispositivo con sesión de participante se abra en el periodo de RF17, el cliente deberá llevarlo a "Clasificación" (RF3) en lugar de a la pantalla de competición rematada; la bienvenida no se muestra en FINALIZADA. Lo mismo con "Continuar como <nome>", "Comprobar de novo" y la relectura tras EDICION_PARTICIPANTE_CERRADA (D49).
- RF20: Cuando termine el periodo de RF17 y el servidor responda SESION_FINALIZADA, el cliente deberá borrar la sesión guardada y mostrar la pantalla de competición rematada de la 008 (RF9 de la 008), como hoy; la pantalla del código conserva su aviso "A competición rematou e xa non se pode entrar." (D17 de la 008), ahora solo pasado el plazo.
- RF21: Si la competición se elimina (RF1 de la 003) durante el periodo de RF17, entonces las sesiones de sus participantes dejarán de valer (SESION_NO_VALIDA) y sus códigos, de dar acceso (CODIGO_NO_VALIDO), como con cualquier competición eliminada.
- RF32: Si se abre la dirección de "Clasificación" en un estado en que no existe, entonces el cliente deberá llevar a la pantalla que corresponde, sustituyendo la entrada del historial, como en el resto de direcciones del participante (D53): en INSCRIPCION_ABIERTA, a la bienvenida (la lectura de la clasificación responde RESULTADOS_CERRADOS y el cliente va a la bienvenida sin aviso, D69); pasado el plazo, a la pantalla de competición rematada (SESION_FINALIZADA, RF20); sin sesión o con una sesión no válida, a donde lleva hoy cada caso (RF29 de la 002).

### Ocultar y publicar la clasificación (organizador y servidor)

- RF22: El sistema deberá ofrecer al organizador de la competición dos operaciones sobre `clasificacion_oculta` (D41):
  - el **interruptor** (mostrar u ocultar, con un valor obligatorio verdadero o falso), solo en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO. Es una **excepción explícita** a la regla de RF34 de la 001 ("la configuración se bloquea al pasar a EN_CURSO"): el interruptor no es configuración y nunca responde CONFIGURACION_BLOQUEADA (D10, D11). En FINALIZADA lo rechazará **siempre**, pida el valor que pida, con COMPETICION_FINALIZADA, sin cambiar nada (D41, D62). Si falta el valor o no es verdadero o falso, PETICION_INVALIDA (D64);
  - **"Publicar clasificación"** (sin valor), solo en FINALIZADA: pasa la clasificación de oculta a visible de forma definitiva (D29); también pasado el periodo de solo lectura (D59). Fuera de FINALIZADA, TRANSICION_NO_PERMITIDA (D63).
  En las dos, pedir el valor que ya tiene (ocultar una oculta, mostrar una visible, publicar una publicada) se acepta sin cambios y sin aviso por el canal (D35, D58). Ninguna de las dos sube `COMPETICION.version` (D43). Las dos toman el mismo bloqueo de la fila de COMPETICION que los cambios de estado (RF33 de la 002), para que no se mezclen con "Finalizar" ni entre ellas. Credenciales y orden de errores: "Códigos de error".
- RF23: Cuando cambie la visibilidad con la competición en EN_CURSO, o se publique en el periodo de solo lectura de FINALIZADA, el sistema deberá avisar por los canales de los participantes de esa competición (RF13, RF30) para que "Clasificación" pase a la lista o al texto de RF9 en 3 segundos como máximo (D19). Al organizador no le cambia nada de lo que ve en la clasificación (D10).
- RF24: Mientras la competición esté en BORRADOR, INSCRIPCION_ABIERTA o EN_CURSO, el cliente deberá ofrecer al organizador el **interruptor** "Mostrar clasificación" (D28): encendido = visible, con el estado en texto al lado ("Visible" / "Oculta"), anunciado al lector de pantalla como interruptor con su estado, de al menos 44 px de alto, con efecto inmediato y sin confirmación. Dónde va (D28, D42):
  - BORRADOR: en una **tarjeta propia arriba del paso 1** del asistente, fuera del formulario (no en el paso 2);
  - INSCRIPCION_ABIERTA: en "Datos básicos", fuera del formulario de configuración;
  - EN_CURSO: en "Resultados", junto al título de la clasificación.
  En BORRADOR e INSCRIPCION_ABIERTA no forma parte de "Gardar", "Gardar borrador" ni "Seguinte", no cuenta como cambio sin guardar (RF10 de la 006) y, como no sube la versión, tocarlo con cambios sin guardar no provoca COMPETICION_MODIFICADA al guardar después (D43). Mientras se envía, queda desactivado; solo cambia cuando el servidor confirma; si falla, vuelve a su estado y se muestra el error traducido (D36); con COMPETICION_FINALIZADA (otro organizador finalizó), el cliente muestra el aviso y vuelve a leer la competición como con cualquier código de vista desactualizada (RF6 de la 006; D41, D62). El organizador sigue viendo la clasificación y la ficha completas en "Resultados" esté oculta o no (D10).
- RF25: Cuando el organizador pulse "Finalizar", el cliente deberá volver a leer el estado de visibilidad antes de abrir el diálogo (D47; si falla, D68) y el diálogo de confirmación (RF39 de la 001) deberá incluir la casilla "Ocultar a clasificación ata publicala", **marcada si la clasificación está oculta según esa lectura** y sin marcar si no (D12). Debajo de la casilla, una línea en gris que cambia al marcarla o desmarcarla (D40): sin marcar, "A clasificación final quedará publicada e non se poderá volver ocultar."; marcada, "Poderás publicala despois desde «Resultados»."; cambiar la casilla no envía nada al servidor. Si el organizador confirma, el sistema pasa la competición a FINALIZADA y deja la visibilidad como diga la casilla, en la misma operación (D27); con la casilla sin marcar, la clasificación queda **publicada de forma definitiva** (D29). El valor de la casilla es obligatorio y booleano en la petición de pasar a FINALIZADA: si falta o no es válido, el sistema la rechaza con PETICION_INVALIDA sin cambiar nada (D47, D65). Si cancela, no se envía nada y nada cambia.
- RF26: Mientras la competición esté en FINALIZADA, el cliente no deberá mostrar el interruptor (D29); en su lugar, en "Resultados", encima de la clasificación final y de la ficha:
  - si la clasificación está oculta: un aviso fijo "A clasificación final aínda non está publicada" (D13) con el botón "Publicar clasificación". Al pulsarlo, un diálogo de confirmación como el de RF39 de la 001 con el texto "Publicar a clasificación final? Todo o mundo poderá vela e non se poderá volver ocultar." y los botones "Publicar" y "Cancelar" (D39). Si confirma, el cliente envía "Publicar clasificación" (RF22; nunca el interruptor) y, cuando el servidor confirma, el aviso desaparece; si cancela, no se envía nada. El botón sigue disponible pasado el periodo de solo lectura (D59);
  - si está visible (publicada al finalizar o después): el texto "Clasificación publicada", sin ningún control.

### Inscripción

- RF31: Cada vez que el cliente muestre el texto de datos de "Unirme ao equipo" (RF18 de la 002) o, en individual, el de la pantalla de "Entrar" (RF10 de la 004) (D44), deberá añadir que el nombre y los puntos se muestran en la clasificación al resto de participantes de la competición (D33). Propuesta de redacción (catálogo):
  - por parejas: "O nome do equipo e os seus puntos aparecerán na clasificación, á vista do resto de participantes da competición.";
  - individual: "O teu nome e os teus puntos aparecerán na clasificación, á vista do resto de participantes da competición.".
  El resto del texto de RF18 de la 002 y de la 004 no cambia. En "Xa estou no equipo" y "Xa entrei antes" sigue sin mostrarse (RF18 de la 002).

### Interfaz

- RF27: Las pantallas del participante de esta spec deberán usarse en un móvil de 375 px y en el ordenador, sin desplazamiento horizontal de la página, con elementos táctiles de al menos 44 px (pestañas de la barra y botones del selector), con el estilo de la 008 (tarjetas blancas, etiquetas "pts", verde principal, naranja de acento) (D4). Lo nuevo del organizador (interruptor, casilla, aviso, "Publicar clasificación") sigue el estilo de la 009 (D4).
- RF28: Los puntos que muestre el cliente deberán salir del servidor, con la abreviatura invariable "pts" y sin signo en la clasificación (RF21 de la 008). El cliente no calcula puntos ni posiciones.
- RF29: Todos los textos nuevos deberán estar en gallego en el catálogo (RF37 de la 001), con formas neutras y, en individual, sin "equipo", "parella" ni "integrantes" (RF9 de la 004): "Clasificación" (pestaña), "Vós", "Ti", "A organización ocultou a clasificación", "A clasificación final publicarase na entrega de premios", "Mostrar clasificación", "Visible", "Oculta", "Ocultar a clasificación ata publicala", las dos líneas de ayuda de la casilla (D40), "A clasificación final aínda non está publicada", "Publicar clasificación", el texto y los botones de confirmación de publicar (D39), "Clasificación publicada", el aviso de COMPETICION_FINALIZADA (D62), los dos textos de RF31, "Sen conexión. Os datos poden non estar ao día." y el nombre accesible de la barra inferior. Se reutilizan los de la 009 ("Clasificación en directo", "Clasificación final", "<n>.º", "Empate", "<n> pts", "Aínda non hai…", "Sen conexión. A clasificación pode non estar ao día.") y de la 008 ("Bloques", "Vías", "Puntos", "Finalizada").

## Casos límite

Clasificación (San Granito, EN_CURSO, categorías Mixta, Feminina y Masculina en ese orden):
- Marta (Rocainómanas, Mixta) pulsa "Clasificación": título "Clasificación en directo", selector con "Mixta" elegida (porque es la suya, no por ser la primera), "1.º Rocainómanas 61 pts" con fondo naranja claro y "Vós", "2.º As Xabarinas da Rocha 48 pts", "3.º Gatas do Granito 36 pts" (RF6, RF7).
- Si Rocainómanas estuviese en Feminina, la pestaña se abriría en Feminina, aunque sea la segunda de la configuración (RF6, D3).
- Marta elige Masculina: ninguna fila resaltada; no se hace ninguna petición (RF6, RF7).
- Otro momento: As Xabarinas da Rocha 61, Gatas do Granito 48 y Rocainómanas 48: "1.º As Xabarinas da Rocha", "2.º Gatas do Granito · Empate" y "2.º Rocainómanas · Empate" (alfabético, reglas de la 009), Rocainómanas resaltada con "Vós" (RF6, RF7, D6, D32).
- Al empezar, los 15 equipos de Mixta a 0: "1.º" a "15.º" en orden alfabético, sin "Empate", todos "0 pts" (RF8, D6).
- "Os do Morrazo" no tiene a nadie dentro: aparece con su posición y "0 pts", sin "Sen ninguén dentro"; no se puede pulsar (RF8).
- La respuesta de la clasificación del participante no trae "Marta · Lucía" ni los integrantes de ningún equipo (RF4, D15).
- Lucía (individual, "Bloque de iniciación", una sola categoría): sin selector; su fila resaltada con "Ti"; Antón ("Pendente", aún no ha entrado) no aparece en su clasificación ni en la respuesta del servidor; el organizador sí lo ve en "Resultados", como en la 009 (RF4, RF6 a RF8, D45).
- "Bloque de iniciación" al empezar, con Antón (Pendente), Brais y Carla a 0: el organizador ve "1.º Antón (Pendente) · 2.º Brais · 3.º Carla"; Lucía ve "1.º Brais · 2.º Carla", sin huecos. Cuando Antón entra durante la competición, pasa a contar y Lucía ve "1.º Antón · 2.º Brais · 3.º Carla" (con la clasificación visible, ese cambio llega por el canal como cualquier cambio de D33 de la 009) (RF4, RF8, D70).
- "Puntos" de Marta: igual que en la 008, sin "1.º" ni ninguna posición (RF10).
- "María do Carme" o "As Rocainómanas do Morrazo" en 375 px: el nombre pasa a dos líneas, sin "…" ni desplazamiento horizontal (RF27).

Barra inferior:
- En EN_CURSO, Marta ve abajo "Bloques · Vías · Puntos · Clasificación" con iconos; "Bloques" activa; el lector anuncia "Bloques" como página actual (RF1).
- La última tarjeta de "Bloques" y el logotipo "Klasifika" se ven enteros encima de la barra al desplazarse hasta el final (RF1).
- En la bienvenida (INSCRIPCION_ABIERTA) no hay barra (D18).

Directo:
- Marta en "Clasificación" y Lucía registra el B5 (10 pts): en 3 segundos como máximo, Rocainómanas pasa de 61 a 71 pts, sin recargar (RF11, RF13).
- Marta en "Puntos": la tarjeta de Lucía y el "Total do equipo" se actualizan solos con el B5 (RF11).
- Marta en "Bloques" y la monitora Uxía registra la V4 de Lucía: "Bloques" de Marta se relee, pero no cambia nada visible (solo muestra lo suyo) (RF11).
- El organizador corrige el B3 de Marta de "1.º" a "2.º" con Marta en "Bloques": el B3 pasa a "+8 pts" y el resumen baja 2 pts (RF11).
- Marta pulsa "2" en el B7 y, antes de que responda el servidor, llega un aviso por un cambio de Lucía en el B5: no se relee nada (ni el B7 ni el B5) hasta la respuesta; después, una sola relectura muestra el estado actual de todos los bloques (RF12, D50).
- Sin canal, la consulta de los 10 segundos toca mientras el B7 de Marta está enviándose: espera a la respuesta y se aplica después (RF12, D50).
- Lucía registra el B5 y el B6 en el mismo segundo: el canal de Marta recibe un solo aviso; su móvil espera un momento al azar (hasta medio segundo) y relee una vez; los móviles de toda la competición no leen todos en el mismo instante (RF33, D48, D67).
- Bonobo pasa Rocainómanas de Mixta a Feminina en EN_CURSO con Marta en "Clasificación" viendo Mixta: el selector salta a Feminina con Rocainómanas resaltada (RF11, D54). Si Marta estaba mirando Masculina, también salta a Feminina (D54).
- El organizador corrige el nombre de Lucía ("Lucia" → "Lucía") con su móvil en "Puntos": la cabecera pasa a "Lucía · Rocainómanas" sin recargar (RF11, D55).
- Con la clasificación oculta, Gatas do Granito registra algo: el canal de Marta no envía nada; si Lucía registra, sí (para "Bloques", "Vías" y "Puntos") (RF13, D51).
- Marta en Feminina, desplazada hasta abajo, y llega un aviso: sigue en Feminina y en el mismo sitio (RF11).
- Gatas do Granito (Feminina) registra algo con Marta en "Puntos": no hace falta releer "Puntos" (no es su equipo); si está en "Clasificación", sí (RF11).
- La wifi del rocódromo corta el canal: consulta cada 10 segundos sin avisos; sin red del todo, la línea "Sen conexión…" en gris; desaparece al volver (RF15, D20).
- La wifi corta el canal de Marta y Lucía registra el B5 durante el corte: al volver el canal, el móvil de Marta espera un momento al azar (hasta medio segundo), relee y ve el B5 sin esperar a otro aviso (RF15, D71).
- El organizador elimina a Marta con el canal abierto: el canal se cierra; al releer, SESION_NO_VALIDA y la pantalla de sesión no válida (RF14).
- Un aviso del canal de Marta nunca llega a otra competición de Bonobo ni de otra organización (RF13).
- La monitora Uxía no nota nada nuevo: su pantalla no tiene directo (D9).

Ocultar (interruptor):
- En INSCRIPCION_ABIERTA, el organizador de Bonobo decide de antemano que no habrá clasificación en directo: en "Datos básicos", fuera del formulario, apaga "Mostrar clasificación" y al lado pasa a poner "Oculta"; se guarda al momento, sin CONFIGURACION_BLOQUEADA y sin la pregunta de cambios sin guardar (RF22, RF24). Cuando empieza la competición, Marta abre "Clasificación" y ve "A organización ocultou a clasificación" (RF9).
- En INSCRIPCION_ABIERTA, el organizador tiene cambios sin guardar en el formulario y toca el interruptor: el interruptor se guarda solo; los cambios del formulario siguen sin guardar; después pulsa "Gardar" y se guarda sin COMPETICION_MODIFICADA, porque el interruptor no sube la versión (RF22, RF24, D43).
- En BORRADOR, el organizador está en el paso 1 del asistente: arriba, antes del formulario, una tarjeta con "Mostrar clasificación"; lo apaga y se guarda al momento; luego pulsa "Seguinte" con normalidad, sin COMPETICION_MODIFICADA. En el paso 2 no hay interruptor (RF24, D42, D43).
- Al ocultar dos veces seguidas (dos pestañas del navegador del mismo organizador), la segunda se acepta sin cambios y Marta no recibe un segundo aviso (RF22, D58).
- Una petición del interruptor sin valor o con "si": PETICION_INVALIDA, sin cambios (RF22, D64).
- En EN_CURSO, el organizador apaga el interruptor en "Resultados": Marta, con "Clasificación" abierta, pasa en 3 segundos como máximo al texto de RF9; su "Puntos" sigue igual (RF9, RF23). Lo vuelve a encender: Marta vuelve a ver la lista (RF11).
- El organizador apaga el interruptor sin red: el interruptor sigue en "Visible" y aparece el error; los participantes siguen viendo la clasificación (RF24, D36).
- Con la clasificación oculta, una petición directa de Marta a la clasificación devuelve solo el estado y "oculta", sin posiciones ni nombres (RF5, D21).
- El organizador, con la clasificación oculta, sigue viendo en "Resultados" la tabla completa con posiciones y la ficha de cada equipo (RF24, D10).
- Otro organizador cambia los puntos de un bloque en EN_CURSO: CONFIGURACION_BLOQUEADA, como hoy. El interruptor sí funciona en ese mismo momento (RF22).
- Un monitor o un participante intenta cambiar la visibilidad: NO_AUTORIZADO; otra organización: COMPETICION_NO_ENCONTRADA (RF22).

"Finalizar" y publicar:
- Clasificación oculta: el organizador pulsa "Finalizar"; el diálogo trae la casilla "Ocultar a clasificación ata publicala" marcada; confirma: FINALIZADA y oculta. En "Resultados" ya no está el interruptor; aparece "A clasificación final aínda non está publicada" con "Publicar clasificación"; Marta ve "A clasificación final publicarase na entrega de premios" (RF25, RF26, RF9).
- Clasificación visible: la casilla aparece sin marcar, con la línea gris "A clasificación final quedará publicada e non se poderá volver ocultar."; el organizador la marca, la línea pasa a "Poderás publicala despois desde «Resultados».", y confirma: FINALIZADA y oculta (RF25, D40).
- Clasificación oculta: el organizador desmarca la casilla y confirma: FINALIZADA y publicada de forma definitiva; en "Resultados", "Clasificación publicada" sin control; Marta ve la "Clasificación final" (RF25, RF26).
- El organizador marca la casilla y cancela: no se envía nada; sigue EN_CURSO y la visibilidad no cambia (RF25).
- "Finalizar" falla por falta de red: la competición sigue EN_CURSO y la visibilidad como estaba (RF25, D27).
- En la entrega de premios, el organizador pulsa "Publicar clasificación": el diálogo "Publicar a clasificación final? Todo o mundo poderá vela e non se poderá volver ocultar."; cancela: nada cambia; confirma: el aviso desaparece y queda "Clasificación publicada" (RF26).
- Marta tiene "Clasificación" abierta con "A clasificación final publicarase na entrega de premios" cuando se publica: en 3 segundos como máximo ve la "Clasificación final" sin recargar (con el canal; sin canal, en 10 segundos como máximo) (RF30, RF23).
- Una petición directa del interruptor (ocultar o mostrar) en FINALIZADA: COMPETICION_FINALIZADA y nada cambia, esté oculta o publicada (RF22, D41, D62).
- Dos organizadores pulsan "Publicar clasificación" a la vez: los dos ven "Clasificación publicada", sin error; los participantes reciben un solo aviso (RF22, D35, D58).
- Organizadora A finaliza con la casilla sin marcar mientras el organizador B tiene "Resultados" abierto en EN_CURSO; B apaga el interruptor después: COMPETICION_FINALIZADA; el cliente de B muestra el aviso, vuelve a leer y muestra "Clasificación publicada" (RF22, RF24, D36, D37, D62).
- Organizadora A finaliza con la casilla marcada (oculta) mientras B tiene el interruptor de "Resultados" en "Oculta" desde EN_CURSO; B lo enciende: COMPETICION_FINALIZADA, la clasificación **no** se publica y B ve, tras releer, el aviso con "Publicar clasificación", que pide confirmación (RF22, D41).
- A cambió la visibilidad hace un momento desde otro navegador; B, con "Resultados" abierto, pulsa "Finalizar": el cliente relee antes de abrir el diálogo y la casilla aparece con el valor que dejó A, no con el que B tenía en pantalla (RF25, D47). Sin red en ese momento, el diálogo no se abre y se muestra el error (D68).
- Una petición directa de "Finalizar" sin el valor de la casilla: PETICION_INVALIDA; la competición sigue EN_CURSO (RF25, D65). La misma petición pidiendo FINALIZADA sobre una competición ya finalizada: TRANSICION_NO_PERMITIDA (D65).
- Una petición directa de "Publicar clasificación" en EN_CURSO: TRANSICION_NO_PERMITIDA (RF22, D63).
- Un mes después del San Granito, con la clasificación aún oculta, el organizador pulsa "Publicar clasificación": se publica (para la 011); los participantes ya no tienen sesión ni canal (RF22, RF26, D59). Si la petición de B llega antes que la de A, B la oculta y después "Finalizar" de A la deja como diga su casilla (visible): gana la última operación, en orden (RF22, D27).

Periodo de 15 días:
- San Granito finalizado el 12/06/2027 a las 21:00 (`fecha_fin`). El 13/06, Marta abre la aplicación con su sesión: va a "Clasificación" con la marca "Finalizada", la barra "Puntos · Clasificación" y la clasificación final (o el texto de RF9 si sigue oculta) (RF2, RF17, RF19).
- Marta abre un enlace guardado a "Bloques": llega a "Clasificación"; "Atrás" no vuelve a "Bloques" (RF2).
- Una petición directa de Marta para registrar el B1 en ese periodo: RESULTADOS_CERRADOS; para corregir su talla: EDICION_PARTICIPANTE_CERRADA (RF17).
- Lucía cambió de móvil: escribe el código de Rocainómanas, ve el equipo con "Marta · Lucía", sin "Unirme ao equipo" ni plazas libres; "Xa estou no equipo", elige "Lucía", escribe su PIN y entra a "Clasificación". El móvil viejo de Lucía pierde la sesión (RF18).
- Iago escribe el código de un equipo con una plaza libre: no se le ofrece "Unirme ao equipo"; una petición directa de alta da ENTRADA_CERRADA (RF18).
- Lucía falla el PIN 5 veces: PIN_BLOQUEADO, como siempre (RF18; RF37 de la 002).
- El organizador restableció el PIN de Lucía durante la competición y ella no llegó a usarlo: en el periodo de solo lectura, "Xa estou" con el PIN temporal le pide elegir un PIN nuevo, como siempre, y entra (RF18, D31).
- Lucía olvidó su PIN o tiene un bloqueo definitivo: no puede entrar; el organizador no tiene "Restablecer PIN" en FINALIZADA (INSCRIPCION_CERRADA, RF40 de la 002) (RF18, D31).
- El 27/06/2027 a las 23:59 (finalizado el 12/06 a las 21:00), Marta todavía entra y ve la clasificación final. El 28/06/2027 a las 00:00:00 (hora de España), Marta abre la aplicación y ve la pantalla de competición rematada; Lucía escribe el código y ve ENTRADA_CERRADA traducido (RF17, RF18, RF20, D34).
- Finalizado justo antes de medianoche, el 12/06/2027 a las 23:58 (hora de España; 21:58 en UTC): la fecha local es el 12/06 y el acceso vale hasta el 27/06/2027 a las 23:59:59. Finalizado el 13/06/2027 a las 00:30 (hora de España; todavía 12/06 a las 22:30 en UTC): la fecha local es el 13/06 y el acceso vale hasta el 28/06/2027 a las 23:59:59; el día se cuenta en hora de España, no en UTC (RF17, D34).
- Cambio de hora: una competición finalizada el 20/10/2027 a las 20:00 vale hasta el 04/11/2027 a las 23:59:59 hora de España (ya en horario de invierno, UTC+1; es decir, 22:59:59 en UTC), aunque el 31/10/2027 se atrase la hora. No se cuentan 15 × 24 horas (RF17, D34).
- Bonobo elimina el San Granito el 20/06: Marta ve la pantalla de sesión no válida; el código ya no vale (RF21).
- Lucía (individual, "Bloque de iniciación") cambia de móvil en el periodo: escribe su código, ve "Xa entrei antes" (no "Entrar"), escribe su PIN y entra a "Clasificación"; una petición directa de "Entrar" con el código de una persona que nunca entró: ENTRADA_CERRADA (RF18, D44).
- Marta, que dejó la bienvenida abierta desde INSCRIPCION_ABIERTA hasta después de finalizar, pulsa "Comprobar de novo": va a "Clasificación" con la marca "Finalizada", no a "Bloques" (RF3, RF19, D49). Igual con "Continuar como Marta" tras escribir el código en el periodo.
- En el periodo, Marta no ve su nombre ni su talla en ninguna pantalla salvo la cabecera; no hay "Os teus datos" (RF3, RF17, D52).
- Una competición en FINALIZADA sin `fecha_fin` (dato anómalo): la sesión responde SESION_FINALIZADA y el código ENTRADA_CERRADA, como pasado el plazo (RF17, D57).
- Con la clasificación ya publicada, Marta tiene "Clasificación" abierta el 27/06 a las 23:59 y no toca nada: a las 00:00:00 del 28/06 sigue viendo la clasificación final; al cambiar a "Puntos", SESION_FINALIZADA y la pantalla de competición rematada (RF30, D56).
- Con la clasificación ya publicada, una petición directa para abrir el canal de Marta: RESULTADOS_CERRADOS (RF13, RF30, D66).
- Marta abre la dirección de "Clasificación" en INSCRIPCION_ABIERTA: va a la bienvenida sin aviso; "Atrás" no vuelve a "Clasificación" (RF32, D69).

Paso a FINALIZADA en directo:
- Marta en "Bloques" cuando el organizador pulsa "Finalizar" (sin ocultar): llega el aviso y Marta pasa a "Clasificación final" con la marca "Finalizada" y la barra de dos pestañas; como ya está publicada, su móvil no vuelve a abrir el canal (RF16, D38).
- Marta pulsa "1" en el B9 justo después de finalizar: RESULTADOS_CERRADOS, el aviso, y "Clasificación" en modo final; el B9 no se guarda (RF16).

Inscripción:
- Iago abre "Unirme ao equipo" en INSCRIPCION_ABIERTA (San Granito, parejas): antes de "Entrar" ve, además del aviso del PIN y del texto de datos, "O nome do equipo e os seus puntos aparecerán na clasificación, á vista do resto de participantes da competición." (RF31).
- Antón entra en "Bloque de iniciación" (individual): en la pantalla de "Entrar", junto al texto de datos de la 004, ve "O teu nome e os teus puntos aparecerán na clasificación…", sin la palabra "equipo" (RF31, RF29, D44).
- En "Xa estou no equipo" y "Xa entrei antes" no aparece ese texto (RF31).

## Fuera de alcance

- Pantalla pública, dirección pública sin sesión, modo pantalla, carrusel y clasificación para invitados: **spec 011** (D1, D17). La 011 usará el interruptor, la publicación definitiva y los textos de ocultar de esta spec, y ampliará al público el texto informativo de RF31 (D33).
- El borrado de los datos personales a los 15 días y la exportación de datos (Fuera de alcance de la 002; D7c). Esta spec solo deja de aceptar la sesión y el código al terminar el plazo de D34; no borra nada. La futura spec del borrado deberá usar **el mismo plazo**: las 23:59:59 (Europe/Madrid) del día 15 después de la fecha local de `fecha_fin` (D60).
- Volver a ocultar una clasificación ya publicada en FINALIZADA (D29) y usar el interruptor en FINALIZADA (D41).
- Directo en las pantallas del monitor y en la edición de una prueba del organizador (D9; D23 de la 009), y actualización en directo del interruptor del organizador (D37).
- Ficha de otros equipos para el participante, buscador en la clasificación del participante, "N probas feitas" (D5) y posición en "Puntos" (D8).
- Criterio de desempate y clasificación general mezclando categorías (009).
- Animaciones de la clasificación (son de la 011, nivel 1, para la pantalla pública).
- "Unirme ao equipo" tras finalizar y restablecer el PIN en FINALIZADA (RF40 de la 002 sigue con INSCRIPCION_CERRADA; D31).
- Cola virtual, aviso de quenda y "Vías e cola" del boceto (fase 2).

## Criterios de aceptación

- El participante tiene la barra inferior de 4 pestañas con icono y texto en EN_CURSO (al menos 44 px, activa anunciada como página actual) y de 2 en el periodo de solo lectura, con la marca "Finalizada"; el control segmentado de la 008 desaparece (RF1 a RF3).
- "Clasificación" muestra todas las categorías con selector (la propia por defecto, oculto con una sola), una tarjeta por equipo con posición (con "Empate" en los empatados), nombre y "pts", la fila propia en naranja con "Vós" / "Ti", sin integrantes ni "probas feitas", con las reglas de orden y empates de la 009 (RF4 a RF8).
- La clasificación del participante no trae integrantes de otros equipos ni inscripciones individuales "Pendente" (el organizador sí las ve), con las posiciones calculadas sin ellas y sin huecos (D70); oculta, no trae ni posiciones ni nombres; el participante ve los textos de RF9 según el estado; "Puntos" no muestra la posición ni cambia al ocultar (RF4, RF5, RF9, RF10).
- Con el canal del participante, "Bloques", "Vías", "Puntos" y "Clasificación" se actualizan en 3 segundos como máximo (también la cabecera si cambia un nombre), sin aplicar ninguna relectura mientras hay una pulsación en curso, conservando categoría (salvo si cambia la del propio equipo), desplazamiento y foco; sin canal, consulta cada 10 segundos; sin ninguno, la línea "Sen conexión…"; el canal se abre con la cabecera, solo para su competición, agrupa los avisos (uno por segundo como mucho) y el móvil relee tras un retardo aleatorio; con la clasificación oculta no avisa de otros equipos; el mismo valor del interruptor y entrar en FINALIZADA no generan avisos; se cierra al perder la sesión, al finalizar y al publicar; en el periodo de solo lectura, con la clasificación oculta, el canal avisa de la publicación y el móvil la muestra sin recargar; con la clasificación ya publicada, el canal no se abre (RF11 a RF16, RF30, RF33).
- Hasta las 23:59:59 (hora de España) del día 15 después de la fecha local de `fecha_fin`, la sesión vale para leer (clasificación, "Puntos"; sin bienvenida ni "Os teus datos") y "Xa estou no equipo" ("Xa entrei antes" en individual) funciona con código, nombre y PIN (también con PIN temporal); "Unirme ao equipo" ("Entrar" en individual), "Restablecer PIN", registrar y corregir datos siguen cerrados; todas las formas de entrar llevan a "Clasificación"; desde las 00:00:00 del día siguiente, SESION_FINALIZADA y ENTRADA_CERRADA como hoy, y también si `fecha_fin` está vacía; la dirección de "Clasificación" fuera de su estado lleva a la pantalla que corresponde (RF17 a RF21, RF32).
- El organizador muestra u oculta la clasificación con el interruptor en BORRADOR (tarjeta arriba del paso 1), INSCRIPCION_ABIERTA (en "Datos básicos", fuera del formulario) y EN_CURSO (en "Resultados") sin CONFIGURACION_BLOQUEADA, con el estado en texto y sin subir la versión (sin COMPETICION_MODIFICADA al guardar después); el diálogo de "Finalizar" relee la visibilidad y trae la casilla con el estado real y la línea gris que explica qué pasará (D40), y aplica las dos cosas juntas; la petición sin un valor booleano de la casilla se rechaza con PETICION_INVALIDA; en FINALIZADA no hay interruptor: oculta, aviso fijo y "Publicar clasificación" con confirmación (operación propia, también pasados los 15 días); visible, "Clasificación publicada"; el servidor rechaza cualquier petición del interruptor en FINALIZADA con COMPETICION_FINALIZADA y el cliente relee; el organizador lo ve todo siempre (RF22 a RF26).
- El texto de datos de "Unirme ao equipo" y, en individual, el de "Entrar" dicen que el nombre y los puntos se ven en la clasificación (RF31).
- Textos nuevos en gallego en el catálogo, sin palabras de equipo en individual (RF29).
- Comprobado a mano en el navegador, en un móvil de 375 px: barra inferior y fila propia como en el boceto salvo las diferencias anotadas en "Contexto"; directo con dos navegadores (Lucía registra, Marta mira "Clasificación" y "Puntos"); ocultar con el interruptor y publicar tras finalizar con la clasificación abierta en el móvil.
- Los tests automáticos del servidor (JUnit) cubren al menos: clasificación del participante (todas las categorías, su equipo, sin integrantes, sin inscripciones "Pendente" y posiciones sin huecos (Antón Pendente, Brais y Carla a 0 → "1.º Brais · 2.º Carla"), estados permitidos y RESULTADOS_CERRADOS, oculta sin datos); interruptor en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO sin CONFIGURACION_BLOQUEADA y sin subir la versión, interruptor en FINALIZADA con COMPETICION_FINALIZADA (oculta y publicada, también con el mismo valor), PETICION_INVALIDA sin valor o con un valor no booleano, mismo valor sin error y sin aviso, credenciales y otra organización; "Publicar clasificación" en FINALIZADA (también pasado el plazo), ya publicada sin error, fuera de FINALIZADA con TRANSICION_NO_PERMITIDA; "Finalizar" con la casilla (marcada, desmarcada, sin valor o no booleana con PETICION_INVALIDA, fallo sin cambio de visibilidad); periodo de solo lectura (lecturas válidas, escrituras rechazadas, "Xa estou" y "Xa entrei antes" válidos también con PIN temporal y "Unirme" y "Entrar" con ENTRADA_CERRADA; `fecha_fin` vacía como plazo vencido; competición eliminada en el periodo con SESION_NO_VALIDA y CODIGO_NO_VALIDO (RF21); límite de las 23:59:59 y las 00:00:00 en hora de España, finalización entre las 00:00 y las 02:00 locales y un plazo que cruza el cambio de hora, con un reloj fijado en el test); canal del participante (cabecera, estados, avisos de su equipo y de la competición, con la clasificación oculta solo los de su equipo, agrupación de un aviso por segundo, aviso al ocultar, aviso de publicación en FINALIZADA y cierre tras él, rechazo con la clasificación publicada, sin aviso al pedir el mismo valor ni al entrar en FINALIZADA, nada hacia otras competiciones, cierre al finalizar, al perder la sesión y al terminar el plazo).
- Los tests automáticos del cliente cubren al menos: barra inferior (4 y 2 pestañas, activa); selector (propia por defecto, oculto con una), filas con "Vós" / "Ti", "Empate" y sin integrantes; textos de oculta por estado; "Puntos" sin posición; actualización al recibir un aviso (conservando categoría; salto a la categoría nueva si cambia la del propio equipo; cabecera con el nombre nuevo) tras el retardo aleatorio, y ninguna relectura (ni del aviso ni de la consulta cada 10 s) durante una pulsación en curso; consulta cada 10 s sin canal y línea "Sen conexión…" en "Clasificación" y, con su texto, en "Bloques", "Vías" y "Puntos" (D20); paso a "Clasificación final" al finalizar y al publicar; sesión que deja de valer con el canal abierto lleva a la pantalla que toca (RF14); sesión guardada en el periodo de solo lectura lleva a "Clasificación", también con "Continuar como", "Comprobar de novo" y tras EDICION_PARTICIPANTE_CERRADA (RF19); SESION_FINALIZADA borra la sesión y muestra la pantalla de competición rematada (RF20); redirección de "Bloques" y "Vías" en FINALIZADA y de "Clasificación" en INSCRIPCION_ABIERTA (RF32); en FINALIZADA publicada, el canal no se vuelve a abrir; casilla del diálogo de "Finalizar" según el estado releído y su línea de ayuda cambiando con ella; interruptor (tarjeta arriba del paso 1 en BORRADOR, fuera del formulario en "Datos básicos", estado en texto, desactivado mientras envía, vuelve atrás si falla, COMPETICION_FINALIZADA con aviso y relectura); en FINALIZADA, aviso con "Publicar clasificación", confirmación (envía la operación de publicar, no el interruptor) y "Clasificación publicada" sin interruptor; texto informativo de "Unirme ao equipo" y de "Entrar" (individual).

### Cambios sobre specs anteriores

Las specs anteriores no se editan; esta spec deja anotado qué sustituye:

**Spec 001**
- **RF34** (configuración bloqueada en EN_CURSO y FINALIZADA): **excepción explícita**: mostrar u ocultar la clasificación no es configuración y se permite en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO; en FINALIZADA solo con la operación "Publicar clasificación", y el interruptor se rechaza con COMPETICION_FINALIZADA (RF22, D11, D29, D41).
- **RF39** (diálogo de "Finalizar"): antes de abrirlo, el cliente relee la visibilidad; añade la casilla "Ocultar a clasificación ata publicala" y el paso a FINALIZADA aplica también la visibilidad (RF25). El servidor cambia en este punto (antes, RF39 era solo del cliente): la petición de pasar a FINALIZADA exige el valor booleano de la casilla (PETICION_INVALIDA si falta, D65). Se añade un diálogo del mismo estilo para "Publicar clasificación" (RF26).

**Spec 002**
- **RF18** (texto de datos de "Unirme ao equipo"): añade que el nombre y los puntos se muestran en la clasificación al resto de participantes (RF31, D33).
- **RF19** (ENTRADA_CERRADA en FINALIZADA): durante el periodo de solo lectura (D34), la consulta del código y "Xa estou no equipo" vuelven a funcionar; "Unirme ao equipo" sigue con ENTRADA_CERRADA (RF18, D7b).
- **RF20** (la sesión deja de valer al pasar a FINALIZADA): pasa a valer solo para leer hasta el final del día 15 después de `fecha_fin` (D34); después, SESION_FINALIZADA (RF17, D7).
- **RF21** (solo datos de su equipo): el participante puede leer además la clasificación pública de su competición (posición, nombre y puntos de cada equipo) (RF4, D15).
- **RF28** ("Continuar como <nome>"): en el periodo de solo lectura lleva a "Clasificación" (RF3, RF19, D49).
- **RF29** (pantalla de competición rematada al recibir SESION_FINALIZADA): solo pasado el plazo (o con `fecha_fin` vacía, D57); antes, la sesión lleva a "Clasificación" (RF19, RF20).
- **RF34** (orden de errores del participante): en el periodo de solo lectura, SESION_FINALIZADA no se da y las escrituras terminan en RESULTADOS_CERRADOS o EDICION_PARTICIPANTE_CERRADA (RF17).
- **RF42** (la cabecera no se actualiza en directo): con el canal del participante, los datos y la cabecera (también si cambia un nombre) se releen solos en EN_CURSO (RF11, D55).

**Spec 003**
- **RF20** (versión de la competición): el interruptor y "Publicar clasificación" **no suben** la versión; "Finalizar" sí, como todo cambio de estado (RF22, D43).

**Spec 004**
- **RF10** ("Entrar" y "Xa entrei antes"): en el periodo de solo lectura, "Xa entrei antes" funciona y "Entrar" se rechaza con ENTRADA_CERRADA y no se ofrece (RF18, D44); "Continuar como <nome>" lleva a "Clasificación" (D49). El texto de datos de "Entrar" añade el de privacidad individual de RF31 (D44).

**Spec 006**
- **RF2 y RF7** (asistente en BORRADOR): arriba del paso 1, fuera del formulario, una tarjeta con el interruptor "Mostrar clasificación", que se guarda al momento (RF24, D42). **RF13** ("Datos básicos" en INSCRIPCION_ABIERTA): el interruptor, fuera del formulario.
- **RF6** (vista desactualizada): COMPETICION_FINALIZADA (interruptor) se añade a la lista; TRANSICION_NO_PERMITIDA ya estaba (también para "Publicar clasificación") (D62, D63).
- **RF10** (cambios sin guardar): el interruptor no cuenta como cambio sin guardar (RF24).
- **RF12** (botón de estado): "Finalizar" relee la visibilidad antes de abrir el diálogo; si falla, el error se muestra como los demás del botón de estado (D47, D68).
- **Fuera de alcance** ("si la spec de clasificación permite que el código siga sirviendo… caducará 15 días después"): se concreta aquí (RF17, RF18, D34).

**Spec 005**
- **RF19 y RF21** (pantallas del participante sin directo): pasan a actualizarse solas (RF11, RF12).

**Spec 008**
- **D47 y RF23** (control segmentado "Bloques · Vías · Puntos"): sustituidos por la barra inferior de 4 pestañas (RF1, D2).
- **RF9 y D10** (pantalla de competición rematada al pasar a FINALIZADA): solo pasado el plazo (RF20); el texto "Xa non se poden rexistrar resultados nin entrar con este código" sigue siendo cierto entonces. **D17** (aviso de la pantalla del código): igual, solo pasado el plazo.
- **D34** (marcas solo en la bienvenida y la pantalla rematada): la marca "Finalizada" aparece también en "Clasificación" y "Puntos" en el periodo de solo lectura (RF2).
- **D19** (EDICION_PARTICIPANTE_CERRADA lleva a "Bloques") y **"Comprobar de novo"** de la bienvenida: en el periodo de solo lectura llevan a "Clasificación" (RF3, RF19, D49).
- **Fuera de alcance** de la 008 (directo y posición): el directo entra aquí; la posición, solo en "Clasificación" (D8).

**Spec 009**
- **D14** (`clasificacion_oculta` no se gestiona): se gestiona aquí; al organizador sigue sin afectarle lo que ve en la clasificación (D10).
- **D1 y Fuera de alcance** ("posición del participante en su pantalla Puntos"): la posición va en la pestaña "Clasificación", no en "Puntos" (D8).
- **RF15** (canal solo para organizadores): hay además un canal del participante (RF13, RF30); el del organizador no cambia.
- **RF6 / RF18** ("Resultados" en FINALIZADA): añade el aviso con "Publicar clasificación" o el texto "Clasificación publicada" (RF26); en EN_CURSO, el interruptor junto al título (RF24).
- **D22 y D36** (inscripciones "Pendente" en la clasificación): siguen igual para el organizador; en la clasificación del participante no aparecen y las posiciones se calculan sin ellas (RF4, RF8, D45, D70).

**No cambian:** el cálculo de la clasificación del organizador, las pantallas y botones del monitor, el contenido de "Bloques", "Vías" y "Puntos" (salvo la barra y el directo), la bienvenida en INSCRIPCION_ABIERTA, los plazos de la 009, la duración y no revocación del token del organizador, "Restablecer PIN" (RF40 de la 002) y los códigos de error existentes (se añade uno: COMPETICION_FINALIZADA, D62; CLASIFICACION_PUBLICADA de la v3 desaparece).

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que revisar (`memoria2.md`):
- **6.4, punto de la clasificación** ("…a difunde de inmediato a todos os móbiles e á pantalla pública"): la difusión llega ya al organizador y a los móviles de los participantes; la pantalla pública, en la 011. Añadir que la organización puede ocultar la clasificación (en directo siempre, nunca hasta la entrega de premios, o a mano), que tras finalizar publicarla es definitivo y que "Puntos" siempre se ve.
- **Figura 2** (clasificación en el móvil): indicar las diferencias con el boceto (cabecera del participante, "pts", sin "probas feitas", cuatro pestañas en la barra inferior; "Vías e cola" es de la fase 2).
- **Figura 6** ("pode ocultar a clasificación da pantalla"): ocultar afecta también a los móviles de los participantes y se hace con un interruptor que funciona en cualquier estado antes de finalizar; al finalizar, la casilla "Ocultar a clasificación ata publicala"; después, "Publicar clasificación", con confirmación y sin vuelta atrás (el interruptor ya no existe en FINALIZADA).
- **Al finalizar (punto 5 del despliegue)**: los participantes pueden consultar la clasificación final y sus puntos (no sus datos) hasta el final del día 15 después de finalizar (hora de España), también desde otro móvil con el código, el nombre y el PIN (en individual, el código y el PIN con "Xa entrei antes").
- **6.2 o 6.4, directo**: si se describe el canal, mencionar que los avisos se agrupan (uno por segundo como mucho) y que cada móvil espera un momento al azar antes de releer, para que una competición con muchos móviles no cargue el servidor a la vez (D48).
- **6.8, información y conservación limitada**: el texto informativo de la inscripción ya avisa de que el nombre del equipo (en individual, el de la persona) y sus puntos se ven en la clasificación por el resto de participantes (en la 011 se ampliará al público); el acceso de lectura termina al final del día 15 después de finalizar, el mismo plazo que deberá usar el borrado de los datos personales (que se implementa en otra spec, D60). Las inscripciones individuales aún sin entrar ("Pendente") no se muestran a los participantes (D45).
- **6.6, casos de prueba**: valorar "Clasificación oculta" (el participante ve el texto y la API no devuelve posiciones), "Publicación definitiva" (el interruptor en FINALIZADA da COMPETICION_FINALIZADA; solo "Publicar clasificación", con confirmación) y "Acceso tras finalizar" ("Xa estou" sí, "Unirme" no; cerrado a las 00:00 del día 16).

### Códigos de error

Un código nuevo, **COMPETICION_FINALIZADA** (D62, aceptado por Jorge), que sustituye a CLASIFICACION_PUBLICADA de la v3 (ese código no existe); el resto, existentes. Los usos de PETICION_INVALIDA, TRANSICION_NO_PERMITIDA y RESULTADOS_CERRADOS marcados con D63 a D66 también están aceptados:

| Código | Cuándo | RF |
| --- | --- | --- |
| SESION_NO_VALIDA (002) | Sesión de participante inexistente o sustituida en la clasificación, el canal o cualquier operación del participante; también con la competición eliminada en el periodo de solo lectura | RF4, RF13, RF14, RF21 |
| SESION_FINALIZADA (002) | Operaciones del participante pasado el plazo de D34, o en FINALIZADA con `fecha_fin` vacía (D57) | RF17, RF20 |
| RESULTADOS_CERRADOS (005) | Clasificación o canal del participante en BORRADOR o INSCRIPCION_ABIERTA; canal del participante en FINALIZADA con la clasificación ya publicada (D66); registrar o borrar en el periodo de solo lectura | RF4, RF13, RF16, RF17, RF30, RF32 |
| EDICION_PARTICIPANTE_CERRADA (002) | Corregir sus datos en el periodo de solo lectura | RF17 |
| ENTRADA_CERRADA (002) | "Unirme ao equipo" y "Entrar" (individual) en FINALIZADA; consulta, "Xa estou" y "Xa entrei antes" pasado el plazo o con `fecha_fin` vacía | RF18 |
| CODIGO_NO_VALIDO (002) | Código de una competición eliminada en el periodo de solo lectura | RF21 |
| NO_AUTENTICADO / NO_AUTORIZADO (001) | Interruptor o "Publicar clasificación" sin credencial / con un monitor o un participante | RF22 |
| PETICION_INVALIDA (001) | Interruptor sin valor o con un valor que no es verdadero o falso (D64); "Finalizar" sin el valor de la casilla o no booleano (D65) | RF22, RF25 |
| COMPETICION_NO_ENCONTRADA (001) | Interruptor o "Publicar clasificación" sobre una competición inexistente o de otra organización | RF22 |
| TRANSICION_NO_PERMITIDA (001) | "Publicar clasificación" fuera de FINALIZADA (D63) | RF22 |
| **COMPETICION_FINALIZADA (nuevo, 409)** | Cualquier petición del interruptor con la competición en FINALIZADA, pida el valor que pida (D41, D62). De vista desactualizada en el cliente | RF22, RF24 |

Orden de errores:
- Clasificación y canal del participante: SESION_NO_VALIDA → SESION_FINALIZADA → RESULTADOS_CERRADOS.
- Escrituras del participante en el periodo de solo lectura: SESION_NO_VALIDA → (SESION_FINALIZADA, solo pasado el plazo) → RESULTADOS_CERRADOS o EDICION_PARTICIPANTE_CERRADA → el resto como hoy.
- Interruptor: NO_AUTENTICADO → NO_AUTORIZADO → PETICION_INVALIDA (como RF20 de la 003, D64) → COMPETICION_NO_ENCONTRADA → COMPETICION_FINALIZADA. Nunca CONFIGURACION_BLOQUEADA.
- "Publicar clasificación": NO_AUTENTICADO → NO_AUTORIZADO → COMPETICION_NO_ENCONTRADA → TRANSICION_NO_PERMITIDA. Nunca CONFIGURACION_BLOQUEADA.
- "Finalizar" (cambio de estado): el orden actual, con PETICION_INVALIDA por la casilla **después** de TRANSICION_NO_PERMITIDA y antes de cambiar nada (D65).
- Entradas con código: sin cambios (RF34 de la 002); ENTRADA_CERRADA se da según RF18.

## Preguntas abiertas

Ninguna. Los criterios del planner de la v4 (D62 a D69) están aceptados por Jorge (23/11/2026).

Registro de la pregunta de la v4, respondida por Jorge (23/11/2026):
- **P9 (posiciones sin las inscripciones "Pendente"):** propuesta aceptada (sin huecos); ver D70, RF4 y RF8.

Registro de la revisión QA de la v3 (reviewer, 23/11/2026), todas las respuestas aceptadas por Jorge (23/11/2026):
- **QA1** (se podía publicar sin confirmación desde un interruptor desactualizado en FINALIZADA): dos operaciones; el interruptor se rechaza en FINALIZADA; ver D41, D62, RF22, RF26.
- **QA2** (en BORRADOR no hay "Datos básicos"): tarjeta propia arriba del paso 1; ver D42, RF24; cambio sobre la 006.
- **QA3** (versión): el interruptor no sube la versión; ver D43, RF22; cambio sobre RF20 de la 003.
- **QA4** (individual): "Entrar" cerrado y "Xa entrei antes" abierto; texto de privacidad en "Entrar"; ver D44, RF18, RF31; cambio sobre la 004.
- **QA5** ("Pendente"): no aparecen en la clasificación del participante; ver D45, RF4, RF8; nueva pregunta P9.
- **QA6** (canal en FINALIZADA publicada): se rechaza; entrar en FINALIZADA no avisa; ver D46, D66, RF13, RF30.
- **QA7** (casilla de "Finalizar"): obligatoria y booleana; relectura al abrir el diálogo; ver D47, D65, D68, RF25.
- **QA8** (avalancha de relecturas): agrupación y retardo aleatorio; ver D48, D67, RF33.
- **QA9** (relecturas en el periodo de solo lectura): llevan a "Clasificación"; ver D49, RF3, RF19; cambios sobre la 002 y la 008.
- **QA10** (contradicción RF12/D26): a favor de D26; ver D50, RF12.
- **QA11** (canal con la clasificación oculta): solo su equipo, visibilidad y estado; ver D51, RF13.
- **QA12** ("Os teus datos" en los 15 días): no se ven; ver D52, RF3, RF17.
- **QA13** (dirección de "Clasificación" fuera de su estado): ver D53, D69, RF32.
- **QA14** (cambio de categoría): el selector salta a la nueva; ver D54, RF11.
- **QA15** (cabecera en directo): ver D55, RF11.
- **QA16** (fin del plazo con la app abierta): aceptable; ver D56, RF30.
- **QA17** (`fecha_fin` vacía): sin acceso; ver D57, RF17.
- **QA18** (códigos del interruptor; mismo valor sin aviso): ver D58, D62 a D64, RF13, RF22.
- **QA19** (publicar pasados los 15 días): a propósito; ver D59, RF22, RF26.
- **QA20** (plazo del borrado): ver D60 y "Fuera de alcance".
- **QA21** (tests que faltaban): ver D61 y "Criterios de aceptación".

Registro de la pregunta de la v2, respondida por Jorge (23/11/2026):
- **P8 (aviso en el diálogo de "Finalizar"):** propuesta aceptada; ver D40 y RF25.

Registro de las preguntas de la v1, respondidas por Jorge (23/11/2026):
- **P1 (dónde va el interruptor):** ubicación propuesta aceptada, pero como interruptor (*toggle*) con "Visible" / "Oculta" en texto, no como botón; ver D28.
- **P2 (publicar):** cambia la propuesta: en FINALIZADA desaparece el interruptor y publicar es definitivo, con confirmación; ver D29 (y D35, D39, criterios del planner).
- **P3 (directo en FINALIZADA):** propuesta aceptada; ver D30 (y D38).
- **P4 (PIN en los 15 días):** propuesta aceptada; ver D31.
- **P5 ("Empate"):** propuesta aceptada; ver D32.
- **P6 (privacidad):** cambia la propuesta: el texto informativo cambia ya en la 010; ver D33 y RF31.
- **P7 (15 días):** cambia la propuesta: hasta las 23:59:59 hora de España del día 15, no a la hora exacta; ver D34.
