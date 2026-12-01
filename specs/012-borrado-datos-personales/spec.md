# 012 - Borrado dos datos persoais dos participantes

Estado: aprobada

## Versiones

- **v1** (24/11/2026): borrador. Parte de la petición de Jorge ("vamos con la 12, el borrado de datos") y de lo que dejaron escrito las specs anteriores: qué se borra y qué se conserva (Fuera de alcance de la 002), la política de 15 días y la eliminación manual (003), el plazo (D34 y D60 de la 010), la dirección pública con el mismo plazo (D36 de la 011) y lo prometido en la memoria (6.7, punto 5, y 6.8) y en el texto de privacidad de la inscripción. Las decisiones no cerradas quedaron como propuestas del planner (P1 a P10) y los criterios del planner D10 a D14, pendientes de Jorge.
- **v2** (24/11/2026): Jorge acepta todas las propuestas de P1 a P10, que pasan a D15 a D25 (P10 en dos: D24 y D25). Cambian los textos del organizador (D19), se añade la nota sobre el histórico con nombres en individual (D17) y el compromiso de las copias de seguridad (D25). Jorge confirma después, el mismo día, los criterios del planner D10 a D14.
- **v3** (24/11/2026): revisión QA de la v2 (QA1 a QA16). Jorge acepta todas las resoluciones, que pasan a D26 a D41 (DN = QA(N−25)). Cambian RF3, RF4, RF5, RF8, RF11 a RF14, RF16 y RF18, y se añaden RF19 (aviso de borrado atrasado) y RF20 (PIN vacío). También cambian los casos límite, los criterios de aceptación, los tests, "Fuera de alcance" e "Impacto en la memoria", y se añade la sección "Revisión QA". Las tres preguntas surgidas al aplicarla (P11 a P13) las responde Jorge el mismo día y pasan a D42 a D44. No quedan preguntas abiertas.
- **Aprobada** (24/11/2026): Jorge aprueba la v3.

## Contexto

Desde la 002, la aplicación promete a cada participante, en el texto de datos de "Unirme ao equipo" y de "Entrar" (catálogo, `gl.ts`):
- parejas: "…trata o teu nome e a túa talla… Eliminaranse 15 días despois de que remate a competición; os resultados do equipo consérvanse sen eles.";
- individual: "…Eliminaranse 15 días despois de que remate a competición; os teus resultados consérvanse sen eles.".

La memoria dice lo mismo: "Ao remate: … eliminación dos datos persoais 15 días despois de finalizar a competición" (6.7, punto 5) y "Conservación limitada: os datos persoais (nomes e tallas) elimínanse 15 días despois de finalizar a competición; a organización pode conservar a clasificación final e os resultados, sen eses datos" (6.8).

Pero **no está implementado**: las specs 002, 003, 010 y 011 lo dejaron para "una spec posterior", y en el servidor no hay ninguna tarea que borre nada (las únicas tareas programadas son los latidos de los canales en directo). Hoy, pasados los 15 días, el participante ya no puede entrar (SESION_FINALIZADA, ENTRADA_CERRADA, D34 de la 010) y la dirección pública caduca (D36 de la 011), pero sus nombres, tallas y resúmenes de sesión y de PIN siguen en la base de datos indefinidamente.

Esta spec hace que la promesa sea cierta: **borra automáticamente los datos personales de los participantes** al terminar el periodo de 15 días y conserva la competición, la clasificación y los resultados.

Ejemplo del San Granito: Bonobo finaliza el San Granito el 12/06/2027 a las 21:00. Hasta el 27/06/2027 a las 23:59:59 (hora de España), Marta y Lucía pueden consultar la clasificación final y sus puntos (010) y la madre de Marta la ve con la dirección pública (011). En el resumen de "Datos básicos" y en la cabecera de "Parellas", el organizador ve "Os datos persoais eliminaranse ao rematar o 27/06/2027." (D31). El 28/06/2027, poco después de las 00:00, el servidor borra los datos personales: en "Parellas", Rocainómanas sigue con su código y su categoría, pero sus integrantes pasan a ser "Integrante 1 · Integrante 2", sin talla; en "Resultados", la clasificación final sigue siendo "1.º Rocainómanas · 61 pts", con los mismos puntos y posiciones, y la ficha muestra los bloques de "Integrante 1" y de "Integrante 2". El texto pasa a "Datos persoais eliminados o 28/06/2027.". En el "Bloque de iniciación" (individual), Antón, Brais y Lucía pasan a ser "Participante 1", "Participante 2" y "Participante 3", por orden de creación de la inscripción (D17, D30).

Los puntos de los ejemplos son ilustrativos: siempre salen de PUNTUACION.

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 011):
- Modelo de datos de 11 tablas, sin tablas nuevas; fechas `fecha_*`. HISTORIAL es de la fase 2 y no existe.
- Los puntos **no se guardan**: se calculan desde PUNTUACION y RESULTADO. Por eso los resultados deben seguir enlazados a algo después del borrado.
- La competición avanza BORRADOR → INSCRIPCION_ABIERTA → EN_CURSO → FINALIZADA sin retroceder (RF19 de la 001). Una competición en EN_CURSO no se puede eliminar (RF2 de la 003).
- Qué se borra y qué se conserva (Fuera de alcance de la 002, memoria 6.8): se borran **solo** los datos personales de los participantes (nombres, tallas y resúmenes de sus sesiones y de sus PIN); se conservan la competición, las categorías, los nombres y códigos de equipo, los resultados y los puntos. La 002 dejó para esta spec decidir si el nombre del equipo puede ser un dato personal (D17, D18).
- Plazo: el mismo que el acceso de lectura de la 010 y la dirección pública de la 011 (D60 de la 010): el acceso vale hasta las 23:59:59 (Europe/Madrid) del día que resulta de sumar 15 días a la fecha local de `fecha_fin`; con `fecha_fin` vacía, como vencido (D57 de la 010).
- Clasificación: reglas de la 009 sin cambios (D7, D21 y D32 de la 009): con puntos iguales mayores que 0, misma posición y "Empate", en orden alfabético dentro del empate; los equipos a 0 tienen posiciones consecutivas por orden alfabético, sin "Empate" (D28).
- El organizador puede eliminar a mano una competición finalizada entera en cualquier momento (RF1 de la 003); la política automática no lo impide.
- En individual no se habla de equipos, parejas ni integrantes (RF9 de la 004); cada inscripción individual es un EQUIPO de una persona cuyo nombre es el de la persona (004).
- Textos en gallego desde el catálogo (RF37 de la 001), con formas neutras.
- Herramientas no usadas: Testcontainers, k6, GitHub Actions.
- La memoria se actualiza al final, no en esta spec.

Tablas afectadas: **ninguna nueva** (siguen siendo 11). PARTICIPANTE: se vacían o sustituyen sus datos personales (RF3); el resumen del PIN (`hash_pin`) pasa a admitir vacío (NULL) con una migración, y tras el borrado queda vacío, sin valor de relleno (D34, RF20). EQUIPO: solo en individual, se sustituye el nombre (D17). COMPETICION: una columna nueva con la fecha del borrado, `fecha_borrado_datos` (D23). RESULTADO, PUNTUACION, PRUEBA, CATEGORIA, USUARIO y ORGANIZACION no cambian.

**Qué ofrece hoy el servidor y el cliente (comprobado en el código):**
- PARTICIPANTE guarda `nombre` (obligatorio, único por equipo sin distinguir mayúsculas), `talla_camiseta`, `hash_token_sesion` (resumen de la sesión), `hash_pin` (BCrypt, obligatorio), `pin_temporal`, `intentos_pin_fallidos`, `bloqueos_pin_seguidos`, `fecha_bloqueo_pin` y `fecha_alta`.
- RESULTADO apunta a PARTICIPANTE (`participante_id`), no a EQUIPO, y guarda el nivel (`puntuacion_id`), el autor (`registrado_por_usuario_id`, vacío = el propio participante) y `fecha_registro`. **Borrar las filas de PARTICIPANTE borraría o dejaría huérfanos los resultados**: por eso el borrado vacía los datos de la fila y la conserva anónima.
- EQUIPO guarda `nombre` (único por competición sin distinguir mayúsculas), `codigo`, `categoria_id`, `pagado` y `fecha_pago`. En individual, `nombre` es el de la persona, también en las inscripciones "Pendente" (sin PARTICIPANTE).
- `PlazoLectura.cierre(fecha_fin)` ya calcula el primer instante en que el acceso no vale (00:00 Europe/Madrid del día 16) y lo usan la sesión del participante, las entradas con código y la dirección pública. Los datos de la competición del organizador ya llevan `ultimoDia` (el día de Madrid anterior al cierre) para la tarjeta de "Público" (D59 de la 011). El reloj es inyectable (`RelojConfig`).
- La sesión del participante se busca por el resumen del token: si el resumen ya no existe, la respuesta es SESION_NO_VALIDA, no SESION_FINALIZADA.
- El cliente del participante **ya borra** la sesión guardada en el móvil al recibir SESION_NO_VALIDA o SESION_FINALIZADA (interceptor del participante); no hace falta un requisito nuevo para eso (D38).
- `@EnableScheduling` ya está activo (`DirectoConfig`), pero no hay ninguna tarea de borrado.

Por eso **el servidor cambia** (tarea programada de borrado, migración de `hash_pin`, registro de la fecha del borrado, fechas e indicadores en los datos de la competición del organizador) y **el cliente cambia** solo en lo que ve el organizador (textos informativos, avisos y nombres anónimos).

**Al desplegar esta spec** (D40): el primer arranque del servidor anonimiza **todas** las competiciones ya vencidas, también las de prueba que haya en la base de datos. Las pruebas a mano se hacen con una competición nueva.

### Decisiones tomadas

Heredadas de specs anteriores, ya cerradas:
- D1 (qué se borra): nombre y talla de cada participante, el resumen de su sesión y el de su PIN (Fuera de alcance de la 002; memoria 6.8). Esta spec añade, por ser datos del PIN, el PIN temporal, los contadores de fallos y bloqueos y la fecha del bloqueo (no son útiles sin PIN; criterio del planner, D10).
- D2 (qué se conserva): la competición, sus categorías, pruebas y puntuación, los equipos con su código y su categoría, los resultados con su nivel, su prueba, su autor y su fecha; por tanto, los puntos y la clasificación (002).
- D3 (plazo): el borrado corresponde al mismo instante en que termina el acceso de lectura de la 010 y la dirección pública de la 011: las 00:00:00 (Europe/Madrid) del día siguiente al día 15 contado desde la fecha local de `fecha_fin` (`PlazoLectura.cierre`, D34 y D60 de la 010, D36 de la 011).
- D4 (eliminación manual): el organizador puede seguir eliminando la competición entera antes o después del borrado automático (RF1 de la 003).
- D5 (sin tabla nueva): siguen siendo 11 tablas.

Criterios del planner, confirmados por Jorge (24/11/2026):
- D10 (datos del PIN): además del resumen del PIN, se vacían el PIN temporal (a falso), los contadores de fallos y bloqueos (a 0) y la fecha del bloqueo. `fecha_alta` se conserva: sin nombre no identifica a nadie y sirve para numerar (D17, D19).
- D11 (todo o nada por competición): el borrado de una competición se hace en una sola transacción; si falla, no cambia nada y se vuelve a intentar en la siguiente ejecución.
- D12 (bloqueo): el borrado toma el mismo bloqueo de la fila de COMPETICION que los cambios de estado, "Publicar clasificación" y la eliminación (RF33 de la 002, RF22 de la 010), para no mezclarse con ellos.
- D13 (sin datos personales en el registro): la línea que el servidor escribe en su registro (log) al borrar lleva solo el id de la competición, el número de participantes e inscripciones tratados y la fecha; nunca nombres ni tallas. (v3: si falla, D26.)
- D14 (sin aviso en directo): el borrado no envía avisos por ningún canal (a esa hora ya no hay canales de participantes ni públicos abiertos: se cierran al terminar el plazo, RF14 y RF30 de la 010, RF6 de la 011). Si el organizador tiene la pantalla abierta, ve los datos anónimos al volver a leer.

Respuestas de Jorge a las preguntas de la v1 (24/11/2026), ya cerradas (DN = respuesta a P(N−14); P10 se divide en D24 y D25):
- D15 (P1, momento): el borrado corresponde al **mismo instante** en que termina el plazo (`PlazoLectura.cierre`, D3): el mismo en que caducan el acceso de lectura (010) y la dirección pública (011). Alternativa descartada: un día de margen (00:00 del día 17).
- D16 (P2, ejecución): **tarea programada del servidor cada hora y al arrancar**, que trata todas las competiciones pendientes (recupera lo que quedó si el servidor estaba apagado), idempotente y todo o nada por competición. Retraso máximo de 1 hora con el servidor en marcha. Alternativa descartada: una vez al día (03:00) y al arrancar.
- D17 (P3, individual): el nombre de cada inscripción individual (también de las "Pendente") se sustituye por "Participante 1", "Participante 2"… ~~por orden de alta~~ (v3: por orden de creación de la inscripción, D30) en la competición, y el participante recibe el mismo nombre. Así se cumple "os teus resultados consérvanse sen eles". Alternativas descartadas: numerar por posición en la clasificación final (depende del desempate) y conservar el nombre (incumple el texto de privacidad). Si Bonobo quisiera conservar el histórico con nombres en individual, sería un cambio posterior con su propio texto legal (ver "Fuera de alcance"); se le preguntará junto con las dudas del reglamento.
- D18 (P4, parejas): el nombre del equipo se **conserva siempre**, aunque contenga nombres ("Marta e Lucía"), como decidió la 002, **sin** ayuda nueva en el alta del equipo. Alternativas descartadas: una ayuda "Non uses nomes…" en el alta y sustituir también los nombres de equipo.
- D19 (P5, qué ve el organizador): los integrantes pasan a "Integrante 1" e "Integrante 2" (v3: orden, D30) y la talla queda vacía. En FINALIZADA, ~~en la pantalla de la competición y en "Parellas"~~ (v3: en el resumen de "Datos básicos" y en la cabecera de "Parellas"/"Participantes", D41), un texto gris: antes del borrado, ~~"Os datos persoais eliminaranse o DD/MM/AAAA."~~ (v3: "Os datos persoais eliminaranse ao rematar o DD/MM/AAAA.", con el último día, D31); después, "Datos persoais eliminados o DD/MM/AAAA.". No hay correos. Alternativas descartadas: sin aviso previo, y "Datos eliminados" en lugar de los nombres numerados.
- D20 (P6, FINALIZADA sin `fecha_fin`): se borra en la siguiente ejecución, coherente con D57 de la 010. Alternativa descartada: no borrarla nunca y avisar. (v3: texto mientras tanto, D35.)
- D21 (P7, competiciones nunca finalizadas): **no** se borran automáticamente (la promesa es "despois de que remate"). Si una competición en INSCRIPCION_ABIERTA o EN_CURSO lleva más de 15 días desde su fecha de evento, el organizador ve un aviso para que la finalice o la elimine (v3: texto por estado, D29; cómo se cuentan los días, D33). Alternativas descartadas: borrar sin cambiar el estado y finalizarlas automáticamente (cambia el ciclo de estados, decisión cerrada).
- D22 (P8, monitores y autor): no se toca USUARIO ni el autor de cada resultado (`registrado_por_usuario_id`): son personal del rocódromo, no participantes, y el autor servirá al HISTORIAL de la fase 2. Alternativa descartada: vaciar el autor de los resultados.
- D23 (P9, registro): columna nueva `fecha_borrado_datos` en COMPETICION (sin tabla nueva), para la idempotencia, para el texto del organizador y como prueba de que se cumplió, más una línea en el registro del servidor sin nombres (D13). Alternativa descartada: solo la línea de registro.
- D24 (P10a, sesión tras el borrado): un móvil con la sesión guardada de una competición ya borrada recibe SESION_NO_VALIDA y ve la pantalla de sesión no válida ("A sesión xa non é válida neste dispositivo."), no la de competición rematada, porque el resumen de la sesión desaparece. Alternativa descartada: que el cliente recuerde la competición para mostrar la de rematada.
- D25 (P10b, copias de seguridad): quedan **fuera de la aplicación**. En la memoria (6.8) se anota que las copias se conservan **como mucho 30 días** y después se eliminan, para que los datos borrados desaparezcan también de ellas. Es un **compromiso para el despliegue**: todavía no existe el sistema de copias. Alternativa descartada: no mencionarlo.

Decisiones de Jorge tras la revisión QA de la v2 (24/11/2026), ya cerradas (DN = respuesta a QA(N−25)):
- D26 (QA1, fallos y orden): si el borrado de una competición falla, la línea del registro lleva **solo** el id de la competición y el tipo de error (por ejemplo, el SQLState o la clase de la excepción), **nunca** el mensaje de la base de datos ni la excepción completa (podrían contener nombres). Las operaciones se ordenan para no violar las restricciones: primero se ponen los nombres neutros y después se vacía el resto.
- D27 (QA2, borrado atrasado): si ha pasado más de 1 hora desde el cierre sin que la competición tenga el borrado registrado, el organizador ve «A eliminación dos datos persoais está atrasada.» (RF19). Cada fallo de la tarea se registra como error en el registro del servidor, con lo de D26.
- D28 (QA3, orden en individual): se acepta que, en individual, el borrado cambie el **orden entre los participantes con 0 puntos**, porque van por orden alfabético (D21 de la 009) y con los nombres neutros el orden es el del texto ("Participante 10" va antes que "Participante 2"). Las posiciones y los puntos de los que tienen puntos no cambian. La regla de la 009 no se toca. (Empates con puntos: D42.)
- D29 (QA4, texto del aviso por estado): el aviso de RF13 empieza igual en los dos estados y termina según lo que el organizador puede hacer:
  - EN_CURSO (no se puede eliminar, RF2 de la 003): «Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.»;
  - INSCRIPCION_ABIERTA: «Esta competición non está finalizada: os datos persoais non se eliminarán ata que a comeces e a finalices, ou a elimines.».
- D30 (QA5, orden de numeración): en individual, "Participante N" sigue el **id del equipo** (orden de creación de la inscripción); en parejas, "Integrante N" sigue la `fecha_alta` del participante y, si coincide, su id.
- D31 (QA6, texto previo con el último día): antes del borrado, «Os datos persoais eliminaranse ao rematar o DD/MM/AAAA.», con el **último día** del plazo: el mismo `ultimoDia` que la tarjeta de "Público" de la 011 (para el San Granito, 27/06/2027). Después, «Datos persoais eliminados o DD/MM/AAAA.» con la fecha real del borrado (RF8), en hora de España.
- D32 (QA7, tests que faltaban): se añaden tests de concurrencia con eliminar y con "Publicar clasificación" bajo el bloqueo, dos ejecuciones a la vez, la línea de registro sin nombres, la competición sin equipos marcada como borrada, CLASIFICACION_PUBLICA_CADUCADA tras el borrado, "Publicar clasificación" tras el borrado y, en el cliente, la pantalla de sesión no válida.
- D33 (QA8, "más de 15 días" del aviso): se cuentan como en `PlazoLectura`, en días del calendario de Madrid y con el reloj del servidor: el aviso aparece desde las 00:00 (Europe/Madrid) del día 16 tras la fecha del evento. Lo calcula el servidor y envía al cliente un **indicador**; el cliente no cuenta días.
- D34 (QA9, PIN vacío): una migración hace que `hash_pin` admita vacío (NULL); tras el borrado, el resumen del PIN queda vacío, sin ningún valor de relleno.
- D35 (QA10, FINALIZADA sin `fecha_fin`): mientras no se haya ejecutado el borrado, el organizador ve «Os datos persoais eliminaranse en breve.» (no hay día que mostrar).
- D36 (QA11, nombres neutros en la base de datos): "Integrante N" y "Participante N" los genera el servidor y se guardan como texto en la base de datos; **no** van al catálogo del cliente.
- D37 (QA12, nombres cruzados): el borrado debe funcionar también cuando los nombres reales coinciden con los neutros en orden cruzado (por ejemplo, una persona real llamada "Participante 2" dada de alta antes que otra llamada "Participante 1"), con su test. El cómo lo decide el plan.
- D38 (QA13, otros restos de datos): se anotan en la memoria (6.8) y en "Fuera de alcance": el móvil borra la sesión guardada del participante al recibir sesión no válida (ya lo hace el cliente, comprobado; sin requisito nuevo); PostgreSQL limpia por sí solo las versiones antiguas de las filas (autovacuum); en el despliegue, los registros de Nginx rotarán cada 14 días (**compromiso para el despliegue**); los mensajes de WhatsApp u otros que use el organizador quedan fuera de la aplicación.
- D39 (QA14, supresión en los 15 días): sin función nueva. Durante los 15 días en FINALIZADA, la vía de supresión es esperar el borrado automático o eliminar la competición entera; se anota en la spec ("Fuera de alcance") y en la memoria.
- D40 (QA15, primer despliegue): el primer arranque tras desplegar anonimiza todas las competiciones ya vencidas, incluidas las de prueba; las pruebas a mano usan una competición nueva.
- D41 (QA16, dónde va el texto): el texto informativo de RF12 (y el de RF19) va en la **cabecera de "Parellas"/"Participantes"** y en el **resumen de "Datos básicos"**.

Respuestas de Jorge a las preguntas de la v3 (24/11/2026), ya cerradas (propuestas del planner aceptadas):
- D42 (P11, empates con puntos en individual): se acepta también que, dentro de un **empate con puntos**, cambie el orden de las filas (alfabético, D7 de la 009) con los nombres neutros; la posición, la etiqueta "Empate" y los puntos se mantienen. Ejemplo: Brais y Lucía a 10 pts, los dos "2.º · Empate", pueden cambiar de orden entre ellos. Alternativa descartada: mantener el orden de antes del borrado dentro de los empates (tocaría la regla de la 009).
- D43 (P12, atrasado sin `fecha_fin`): con `fecha_fin` vacía **nunca** se muestra "atrasada"; queda «Os datos persoais eliminaranse en breve.» hasta el borrado (los fallos sí quedan en el registro, D27). Alternativa descartada: contar la hora desde la primera ejecución que la ve.
- D44 (P13, lugar del aviso de RF13): el aviso de competición sin finalizar va en la **lista de competiciones** y en el **resumen de "Datos básicos"** (no en "Parellas"/"Participantes"). Alternativa descartada: también en "Parellas"/"Participantes".

## Requisitos funcionales (EARS)

### Cuándo se borra

- RF1: Cuando una competición en FINALIZADA con `fecha_fin` llegue al cierre de su periodo de solo lectura (D3, D15), el sistema deberá borrar los datos personales de sus participantes (RF3) en la siguiente ejecución de la tarea de RF6, como mucho **1 hora** después del cierre si el servidor está en marcha (D16). Antes del cierre no deberá borrar nada.
- RF2: Si una competición está en FINALIZADA con `fecha_fin` vacía (dato anómalo, tratada como plazo vencido por D57 de la 010), entonces el sistema deberá borrar sus datos personales en la siguiente ejecución de la tarea (D20).
- RF3: Cuando el sistema borre los datos personales de una competición, deberá, en una sola operación (D11) y en un orden que no viole las restricciones (primero los nombres neutros, después vaciar el resto, D26):
  - por cada participante: sustituir el nombre por un nombre neutro (RF4), vaciar la talla, vaciar el resumen de la sesión, vaciar el resumen del PIN (RF20) y los datos del PIN de D10;
  - en individual, sustituir el nombre de **cada inscripción** (EQUIPO), también de las "Pendente", por un nombre neutro (RF4, D17);
  - en parejas, **conservar** el nombre del equipo (D18);
  - guardar la fecha y hora del borrado en la competición (D23).
  Las filas de PARTICIPANTE y EQUIPO **no** se eliminan, para que los resultados sigan enlazados.
- RF4: Los nombres neutros deberán generarse en el servidor y guardarse como texto en la base de datos (D36):
  - parejas: "Integrante 1" e "Integrante 2" dentro de cada equipo, por `fecha_alta` del participante y, si coincide, por su id (D30);
  - individual: "Participante 1", "Participante 2"… dentro de la competición, por id del equipo (orden de creación de la inscripción, D30); el participante de cada inscripción recibe el mismo nombre que su inscripción.
  Deberán cumplir las reglas de unicidad existentes (nombre de equipo único en la competición, de participante único en el equipo) aunque algún nombre real coincidiera ya con uno neutro, **también en orden cruzado** (D37).
- RF5: El sistema deberá conservar sin cambios todo lo de D2: después del borrado, los puntos de cada equipo y de cada integrante en cada prueba, el número de equipos y de participantes y los códigos de equipo serán los mismos que antes. En parejas, la clasificación (posiciones, empates, nombres de equipo y orden) es idéntica. En individual solo cambian los nombres (RF4) y, por el orden alfabético de la 009, el **orden y las posiciones entre los participantes con 0 puntos** (D28); las posiciones, los empates y los puntos de los que tienen puntos no cambian, y solo puede cambiar el orden de las filas dentro de un empate con puntos (D42).
- RF20: Tras el borrado, el resumen del PIN de cada participante deberá quedar **vacío** (sin valor de relleno), para lo que el esquema deberá admitirlo (D34). Ninguna operación de entrada lo usa: en ese momento la competición ya da ENTRADA_CERRADA (RF17).

### Cómo se ejecuta

- RF6: El sistema deberá ejecutar el borrado como una **tarea programada del servidor** (D16):
  - cada hora y, además, al arrancar el servidor;
  - en cada ejecución, trata **todas** las competiciones pendientes: en FINALIZADA, con el cierre ya pasado (o con `fecha_fin` vacía, RF2) y sin borrado registrado. Así, si el servidor estaba apagado en el momento del cierre, el borrado se hace al arrancar (también en el primer arranque tras desplegar, D40);
  - cada competición en su propia transacción (D11), con el bloqueo de D12: si una falla, las demás siguen y la fallida se reintenta en la siguiente ejecución.
- RF7: El borrado deberá ser **idempotente**: una competición con el borrado ya registrado no se vuelve a tratar, y ejecutar la tarea dos veces seguidas (o dos ejecuciones a la vez) deja exactamente el mismo resultado que una.
- RF8: Cuando el sistema termine el borrado de una competición, deberá registrar la fecha y hora en la propia competición (columna nueva `fecha_borrado_datos`, sin tabla nueva, D23) y escribir una línea en el registro del servidor sin datos personales (D13). Una competición sin participantes también se marca como borrada. Si el borrado de una competición falla, el sistema deberá escribir una línea de **error** con solo el id de la competición y el tipo de error, sin el mensaje de la base de datos ni la excepción completa (D26, D27).
- RF9: Mientras una competición no esté en FINALIZADA (BORRADOR, INSCRIPCION_ABIERTA o EN_CURSO), el sistema **no** deberá borrar sus datos personales, aunque su fecha de evento haya pasado (D21). Ver RF13.
- RF10: El sistema **no** deberá cambiar ni borrar nada de USUARIO (organizadores y monitores) ni el autor de los resultados (`registrado_por_usuario_id`) (D22).

### Qué ve el organizador

- RF11: El sistema deberá devolver al organizador, en los datos de la competición, calculado por el servidor con su reloj (ningún otro rol lo recibe):
  - en FINALIZADA: el **último día** del plazo (`ultimoDia`, el de la 011; vacío si `fecha_fin` está vacía), la **fecha en que se hizo** el borrado si ya se hizo (RF8) y si el borrado está **atrasado** (RF19);
  - en INSCRIPCION_ABIERTA y EN_CURSO: el **indicador** de que han pasado más de 15 días desde la fecha del evento (RF13, D33), también en la lista de competiciones.
- RF12: Mientras la competición esté en FINALIZADA, el cliente deberá mostrar al organizador en el **resumen de "Datos básicos"** y en la **cabecera de "Parellas"** ("Participantes" en individual) un texto informativo gris (D19, D31, D35, D41):
  - antes del borrado, con `fecha_fin`: «Os datos persoais eliminaranse ao rematar o DD/MM/AAAA.», con el último día del plazo (para el San Granito, 27/06/2027);
  - antes del borrado, con `fecha_fin` vacía: «Os datos persoais eliminaranse en breve.»;
  - si el cierre ya pasó pero la tarea aún no se ha ejecutado (y no está atrasada): el mismo texto previo (sin decir que ya se hizo);
  - después: «Datos persoais eliminados o DD/MM/AAAA.» (fecha de RF8, en hora de España).
  Los mismos textos en parejas e individual (no mencionan equipos).
- RF19: Si ha pasado más de 1 hora desde el cierre y la competición no tiene el borrado registrado, entonces el cliente deberá mostrar al organizador, en los mismos lugares que RF12 y en lugar del texto previo, el aviso «A eliminación dos datos persoais está atrasada.» (D27), según el indicador del servidor (RF11). Con `fecha_fin` vacía, nunca se muestra: queda «Os datos persoais eliminaranse en breve.» hasta el borrado (D43).
- RF13: Si una competición sigue en INSCRIPCION_ABIERTA o EN_CURSO y el servidor indica que han pasado más de 15 días desde su fecha de evento (desde las 00:00 Europe/Madrid del día 16 tras la fecha del evento, D33), entonces el cliente deberá mostrar al organizador, en la lista de competiciones y en el resumen de "Datos básicos" (D44), el aviso de D29:
  - EN_CURSO: «Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.»;
  - INSCRIPCION_ABIERTA: «Esta competición non está finalizada: os datos persoais non se eliminarán ata que a comeces e a finalices, ou a elimines.».
  El cliente no cuenta días: usa el indicador.
- RF14: Después del borrado, el cliente deberá mostrar al organizador los nombres neutros de RF4 tal como llegan del servidor en todas partes donde hoy aparecen los nombres (lista de "Parellas" o "Participantes", ficha del equipo y clasificación de "Resultados", diálogos), y la talla vacía como hoy se muestra un participante sin talla (D19). Las cifras de la lista y del diálogo de eliminar no cambian. El cliente **no** calcula ni traduce los nombres neutros (D36).
- RF15: Después del borrado, el organizador deberá poder seguir usando todo lo que hoy permite FINALIZADA: consultar la clasificación final y la ficha, "Publicar clasificación" (D59 de la 010) y eliminar la competición (RF1 de la 003).

### Qué ve el participante y el público

- RF16: Si un dispositivo con una sesión guardada de una competición ya borrada abre la aplicación, entonces el sistema responderá SESION_NO_VALIDA (el resumen de la sesión ya no existe) y el cliente borrará la sesión guardada (como ya hace, D38) y mostrará la pantalla de sesión no válida, como con cualquier sesión que ya no vale (RF29 de la 002), en lugar de la pantalla de competición rematada (D24). Entre el cierre y el borrado, sigue siendo SESION_FINALIZADA (010).
- RF17: Después del borrado, un código de equipo de esa competición deberá seguir respondiendo ENTRADA_CERRADA, sin mostrar datos, como pasado el plazo (RF18 de la 010); la dirección pública, CLASIFICACION_PUBLICA_CADUCADA (RF8 de la 011). No cambia nada respecto a hoy.

### Textos

- RF18: Los textos nuevos del cliente (los de RF12, RF13 y RF19) deberán estar en gallego en el catálogo (RF37 de la 001), con formas neutras y, en individual, sin "equipo", "parella" ni "integrantes" (RF9 de la 004). Los nombres neutros "Integrante N" y "Participante N" están en gallego pero **no** van al catálogo: los guarda el servidor (D36). Los textos de privacidad de la inscripción **no cambian**: esta spec hace que sean ciertos.

## Casos límite

Plazo (San Granito, finalizado el 12/06/2027 a las 21:00):
- El 27/06/2027 a las 23:59, Marta todavía ve la clasificación y sus puntos: nada borrado (RF1).
- El 28/06/2027 a las 00:00 empieza el cierre; la tarea de las 00:xx borra los datos como mucho a la 01:00 (RF1, RF6). Entre las 00:00 y el borrado, Marta recibe SESION_FINALIZADA (pantalla de competición rematada); después, SESION_NO_VALIDA: el móvil borra la sesión guardada y muestra la pantalla de sesión no válida (RF16, D24, D38).
- Finalizado el 13/06/2027 a las 00:30 hora de España (12/06 a las 22:30 UTC): último día 28/06/2027, cierre el 29/06/2027 a las 00:00; el día se cuenta en hora de España (RF1, D3).
- Finalizado el 20/10/2027: cierre el 05/11/2027 a las 00:00 hora de España (UTC+1 tras el cambio de hora del 31/10) (RF1, D3).
- El servidor estuvo apagado del 27/06 al 30/06: al arrancar el 30/06, la tarea borra el San Granito sin esperar a la siguiente hora (RF6, D16).
- La tarea se ejecuta dos veces seguidas, o al arrancar coincide con la ejecución de la hora: el resultado es el mismo; la fecha registrada es la de la primera (RF7).
- La base de datos falla a mitad del borrado del San Granito: no queda ningún participante a medias; el registro tiene una línea de error con el id de la competición y el tipo de error, sin el mensaje de la base de datos (que podría incluir "Lucía"); en la siguiente ejecución se borra entero. Otra competición tratada en la misma ejecución no se ve afectada (RF6, RF8, D11, D26).
- "Proba Bonobo" en FINALIZADA con `fecha_fin` vacía: el organizador ve «Os datos persoais eliminaranse en breve.» y se borra en la siguiente ejecución (RF2, RF12, D20, D35).
- Primer despliegue de la 012 con competiciones de prueba finalizadas hace meses: el primer arranque las anonimiza todas; para probar a mano se crea una competición nueva (RF6, D40).

Qué se borra y qué queda:
- Rocainómanas (Marta entró primero, luego Lucía): "Integrante 1" (antes Marta) e "Integrante 2" (antes Lucía), sin talla, sin sesión ni PIN (resumen del PIN vacío); código `K7M4XQ`, categoría Mixta y "Rocainómanas" se conservan; "1.º Rocainómanas · 61 pts" sigue igual y la ficha muestra los bloques de cada integrante con sus mismos niveles y puntos (RF3 a RF5, RF20).
- Marta y Lucía entraron en el mismo instante (misma `fecha_alta`): "Integrante 1" es la de menor id (RF4, D30).
- "Marta e Lucía" como nombre de equipo en parejas: se conserva tal cual (D18).
- "Os do Morrazo", sin nadie dentro: el equipo se conserva sin cambios; no hay participantes que borrar (RF3).
- Un equipo con un integrante que se llamaba "Integrante 2" y entró primero: queda "Integrante 1" e "Integrante 2" sin error de unicidad (RF4).
- "Bloque de iniciación" (individual), inscripciones creadas en este orden: Antón ("Pendente"), Brais, Lucía → "Participante 1" (sin participante, solo la inscripción), "Participante 2", "Participante 3" (RF4, D17, D30).
- "Bloque de iniciación" con Lucía a 20 pts y Antón, Brais y Carla a 0: antes, "1.º Lucía · 2.º Antón · 3.º Brais · 4.º Carla" (los de 0, por orden alfabético, sin "Empate"); después, Lucía sigue "1.º" con 20 pts y los de 0 se ordenan por su nombre neutro. Con 12 inscripciones, "Participante 10" va antes que "Participante 2" (orden del texto). Se acepta (RF5, D28).
- Brais y Lucía a 10 pts, "2.º · Empate" los dos: tras el borrado siguen "2.º · Empate" con 10 pts, pero el orden de sus dos filas puede cambiar con los nombres neutros (RF5, D42).
- "Proba Bonobo" con `fecha_fin` vacía y la tarea fallando varias horas: nunca «…atrasada.»; sigue «Os datos persoais eliminaranse en breve.» y cada fallo queda en el registro (RF19, D43).
- Inscripciones con nombres reales en orden cruzado: "Participante 2" (creada antes) y "Participante 1" (creada después) pasan a "Participante 1" y "Participante 2" respectivamente, sin error de unicidad (RF4, D37).
- El monitor Uxía registró el B5 de Lucía: el resultado conserva que lo registró Uxía; la cuenta de Uxía no cambia (RF10, D22).
- Una competición FINALIZADA sin equipos: se marca como borrada sin hacer nada más (RF8).

Organizador:
- El 20/06/2027, en el resumen de "Datos básicos" y en la cabecera de "Parellas" del San Granito: «Os datos persoais eliminaranse ao rematar o 27/06/2027.» El 29/06: «Datos persoais eliminados o 28/06/2027.» (RF12, D31, D41).
- El 28/06 a las 00:20, con la tarea aún sin terminar: sigue el texto previo (RF12).
- El 28/06 a las 01:30, si la tarea ha fallado en cada ejecución (o el servidor no ha podido ejecutarla): «A eliminación dos datos persoais está atrasada.» y una línea de error en el registro por cada fallo (RF8, RF19, D27).
- El organizador tiene "Parellas" abierta a las 00:30 del 28/06 mientras se ejecuta el borrado: sigue viendo los nombres hasta que vuelve a leer; entonces ve "Integrante 1 · Integrante 2" (RF14, D14).
- El organizador elimina el San Granito a la vez que se ejecuta el borrado: o el borrado va primero y la eliminación después, o la eliminación va primero y el borrado ya no encuentra la competición; nunca un error a medias (RF6, D12).
- El organizador pulsa "Publicar clasificación" a la vez que se ejecuta el borrado: las dos operaciones se aplican una tras otra bajo el bloqueo; la clasificación queda publicada y los datos borrados (RF6, D12).
- El 01/07/2027, con la clasificación aún oculta, el organizador pulsa "Publicar clasificación": se publica; solo la ve él (RF15; D59 de la 010).
- "Liga de inverno" (fecha de evento 12/06/2027) sigue en EN_CURSO: el 27/06 a las 23:59 no hay aviso; desde el 28/06 a las 00:00 (hora de España), en la lista y en el resumen de "Datos básicos", «…non se eliminarán ata que a finalices.»; no se borra nada (RF9, RF13, D29, D33).
- "Proba de primavera" sigue en INSCRIPCION_ABIERTA pasados esos días: «…ata que a comeces e a finalices, ou a elimines.» (RF13, D29).
- Bonobo eliminó el San Granito el 20/06: no hay nada que borrar el 28/06 (D4).
- Lucía pide a Bonobo, el 15/06, que borre sus datos: no hay función nueva; Bonobo espera al borrado automático del 28/06 o elimina la competición entera (D39).

Participante y público:
- Lucía escribe el código de Rocainómanas el 30/06: ENTRADA_CERRADA, sin nombres (RF17).
- La madre de Marta abre la dirección pública el 30/06: "Esta clasificación xa non está dispoñible." (CLASIFICACION_PUBLICA_CADUCADA) (RF17).

## Fuera de alcance

- Botón para exportar los datos de la competición antes del borrado (Fuera de alcance de la 002).
- Conservar el histórico con nombres en individual: si Bonobo lo quisiera, sería un cambio posterior con su propio texto legal; se le preguntará junto con las dudas del reglamento (D17).
- Ayuda en el alta del equipo para no usar nombres de personas (D18).
- Supresión de los datos de una persona concreta a petición suya: sin función nueva. Antes de FINALIZADA, el rocódromo puede eliminar al participante; durante los 15 días en FINALIZADA, la vía es esperar el borrado automático o eliminar la competición entera (D39).
- Copias de seguridad de la base de datos y su borrado a los 30 días: no las gestiona la aplicación; es un compromiso para el despliegue (D25).
- Otros restos fuera de la aplicación (D38): los registros de Nginx, que rotarán cada 14 días (compromiso para el despliegue); las versiones antiguas de las filas en PostgreSQL, que limpia el propio PostgreSQL (autovacuum); los mensajes de WhatsApp u otros que use el organizador. La sesión guardada en el móvil la borra ya el cliente al recibir sesión no válida.
- Borrado o anonimización de cuentas de monitores u organizadores (D22).
- Finalizar automáticamente competiciones abandonadas (D21).
- Cambiar los textos de privacidad de la inscripción y la regla de orden alfabético de la 009 (D28).
- HISTORIAL y registro de cambios (fase 2).

## Criterios de aceptación

- Pasado el cierre de una competición FINALIZADA (00:00 Europe/Madrid del día 16 tras la fecha local de `fecha_fin`), como mucho una hora después con el servidor en marcha (o al arrancar), sus participantes quedan con nombre neutro (guardado en la base de datos), sin talla, sin resumen de sesión, con el resumen del PIN vacío (NULL) y con los datos de PIN a cero; en individual también las inscripciones con nombre neutro; antes del cierre, nada cambia (RF1 a RF4, RF6, RF20).
- Numeración: en individual por id del equipo y en parejas por `fecha_alta` y después id, sin errores de unicidad aunque haya nombres reales iguales a los neutros, también en orden cruzado (RF4).
- Los puntos de cada equipo y de cada integrante, los códigos y las cifras son los mismos antes y después; en parejas, la clasificación es idéntica; en individual, solo cambian los nombres, el orden y las posiciones entre los participantes con 0 puntos y el orden de las filas dentro de un empate con puntos (RF5).
- Con `fecha_fin` vacía se borra en la siguiente ejecución; en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO nunca se borra (RF2, RF9).
- La tarea es idempotente, cada competición es todo o nada, una competición que falla no impide las demás; la fecha del borrado queda en la competición, con una línea de registro sin nombres, y cada fallo deja una línea de error con solo el id y el tipo de error (RF6 a RF8).
- USUARIO y el autor de los resultados no cambian (RF10).
- El organizador ve, en el resumen de "Datos básicos" y en la cabecera de "Parellas"/"Participantes", «Os datos persoais eliminaranse ao rematar o DD/MM/AAAA.» (último día), «…en breve.» sin `fecha_fin`, «A eliminación dos datos persoais está atrasada.» pasada 1 hora del cierre sin borrado (nunca sin `fecha_fin`), y «Datos persoais eliminados o DD/MM/AAAA.»; ve los nombres neutros, y puede consultar, publicar y eliminar después (RF11, RF12, RF14, RF15, RF19).
- Las competiciones en INSCRIPCION_ABIERTA o EN_CURSO desde las 00:00 del día 16 tras la fecha del evento muestran, en la lista y en el resumen de "Datos básicos", el aviso con el texto de su estado, según el indicador del servidor (RF13).
- Una sesión de una competición borrada da SESION_NO_VALIDA y el móvil muestra la pantalla de sesión no válida y olvida la sesión; el código, ENTRADA_CERRADA; la dirección pública, CLASIFICACION_PUBLICA_CADUCADA (RF16, RF17).
- Textos nuevos en gallego en el catálogo, sin palabras de equipo en individual; los nombres neutros no están en el catálogo (RF18).
- Comprobado a mano en una **competición nueva** de prueba (con el reloj del servidor o la `fecha_fin` ajustados): antes y después del borrado en "Datos básicos", "Parellas", la ficha y la clasificación (D40).
- Los tests automáticos del servidor (JUnit, con el reloj fijado) cubren al menos:
  - selección de competiciones: cierre no alcanzado, 23:59:59 y 00:00:00 del límite, cambio de hora, finalización entre las 00:00 y las 02:00 locales, `fecha_fin` vacía, BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO no tratadas, ya borradas no tratadas;
  - campos vaciados y conservados en PARTICIPANTE (resumen del PIN a NULL), EQUIPO y RESULTADO; migración de `hash_pin`;
  - nombres neutros por id del equipo (individual) y por `fecha_alta` e id (parejas), sin choques de unicidad con nombres reales iguales a los neutros, también en orden cruzado; individual con inscripciones "Pendente";
  - clasificación idéntica antes y después en parejas; en individual, mismos puntos y posiciones de los que puntúan;
  - idempotencia (dos ejecuciones seguidas y **dos a la vez**); todo o nada con un fallo simulado; una competición fallida no bloquea las demás; recuperación al arrancar;
  - **concurrencia** con la eliminación de la competición y con "Publicar clasificación" bajo el bloqueo;
  - fecha registrada; competición sin equipos marcada como borrada;
  - la línea de registro del borrado **sin nombres** y la de error con solo el id y el tipo de error, sin el mensaje de la base de datos;
  - USUARIO y autor intactos;
  - tras el borrado: sesión con SESION_NO_VALIDA, código con ENTRADA_CERRADA, dirección pública con CLASIFICACION_PUBLICA_CADUCADA, "Publicar clasificación" funciona y la competición se puede eliminar;
  - datos de la competición del organizador: último día, fecha del borrado, indicador de atrasado (justo antes y después de 1 hora tras el cierre) e indicador de "más de 15 días" (23:59:59 del día 15 y 00:00 del día 16 tras la fecha del evento), solo para el organizador.
- Los tests automáticos del cliente cubren al menos: textos de RF12 (previo con el último día, "en breve", posterior) y de RF19 en el resumen de "Datos básicos" y en la cabecera de "Parellas"/"Participantes" (parejas e individual); aviso de RF13 con el texto de EN_CURSO y de INSCRIPCION_ABIERTA en la lista y en el resumen de "Datos básicos" (no en "Parellas"), según el indicador; sin `fecha_fin`, «…en breve.» y nunca «…atrasada.»; "Parellas"/"Participantes" y la ficha con los nombres neutros tal como llegan y sin talla; **pantalla de sesión no válida** y sesión borrada del móvil al recibir SESION_NO_VALIDA.

### Cambios sobre specs anteriores

Las specs anteriores no se editan; esta spec deja anotado qué sustituye:

**Spec 002**
- **Fuera de alcance** ("Borrado de datos personales (spec posterior)"): se implementa aquí; la duda sobre el nombre del equipo se resuelve con D17 (individual) y D18 (parejas).
- **RF29** (SESION_FINALIZADA lleva a la pantalla de competición rematada): tras el borrado, la sesión da SESION_NO_VALIDA y lleva a la pantalla de sesión no válida (RF16, D24).
- Esquema: el resumen del PIN pasa a admitir vacío (RF20, D34); mientras la competición no está borrada, sigue siendo obligatorio en la práctica (toda alta y todo restablecimiento lo rellenan).

**Spec 003**
- **Fuera de alcance** (borrado automático a los 15 días) y punto 28 del contexto: se implementa aquí; la eliminación manual (RF1) no cambia.

**Spec 004**
- En individual, tras el borrado, el nombre de la inscripción deja de ser el de la persona (RF3, RF4, D17).

**Spec 009**
- Ficha del equipo y clasificación de "Resultados": tras el borrado, con los nombres neutros (RF14). La regla de orden alfabético (D21, D32 de la 009) no cambia; en individual, su efecto sobre los participantes a 0 se acepta (D28).

**Spec 010**
- **D7c, D60 y Fuera de alcance**: el borrado se implementa con el mismo plazo (D3, D15).
- **RF20** (pantalla de competición rematada pasado el plazo): solo hasta el borrado; después, sesión no válida (RF16, D24).

**Spec 011**
- El `ultimoDia` de la tarjeta de "Público" (D59 de la 011) se reutiliza para el texto previo del borrado (D31); la dirección pública ya caduca en el mismo instante.

**No cambian:** el cálculo de la clasificación, los estados, el periodo de solo lectura, la dirección pública, los textos de privacidad, USUARIO, los códigos de error existentes (no hay códigos nuevos).

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que revisar (`memoria2.md`):
- **6.7, punto 5** ("eliminación dos datos persoais 15 días despois"): precisar que é automática (tarefa do servidor cada hora e ao arrancar), ás 00:00 (hora de España) do día seguinte ao 15.º, o mesmo instante en que caducan o acceso dos participantes e a ligazón pública; que o primeiro arranque tras despregala anonimiza as competicións xa vencidas (D40); e os compromisos de despregamento: copias de seguridade como máximo 30 días (D25) e rexistros de Nginx rotados cada 14 días (D38), aínda sen sistema de copias.
- **6.8, "Conservación limitada"**: precisar que se eliminan nomes, tallas e os resumos das sesións e dos PIN; que os participantes quedan como "Integrante 1/2" (en individual, "Participante N", tamén o nome da inscrición) e que se conservan os nomes de equipo, os resultados e a clasificación; que o organizador ve o último día, a data do borrado e un aviso se se atrasa; que as competicións sen finalizar non se borran e o organizador recibe un aviso. Engadir:
  - as copias de seguridade consérvanse como máximo 30 días (D25);
  - o móbil esquece a sesión do participante ao recibir sesión non válida; PostgreSQL limpa as versións antigas das filas (autovacuum); os rexistros de Nginx rotan cada 14 días; as mensaxes do organizador (WhatsApp…) quedan fóra da aplicación (D38);
  - o rexistro do servidor non garda nomes, tampouco nos erros (D13, D26);
  - conservar o histórico con nomes en individual requiriría outro texto legal de Bonobo (D17).
- **6.8, "Dereitos"**: durante os 15 días en finalizada, a supresión faise esperando o borrado automático ou eliminando a competición (D39).
- **6.6, casos de proba**: valorar "Borrado aos 15 días" (clasificación idéntica en parellas, datos baleiros, idempotencia).
- **Modelo de datos** (`modelo/er_final.dot`, anexo): nova columna `fecha_borrado_datos` en COMPETICION (D23) e `hash_pin` opcional en PARTICIPANTE (D34).

### Códigos de error

Ningún código nuevo. Se usan los existentes: SESION_NO_VALIDA (sesión de una competición ya borrada, RF16), ENTRADA_CERRADA (código tras el borrado, RF17), CLASIFICACION_PUBLICA_CADUCADA (dirección pública, RF17).

## Revisión QA

Revisión QA de la v2 (reviewer, 24/11/2026); todas las resoluciones aceptadas por Jorge (24/11/2026):
- **QA1** (datos personales en los errores; orden de las operaciones): D26; RF3, RF8.
- **QA2** (borrado que no llega): D27; RF8, RF11, RF19.
- **QA3** (orden en individual): D28; RF5, casos límite.
- **QA4** (texto del aviso por estado): D29; RF13.
- **QA5** (criterio de numeración): D30; RF4.
- **QA6** (fecha del texto previo): D31; RF11, RF12.
- **QA7** (tests que faltaban): D32; criterios de aceptación.
- **QA8** (cómo se cuentan los 15 días del aviso): D33; RF11, RF13.
- **QA9** (PIN de relleno): D34; RF20, tablas afectadas.
- **QA10** (texto sin `fecha_fin`): D35; RF12.
- **QA11** (dónde viven los nombres neutros): D36; RF4, RF14, RF18.
- **QA12** (nombres en orden cruzado): D37; RF4, tests.
- **QA13** (otros restos de datos): D38; RF16, "Fuera de alcance", "Impacto en la memoria".
- **QA14** (supresión en los 15 días): D39; "Fuera de alcance", "Impacto en la memoria".
- **QA15** (primer despliegue): D40; Contexto, RF6, criterios de aceptación.
- **QA16** (dónde va el texto): D41; RF12, RF19.

## Preguntas abiertas

Ninguna.

Registro de las preguntas de la v3, respondidas por Jorge (24/11/2026), todas con la propuesta del planner aceptada:
- **P11 (empates con puntos en individual):** ver D42 y RF5.
- **P12 (atrasado sin `fecha_fin`):** ver D43 y RF19.
- **P13 (lugar del aviso de RF13):** ver D44 y RF13.

Registro de las preguntas de la v1, respondidas por Jorge (24/11/2026), todas con la propuesta del planner aceptada:
- **P1 (momento del borrado):** ver D15.
- **P2 (ejecución):** ver D16.
- **P3 (individual):** ver D17 (con la nota sobre el histórico con nombres).
- **P4 (parejas):** ver D18 (sin ayuda en el alta).
- **P5 (qué ve el organizador):** ver D19 (textos cortos de Jorge).
- **P6 (FINALIZADA sin `fecha_fin`):** ver D20.
- **P7 (competiciones nunca finalizadas):** ver D21.
- **P8 (monitores y autor):** ver D22.
- **P9 (registro):** ver D23.
- **P10 (sesión y copias de seguridad):** ver D24 y D25.

Los criterios del planner D10 a D14 están confirmados por Jorge (24/11/2026).
