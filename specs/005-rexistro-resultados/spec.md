# 005 - Registro de resultados desde el móvil

Estado: aprobada

## Contexto

Con las specs 001 a 004 el organizador configura la competición (bloques, vías, niveles y puntos, categorías, modalidad), inscribe a las parejas o personas, los participantes entran con su código y su PIN, y la competición pasa a EN_CURSO. Pero todavía no se puede apuntar ningún resultado: en el San Granito se seguiría anotando en papel y sumando a mano al final (memoria 3.3: hasta 2.600 anotaciones con un centenar de participantes y 26 pruebas). Tampoco existen monitores: la 001 solo crea organizadores y la 002 dejó el alta de monitores para una spec posterior.

Esta spec cubre la segunda funcionalidad imprescindible de la fase 1 (memoria 4.3): el **registro de resultados**, con lo que necesita para funcionar:
- **Monitores:** el organizador los da de alta, les cambia la contraseña, los elimina y les asigna sus vías (memoria 6.4, punto 1; Figura 4).
- **Bloques:** cada participante registra desde su móvil el nivel (intento) en el que hizo *top* en cada bloque, y puede cambiarlo o deshacerlo (memoria 6.4, punto 3; Figura 1).
- **Vías:** el monitor de la vía busca la pareja y registra la zona más alta alcanzada por cada integrante, o "Sen zona" (memoria 6.4, punto 3; Figura 3). Un participante no puede registrar vías (memoria 6.6, caso "Permisos").
- **Puntos:** cada participante consulta sus puntos por prueba y, en parejas, los de su compañero y el total del equipo, siempre calculados (memoria 6.5, Figura 1).
- **Organizador:** en un apartado "Resultados" puede registrar, corregir o borrar cualquier resultado, y registra las vías que no tienen monitor.

Ejemplo del San Granito: Marta (Rocainómanas, Mixta) hace el B1 al primer intento y lo marca en su móvil (10 puntos); en la vía 4, la monitora Uxía busca "Rocainómanas", marca "Zona 2" para Marta y "Zona 1" para Lucía y confirma. Marta ve sus puntos y los de su equipo (memoria 6.6, caso "Cálculo de puntos": un bloque al 1.º intento y una vía hasta la zona 2 suman 20).

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 004):
- Los puntos **no se guardan**: un resultado guarda el nivel alcanzado (una fila de PUNTUACION) y los puntos se calculan a partir de ella. Por eso la configuración está bloqueada en EN_CURSO (RF34 de la 001, RF19 de la 004).
- Los resultados solo se admiten en EN_CURSO (memoria 6.4, puntos 3 y 4; caso de prueba "Resultado fóra de tempo").
- Un único resultado por participante y prueba; registrar otra vez la misma prueba deja un único resultado con el último valor (memoria anexo I y 6.6, caso "Resultado duplicado").
- Una prueba no completada puntúa 0 (memoria 3.2).
- Cada vía tiene como máximo un monitor (`PRUEBA.monitor_id`); los bloques no tienen (anexo I).
- Cada organización solo accede a sus datos. Las operaciones del participante actúan siempre sobre el participante y el equipo de su sesión (RF13 y RF21 de la 002); en FINALIZADA su sesión ya no vale (SESION_FINALIZADA, RF20 de la 002).
- El servidor valida todo y el cliente nunca calcula puntos (memoria 6.8).
- Contraseñas solo como resumen (hash), JWT de 12 horas con usuario, rol y organización, respuesta única CREDENCIALES_INVALIDAS, cierre de sesión en el cliente y sin lista de tokens revocados (RF6 a RF12 de la 001).
- Códigos de error estables traducidos por el cliente desde el catálogo (RF37 y RF38 de la 001). Textos de la UI en gallego, con formas neutras con el participante.
- Niveles configurables de la 004: de 1 a 5 intentos de bloque y de 1 a 5 zonas más "Sen zona", con nombres generados (RF15 de la 004).
- En modalidad individual no se habla de equipos (RF5 y RF9 de la 004). Una inscripción individual "Pendente" no tiene participante (RF8 de la 004).

Tablas del modelo (`modelo/er_final.dot`), con sus nombres tal cual:
- **USUARIO** (ya existe): los monitores son filas con `rol` = MONITOR de la organización del organizador, con `nombre_usuario`, `hash_contrasena` y `nombre_completo`. Un monitor es de la organización, no de una competición. El nombre de usuario pasa a ser único sin distinguir mayúsculas en todo el sistema (RF2).
- **PRUEBA.monitor_id** (ya existe, opcional): la asignación de una vía a un monitor. Los bloques nunca tienen monitor (RF29 de la 001).
- **RESULTADO** (nueva): id, participante_id, prueba_id, puntuacion_id, registrado_por_usuario_id opcional, fecha_registro. Única sobre (participante_id, prueba_id). `registrado_por_usuario_id` queda vacío cuando registra el propio participante y guarda el usuario (monitor u organizador) cuando registra un usuario. `fecha_registro` es la del último cambio. HISTORIAL es fase 2: hasta entonces solo queda el último autor y la última fecha.

Pantallas de referencia (validadas por Bonobo): `bocetos/pantallas/Bloques.png` y `Vias.png` (Figura 1), `MonitorRegistro.png` (Figura 3), `OrgConfig.png` (Figura 4, monitores con sus vías). Diferencias con los bocetos: la cola virtual, el aviso de quenda, el botón "Volver á cola" y la pestaña y la posición en la clasificación ("4.º en mixta") no entran aquí; hay una pantalla nueva "Puntos"; sin cola, el monitor llega a la pareja con un buscador; cada integrante tiene además el botón "Non intentada"; el nombre propio de la vía ("Bonobo e medio") no existe en el modelo.

### Decisiones tomadas

Respuestas de Jorge a las preguntas de la primera versión:
- P1 (monitores): el alta de monitores y la asignación de vías entran en esta spec, desde la pantalla de la competición. El monitor de una vía **sí se puede cambiar en EN_CURSO**: es una excepción explícita al bloqueo de la configuración (RF34 de la 001). Los resultados ya registrados se conservan con su autor.
- P2 (quién registra vías): cada vía la registra solo su monitor asignado (otro monitor recibe VIA_NO_ASIGNADA) y, además, el organizador puede registrar cualquier vía. Las vías sin monitor las registra el organizador.
- P3 (corregir y deshacer): el participante puede cambiar el nivel de un bloque (vale el último) y deshacerlo tocando otra vez el botón marcado (se borra el resultado); el monitor puede corregir una vía ya registrada (vale el último); el organizador puede registrar o corregir cualquier resultado, de bloques y de vías; en parejas nadie registra los bloques del compañero.
- P4 (cómo encuentra el monitor a la pareja): buscador por nombre de participante o de equipo; el monitor marca a los integrantes y confirma con un botón al final (boceto MonitorRegistro); en individual, una sola persona.
- P5 (eliminar con resultados): al eliminar un participante o un equipo en EN_CURSO se borran sus resultados con él, y la confirmación indica cuántos resultados se borrarán.

Respuestas de Jorge a las dudas de la segunda versión:
- D1 (datos del monitor): usuario, contraseña y nombre completo. El organizador puede cambiarle la contraseña y eliminarlo; editar otros datos queda fuera de alcance.
- D2 (eliminar y estados): al eliminar un monitor, sus vías quedan sin monitor. Solo se puede eliminar un monitor que no figure como autor de ningún resultado (MONITOR_CON_RESULTADOS). Se pueden asignar y cambiar monitores en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO; en FINALIZADA, no.
- D3 (integrante que no hace la vía): cada integrante tiene, además de los niveles, el botón "Non intentada", solo de pantalla: no se guarda nada para esa persona, que queda "Sen rexistrar" y se puede registrar más tarde. El botón de confirmar solo se activa cuando cada integrante tiene un nivel o "Non intentada" marcado. Al corregir, solo se guarda la persona cambiada.
- D4 (borrar resultados): el monitor puede borrar un resultado de su vía; el organizador, cualquier resultado. Con un botón "Borrar resultado", separado de los niveles y con confirmación.
- D5 (pantalla del organizador): en EN_CURSO, apartado "Resultados" con el mismo buscador que el monitor y la ficha del equipo con todas sus pruebas; se edita reutilizando las pantallas existentes.
- Confirmadas: la asignación de una vía a un monitor se guarda una a una, con efecto inmediato, como las categorías (RF20 de la 003), sin versión ni cambios sin guardar; el monitor solo ve las competiciones EN_CURSO de su organización en las que tiene alguna vía asignada.

Respuestas de Jorge a las dudas de la tercera versión:
- Aviso del botón de confirmar: el texto del boceto "Falta rexistrar unha escaladora" se sustituye por un texto en el botón desactivado del tipo "Marca un nivel ou «Non intentada» para cada persoa".
- D6: nombre completo obligatorio, de como máximo 100 caracteres; contraseña de entre 8 caracteres y el límite de BCrypt (72 bytes; ver revisión QA).
- D7: "Non intentada" no se ofrece a quien ya tiene resultado en esa vía; esa persona ve sus niveles y "Borrar resultado".
- D8: sin revocación de tokens (RF12 de la 001). El cambio de contraseña no cierra la sesión abierta. Un monitor eliminado no tiene vías: no ve competiciones y cualquier registro suyo da VIA_NO_ASIGNADA, siempre con respuesta controlada, nunca un error interno.
- D9: alta, cambio de contraseña y eliminación de monitores se permiten en cualquier estado de la competición. Eliminar uno con vías en una competición FINALIZADA se permite si no tiene resultados; esas vías quedan sin monitor.

Decisiones de Jorge tras la revisión QA:
- Deshacer es una operación de borrado explícita: el servidor nunca borra por recibir el mismo nivel, y reenviar el nivel que ya está guardado no cambia nada. El cliente decide qué envía según lo que muestra (RF14, RF17).
- La aplicación es obligatoria para competir: solo se registran resultados de participantes que existen (han entrado con código y PIN). Los integrantes que nunca entraron, las inscripciones individuales "Pendente" y los equipos sin nadie dentro no aparecen en los buscadores. Quien no tenga móvil puede entrar con su código y su PIN desde el de otra persona (RF15).
- El botón de confirmar está desactivado si no hay nada que enviar (RF26).
- Nombre de usuario único sin distinguir mayúsculas; altas simultáneas con el mismo usuario dan una respuesta controlada (RF2).
- La contraseña se limita a 72 bytes en UTF-8, con un mensaje claro (RF2).
- Pantalla nueva "Puntos" del participante, con los puntos de cada bloque y de cada vía, subtotales y totales suyos y, en parejas, de su compañero, y el total del equipo (RF22).
- Una vía con resultado cuenta como "Feita" aunque sea "Sen zona"; en parejas, el estado de cada integrante por separado (RF21).
- O2 ("dous ou tres toques") se mide en el registro de bloques del participante (un toque por bloque); no se aplica a la pantalla del monitor (buscar, elegir, marcar a cada integrante y confirmar).

Propuestas del planner tras la revisión QA, aceptadas por Jorge:
- "Os teus puntos" y "Equipo" de la pantalla "Bloques" muestran el total (bloques + vías), como en el boceto (RF19).
- Con 0 bloques o 0 vías, la pestaña correspondiente se muestra con un aviso y la pantalla "Puntos" omite ese apartado (RF23).
- Nombres cortos de los niveles para los botones (RF37).
- Orden de errores de cada operación (RF33).

Respuesta de Jorge a la última duda:
- D10 (inicio de sesión): el inicio de sesión de organizadores y monitores acepta el nombre de usuario sin distinguir mayúsculas: "Uxia" entra como "uxia" (RF39).

### Requisitos de specs anteriores que cambian

Las specs anteriores no se editan; esta spec deja anotado qué sustituye:
- **RF6 de la 001** (inicio de sesión): el nombre de usuario se compara sin distinguir mayúsculas y sin los espacios de los extremos (RF39). RF7 y RF8 de la 001 no cambian: un usuario inexistente sigue dando CREDENCIALES_INVALIDAS.
- **Unicidad de `USUARIO.nombre_usuario`** (001, anexo I): pasa a ser sin distinguir mayúsculas (RF1, RF2).
- **RF29 de la 001** ("su asignación queda fuera de esta spec") y **Fuera de alcance de la 001 y la 002** (alta de monitores y asignación de vías): pasan a esta spec (RF2 a RF8).
- **RF34 de la 001** (bloqueo de la configuración): excepción para la asignación de monitores en EN_CURSO (RF6).
- **RF22 de la 002 y RF8 de la 004** (eliminar participante o equipo): borran también sus resultados, y la confirmación indica cuántos (RF35).
- **RF1 y RF5 de la 003** (eliminar competición): borran también sus resultados (RF34).

### Pendiente de Bonobo (no se inventa)

- **Orden de las pruebas:** la memoria (3.2) dice que cada participante hace las pruebas "na orde que queira", pero sigue como pregunta abierta con Bonobo. Esta spec **no impone ningún orden**. Si Bonobo responde otra cosa, será un cambio de requisitos.
- **Desempate:** afecta a la clasificación (otra spec).
- **Puntuación por defecto:** afecta a la configuración (001).

### Impacto en la memoria y en el modelo

Esta spec no modifica la memoria ni el modelo; al cerrarla habrá que revisar:
- **Anexo I:** RESULTADO pasa a existir; añadir las comprobaciones que fije el plan (nivel de la misma competición y del mismo tipo que la prueba), que la eliminación de una competición, de un equipo o de un participante borra también sus resultados, que un monitor con resultados no se puede eliminar, y el índice único de USUARIO sobre el nombre de usuario sin distinguir mayúsculas (en lugar de la única simple).
- **4.2, O2:** precisar que los "dous ou tres toques" se refieren al registro de bloques del participante (un toque por bloque); en las vías, el monitor busca la pareja, marca a cada integrante y confirma.
- **6.4, punto 1:** el monitor de una vía se puede cambiar también con la competición en curso (excepción al bloqueo); el organizador puede cambiar la contraseña de un monitor y eliminarlo si no ha registrado resultados.
- **6.4, punto 3** y **6.5 (Figuras 1 y 3):** el participante cambia o deshace sus bloques y consulta sus puntos por prueba; sin cola, el monitor busca la pareja por nombre, marca un nivel o "Non intentada" para cada persona y confirma; el organizador registra, corrige y borra cualquier resultado desde "Resultados"; solo se registran participantes que han entrado.
- **7, propostas de mellora:** alta manual de participantes por el organizador, para quien no tiene móvil.
- **6.6, casos de prueba:** valorar "Vía doutro monitor" (VIA_NO_ASIGNADA), "Desfacer un bloque", "Eliminar un participante con resultados" y "Eliminar un monitor con resultados".

### Códigos de error

| Código | Cuándo | RF |
| --- | --- | --- |
| RESULTADOS_CERRADOS (nuevo) | Registrar, corregir, borrar o consultar resultados con la competición fuera de EN_CURSO (el participante en FINALIZADA recibe antes SESION_FINALIZADA) | RF10 |
| PRUEBA_NO_ENCONTRADA (nuevo) | La prueba no existe o es de otra competición | RF11 |
| NIVEL_NO_VALIDO (nuevo) | El nivel no existe, es de otra competición o es de otro tipo de prueba | RF11 |
| RESULTADO_NO_ENCONTRADO (nuevo) | Borrar un resultado que no existe | RF14 |
| VIA_NO_ASIGNADA (nuevo) | Un monitor consulta, registra, corrige o borra en una vía que no tiene asignada (de otro monitor o sin monitor) | RF27 a RF29 |
| MONITOR_NO_ENCONTRADO (nuevo) | Asignar una vía, cambiar la contraseña o eliminar un usuario que no existe, no es MONITOR o es de otra organización | RF3 a RF5 |
| MONITOR_CON_RESULTADOS (nuevo) | Eliminar un monitor que figura como autor de algún resultado | RF4 |
| PRUEBA_NO_ES_VIA (nuevo) | Asignar un monitor a un bloque | RF5 |
| USUARIO_VACIO, USUARIO_DEMASIADO_LARGO, USUARIO_DUPLICADO (nuevos) | Nombre de usuario del monitor vacío, de más de 50 caracteres o ya existente sin distinguir mayúsculas | RF2 |
| NOMBRE_MONITOR_VACIO, NOMBRE_MONITOR_DEMASIADO_LARGO (nuevos) | Nombre completo vacío o de más de 100 caracteres | RF2 |
| CONTRASENA_DEMASIADO_CORTA, CONTRASENA_DEMASIADO_LARGA (nuevos) | Contraseña de menos de 8 caracteres o de más de 72 bytes en UTF-8 | RF2, RF3 |
| PARTICIPANTE_NO_ENCONTRADO (002) | Un usuario indica un participante que no existe o no es de esa competición | RF15 |
| NO_AUTORIZADO (001) | Un participante actúa sobre una vía; un monitor actúa sobre un bloque o hace una operación del organizador | RF18, RF29 |
| CONFIGURACION_BLOQUEADA (001) | Se mantiene para todo salvo la asignación de monitores en EN_CURSO; asignar en FINALIZADA también la recibe | RF6 |
| NO_AUTENTICADO, SESION_NO_VALIDA, SESION_FINALIZADA (001, 002) | Credenciales ausentes o no válidas | RF33 |

Los nombres exactos se pueden ajustar en el plan, siempre que sean estables y que cada caso tenga el suyo.

## Requisitos funcionales (EARS)

### Base

- RF1: Cuando se apliquen las migraciones, el sistema deberá crear la tabla RESULTADO (id, participante_id, prueba_id, puntuacion_id, registrado_por_usuario_id opcional, fecha_registro) con la restricción única sobre (participante_id, prueba_id), y sustituir la unicidad de `USUARIO.nombre_usuario` por una que no distinga mayúsculas, sin cambiar los datos existentes.

### Monitores

- RF2: El sistema deberá permitir al organizador, en cualquier estado de la competición desde la que lo hace, dar de alta monitores de su organización con nombre de usuario, nombre completo y contraseña:
  - el nombre de usuario se recorta, no puede quedar vacío (USUARIO_VACIO), tiene como máximo 50 caracteres (USUARIO_DEMASIADO_LARGO) y es único en todo el sistema sin distinguir mayúsculas, también frente a los organizadores ("uxia" y "Uxia" son el mismo; USUARIO_DUPLICADO). La base de datos lo garantiza con un índice único, de modo que dos altas simultáneas con el mismo usuario terminan en una creada y la otra rechazada con USUARIO_DUPLICADO, nunca con un error interno;
  - el nombre completo se recorta, es obligatorio (NOMBRE_MONITOR_VACIO) y tiene como máximo 100 caracteres (NOMBRE_MONITOR_DEMASIADO_LARGO);
  - la contraseña tiene al menos 8 caracteres (CONTRASENA_DEMASIADO_CORTA) y como máximo 72 bytes en UTF-8, el límite de BCrypt (CONTRASENA_DEMASIADO_LARGA; el texto del catálogo explica que es demasiado longa, por ejemplo "O contrasinal é demasiado longo (máximo 72 caracteres sen acentos nin símbolos especiais)"; texto final en el catálogo). No se recorta.
  Los códigos de los datos se devuelven todos a la vez. El monitor se crea activo, con `rol` = MONITOR y la organización del organizador; la contraseña se guarda solo como resumen (RF9 de la 001). Los monitores de la organización están disponibles en todas sus competiciones.
- RF3: El sistema deberá permitir al organizador, en cualquier estado de la competición, cambiar la contraseña de un monitor de su organización, con las reglas de RF2; la nueva contraseña vale desde el siguiente inicio de sesión. El cambio no cierra la sesión que el monitor ya tenga abierta (RF12 de la 001). No se pueden editar el nombre de usuario ni el nombre completo.
- RF4: El sistema deberá permitir al organizador, en cualquier estado de la competición, eliminar un monitor de su organización que no figure como autor (`registrado_por_usuario_id`) de ningún resultado, en ninguna competición; al eliminarlo, todas sus vías, de cualquier competición y también de las FINALIZADA, quedan sin monitor, en la misma transacción. Si figura como autor de algún resultado, deberá rechazarlo sin cambiar nada (MONITOR_CON_RESULTADOS). Si sus resultados han sido sustituidos o borrados por otra persona, o se ha eliminado la competición, ya no figura como autor y se puede eliminar. El cliente pedirá confirmación antes de eliminar y avisará de que sus vías quedarán sin monitor.
- RF5: Cuando el organizador asigne una vía a un monitor (o la deje sin monitor), el sistema deberá guardarlo al momento en `PRUEBA.monitor_id`, sin pasar por el guardado único con versión de la 003 y sin contar como cambio sin guardar. Un monitor puede tener varias vías; una vía, como máximo un monitor (asignar otro sustituye al anterior). Se rechaza asignar un bloque (PRUEBA_NO_ES_VIA) o un usuario que no sea MONITOR de la organización (MONITOR_NO_ENCONTRADO).
- RF6: Mientras la competición esté en BORRADOR, INSCRIPCION_ABIERTA o EN_CURSO, el sistema deberá permitir asignar, cambiar o quitar el monitor de una vía; en EN_CURSO, como excepción explícita al bloqueo de la configuración (RF34 de la 001), mientras el resto de la configuración sigue rechazándose con CONFIGURACION_BLOQUEADA. Los resultados ya registrados de esa vía se conservan con su autor. En FINALIZADA, el sistema deberá rechazar la asignación (CONFIGURACION_BLOQUEADA); la única forma de que una vía de una competición FINALIZADA pierda su monitor es eliminarlo (RF4).
- RF7: Cuando la asignación, la eliminación de un monitor o un registro suyo coincidan, el sistema deberá dar el mismo resultado que si se hubieran hecho una detrás de otra, nunca una mezcla ni un error interno:
  - la asignación de una vía bloquea la fila de COMPETICION de esa vía y la fila del monitor que se asigna;
  - la eliminación de un monitor bloquea su fila y las filas de COMPETICION de todas las competiciones en las que tiene vías, siempre en el mismo orden para no bloquearse con otras operaciones;
  - registro del monitor y cambio o eliminación del monitor de esa vía: o el registro va antes y se guarda (y entonces la eliminación se rechaza con MONITOR_CON_RESULTADOS), o el cambio va antes y el registro se rechaza con VIA_NO_ASIGNADA;
  - eliminación de un monitor y asignación de una vía a ese monitor: o la asignación va antes (y la vía queda sin monitor al eliminarlo), o la eliminación va antes (y la asignación se rechaza con MONITOR_NO_ENCONTRADO).
- RF8: El cliente deberá mostrar en la pantalla de la competición un apartado "Monitores" con: el alta (Usuario, Nome completo, Contrasinal), la lista de monitores de la organización con "Cambiar contrasinal" y "Eliminar", y, por cada vía, el monitor asignado o "Sen monitor" con un selector para cambiarlo. En EN_CURSO se muestra y funciona aunque el resto de la configuración se vea en solo lectura (RF16 de la 003); en FINALIZADA, la asignación de vías se muestra en solo lectura, pero el alta, "Cambiar contrasinal" y "Eliminar" siguen disponibles. Los bloques no aparecen en este apartado.
- RF9: Cuando un monitor inicie o cierre sesión, el sistema deberá comportarse como con el organizador (RF6 a RF8 y RF12 de la 001): misma pantalla de acceso, token de 12 horas, cierre de sesión en el cliente que borra el token y vuelve a la pantalla de acceso, y vuelta a esa pantalla cuando el token caduca. Si llega una petición con el token vigente de un monitor eliminado, el sistema deberá tratarlo como un monitor sin vías, con respuestas controladas y nunca con un error interno: su lista de competiciones sale vacía (RF24), cualquier consulta o registro sobre una vía da VIA_NO_ASIGNADA (RF29) y las operaciones del organizador dan NO_AUTORIZADO.

### Reglas comunes del registro

- RF10: Si se intenta registrar, corregir, borrar o consultar resultados con la competición en un estado distinto de EN_CURSO, entonces el sistema deberá rechazarlo sin guardar nada (RESULTADOS_CERRADOS); al participante en FINALIZADA se le responde antes SESION_FINALIZADA. El estado se comprueba dentro de la transacción, con el bloqueo de la fila de COMPETICION: una operación que coincide con "Finalizar", o se guarda antes, o se rechaza.
- RF11: Si la prueba no existe o no es de la competición, el sistema deberá rechazarlo (PRUEBA_NO_ENCONTRADA); si el nivel no existe, no es de la competición o no es del tipo de la prueba (por ejemplo, "Zona 2" para el B3), deberá rechazarlo (NIVEL_NO_VALIDO). Solo valen los niveles configurados (RF15 de la 004).
- RF12: El sistema deberá guardar en cada resultado solo el nivel alcanzado, nunca los puntos. Los puntos de un resultado serán siempre los de su nivel, y una prueba sin resultado contará 0 (memoria 3.2). Todos los puntos que se muestran (por prueba, subtotales y totales) los calcula el servidor.
- RF13: Cuando se registre un nivel para un participante y una prueba:
  - si no tienen resultado, el sistema deberá crearlo con ese nivel, la fecha y el autor;
  - si tienen uno con otro nivel, deberá sustituirlo, de modo que quede un único resultado con el nuevo nivel, la nueva `fecha_registro` y el nuevo autor (`registrado_por_usuario_id` del usuario, o vacío si es el participante), aunque el anterior lo hubiera registrado otra persona con permiso sobre esa prueba;
  - si tienen uno con el mismo nivel, no deberá cambiar nada (ni fecha ni autor) y responderá como un registro correcto: reenviar el mismo nivel es idempotente y nunca borra.
  Si llegan dos registros a la vez para el mismo participante y prueba, quedará un único resultado con uno de los dos valores, nunca dos filas ni un error para el usuario.
- RF14: El sistema deberá ofrecer el borrado de un resultado como una operación propia, distinta del registro: borra el resultado de un participante en una prueba, que vuelve a "Sen rexistrar" y a contar 0. Si no existe, RESULTADO_NO_ENCONTRADO, sin cambiar nada. Quién puede borrar qué: RF17, RF28 y RF31.
- RF15: El sistema deberá registrar, corregir y borrar resultados solo de participantes que existen (que han entrado con su código y su PIN, RF14 a RF20 de la 002). Los integrantes que nunca han entrado, las inscripciones individuales "Pendente" (RF8 de la 004) y los equipos sin nadie dentro no aparecen en los buscadores ni en las fichas, y no se les puede registrar nada; una petición con un participante que no existe o no es de la competición se rechaza con PARTICIPANTE_NO_ENCONTRADO. Quien no tenga móvil puede entrar con su código y su PIN desde el de otra persona (RF28 de la 002).

### Bloques (participante)

- RF16: Mientras la competición esté en EN_CURSO, el sistema deberá permitir al participante con sesión válida registrar o cambiar el nivel de cualquier bloque de su competición (RF13). La operación no admite ningún identificador de participante: actúa siempre sobre el participante de la sesión (RF21 de la 002), así que no existe forma de registrar el bloque de otra persona, tampoco el del compañero de equipo.
- RF17: El sistema deberá permitir al participante borrar el resultado de uno de sus bloques (RF14), también si lo registró o corrigió el organizador, con una operación que tampoco admite identificador de participante. En el cliente, tocar un botón envía un borrado si la pantalla lo muestra marcado y un registro si no (boceto Bloques: "Toca outra vez un botón marcado para desfacelo"); con la pantalla desactualizada, el servidor aplica lo que llega: un registro del nivel que ya estaba guardado no cambia nada (RF13) y un borrado de un resultado que ya no existe da RESULTADO_NO_ENCONTRADO, tras lo que el cliente recarga la pantalla.
- RF18: Si un participante indica una vía en una operación de registro o borrado, entonces el sistema deberá rechazarlo (NO_AUTORIZADO) sin guardar nada (memoria 6.6, "Permisos").
- RF19: Mientras la competición esté en EN_CURSO, el cliente deberá mostrar al participante, en el móvil y con la cabecera de RF42 de la 002 (RF11 de la 004 en individual), una pantalla "Bloques" con:
  - una fila por bloque (B1, B2…), con un botón por nivel de bloque configurado con su nombre corto y sus puntos (RF37; por ejemplo, "1.º · 10", "2.º · 8", "3.º+ · 5") y el nivel registrado marcado;
  - el contador "N de M feitos" (bloques con resultado sobre el total) y la ayuda "Toca outra vez un botón marcado para desfacelo";
  - el total de sus puntos (bloques + vías, "Os teus puntos") y, en parejas, el total del equipo ("Equipo"), como en el boceto, actualizados al momento tras cada registro o borrado propio; en individual, solo los suyos. Los cambios de otras personas se ven al recargar; el directo es de la spec de clasificación;
  - botones de al menos 44 píxeles (memoria 6.5).
- RF20: Cuando el participante toque un botón, el cliente deberá enviarlo al momento y mostrar el cambio (marcado, cambiado o desmarcado) solo cuando el servidor lo confirme. Si el servidor lo rechaza o no hay conexión, deberá mostrar el error traducido o un aviso de que no se pudo guardar y dejar el bloque como estaba, sin guardar nada en el móvil para reenviarlo. Con RESULTADO_NO_ENCONTRADO recarga la pantalla (RF17).
- RF21: Mientras la competición esté en EN_CURSO, el cliente deberá mostrar al participante una pantalla "Vías" de solo consulta, con cada vía (V1, V2…) y, por cada integrante de su equipo que ha entrado (en individual, solo él), su estado: "Feita" con el nivel y los puntos si tiene resultado (también con "Sen zona", que vale 0), o "Sen rexistrar". Por ejemplo, "V1 · Marta: Feita, Zona 1 · 5 · Lucía: Sen rexistrar". El participante no puede registrar nada en ella (RF18).
- RF22: Mientras la competición esté en EN_CURSO, el cliente deberá mostrar al participante una pantalla "Puntos" con, para él y, en parejas, para su compañero (si ha entrado): los puntos de cada bloque y de cada vía (0 si "Sen rexistrar"), el subtotal de bloques, el subtotal de vías y su total; y, en parejas, el total del equipo. En individual, solo los suyos, sin mencionar equipo. Ningún punto se guarda: todo se calcula desde PUNTUACION (RF12). La posición en la clasificación no se muestra (spec de clasificación).
- RF23: El cliente deberá ofrecer al participante "Bloques", "Vías" y "Puntos" solo mientras la competición esté en EN_CURSO (en INSCRIPCION_ABIERTA sigue la bienvenida de la 002; en FINALIZADA la sesión ya no vale). Si la competición tiene 0 bloques, "Bloques" muestra un aviso como "Esta competición non ten bloques" y "Puntos" omite el apartado de bloques; igual con 0 vías ("Esta competición non ten vías"). Textos finales en el catálogo.

### Vías (monitor)

- RF24: Cuando un monitor entre, el cliente deberá llevarlo a una pantalla para el móvil con las competiciones EN_CURSO de su organización en las que tiene alguna vía asignada y, al elegir una, sus vías. Sin ninguna, un aviso como "Non tes vías asignadas" (texto final en el catálogo).
- RF25: Cuando el monitor elija una de sus vías, el cliente deberá ofrecer un buscador por nombre de participante o de equipo (en individual, por nombre de la persona) de esa competición, que solo muestra participantes que existen (RF15). Al elegir un resultado, mostrará la pantalla de registro de vía con cada integrante que ha entrado (en individual, la persona) y, para cada uno: un botón por nivel de vía configurado con su nombre corto y sus puntos (RF37; por ejemplo, "Zona 1 · 5", "Sen zona · 0"), el nivel ya registrado marcado o "Sen rexistrar", el botón "Non intentada" solo si no tiene resultado en esa vía, y "Borrar resultado" solo si lo tiene.
- RF26: Mientras esté abierta la pantalla de registro de vía, el cliente deberá activar el botón final de confirmar solo cuando se cumplan las dos condiciones: cada integrante tiene marcado un nivel o "Non intentada" (una persona con resultado cuenta como marcada con su nivel), y hay algo que enviar (al menos un integrante con un nivel marcado distinto del que tenía registrado). Mientras no, estará desactivado; si falta marcar a alguien, mostrará un texto como "Marca un nivel ou «Non intentada» para cada persoa" (sustituye a "Falta rexistrar unha escaladora" del boceto; texto final en el catálogo). Marcar no envía nada; "Non intentada" es solo de pantalla y nunca se envía. Al confirmar, el cliente enviará en una sola operación, todo o nada, solo los integrantes cuyo nivel marcado cambia; los de "Non intentada" quedan "Sen rexistrar" y se pueden registrar más tarde.
- RF27: Cuando el monitor confirme, el sistema deberá guardar o sustituir (RF13) el resultado de cada integrante enviado en esa vía, con su usuario como autor, todo o nada: si falla alguno, no se guarda ninguno.
- RF28: Cuando el monitor pulse "Borrar resultado" junto a una persona con resultado en su vía y confirme el diálogo, el sistema deberá borrar ese resultado (RF14). Si cancela, no se envía nada. El botón está separado de los niveles.
- RF29: El sistema deberá dar al monitor acceso solo a las competiciones de su organización y, dentro de ellas, solo a sus vías, tanto para consultar (lista de vías, buscador, niveles registrados) como para registrar y borrar, con las mismas reglas: otra organización, COMPETICION_NO_ENCONTRADA; fuera de EN_CURSO, RESULTADOS_CERRADOS; un bloque, NO_AUTORIZADO; una vía de otro monitor o sin monitor, VIA_NO_ASIGNADA. Las operaciones de configuración, inscripción, monitores y del apartado "Resultados" del organizador siguen rechazándolo con NO_AUTORIZADO (RF11 de la 001, RF32 de la 002).
- RF30: Cuando el cliente del monitor o del organizador reciba un error al confirmar o borrar, deberá mostrar el error traducido, no dará nada por guardado (todo o nada) y además:
  - VIA_NO_ASIGNADA: volverá a la lista de vías del monitor, recargada;
  - RESULTADOS_CERRADOS: volverá a la lista de competiciones del monitor (o a la pantalla de la competición del organizador), recargada;
  - PARTICIPANTE_NO_ENCONTRADO o RESULTADO_NO_ENCONTRADO: recargará la pantalla de registro de vía (o la ficha del equipo del organizador) con los datos actuales, perdiendo las marcas no enviadas.

### Organizador

- RF31: Mientras la competición esté en EN_CURSO, el sistema deberá permitir al organizador registrar, corregir o borrar el resultado de cualquier participante que exista (RF15) en cualquier prueba (bloques y vías, tengan monitor o no), con las reglas de RF10 a RF14 y su usuario como autor.
- RF32: Mientras la competición esté en EN_CURSO, el cliente deberá mostrar en la pantalla de la competición del organizador un apartado "Resultados" con el mismo buscador que el monitor (RF25). Al elegir un equipo (en individual, una persona) se abrirá su ficha con todas sus pruebas (bloques y vías) y, para cada una, el nivel de cada integrante que ha entrado o "Sen rexistrar". Al tocar una prueba se editará reutilizando las pantallas existentes:
  - vía: la pantalla de registro de vía del monitor (RF25, RF26), con "Non intentada", confirmación final y "Borrar resultado";
  - bloque: los botones de niveles de ese bloque para cada integrante, como en RF19, y "Borrar resultado" con confirmación; tocar un nivel lo registra o lo cambia (RF13) y nunca borra: aquí deshacer se hace solo con "Borrar resultado".
  Fuera de EN_CURSO el apartado no se ofrece.

### Orden de errores

- RF33: Cuando una petición incumpla varias condiciones, el sistema deberá devolver solo el código de la primera (salvo los datos del alta de monitor, que van todos a la vez), en este orden:
  - Operaciones del participante (registrar, borrar y consultar sus bloques, vías y puntos): SESION_NO_VALIDA → SESION_FINALIZADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → NO_AUTORIZADO (la prueba es una vía) → NIVEL_NO_VALIDO (registro) o RESULTADO_NO_ENCONTRADO (borrado).
  - Registro y borrado del monitor: NO_AUTENTICADO → NO_AUTORIZADO (no es MONITOR) → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → NO_AUTORIZADO (la prueba es un bloque) → VIA_NO_ASIGNADA → PARTICIPANTE_NO_ENCONTRADO → NIVEL_NO_VALIDO (registro) o RESULTADO_NO_ENCONTRADO (borrado). Las consultas del monitor (lista de vías de una competición, buscador y niveles registrados de una vía) siguen el mismo orden hasta VIA_NO_ASIGNADA.
  - Registro y borrado del organizador: NO_AUTENTICADO → NO_AUTORIZADO (no es ORGANIZADOR) → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → PARTICIPANTE_NO_ENCONTRADO → NIVEL_NO_VALIDO o RESULTADO_NO_ENCONTRADO.
  - Alta de monitor: NO_AUTENTICADO → NO_AUTORIZADO → códigos de los datos, todos juntos (USUARIO_VACIO o USUARIO_DEMASIADO_LARGO, NOMBRE_MONITOR_VACIO o NOMBRE_MONITOR_DEMASIADO_LARGO, CONTRASENA_DEMASIADO_CORTA o CONTRASENA_DEMASIADO_LARGA) → USUARIO_DUPLICADO.
  - Cambio de contraseña: NO_AUTENTICADO → NO_AUTORIZADO → MONITOR_NO_ENCONTRADO → CONTRASENA_DEMASIADO_CORTA o CONTRASENA_DEMASIADO_LARGA.
  - Eliminación de monitor: NO_AUTENTICADO → NO_AUTORIZADO → MONITOR_NO_ENCONTRADO → MONITOR_CON_RESULTADOS.
  - Asignación de vía: NO_AUTENTICADO → NO_AUTORIZADO → COMPETICION_NO_ENCONTRADA → PRUEBA_NO_ENCONTRADA → CONFIGURACION_BLOQUEADA (FINALIZADA) → PRUEBA_NO_ES_VIA → MONITOR_NO_ENCONTRADO.
  Una sesión de participante en una operación de usuario da NO_AUTORIZADO, y un token de usuario en una operación del participante da SESION_NO_VALIDA, como en la 002 (RF32 de la 002).

### Efecto sobre otras operaciones

- RF34: Cuando el organizador elimine una competición (RF1 de la 003), el sistema deberá borrar también sus resultados en la misma transacción, sin dejar filas huérfanas.
- RF35: Cuando el organizador elimine en EN_CURSO un participante o un equipo (RF22 de la 002; en individual, la inscripción, RF8 de la 004), el sistema deberá borrar también sus resultados en la misma transacción, con el bloqueo de la fila de COMPETICION: un registro simultáneo para ese participante, o se guarda antes y se borra con él, o se rechaza (PARTICIPANTE_NO_ENCONTRADO o SESION_NO_VALIDA). El diálogo de confirmación (RF23 de la 002) deberá indicar cuántos resultados se borrarán (por ejemplo, "Borraranse tamén 12 resultados"; sin resultados no se menciona; texto final en el catálogo, sin "equipo" en individual).
- RF36: Cuando el organizador cambie la categoría de un equipo en EN_CURSO, el sistema deberá conservar sus resultados: los puntos no dependen de la categoría.

### Interfaz

- RF37: El cliente deberá mostrar en los botones de nivel un nombre corto generado desde el catálogo, junto a los puntos ("<nombre corto> · <puntos>"):
  - bloques con N intentos: "k.º" para cada intento k; el último, con N = 2 a 5, "N.º+" (por ejemplo, "3.º+"); con N = 1, "Top";
  - vías: "Zona k" para cada zona y "Sen zona" (como en RF15 de la 004).
  Fuera de los botones (resumen, ficha, pantallas "Vías" y "Puntos"), se usan los nombres completos de la 004 ("3.º intento ou máis", "Top (calquera intento)", "Zona 2", "Sen zona").
- RF39: Cuando un organizador o un monitor inicie sesión, el sistema deberá buscar su nombre de usuario sin distinguir mayúsculas y sin los espacios de los extremos ("Uxia " entra como "uxia"), con la contraseña exacta. Sustituye en ese punto a RF6 de la 001; un usuario inexistente o una contraseña incorrecta siguen dando CREDENCIALES_INVALIDAS (RF7 y RF8 de la 001).
- RF38: Todos los textos nuevos (apartados "Monitores" y "Resultados", pantallas "Bloques", "Vías" y "Puntos" del participante, pantallas del monitor, buscador, nombres cortos, "N de M feitos", "Os teus puntos", "Equipo", "Feita", "Sen rexistrar", "Non intentada", el texto del botón de confirmar desactivado, "Borrar resultado" y su confirmación, avisos de 0 bloques o 0 vías y de no tener vías, número de resultados en la confirmación de eliminar, avisos de error o de falta de conexión y los códigos nuevos) deberán estar en gallego en el catálogo (RF37 de la 001), con formas neutras con el participante y sin "equipo" en individual.

## Casos límite

- El organizador da de alta a "uxia" (Uxía Pérez, contraseña de 10 caracteres) y le asigna las vías 3 y 4; otra alta con "Uxia " (mayúscula y espacio): USUARIO_DUPLICADO. Dos organizadores dan de alta "brais" a la vez: uno se crea y el otro recibe USUARIO_DUPLICADO (RF2, RF5).
- Alta con nombre completo vacío, usuario vacío y contraseña de 7 caracteres: recibe a la vez USUARIO_VACIO, NOMBRE_MONITOR_VACIO y CONTRASENA_DEMASIADO_CORTA (RF2, RF33).
- Contraseña de 72 letras sin acentos: aceptada; de 70 caracteres con varias "ñ" y tildes que superan 72 bytes: CONTRASENA_DEMASIADO_LARGA con el texto explicativo (RF2).
- Una petición directa asigna el B2 a Uxía: PRUEBA_NO_ES_VIA; asigna la vía 5 a un ORGANIZADOR o a un monitor de otra organización: MONITOR_NO_ENCONTRADO (RF5).
- Uxía olvida su contraseña: el organizador le pone otra; Uxía entra con la nueva y la anterior ya no vale para iniciar sesión. Si Uxía tenía la sesión abierta en su móvil, sigue funcionando hasta que caduque (RF3).
- Uxía pulsa "Pechar sesión": vuelve a la pantalla de acceso, como el organizador (RF9).
- Uxía escribe "Uxia" en la pantalla de acceso: entra como "uxia". Con "uxia" y una contraseña errónea: CREDENCIALES_INVALIDAS (RF39).
- El organizador elimina a Brais, que tiene asignada la vía 7 pero no ha registrado nada: se elimina y la vía 7 queda "Sen monitor" (RF4).
- El organizador elimina a Brais mientras Brais tiene la sesión abierta: al recargar, Brais ve "Non tes vías asignadas"; si intenta confirmar una vía que tenía abierta, recibe VIA_NO_ASIGNADA y vuelve a su lista; nunca un error interno (RF9, RF24, RF30).
- El organizador elimina a Brais justo cuando otro organizador le asigna la vía 8: o la vía 8 queda sin monitor tras la eliminación, o la asignación recibe MONITOR_NO_ENCONTRADO (RF7).
- El organizador intenta eliminar a Uxía, que registró la vía 4 de Marta: MONITOR_CON_RESULTADOS. Si el organizador corrige después ese resultado (pasa a ser el autor) y Uxía no figura en ningún otro, ya se puede eliminar (RF4).
- Desde "San Granito 2026" (FINALIZADA) el organizador da de alta a "anxo", cambia la contraseña de Uxía y elimina a Brais, que tenía la vía 2 de esa competición y no registró nada: todo se permite y la vía 2 queda sin monitor; la asignación de vías se sigue viendo en solo lectura y asignar a mano da CONFIGURACION_BLOQUEADA (RF2 a RF4, RF6, RF8).
- En EN_CURSO, Uxía se va a mediodía: el organizador pasa la vía 4 a Brais. Los resultados que registró Uxía siguen con ella como autora; Brais puede corregirlos o borrarlos; Uxía, si lo intenta, recibe VIA_NO_ASIGNADA y su lista se recarga (RF6, RF13, RF30).
- En EN_CURSO, una petición directa intenta cambiar los puntos o el número de vías: sigue dando CONFIGURACION_BLOQUEADA (RF6).
- Uxía confirma la vía 4 de Rocainómanas justo cuando el organizador se la pasa a Brais: o se guarda antes, o recibe VIA_NO_ASIGNADA (RF7).
- "San Granito 2027" en INSCRIPCION_ABIERTA: una petición directa de Marta para el B1 da RESULTADOS_CERRADOS (RF10).
- En EN_CURSO, Marta marca "1.º · 10" en el B1: ve "1 de 16 feitos", "Os teus puntos 10" y "Equipo 10" (RF16, RF19).
- Marta cambia el B1 a "2.º · 8": queda un único resultado, sus puntos pasan a 8 (RF13, RF16).
- Marta vuelve a tocar "2.º · 8" en el B1: el cliente envía un borrado; "0 de 16 feitos", 0 puntos (RF17).
- Marta tiene la pantalla abierta desde hace rato; mientras, el organizador borró su B3. Marta ve el B3 marcado con "1.º", lo toca para deshacer: recibe RESULTADO_NO_ENCONTRADO y la pantalla se recarga (RF17, RF20).
- Al revés: el organizador puso "1.º" en el B4 de Marta, que tiene la pantalla sin recargar y lo ve sin marcar; Marta toca "1.º": el cliente envía un registro del mismo nivel, que no cambia nada; el B4 sigue con "1.º" y el organizador como autor (RF13, RF17).
- Marta envía a la vez desde dos pestañas "1.º" y "2.º" para el B1: queda un único resultado con uno de los dos valores (RF13).
- Una petición directa de Marta con el B3 y el id de Lucía: la operación no admite participante y registra el B3 de Marta (RF16). Con la vía 4: NO_AUTORIZADO (RF18).
- Una petición directa de Marta con "Zona 2" para el B3: NIVEL_NO_VALIDO; con el B17 (hay 16): PRUEBA_NO_ENCONTRADA (RF11).
- Competición con 1 intento: un solo botón "Top · 10" por bloque. Con 2 intentos (10 y 0): marcar "2.º+ · 0" cuenta como feito pero suma 0 (RF12, RF19, RF37).
- Sin cobertura, Marta toca "1.º" en el B6: el botón no queda marcado y ve el aviso; lo repite con cobertura (RF20).
- Marta abre "Puntos": B1 8, B2 10, …, subtotal de bloques 73; V1 5, V2 20, …, subtotal de vías 30; total 103; Lucía, con sus puntos por prueba y su total 85; "Equipo 188" (RF22).
- En "Vías", la V1 aparece "Marta: Feita, Zona 1 · 5 · Lucía: Feita, Sen zona · 0" y la V3 "Marta: Sen rexistrar · Lucía: Sen rexistrar" (RF21).
- "Bloque de iniciación" (individual) con 12 bloques y 0 vías: Lucía ve "Bloques"; "Vías" muestra "Esta competición non ten vías"; "Puntos" muestra solo sus bloques y su total, sin "Equipo" (RF21 a RF23).
- Uxía busca "rocai" en la vía 4: aparece Rocainómanas; marca "Zona 2" para Marta y nada para Lucía: el botón está desactivado con el texto de RF26; marca "Zona 1" para Lucía y confirma: Marta 10, Lucía 5 (RF25 a RF27).
- Lucía no quiere hacer la vía 4: Uxía marca "Zona 2" para Marta y "Non intentada" para Lucía y confirma: se guarda solo Marta; Lucía queda "Sen rexistrar" y, cuando vuelva, Uxía la registra sin reconfirmar a Marta (RF26).
- Uxía marca "Non intentada" para las dos: el botón sigue desactivado, porque no hay nada que enviar (RF26).
- Al volver a abrir Rocainómanas en la vía 4, Marta (ya registrada) aparece con su nivel marcado y "Borrar resultado", sin "Non intentada"; Lucía (sin resultado), con "Non intentada" y sin "Borrar resultado". Sin tocar nada, el botón está desactivado (RF25, RF26).
- Uxía corrige la vía 4 de Marta de "Zona 2" a "Zona 3" y confirma: solo se envía Marta; queda un único resultado con 20 puntos y Uxía como autora (RF13, RF26, RF27).
- Uxía marcó por error a Lucía en la vía 4: pulsa "Borrar resultado" junto a Lucía, confirma, y Lucía queda "Sen rexistrar" (RF28).
- Uxía confirma la vía 4 de Marta y Lucía justo después de que el organizador eliminase a Lucía: no se guarda nada (todo o nada), ve PARTICIPANTE_NO_ENCONTRADO y la pantalla se recarga solo con Marta (RF27, RF30, RF35).
- Uxía confirma justo cuando el organizador pulsa "Finalizar": o se guarda antes, o recibe RESULTADOS_CERRADOS y vuelve a su lista de competiciones, ya sin "San Granito 2027" (RF10, RF30).
- La pareja "Desplome" solo tiene a Hugo dentro: Uxía solo ve a Hugo y puede confirmar con él solo. "Os do Morrazo" no tiene a nadie dentro: no aparece en el buscador. En "Bloque de iniciación", Antón ("Pendente") tampoco aparece (RF15, RF25).
- Xoán no tiene móvil: entra con su código y su PIN desde el móvil de Iago y marca sus bloques; luego Iago vuelve a entrar con su PIN (RF15; RF28 de la 002).
- Uxía intenta, por petición directa, consultar o registrar en la vía 7 (de Brais) o en la vía 9 (sin monitor): VIA_NO_ASIGNADA; el B1: NO_AUTORIZADO; una competición de otra organización: COMPETICION_NO_ENCONTRADA (RF29).
- La vía 9 no tiene monitor: el organizador abre "Resultados", busca "Rocainómanas", toca la vía 9 y la registra con la misma pantalla que el monitor (RF31, RF32).
- El organizador corrige el B5 de Marta de "1.º" a "3.º+": queda con su usuario como autor; Marta lo ve al recargar y puede volver a cambiarlo o deshacerlo (RF13, RF17, RF31).
- El organizador toca "1.º" en un bloque que ya tiene "1.º": no cambia nada (no lo borra); para borrar usa "Borrar resultado" (RF13, RF32).
- El organizador elimina a Marta en EN_CURSO con 8 bloques y 2 vías registrados: la confirmación dice "Borraranse tamén 10 resultados"; al confirmar se borran con ella y los puntos del equipo bajan (RF35).
- El organizador elimina "Rocainómanas" (Marta 10 resultados, Lucía 7): la confirmación indica 17 resultados (RF35).
- El organizador pasa "Rocainómanas" de Mixta a Feminina en EN_CURSO: sus resultados se conservan (RF36).
- El organizador elimina "San Granito 2027" en FINALIZADA: se borran también todos sus resultados; después puede eliminar a Uxía si no figura en resultados de otras competiciones (RF4, RF34).
- Una sesión de participante llama al registro del monitor: NO_AUTORIZADO; un token de monitor llama a "Bloques" del participante: SESION_NO_VALIDA; sin credencial: NO_AUTENTICADO (RF33).

## Fuera de alcance

- Alta manual de participantes por el organizador, para quien no tiene móvil (mejora futura): mientras tanto, se entra con código y PIN desde el móvil de otra persona.
- Editar el nombre de usuario o el nombre completo de un monitor; desactivar monitores (`activo`) desde la aplicación; que el monitor cambie su propia contraseña o la recupere sin el organizador.
- Revocar tokens de monitores (RF12 de la 001).
- Asignar monitores a bloques.
- Clasificación por categoría, posición ("4.º en mixta"), pantalla pública, ocultar la clasificación, difusión en directo (SSE o *polling*) y desempate: spec de clasificación.
- Cola virtual, llamada a la siguiente pareja, aviso de quenda, "Volver á cola", ausencias y tiempo de llamada (fase 2, TURNO).
- Registro de cambios con autor y fecha de cada modificación (fase 2, HISTORIAL) y panel en directo del organizador (Figura 6).
- Guardar "Non intentada" o cualquier otro estado distinto de un nivel: solo se guardan niveles.
- Que un participante registre los bloques de su compañero.
- Guardar resultados en el móvil sin conexión y enviarlos al recuperarla, e identificación por QR (memoria 7).
- Guardar el número exacto de intentos, el tiempo o el orden de las pruebas: solo se guarda el nivel alcanzado.
- Nombres propios de las vías o de los bloques.
- Imponer un orden de las pruebas (pendiente de Bonobo).
- Registrar, corregir o borrar resultados fuera de EN_CURSO.

## Criterios de aceptación

- Tras aplicar las migraciones existe RESULTADO con su restricción única, el nombre de usuario es único sin distinguir mayúsculas, y los datos existentes no cambian (RF1).
- El organizador, en cualquier estado de la competición, da de alta monitores con usuario (único sin distinguir mayúsculas), nombre completo (obligatorio, máximo 100) y contraseña de 8 caracteres a 72 bytes (solo el hash en la base de datos), les cambia la contraseña y elimina a los que no figuran como autores de ningún resultado (sus vías, también las de competiciones FINALIZADA, quedan sin monitor); con resultados, MONITOR_CON_RESULTADOS (RF2 a RF4).
- En BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO se puede asignar, cambiar o quitar el monitor de una vía, al momento; en EN_CURSO el resto de la configuración sigue bloqueado; en FINALIZADA, no se puede; los resultados anteriores conservan su autor (RF5, RF6, RF8).
- Asignación, eliminación de monitor y registros simultáneos terminan en uno de los resultados de RF7, sin errores internos (RF7).
- El monitor entra y cierra sesión como el organizador; el cambio de contraseña no cierra su sesión abierta; con el token de un monitor eliminado, todas las respuestas son controladas (lista vacía, VIA_NO_ASIGNADA, NO_AUTORIZADO) (RF3, RF9).
- Solo en EN_CURSO se admiten registros, correcciones, borrados y consultas de resultados (RF10).
- Reenviar el mismo nivel no cambia nada; borrar es una operación propia; borrar un resultado inexistente da RESULTADO_NO_ENCONTRADO (RF13, RF14, RF17).
- Solo se registran resultados de participantes que han entrado; los demás no aparecen en los buscadores ni en las fichas (RF15).
- Un participante registra, cambia y deshace sus bloques; sus operaciones no admiten participante; no puede actuar sobre vías (RF16 a RF18).
- La pantalla "Bloques" muestra botones con nombre corto y puntos, el nivel marcado, "N de M feitos" y los totales propios y del equipo (solo propios en individual); un envío fallido no cambia el bloque (RF19, RF20, RF37).
- "Vías" es de solo lectura y muestra el estado de cada integrante ("Feita" también con "Sen zona"); "Puntos" muestra los puntos por prueba, subtotales y totales del participante y del compañero, y el total del equipo; con 0 bloques o 0 vías se ven los avisos (RF21 a RF23).
- El monitor ve solo sus competiciones EN_CURSO y sus vías, busca la pareja, marca un nivel o "Non intentada" ("Non intentada" solo para quien no tiene resultado), confirma solo si hay algo que enviar, solo se envían las personas cambiadas, todo o nada, y puede borrar con confirmación; sus consultas siguen las mismas reglas que el registro (RF24 a RF29).
- Ante VIA_NO_ASIGNADA, RESULTADOS_CERRADOS, PARTICIPANTE_NO_ENCONTRADO o RESULTADO_NO_ENCONTRADO, el cliente del monitor o del organizador muestra el error y recarga como dice RF30.
- El organizador, desde "Resultados" en EN_CURSO, busca un equipo, ve su ficha con todas las pruebas y registra, corrige o borra cualquier resultado, incluidas las vías sin monitor (RF31, RF32).
- Cada operación devuelve los códigos en el orden de RF33, incluidos los casos de credenciales (sin credencial, sesión de participante en una operación de usuario, token de usuario en una operación del participante).
- Un bloque al 1.º intento (10) y una vía hasta la zona 2 (10) dan 20 puntos a la pareja (RF12).
- Eliminar una competición, un equipo o un participante borra sus resultados; la confirmación indica cuántos; cambiar la categoría de un equipo en EN_CURSO conserva sus resultados (RF34 a RF36).
- Todos los textos nuevos están en gallego en el catálogo (RF38).
- El inicio de sesión de organizadores y monitores acepta el usuario sin distinguir mayúsculas ni espacios de los extremos (RF39).
- Los tests automáticos del servidor cubren al menos: inicio de sesión sin distinguir mayúsculas (RF39); alta de monitor (validaciones de usuario, nombre y contraseña, incluido el límite en bytes, hash, unicidad sin distinguir mayúsculas y altas simultáneas), cambio de contraseña, gestión de monitores desde una competición FINALIZADA, eliminación (sin resultados, con resultados, vías que quedan sin monitor en varias competiciones) y token de un monitor eliminado (respuestas controladas); asignación (bloque, usuario no monitor, otra organización, cambio en EN_CURSO, rechazo en FINALIZADA y bloqueo del resto de la configuración) y su concurrencia con la eliminación del monitor y con un registro; estados en que se admiten registro y consultas y su concurrencia con "Finalizar"; sustitución, idempotencia del mismo nivel y registros simultáneos; borrado (participante en sus bloques, monitor en su vía y en otra, organizador en cualquiera, inexistente); envío del monitor todo o nada; participantes que no han entrado; validación de prueba y nivel; permisos y lecturas (participante en vías, sin identificador de participante, monitor en bloques y en vías ajenas o sin monitor, organizador en cualquier prueba, otra organización); orden de errores de RF33 con las credenciales; cálculo de puntos por prueba, subtotales y totales con 1 y 5 niveles; borrado de resultados al eliminar competición, equipo y participante, incluida la concurrencia de RF35; conservación al cambiar de categoría.
- Los tests automáticos del cliente cubren al menos: apartado "Monitores" (alta, cambio de contraseña, eliminación con confirmación, asignación también en EN_CURSO y solo lectura en FINALIZADA); pantalla de entrada y cierre de sesión del monitor y su lista de competiciones y vías (incluido "Non tes vías asignadas"); nombres cortos de los niveles (1 a 5 intentos, "Top", zonas y "Sen zona"); marcar, cambiar y deshacer un bloque (borrado si se muestra marcado, registro si no); contador y totales (solo propios en individual); error de envío sin cambiar el bloque; "Vías" con estado por integrante; "Puntos" con puntos por prueba, subtotales y totales; avisos de 0 bloques y 0 vías; buscador del monitor sin participantes que no han entrado, "Non intentada", botón de confirmar desactivado (falta marcar o nada que enviar) con su texto, envío solo de las personas cambiadas, "Borrar resultado" con confirmación y caso individual; reacciones a los errores de RF30; apartado "Resultados" del organizador con la ficha y la edición de bloques y vías; número de resultados en la confirmación de eliminar.
