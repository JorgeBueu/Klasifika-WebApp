# 001 - Base del proyecto y configuración de la competición

Estado: aprobada

## Contexto

Klasifika arranca desde cero: todavía no existen ni el servidor, ni el cliente, ni la base de datos. Esta spec deja el proyecto en marcha y cubre la primera funcionalidad imprescindible de la fase 1: que el **organizador** (en el piloto, la organización del San Granito en Bonobo) entre con su usuario y contraseña y configure una competición desde el ordenador.

Hoy el San Granito se gestiona en papel. Antes de poder registrar resultados o calcular la clasificación (specs posteriores), la aplicación necesita conocer las reglas de cada competición: categorías (masculina, femenina, mixta), número de bloques y de vías (16 y 10 en la última edición) y los puntos de cada nivel (en el San Granito, bloques 10/8/5 según el intento del *top*; vías 5/10/20 según la zona alcanzada). Estas reglas son configurables para que la aplicación sirva a otros rocódromos sin tocar el código (objetivo O6).

Reglas de negocio ya cerradas que esta spec respeta (ver `CLAUDE.md`):
- Los puntos **no se guardan** en ningún resultado: se calculan a partir de PUNTUACION. Por eso la configuración de puntos se bloquea al empezar la competición.
- La configuración de una competición se bloquea al pasar a EN_CURSO.
- Cada vía tiene como máximo un monitor (`PRUEBA.monitor_id`, opcional).
- Cada organización solo accede a sus propios datos.

Tablas del modelo (`modelo/er_final.dot`) que necesita esta spec, con sus nombres tal cual:
- **ORGANIZACION** (id, nombre, fecha_creacion).
- **USUARIO** (id, organizacion_id, nombre_usuario UK, hash_contrasena, nombre_completo, rol, activo). `nombre_usuario` tiene como máximo 50 caracteres. `rol` tiene la restricción CHECK (rol IN ('ORGANIZADOR','MONITOR')). En esta spec la aplicación solo crea usuarios ORGANIZADOR; nadie da de alta monitores desde la aplicación, y el valor MONITOR solo lo usan los tests (RF11).
- **COMPETICION** (id, organizacion_id, nombre, fecha_evento, estado, personas_por_equipo, clasificacion_oculta, fecha_inicio, fecha_fin). `clasificacion_oculta` nace en falso. Nombre único dentro de la organización (índice único sobre organizacion_id y el nombre en minúsculas y sin espacios en los extremos). `tiempo_llamada_segundos` no se crea en esta spec (RF1).
- **CATEGORIA** (id, competicion_id, nombre). Índice único sobre (competicion_id, lower(trim(nombre))); es más estricto que la restricción única sobre (competicion_id, nombre) del anexo I de la memoria.
- **PRUEBA** (id, competicion_id, tipo, numero, monitor_id opcional), única sobre (competicion_id, tipo, numero). `tipo` toma los valores BLOQUE y VIA.
- **PUNTUACION** (id, competicion_id, tipo_prueba, etiqueta, puntos, orden), con puntos >= 0. `tipo_prueba` toma los valores BLOQUE y VIA. `etiqueta` guarda una clave estable (RF30), no un texto para mostrar.

Pantalla de referencia: boceto `bocetos/fuentes/OrgConfig.dc.html` (Figura 4 de la memoria), validado por Bonobo.

Nota: la pregunta abierta a Bonobo sobre la "puntuación por defecto" **sigue sin respuesta**. Mientras tanto, una competición nueva nace con todos los puntos a 0 (RF31).

### Impacto en la memoria

El anexo I de la memoria ("Restricións de integridade") tendrá que reflejar:
- el índice único de CATEGORIA sobre (competicion_id, lower(trim(nombre))), en lugar de (competicion_id, nombre);
- el índice único nuevo de COMPETICION sobre (organizacion_id, lower(trim(nombre)));
- el CHECK de `USUARIO.rol` (ORGANIZADOR, MONITOR).

La memoria se actualizará al cerrar la 001; esta spec no la modifica.

### Códigos de error

El servidor nunca devuelve textos para mostrar: devuelve códigos de error estables, y el cliente los traduce al gallego con el catálogo de traducciones (RF37, RF38). Códigos que usa esta spec:

| Código | Cuándo | RF |
| --- | --- | --- |
| CREDENCIALES_INVALIDAS | Usuario inexistente, contraseña incorrecta o cuenta inactiva | RF7, RF8 |
| NO_AUTENTICADO | Sin token, token caducado o manipulado | RF10 |
| NO_AUTORIZADO | Usuario sin rol ORGANIZADOR | RF11 |
| COMPETICION_NO_ENCONTRADA | No existe o es de otra organización | RF15 |
| NOMBRE_COMPETICION_VACIO, NOMBRE_COMPETICION_DEMASIADO_LARGO, COMPETICION_DUPLICADA | Validación del nombre de la competición | RF13, RF16 |
| FECHA_EVENTO_INVALIDA | Fecha del evento ausente o no válida | RF13, RF16 |
| MODALIDAD_INVALIDA | `personas_por_equipo` distinto de 1 o 2 | RF16 |
| TRANSICION_NO_PERMITIDA | Retroceder o saltarse un estado | RF19 |
| SIN_CATEGORIAS, SIN_PRUEBAS, PUNTOS_A_CERO_BLOQUE, PUNTOS_A_CERO_VIA | Requisitos para pasar a EN_CURSO | RF20 |
| NOMBRE_CATEGORIA_VACIO, NOMBRE_CATEGORIA_DEMASIADO_LARGO, CATEGORIA_DUPLICADA | Validación de categorías | RF23, RF24 |
| NUMERO_PRUEBAS_INVALIDO, NUMERO_PRUEBAS_EXCEDE_MAXIMO | Número de bloques o vías fuera de rango | RF27 |
| PUNTOS_INVALIDOS | Puntos no enteros o negativos | RF33 |
| CONFIGURACION_BLOQUEADA | Cambio de configuración en EN_CURSO o FINALIZADA | RF34 |

Los nombres exactos de los códigos se pueden ajustar en el plan, siempre que sean estables y que cada caso tenga el suyo.

## Requisitos funcionales (EARS)

### Base del proyecto

- RF1: Cuando el sistema arranque contra una base de datos vacía, el sistema deberá crear automáticamente, mediante migraciones versionadas, las tablas ORGANIZACION, USUARIO, COMPETICION, CATEGORIA, PRUEBA y PUNTUACION, con las restricciones descritas en el contexto. La columna `COMPETICION.tiempo_llamada_segundos` no se creará en esta spec: la añadirá la migración de la fase 2.
- RF2: Cuando el sistema arranque contra una base de datos que ya tiene migraciones aplicadas y datos (por ejemplo, la organización Bonobo y la competición "San Granito 2027" con sus categorías, pruebas y puntos), el sistema deberá aplicar solo las migraciones pendientes, y tras el arranque esos datos seguirán existiendo con los mismos valores.
- RF3: Cuando se apliquen las migraciones iniciales, el sistema deberá crear la organización "Bonobo" mediante una migración. La migración no crea ningún usuario.
- RF4: Cuando el sistema arranque y la organización Bonobo no tenga ningún usuario con rol ORGANIZADOR, el sistema deberá crear uno: activo, con `nombre_completo` "Organización Bonobo" y con el nombre de usuario y la contraseña tomados de las variables de entorno KLASIFIKA_ADMIN_USUARIO y KLASIFIKA_ADMIN_PASSWORD. La contraseña se guardará solo como resumen (hash) y nunca estará escrita en el repositorio. La comprobación es si Bonobo tiene algún ORGANIZADOR, no se busca por nombre de usuario.
- RF5: Si hay que crear el organizador inicial (RF4) y falta alguna de las dos variables de entorno, o KLASIFIKA_ADMIN_USUARIO tiene más de 50 caracteres, entonces el sistema deberá no arrancar e indicar el motivo en el registro. Cuando Bonobo ya tenga algún ORGANIZADOR, el sistema no exigirá ni usará esas variables: si están definidas con otros valores, no se crea otro usuario ni se modifica el existente.

### Acceso del organizador

- RF6: Cuando un usuario envíe un nombre de usuario y una contraseña correctos y su cuenta esté activa, el sistema deberá devolverle un token de sesión firmado, que caduca a las 12 horas, y que identifica al usuario, su rol y su organización.
- RF7: Si el nombre de usuario no existe o la contraseña es incorrecta, entonces el sistema deberá rechazar el acceso con el mismo código en los dos casos (CREDENCIALES_INVALIDAS), sin revelar cuál de los dos datos ha fallado.
- RF8: Si la cuenta del usuario está inactiva (`activo` = falso), entonces el sistema deberá rechazar el acceso aunque la contraseña sea correcta, con exactamente la misma respuesta que en RF7 (CREDENCIALES_INVALIDAS).
- RF9: El sistema deberá guardar las contraseñas únicamente como resumen (hash), nunca en texto claro.
- RF10: Si una petición a una operación protegida llega sin token, con un token caducado o con un token manipulado, entonces el sistema deberá rechazarla como no autenticada (NO_AUTENTICADO).
- RF11: Si un usuario autenticado con un rol distinto de ORGANIZADOR (en esta spec, MONITOR) intenta una operación de configuración, entonces el sistema deberá rechazarla como no autorizada (NO_AUTORIZADO).
- RF12: Cuando el organizador cierre la sesión, el cliente deberá borrar el token y volver a la pantalla de acceso; el servidor no guarda una lista de tokens revocados. Cuando una petición se rechace porque el token ha caducado (la caducidad se detecta en la siguiente petición), el cliente deberá borrar el token y volver a la pantalla de acceso.

### Competiciones y estados

- RF13: Cuando el organizador cree una competición con nombre y fecha del evento, el sistema deberá crearla en estado BORRADOR, con `personas_por_equipo` = 2 (parejas), asociada a la organización del organizador, siempre que:
  - el nombre, tras quitar los espacios del principio y del final, no quede vacío y tenga como máximo 100 caracteres;
  - no exista otra competición de la misma organización con el mismo nombre, sin distinguir mayúsculas ni espacios en los extremos (garantizado también por un índice único en la base de datos);
  - la fecha del evento esté presente y sea una fecha válida.
  La competición nacerá con `clasificacion_oculta` en falso. Si no se cumple alguna condición, el sistema deberá rechazarlo con el código correspondiente.
- RF14: El sistema deberá mostrar al organizador la lista de competiciones de su organización, con nombre, fecha del evento y estado.
- RF15: Si un organizador intenta consultar o modificar una competición de otra organización, entonces el sistema deberá responder como si la competición no existiera (COMPETICION_NO_ENCONTRADA).
- RF16: Mientras la competición esté en BORRADOR o INSCRIPCION_ABIERTA, el sistema deberá permitir al organizador modificar el nombre y la fecha del evento (con las mismas validaciones de RF13) y la modalidad: por parejas (`personas_por_equipo` = 2) o individual (= 1). Cualquier otro valor de modalidad se rechazará (MODALIDAD_INVALIDA).
- RF17: El sistema deberá mostrar en la pantalla de configuración el estado actual de la competición dentro de la secuencia BORRADOR, INSCRIPCION_ABIERTA, EN_CURSO, FINALIZADA, como en el boceto.
- RF18: Cuando el organizador pida avanzar el estado, el sistema deberá permitir solo el paso al estado siguiente de la secuencia: BORRADOR → INSCRIPCION_ABIERTA → EN_CURSO → FINALIZADA.
- RF19: Si el organizador pide volver a un estado anterior o saltarse un estado, entonces el sistema deberá rechazarlo (TRANSICION_NO_PERMITIDA).
- RF20: Si el organizador pide pasar a EN_CURSO y se cumple alguna de estas condiciones, entonces el sistema deberá rechazarlo y devolver el código de cada condición que falla:
  - la competición no tiene ninguna categoría (SIN_CATEGORIAS);
  - la competición no tiene ninguna prueba, ni bloques ni vías (SIN_PRUEBAS);
  - hay al menos un bloque y los 3 niveles de puntuación de bloques están a 0 (PUNTOS_A_CERO_BLOQUE);
  - hay al menos una vía y los 4 niveles de puntuación de vías están a 0 (PUNTOS_A_CERO_VIA).
- RF21: Cuando la competición pase a EN_CURSO, el sistema deberá registrar `fecha_inicio`; cuando pase a FINALIZADA, deberá registrar `fecha_fin`.

### Categorías

- RF22: Mientras la competición esté en BORRADOR o INSCRIPCION_ABIERTA, el sistema deberá permitir al organizador añadir, renombrar y eliminar categorías (por ejemplo, Masculina, Femenina y Mixta).
- RF23: Si el organizador intenta crear o renombrar una categoría con un nombre que ya existe en la misma competición, sin distinguir mayúsculas ni espacios en los extremos, entonces el sistema deberá rechazarlo (CATEGORIA_DUPLICADA). La base de datos lo garantiza con un índice único sobre (competicion_id, lower(trim(nombre))), de modo que también se cumple si dos peticiones llegan a la vez. Los espacios intermedios y los acentos no se normalizan: "Mixta" y "Míxta" son nombres distintos.
- RF24: El sistema deberá quitar los espacios del principio y del final del nombre de la categoría y guardar el resto tal como se escribió. Si el nombre queda vacío, el sistema deberá rechazarlo (NOMBRE_CATEGORIA_VACIO); si tiene más de 50 caracteres, también (NOMBRE_CATEGORIA_DEMASIADO_LARGO).

### Pruebas (bloques y vías)

- RF25: Mientras la competición esté en BORRADOR o INSCRIPCION_ABIERTA, el sistema deberá permitir al organizador fijar el número de bloques y el número de vías (por ejemplo, 16 y 10).
- RF26: Cuando el organizador fije el número de bloques o de vías en N, el sistema deberá dejar en la competición exactamente N pruebas de ese tipo (BLOQUE o VIA), numeradas de 1 a N, sin huecos ni números repetidos.
- RF27: Si el número de bloques o de vías no es un entero mayor o igual que 0, entonces el sistema deberá rechazarlo (NUMERO_PRUEBAS_INVALIDO); si es mayor que 50, también (NUMERO_PRUEBAS_EXCEDE_MAXIMO).
- RF28: Cuando se reduzca el número de bloques o de vías, el sistema deberá eliminar las pruebas de número más alto (por ejemplo, de 10 a 8 vías se eliminan las vías 9 y 10).
- RF29: El sistema deberá crear los bloques siempre sin monitor; las vías se crean sin monitor y su asignación queda fuera de esta spec.

### Puntuaciones

- RF30: El sistema deberá manejar, para cada competición, un conjunto fijo de 7 niveles de puntuación, identificados en `etiqueta` por una clave estable que el cliente traduce:
  - BLOQUE, en este orden: BLOQUE_INTENTO_1 (1.º intento), BLOQUE_INTENTO_2 (2.º intento), BLOQUE_INTENTO_3_O_MAS (3.º o más);
  - VIA, en este orden: VIA_ZONA_1 (zona 1), VIA_ZONA_2 (zona 2), VIA_ZONA_3 (zona 3), VIA_SIN_ZONA (intentada, sin zona).
- RF31: Cuando el organizador cree una competición, el sistema deberá crear sus 7 niveles de puntuación con los puntos a 0.
- RF32: Mientras la competición esté en BORRADOR o INSCRIPCION_ABIERTA, el sistema deberá permitir al organizador cambiar únicamente los puntos de cada nivel; no podrá añadir, eliminar, cambiar la clave ni reordenar niveles.
- RF33: Si los puntos de un nivel no son un entero mayor o igual que 0, entonces el sistema deberá rechazarlo (PUNTOS_INVALIDOS). El sistema no exigirá ninguna otra relación entre los puntos de los niveles (por ejemplo, que bajen al subir el intento).

### Bloqueo de la configuración

- RF34: Mientras la competición esté en EN_CURSO o FINALIZADA, el sistema deberá rechazar cualquier cambio en su configuración (nombre, fecha del evento, modalidad, categorías, pruebas y puntuaciones), aunque la petición no venga de la pantalla de configuración (CONFIGURACION_BLOQUEADA). Los cambios de estado permitidos por RF18 (de EN_CURSO a FINALIZADA) seguirán funcionando. Si un cambio de configuración y el paso a EN_CURSO llegan a la vez, ningún cambio de configuración deberá quedar guardado después del paso a EN_CURSO: el paso a EN_CURSO bloquea la fila de COMPETICION dentro de una transacción, y cada cambio de configuración comprueba el estado dentro de su propia transacción, con el mismo tipo de bloqueo.
- RF35: Mientras la competición esté en EN_CURSO o FINALIZADA, el cliente deberá mostrar la configuración en modo solo lectura, con un aviso de que la configuración está bloqueada porque la competición ya ha empezado (EN_CURSO) o ha terminado (FINALIZADA). En EN_CURSO seguirá disponible la acción de pasar a FINALIZADA.

### Interfaz

- RF36: El cliente deberá ofrecer al organizador, en el ordenador, una pantalla de acceso, una lista de competiciones y una pantalla de configuración con los apartados del boceto que entran en esta spec: datos, estado, pruebas y puntos, y categorías.
- RF37: El cliente deberá mostrar todos sus textos en gallego, sacados de un catálogo de traducciones y no escritos directamente en las pantallas, para poder añadir otros idiomas más adelante sin cambiar las pantallas. El catálogo incluirá la traducción de cada código de error y de cada clave de nivel de puntuación.
- RF38: Si el servidor rechaza una operación, entonces el cliente deberá mostrar al organizador, traducidos al gallego, los mensajes correspondientes a los códigos de error devueltos (todos, si hay varios, como en RF20), sin perder los datos que estaba editando. Si recibe un código que no está en el catálogo, el cliente deberá mostrar un mensaje genérico en gallego con el código al lado.
- RF39: Cuando el organizador pulse "Empezar" (paso a EN_CURSO) o "Finalizar" (paso a FINALIZADA), el cliente deberá mostrar un diálogo de confirmación en gallego que avise de que el cambio no se puede deshacer, y solo enviará la petición al servidor si el organizador confirma; si cancela, no se envía nada al servidor y la competición sigue en su estado. Abrir la inscripción (BORRADOR → INSCRIPCION_ABIERTA) no pide confirmación. Es un requisito solo del cliente: el servidor no cambia.

## Casos límite

- Primer arranque sin KLASIFIKA_ADMIN_USUARIO o sin KLASIFIKA_ADMIN_PASSWORD: el sistema no arranca y dice qué variable falta (RF5); no se crea un organizador sin contraseña ni con una contraseña por defecto.
- Segundo arranque, ya con el organizador creado y sin las variables definidas: el sistema arranca con normalidad (RF5).
- Se cambia KLASIFIKA_ADMIN_PASSWORD o KLASIFIKA_ADMIN_USUARIO y se reinicia: no se crea un segundo organizador ni cambia el existente; el organizador sigue entrando con su usuario y contraseña anteriores (RF4, RF5).
- Una cuenta inactiva introduce su contraseña correcta: recibe CREDENCIALES_INVALIDAS, igual que con una contraseña errónea, de modo que no se puede saber si la contraseña era buena (RF8).
- KLASIFIKA_ADMIN_USUARIO tiene más de 50 caracteres cuando hay que crear el organizador inicial: el sistema no arranca y deja el motivo en el registro (RF5).
- El organizador cierra sesión: el cliente borra el token. Si alguien hubiera copiado ese token, seguiría siendo válido en el servidor hasta su caducidad a las 12 horas, porque no hay lista de tokens revocados (RF12).
- Dos organizadores de la misma organización crean a la vez "Mixta" y "mixta": solo se guarda una; la otra petición recibe CATEGORIA_DUPLICADA (lo garantiza el índice único, no solo el código).
- Nombre de categoría con espacios al principio o al final ("  Mixta "): se guarda como "Mixta" y cuenta como duplicado de "Mixta" o "MIXTA". "Mixta" y "Míxta" no son duplicados; "Sub 18" y "Sub  18" (dos espacios) tampoco.
- Nombre de categoría de 51 caracteres: se rechaza. Nombre de solo espacios: se rechaza como vacío.
- Se crea "San Granito 2027" y luego "san granito 2027 " en la misma organización: la segunda se rechaza (COMPETICION_DUPLICADA). Otra organización sí puede tener una competición con ese nombre.
- Competición sin fecha del evento o con una fecha imposible (por ejemplo, 31 de junio): se rechaza (FECHA_EVENTO_INVALIDA).
- Modalidad 3: se rechaza (MODALIDAD_INVALIDA).
- El organizador pone 0 vías y 16 bloques: es válido y la competición puede pasar a EN_CURSO si al menos un nivel de bloques tiene puntos > 0. Que las vías tengan todos sus niveles a 0 no impide empezar, porque no hay vías (RF20).
- Competición recién creada, con 16 bloques, 10 vías y categorías, pero sin tocar los puntos (todos a 0): el paso a EN_CURSO se rechaza con PUNTOS_A_CERO_BLOQUE y PUNTOS_A_CERO_VIA (RF20).
- Los bloques tienen puntos y en las vías solo VIA_SIN_ZONA tiene puntos > 0: se puede empezar, porque no todos los niveles de vías están a 0. La regla no comprueba nada más (RF20, RF33).
- El organizador pone 0 bloques y 0 vías y no tiene categorías, e intenta empezar: se rechaza con SIN_CATEGORIAS y SIN_PRUEBAS a la vez (RF20).
- Se pasa a EN_CURSO antes o después de la fecha del evento (por ejemplo, en una prueba piloto en Bonobo en otra fecha): está permitido, porque no hay ninguna restricción de fecha para cambiar de estado.
- El organizador pone 51 bloques: se rechaza (NUMERO_PRUEBAS_EXCEDE_MAXIMO). Con 50 se acepta.
- El organizador baja de 16 a 12 bloques y vuelve a subir a 16: se eliminan los bloques 13 a 16 y luego se crean de nuevo 13 a 16, sin huecos.
- Se cambia la configuración en INSCRIPCION_ABIERTA: está permitido, porque el bloqueo es al pasar a EN_CURSO. Las parejas inscritas todavía no existen en esta spec; el efecto de borrar una categoría con equipos, o de cambiar la modalidad con equipos inscritos, se tratará en la spec de inscripción.
- El organizador intenta volver de INSCRIPCION_ABIERTA a BORRADOR, o de EN_CURSO a INSCRIPCION_ABIERTA: se rechaza (RF19).
- El organizador intenta pasar directamente de BORRADOR a EN_CURSO: se rechaza porque se salta un estado (RF19).
- Con la competición EN_CURSO, el organizador pasa a FINALIZADA: está permitido aunque la configuración esté bloqueada (RF34).
- El organizador pulsa "Empezar" por error y cancela el diálogo de confirmación: no se envía ninguna petición, la competición sigue en INSCRIPCION_ABIERTA y la configuración sigue editable. Lo mismo con "Finalizar": sigue en EN_CURSO (RF39).
- Una petición directa a la API (sin pasar por la pantalla) intenta cambiar los puntos de una competición EN_CURSO: el servidor la rechaza con CONFIGURACION_BLOQUEADA (caso "Configuración bloqueada" del apartado 6.6 de la memoria).
- Un organizador cambia los puntos justo en el mismo instante en que otro pulsa "Empezar": o el cambio se guarda antes del paso a EN_CURSO, o se rechaza con CONFIGURACION_BLOQUEADA; nunca queda guardado después (RF34).
- Una petición directa a la API intenta añadir un cuarto nivel a los bloques o cambiar la clave VIA_ZONA_2: se rechaza (RF32).
- El organizador pone más puntos al 2.º intento que al 1.º: se acepta, porque la única validación es puntos >= 0 (RF33).
- Un organizador de otra organización conoce el id de una competición de Bonobo: no puede verla ni modificarla (RF15).
- El token caduca mientras el organizador edita la configuración: la siguiente operación se rechaza con NO_AUTENTICADO y el cliente vuelve a la pantalla de acceso (RF10, RF12).

## Fuera de alcance

- Inscripción de parejas, equipos, participantes y enlaces de acceso por equipo.
- Registro de resultados (bloques por el participante, vías por el monitor).
- Cálculo y visualización de la clasificación, pantalla pública y ocultar la clasificación (`clasificacion_oculta` existe en la tabla, pero no se gestiona aquí).
- Criterio de desempate: pregunta abierta con Bonobo; afecta a la clasificación, no a la configuración. El boceto lo muestra como "pendiente de decidir"; esta spec no lo muestra.
- Orden de las pruebas: pregunta abierta con Bonobo; la memoria (3.2) dice que cada participante hace las pruebas en el orden que quiera, y en cualquier caso afecta al registro de resultados, no a la configuración.
- Valores de puntuación por defecto distintos de 0 (por ejemplo, cargar los del San Granito): pendiente de la respuesta de Bonobo sobre la "puntuación por defecto".
- Niveles de puntuación configurables (añadir, quitar o renombrar niveles).
- Alta de monitores, asignación de monitores a vías y el rol de monitor (el campo `PRUEBA.monitor_id` existe y queda vacío).
- Cola virtual, tiempo de llamada (`tiempo_llamada_segundos`, que ni siquiera se crea en esta spec), avisos de quenda y registro de cambios (fase 2).
- Pagos.
- Rol de superadministrador y alta de organizaciones desde la aplicación (spec futura).
- Alta, baja o edición de usuarios desde la aplicación, recuperación de contraseña y cambio de contraseña.
- Revocar tokens en el servidor (lista negra) o renovarlos sin volver a iniciar sesión.
- Volver a un estado anterior de la competición.
- Eliminar o duplicar competiciones.
- Otros idiomas de la interfaz además del gallego (el catálogo de textos queda preparado, RF37).
- Despliegue en producción (Docker Compose, Nginx, VPS).

## Criterios de aceptación

- Con una base de datos vacía y las variables KLASIFIKA_ADMIN_USUARIO y KLASIFIKA_ADMIN_PASSWORD definidas, el sistema arranca, crea las seis tablas (sin `tiempo_llamada_segundos`), la organización "Bonobo" y su organizador. Un segundo arranque sin las variables no da error, no repite migraciones ni duplica el organizador.
- Sin alguna de esas variables, el primer arranque falla e indica qué variable falta. Cambiar las variables tras el primer arranque no cambia el usuario ni la contraseña guardados ni crea otro organizador.
- Con una base de datos que ya contiene la competición "San Granito 2027" configurada, un nuevo arranque aplica solo las migraciones pendientes y la competición conserva sus categorías, pruebas y puntos (RF2).
- En el repositorio no aparece la contraseña del organizador inicial, y en la base de datos solo está su hash.
- El organizador de Bonobo inicia sesión con su usuario y contraseña; con un usuario inexistente o una contraseña errónea recibe el mismo código CREDENCIALES_INVALIDAS; con la cuenta desactivada tampoco puede entrar y recibe exactamente la misma respuesta.
- Un usuario MONITOR creado por los tests inicia sesión, pero cualquier operación de configuración se le rechaza con NO_AUTORIZADO.
- Sin token, con un token manipulado o con uno caducado (más de 12 horas), cualquier operación de configuración se rechaza con NO_AUTENTICADO. Al cerrar sesión, el cliente vuelve a la pantalla de acceso y ya no envía el token.
- El organizador crea "San Granito 2027" con su fecha y aparece en su lista en estado BORRADOR, en modalidad por parejas, con `clasificacion_oculta` en falso y con los 7 niveles de puntuación a 0. Un nombre vacío, de más de 100 caracteres o repetido en la organización, o una fecha ausente o no válida, se rechazan con su código.
- Configura 16 bloques y 10 vías, y la competición tiene los bloques 1-16 y las vías 1-10. Con 51 se rechaza.
- Pone los puntos 10/8/5 en bloques y 5/10/20/0 en vías (VIA_SIN_ZONA = 0) y, al volver a abrir la competición, aparecen tal cual. Un valor negativo se rechaza.
- Añade Masculina, Femenina y Mixta; intentar añadir "mixta" o " Mixta " otra vez da CATEGORIA_DUPLICADA.
- La competición avanza BORRADOR → INSCRIPCION_ABIERTA → EN_CURSO → FINALIZADA; cualquier intento de retroceder o saltarse un estado se rechaza. Sin categorías, sin pruebas o con todos los niveles a 0 en un tipo de prueba que tiene pruebas, el paso a EN_CURSO se rechaza con el código de cada condición que falla. Se puede empezar en cualquier fecha, aunque no coincida con la del evento.
- Al pasar a EN_CURSO queda guardada `fecha_inicio`, y al pasar a FINALIZADA, `fecha_fin`.
- Al pulsar "Empezar" o "Finalizar" aparece un diálogo de confirmación en gallego que avisa de que no se puede deshacer; si se cancela, no se envía ninguna petición y el estado no cambia; si se confirma, se envía y el estado avanza. "Abrir inscrición" avanza sin diálogo (RF39).
- Con la competición en EN_CURSO o FINALIZADA, cualquier intento de cambiar el nombre, la fecha, la modalidad, las categorías, las pruebas o los puntos (desde la pantalla o directamente contra la API) se rechaza con CONFIGURACION_BLOQUEADA y la pantalla aparece en solo lectura; pasar de EN_CURSO a FINALIZADA sigue funcionando.
- Un organizador de otra organización no ve "San Granito 2027" en su lista ni puede acceder a ella por su id.
- Todos los textos de la interfaz están en gallego y salen del catálogo de traducciones, incluidos los mensajes de error y los nombres de los niveles; el servidor no devuelve textos para mostrar. Un código desconocido se muestra como mensaje genérico en gallego con el código al lado.
- Los datos que necesitan los tests para los casos de otra organización, usuario MONITOR, cuenta inactiva y dos organizadores de la misma organización los crean los propios tests; nunca se añaden mediante migraciones.
- Los tests automáticos del servidor cubren al menos:
  - login correcto e incorrecto, cuenta inactiva (RF8), token ausente, manipulado o caducado (RF10) y rol no autorizado (RF11);
  - aislamiento por organización;
  - validación y unicidad del nombre de la competición, y unicidad de categorías;
  - numeración de pruebas al subir y bajar el número, con el máximo de 50;
  - niveles fijos y validación de puntos;
  - transiciones de estado, incluidos los requisitos para pasar a EN_CURSO;
  - bloqueo en EN_CURSO y FINALIZADA.
