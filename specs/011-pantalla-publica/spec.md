# 011 - Pantalla pública e clasificación para invitados

Estado: aprobada

## Versiones

- **v1** (23/11/2026): borrador. Parte de las decisiones de Jorge del 23/11/2026 (D1 a D14), tomadas antes de redactar la spec, del boceto `bocetos/pantallas/PantallaPublica.png` (Figura 7 de la memoria) y de lo que dejó la 010 (interruptor `clasificacion_oculta`, publicación definitiva, plazo de 15 días). Los criterios del planner (D15 a D34) y las preguntas abiertas (P1 a P9) quedaron pendientes de Jorge.
- **v2** (23/11/2026): Jorge acepta las propuestas de P1 a P9, que pasan a D35 a D43 (código de 12 caracteres en la columna `codigo_publico`; validez hasta el plazo de la 010; QR también en los textos de "aínda non empezou" y de ocultar; sin "Cambiar ligazón"; el público ve solo posición, nombre y puntos; textos de privacidad nuevos; hora actual que se para sin conexión; tarjeta también en "Datos básicos" en INSCRIPCION_ABIERTA; animaciones solo en el modo pantalla).
- **v3** (23/11/2026): revisión QA de la v2 (QA1 a QA24). Jorge acepta todas las resoluciones, que pasan a D44 a D66 (QA13 desaparece con QA1). Jorge confirma los criterios del planner D15 a D34 (QA15); los que cambian por la revisión llevan la anotación "(v3: …)". Cambian casi todos los RF del cliente, los casos límite, los criterios de aceptación y los tests; se añade la sección "Revisión QA". Quedaron dos preguntas nuevas surgidas al aplicarla (P10, P11).
- **v4** (23/11/2026): Jorge acepta las propuestas de P10 y P11, que pasan a D67 (código DIRECTO_COMPLETO, 503; consulta cada 10 s sin punto gris y reintento del canal cada 60 s) y D68 (texto "Aínda non hai ninguén inscrito", para parejas e individual). Cambian RF12, RF31, la tabla de códigos, los casos límite, los criterios de aceptación y los tests. No quedan preguntas abiertas.
- **Aprobada** (23/11/2026): Jorge aprueba la v4.
- **v5** (23/11/2026): cambio menor de Jorge durante la implementación, D69 (las filas que salen de la página desaparecen sin fundido). Cambian D26, RF22 y un caso límite. Sigue aprobada.
- **v6** (23/11/2026): cambio menor de Jorge en la validación, D70 (un cambio de tamaño que no cambia el número de filas por página no vuelve a la página 1 ni reinicia los 10 s; con pantalla completa, sí). Cambian D52 y RF24. Jorge confirma que la cortinilla cumple D52 tal cual. Sigue aprobada.
- **v7** (24/11/2026), **aprobada por Jorge el 24/11/2026** (con el servidor sin cambios en BORRADOR, D76): cambios de requisitos de Jorge tras probar la 011 en el navegador, D71 a D75:
  - descripción del interruptor (D71);
  - pestaña nueva "Público" del organizador, desde INSCRIPCION_ABIERTA (en BORRADOR no hay pestaña ni interruptor, D76), con el interruptor (o la publicación) y las ligazóns, que salen de "Datos básicos", del paso 1 y de "Resultados" (D72);
  - ligazóns separadas para el móvil y para el modo pantalla, sin "Modo pantalla" en el móvil ni "Saír do modo pantalla" en la pantalla (D73);
  - animación de entrada de las filas (D74);
  - pantalla del logotipo tras cada vuelta del carrusel (D75).

  Cambian D2, D4, D19, D20, D33, D34, D42, RF9, RF11, RF17, RF18, RF20, RF21, RF23, RF24, RF26 y RF30, y se añaden RF33 a RF36. También cambian los casos límite, los criterios de aceptación, los tests y "Cambios sobre specs anteriores". Las preguntas que surgieron (P12 a P14) las responde Jorge el mismo día y pasan a D76 a D78: sin "Público" ni interruptor en BORRADOR, descripciones de FINALIZADA y aviso sin botón en "Resultados". No quedan preguntas abiertas.

- **v8** (24/11/2026), **aprobada por Jorge**: cambio menor en la validación de la v7, D79. Los textos de la casilla de "Finalizar" y de COMPETICION_FINALIZADA de la 010 dicen «Público» en lugar de «Resultados». Si la única categoría con equipos pierde páginas mientras se ve la última, se vuelve a la página 1 sin logotipo. Cambia "Cambios sobre specs anteriores" (010). Sigue aprobada.

## Contexto

Con las specs 009 y 010 (ya fusionadas en `develop`):
- el organizador ve la clasificación en directo y la final en "Resultados" (009), con su canal en directo;
- el participante ve la clasificación de todas las categorías en su pestaña "Clasificación", con su canal, durante EN_CURSO y hasta las 23:59:59 (Europe/Madrid) del día 15 tras `fecha_fin` (010, D34);
- el organizador puede ocultar la clasificación con el interruptor "Mostrar clasificación" (BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO) y, en FINALIZADA, solo publicarla, de forma definitiva (010, D29, D41). La 010 ya dejó escrito que ese interruptor afectaría también al público y a la pantalla (D10, D17 de la 010) y que "Publicar clasificación" seguiría disponible pasados los 15 días pensando en esta spec (D59 de la 010).

Falta lo que la memoria llama **pantalla pública** (objetivo O5; Figura 7): la clasificación proyectada en el televisor del rocódromo y, además, que el público (familia, amistades, gente que no compite) pueda seguirla desde su móvil **sin sesión**.

Esta spec hace tres cosas (D1):
1. **Dirección pública**: una dirección por competición, con un código aleatorio, que cualquiera puede abrir sin sesión y que el organizador copia desde ~~"Datos básicos" o "Resultados" (D2, D42)~~ la pestaña "Público" (v7: D72), con una ligazón para el móvil y otra para el modo pantalla (v7: D73).
2. **Clasificación para invitados en el móvil**: la lista con el selector de categoría, sin fila resaltada ni "Vós" (D3).
3. **Modo pantalla** para el televisor: carrusel por categorías con cortinilla, animaciones de nivel 1 y "Pantalla completa" (D4, D9 a D12); v7: animación de entrada de las filas y pantalla del logotipo tras cada vuelta (D74, D75).

Ejemplo del San Granito (v7): el viernes anterior (INSCRIPCION_ABIERTA), el organizador de Bonobo abre la pestaña "Público", copia la ligazón para os móbiles y la pone en el Instagram del rocódromo. El sábado por la mañana conecta un portátil al televisor de la sala, abre la ligazón para a pantalla y pulsa "Pantalla completa": el televisor muestra "A competición aínda non empezou" en grande, con el QR "Síguea no teu móbil" en la cabecera. A las 10:00, desde el portátil de recepción, pulsa "Empezar competición": como mucho 10 segundos después, el televisor pasa, sin que nadie lo toque, a la cortinilla "Mixta" con "San Granito 2027" debajo y, tras 2 segundos, a "Mixta" a pantalla completa con sus 15 equipos en dos páginas (12 y 3 filas), "● Clasificación en directo · 10:00". Las filas aparecen una tras otra, de la 1.ª hacia abajo. A los 10 segundos, la segunda página (también fila a fila); después, la cortinilla "Feminina" y su página; al acabar Feminina, la pantalla del logotipo de Klasifika y otra vez la cortinilla "Mixta", y así en bucle. Cuando Lucía encadena el B5, la fila de Rocainómanas sube de 4.º a 2.º deslizándose, sus puntos cuentan de 48 a 58 y la fila destella; las dos filas que adelanta bajan un puesto deslizándose, sin contar ni destellar. La madre de Marta, en la grada, escanea el QR, elige "Mixta" y ve la misma clasificación, sin "Vós" ni animaciones. A las 20:00, Bonobo oculta la clasificación desde "Público": el televisor muestra en grande "A organización ocultou a clasificación", sin punto ni hora, y deja de pasar categorías; la madre de Marta ve el mismo texto. En la entrega de premios, el organizador pulsa "Publicar clasificación" en "Público": el televisor muestra la cortinilla "Mixta" y vuelve el carrusel con "Clasificación final".

Los puntos de los ejemplos son ilustrativos: siempre salen de PUNTUACION. Del boceto `PantallaPublica.png` se toman el fondo oscuro, la letra grande, la cabecera (organización en pequeño, nombre de la competición en grande, "● Clasificación en directo · 11:42" y el logotipo "Klasifika" a la derecha), las filas con posición, nombre y puntos y la primera posición en naranja; **no** se toman (D6, D11):
- las tres columnas con las tres categorías a la vez y el corte en el 8.º puesto (top 8): se sustituyen por el carrusel de una categoría a pantalla completa con todos sus equipos (D11);
- la franja naranja "QUENDAS" de abajo: es de la fase 2 (D6);
- los puntos sin "pts" ("251"): llevan "pts", como en el resto de la aplicación (D21).

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 010):
- Los puntos **no se guardan**; el servidor calcula puntos y posiciones, el cliente no (RF21 de la 009, RF28 de la 010).
- Cálculo, orden, empates y equipos a 0: los de la 009 sin cambios (D13). Las inscripciones individuales "Pendente" no se muestran fuera del organizador y las posiciones se calculan sin ellas, sin huecos (D45 y D70 de la 010).
- Directo con Server-Sent Events leído con `fetch` (no con `EventSource`) y consulta periódica como plan B (memoria 6.2; D26 de la 009); plazo de 3 segundos con canal y consulta cada 10 segundos sin él (D27 de la 009); agrupación de avisos (uno por segundo por canal) y retardo aleatorio de 0 a 500 ms antes de releer (RF33 y D67 de la 010). Los avisos no llevan datos: el cliente vuelve a leer con la API normal.
- Ocultar: un único interruptor sobre `COMPETICION.clasificacion_oculta`; mientras está oculta, el servidor **no devuelve** posiciones, nombres ni puntos a quien no es organizador (D21 de la 010); en FINALIZADA solo se puede publicar, y es definitivo (D29 de la 010). El organizador lo ve todo siempre.
- La competición avanza BORRADOR → INSCRIPCION_ABIERTA → EN_CURSO → FINALIZADA sin retroceder (RF19 de la 001).
- En individual no se habla de equipos, parejas ni integrantes (RF9 de la 004).
- Textos en gallego desde el catálogo (RF37 de la 001), con formas neutras. El desempate sigue pendiente de Bonobo.
- La memoria se actualiza al final, no en esta spec (D14).

Tablas afectadas: **ninguna nueva** (siguen siendo 11). COMPETICION: una columna nueva, `codigo_publico`, única (D35); se usan `clasificacion_oculta`, `estado` y `fecha_fin`, que ya existen.

**Qué ofrece hoy el servidor (comprobado en el código):**
- La clasificación del organizador (`/api/competiciones/{id}/resultados/clasificacion`) y su canal son solo del organizador; la del participante (`/api/participante/clasificacion`) y su canal, solo con la sesión del participante. Las dos usan el mismo cálculo (`CalculoClasificacion`); la del participante ya quita las "Pendente" y calcula las posiciones sin ellas.
- La única ruta sin credencial con datos es la entrada con código (`POST /api/entrada/**`): la seguridad no lee la cabecera `Authorization` en ella. No hay ningún código público de competición.
- Los canales envían un latido cada 25 segundos.
- `ORGANIZACION` solo tiene `nombre` (no hay localidad: "BONOBO · BUEU" del boceto sería el nombre de la organización).

Por eso **el servidor cambia**: código público por competición (RF1, RF2), lectura sin sesión de la clasificación pública que respeta "ocultar" (RF3 a RF5), canal en directo público con un máximo de conexiones (RF6, RF7, RF31) y periodo de validez de la dirección (RF8).

### Decisiones tomadas

Decisiones de Jorge (23/11/2026), ya cerradas:
- D1 (alcance): pantalla pública (carrusel, cortinilla, animaciones) y clasificación para invitados sin sesión. Depende de la 010 (interruptor, publicación definitiva, plazo de 15 días).
- D2 (acceso): **sustituye a "la abre el organizador con su sesión"**. Una dirección pública por competición, con código aleatorio, sin sesión, que el organizador copia desde "Resultados" (y en INSCRIPCION_ABIERTA desde "Datos básicos", D42). (v7: desde la pestaña "Público", D72, y son dos ligazóns, D73.)
- D3 (móvil): la dirección pública muestra la lista con selector de categoría, sin fila resaltada ni "Vós".
- D4 (televisor): ~~en la misma dirección, un botón "Modo pantalla" abre el carrusel~~ (v7: el modo pantalla es una ligazón aparte y el móvil no tiene botón "Modo pantalla", D73).
- D5 (ocultar): la pantalla y el móvil respetan el interruptor de la 010, con los mismos textos; en la pantalla, en grande.
- D6 (quendas): sin la franja de quendas del boceto (fase 2).
- D7 (estados y textos): antes de EN_CURSO, "A competición aínda non empezou"; en EN_CURSO, "● Clasificación en directo · <hora>"; en FINALIZADA publicada, "Clasificación final"; oculta, el texto de ocultar en grande: en EN_CURSO "A organización ocultou a clasificación"; en FINALIZADA "A clasificación final publicarase na entrega de premios". (v3: el estado prima sobre "oculta", D47; punto y hora solo en EN_CURSO visible, D50.)
- D8 (sin conexión): nada visible para el público (sin la línea "Sen conexión…" de la 009 y la 010); el punto de "en directo" pasa a gris y la hora deja de avanzar. (v3: solo donde hay punto, D50.)
- D9 (el organizador sigue trabajando): la pantalla va en otra ventana (modo Extender del sistema operativo) o en otro ordenador; botón "Pantalla completa".
- D10 (animaciones, nivel 1): cuando cambia la clasificación, la fila se desliza a su nueva posición, los puntos cuentan hasta el valor nuevo y la fila destella; se respeta la preferencia de reducir movimiento (`prefers-reduced-motion`). La revelación tipo podio (nivel 2) queda **fuera**. (v3: qué filas hacen qué, D53.)
- D11 (carrusel tipo F1; sustituye a las tres columnas y al top 8 del boceto): una categoría a pantalla completa con **todos** sus equipos.
  - C1: cada página se muestra 10 segundos;
  - C2: filas por página según la altura disponible (v3: entre 10 y 14 en 1920 × 1080, D52), sin encoger la letra;
  - C3: la última página puede quedar parcial;
  - C4: con una sola categoría (v3: con equipos, D49), sin carrusel de categorías (solo pasan sus páginas, si hay más de una);
  - C5: sin carrusel si la clasificación está oculta o la competición no ha empezado;
  - C6: con reducir movimiento, cambios de página y de categoría por corte, sin transición.
- D12 (cortinilla):
  - C7: al cambiar de categoría, su nombre muy grande y el nombre de la competición debajo, 2 segundos (v3, D52), que **no** cuentan en los 10 segundos de la página (v3: también al arrancar el carrusel, D48);
  - C8: con una sola categoría (v3: con equipos, D49), sin cortinilla;
  - C9: con reducir movimiento, la cortinilla se muestra fija, sin animación;
  - los resultados que lleguen durante la cortinilla se aplican al mostrar la clasificación.
- D13 (empates y equipos a 0): las reglas de la 009 sin cambios.
- D14 (memoria): la Figura 7 cambia (carrusel en lugar de tres columnas, sin quendas), pero la memoria se actualiza al final, no en esta spec.

Criterios del planner, confirmados por Jorge (23/11/2026, QA15):
- D15 (datos que se devuelven): la clasificación pública es la misma que la del participante (RF4 de la 010) **sin** la parte propia: por categoría y equipo, id, posición, empate, nombre y puntos; sin integrantes, sin "sin nadie dentro", sin inscripciones "Pendente" y con las posiciones calculadas sin ellas (D70 de la 010). Así el público nunca ve más que un participante (D39). (v3: el id se mantiene a propósito, D65.)
- D16 (canal público): SSE sin credencial, identificado por el código público de la dirección. El código público **no es una credencial de una persona** (no da acceso a nada que no se pueda ver ya con la dirección), así que llevarlo en la dirección no choca con D26 de la 009 (que prohíbe el token de sesión en la dirección). Avisa de cambios de la clasificación (D33 de la 009), de visibilidad y de estado, agrupados (uno por segundo) y con el retardo aleatorio de 0 a 500 ms en el cliente (D67 de la 010); con la clasificación oculta, solo de visibilidad y de estado (como D51 de la 010, sin "su equipo"). Alternativa descartada: solo consulta periódica cada 10 s (no cumple los 3 s de D27 de la 009 en la pantalla). (v3: leído con `fetch` y sin token, D54; máximo de canales, D55.)
- D17 (antes de empezar): en BORRADOR e INSCRIPCION_ABIERTA no hay canal; el cliente consulta cada 10 segundos para pasar sola a la clasificación al pulsar "Empezar competición". Alternativa descartada: abrir el canal también antes de EN_CURSO solo para el cambio de estado.
- D18 (FINALIZADA): con la clasificación oculta, el canal sigue abierto solo para avisar de la publicación (como RF30 de la 010); ~~una vez publicada, el cliente cierra el canal y deja de consultar~~ (v3: una vez publicada, cierra el canal y relee cada 10 minutos y en el momento de la fecha límite, D45; detalle de FINALIZADA oculta, D46); el carrusel sigue funcionando con los datos leídos.
- D19 (dirección del modo pantalla): el modo pantalla tiene su propia dirección (la pública + una marca de pantalla, la exacta en el plan), para poder abrirla directamente en el ordenador del televisor, recargar sin perderlo y guardarla en favoritos. ~~"Saír do modo pantalla" vuelve a la lista.~~ (v7: no hay "Saír do modo pantalla"; es la ligazón para a pantalla que copia el organizador, D73.)
- D20 (controles del modo pantalla): "Pantalla completa" ~~y "Saír do modo pantalla"~~ (v7: solo "Pantalla completa", D73) en una esquina; se ocultan, junto con el cursor, tras 3 segundos sin mover el ratón y vuelven al moverlo (v3: o al tocar la pantalla, D64). En pantalla completa, el botón pasa a "Saír de pantalla completa" (Esc también sale, por el navegador). Alternativa descartada: controles siempre visibles.
- D21 (puntos en el televisor): la abreviatura "pts" se mantiene también en el televisor ("61 pts"), por coherencia con el resto de la aplicación (RF28 de la 010), en un tono más apagado que el número (v3: concretado en D52). Alternativa descartada: solo el número, como el boceto.
- D22 (cabecera): arriba a la izquierda, el nombre de la organización en pequeño y en mayúsculas espaciadas (el nombre que tenga en ORGANIZACION, sin localidad: no existe ese dato) y el nombre de la competición en grande; a la derecha, el estado de D7 (v3: con punto y hora solo en EN_CURSO visible, D50), el QR (v3, D52) y el logotipo "Klasifika". En la página de la categoría, su nombre en el color del boceto encima de la tabla, con el indicador de página de D24.
- D23 (nombres largos): en el televisor, cada nombre en una sola línea; si no cabe, termina en "…" (para que todas las filas midan lo mismo y el cálculo de C2 sea fiable); en el móvil, como en la 010 (dos líneas, sin "…").
- D24 (indicador de página): con más de una página, junto al nombre de la categoría, "1/2", para que el público sepa que hay más equipos.
- D25 (categorías vacías): el carrusel se salta las categorías sin equipos; ~~si todas están vacías, se muestra la primera con "Aínda non hai ningún equipo nesta categoría."~~ (v3: si todas están vacías, "Aínda non hai ninguén inscrito", sin carrusel; altas y categorías que se vacían, D49). En el móvil, el selector las muestra todas, como en la 010 (v3: por defecto, la primera con equipos, D63).
- D26 (cambios con una página a la vista): se relee y se aplica en la página visible con las animaciones de D10; las filas que salen de la página o entran en ella aparecen o desaparecen con un fundido (sin deslizarse fuera del marco) (implementación: las que salen desaparecen sin fundido, D69). La página en curso conserva su número y su tiempo restante; si al releer hay menos páginas y la actual ya no existe, se pasa a la siguiente categoría (o a la primera página).
- D27 (cambios en lo que no se ve): los cambios de otras categorías o páginas, y los que llegan durante la cortinilla, se aplican sin animación cuando esa página se muestra (sin contar puntos ni destellar). (v3: sin plazo de 3 s, D51.)
- D28 (duración de las animaciones): deslizamiento y cuenta de los puntos en 1 segundo como máximo; destello de la fila de 2 segundos (v3, D52), en el naranja de acento; las tres a la vez. Con reducir movimiento, ninguna: la fila aparece directamente en su sitio con los puntos nuevos.
- D29 (pantalla encendida): en modo pantalla, el cliente pide al navegador que no apague la pantalla mientras esté abierta (si el navegador lo permite; si no, nada). Alternativa descartada: dejarlo a la configuración del ordenador.
- D30 (no indexar): las páginas públicas piden a los buscadores no indexarlas, para que los nombres no aparezcan en buscadores aunque alguien publique la ligazón. (v3: cómo se comprueba, D61.)
- D31 (dirección no válida, caducada o de una competición eliminada): sin código válido, "Non atopamos esta clasificación. Revisa a ligazón."; pasada la validez de D36, "Esta clasificación xa non está dispoñible."; sin botones (el público no tiene a dónde ir) (v3: y sin QR, D62). Una competición eliminada se trata como código no válido.
- D32 (intentos fallidos): ~~las lecturas con un código público que no existe cuentan para un límite por origen… DEMASIADOS_INTENTOS_CODIGO~~ (v3: **sin límite de intentos**, D44).
- D33 (tarjeta del organizador): una tarjeta "Clasificación pública" con la dirección en texto, "Copiar ligazón" (con "Ligazón copiada" durante unos segundos al confirmarse) y "Abrir" (en una pestaña nueva, para arrastrarla al televisor). Si el navegador no deja copiar, la dirección queda seleccionada para copiarla a mano. Dónde: D42. (v3: pasado el plazo, D59.) (v7: en la pestaña "Público", con dos ligazóns, cada una con su "Copiar ligazón" y su "Abrir", D72, D73.)
- D34 (cabecera en el móvil): la misma información que la cabecera del televisor, en tamaño de móvil: competición, estado de D7 (v3: punto y hora solo en EN_CURSO visible, D50) ~~y el botón "Modo pantalla"~~ (v7: sin ese botón, D73); sin barra inferior (no hay pestañas), sin QR (D37) y con el logotipo "Klasifika" al pie.

Respuestas de Jorge a las preguntas de la v1 (23/11/2026), ya cerradas (propuestas del planner aceptadas):
- D35 (P1, código público): 12 caracteres del mismo alfabeto que los códigos de equipo (31 símbolos, sin letras ni cifras que se confunden; unos 8·10¹⁷ combinaciones), generados con un generador aleatorio seguro, en una **columna nueva** `codigo_publico` de COMPETICION, única. Nadie tiene que teclearlo: se copia o se escanea (D37). ~~Más un límite de intentos fallidos (D32).~~ (v3: sin límite, D44.) Alternativa descartada: 6 caracteres como los de equipo.
- D36 (P2, validez): la dirección vale hasta el mismo plazo que el acceso del participante en la 010: las 23:59:59 (Europe/Madrid) del día 15 tras la fecha local de `fecha_fin` (D34 de la 010); después, "Esta clasificación xa non está dispoñible.". D59 de la 010 no cambia: "Publicar clasificación" sigue disponible pasado el plazo, pero entonces solo lo ve el organizador. Alternativa descartada: que valga mientras exista la competición.
- D37 (P3, QR): sí. El modo pantalla muestra un QR pequeño con la dirección pública y "Síguea no teu móbil", siempre (también en "A competición aínda non empezou" y en los textos de ocultar), sin opción para quitarlo. El QR se genera en el cliente con una librería, **sin servicios externos** (la dirección no sale del navegador). Alternativa descartada: sin QR. (v3: zona reservada, D52; solo con dirección válida, D62; no es el QR de "Líneas futuras", D58.)
- D38 (P4, sin "Cambiar ligazón"): el código público no se puede cambiar; lo que muestra ya es público. Alternativa descartada: "Cambiar ligazón" con confirmación.
- D39 (P5, qué ve el público): solo posición (con "Empate"), nombre del equipo (en individual, de la persona) y puntos; sin integrantes ni inscripciones "Pendente" (D15). Alternativa descartada: añadir los integrantes.
- D40 (P6, privacidad): los textos de RF31 de la 010 se **sustituyen** por los de RF28, que mencionan al público, la proyección en el rocódromo y la ligazón pública. Alternativa descartada: mantener el de la 010 y añadir una frase aparte. (v3: alcance aceptado tal cual, D56.)
- D41 (P7, la hora): "● Clasificación en directo · 11:42" lleva la **hora actual** (Europe/Madrid, HH:MM), que avanza mientras funcione el canal o la consulta periódica y se queda parada en la última hora con conexión (D8). Alternativa descartada: la hora de la última actualización. (v3: cuándo se da el canal por caído, D50.)
- D42 (P8, desde cuándo se copia la dirección): la tarjeta "Clasificación pública" está en "Resultados" (EN_CURSO y FINALIZADA) y **también en "Datos básicos" en INSCRIPCION_ABIERTA**, junto al interruptor; no en BORRADOR (la competición aún no está anunciada). La dirección funciona en todos los estados (antes de empezar, con "A competición aínda non empezou"). Alternativa descartada: solo en "Resultados". (v7: la tarjeta pasa a la pestaña "Público", D72; siguen sin ligazóns en BORRADOR.)
- D43 (P9, animaciones en el móvil): las animaciones de D10 son **solo del modo pantalla**; la lista del móvil del público se actualiza sin animación, como la del participante. Alternativa descartada: las mismas animaciones en el móvil.

Decisiones de Jorge tras la revisión QA de la v2 (23/11/2026), ya cerradas:
- D44 (QA1, sin límite de intentos): la lectura y el canal públicos **no tienen límite de intentos fallidos**: con 31¹² combinaciones (unos 8·10¹⁷), adivinar un código probando es inviable. D32 queda sin efecto y DEMASIADOS_INTENTOS_CODIGO no se usa en la parte pública (sí sigue en los códigos de equipo, RF39 de la 002).
- D45 (QA2, fecha límite y relectura): la respuesta pública incluye, en FINALIZADA, la **fecha y hora límite** de la validez (RF8), y el cliente vuelve a leer justo en ese momento (y entonces muestra "Esta clasificación xa non está dispoñible."). En FINALIZADA con la clasificación publicada (sin canal), el cliente vuelve a leer **cada 10 minutos**, lo que detecta también que la competición se ha eliminado.
- D46 (QA3, FINALIZADA oculta): el cliente abre el canal solo para el aviso de publicación (como RF30 de la 010), sin punto ni hora en la cabecera; si el canal falla, consulta cada 10 segundos; si al reconectar recibe RESULTADOS_CERRADOS (la clasificación se publicó mientras estaba desconectado), vuelve a leer una vez y no reintenta (como D66 de la 010).
- D47 (QA4, el estado prima): la respuesta lleva siempre el estado y la marca de oculta. Antes de EN_CURSO, la pantalla y el móvil muestran **siempre** "A competición aínda non empezou", aunque la clasificación esté oculta; los textos de ocultar solo se usan en EN_CURSO y FINALIZADA.
- D48 (QA5, cortinilla al arrancar): hay cortinilla **cada vez que arranca el carrusel**: al cargar o recargar el modo pantalla, al volver a mostrar la clasificación tras ocultarla y al pasar a "Clasificación final" (al finalizar sin ocultar o al publicar); salvo con una sola categoría con equipos (C8).
- D49 (QA6, categorías con equipos): "una sola categoría" (C4, C8) significa **una sola categoría con equipos**. Si todas están vacías, la pantalla muestra en grande "Aínda non hai ninguén inscrito" (texto de D68), sin carrusel. Una categoría que recibe su primer equipo entra en el carrusel en la siguiente vuelta. Si la categoría visible se queda vacía, se pasa enseguida a la siguiente categoría con equipos (con cortinilla si queda más de una con equipos).
- D50 (QA7, punto, hora y canal caído): el punto y la hora ("● Clasificación en directo · 11:42") **solo** aparecen en EN_CURSO con la clasificación visible; en los demás estados (antes de empezar, oculta, "Clasificación final", dirección no válida o caducada) se muestra solo su texto, **sin ninguna señal de conexión**. El cliente da el canal por caído si pasan **60 segundos sin latido** (dos latidos de 25 s perdidos) y pasa a la consulta cada 10 s; el punto gris y la hora parada de D8 solo se dan si fallan a la vez el canal y la consulta.
- D51 (QA8, cómo se miden los 3 s): el plazo de 3 segundos se mide hasta que el cambio se aplica **en la página visible** (en el móvil, en la categoría elegida). Lo que se aplica más tarde (después de la cortinilla, en otra página o en otra categoría, D27) no tiene plazo.
- D52 (QA9, medidas y cambios de tamaño): al cambiar el tamaño de la ventana o al entrar o salir de pantalla completa, el cliente recalcula las filas por página, vuelve a la **primera página de la categoría actual** (sin cortinilla) y reinicia los 10 segundos (implementación: si al cambiar el tamaño siguen cabiendo las mismas filas, no cambia nada, D70). Medidas comprobables, con el escalado del sistema al 100 %:
  - 1920 × 1080: entre 10 y 14 filas por página; 1280 × 720: entre 6 y 9;
  - letra de los nombres, posiciones y puntos de al menos 40 px en 1920 × 1080 (al menos 28 px en 1280 × 720), sin cambiar de tamaño al repaginar; nombre de la competición de al menos 64 px; textos de estado de D7 en grande ("aínda non empezou", ocultar, "Aínda non hai ninguén inscrito", D31) de al menos 64 px;
  - cortinilla: nombre de la categoría de al menos 160 px y nombre de la competición de al menos 56 px, durante **2 segundos** exactos (más la transición de entrada y salida, como máximo 0,5 s cada una, sin reducir movimiento);
  - "pts": en el gris claro de los textos secundarios, a un 60 % como máximo del tamaño del número;
  - destello: 2 segundos;
  - QR: en una **zona reservada de la cabecera**, a la derecha, junto al logotipo, de al menos 160 × 160 px en 1920 × 1080 (al menos 120 × 120 px en 1280 × 720), con "Síguea no teu móbil" debajo o al lado; la zona de las filas y la cortinilla quedan fuera de ella, así que nunca la tapan ni la tapa.
- D53 (QA10, qué filas se animan y color de la 1.ª posición): un "equipo que cambió" es el que **cambió sus puntos**: su fila se desliza (si cambia de posición), sus puntos cuentan y destella. Los equipos que solo se mueven por el cambio de otros **solo se deslizan**, sin cuenta ni destello. La posición va en naranja en **todos los empatados en 1.º**, solo si tienen más de 0 puntos (con todos a 0, ningún naranja).
- D54 (QA11, canal con `fetch` y sin token): el canal público se lee con `fetch`, como los demás (D26 de la 009 se mantiene). El cliente público **no envía token**: el interceptor que añade la cabecera `Authorization` excluye la ruta pública, y el servidor **no lee** esa cabecera en la ruta pública, como en `/api/entrada/**`. Así, una pestaña pública abierta en el navegador del organizador con su sesión caducada sigue funcionando (RF27).
- D55 (QA12, máximo de canales): como mucho **500 canales públicos abiertos por competición**; por encima, el servidor rechaza abrir uno más y el cliente funciona con la consulta cada 10 s (código y reintentos: D67). Sin límite por IP.
- D56 (QA14, privacidad, aceptado tal cual): el cambio de textos de D40 se aplica a partir del despliegue; como aún no hay inscripciones reales del San Granito, no se hace nada con los ya inscritos. Se anota en "Impacto en la memoria" (6.8): quien se inscribiera con el texto anterior no fue avisado del público, y los nombres de equipos sin nadie dentro (dados de alta por el organizador) se publican sin que ninguna persona haya leído el texto.
- D57 (QA15): los criterios D15 a D34 quedan confirmados por Jorge.
- D58 (QA16, QR de "Líneas futuras"): el QR de "Líneas futuras" de `LEEME_traspaso.md` y de la memoria es **otro**: la identificación del participante por QR para el monitor. El QR de la pantalla (D37) se queda en esta spec y no adelanta esa línea futura.
- D59 (QA17, tarjeta tras el plazo): pasado el plazo de RF8, la tarjeta "Clasificación pública" del organizador muestra "A ligazón pública caducou o DD/MM/AAAA" (el día del plazo, en hora de España), **sin** la dirección ni los botones.
- D60 (QA18, eliminar en FINALIZADA oculta): si se elimina la competición en FINALIZADA con la clasificación oculta y canales públicos abiertos, el servidor los cierra y el cliente, al releer, muestra "Non atopamos esta clasificación. Revisa a ligazón." (RF7); con su test.
- D61 (QA19, criterios que faltaban): se añaden criterios y tests para la pantalla encendida (D29), no indexar (D30: la página pública lleva la etiqueta `robots` con `noindex` y las respuestas de la API pública la cabecera `X-Robots-Tag: noindex`; se comprueba con un test del cliente y otro del servidor), el funcionamiento sin la sesión del organizador (RF27) y la vuelta de la conexión (RF15).
- D62 (QA20, QR solo con dirección válida): el QR solo se muestra cuando la dirección funciona; no con "Non atopamos esta clasificación…" ni con "Esta clasificación xa non está dispoñible.".
- D63 (QA21, categoría por defecto en el móvil): el móvil abre por defecto la **primera categoría con equipos** (si todas están vacías, la primera).
- D64 (QA22, tocar la pantalla): tocar la pantalla (pantallas táctiles) también muestra los controles, igual que mover el ratón.
- D65 (QA23, id del equipo): la respuesta pública mantiene el id de cada equipo **a propósito**: las animaciones necesitan una referencia estable para saber qué fila es cuál aunque cambie el nombre o la posición. No da acceso a nada: ninguna operación pública acepta ese id.
- D67 (P10, canal por encima de 500): el servidor rechaza el canal número 501 con un código nuevo, **DIRECTO_COMPLETO** (503), en el último lugar del orden del canal. El cliente sigue con la consulta cada 10 s, **sin** poner el punto gris (la consulta funciona, D50), y vuelve a intentar abrir el canal **cada 60 s**, por si se libera un hueco. Alternativa descartada: reutilizar RESULTADOS_CERRADOS y no reintentar (el código diría algo falso y esa pantalla se quedaría sin canal el resto del día).
- D68 (P11, todas las categorías vacías): el texto es **"Aínda non hai ninguén inscrito"**, el mismo en parejas e individual (no dice "equipos", así que cumple RF9 de la 004). Alternativa descartada: "Aínda non hai inscricións".
- D69 (decisión de Jorge durante la implementación, 23/11/2026; filas que salen de la página): en el modo pantalla, las filas que **salen** de la página visible desaparecen **sin fundido**; las que entran sí lo tienen. Motivo: con el fundido de salida, en un cambio de página las filas viejas y nuevas se solaparían, y no se puede probar en jsdom; solo se nota en el instante en que un equipo cambia de página. Cambian D26, RF22 y un caso límite. Alternativa descartada: fundido también al salir, como decía la v4.
- D70 (decisión de Jorge en la validación, 23/11/2026; cambio de tamaño sin cambio de filas): en el modo pantalla, si la ventana cambia de tamaño pero siguen cabiendo las mismas filas por página, **no** se vuelve a la página 1 ni se reinician los 10 s, porque no cambia nada visible. Si cambia el número de filas, o al entrar o salir de pantalla completa, se aplica RF24 tal cual (página 1 de la categoría actual, sin cortinilla, y 10 s desde ese momento). Cambian D52 y RF24. Alternativa descartada: volver siempre a la página 1 con cualquier cambio de tamaño, como decía la v4. Jorge confirmó además que la cortinilla cumple D52 tal cual (2 s visibles más la transición de entrada): no cambia nada por eso.
Cambios de requisitos de Jorge tras probar la 011 en el navegador (24/11/2026), v7, pendientes de aprobación:
- D71 (descripción del interruptor): debajo del interruptor "Mostrar clasificación" (RF24 de la 010), un texto gris: «Se a ocultas, nin os participantes nin o público verán a clasificación ata que a volvas mostrar. Ti vela sempre.». En FINALIZADA, donde el interruptor ya no existe, no encaja ("ata que a volvas mostrar" no es posible: publicar es definitivo). En ese caso, los textos de D77 (RF36).
- D72 (pestaña "Público"): nueva pestaña del organizador, la **última** del menú, desde INSCRIPCION_ABIERTA y en todos los estados siguientes: "Datos básicos · Vías e monitores · Parellas · Resultados · Público" (en INSCRIPCION_ABIERTA, sin "Resultados"; en individual, "Participantes" en lugar de "Parellas"). En BORRADOR no existe (D76). Contiene:
  - el interruptor "Mostrar clasificación" con su descripción (D71) en INSCRIPCION_ABIERTA y EN_CURSO; en FINALIZADA, en su lugar, el aviso "A clasificación final aínda non está publicada" con "Publicar clasificación", o el texto "Clasificación publicada" (RF26 de la 010), con las descripciones de D77;
  - la tarjeta "Clasificación pública" con las dos ligazóns (D73), en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, también caducada (D59).

  El interruptor y la tarjeta **salen** de "Datos básicos" (INSCRIPCION_ABIERTA), de la tarjeta de arriba del paso 1 (BORRADOR, D42 de la 010; desaparece sin sustituto, D76) y de "Resultados" (EN_CURSO, junto al título de la clasificación). El aviso fijo de FINALIZADA y "Publicar clasificación" también salen de "Resultados"; allí queda solo el aviso sin botón de D78. La pestaña por defecto de cada estado no cambia (RF3 de la 006, D24 de la 009).
- D73 (móvil y televisor, ligazóns separadas):
  - la página del móvil (`/p/<código>`) **no** tiene botón "Modo pantalla";
  - el modo pantalla (`/p/<código>/pantalla`) es una ligazón aparte. Mantiene su QR, que lleva a la del móvil (`/p/<código>`), y su botón "Pantalla completa", pero **no** tiene "Saír do modo pantalla";
  - el organizador ve las dos ligazóns en la tarjeta "Clasificación pública", cada una con su "Copiar ligazón" y su "Abrir". Nombres propuestos: "Ligazón para os móbiles" y "Ligazón para a pantalla (televisor ou proxector)".

  Las dos ligazóns usan el mismo código y caducan a la vez (RF8): con la tarjeta caducada, un solo texto (D59).
- D74 (animación de entrada de las filas): en el modo pantalla, cada vez que se muestra una página de filas, las filas aparecen **una tras otra**, de arriba abajo, empezando por la de la 1.ª posición de la página. Cada una sube un poco desde abajo con un fundido, unos 60 ms después de la anterior, y una página de 12 filas está completa en menos de 1 s. Eso pasa:
  - al aparecer una categoría (tras la cortinilla o, con una sola categoría con equipos, sin ella);
  - en cada cambio de página;
  - al volver a la página 1 por un cambio de tamaño (D70).

  **No** se usa en las actualizaciones en directo de la página visible, que tienen sus animaciones (D53). Con reducir movimiento, no hay animación de entrada: la página aparece entera de golpe. Propuestas del planner, que entran en la aprobación de la v7:
  - la entrada **cuenta** dentro de los 10 s de la página (la página dura 10 s desde que empieza a aparecer). Alternativa: 10 s desde que termina de aparecer la última fila;
  - un cambio que llegue mientras las filas están apareciendo se aplica al terminar la entrada, con las animaciones en directo de D53 (cabe en el plazo de 3 s de D51, porque la entrada dura menos de 1 s).
- D75 (pantalla del logotipo tras cada vuelta): en el modo pantalla, tras cada **vuelta completa** del carrusel, una pantalla como la cortinilla con el logotipo de Klasifika que ya existe en la aplicación, en grande. Reglas:
  - **Orden:** … última página de la última categoría con equipos → logotipo → cortinilla de la primera categoría con equipos → su página 1…;
  - **una sola categoría con equipos y varias páginas:** última página → logotipo → página 1, sin cortinilla (C8);
  - **una sola categoría con una sola página** (sin vueltas): no aparece nunca;
  - **duración:** las mismas reglas que la cortinilla (D52): 2 s visibles, más una transición de entrada y otra de salida de 0,5 s como mucho cada una. No cuenta en los 10 s de ninguna página;
  - **reducir movimiento:** se muestra fija, como la cortinilla (C9);
  - **dónde:** ocupa la zona de las filas, nunca la del QR, como la cortinilla. Lo que llegue durante el logotipo se aplica al mostrar la página siguiente, sin animación (como D27);
  - no aparece al arrancar el carrusel (D48) ni al saltar de una categoría que se ha quedado vacía (D49), salvo que ese salto complete la vuelta.

  Jorge cambiará el logotipo más adelante; el logotipo del rocódromo queda fuera de alcance.
Respuestas de Jorge a las preguntas de la v7 (24/11/2026), pendientes de aprobación con el resto de la v7:
- D76 (P12, BORRADOR sin "Público" ni interruptor): en BORRADOR **no** hay pestaña "Público" ni interruptor, porque la competición todavía no la ve nadie y no tiene ligazóns. "Público" aparece desde INSCRIPCION_ABIERTA. La tarjeta del interruptor de arriba del paso 1 del asistente (D42 de la 010) **desaparece sin sustituto**. Cambio sobre la 010: el interruptor ya no se ofrece en BORRADOR. La competición nace visible (`clasificacion_oculta` falso), como hasta ahora, y se puede ocultar desde INSCRIPCION_ABIERTA. El servidor no cambia: la operación del interruptor sigue aceptándose en BORRADOR (RF22 de la 010), pero el cliente ya no la ofrece. Descartadas: un apartado "Público" en el asistente (propuesta del planner) y dejar el interruptor arriba del paso 1.
- D77 (P13, descripciones en FINALIZADA): en "Público", con la clasificación final oculta, debajo del aviso y de "Publicar clasificación": «Nin os participantes nin o público verán a clasificación final ata que a publiques. Ti vela sempre.»; publicada, debajo de "Clasificación publicada": «Os participantes e o público xa ven a clasificación final.». Alternativa descartada: sin descripción en FINALIZADA.
- D78 (P14, aviso en "Resultados"): en FINALIZADA con la clasificación oculta, "Resultados" muestra, encima de la clasificación final y de la ficha, un aviso fijo «A clasificación final aínda non está publicada» **sin botón**, con el enlace «Ir a «Público»». Se publica **solo** desde "Público". Al publicar, el aviso desaparece. Alternativas descartadas: el aviso con el botón también en "Resultados" (duplicado) y no dejar nada en "Resultados".
- D79 (decisión de Jorge en la validación de la v7, 24/11/2026; textos de la 010 y páginas que se pierden):
  - con D78 se publica solo desde "Público", así que tres textos de la 010 dejan de ser ciertos y pasan a decir «Público» en lugar de «Resultados»:
    - la línea gris de la casilla de "Finalizar" marcada (`finalizar.ocultar.si`, D40 de la 010) queda «Poderás publicala despois desde «Público».»;
    - el aviso y el error de COMPETICION_FINALIZADA (`aviso.COMPETICION_FINALIZADA` y `erro.COMPETICION_FINALIZADA`, D62 de la 010) quedan con el mismo texto, cambiando «Resultados» por «Público»: «A competición xa rematou: a clasificación só se pode publicar desde «Público». Cargouse de novo co seu estado actual.»;
  - en el modo pantalla, si la única categoría con equipos pierde páginas mientras se ve una que ya no existe (la última), se vuelve a su página 1 **sin** logotipo, porque eso no es completar una vuelta. D75 no cambia.
- D66 (QA24, referencias): se corrige la referencia del bloque "Spec 009" de "Cambios sobre specs anteriores" y se anotan como ampliadas D26 de la 009 (canal público con el código en la dirección y sin token) y RF33/D67 de la 010 (agrupación y retardo también en el canal público).

## Requisitos funcionales (EARS)

### Dirección pública (servidor)

- RF1: El sistema deberá asignar a cada competición, al crearla, un **código público aleatorio** que no se pueda adivinar: 12 caracteres del alfabeto de los códigos de equipo, generados con un generador aleatorio seguro (D35), único entre todas las competiciones y que no cambia nunca (D38). Las competiciones que ya existen reciben el suyo al desplegar esta spec.
- RF2: Mientras el usuario sea organizador de la competición, el sistema deberá devolverle el código público en los datos de la competición, en cualquier estado, y, en FINALIZADA, la fecha límite de RF8 (para D59). Ningún otro rol lo recibe.
- RF3: Cuando cualquiera, **sin credencial**, lea la clasificación pública con un código válido y dentro de su validez (RF8), el sistema deberá devolver siempre: el nombre de la competición, el de su organización, si es individual, el estado, si la clasificación está oculta (D47) y, en FINALIZADA, la fecha y hora límite de RF8 (D45); y, solo si no está oculta y la competición está en EN_CURSO o FINALIZADA, las categorías en el orden de la configuración (también las vacías) con, por cada equipo, su id (D65), posición, si está empatado, nombre y puntos, calculados como la clasificación del participante (D15, D39): sin integrantes, sin "sin nadie dentro" y sin inscripciones "Pendente", con las posiciones sin huecos (D70 de la 010). Todo de una lectura coherente (RF4 de la 009).
- RF4: Mientras la clasificación esté oculta, el sistema deberá devolver solo los datos de la cabecera (competición, organización, individual), el estado, que está oculta y, en FINALIZADA, la fecha límite, **sin** categorías, posiciones, nombres ni puntos (D5; D21 de la 010).
- RF5: Mientras la competición esté en BORRADOR o INSCRIPCION_ABIERTA, el sistema deberá devolver solo los datos de la cabecera, el estado y la marca de oculta, sin categorías ni equipos (D7, D47).
- RF8: El código público deberá valer en todos los estados mientras la competición exista y no haya terminado el plazo de la 010: hasta las 23:59:59 (Europe/Madrid) del día que resulta de sumar 15 días a la fecha local de `fecha_fin` (D34 de la 010; D36, D42); lo calcula el servidor; en FINALIZADA con `fecha_fin` vacía, como vencido (D57 de la 010). Pasado el plazo, la lectura y el canal lo rechazarán con CLASIFICACION_PUBLICA_CADUCADA, sin datos. Con un código que no existe o de una competición eliminada, CLASIFICACION_PUBLICA_NO_ENCONTRADA. Sin límite de intentos fallidos (D44).
- RF32: El sistema deberá atender la lectura y el canal públicos **sin leer la cabecera `Authorization`** (como `/api/entrada/**`): una credencial que llegue, válida, caducada o no válida, se ignora y nunca provoca NO_AUTENTICADO ni NO_AUTORIZADO (D54). Las respuestas de la API pública llevan la cabecera `X-Robots-Tag: noindex` (D30, D61).

### Directo público (servidor)

- RF6: Mientras la competición esté en EN_CURSO, o en FINALIZADA con la clasificación oculta y dentro de la validez de RF8, el sistema deberá ofrecer, sin credencial y con el código público, un **canal en directo** (Server-Sent Events) (D16, D18, D46) que:
  - solo avisa de esa competición;
  - no lleva datos, solo el tipo de cambio (clasificación, visibilidad, estado); el cliente vuelve a leer con RF3;
  - en EN_CURSO avisa de los cambios de D33 de la 009, del cambio de visibilidad (RF23 de la 010) y del paso a FINALIZADA (tras el cual se cierra); con la clasificación oculta, solo de la visibilidad y el estado;
  - en FINALIZADA oculta, solo de la publicación, tras la cual se cierra (como RF30 de la 010);
  - agrupa los avisos: como mucho uno por segundo por canal (RF33 y D67 de la 010); pedir al interruptor el valor que ya tiene no genera aviso (D58 de la 010);
  - envía un latido cada 25 segundos, como los demás canales (D50);
  - se cierra al terminar la validez de RF8.
  En BORRADOR, INSCRIPCION_ABIERTA y FINALIZADA publicada, abrirlo se rechaza con RESULTADOS_CERRADOS y el cliente no reintenta (D17, D18, D46). Los canales del organizador y del participante no cambian.
- RF7: Si la competición se elimina con canales públicos abiertos (solo posible fuera de EN_CURSO; RF1 de la 003; por ejemplo, en FINALIZADA oculta, D60), entonces el sistema deberá cerrarlos, y la siguiente lectura responderá CLASIFICACION_PUBLICA_NO_ENCONTRADA.
- RF31: Si una competición ya tiene **500 canales públicos abiertos**, entonces el sistema deberá rechazar abrir uno más con DIRECTO_COMPLETO (503) (D67), sin afectar a los ya abiertos ni a la lectura pública (D55). No hay límite por IP.

### Clasificación para invitados (móvil)

- RF9: Cuando alguien abra la dirección pública, el cliente deberá mostrar, sin pedir sesión ni código de equipo, la cabecera de D34 (competición y estado; v7: sin botón "Modo pantalla", D73) y, según el estado, con este orden de prioridad (D7, D47, D50):
  - BORRADOR o INSCRIPCION_ABIERTA (esté oculta o no): "A competición aínda non empezou";
  - EN_CURSO oculta: "A organización ocultou a clasificación"; FINALIZADA oculta: "A clasificación final publicarase na entrega de premios";
  - EN_CURSO visible: "● Clasificación en directo · <hora>" (el único estado con punto y hora), el selector de categorías y la lista;
  - FINALIZADA visible: "Clasificación final", el selector y la lista.
- RF10: Mientras la clasificación sea visible, el cliente deberá mostrar el selector y la lista como la "Clasificación" del participante (RF6 y RF8 de la 010) con estas diferencias (D3): por defecto, **la primera categoría con equipos** de la configuración (si todas están vacías, la primera, D63); **ninguna fila resaltada** ni "Vós" / "Ti"; ninguna fila responde al pulsarla; las actualizaciones se aplican **sin animación** (D43). Con una sola categoría, sin selector. Cambiar de categoría no envía nada al servidor. Categoría vacía: los textos de la 009.
- RF11: El cliente deberá usar la dirección pública en un móvil de 375 px y en el ordenador sin desplazamiento horizontal, con elementos táctiles de al menos 44 px (el selector; v7: ya no hay "Modo pantalla", D73) y el estilo del participante de la 008 (tarjetas blancas, "pts", verde principal). La página pública lleva la etiqueta `robots` con `noindex` (D30, D61).

### Directo en el cliente (móvil y pantalla)

- RF12: Mientras la dirección pública esté abierta con la competición en EN_CURSO, el cliente deberá mantenerse al día sin que nadie la toque: abrirá el canal con `fetch` y **sin token** (D54); al recibir un aviso, esperará el retardo aleatorio (0 a 500 ms, D67 de la 010) y volverá a leer, y mostrará el cambio en la página visible (en el móvil, en la categoría elegida) en 3 segundos como máximo desde que el servidor lo confirmó (D27 de la 009, D51), conservando la categoría elegida, la posición de desplazamiento y el foco en el móvil, y la página en curso en la pantalla (D26). Si pasan 60 segundos sin latido, dará el canal por caído (D50). Sin canal, consultará cada 10 segundos; al abrirse o reabrirse el canal, una relectura con el retardo (D71 de la 010). Si el canal se rechaza con DIRECTO_COMPLETO (RF31), consultará cada 10 segundos **sin** poner el punto gris mientras la consulta funcione y volverá a intentar abrir el canal cada 60 segundos (D67).
- RF13: Mientras la competición esté en BORRADOR o INSCRIPCION_ABIERTA, el cliente deberá consultar cada 10 segundos (D17) y, cuando lea EN_CURSO, pasar a la clasificación (o al texto de ocultar) y abrir el canal.
- RF14: Cuando el cliente sepa que la competición pasó a FINALIZADA o que se publicó la clasificación (aviso o lectura), deberá volver a leer y mostrar "Clasificación final" o el texto de ocultar de FINALIZADA (D18, D45, D46):
  - FINALIZADA oculta: abre el canal solo para el aviso de publicación, sin punto ni hora; si el canal falla, consulta cada 10 segundos; si al abrirlo o reconectar recibe RESULTADOS_CERRADOS, vuelve a leer una vez y no reintenta;
  - FINALIZADA publicada: cierra el canal y vuelve a leer **cada 10 minutos**;
  - en los dos casos, vuelve a leer justo en la fecha límite que trae la respuesta (D45).
- RF15: Si, con la competición en EN_CURSO y la clasificación visible, fallan a la vez el canal y la consulta periódica, entonces el cliente **no** deberá mostrar ningún aviso de conexión (D8, D50): el punto de "● Clasificación en directo" pasa a gris y la hora (la actual, Europe/Madrid, HH:MM, D41) deja de avanzar y se queda en la última hora con conexión. Cuando la consulta o el canal vuelvan a funcionar, el punto vuelve a su color, la hora vuelve a ser la actual y se muestran los datos actuales en la siguiente lectura correcta. Mientras funcione el canal o la consulta, el punto sigue en su color. En los demás estados no hay punto ni hora y no se muestra **ninguna** señal de conexión. La línea "Sen conexión…" de la 009 y la 010 no se usa aquí.
- RF16: Si una lectura o el canal responden CLASIFICACION_PUBLICA_NO_ENCONTRADA o CLASIFICACION_PUBLICA_CADUCADA, entonces el cliente deberá dejar de consultar, cerrar el canal y mostrar el texto de D31 correspondiente (en grande en modo pantalla, sin QR, D62).

### Modo pantalla (televisor)

- RF17: Cuando se abra la dirección del modo pantalla (`/p/<código>/pantalla`, la ligazón para a pantalla que copia el organizador; v7: D73; antes, "Cuando se pulse «Modo pantalla»"), el cliente deberá mostrar el modo pantalla (D19): fondo oscuro, la cabecera de D22 con la zona reservada del QR (D52) y, según el estado y con la prioridad de RF9, el texto de D7 en grande (antes de empezar u oculta, sin carrusel, C5), "Aínda non hai ninguén inscrito" en grande si todas las categorías están vacías (D49) o la clasificación con el carrusel. ~~"Saír do modo pantalla" vuelve a la lista del móvil (D19).~~ (v7: el modo pantalla no tiene "Saír do modo pantalla" ni ningún enlace a la lista del móvil, salvo el QR, D73.)
- RF18: Mientras el modo pantalla esté abierto, el cliente deberá ofrecer "Pantalla completa" (D9) (v7: solo ese control, sin "Saír do modo pantalla", D73), que se oculta junto con el cursor tras 3 segundos sin mover el ratón ni tocar la pantalla y vuelve al moverlo o tocarla (D20, D64), y pedirá que la pantalla no se apague mientras esté abierto, si el navegador lo permite (D29); si el navegador lo libera (por ejemplo, al volver a la pestaña tras cambiar de ventana), lo vuelve a pedir. La pantalla no necesita teclado ni ratón para funcionar: una vez abierta, avanza y se actualiza sola.
- RF19: Mientras la clasificación sea visible en modo pantalla, el cliente deberá mostrar **una categoría a pantalla completa con todos sus equipos** (D11), en filas con posición ("1.º", con "Empate" en los empatados; en naranja todos los empatados en 1.º si tienen más de 0 puntos, D53), nombre (una línea, con "…" si no cabe, D23) y puntos con "pts" (D21), repartidas en páginas con tantas filas como quepan en la altura de la ventana sin reducir el tamaño de letra (C2; medidas en D52), con la última página parcial (C3) y el indicador "1/2" si hay más de una (D24).
- RF20: Mientras haya más de una página o más de una categoría con equipos, el cliente deberá pasar automáticamente: cada página se muestra 10 segundos (C1); tras la última página de una categoría, la cortinilla y la primera página de la siguiente categoría con equipos, en el orden de la configuración y en bucle (D11, D25); v7: tras la última página de la última categoría con equipos, antes de volver a empezar, la pantalla del logotipo (RF34, D75). Con una sola categoría con equipos, solo pasan sus páginas, sin cortinilla (C4, C8, D49); con una sola página y una sola categoría con equipos, la pantalla se queda fija. Una categoría que recibe su primer equipo entra en la siguiente vuelta; si la categoría visible se queda vacía, se pasa enseguida a la siguiente con equipos (con cortinilla si queda más de una) (D49). Sin carrusel con la clasificación oculta, antes de empezar o con todas las categorías vacías (C5, D49).
- RF21: Cuando el carrusel cambie de categoría **o arranque** (al cargar o recargar el modo pantalla, al volver a mostrar la clasificación tras ocultarla y al pasar a "Clasificación final"), el cliente deberá mostrar la **cortinilla** (D12, D48), salvo con una sola categoría con equipos: el nombre de la categoría muy grande y debajo el nombre de la competición, durante 2 segundos que no cuentan en los 10 de la página (C7; medidas en D52). La cortinilla ocupa la zona de las filas, nunca la del QR. Lo que llegue durante la cortinilla se aplica al mostrar la clasificación, sin animación (D27). v7: tras la cortinilla, las filas aparecen con la animación de entrada (RF33).
- RF22: Cuando cambie la clasificación de la página visible, el cliente deberá animar (D10, D26, D28, D53): cada equipo que **cambió sus puntos** se desliza de su posición anterior a la nueva (si cambió), sus puntos cuentan del valor anterior al nuevo y su fila destella; los equipos que solo cambian de posición por el cambio de otros **solo se deslizan**; las filas que entran en la página aparecen con un fundido y las que salen desaparecen sin él (implementación: D69). Las filas se identifican por el id del equipo (D65). Las animaciones solo informan: los datos mostrados al terminar son siempre los del servidor.
- RF23: Mientras el sistema operativo o el navegador pidan reducir movimiento, el cliente deberá suprimir todas las animaciones (D10): cambios de página y de categoría por corte (C6), cortinilla fija sin animación (C9) y filas y puntos que pasan directamente a su valor nuevo, sin deslizamiento, cuenta ni destello (D28). v7: también sin animación de entrada de las filas (la página aparece entera de golpe, RF33) y con la pantalla del logotipo fija (RF34) (D74, D75).
- RF24: El modo pantalla deberá verse completo, sin barras de desplazamiento, en un televisor o proyector de 1920 × 1080 y de 1280 × 720 con el escalado del sistema al 100 %, con las medidas de D52; en otros tamaños, el número de filas se adapta a la altura (C2). Cuando cambie el tamaño de la ventana o se entre o salga de pantalla completa, el cliente recalculará las filas por página, volverá a la primera página de la categoría actual, sin cortinilla, y reiniciará los 10 segundos (D52) (implementación: al cambiar el tamaño de la ventana, solo si cambia el número de filas por página; al entrar o salir de pantalla completa, siempre, D70). v7: al volver así a la página 1, las filas aparecen con la animación de entrada (RF33, D74).
- RF33 (v7): Cuando el modo pantalla muestre una página de filas (al aparecer una categoría, tras la cortinilla o sin ella; en cada cambio de página; al volver a la página 1 por un cambio de tamaño), el cliente deberá hacer aparecer las filas **una tras otra**, de arriba abajo empezando por la de la 1.ª posición de la página, cada una subiendo un poco desde abajo con un fundido, con unos 60 ms entre una fila y la siguiente, de modo que una página de 12 filas esté completa en menos de 1 s (D74). La entrada cuenta dentro de los 10 s de la página (propuesta, D74). No se usa en las actualizaciones en directo de la página visible (RF22); un cambio que llegue durante la entrada se aplica al terminarla, con las animaciones de RF22 (propuesta, D74). Con reducir movimiento, sin animación de entrada (RF23).
- RF34 (v7): Cuando el carrusel complete una vuelta (tras la última página de la última categoría con equipos), el cliente deberá mostrar la **pantalla del logotipo**: el logotipo de Klasifika que ya existe en la aplicación, en grande, en la zona de las filas (nunca en la del QR), durante 2 segundos visibles más las transiciones de entrada y salida (como mucho 0,5 s cada una), que no cuentan en los 10 s de ninguna página (D52, D75). Después, la cortinilla de la primera categoría con equipos y su página 1 o, con una sola categoría con equipos, directamente su página 1. Con una sola categoría con equipos y una sola página no aparece nunca. No aparece al arrancar el carrusel (D48). Con reducir movimiento, fija (RF23). Lo que llegue durante el logotipo se aplica al mostrar la página siguiente, sin animación en directo (D27).
- RF25: Mientras el modo pantalla esté abierto con una dirección válida, el cliente deberá mostrar en la zona reservada de la cabecera (D52) un código QR con la dirección pública (la de la lista, `/p/<código>`, no la del modo pantalla; v7: D73) y el texto "Síguea no teu móbil", en todos los estados (también con "A competición aínda non empezou", con los textos de ocultar y con "Aínda non hai ninguén inscrito") (D37), y **no** con los textos de D31 (D62). El QR se genera en el cliente, sin enviar la dirección a ningún servicio externo. En la lista del móvil no hay QR.

### Organizador

- RF26 (v7): Mientras la competición esté en INSCRIPCION_ABIERTA, EN_CURSO o FINALIZADA, el cliente deberá ofrecer al organizador, en la pestaña "Público" (RF35), la tarjeta "Clasificación pública" (D2, D33, D42, D72, D73) con **dos ligazóns**: la de los móviles (`/p/<código>`) y la del modo pantalla (`/p/<código>/pantalla`). Cada una lleva su nombre ("Ligazón para os móbiles" / "Ligazón para a pantalla (televisor ou proxector)", propuestos en D73), su dirección, "Copiar ligazón" y "Abrir" (pestaña nueva). En BORRADOR no se ofrece. Pasado el plazo de RF8, la tarjeta muestra "A ligazón pública caducou o DD/MM/AAAA" (con `fecha_fin` vacía, "A ligazón pública caducou.", PA1 del plan), sin las direcciones ni los botones (D59). La tarjeta no cambia nada en el servidor y no existe "Cambiar ligazón" (D38). ~~En "Datos básicos" (INSCRIPCION_ABIERTA) y en "Resultados" (EN_CURSO y FINALIZADA)~~ (v4; sale de allí en la v7).
- RF35 (v7): Mientras la competición esté en INSCRIPCION_ABIERTA, EN_CURSO o FINALIZADA, el cliente deberá ofrecer al organizador la pestaña **"Público"**, la última del menú: "Datos básicos · Vías e monitores · Parellas · Resultados · Público" ("Participantes" en individual; sin "Resultados" en INSCRIPCION_ABIERTA) (D72). En BORRADOR no hay pestaña "Público" ni interruptor, y la tarjeta del interruptor de arriba del paso 1 desaparece sin sustituto (D76). La pestaña tiene su propia dirección, como las demás (RF4 de la 006), y muestra:
  - INSCRIPCION_ABIERTA y EN_CURSO: el interruptor "Mostrar clasificación" de la 010 (RF24 de la 010: mismo comportamiento, estado en texto, efecto inmediato, sin subir la versión) con su descripción (RF36);
  - FINALIZADA: en su lugar, el aviso "A clasificación final aínda non está publicada" con "Publicar clasificación" y su confirmación, o el texto "Clasificación publicada" (RF26 de la 010), con su descripción (RF36, D77);
  - debajo, la tarjeta "Clasificación pública" (RF26).

  El interruptor, la publicación y la tarjeta **ya no aparecen** en "Datos básicos", en el paso 1 ni en "Resultados" (D72, D76). En FINALIZADA con la clasificación oculta, "Resultados" muestra, encima de la clasificación final y de la ficha, un aviso fijo «A clasificación final aínda non está publicada» **sin botón**, con el enlace «Ir a «Público»», que lleva a la pestaña "Público"; al publicar, el aviso desaparece (D78). La pestaña por defecto de cada estado no cambia.
- RF36 (v7): Debajo del interruptor "Mostrar clasificación", el cliente deberá mostrar en gris el texto «Se a ocultas, nin os participantes nin o público verán a clasificación ata que a volvas mostrar. Ti vela sempre.» (D71), asociado al interruptor para el lector de pantalla. En FINALIZADA (D77):
  - con la clasificación oculta, debajo del aviso y del botón: «Nin os participantes nin o público verán a clasificación final ata que a publiques. Ti vela sempre.»;
  - publicada, debajo de "Clasificación publicada": «Os participantes e o público xa ven a clasificación final.».
- RF27: El organizador deberá poder seguir usando la aplicación (registrar, corregir, ocultar, finalizar) mientras la pantalla está proyectada en otra ventana del mismo ordenador o en otro ordenador (D9): la pantalla pública no usa la sesión del organizador, no envía su token (D54), no la necesita ni la cierra, y sigue funcionando si esa sesión caduca o se cierra en el mismo navegador.

### Inscripción (privacidad)

- RF28: Cada vez que el cliente muestre el texto de datos de "Unirme ao equipo" o, en individual, el de "Entrar" (RF31 de la 010), deberá decir que el nombre y los puntos se ven **también en la clasificación pública** (proyectada en el rocódromo y abierta a cualquiera con la ligazón). Textos (D40):
  - por parejas: "O nome do equipo e os seus puntos aparecerán na clasificación, á vista do resto de participantes e do público: proxéctase no rocódromo e pódese consultar cunha ligazón pública.";
  - individual: "O teu nome e os teus puntos aparecerán na clasificación, á vista do resto de participantes e do público: proxéctase no rocódromo e pódese consultar cunha ligazón pública.".
  Sustituye a los textos de RF31 de la 010.

### Interfaz

- RF29: Los puntos y posiciones que muestre el cliente deberán salir del servidor (RF28 de la 010); el cliente no calcula nada, solo anima entre el valor anterior y el nuevo (RF22).
- RF30: Todos los textos nuevos deberán estar en gallego en el catálogo, con formas neutras y, en individual, sin "equipo", "parella" ni "integrantes": ~~"Modo pantalla", "Saír do modo pantalla",~~ (v7: ya no existen, D73) "Pantalla completa", "Saír de pantalla completa", "A competición aínda non empezou", "Aínda non hai ninguén inscrito" (D68), "Clasificación pública", "Copiar ligazón", "Ligazón copiada", "Abrir", "A ligazón pública caducou o DD/MM/AAAA", v7: "Público" (pestaña), "Ligazón para os móbiles", "Ligazón para a pantalla (televisor ou proxector)", la descripción del interruptor (D71) y las de FINALIZADA (D77), el aviso de "Resultados" de D78 con "Ir a «Público»", el nombre accesible del logotipo, "Non atopamos esta clasificación. Revisa a ligazón.", "Esta clasificación xa non está dispoñible.", "Síguea no teu móbil", el indicador "<n>/<m>", los textos de RF28 y los nombres accesibles nuevos. Se reutilizan "Clasificación en directo", "Clasificación final", "<n>.º", "Empate", "<n> pts", "Aínda non hai…" (009) y los textos de ocultar (010).

## Casos límite

Acceso:
- El organizador copia la ligazón para os móbiles en "Público" (INSCRIPCION_ABIERTA) y la publica en Instagram; la madre de Marta la abre sin cuenta ni código: "A competición aínda non empezou", sin ningún botón "Modo pantalla" (RF3, RF9, RF26, D73).
- En BORRADOR no hay pestaña "Público" ni interruptor, y el paso 1 ya no tiene la tarjeta del interruptor; si alguien tuviera la dirección, vería "A competición aínda non empezou" (RF8, RF26, RF35, D42, D76). Al abrir inscripciones, aparece "Público" con la clasificación "Visible" (la competición nace visible).
- "Datos básicos" (INSCRIPCION_ABIERTA) y "Resultados" (EN_CURSO) ya no tienen el interruptor ni la tarjeta: están en "Público" (RF35, D72).
- En "Público", "Abrir" de la ligazón para a pantalla abre `/p/<código>/pantalla` en otra pestaña; "Abrir" de la de los móviles abre `/p/<código>` (RF26, D73).
- Alguien cambia una letra del código: "Non atopamos esta clasificación. Revisa a ligazón.", sin QR. Si prueba muchos códigos al azar, nunca se le bloquea, pero no encuentra ninguno (RF8, D31, D44, D62).
- Una petición directa a la clasificación pública no trae "Marta · Lucía" ni ningún integrante, ni a Antón ("Pendente") en "Bloque de iniciación"; sí trae el id de cada equipo (RF3, D15, D65).
- Un monitor o un participante abren la dirección pública: la ven como cualquiera; una petición con un token caducado en la cabecera responde igual que sin cabecera (RF3, RF32).
- San Granito finalizado el 12/06/2027 a las 21:00 con la clasificación publicada: la respuesta trae la fecha límite (27/06/2027 a las 23:59:59, hora de España); el televisor sigue encendido y relee cada 10 minutos; a las 00:00:00 del 28/06 relee y muestra "Esta clasificación xa non está dispoñible.", sin QR; la tarjeta del organizador dice "A ligazón pública caducou o 27/06/2027" (RF8, RF14, RF26, D36, D45, D59).
- Un mes después, con la clasificación aún oculta, el organizador pulsa "Publicar clasificación": se publica para el organizador, pero la dirección pública sigue mostrando "Esta clasificación xa non está dispoñible." (D36; D59 de la 010).
- Bonobo elimina una competición en INSCRIPCION_ABIERTA con la pantalla abierta: la siguiente consulta (10 s como mucho) muestra "Non atopamos esta clasificación…" (RF7, RF16).
- Bonobo elimina una competición en FINALIZADA con la clasificación oculta y televisores con el canal abierto: el servidor cierra los canales; el cliente relee y muestra "Non atopamos esta clasificación…" (RF7, D60). Con la clasificación publicada (sin canal), lo muestra en la siguiente relectura, como mucho 10 minutos después (D45).

Estados y ocultar:
- Antes de "Empezar competición", el televisor muestra "A competición aínda non empezou", sin carrusel, sin punto ni hora; al pulsar "Empezar", como mucho 10 s después, la cortinilla de "Mixta" y el carrusel con "● Clasificación en directo · <hora>" (RF13, RF20, RF21, D48, D50).
- En INSCRIPCION_ABIERTA, Bonobo ya apagó "Mostrar clasificación": antes de empezar, "A competición aínda non empezou" (no el texto de ocultar); al empezar, "A organización ocultou a clasificación" en grande, sin carrusel, sin punto ni hora (RF5, RF9, RF17, D47, D50).
- En EN_CURSO, el organizador oculta: en 3 s como máximo, la pantalla y los móviles pasan al texto de ocultar, el punto y la hora desaparecen y el carrusel se para; lo vuelve a mostrar: cortinilla de la primera categoría con equipos y vuelta del carrusel (RF6, RF12, RF20, RF21, D48).
- Con la clasificación oculta, una petición directa a la clasificación pública solo trae competición, organización, estado y "oculta" (RF4).
- Finaliza con la casilla marcada: "A clasificación final publicarase na entrega de premios" en grande, sin punto ni hora; el cliente abre el canal para el aviso de publicación; al publicar, en 3 s como máximo, cortinilla y "Clasificación final" con el carrusel; el cliente cierra el canal y pasa a releer cada 10 minutos (RF6, RF14, D46, D48).
- Con la clasificación final oculta, la wifi corta el canal del televisor y, durante el corte, se publica: el cliente consulta cada 10 s y la siguiente consulta trae la publicación; si antes consigue reconectar, recibe RESULTADOS_CERRADOS, relee una vez y no reintenta (RF14, D46).
- Finaliza sin marcar la casilla: cortinilla y "Clasificación final" con el carrusel, sin punto ni hora, sin canal, releyendo cada 10 minutos (RF14, D48, D50).

Carrusel y cortinilla (San Granito: Mixta 15 equipos, Feminina 9, Masculina 0; televisor 1920 × 1080, 12 filas):
- Al cargar el modo pantalla: cortinilla "Mixta · San Granito 2027" (2 s) → Mixta 1/2 (12 filas, 10 s) → Mixta 2/2 (3 filas, 10 s) → cortinilla "Feminina" (2 s) → Feminina sin indicador (9 filas, 10 s) → (v7) logotipo de Klasifika (2 s) → cortinilla "Mixta" → … Masculina, sin equipos, no aparece (RF19 a RF21, RF34, D24, D25, D48, D75).
- (v7) Mixta 1/2 aparece fila a fila: el 1.º, unos 60 ms después el 2.º… y la 12.ª antes de 1 s; los 10 s de la página empiezan con la primera fila (propuesta, RF33, D74).
- (v7) Con la página 1/2 a la vista, Rocainómanas registra 10 pts mientras todavía aparecen las filas: al terminar la entrada, su fila se desliza, cuenta y destella (propuesta, RF33, D74).
- (v7) Solo Mixta tiene equipos, con dos páginas: Mixta 1/2 → Mixta 2/2 → logotipo → Mixta 1/2, sin cortinilla (RF34, D75). "Bloque de iniciación" con 8 personas en una página: ni cortinilla ni logotipo, nunca (RF34, D75).
- (v7) Al volver a mostrar la clasificación tras ocultarla: cortinilla y página 1, sin logotipo (el logotipo solo cierra una vuelta, RF34).
- Durante la segunda página de Feminina, el organizador da de alta el primer equipo de Masculina: Masculina entra tras Feminina en la siguiente vuelta (RF20, D49).
- Se elimina el único equipo de Feminina mientras se ve Feminina: se pasa enseguida a la cortinilla de Mixta (RF20, D49).
- Solo Mixta tiene equipos (Feminina y Masculina vacías): sin cortinilla en ningún momento, tampoco al cargar; páginas 1/2 y 2/2 alternando cada 10 s (C4, C8, D49).
- Al empezar sin ningún equipo en ninguna categoría: "Aínda non hai ninguén inscrito" en grande, sin carrusel, con el QR (RF17, RF25, D49).
- "Bloque de iniciación" (individual, una sola categoría, 20 personas): sin cortinilla; páginas 1/2 y 2/2 alternando cada 10 s (C4, C8).
- Una sola categoría con 8 personas: la pantalla se queda fija (RF20).
- Proyector de 1280 × 720: entre 6 y 9 filas por página; con 8, Mixta pasa a 2 páginas de 8 y 7 (C2, RF24, D52).
- El organizador pulsa "Pantalla completa" en la segunda página de Mixta: se recalculan las filas, vuelve a Mixta 1/2 sin cortinilla y cuenta 10 s desde ese momento (RF24, D52).
- "As Rocainómanas do Morrazo e Arredores" no cabe: termina en "…" en el televisor y ocupa dos líneas en el móvil (D23).
- As Xabarinas da Rocha y Rocainómanas empatadas a 61 en 1.º: las dos posiciones "1.º" en naranja; al empezar, todos a 0: ningún "1.º" en naranja (RF19, D53).

Animaciones:
- Mixta 1/2 a la vista; Rocainómanas (4.º, 48 pts) registra 10 pts: su fila sube a 2.º deslizándose, los puntos cuentan de 48 a 58 y la fila destella 2 s; As Xabarinas da Rocha y Gatas do Granito bajan un puesto deslizándose, sin contar ni destellar (RF22, D53).
- Croquis (6.º) suma puntos pero no cambia de posición: sus puntos cuentan y la fila destella, sin deslizarse (RF22, D53).
- Gatas do Granito pasa del 13.º (página 2) al 10.º con la página 1 a la vista: entra en la página 1 con un fundido y el 12.º desaparece sin fundido (D26, D69).
- Un cambio en Feminina mientras se ve Mixta: al llegar a Feminina, los datos ya están al día, sin animación y sin plazo (D27, D51).
- Un resultado llega durante la cortinilla de Feminina: al mostrarse Feminina, ya aparece aplicado, sin animación (RF21).
- Con "reducir movimiento" activado en el ordenador: las páginas cambian por corte y aparecen enteras de golpe (sin entrada fila a fila), la cortinilla y el logotipo aparecen fijos y Rocainómanas aparece directamente en el 2.º con 58 pts (RF23, RF33, RF34).
- Un registro en directo con la página a la vista no hace que las filas vuelvan a aparecer una a una: solo se animan las que cambian (RF22, RF33).
- Durante una cuenta de 48 a 58 llega otro cambio a 63: termina en 63, el valor del servidor (RF22, RF29).
- La madre de Marta, en el móvil con Mixta elegida: Rocainómanas aparece en el 2.º con 58 pts en 3 s como máximo, sin animación (RF10, RF12, D43, D51).

Conexión:
- La wifi del rocódromo corta el canal sin cerrarlo (no llegan ni avisos ni latidos): a los 60 s sin latido, el cliente lo da por caído y consulta cada 10 s; nadie nota nada (RF12, D50).
- El portátil del televisor se queda sin red en EN_CURSO visible: el punto pasa a gris y la hora se queda en 11:42; no aparece ningún texto; al volver la red, en la primera lectura correcta el punto vuelve a su color, la hora pasa a la actual y la clasificación se pone al día (RF15, D8).
- Sin red con "A organización ocultou a clasificación" o "Clasificación final" en pantalla: nada cambia a la vista (no hay punto ni hora) (RF15, D50).
- En la entrega de premios, 600 personas abren la ligazón a la vez: las 500 primeras tienen canal; las demás reciben DIRECTO_COMPLETO y funcionan con la consulta cada 10 s, sin ningún aviso ni punto gris, y reintentan el canal cada 60 s; cuando alguien cierra la ligazón, el siguiente reintento consigue el canal; la lectura pública atiende a todas (RF12, RF31, D55, D67).

Organizador:
- El organizador abre la ligazón para a pantalla con "Abrir" en "Público", la arrastra al televisor (modo Extender) y pulsa "Pantalla completa"; en el portátil sigue registrando en "Resultados" y ocultando en "Público" sin que la pantalla se cierre (RF26, RF27, RF35).
- En EN_CURSO, el organizador apaga "Mostrar clasificación" en "Público": debajo sigue la descripción «Se a ocultas, nin os participantes nin o público verán a clasificación ata que a volvas mostrar. Ti vela sempre.»; en "Resultados" sigue viendo la tabla completa (RF35, RF36, D10 de la 010).
- En FINALIZADA con la clasificación oculta, el organizador entra en la competición y se abre "Resultados" (la pestaña por defecto): ve el aviso "A clasificación final aínda non está publicada" con "Ir a «Público»", sin botón (D78); en "Público", el mismo aviso con "Publicar clasificación" y «Nin os participantes nin o público verán a clasificación final ata que a publiques. Ti vela sempre.» (D77); tras publicar, debajo de "Clasificación publicada", «Os participantes e o público xa ven a clasificación final.»; tras publicar, "Clasificación publicada" y desaparece el aviso de "Resultados" (RF35, RF36).
- La sesión del organizador caduca a las 12 horas en el mismo navegador donde está la pantalla: la pantalla pública sigue funcionando, sin ir a la pantalla de acceso (RF27, D54).
- "Copiar ligazón" en un navegador que no deja copiar: la dirección queda seleccionada (D33).
- Al mover el ratón o tocar el televisor táctil, aparece "Pantalla completa" (v7: sin "Saír do modo pantalla"); 3 s después se oculta con el cursor (RF18, D64, D73).
- El ordenador del televisor tiene el ahorro de energía a los 10 minutos: con el modo pantalla abierto, la pantalla no se apaga (en un navegador que lo permite) (RF18, D29).

Inscripción:
- Iago abre "Unirme ao equipo": ve el texto de RF28 que menciona al público y la ligazón pública (RF28).

## Fuera de alcance

- Revelación tipo podio (nivel 2 de animaciones) (D10).
- Franja de quendas y avisos de quenda en la pantalla (fase 2, D6).
- Cambiar la ligazón pública (D38) y varias direcciones por competición.
- Límite de intentos fallidos del código público (D44) y límite de canales por IP (D55).
- Animaciones en la lista del móvil del público y en la "Clasificación" del participante (D43).
- QR en la lista del móvil o en la tarjeta del organizador (D37: solo en el modo pantalla). Identificación del participante por QR para el monitor (línea futura, D58).
- Clasificación general mezclando categorías, criterio de desempate, exportar o imprimir la clasificación (009).
- Patrocinadores y sorteos en la pantalla (memoria, líneas futuras).
- El logotipo del rocódromo en la pantalla del logotipo y cambiar el logotipo de Klasifika (Jorge lo hará más adelante, D75).
- Un enlace o botón para pasar del móvil al modo pantalla o al revés (D73: son dos ligazóns separadas; el QR es la única forma de ir de la pantalla al móvil).
- Configurar los tiempos del carrusel (10 s y 2 s fijos) o el orden de las categorías en la pantalla.
- Control remoto de la pantalla desde el panel del organizador (la pantalla se maneja en su propia ventana).
- Avisar a quien ya se inscribió con el texto de la 010 (D56) y borrado de datos personales a los 15 días (D60 de la 010).
- Actualizar la memoria (Figura 7, 6.2, 6.4, 6.6, 6.8): al final (D14).

## Criterios de aceptación

- Cada competición tiene un código público aleatorio de 12 caracteres (`codigo_publico`, único, que no cambia) que solo ve su organizador; la dirección funciona sin credencial en todos los estados hasta el final del plazo de RF8 y después muestra "Esta clasificación xa non está dispoñible."; con un código inexistente o de una competición eliminada, "Non atopamos esta clasificación…"; sin límite de intentos; la cabecera `Authorization` se ignora en la parte pública (RF1, RF2, RF8, RF32, D31, D44, D54).
- La clasificación pública trae siempre competición, organización, estado y visibilidad (y la fecha límite en FINALIZADA) y, si es visible en EN_CURSO o FINALIZADA, id, posición (con empate), nombre y puntos por categoría, sin integrantes ni "Pendente" y sin huecos; oculta o antes de empezar, sin datos de equipos (RF3 a RF5, D45, D47, D65).
- En el móvil: cabecera con el estado y sin "Modo pantalla" (v7), el estado prima sobre "oculta" antes de empezar, punto y hora solo en EN_CURSO visible; selector con la primera categoría con equipos por defecto (oculto con una), lista sin fila resaltada ni "Vós" y actualizada sin animación; 375 px sin desplazamiento horizontal y 44 px (RF9 a RF11, D47, D50, D63).
- Directo: canal con `fetch` y sin token, agrupado y con retardo aleatorio; cambios en la página visible en 3 s como máximo; canal caído tras 60 s sin latido; consulta cada 10 s sin canal y antes de empezar; con el canal rechazado por el máximo de 500 (DIRECTO_COMPLETO), consulta cada 10 s sin punto gris y reintento cada 60 s; paso solo a la clasificación al empezar, a "Clasificación final" al finalizar o publicar; en FINALIZADA oculta, canal solo para la publicación (RESULTADOS_CERRADOS al reconectar → una relectura); en FINALIZADA publicada, relectura cada 10 minutos y en la fecha límite; sin ningún aviso de conexión: en EN_CURSO visible, punto gris y hora parada, que se recuperan solos; en los demás estados, nada (RF6, RF12 a RF16, RF31, D45, D46, D50, D51, D55).
- Modo pantalla: dirección propia, fondo oscuro y las medidas de D52 (entre 10 y 14 filas en 1920 × 1080 y entre 6 y 9 en 1280 × 720, letra mínima, cortinilla de 2 s), una categoría a pantalla completa con todos sus equipos, páginas de 10 s con la última parcial e indicador, cortinilla al cambiar de categoría y al arrancar el carrusel, sin carrusel ni cortinilla según C4, C5, C8 y D49, "Aínda non hai ninguén inscrito" con todas vacías, altas y categorías vaciadas según D49, repaginación al cambiar el tamaño; naranja en todos los empatados en 1.º con más de 0 puntos; animaciones según D53 en la página visible y ninguna con reducir movimiento (corte y cortinilla fija); "Pantalla completa" (v7: único control, sin "Saír do modo pantalla") que se oculta y vuelve con el ratón o al tocar; pantalla que no se apaga si el navegador lo permite; QR con "Síguea no teu móbil" en la zona reservada, generado en el cliente, que lleva a `/p/<código>`, solo con dirección válida; v7: filas que aparecen una tras otra de arriba abajo (unos 60 ms entre filas, 12 filas en menos de 1 s) al aparecer una categoría, al cambiar de página y al volver a la página 1 por un cambio de tamaño, nunca en las actualizaciones en directo ni con reducir movimiento; pantalla del logotipo de 2 s tras cada vuelta completa (antes de la cortinilla de la primera categoría o, con una sola categoría, antes de su página 1), nunca sin vueltas ni al arrancar, fija con reducir movimiento (RF17 a RF25, RF33, RF34).
- El organizador tiene la pestaña "Público" desde INSCRIPCION_ABIERTA (ni pestaña ni interruptor en BORRADOR, D76), la última del menú, con el interruptor y su descripción (en FINALIZADA, la publicación o "Clasificación publicada", con las descripciones de D77) y la tarjeta "Clasificación pública" con las dos ligazóns (móviles y pantalla), cada una con "Copiar ligazón" y "Abrir", sin "Cambiar ligazón"; pasado el plazo, "A ligazón pública caducou o DD/MM/AAAA"; "Datos básicos", el paso 1 y "Resultados" ya no tienen el interruptor, la publicación ni la tarjeta (en "Resultados" de FINALIZADA oculta, solo el aviso sin botón con "Ir a «Público»", D78); sigue trabajando mientras se proyecta, y la pantalla funciona aunque su sesión caduque en el mismo navegador (RF26, RF27, RF35, RF36, D59, D71, D72, D73, D76 a D78).
- Las páginas públicas no se indexan: etiqueta `robots` con `noindex` en la página y `X-Robots-Tag: noindex` en la API pública (RF11, RF32, D30, D61).
- El texto de datos de la inscripción menciona al público (RF28). Textos nuevos en el catálogo (RF30).
- Comprobado a mano: el televisor (o una ventana a 1920 × 1080 y a 1280 × 720 con el escalado al 100 %) con dos navegadores (uno registra como participante, el otro en modo pantalla), midiendo los 3 s en la página visible y contando las filas; v7: la entrada fila a fila, la pantalla del logotipo tras cada vuelta, las dos ligazóns de "Público" y el QR de la pantalla abriendo la página del móvil; carrusel y cortinilla con tres categorías (también al cargar, al ocultar y volver a mostrar y al publicar); entrar y salir de pantalla completa; ocultar y publicar con la pantalla abierta; reducir movimiento activado en el sistema; el móvil de 375 px; el QR escaneado con un móvil desde unos 2 m; cortar la red del ordenador de la pantalla y volver a darla (punto gris y recuperación); dejar la pantalla abierta más que el tiempo de ahorro de energía del ordenador; cerrar la sesión del organizador en el mismo navegador con la pantalla abierta.
- Tests del servidor (JUnit), al menos: código público (generación, unicidad, formato, solo para el organizador, existentes con código tras la migración); lectura pública sin credencial en cada estado (BORRADOR e INSCRIPCION_ABIERTA, también ocultas; EN_CURSO visible y oculta; FINALIZADA oculta y publicada, con la fecha límite), sin integrantes ni "Pendente" y sin huecos, con el id de cada equipo, oculta sin datos; la cabecera `Authorization` ignorada (válida, caducada, no válida) y `X-Robots-Tag: noindex` en las respuestas; CLASIFICACION_PUBLICA_NO_ENCONTRADA (inexistente, eliminada), CLASIFICACION_PUBLICA_CADUCADA (límite de las 23:59:59 / 00:00:00 en hora de España con reloj fijado, `fecha_fin` vacía); muchos códigos fallidos seguidos sin bloqueo; canal público (sin credencial, estados permitidos, RESULTADOS_CERRADOS en el resto, avisos de clasificación, visibilidad y estado, solo visibilidad y estado con la clasificación oculta, aviso de publicación y cierre, agrupación, latido, sin aviso con el mismo valor, nada hacia otras competiciones, cierre al finalizar, al publicar, al caducar y al eliminar la competición en FINALIZADA oculta, rechazo del canal 501 con DIRECTO_COMPLETO (503) sin afectar a los abiertos ni a la lectura, y aceptación de uno nuevo cuando se cierra otro).
- Tests del cliente, al menos: textos por estado (móvil y pantalla) con el estado por delante de "oculta"; punto y hora solo en EN_CURSO visible; selector con la primera categoría con equipos y lista sin "Vós"; consulta cada 10 s antes de empezar y paso a la clasificación; canal sin cabecera `Authorization` (el interceptor excluye la ruta pública) y que sigue funcionando con la sesión del organizador caducada; actualización tras un aviso con el retardo; canal caído tras 60 s sin latido; con DIRECTO_COMPLETO, consulta cada 10 s sin punto gris y reintento del canal cada 60 s; FINALIZADA oculta (canal solo para la publicación, RESULTADOS_CERRADOS al reconectar con una relectura), FINALIZADA publicada (relectura cada 10 minutos y en la fecha límite); punto gris y hora parada sin conexión, sin texto, y su recuperación al volver la conexión; nada en los estados sin punto; textos de código no válido y caducado, sin QR; reparto en páginas según la altura (última parcial, indicador) y repaginación al cambiar el tamaño (primera página, 10 s reiniciados, sin cortinilla); paso cada 10 s; cortinilla de 2 s entre categorías y al arrancar el carrusel (carga, volver a mostrar, "Clasificación final") que no cuenta en los 10 s; sin cortinilla con una sola categoría con equipos; sin carrusel oculta o sin empezar; "Aínda non hai ninguén inscrito"; categorías vacías saltadas, alta que entra en la siguiente vuelta, categoría visible que se vacía; naranja en los empatados en 1.º con más de 0; cambios durante la cortinilla y en categorías no visibles sin animación; animaciones (cuenta y destello solo en los que cambian sus puntos; deslizamiento en los demás) y suprimidas con reducir movimiento; lista del móvil sin animación; QR con la dirección pública en la zona reservada; controles que se ocultan y vuelven con el ratón y al tocar; petición de pantalla encendida (y nada si el navegador no lo permite); etiqueta `robots` `noindex` en la página pública; textos de privacidad de la inscripción (parejas e individual). v7:
  - la página del móvil sin "Modo pantalla" y el modo pantalla sin "Saír do modo pantalla", con el QR hacia `/p/<código>`;
  - entrada fila a fila (orden de arriba abajo, unos 60 ms entre filas, en la categoría tras la cortinilla, en cada cambio de página y tras repaginar; no en las relecturas en directo; ninguna con reducir movimiento; dentro de los 10 s; un cambio durante la entrada se aplica al terminarla);
  - pantalla del logotipo tras la última página de la última categoría y antes de la cortinilla de la primera (o de la página 1 con una sola categoría), de 2 s sin contar en los 10 s, nunca con una sola categoría de una sola página ni al arrancar, fija con reducir movimiento;
  - pestaña "Público" en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, última del menú, y ausente en BORRADOR (sin interruptor en el paso 1); interruptor con su descripción en INSCRIPCION_ABIERTA y EN_CURSO; publicación o "Clasificación publicada" en FINALIZADA, con sus descripciones (D77); tarjeta con las dos ligazóns (copiar cada una, "Ligazón copiada", fallo de copia, "Abrir" de cada una), también caducada; sin interruptor, publicación ni tarjeta en "Datos básicos" y "Resultados"; en "Resultados" de FINALIZADA oculta, el aviso sin botón con "Ir a «Público»", que lleva a la pestaña y desaparece al publicar (D78).

### Cambios sobre specs anteriores

Las specs anteriores no se editan; esta spec deja anotado qué sustituye o amplía:

**Spec 009**
- **RF6** (pestaña "Resultados"): ~~se añade la tarjeta "Clasificación pública" (RF26)~~ (v7: la tarjeta va en "Público", D72; en "Resultados" solo queda, en FINALIZADA oculta, el aviso sin botón de D78).
- **D14** y **Fuera de alcance** (pantalla pública): se hace aquí, con acceso público por código en lugar de con la sesión del organizador (D2).
- **D26** (canal leído con `fetch`, sin token en la dirección): **ampliada**: el canal público también se lee con `fetch`, pero sin token y con el código público en la dirección, que no es una credencial de una persona (D16, D54).

**Spec 010**
- **RF31** (texto de datos de la inscripción): sus dos textos se sustituyen por los de RF28, que mencionan al público (D40).
- **RF23** (aviso al cambiar la visibilidad): también por los canales públicos (RF6).
- **RF33 y D67** (agrupación y retardo aleatorio): **ampliadas** al canal público (RF6, RF12; D66).
- **D59** ("Publicar clasificación" pasados los 15 días, pensado para la 011): **no cambia**, pero pasado el plazo la dirección pública ya no funciona (D36), así que publicar entonces solo cambia lo que ve el organizador.
- **Fuera de alcance** ("Animaciones de la clasificación"): se hacen aquí, solo en el modo pantalla (D43).
- ~~**RF26** ("Resultados" en FINALIZADA): junto al aviso de publicación o a "Clasificación publicada", la tarjeta "Clasificación pública" (RF26).~~ (v4; sustituido en la v7 por lo siguiente.)
- **RF24, D28 y D42** (dónde va el interruptor "Mostrar clasificación": tarjeta arriba del paso 1 en BORRADOR, "Datos básicos" en INSCRIPCION_ABIERTA, junto al título de la clasificación en "Resultados" en EN_CURSO): **v7**: el interruptor va en la pestaña "Público" en INSCRIPCION_ABIERTA y EN_CURSO, con la descripción de D71, y sale de los tres sitios anteriores. **En BORRADOR ya no se ofrece**: la tarjeta de arriba del paso 1 desaparece sin sustituto. La competición nace visible y se puede ocultar desde INSCRIPCION_ABIERTA (RF35, RF36, D72, D76). El servidor no cambia: RF22 de la 010 sigue aceptando el interruptor en BORRADOR, pero el cliente no lo ofrece. Su comportamiento no cambia (efecto inmediato, estado en texto, sin subir la versión, COMPETICION_FINALIZADA).
- **RF26 y D13** (aviso fijo "A clasificación final aínda non está publicada" con "Publicar clasificación", o "Clasificación publicada", en "Resultados" en FINALIZADA): **v7**: pasan a la pestaña "Público", con las descripciones de D77. En "Resultados" queda solo el aviso fijo sin botón, con "Ir a «Público»", que desaparece al publicar (D78). La confirmación y la operación de publicar no cambian.
- **D40 (P8) y RF25 y RF29** (línea gris de la casilla "Ocultar a clasificación ata publicala" marcada: «Poderás publicala despois desde «Resultados».»): **v8**: pasa a «Poderás publicala despois desde «Público».» (D79).
- **D62 y RF24 y RF29** (aviso y error de COMPETICION_FINALIZADA: «A competición xa rematou: a clasificación só se pode publicar desde «Resultados». Cargouse de novo co seu estado actual.»): **v8**: el mismo texto con «Público» en lugar de «Resultados» (D79).

**Spec 006**
- ~~**RF13** ("Datos básicos" en INSCRIPCION_ABIERTA): se añade la tarjeta "Clasificación pública", fuera del formulario, junto al interruptor de la 010; no cuenta como cambio sin guardar (RF26, D42).~~ (v4; sustituido en la v7.) **v7**: "Datos básicos" vuelve a no tener ni el interruptor de la 010 ni la tarjeta.
- **RF2** (pestañas de cada estado, en un orden fijo): **v7**: se añade "Público", la última, en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA: "Datos básicos · Vías e monitores · Parellas · Resultados · Público" (sin "Resultados" en INSCRIPCION_ABIERTA; "Participantes" en individual). En BORRADOR el asistente "Paso 1 · Paso 2" no cambia y no tiene "Público" (RF35, D72, D76). **RF4** (una dirección por pestaña): "Público" tiene la suya. **RF7** (paso 1 del asistente): sale la tarjeta del interruptor de arriba del paso 1, sin sustituto (D76). **RF3 y RF5** (pestaña por defecto): no cambian.

**Spec 001**: COMPETICION recibe la columna `codigo_publico` (RF1, D35) y los datos de la competición del organizador la incluyen, con la fecha límite en FINALIZADA (RF2).

**No cambian:** el cálculo de la clasificación, los canales del organizador y del participante, el interruptor y "Publicar clasificación" de la 010, las pantallas del participante y del monitor, el límite de intentos de los códigos de equipo (RF39 de la 002) y los códigos existentes.

### Impacto en la memoria

Esta spec no modifica la memoria; al final habrá que revisar (`memoria2.md`):
- **Figura 7** y su pie: carrusel de una categoría a pantalla completa con cortinilla, sin tres columnas ni top 8 y sin quendas (fase 2); el QR "Síguea no teu móbil".
- **6.4** (clasificación): la difusión llega a la pantalla pública y a los móviles del público por una dirección pública sin sesión.
- **6.2 / requisitos de hardware**: la pantalla se abre en una ventana del ordenador del organizador (modo Extender) o en otro ordenador; como mucho 500 conexiones en directo públicas por competición, el resto con consulta cada 10 s.
- **6.6**, caso "Clasificación en directo": puede probarse con la pantalla pública y el plazo de 3 s en la página visible.
- **6.8** (privacidad): el texto informativo menciona al público; **riesgo de nombres de equipo personales** (un equipo llamado con nombres y apellidos se proyecta y queda en una dirección pública hasta 15 días tras finalizar); quien se inscribiera con el texto anterior (010) no fue avisado del público, y los nombres de equipos sin nadie dentro, dados de alta por el organizador, se publican sin que nadie haya leído el texto (D56); la dirección no se indexa en buscadores (D30) y caduca con el mismo plazo que el acceso de los participantes.
- **Líneas futuras**: el QR de la pantalla no es el QR de identificación del participante, que sigue como línea futura (D58).
- **v7, Figura 6 y 6.4**: el interruptor de ocultar y la publicación están en la pestaña "Público" del organizador, con las dos ligazóns (móviles y pantalla); la pantalla muestra el logotipo de Klasifika tras cada vuelta del carrusel y las filas aparecen una tras otra.

### Códigos de error

| Código | Cuándo | RF |
| --- | --- | --- |
| **CLASIFICACION_PUBLICA_NO_ENCONTRADA (nuevo, 404)** | Código público inexistente o de una competición eliminada, en la lectura o el canal | RF7, RF8, RF16 |
| **CLASIFICACION_PUBLICA_CADUCADA (nuevo, 410)** | Pasada la validez de RF8 (o FINALIZADA con `fecha_fin` vacía) | RF8, RF16 |
| RESULTADOS_CERRADOS (005) | Canal público en BORRADOR, INSCRIPCION_ABIERTA o FINALIZADA publicada | RF6, RF14 |
| **DIRECTO_COMPLETO (nuevo, 503)** | Canal público por encima de 500 abiertos en la competición; el cliente consulta cada 10 s y reintenta el canal cada 60 s (D67) | RF12, RF31 |

Orden: CLASIFICACION_PUBLICA_NO_ENCONTRADA → CLASIFICACION_PUBLICA_CADUCADA → (solo el canal) RESULTADOS_CERRADOS → (solo el canal) DIRECTO_COMPLETO. Nunca NO_AUTENTICADO ni NO_AUTORIZADO (RF32) ni DEMASIADOS_INTENTOS_CODIGO (D44).

## Revisión QA

Revisión QA de la v2 (reviewer, 23/11/2026); todas las resoluciones aceptadas por Jorge (23/11/2026):
- **QA1** (límite de intentos): se quita; ver D44, RF8, "Códigos de error".
- **QA2** (fecha límite y relectura en FINALIZADA publicada): ver D45, RF2, RF3, RF14.
- **QA3** (FINALIZADA oculta): ver D46, RF6, RF14.
- **QA4** (estado frente a oculta): ver D47, RF3, RF5, RF9.
- **QA5** (cortinilla al arrancar el carrusel): ver D48, RF21.
- **QA6** (categorías con equipos, todas vacías, altas y vaciados): ver D49, RF17, RF20; texto en D68 (P11).
- **QA7** (punto y hora, canal caído): ver D50, RF6, RF9, RF12, RF15.
- **QA8** (cómo se miden los 3 s): ver D51, RF12.
- **QA9** (cambios de tamaño y medidas): ver D52, RF19, RF21, RF24, RF25.
- **QA10** (qué filas se animan; naranja en 1.º): ver D53, RF19, RF22.
- **QA11** (`fetch` y sin token): ver D54, RF12, RF27, RF32.
- **QA12** (máximo de canales): ver D55, RF12, RF31; código y reintentos en D67 (P10).
- **QA13**: desaparece con QA1 (D44).
- **QA14** (privacidad de los ya inscritos): aceptado tal cual; ver D56 e "Impacto en la memoria".
- **QA15** (criterios D15 a D34): confirmados; ver D57.
- **QA16** (QR de "Líneas futuras"): ver D58 e "Impacto en la memoria".
- **QA17** (tarjeta tras el plazo): ver D59, RF26.
- **QA18** (eliminar en FINALIZADA oculta): ver D60, RF7, casos límite y tests.
- **QA19** (criterios que faltaban): ver D61, RF11, RF18, RF27, RF32 y criterios de aceptación.
- **QA20** (QR con dirección no válida): ver D62, RF16, RF25.
- **QA21** (categoría por defecto en el móvil): ver D63, RF10.
- **QA22** (tocar la pantalla): ver D64, RF18.
- **QA23** (id del equipo): se mantiene a propósito; ver D65, RF3, RF22.
- **QA24** (referencias): ver D66 y "Cambios sobre specs anteriores".

## Preguntas abiertas

Ninguna.

Registro de las preguntas de la v7, respondidas por Jorge (24/11/2026):
- **P12 (pestaña "Público" en BORRADOR):** ni la propuesta ni la alternativa. En BORRADOR no hay "Público" ni interruptor, y la tarjeta del paso 1 desaparece; ver D76, RF35 y "Cambios sobre specs anteriores".
- **P13 (descripciones en FINALIZADA):** propuesta aceptada; ver D77 y RF36.
- **P14 (aviso en "Resultados"):** propuesta aceptada (aviso sin botón con "Ir a «Público»"); ver D78 y RF35.

Registro de las preguntas de la v3, respondidas por Jorge (23/11/2026), con la propuesta aceptada:
- **P10 (canal por encima de 500, QA12):** ver D67, RF12, RF31 y "Códigos de error".
- **P11 (texto con todas las categorías vacías, QA6):** "Aínda non hai ninguén inscrito" en parejas e individual; ver D68, RF17, RF30.

Registro de las preguntas de la v1, respondidas por Jorge (23/11/2026), todas con la propuesta aceptada:
- **P1 (código público: formato y columna):** ver D35 y RF1 (el límite de intentos se quitó después, D44).
- **P2 (validez de la dirección):** ver D36 y RF8; D59 de la 010 no cambia.
- **P3 (QR en la pantalla):** ver D37 y RF25.
- **P4 (sin "Cambiar ligazón"):** ver D38 y RF26.
- **P5 (qué ve el público):** ver D39 y RF3.
- **P6 (texto de privacidad):** ver D40 y RF28.
- **P7 (la hora):** ver D41 y RF15.
- **P8 (desde cuándo se copia la dirección):** ver D42, RF8 y RF26.
- **P9 (animaciones en el móvil):** ver D43, RF10 y RF22.
