# 008 - Pantallas do participante: os teus datos, estado da competición e botóns de nivel

Estado: aprobada

## Versiones

- **v1** (17-18/11/2026): aprobada. Datos en solo lectura con "Editar", estado de la competición, botones "<nombre corto> · <puntos> pts" en filas de como máximo 3.
- **v2** (19/11/2026): **aprobada por Jorge (19/11/2026).** Cambio de requisitos que viene de los **bocetos nuevos de Jorge** del participante, que sustituyen visualmente a los anteriores: `bocetos/Bloques.jpg` y `bocetos/Vias.jpg` (en esta carpeta). Cambia: botones de nivel sin puntos en las tres pantallas, nuevo diseño de "Bloques", "Vías" y "Puntos" (tarjetas, resumen con barra de progreso, etiquetas de puntos) y nueva cabecera sin la marca "En curso". Decisiones D30 a D36 y, tras las respuestas de Jorge a las preguntas de la v2 (19/11/2026), D41 a D46; las de la v1 que contradicen quedan ~~tachadas~~ o anotadas como sustituidas. No quedan preguntas abiertas (registro al final). `plan.md` y `tasks.md` están en la v2.
- **Precisiones a la v2** (19/11/2026, tras el plan v2; la spec sigue aprobada): (1) el logotipo "Klasifika" ya existía al pie de todas las pantallas del participante y con el naranja de la paleta; se queda como está, y D45, D46 y RF22 se corrigen para decirlo (no hay código que tocar); (2) Jorge decide que las pestañas "Bloques · Vías · Puntos" pasan a control segmentado como en los bocetos (D47, RF23).

## Contexto

Con las specs 002, 004 y 005 (ya fusionadas en `develop`), el participante entra con su código y su PIN y:
- en INSCRIPCION_ABIERTA ve la bienvenida: una tarjeta con la competición, el equipo, la categoría y los integrantes, y debajo el formulario "Os teus datos" con el nombre y la talla **ya abierto y con "Gardar"** (en individual, el nombre en solo lectura con "Se o teu nome non está ben, avisa á organización.");
- en EN_CURSO va directo a "Bloques", con las pestañas "Bloques · Vías · Puntos";
- en FINALIZADA su sesión ya no vale y ve "A competición rematou e xa non se pode entrar." (RF29 de la 002).

Al probar la aplicación con los datos del San Granito, Jorge detecta tres problemas:
1. **El formulario abierto nada más entrar confunde.** Marta entra en la bienvenida y lo primero que ve es un campo editable con su nombre y un botón "Gardar", como si tuviese que hacer algo. Quiere ver sus datos en solo lectura y un botón "Editar" que abra el formulario con "Gardar" y "Cancelar".
2. **No se sabe en qué estado está la competición ni qué hacer.** En INSCRIPCION_ABIERTA la bienvenida muestra un par de datos, pero no dice que la competición aún no empezó ni qué pasará después. Quiere un indicador del estado con una explicación de qué significa y qué tiene que hacer el participante.
3. **Los botones de nivel no dicen qué es el número.** "1.º · 10" no deja claro que 10 son puntos. ~~Quiere "1.º · 10 pts"~~ (v1). **v2:** tras dibujar los bocetos nuevos, Jorge prefiere quitar los puntos de los botones (solo "1", "2", "3+" en el participante; "1.º", "Zona 2"… en el organizador y el monitor) y mostrar los puntos aparte, en una etiqueta de cada bloque o vía ("+10 pts"). Los botones siguen ocupando todo el ancho, repartidos a partes iguales.

Y en la v2, con los bocetos nuevos, Jorge rediseña las pestañas del participante:
4. **"Bloques" y "Vías" se leen mejor por tarjetas.** Cada bloque o vía en su tarjeta, con su número a la izquierda y una etiqueta a la derecha ("+10 pts" o "Sen facer"), y arriba una tarjeta de resumen con el progreso ("2 de 10 bloques feitos", barra) y los puntos propios.
5. **En "Bloques" y "Vías" cada uno mira lo suyo.** El total del equipo y los resultados de la compañera pasan a verse solo en "Puntos".
6. **La cabecera da más protagonismo al nombre** y deja de mostrar "En curso" (si la persona ve las pestañas, la competición ya está en curso).

Ejemplo del San Granito (v2): Marta (Rocainómanas, Mixta) entra en mayo con el código de su equipo. Ve "Inscrición aberta" y "A competición aínda non empezou…", sus datos ("Nome: Marta", "Talla de camiseta: M") y "Editar"; pulsa "Editar", cambia la talla a S y pulsa "Gardar": vuelve a la vista de solo lectura con "Talla de camiseta: S" y "Datos gardados.". El día del San Granito, con la competición EN_CURSO, abre la aplicación: arriba, "Marta" en grande y la etiqueta "Rocainómanas"; en "Bloques", la tarjeta "Progresión en bloques" con "0 de 10 bloques feitos", "0 pts" y la barra vacía; debajo, "Toca outra vez un botón marcado para desfacelo"; y cada bloque en su tarjeta, "B1" con la etiqueta gris "Sen facer", "Número de intentos:" y tres botones a todo el ancho: "1", "2", "3+". Encadena el B1 a la primera: el botón "1" se pone verde oscuro, la etiqueta pasa a "+10 pts" y el resumen, a "1 de 10 bloques feitos" y "10 pts".

Los puntos de los ejemplos (10, 8 y 5 en los bloques, como en la 005; 5, 10, 20… en las vías) son ilustrativos: en la aplicación siempre salen de PUNTUACION, la configuración de cada competición. Los números de intentos distintos por bloque del boceto `Bloques.jpg` (B3 con 5, B4 con 1) y el "Top" de una vía del boceto `Vias.jpg` también son solo ejemplos (D36).

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 007):
- El participante solo corrige su nombre y su talla en INSCRIPCION_ABIERTA; en EN_CURSO, EDICION_PARTICIPANTE_CERRADA; en FINALIZADA, SESION_FINALIZADA (RF30 de la 002). La talla es opcional y solo XS, S, M, L, XL o XXL (RF17 de la 002).
- En individual el participante no corrige su nombre, solo la talla; el servidor ignora el nombre que llegue (RF12 de la 004). Tampoco se habla de equipo, integrantes ni plazas (RF9 de la 004).
- El participante no cambia su PIN por su cuenta (Fuera de alcance de la 002): solo elige uno nuevo tras un PIN temporal (RF38 de la 002). Por eso "Editar" no incluye el PIN.
- La competición avanza BORRADOR → INSCRIPCION_ABIERTA → EN_CURSO → FINALIZADA, sin retroceder (RF19 de la 001). El participante solo puede tener sesión en INSCRIPCION_ABIERTA y EN_CURSO: en BORRADOR no hay códigos y en FINALIZADA la sesión deja de valer (RF19 y RF20 de la 002).
- La pantalla del participante no se actualiza en directo: refleja la última lectura (RF42 de la 002; el directo es de la spec de clasificación, 009).
- Los puntos no se guardan: los de cada nivel salen de PUNTUACION y los manda el servidor (RF12 de la 005). Nada fijo en el cliente.
- El número de intentos que puntúan es de la competición, igual para todos sus bloques (spec 003/005); por eso todos los bloques de una competición tienen los mismos botones (D36).
- Nombres cortos de los niveles de RF37 de la 005: "k.º", "N.º+", "Top" (1 intento), "Zona k", "Sen zona". En las vías no existe "Top".
- Elementos táctiles de al menos 44 px y sin desplazamiento horizontal en un móvil de 375 px (memoria 6.5; RF11 de la 007). Textos en gallego, desde el catálogo, con formas neutras con el participante (RF37 de la 001, RF26 de la 002).

Tablas afectadas: **ninguna**.

**El servidor no cambia (comprobado en el código).** Los datos de la bienvenida ya traen el estado de la competición (`estadoCompeticion`), si la edición está permitida (`edicionPermitida`), el nombre, la talla y la modalidad; la corrección de los datos propios ya existe (RF30 de la 002, RF12 de la 004); los niveles con sus puntos ya llegan a las tres pantallas que usan los botones; y los resultados del participante ya traen, por persona, cada resultado con sus puntos, los subtotales de bloques y vías, el total y el total del equipo. Todo es presentación en el cliente.

### Decisiones tomadas

Decisiones de Jorge (17/11/2026), ya cerradas. Las marcadas como ~~tachadas~~ quedan sustituidas, del todo o en parte, por las decisiones posteriores (D16 en adelante y, en la v2, D30 en adelante):
- D1 (datos del participante): la bienvenida muestra los datos en **solo lectura** y un botón **"Editar"** que abre el formulario con el nombre y la talla y los botones **"Gardar"** y **"Cancelar"**. En individual, el formulario solo permite cambiar la talla (RF12 de la 004).
- D2 (estado): el participante ve un **indicador del estado** de su competición con un texto que explica qué significa y qué tiene que hacer. (v2: en la bienvenida y en la pantalla de competición rematada; en "Bloques", "Vías" y "Puntos" ya no hay marca, D34.)
- ~~D3~~ (texto de los botones: `<nombre corto> · <puntos> pts`): **sustituida por D30** (v2): los botones no llevan puntos.
- ~~D4~~ (disposición de los botones; sustituida en parte por D16): se mantiene que ocupan todo el ancho, se reparten a partes iguales, como máximo 3 por fila y al menos 44 px de alto. ~~Con el texto en dos líneas cuando hay más de 3~~ (D30). ~~"En pantallas anchas, todos en una fila y el texto en una línea"~~: desaparece (D16).

Respuestas de Jorge a las preguntas de la primera versión (17/11/2026), ya cerradas:
- ~~D5~~ (corte del móvil en 600 px): **eliminada** para los botones (D16). No hay corte por ancho de pantalla en esta spec.
- D6 (cuatro botones): dos filas de 2. ~~Si con 3 o menos el texto no cabe en una línea, pasa a dos líneas; no se reduce la letra.~~ (v2, D30: los textos de los botones son cortos y van siempre en una línea.)
- ~~D7~~ (marca "En curso" en la cabecera de "Bloques", "Vías" y "Puntos"): **sustituida por D34** (v2): la cabecera no lleva marca.
- D8 (comprobar si ya empezó): en INSCRIPCION_ABIERTA, un botón "Comprobar de novo" vuelve a leer los datos y, si la competición ya está EN_CURSO, lleva a "Bloques". Descartado: solo un texto que pida volver a abrir la aplicación. El detalle lo fija D18.
- D9 ("pts" en todas partes): "pts" va en todos los textos donde un nivel aparece junto a sus puntos con el patrón "<nivel> · <puntos>": la ficha del organizador ("Marta: 1.º intento · 10 pts"). ~~Los botones~~ (D30) ~~y "Vías" del participante ("Feita, Zona 1 · 5 pts")~~ (v2: "Vías" pasa a etiquetas, D33). La abreviatura es invariable: "1 pts", "0 pts". ~~Los números sueltos bajo un título que ya dice "puntos" no cambian (D13, D14).~~ (v2: ver D35.)
- D10 (pantalla de competición rematada): marca "Finalizada" y el texto "A competición rematou. Xa non se poden rexistrar resultados nin entrar con este código. Grazas por participar!", sin el nombre de la competición. Solo en esa pantalla (D17).
- D11 ("Gardar" sin cambios): se envía igualmente y muestra "Datos gardados."; el servidor deja los datos como estaban. Descartado: desactivar "Gardar" hasta que haya cambios, que obliga a explicar por qué el botón no responde.
- D12 (foco): al abrir "Editar", el foco va al primer campo editable.

Respuestas de Jorge a las preguntas de la segunda versión (18/11/2026), ya cerradas:
- ~~D13~~ (pantalla "Puntos" y totales de "Bloques" sin "pts"): **sustituida por D35** (v2): "Os teus puntos" y "Equipo" desaparecen de "Bloques" (D32) y "Puntos" pasa al estilo nuevo, con "pts".
- D14 (resumen de la configuración del organizador): **sin "pts"**. "Puntos dos bloques: 1.º intento: 10 · 2.º intento: 8 · 3.º intento ou máis: 5" no cambia: la etiqueta ya dice "Puntos" y el formato es otro.
- D15 (textos de estado): los textos de RF6 para parejas e individual quedan confirmados tal como están.

Decisiones de Jorge tras la revisión QA (18/11/2026), ya cerradas:
- D16 (regla única de los botones, QA1): **sin corte de 600 px**. En las tres pantallas (participante, monitor y organizador) y en cualquier ancho: como máximo 3 botones por fila; 1 a 3 en una fila; 4 → 2 + 2; 5 → 3 + 2; 6 → 3 + 3; cada fila a todo el ancho y con los botones a partes iguales. ~~Texto en una línea con 3 o menos botones y en dos líneas con más de 3; si con 3 o menos no cabe en una línea, dos líneas, sin reducir la letra.~~ (v2, D30: siempre una línea.) El ancho que cuenta es el del contenedor de los botones, no el de la pantalla. Sustituye a D4 (en pantallas anchas, todos en una fila) y a D5.
- D17 (texto de competición rematada separado, QA3): el aviso de la pantalla del código cuando la sesión guardada recibe SESION_FINALIZADA conserva su texto actual ("A competición rematou e xa non se pode entrar.") y no lleva marca. El texto nuevo de D10 y la marca "Finalizada" van solo en la pantalla de competición rematada.
- D18 ("Comprobar de novo", QA4): mientras lee, el botón está desactivado y dice "Comprobando…" (no admite doble pulsación). Si ya está EN_CURSO, lleva a "Bloques"; si sigue en INSCRIPCION_ABIERTA, aviso breve "A competición aínda non empezou."; sin conexión, "Non se puido comprobar. Revisa a conexión." y se queda en la bienvenida; con SESION_FINALIZADA o SESION_NO_VALIDA, a sus pantallas, como en el resto de la aplicación. **El botón no se muestra mientras el formulario de "Editar" está abierto**, para no perder lo escrito.
- D19 (EDICION_PARTICIPANTE_CERRADA, QA5): el cliente vuelve a leer los datos y lleva a "Bloques" con el aviso; si la relectura falla, se aplican los mismos casos que en D18. Que "Bloques" muestre un aviso que llega de otra pantalla es nuevo (cambia RF19 de la 005), y también lo es la navegación desde la bienvenida a "Bloques" por "Comprobar de novo" y por este error.
- D20 (nombre en individual, QA9): "Se o teu nome non está ben, avisa á organización." aparece **solo dentro de "Editar"**, no en la vista de solo lectura.
- ~~D21~~ (cabecera "<nome> · <equipo>" a la izquierda y marca "En curso" a la derecha, QA6): **sustituida por D34** (v2). Se mantiene de D21 que, si un texto no cabe, pasa a dos líneas, sin "…".
- D22 (colores de la marca, QA13; acotada en la v2 por D34): "Inscrición aberta", azul; "Finalizada", gris. ~~"En curso", verde~~ (ya no hay marca "En curso"). El texto siempre visible: el estado nunca se comunica solo con el color.
- D23 (número de la prueba, QA17): los botones van **debajo** del número de la prueba y tienen todo el ancho. (v2: en "Bloques" del participante, "B1" va arriba a la izquierda de la tarjeta, con la etiqueta de puntos a la derecha, y debajo "Número de intentos:" y los botones, como en el boceto `Bloques.jpg`; en el organizador y el monitor, sin cambios.)

Criterios del planner tras la revisión QA (sin cambiar decisiones):
- ~~D24~~ (QA7, la marca "En curso" solo cuando la pantalla ha cargado bien): **obsoleta** (v2, D34: ya no hay marca "En curso").
- D25 (QA8): mientras se envía "Gardar", "Cancelar" también está desactivado.
- D26 (QA10): sin `edicionPermitida` no hay "Editar", y el texto "Os datos xa non se poden modificar porque a competición empezou." desaparece de la bienvenida (con la navegación de RF6 y RF4 ya no hace falta); el mismo texto sigue como traducción del error EDICION_PARTICIPANTE_CERRADA.
- D27 (QA11): "Datos gardados." desaparece al pulsar "Editar" o "Comprobar de novo"; un aviso que llegó de otra pantalla (por ejemplo, RESULTADOS_CERRADOS) desaparece al refrescar con "Comprobar de novo".
- D28 (QA12): en la bienvenida, la marca de estado y su texto van arriba del todo, antes de la tarjeta de la competición; en la pantalla de competición rematada, la marca va encima del texto.
- D29 (QA2): los tests automáticos del cliente comprueban la estructura de los botones (filas, número de botones por fila, clases, texto), no el aspecto: la disposición visual real (a todo el ancho, a partes iguales, sin desbordar) se comprueba a mano en el navegador, en un móvil de 375 px y en el ordenador.

Decisiones de Jorge sobre los bocetos nuevos (v2, 19/11/2026), ya cerradas:
- D30 (botones sin puntos, sustituye a D3 y a la parte de "dos líneas" de D4, D6 y D16): ningún botón de nivel lleva puntos, en las tres pantallas. En "Bloques" del participante, solo el número de intentos: "1", "2", "3+" (el último, "N+"; con 1 intento, "Top"), con la etiqueta "Número de intentos:" encima. En "Resultados" del organizador y en el registro de vía del monitor: los nombres cortos de RF37 de la 005 sin puntos ("1.º", "2.º", "3.º+", "Top", "Zona 1", "Zona 2", "Sen zona"). Se mantiene la regla de filas de D16; el texto va siempre en una línea. Estilo píldora como en el boceto: gris sin marcar y verde oscuro (color principal) marcado. Queda obsoleta la decisión P1 del plan v1 (toda la fila a dos líneas).
- D31 (tarjeta de cada bloque): cada bloque en su tarjeta, "B1" a la izquierda y a la derecha una etiqueta: verde "+10 pts" si está hecho (los puntos de su nivel, de PUNTUACION) o gris "Sen facer" si no.
- D32 (resumen de "Bloques"): tarjeta "Progresión en bloques" con "2 de 10 bloques feitos", los puntos propios en una etiqueta a la derecha ("18 pts") y una barra de progreso (hechos / total). Solo los puntos propios: desaparecen "Os teus puntos" y el total del equipo de "Bloques". La ayuda "Toca outra vez un botón marcado para desfacelo" va en una línea gris de letra pequeña entre la tarjeta de resumen y la primera tarjeta de bloque, fuera de cualquier tarjeta.
- D33 ("Vías"): mismo resumen ("Progresión en vías", "2 de 5 vías feitas", puntos propios, barra). Cada vía en su tarjeta con **solo el resultado de quien mira** (no el de la compañera): el nombre del nivel en gris ("Zona 2") y la etiqueta verde "+10 pts", o la etiqueta gris "Sen rexistrar". "Sen zona" cuenta como feita y se muestra "Sen zona" + "+0 pts". "Sen facer" (bloques) y "Sen rexistrar" (vías) son textos distintos a propósito. En las vías no hay "Top".
- D34 (cabecera, sustituye a D7, a D21 en lo de la marca y a D24): en "Bloques", "Vías" y "Puntos", el nombre del participante en grande a la izquierda y una etiqueta a la derecha con el equipo (en individual, el nombre de la competición). No hay marca "En curso". Las marcas de estado quedan solo en la bienvenida ("Inscrición aberta") y en la pantalla de competición rematada ("Finalizada").
- D35 ("Puntos", sustituye a D13): mismo contenido que hoy (RF22 de la 005: por persona, cada bloque y vía, subtotales, totales y total del equipo), con el estilo visual nuevo (tarjetas, etiquetas de "pts", cabecera nueva). Es el único sitio donde se ven la compañera y el total del equipo. En el estilo nuevo, los puntos de los resúmenes y etiquetas llevan "pts" ("18 pts", "+10 pts"); la abreviatura sigue siendo invariable ("1 pts").
- D36 (intentos por competición): el número de intentos sigue siendo de la competición; los botones distintos por bloque del boceto son ilustrativos.

Criterios del planner en la v2 (sin cambiar decisiones):
- D37: el signo "+" va solo en la etiqueta de una prueba hecha ("+10 pts", "+0 pts"); los totales van sin signo ("18 pts").
- D38: la etiqueta de puntos de una prueba hecha es verde también cuando vale 0 ("+0 pts" de "Sen zona" o de un nivel de bloque configurado a 0): lo que indica el verde es que está hecha, no los puntos.
- D39: la barra de progreso nunca es la única forma de saber el progreso: el texto "N de M bloques feitos" va siempre al lado y el lector de pantalla la lee con el mismo valor.
- D40: la ficha del equipo en "Resultados" del organizador no cambia en la v2: sigue con "Marta: 1.º intento · 10 pts" (D9, RF12); solo cambian sus botones de nivel (D30).

Respuestas de Jorge a las preguntas de la v2 (19/11/2026), ya cerradas:
- D41 (P1, puntos del resumen): la etiqueta de "Progresión en bloques" son solo los puntos de los bloques, y la de "Progresión en vías", solo los de las vías; en los dos casos, solo del participante con la sesión abierta. El total propio (bloques + vías) y el del equipo se ven en "Puntos".
- D42 (P2, cabecera en el resto de pantallas): la cabecera nueva (nombre en grande + etiqueta) va en todas las pantallas del participante con sesión. En las pantallas sin sesión (código, sesión no válida, competición rematada) no hay nombre ni equipo que mostrar y no hay cabecera, como hoy.
- D43 (P3, "Puntos"): una tarjeta por persona, primero la propia y luego la de la compañera, cada una titulada con su nombre; una fila por prueba con "B1" o "V1" a la izquierda y a la derecha la etiqueta verde "+N pts" si está hecha o gris "Sen facer" (bloques) / "Sen rexistrar" (vías) si no; debajo, "Subtotal de bloques", "Subtotal de vías" y "Total" con etiquetas sin signo ("18 pts"); al final, una tarjeta "Total do equipo" con su etiqueta, solo en parejas. Sustituye al "0" de las pruebas sin resultado de RF22 de la 005.
- D44 (P4, lector de pantalla en "Bloques"): el grupo de botones de cada bloque se anuncia como "Número de intentos, B3" y cada botón con una etiqueta accesible: "1 intento", "2 intentos", "3 ou máis intentos" (el último, "N ou máis intentos"), "Top". En el organizador y el monitor, el texto visible, como ahora.
- D45 (P5, logotipo; precisada el 19/11/2026): el logotipo "Klasifika" al pie, como en el boceto `Vias.jpg`, **ya existe**: el marco del participante lo muestra al pie de todas sus pantallas (también en "Bloques", "Vías" y "Puntos"), igual que el monitor. Se queda **como está**, en todas las pantallas del participante; no hay nada que cambiar. ~~"Solo al pie de Bloques, Vías y Puntos" y "el cliente no tiene ningún logotipo que reutilizar"~~ (era un error de la revisión del código).
- D46 (P6, forma del logotipo; precisada el 19/11/2026): es el que ya hay: texto con estilo, sin imagen, "Klasi" en el verde oscuro principal y "fika" en el naranja de la paleta común (el color de acento, que ya existe como variable). ~~"El naranja es un color nuevo"~~: no lo es.
- D47 (pestañas, 19/11/2026): las pestañas "Bloques · Vías · Puntos" pasan a ser un **control segmentado** como en los bocetos: una barra de fondo gris con las tres pestañas a partes iguales, la activa en blanco (con una sombra suave) y el texto en el verde principal, la activa en negrita. Siguen siendo enlaces con al menos 44 px de alto y la activa se indica también al lector de pantalla, no solo con el color.

## Requisitos funcionales (EARS)

### Os teus datos (bienvenida)

- RF1: Mientras el participante esté en la bienvenida, el cliente deberá mostrar el apartado "Os teus datos" en **solo lectura**: "Nome" con su nombre y "Talla de camiseta" con su talla o, si no tiene, "Sen talla" (texto final en el catálogo), sin campos editables y, en individual, sin el aviso sobre el nombre (D20). En INSCRIPCION_ABIERTA (`edicionPermitida`), el apartado tendrá un botón "Editar"; en cualquier otro caso no lo tendrá ni mostrará ningún texto de solo lectura (D1, D26).
- RF2: Cuando el participante pulse "Editar", el cliente deberá sustituir la vista de solo lectura por el formulario, con los valores actuales cargados, y los botones "Gardar" (principal) y "Cancelar" (secundario); mientras el formulario está abierto no se muestran "Editar" ni "Comprobar de novo" (D18). En parejas, el formulario tiene el campo "Nome" y el selector "Talla de camiseta" (con "Sen talla" y XS a XXL). En individual, solo el selector de talla: el nombre se muestra como texto, no como campo, con "Se o teu nome non está ben, avisa á organización." (RF12 de la 004; D20). Al abrirse, el foco va al primer campo editable y desaparece el aviso "Datos gardados." (D12, D27).
- RF3: Cuando el participante pulse "Gardar", el cliente deberá enviar la corrección (RF30 de la 002; en individual, solo la talla, RF12 de la 004), con "Gardar" y "Cancelar" desactivados mientras se envía (D25). Si el servidor la acepta, cerrará el formulario, mostrará la vista de solo lectura con los datos que devuelve el servidor y el aviso "Datos gardados." y actualizará la cabecera (RF42 de la 002). Si se pulsa "Gardar" sin haber cambiado nada, se envía igualmente y el resultado es el mismo (D11).
- RF4: Si el servidor rechaza la corrección con un error de los datos (NOMBRE_PARTICIPANTE_VACIO, NOMBRE_PARTICIPANTE_DEMASIADO_LARGO, NOMBRE_PARTICIPANTE_DUPLICADO, TALLA_INVALIDA) o no hay conexión, entonces el cliente deberá dejar el formulario abierto con lo escrito y mostrar el error traducido (RF38 de la 001). Si lo rechaza con EDICION_PARTICIPANTE_CERRADA (la competición empezó con el formulario abierto), deberá cerrar el formulario sin guardar y volver a leer los datos: si la competición ya está EN_CURSO, llevará al participante a "Bloques", que mostrará el aviso "Os datos xa non se poden modificar porque a competición empezou."; si la relectura falla, aplicará los casos de RF7 (sin conexión, sesión no válida o finalizada) (D19). Con SESION_NO_VALIDA o SESION_FINALIZADA al guardar, irá a la pantalla que ya corresponde (RF29 de la 002).
- RF5: Cuando el participante pulse "Cancelar", el cliente deberá cerrar el formulario sin enviar nada, descartar lo escrito y los errores, y volver a la vista de solo lectura con los datos de antes. Al volver a pulsar "Editar", el formulario se abre con los datos guardados, no con lo descartado.

### Estado de la competición

- RF6: Mientras el participante esté en la bienvenida con la competición en INSCRIPCION_ABIERTA, el cliente deberá mostrar, arriba del todo, antes de la tarjeta de la competición (D28), una marca con el estado "Inscrición aberta" y este texto (confirmado por Jorge, D15):
  - parejas: "A competición aínda non empezou. A túa inscrición está feita: o día da proba, cando a organización a inicie, aquí poderás rexistrar os teus bloques e ver os puntos do teu equipo. Mentres tanto, revisa os teus datos e a talla da camiseta.";
  - individual: "A competición aínda non empezou. A túa inscrición está feita: o día da proba, cando a organización a inicie, aquí poderás rexistrar os teus bloques e ver os teus puntos. Mentres tanto, revisa os teus datos e a talla da camiseta.";
  - debajo, el botón "Comprobar de novo" (RF7), que no se muestra mientras el formulario de "Editar" está abierto (D18).
  La bienvenida conserva el resto de la tarjeta actual (competición y organización, equipo, categoría e integrantes; en individual, sin equipo ni integrantes, RF12 de la 004).
- RF7: Cuando el participante pulse "Comprobar de novo", el cliente deberá volver a leer sus datos, con el botón desactivado y el texto "Comprobando…" mientras lee, sin admitir otra pulsación, y borrar "Datos gardados." y cualquier aviso que hubiese llegado de otra pantalla (D18, D27). Según la respuesta:
  - competición EN_CURSO: lleva a "Bloques";
  - sigue en INSCRIPCION_ABIERTA: refresca la bienvenida con los datos recibidos (también la cabecera, si el organizador cambió el nombre) y muestra el aviso breve "A competición aínda non empezou.";
  - sin conexión o error inesperado: se queda en la bienvenida, sin cambiar nada, con el aviso "Non se puido comprobar. Revisa a conexión.";
  - SESION_FINALIZADA o SESION_NO_VALIDA: la pantalla de competición rematada o la de sesión no válida, como en el resto de la aplicación (RF29 de la 002).
  Al terminar, el botón vuelve a "Comprobar de novo" y queda activo. Los textos finales, en el catálogo.
- RF8 (v2, sustituye a la RF8 de la v1): Mientras el participante esté en "Bloques", "Vías" o "Puntos", el cliente deberá mostrar la cabecera fija con su **nombre en grande, alineado a la izquierda**, y a la derecha una **etiqueta** con el nombre de su equipo (en individual, el de la competición), como en los bocetos `Bloques.jpg` y `Vias.jpg` (D34). La cabecera **no lleva marca de estado**. Si el nombre o la etiqueta no caben, pasan a dos líneas, sin "…" (D21). Refleja la sesión guardada y se actualiza como hasta ahora (RF42 de la 002). La misma cabecera va en todas las pantallas del participante con sesión (equipo, PIN nuevo, bienvenida); en las pantallas sin sesión (código, sesión no válida, competición rematada) no hay cabecera (D42). En ninguna pantalla lleva marca de estado.
- RF9: Cuando el participante llegue a la pantalla de competición rematada (SESION_FINALIZADA, RF29 de la 002), el cliente deberá mostrar la marca "Finalizada" y, debajo, el texto "A competición rematou. Xa non se poden rexistrar resultados nin entrar con este código. Grazas por participar!" (texto final en el catálogo), sin botón para volver a entrar y sin el nombre de la competición, porque la sesión ya se ha borrado (D10, D28). El aviso que muestra la pantalla del código cuando la sesión guardada resulta finalizada no cambia: conserva "A competición rematou e xa non se pode entrar." y no lleva marca (D17).
- RF10 (v2): Las marcas de estado ("Inscrición aberta" en la bienvenida y "Finalizada" en la pantalla de competición rematada) deberán usar los nombres de estado que ya ve el organizador (RF17 de la 001), en azul y gris respectivamente, con el texto siempre visible (el estado no se comunica solo con el color) y con contraste suficiente para leerse (D22). No hay marca "En curso" (D34). BORRADOR nunca se muestra al participante.

### Botones de nivel

- RF11 (v2, sustituye a la RF11 de la v1): El cliente deberá mostrar los botones de nivel **sin puntos** (D30):
  - en "Bloques" del participante, solo el número de intentos: "1", "2", …, y el último "N+" ("3+" con 3 intentos); con 1 intento, un único botón "Top"; encima de los botones, la etiqueta "Número de intentos:";
  - en la edición de un bloque en "Resultados" del organizador y en el registro de vía (monitor y organizador), el nombre corto de RF37 de la 005: "1.º", "2.º", "3.º+", "Top" (1 intento), "Zona 1", "Zona 2", "Sen zona".
  El texto va siempre en una línea. Los puntos de cada nivel dejan de verse en los botones: en "Bloques" se ven en la etiqueta de cada bloque (RF18); en el organizador, en la ficha del equipo (RF12).
- RF12 (v2): El cliente deberá seguir mostrando " pts" en la ficha del equipo en "Resultados" del organizador, donde un nivel aparece junto a sus puntos con los nombres completos de la 004: "Marta: 1.º intento · 10 pts", "Lucía: Zona 2 · 10 pts", "Hugo: Sen zona · 0 pts" ("Sen rexistrar" no cambia) (D9, D40). El resumen de la configuración del organizador sigue sin "pts" (D14). ~~"Vías" del participante: "Feita, Zona 1 · 5 pts"~~ (v2: pasa a RF19).
- RF13 (v2): El cliente deberá mostrar los botones de nivel de una prueba (o de una persona, en el registro de vía) en filas de como máximo 3 botones, con la misma regla en las tres pantallas y en cualquier ancho (D16):
  - 1, 2 o 3 botones: una fila; 4: dos filas de 2; 5: una fila de 3 y otra de 2; 6 (vías con 5 zonas y "Sen zona"): dos filas de 3;
  - cada fila ocupa todo el ancho del contenedor de los botones, repartido a partes iguales entre sus botones, con un pequeño espacio entre ellos;
  - el texto de cada botón va en una línea, sin reducir la letra ni desbordar (D30);
  - estilo píldora (bordes redondeados del todo): gris sin marcar y verde oscuro (color principal) con el texto en blanco el marcado, como en el boceto `Bloques.jpg` (D30).
  En "Bloques" del participante, los botones van debajo de "Número de intentos:" (RF18); en el organizador y el monitor, debajo del número de la prueba o del nombre de la persona, como ahora (D23). Los botones miden siempre al menos 44 px de alto; el nivel marcado se distingue por el relleno y `aria-pressed`, y el orden de los botones no cambia (de izquierda a derecha y de arriba abajo, en el orden de los niveles). "Non intentada" y "Borrar resultado" del registro de vía, y "Borrar resultado" de la edición de un bloque del organizador, no forman parte de la rejilla y no cambian.
- RF14 (v2): El lector de pantalla deberá anunciar cada botón de nivel con su estado de marcado (`aria-pressed`). En "Bloques" del participante, el grupo de botones de cada bloque se anuncia como "Número de intentos, B3" y cada botón con su etiqueta accesible: "1 intento", "2 intentos", "3 ou máis intentos" (el último, "N ou máis intentos"), o "Top" con 1 intento (D44). En el organizador y el monitor, con su texto visible, como ahora.

### Pantallas "Bloques", "Vías" y "Puntos" (v2)

- RF17: Mientras el participante esté en "Bloques" con la pantalla cargada y al menos un bloque, el cliente deberá mostrar, en este orden (D32):
  - una tarjeta de resumen con el título "Progresión en bloques", el texto "N de M bloques feitos" (bloques con resultado propio sobre el total), a su derecha una etiqueta con sus puntos sin signo ("18 pts") y debajo una barra de progreso que llena N/M del ancho (vacía con 0, llena con todos). Los puntos de la etiqueta son solo los de sus bloques (su subtotal de bloques; como en el boceto, 10 + 8 = 18), ni los de sus vías ni los del equipo (D41);
  - fuera de cualquier tarjeta, una línea gris de letra pequeña con "Toca outra vez un botón marcado para desfacelo";
  - una tarjeta por bloque (RF18).
  En individual es igual. La pantalla no muestra el total del equipo ni los resultados de la compañera (D32). El resumen se actualiza con la respuesta del servidor tras cada registro o borrado propio, como hasta ahora (RF19 y RF20 de la 005). Si la competición no tiene bloques, se muestra solo el aviso "Esta competición non ten bloques", sin resumen ni ayuda (RF23 de la 005).
- RF18: El cliente deberá mostrar cada bloque en su tarjeta con (D31, D23):
  - arriba a la izquierda, el número del bloque ("B1");
  - arriba a la derecha, una etiqueta: verde con "+<puntos> pts" si el participante tiene resultado en ese bloque (los puntos de su nivel, que manda el servidor; "+10 pts", "+0 pts" si el nivel vale 0, D37, D38), o gris con "Sen facer" si no;
  - debajo, la etiqueta "Número de intentos:" y los botones de nivel (RF11, RF13), con el registrado marcado.
  Tocar un botón sigue funcionando como en la 005 (RF17 y RF20 de la 005): la etiqueta y el resumen cambian solo cuando el servidor confirma.
- RF19: Mientras el participante esté en "Vías" con la pantalla cargada y al menos una vía, el cliente deberá mostrar (D33):
  - una tarjeta de resumen con el título "Progresión en vías", el texto "N de M vías feitas" (vías con resultado propio, también "Sen zona", sobre el total), a su derecha una etiqueta con sus puntos de las vías sin signo (su subtotal de vías, "22 pts"; D41) y debajo una barra de progreso N/M;
  - una tarjeta por vía con, a la izquierda, el número ("V1") y, a la derecha, **solo el resultado de quien mira**: si tiene resultado, el nombre completo del nivel en gris ("Zona 2", "Sen zona"; nombres de la 004) y una etiqueta verde "+<puntos> pts" ("+10 pts"; "+0 pts" con "Sen zona", D38); si no, una etiqueta gris "Sen rexistrar".
  No se muestran los resultados de la compañera ni su nombre (D33). En individual es igual. La pantalla sigue siendo de solo consulta (RF21 de la 005). Si la competición no tiene vías, solo el aviso "Esta competición non ten vías", sin resumen.
- RF20: Mientras el participante esté en "Puntos" con la pantalla cargada, el cliente deberá mostrar el mismo contenido que hoy (RF22 de la 005): para él y, en parejas, para su compañera (si ha entrado), los puntos de cada bloque y de cada vía, el subtotal de bloques, el subtotal de vías y su total; y, en parejas, el total del equipo; en individual, solo los suyos, sin mencionar equipo. Con el estilo visual nuevo (D35, D43):
  - una tarjeta por persona, primero la propia y luego la de la compañera, cada una titulada con su nombre;
  - una fila por prueba, "B1" o "V1" a la izquierda y a la derecha la etiqueta verde "+N pts" si está hecha ("+0 pts" si vale 0, D38) o gris "Sen facer" (bloques) / "Sen rexistrar" (vías) si no;
  - debajo de cada apartado, "Subtotal de bloques" y "Subtotal de vías", y al final de la tarjeta "Total", con etiquetas sin signo ("18 pts", "40 pts");
  - al final, solo en parejas, una tarjeta "Total do equipo" con su etiqueta sin signo ("62 pts").
  Es la única pantalla del participante donde se ven la compañera y el total del equipo. Con 0 bloques o 0 vías, se omite ese apartado (RF23 de la 005).
- RF22 (precisado el 19/11/2026): El cliente deberá seguir mostrando, como hasta ahora, el logotipo "Klasifika" al pie de todas las pantallas del participante (también "Bloques", "Vías" y "Puntos", como en el boceto `Vias.jpg`): texto con estilo, sin imagen, "Klasi" en el verde oscuro principal y "fika" en el naranja de la paleta común, que ya existe como variable (D45, D46). No cambia nada respecto a hoy.
- RF23: Mientras el participante esté en "Bloques", "Vías" o "Puntos", el cliente deberá mostrar las pestañas "Bloques · Vías · Puntos" como un control segmentado, como en los bocetos (D47): una barra de fondo gris con bordes redondeados y las tres pestañas a partes iguales; la activa con fondo blanco, una sombra suave y el texto en negrita; las otras sin fondo, con el texto en el verde principal. Cada pestaña mide al menos 44 px de alto, sigue siendo un enlace y la activa se anuncia como página actual al lector de pantalla (no solo con el color). Sin desplazamiento horizontal en 375 px.
- RF21: Los puntos que el cliente muestre en las etiquetas de RF17 a RF20 deberán salir de los datos que manda el servidor (calculados desde PUNTUACION; nada fijo en el cliente) y escribirse con la abreviatura invariable "pts" ("1 pts", "0 pts"), con el signo "+" solo en la etiqueta de una prueba hecha (D37).

### Interfaz

- RF15: Las pantallas de esta spec deberán poder usarse en un móvil de 375 px y en el ordenador, sin desplazamiento horizontal de la página, con elementos táctiles de al menos 44 px ("Editar", "Gardar", "Cancelar", "Comprobar de novo", campos y botones de nivel).
- RF16 (v2): Todos los textos nuevos ("Editar", "Cancelar", "Sen talla" en la vista de solo lectura, los textos de estado de RF6 y RF9, "Comprobar de novo", "Comprobando…", "A competición aínda non empezou.", "Non se puido comprobar. Revisa a conexión.", el sufijo "pts" de la ficha del organizador y, en la v2, "Número de intentos:", "Progresión en bloques", "N de M bloques feitos", "Progresión en vías", "N de M vías feitas", "Sen facer", los formatos "<puntos> pts" y "+<puntos> pts", "Total do equipo", el nombre accesible "Número de intentos, B<n>" y las etiquetas accesibles "1 intento", "<n> intentos" y "<n> ou máis intentos") deberán estar en gallego en el catálogo (RF37 de la 001), con formas neutras con el participante (sin "inscrito/a") y, en individual, sin "equipo", "parella", "integrantes" ni "praza(s)" (RF9 de la 004). El texto de la pantalla de competición rematada (RF9) y el aviso de la pantalla del código (D17) son claves distintas. Desaparecen del uso los textos "<nivel> · <puntos>" de los botones y "Feita, <nivel> · <puntos>" de "Vías".

## Casos límite

Os teus datos y estado (sin cambios en la v2):
- Marta (parejas) en INSCRIPCION_ABIERTA: arriba del todo, la marca azul "Inscrición aberta" con el texto de parejas y "Comprobar de novo"; debajo, la tarjeta (San Granito 2027 · Bonobo, Rocainómanas, Mixta, Marta · Lucía) y "Os teus datos" con "Nome: Marta", "Talla de camiseta: M" y "Editar", sin ningún campo editable (RF1, RF6, RF10).
- Marta pulsa "Editar": desaparece "Comprobar de novo"; cambia la talla a S y pulsa "Gardar" ("Gardar" y "Cancelar" desactivados mientras se envía): vuelve a la vista de solo lectura con "Talla de camiseta: S", "Datos gardados." y "Comprobar de novo" otra vez visible (RF2, RF3, RF6).
- Marta cambia su nombre a "Marta R." y guarda: la cabecera muestra "Marta R." (RF3; RF42 de la 002).
- Marta borra el nombre y pulsa "Gardar": el formulario sigue abierto, con el campo vacío y el error de nombre vacío (RF4).
- Marta escribe "Lucía" (el nombre de su compañera): NOMBRE_PARTICIPANTE_DUPLICADO, el formulario sigue abierto con lo escrito (RF4).
- Marta cambia la "Talla de camiseta" a XL, se arrepiente y pulsa "Cancelar": no se envía nada, la vista vuelve a "Talla de camiseta: M"; al pulsar otra vez "Editar", el selector está en M (RF5).
- Marta pulsa "Editar" y "Gardar" sin tocar nada: se envía, vuelve a la vista con "Datos gardados." y los mismos datos; al pulsar "Editar" otra vez, "Datos gardados." desaparece (RF2, RF3, D11).
- Lucía no indicó talla: la vista dice "Talla de camiseta: Sen talla"; al editar, el selector está en "Sen talla" (RF1, RF2).
- Lucía (individual, "Bloque de iniciación"): en la vista de solo lectura ve "Nome: Lucía" sin ningún aviso; al pulsar "Editar", el formulario solo tiene el selector "Talla de camiseta" y su nombre como texto con "Se o teu nome non está ben, avisa á organización."; el texto de estado es el de individual, sin "equipo" (RF1, RF2, RF6, RF16).
- Marta tiene el formulario abierto y el organizador pulsa "Iniciar competición"; Marta pulsa "Gardar": EDICION_PARTICIPANTE_CERRADA; no se guarda nada, el cliente vuelve a leer los datos y la lleva a "Bloques", que muestra el aviso "Os datos xa non se poden modificar porque a competición empezou." (RF4).
- Mismo caso, pero la relectura falla por falta de cobertura: se queda en la bienvenida con "Non se puido comprobar. Revisa a conexión." (RF4, RF7).
- Marta tiene el formulario abierto y el organizador la elimina; Marta pulsa "Gardar": SESION_NO_VALIDA y la pantalla de sesión no válida (RF4).
- Marta deja la bienvenida abierta el día del San Granito; el organizador inicia la competición; Marta pulsa "Comprobar de novo": el botón dice "Comprobando…" y está desactivado (un segundo toque no hace nada); llega a "Bloques" (RF7).
- Marta pulsa "Comprobar de novo" y la competición sigue en INSCRIPCION_ABIERTA: la pantalla se refresca con los datos al día (si el organizador corrigió su nombre, ya lo ve, también en la cabecera) y aparece "A competición aínda non empezou." (RF7).
- Marta pulsa "Comprobar de novo" sin cobertura: "Non se puido comprobar. Revisa a conexión."; la pantalla no cambia y el botón vuelve a estar activo (RF7).
- Marta pulsa "Comprobar de novo" después de que el organizador finalizase la competición: llega a la pantalla de competición rematada (RF7, RF9).
- En el San Granito, con la competición FINALIZADA, Marta abre la aplicación: ve la marca gris "Finalizada" y, debajo, el texto de RF9, sin botón para volver a entrar (RF9, RF10).
- Con la competición FINALIZADA, alguien con la sesión de Marta guardada escribe un código en la pantalla del código: ve el aviso de siempre, "A competición rematou e xa non se pode entrar.", sin marca (RF9, D17).

Cabecera (v2):
- Con la competición EN_CURSO, Marta abre la aplicación y llega a "Bloques": la cabecera muestra "Marta" en grande a la izquierda y la etiqueta "Rocainómanas" a la derecha, sin "En curso"; igual mientras la pantalla carga y si la carga falla (RF8).
- Lucía (individual, San Granito): la etiqueta de la cabecera dice "San Granito 2027" en vez del equipo (RF8).
- "María do Carme" de "As Rocainómanas do Morrazo" en 375 px: el nombre y la etiqueta pasan a dos líneas si no caben, sin "…" y sin desplazamiento horizontal (RF8, RF15).

Bloques (v2):
- San Granito (10 bloques, 3 intentos; 10, 8 y 5 puntos), Marta sin nada registrado: "Progresión en bloques", "0 de 10 bloques feitos", "0 pts", barra vacía; la ayuda gris debajo de la tarjeta; cada bloque con "Sen facer" en gris y los botones "1", "2", "3+" bajo "Número de intentos:" (RF17, RF18, RF11).
- Marta encadena el B1 a la primera y el B2 a la segunda: B1 con "1" verde oscuro y "+10 pts"; B2 con "2" marcado y "+8 pts"; el resumen, "2 de 10 bloques feitos", "18 pts" y la barra al 20 % (RF17, RF18). Si Marta tiene además 10 puntos en vías, el resumen sigue diciendo "18 pts": solo cuenta los bloques (D41).
- Marta toca otra vez el "2" del B2: se borra el resultado; B2 vuelve a "Sen facer" y el resumen a "1 de 10 bloques feitos", "10 pts" (RF17, RF18; RF17 de la 005).
- Marta toca "3+" en el B3 sin cobertura: aviso de error; el B3 sigue con "Sen facer" y el resumen no cambia (RF18; RF20 de la 005).
- Lucía registra sus bloques desde su móvil: en "Bloques" de Marta no cambia nada (ni su resumen ni sus etiquetas); los puntos de Lucía y del equipo solo se ven en "Puntos" (RF17, RF20).
- Marta encadena los 10 bloques: "10 de 10 bloques feitos" y la barra llena (RF17).
- Competición con 1 intento: un único botón "Top" a todo el ancho en cada bloque; al marcarlo, "+10 pts" (RF11, RF13, RF18).
- Competición con 2 intentos configurados a 10 y 0: botones "1" y "2+"; Marta marca "2+" y la etiqueta dice "+0 pts" en verde; el bloque cuenta como feito (RF18, D38).
- 5 intentos: fila "1", "2", "3" y fila "4", "5+", cada fila a todo el ancho, en todos los bloques de la competición (RF13, D36).
- Competición sin bloques: solo "Esta competición non ten bloques", sin resumen ni ayuda (RF17).
- "Bloques" llega con el aviso de EDICION_PARTICIPANTE_CERRADA desde la bienvenida: el aviso se ve arriba y el resto de la pantalla, igual (RF4).

Vías (v2):
- San Granito (5 vías; zonas a 5, 10 y 20 puntos), Lucía (Rocainómanas) tiene Zona 2 en la V1 y Sen zona en la V2; Marta tiene Zona 1 en la V1: en "Vías" de Lucía, "Progresión en vías", "2 de 5 vías feitas", "10 pts" y la barra al 40 %; V1 con "Zona 2" en gris y "+10 pts" en verde; V2 con "Sen zona" y "+0 pts"; V3 a V5 con "Sen rexistrar" en gris. No aparece "Marta" ni su Zona 1 (RF19, D33).
- En "Vías" de Marta, la V1 dice "Zona 1" + "+5 pts" y la V2 "Sen rexistrar"; "1 de 5 vías feitas" (RF19).
- Ninguna vía muestra "Top" (RF19, D33).
- Competición sin vías: solo "Esta competición non ten vías", sin resumen (RF19).

Puntos (v2):
- Marta en "Puntos" (B1 a la primera, B2 a la segunda; Zona 1 en la V1): primero su tarjeta "Marta" con "B1 +10 pts", "B2 +8 pts", "B3 Sen facer"…, "Subtotal de bloques 18 pts", "V1 +5 pts", "V2 Sen rexistrar"…, "Subtotal de vías 5 pts" y "Total 23 pts"; luego la tarjeta "Lucía" con lo suyo; al final, "Total do equipo" con la suma de las dos. Es el único sitio donde Marta ve los puntos de Lucía y el del equipo (RF20, D43).
- Lucía tiene "Sen zona" en la V2: en "Puntos" sale "V2 +0 pts" en verde, no "Sen rexistrar" (RF20, D38).
- Lucía (individual): solo su tarjeta, sin total del equipo ni la palabra "equipo" (RF20, RF16).
- Lucía aún no ha entrado con su código: en "Puntos" de Marta solo aparece Marta y el total del equipo, como hoy (RF20; RF22 de la 005).

Botones del organizador y del monitor (v2):
- La monitora Uxía, en la vía 4, ve para Marta y para Lucía, debajo de su nombre, "Zona 1", "Zona 2", "Zona 3", "Sen zona" (4 botones: dos filas de 2), sin puntos, en píldora; debajo, "Non intentada" o "Borrar resultado" como hoy (RF11, RF13).
- Vía con 5 zonas: dos filas de 3 ("Zona 1" … "Zona 5", "Sen zona"), en el móvil y en el ordenador (RF13).
- El organizador edita el B1 de Marta: "1.º", "2.º", "3.º+" en una fila, sin puntos, y "Borrar resultado" debajo, como hoy (RF11, RF13).
- En la ficha de Rocainómanas del organizador, el B1 sigue diciendo "Marta: 1.º intento · 10 pts · Lucía: Sen rexistrar" y la V4 "Marta: Zona 2 · 10 pts · Lucía: Sen zona · 0 pts" (RF12, D40).
- Marta tiene marcado el "2" del B2: el botón va relleno en verde oscuro y con `aria-pressed="true"`; el lector lo anuncia como pulsado dentro del grupo "Número de intentos" del B2 (RF13, RF14).

## Fuera de alcance

- Cambios en el servidor o en el modelo de datos.
- Que el participante cambie su PIN, su categoría o su equipo desde la bienvenida.
- Que el participante corrija sus datos en EN_CURSO (sigue siendo EDICION_PARTICIPANTE_CERRADA, RF30 de la 002).
- Actualizar el estado o los puntos en directo (SSE o *polling*): lo hace la spec de clasificación (009) o un cambio posterior. "Comprobar de novo" es una lectura a petición del participante; los resultados de la compañera se ven al recargar "Puntos".
- Mostrar la fecha o la hora de inicio de la competición al participante (los datos de la bienvenida no la traen; posible mejora).
- Posición en la clasificación ("4.º en mixta"), la pestaña de clasificación y las pestañas inferiores del boceto anterior: spec 009.
- Mostrar los resultados de la compañera en "Bloques" o "Vías" (el boceto `Vias.jpg` los muestra, pero Jorge decidió que no, D33).
- Un número de intentos distinto por bloque (D36) y "Top" en las vías (D33).
- Mostrar los puntos dentro de los botones de nivel en cualquiera de las tres pantallas (D30).
- Cambiar los nombres cortos de los niveles (RF37 de la 005), sus puntos o la configuración de PUNTUACION.
- Cambiar "Non intentada", "Borrar resultado", la confirmación del registro de vía o la ficha del organizador (salvo sus botones de nivel, D30).
- Cola virtual, aviso de quenda y "Vías e cola" del boceto (fase 2).

## Criterios de aceptación

- La bienvenida muestra "Os teus datos" en solo lectura (nombre y talla, "Sen talla" si no tiene; en individual, sin el aviso del nombre), con "Editar" solo en INSCRIPCION_ABIERTA y sin el texto de solo lectura en ningún caso (RF1).
- "Editar" abre el formulario con los datos actuales, "Gardar" y "Cancelar", oculta "Comprobar de novo" y "Datos gardados." y pone el foco en el primer campo; en individual, solo la talla y el nombre como texto con el aviso de la organización (RF2).
- "Gardar" desactiva "Gardar" y "Cancelar" mientras envía, cierra el formulario con los datos del servidor y "Datos gardados." y actualiza la cabecera; con errores de datos o sin conexión el formulario sigue abierto con lo escrito; con EDICION_PARTICIPANTE_CERRADA, relee y lleva a "Bloques", que muestra el aviso (o aplica los casos de RF7 si la relectura falla); con las sesiones no válidas, a su pantalla (RF3, RF4).
- "Cancelar" no envía nada y descarta lo escrito y los errores (RF5).
- En INSCRIPCION_ABIERTA la bienvenida muestra arriba del todo la marca "Inscrición aberta", el texto de su modalidad y "Comprobar de novo" (RF6).
- "Comprobar de novo" se desactiva con "Comprobando…", lleva a "Bloques" en EN_CURSO, refresca con "A competición aínda non empezou." en INSCRIPCION_ABIERTA, avisa sin conexión y lleva a la pantalla de sesión que corresponda; borra "Datos gardados." y los avisos de otras pantallas (RF7).
- (v2) En "Bloques", "Vías" y "Puntos" la cabecera muestra el nombre en grande a la izquierda y la etiqueta del equipo (o de la competición en individual) a la derecha, sin marca "En curso", también mientras carga o si la carga falla; con nombres largos pasa a dos líneas sin "…" (RF8).
- La pantalla de competición rematada muestra "Finalizada" encima del texto nuevo; el aviso de la pantalla del código conserva su texto y no lleva marca (RF9).
- (v2) Solo hay dos marcas, "Inscrición aberta" (azul, bienvenida) y "Finalizada" (gris, competición rematada), con texto visible (RF10).
- (v2) Los botones de nivel no llevan puntos: "1", "2", "3+" (o "Top") bajo "Número de intentos:" en "Bloques" del participante; "1.º", "3.º+", "Top", "Zona 2", "Sen zona" en el organizador y el monitor (RF11).
- (v2) La ficha del organizador sigue con "<nivel> · <puntos> pts" y el resumen de la configuración no cambia (RF12).
- (v2) Los botones van en filas de como máximo 3 (4 → 2 + 2, 5 → 3 + 2, 6 → 3 + 3) en cualquier ancho y en las tres pantallas, cada fila a todo el ancho y a partes iguales, texto en una línea, estilo píldora gris / verde oscuro marcado; siempre al menos 44 px de alto; el orden no cambia; el lector anuncia el texto y el estado de marcado (RF13, RF14).
- (v2) "Bloques" muestra el resumen ("Progresión en bloques", "N de M bloques feitos", puntos propios en etiqueta y barra), la ayuda gris fuera de tarjeta y una tarjeta por bloque con "B1" y "+<puntos> pts" (verde) o "Sen facer" (gris); sin total del equipo; resumen y etiquetas cambian solo tras la respuesta del servidor (RF17, RF18).
- (v2) "Vías" muestra el resumen ("Progresión en vías", "N de M vías feitas", puntos propios, barra) y una tarjeta por vía con solo el resultado propio: nivel en gris + "+<puntos> pts" en verde ("Sen zona" + "+0 pts" cuenta como feita) o "Sen rexistrar" en gris; sin la compañera (RF19).
- (v2) "Puntos" muestra el mismo contenido que la 005 con tarjetas por persona y etiquetas con "pts", con el total del equipo solo en parejas (RF20).
- (v2) Todos los puntos de las etiquetas vienen del servidor, con "pts" invariable y "+" solo en pruebas hechas (RF21).
- (v2) Los resúmenes de "Bloques" y "Vías" muestran solo los puntos propios de esa pestaña (D41); "Puntos" va con una tarjeta por persona (la propia primero), "+N pts" / "Sen facer" / "Sen rexistrar" por prueba y "Total do equipo" solo en parejas (D43).
- (v2) La cabecera nueva va en todas las pantallas con sesión; las pantallas sin sesión no tienen cabecera (D42).
- (v2) En "Bloques", el lector anuncia cada grupo como "Número de intentos, B<n>" y cada botón como "1 intento", "2 intentos", "3 ou máis intentos" o "Top" (RF14, D44).
- (v2) El logotipo "Klasifika" sigue al pie de todas las pantallas del participante, como hoy (RF22).
- (v2) Las pestañas son un control segmentado (fondo gris, activa en blanco y en negrita), de al menos 44 px, y la activa se anuncia como página actual (RF23).
- Comprobado a mano en el navegador, en un móvil de 375 px y en el ordenador (D29): los botones ocupan todo el ancho a partes iguales, el texto no desborda, las tarjetas, etiquetas, barra y cabecera se ven como en los bocetos `Bloques.jpg` y `Vias.jpg` (salvo las diferencias decididas: D33, D36) también con nombres largos, y nada provoca desplazamiento horizontal de la página (RF8, RF13, RF15, RF17 a RF20).
- Los textos nuevos están en el catálogo, en gallego y neutros, sin palabras de equipo en individual, con claves distintas para la pantalla rematada y el aviso del código (RF16).
- El servidor no cambia: sus tests existentes siguen pasando.
- Los tests automáticos del cliente (que comprueban la estructura, no el aspecto, D29) cubren al menos: vista de solo lectura, "Editar" solo con `edicionPermitida` y sin texto de solo lectura sin ella; formulario de parejas e individual (sin campo de nombre; aviso del nombre solo dentro de "Editar"); "Gardar" con éxito (vista, aviso y cabecera), "Gardar" y "Cancelar" desactivados mientras se envía, error de datos (formulario abierto con lo escrito), EDICION_PARTICIPANTE_CERRADA (relectura y "Bloques" con aviso; relectura fallida) y sesión no válida; "Cancelar" sin petición y con los datos de antes al reabrir; "Datos gardados." que desaparece con "Editar" y "Comprobar de novo"; marca y texto de INSCRIPCION_ABIERTA en parejas e individual; "Comprobar de novo" oculto con el formulario abierto, desactivado con "Comprobando…", y sus cuatro salidas; aviso de otra pantalla mostrado en "Bloques"; (v2) cabecera con nombre y etiqueta (equipo o competición en individual) y sin marca en las tres pestañas, también mientras carga y con error; marca y texto de la pantalla rematada, y el aviso de la pantalla del código sin cambios; clase de color de las dos marcas; (v2) texto de los botones sin puntos ("1", "2", "3+", "Top" en el participante; "1.º", "N.º+", "Top", zonas, "Sen zona" en la edición de bloque del organizador y en el registro de vía); "pts" en la ficha del organizador; el reparto en filas para 1, 2, 3, 4, 5 y 6 botones (número de filas y de botones por fila), igual sin depender del ancho de la pantalla; clase de marcado y `aria-pressed`; (v2) resumen de "Bloques" (texto N de M, puntos propios, valor de la barra con 0, algunos y todos; sin total del equipo), ayuda fuera de la tarjeta, etiqueta "+N pts" / "Sen facer" por bloque (también "+0 pts"), actualización del resumen y la etiqueta tras registrar y tras deshacer, y sin cambios tras un error; resumen de "Vías" (con "Sen zona" contando como feita), nivel + "+N pts" o "Sen rexistrar" por vía, sin la compañera; "Puntos" con una tarjeta por persona, subtotales, totales y total del equipo con "pts", y en individual sin equipo; avisos de 0 bloques y 0 vías sin resumen.

### Requisitos de specs anteriores que cambian

Las specs anteriores no se editan; esta spec deja anotado qué amplía o sustituye:

**Spec 002**
- **RF26 y RF30** (bienvenida con el formulario de datos): la corrección del nombre y la talla se hace igual en el servidor, pero en el cliente pasa a una vista de solo lectura con "Editar" y un formulario con "Gardar" y "Cancelar" (RF1 a RF5). Desaparece el texto de solo lectura de la bienvenida (D26).
- **RF29** (pantalla de competición rematada): se mantiene sin botón para volver a entrar, pero añade la marca "Finalizada" y un texto nuevo (RF9). El aviso de la pantalla del código con una sesión finalizada no cambia (D17). La bienvenida pasa a poder llevar a esta pantalla y a la de sesión no válida también desde "Comprobar de novo" (RF7).
- **RF42** (cabecera fija; v2): en "Bloques", "Vías" y "Puntos" deja de ser el texto "<nome> · <equipo>" y pasa a ser el nombre en grande a la izquierda y una etiqueta con el equipo (o la competición, en individual) a la derecha, sin marca de estado; si no cabe, dos líneas sin "…" (RF8, D34). La misma cabecera pasa a todas las pantallas del participante con sesión (equipo, PIN nuevo, bienvenida; D42). Las reglas de actualización (al guardar, actualizar o borrar la sesión) no cambian.

**Spec 004**
- **RF12** (bienvenida individual): el nombre deja de mostrarse como campo en solo lectura dentro del formulario y pasa a texto; el aviso "Se o teu nome non está ben, avisa á organización." solo aparece dentro de "Editar" (RF1, RF2, D20); la talla se cambia desde "Editar".

**Spec 005**
- **RF19** (pantalla "Bloques"; v2): los botones pasan a "1", "2", "3+" sin puntos, en la rejilla de RF13 y bajo "Número de intentos:" (RF11); cada bloque va en su tarjeta con la etiqueta "+N pts" o "Sen facer" (RF18); el contador "N de M feitos" pasa a "N de M bloques feitos" dentro de la tarjeta "Progresión en bloques" con barra y los puntos propios de los bloques (RF17, D41); **desaparecen "Os teus puntos" (total de bloques + vías) y el total del equipo "Equipo"** (D32); la ayuda pasa a una línea fuera de la tarjeta. La pantalla muestra además un aviso que llega de otra pantalla (RF4; D19). La cabecera es la nueva de RF8, sin marca.
- **RF21** ("Vías" del participante; v2): deja de mostrar a cada integrante del equipo y pasa a mostrar **solo el resultado de quien mira**; "Feita, Zona 1 · 5" se sustituye por el nivel en gris + la etiqueta "+5 pts", y "Sen rexistrar" pasa a etiqueta gris; se añade la tarjeta de resumen "Progresión en vías" (RF19).
- **RF22** ("Puntos"; v2): el contenido no cambia, pero se presenta con el estilo nuevo (tarjetas por persona, etiquetas con "pts") (RF20, D35); pasa a ser la única pantalla del participante con la compañera y el total del equipo. Las pruebas sin resultado dejan de mostrar "0" y pasan a "Sen facer" / "Sen rexistrar" (D43); las tarjetas van primero la propia y luego la de la compañera, y el total del equipo pasa a una tarjeta "Total do equipo".
- **RF23** (en INSCRIPCION_ABIERTA "sigue la bienvenida de la 002"): la bienvenida añade el estado y "Comprobar de novo", y pasa a llevar a "Bloques" cuando descubre que la competición está EN_CURSO (por "Comprobar de novo" o por EDICION_PARTICIPANTE_CERRADA; RF4, RF7). Antes solo lo hacía al cargar. Los avisos de 0 bloques y 0 vías no cambian, y en esos casos no hay tarjeta de resumen (RF17, RF19).
- **RF25** (botones del registro de vía) y **RF37** (formato "<nombre corto> · <puntos>"; v2): los botones dejan de llevar puntos: solo el nombre corto ("1.º", "Zona 1", "Sen zona") en el organizador y el monitor, y solo el número de intentos ("1", "3+") en "Bloques" del participante (RF11); la disposición, la rejilla de RF13 en estilo píldora. Los nombres cortos del organizador y el monitor no cambian; la regla de usar los nombres completos fuera de los botones tampoco.
- **RF32** (ficha del organizador): los puntos de cada nivel llevan " pts" ("Marta: 1.º intento · 10 pts"; RF12). Sin más cambios en la v2 (D40).

**Spec 008 v1** (esta misma spec): quedan sustituidas D3, D7, D13, D21 (en lo de la marca), D24 y las partes de "dos líneas" de D4, D6 y D16; D22 se reduce a dos marcas; RF8, RF10, RF11, RF12, RF13, RF14 y RF16 se reescriben; se añaden RF17 a RF23. Del `plan.md` v1 quedaron obsoletos la decisión P1 (toda la fila a dos líneas), el `MarcaEstadoService` y todo lo que pintaba la marca "En curso" en la cabecera; el plan v2 (19/11/2026) ya los quita. Las pestañas de RF23 de la 005 cambian de aspecto (control segmentado, RF23 de esta spec), no de comportamiento.

**No cambian:** ninguna regla del servidor, ningún código de error, la pantalla a la que va el participante al cargar (bienvenida en INSCRIPCION_ABIERTA, "Bloques" en EN_CURSO), el funcionamiento de registrar y deshacer un bloque (RF17 y RF20 de la 005), ni las pantallas del organizador y del monitor salvo los botones de nivel y el sufijo "pts" de la ficha.

### Códigos de error

No hay códigos nuevos. Se usan los existentes de la corrección de datos y de la lectura de la bienvenida (RF30 y RF34 de la 002): SESION_NO_VALIDA, SESION_FINALIZADA, EDICION_PARTICIPANTE_CERRADA, NOMBRE_PARTICIPANTE_VACIO, NOMBRE_PARTICIPANTE_DEMASIADO_LARGO, NOMBRE_PARTICIPANTE_DUPLICADO y TALLA_INVALIDA, con sus textos actuales del catálogo. La falta de conexión en "Comprobar de novo" no es un código del servidor: tiene su propio aviso (RF7).

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que revisar (`memoria2.md`):
- **6.5, Figura 1** (pantalla "Bloques"): valorar sustituir el boceto anterior (`Bloques.png`) por los bocetos nuevos `bocetos/Bloques.jpg` y, si cabe en el límite de páginas, `bocetos/Vias.jpg` (de esta carpeta, a copiar a `bocetos/` del proyecto si Jorge lo decide). Ajustar el texto: botones "1", "2", "3+" sin puntos bajo "Número de intentos:", etiqueta "+10 pts" / "Sen facer" por bloque, resumen "Progresión en bloques" con barra, cabecera con el nombre y el equipo sin marca "En curso"; "Bloques" y "Vías" muestran solo lo propio y "Puntos" reúne a la compañera y el total del equipo. Indicar las diferencias con el boceto `Vias.jpg` (sin la compañera, sin "Top" en vías) y que en la bienvenida el participante ve que la competición "aínda non empezou" y puede comprobar si ya empezó.
- **6.4, punto 2** ("Inscrición"): el participante revisa sus datos en solo lectura y los corrige con "Editar" mientras la inscripción está abierta.
- **6.6, casos de prueba**: valorar "Editar e cancelar os datos" (Cancelar non envía nada) y "Botóns de nivel no móbil" (5 intentos en dúas filas, 44 px).

## Preguntas de la v2

Todas respondidas por Jorge (19/11/2026): P1 → D41, P2 → D42, P3 → D43, P4 → D44, P5 → D45, P6 → D46 (opción propuesta; D45 y D46 precisadas el 19/11/2026: el logotipo ya existía y se queda como está). Preguntas del plan v2: logotipo → D45/D46 precisadas; pestañas → D47. No queda ninguna abierta. Se conservan abajo como registro.

- **P6 (cómo se hace el logotipo):** en el cliente no hay ningún logotipo de Klasifika que reutilizar (en `front/public` solo está `favicon.ico`; en el área del organizador no hay logotipo; en el proyecto solo existen las imágenes del modelo de datos). ¿Cómo se hace? **Propuesta:** como texto con estilo, sin archivo de imagen: "Klasifika" en negrita, con "Klasi" en el verde oscuro principal y "fika" en naranja, como en el boceto `Vias.jpg` (el naranja sería un color nuevo de la aplicación). Alternativa: Jorge aporta un archivo de imagen (SVG o PNG) del logotipo y se muestra ese archivo. ¿Y debe ir también en otras pantallas (bienvenida, área del organizador)? Propuesta: no, solo en "Bloques", "Vías" y "Puntos", como dice D45.

Registro de las preguntas ya respondidas:
- **P1 (puntos del resumen):** la etiqueta de "Progresión en bloques" ("18 pts"), ¿son solo los puntos de los bloques o el total propio (bloques + vías, lo que hoy es "Os teus puntos")? Igual en "Progresión en vías" ("22 pts"). **Propuesta:** solo los de la pestaña (subtotal de bloques en "Bloques", subtotal de vías en "Vías"), porque así cuadran los bocetos (10 + 8 = 18; 15 + 7 = 22) y el resumen habla solo de esa progresión; el total propio y el del equipo, en "Puntos".
- **P2 (cabecera en el resto de pantallas):** la cabecera nueva (nombre en grande + etiqueta del equipo), ¿también en la bienvenida, equipo, PIN nuevo, sesión no válida y competición rematada (donde hoy se ve "<nome> · <equipo>" si hay sesión)? **Propuesta:** sí, la misma cabecera en todas las pantallas del participante con sesión, para que no haya dos estilos; sin sesión, sin cabecera, como hoy.
- **P3 (detalle de "Puntos"):** hoy cada bloque o vía sin resultado muestra "0". En el estilo nuevo, ¿"0 pts" en gris o "Sen facer" / "Sen rexistrar" como en las otras pestañas? ¿Y el orden de las tarjetas? **Propuesta:** por persona, una tarjeta (primero la propia, titulada con su nombre, y luego la de la compañera) con una fila por prueba: "B1" a la izquierda y a la derecha la etiqueta verde "+10 pts" si la tiene hecha o gris "Sen facer" (bloques) / "Sen rexistrar" (vías) si no; debajo, "Subtotal de bloques", "Subtotal de vías" y "Total" con etiquetas sin signo ("18 pts"); al final, una tarjeta "Total do equipo" con su etiqueta en verde oscuro (solo en parejas). El contenido es el de RF22 de la 005, cambiando "0" por el texto de sin hacer.
- **P4 (lector de pantalla en "Bloques"):** con botones "1", "2", "3+", el lector solo diría "3+". **Propuesta:** el grupo se anuncia como "Número de intentos, B3" y cada botón con una etiqueta accesible más clara: "1 intento", "2 intentos", "3 ou máis intentos", "Top" (textos en el catálogo); en el organizador y el monitor, el texto visible, como ahora.
- **P5 (logotipo del pie):** el boceto `Vias.jpg` tiene el logotipo "Klasifika" al pie de la pantalla. **Propuesta:** fuera de alcance de esta spec (no está en las decisiones de Jorge ni en `Bloques.jpg`); si se quiere, un cambio pequeño aparte. (Jorge decidió lo contrario: entra en la 008, D45.)
