# 006 - Navegación del organizador: asistente en borrador y pestañas por estado

Estado: aprobada

Versión 2 (17/11/2026): cambios tras probar la implementación (T1 a T5); ver "Cambios tras probar a implementación (v2)".

## Contexto

Tras la spec 005, Jorge probó la aplicación de principio a fin como organizador y encontró la pantalla de la competición confusa y sobrecargada. Hasta esta spec (003 y 005) era **una sola página** que cambiaba según el estado y acumulaba todo, una sección debajo de otra:

- **BORRADOR:** el formulario de configuración (con las categorías dentro) y sus botones "Gardar borrador" y "Abrir inscricións"; **justo debajo**, el apartado "Monitores", donde se podían dar de alta monitores, pero **todavía no aparecían las vías** para asignarlos. La causa: una competición nueva nace sin pruebas (RF13 de la 001) y las vías solo existen después de guardar la configuración; además, "Gardar borrador" devuelve a la lista de competiciones (RF13 de la 003), así que el organizador tenía que volver a entrar para verlas.
- **INSCRIPCION_ABIERTA:** resumen, "Editar competición", "Empezar competición", la lista de parejas y, debajo, "Monitores".
- **EN_CURSO:** aviso de bloqueo, resumen, "Finalizar", la lista de parejas, el apartado "Resultados" (RF32 de la 005) y "Monitores", todo en la misma página.
- **FINALIZADA:** resumen, lista de parejas en solo lectura y "Monitores".

Palabras de Jorge (resumidas): separar los pasos; convertir la gestión de monitores y la de parejas en vistas independientes; en EN_CURSO, distribuir la información en apartados ("Parellas", "Resultados", "Monitores") para encontrar rápido lo que se necesita; y revisar los cuatro estados para que el uso sea más claro, sencillo e intuitivo. Jorge dibujó sus propios bocetos con el diseño que recoge esta spec y lo ajustó tras probar la implementación (v2).

Esta spec cubre:
- una **cabecera común** con "← Volver", el botón de cambio de estado a la derecha y la barra de los 4 estados como indicador;
- en BORRADOR, un **asistente de dos pasos** ("Datos básicos" y "Vías e monitores") en el que "Seguinte" guarda la configuración, de modo que las vías ya existen al llegar al paso 2; los pasos se muestran como las pestañas de los demás estados, pero solo como indicador;
- desde INSCRIPCION_ABIERTA, **pestañas** ("Datos básicos", "Vías e monitores", "Parellas" y, en EN_CURSO, "Resultados"), cada una con su dirección propia y una pestaña por defecto según el estado;
- los **botones de cambio de estado arriba a la derecha**, visibles desde cualquier pestaña del estado, y los **botones de guardar y del asistente al final** del formulario o del contenido;
- un único botón para salir ("← Volver") y "Anterior" dentro del asistente, sin botones de volver duplicados.

No cambia qué se puede configurar en cada estado (001 a 004), la secuencia de estados (RF18 y RF19 de la 001; RF12 y RF21 de la 003), el guardado único con versión (RF11, RF12 y RF20 de la 003), en qué estados se pueden crear parejas (002), el contenido de la lista de parejas (002 y 004), ni el de "Monitores" y "Resultados" (005), ni ninguna operación del servidor. Cambia **cómo se presenta** la competición, **cómo se llega** a cada parte y cómo reacciona el cliente a una vista desactualizada.

Ejemplo del San Granito: el organizador crea "San Granito 2027" y llega al paso 1 "Datos básicos"; pone la fecha, parejas, 16 bloques, 10 vías, los puntos y las categorías "Mixta", "Feminina" y "Masculina", y pulsa "Seguinte: vías e monitores", al final del formulario. La configuración se guarda y en el paso 2 ve las vías 1 a 10; da de alta a Uxía y a Brais, asigna las vías 3 y 4 a Uxía y pulsa "Abrir inscricións", arriba a la derecha. Llega a la pestaña "Parellas" y da de alta "Rocainómanas". El día de la competición, desde cualquier pestaña, pulsa "Empezar competición" arriba a la derecha y pasa a "Resultados"; si llega una pareja tarde, va a "Parellas"; si Uxía se va a mediodía, va a "Vías e monitores" (desde el ordenador o desde el móvil, al pie de la pared) y pasa sus vías a Brais.

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 005):
- La configuración se bloquea al pasar a EN_CURSO (RF34 de la 001), con la única excepción de la asignación de monitores (RF6 de la 005).
- Solo se avanza al estado siguiente; "Empezar" y "Finalizar" piden confirmación y abrir la inscripción no (RF39 de la 001); en BORRADOR solo se pasa a INSCRIPCION_ABIERTA con "Abrir inscricións", que valida, guarda y cambia el estado a la vez (RF12 y RF21 de la 003), y exige al menos una categoría, con el botón desactivado mientras no la haya (RF1 y RF3 de la 004).
- "Gardar borrador" guarda y vuelve a la lista de competiciones (RF13 de la 003; se mantiene en la v2).
- Una fecha del evento ya pasada que no se cambia se acepta al volver a guardar (RF8 de la 003).
- Las categorías se guardan una a una con efecto inmediato y no cambian la versión (RF20 de la 003).
- Las parejas (equipos) solo se crean, editan y eliminan en INSCRIPCION_ABIERTA y EN_CURSO (RF1, RF6 y RF22 de la 002).
- Los monitores son de la organización (RF2 de la 005); su alta, cambio de contraseña y eliminación se permiten en cualquier estado, y la asignación de vías en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO, con efecto inmediato (RF4 a RF8 de la 005). Los bloques no tienen monitor (RF29 de la 001).
- Los resultados solo se registran y se consultan en EN_CURSO (RF10 de la 005). La clasificación es de la spec 009.
- En individual no se habla de equipos (RF5 y RF9 de la 004).
- Textos de la interfaz en gallego, desde el catálogo (RF37 y RF38 de la 001).

Tablas afectadas: **ninguna**. El servidor no cambia: "Seguinte" usa el mismo guardado único de "Gardar borrador" (RF11 de la 003).

Pantallas de referencia: los bocetos de Jorge para esta spec (asistente de dos pasos y pestañas) y `bocetos/fuentes/OrgConfig.dc.html` (Figura 4), `OrgParejas.dc.html` (Figura 5) y `MonitorRegistro.dc.html` para el contenido de cada parte. El panel en directo de la Figura 6 sigue fuera de alcance (fase 2).

**Numeración de specs posteriores (v2):** la 007 pasa a ser "Xestión de parellas" (filtros de la lista y resumen de camisetas); las pantallas del participante pasan a la 008 y la clasificación a la 009.

### Decisiones tomadas

Respuestas de Jorge a las preguntas de la primera versión (con sus bocetos):
- P1 (forma de la navegación): en BORRADOR, asistente de dos pasos; desde INSCRIPCION_ABIERTA, pestañas libres. Cada paso y cada pestaña tienen su propia dirección, de modo que recargar conserva dónde se estaba (RF4). En la v2, el asistente se muestra con las mismas pestañas, solo como indicador (V1).
- P2 (qué se ve en cada estado): BORRADOR, pasos "Datos básicos" y "Vías e monitores"; INSCRIPCION_ABIERTA, pestañas "Datos básicos · Vías e monitores · Parellas"; EN_CURSO, además "Resultados"; FINALIZADA, "Datos básicos · Vías e monitores · Parellas" en solo lectura (salvo la gestión de monitores, ver D2) y sin "Resultados" hasta la 009 (RF2).
- P3 (pestaña por defecto): BORRADOR → paso 1; INSCRIPCION_ABIERTA → "Parellas"; EN_CURSO → "Resultados"; FINALIZADA → "Datos básicos". Tras "Abrir inscricións" se va a "Parellas"; tras "Empezar", a "Resultados"; tras "Finalizar", a la pestaña por defecto de FINALIZADA (RF3, RF5).
- P4 (configuración inicial): "Seguinte: vías e monitores" guarda la configuración (crea o actualiza las pruebas) y pasa al paso 2, así que las vías existen al llegar (RF8). Lo que se decidió para "Gardar borrador" (quedarse en la pantalla) se deshace en la v2 (V2).
- P5 (acciones de estado y cambios sin guardar): el botón de cambio de estado está disponible desde cualquier pestaña o paso de su estado; en la v2 va arriba a la derecha (V3). Al cambiar de pestaña con cambios sin guardar en "Datos básicos", se pregunta "Tes cambios sen gardar. Saír igualmente?" (RF10).
- Botones de volver: solo "← Volver" arriba (a la lista) y "Anterior" dentro del asistente; se eliminan los "Atrás" y "Cancelar" duplicados (RF11).
- P6 y P7 (parejas en BORRADOR): **descartado**. Las parejas solo se crean desde INSCRIPCION_ABIERTA, como hasta ahora; si el organizador quiere cargarlas con antelación, abre antes la inscripción (Fuera de alcance).
- P8 (monitores): siguen dentro de la competición, en "Vías e monitores", con alta, lista y asignación. Un menú general de la organización para gestionar monitores es una mejora futura (Fuera de alcance).
- P9 (clasificación): sin clasificación provisional ni texto de "próximamente"; la spec 009 la añadirá. En FINALIZADA no hay pestaña "Resultados" hasta entonces (RF16).

Respuestas de Jorge a las dudas de la segunda versión (aceptadas las propuestas del planner):
- D1 ("Datos básicos" en INSCRIPCION_ABIERTA): la pestaña muestra directamente el formulario editable con "Gardar", sin "Editar competición" ni "Cancelar". Los cambios se descartan saliendo (otra pestaña o "← Volver"), con la pregunta de cambios sin guardar. "Empezar competición" pregunta antes si hay cambios sin guardar. Cambia RF15 de la 003 (RF12, RF13).
- D2 (monitores en FINALIZADA): como en la 005 (D9 y RF8, sin cambios): la asignación de vías es de solo lectura y la gestión de monitores (alta, "Cambiar contrasinal", "Eliminar") sigue disponible, porque el monitor es de la organización, no de la competición (RF14).
- D3 ("Gardar borrador" en el paso 2): no existe. En el paso 2 no hay nada pendiente de guardar (los monitores se guardan al momento, RF5 de la 005, y el paso 1 ya se guardó con "Seguinte"); el paso 2 solo tiene "Anterior" y, arriba, "Abrir inscricións" (RF9).

Decisiones de Jorge tras la revisión QA de la tercera versión:
- B3 (recarga desde el asistente): si se recarga por vista desactualizada desde un paso del asistente y la competición sigue en BORRADOR (por ejemplo, COMPETICION_MODIFICADA al pulsar "Abrir inscricións" en el paso 2), el cliente se queda en el mismo paso con los datos nuevos. Un paso del asistente no equivale a ninguna pestaña: si el estado nuevo no es BORRADOR, se abre la pestaña por defecto (RF3). Un rechazo por los datos de "Abrir inscricións" sigue devolviendo al paso 1 (RF6, RF9).
- I1 (paso 2 sin pruebas): la dirección del paso 2 en una competición sin ninguna prueba guardada (recién creada, nunca guardada) lleva al paso 1 (RF4).
- I4 (móvil): la pantalla del organizador se puede usar en el móvil, porque el día de la competición puede trabajar desde el rocódromo (RF17; Impacto en la memoria).
- I8 (formularios a medias de otras pestañas): solo "Datos básicos" pregunta por cambios sin guardar. Lo que esté a medias en las demás pestañas (alta de pareja, alta de monitor, marcas sin confirmar en "Resultados") se pierde sin aviso al cambiar de pestaña, y al volver la pestaña empieza de cero (RF10).
- ~~M3~~ (sustituida por V3): el "Gardar" de "Datos básicos" iba en la barra inferior.
- M8a (mayúsculas): "Vías e monitores" y "Seguinte: vías e monitores", según la norma.
- M8b (texto al empezar con cambios sin guardar): "Tes cambios sen gardar. Descartalos e continuar?". "Tes cambios sen gardar. Saír igualmente?" se mantiene para cambiar de pestaña y para "← Volver" (RF10, RF12).

### Cambios tras probar a implementación (v2)

Jorge probó la implementación de la v1 (T1 a T5 en la rama `feature/006-navegacion-organizador`, sin fusionar) y decidió estos cambios (17/11/2026):

- **V1. Pasos del borrador como pestañas solo visuales.** La barra de los 4 estados no cambia. Se quita el indicador numerado "1 Datos básicos · 2 Vías e monitores". En BORRADOR se muestran las mismas pestañas que en INSCRIPCION_ABIERTA, pero solo las del asistente ("Datos básicos · Vías e monitores"), con el mismo aspecto y sin números, y **solo como indicador**: no se pueden pulsar. La del paso actual va resaltada como la pestaña activa de INSCRIPCION_ABIERTA; la otra va atenuada, sin efecto al pasar el ratón y con el cursor normal, para que no parezca un botón. No son botones para la accesibilidad (la actual se marca con `aria-current="step"` o similar). Se avanza con "Seguinte" y se retrocede con "Anterior" (RF2).
- **V2. "Gardar borrador" vuelve a la lista.** Tras guardar con éxito, el cliente vuelve a la lista de competiciones, como en RF13 de la 003, sin aviso "Gardáronse os cambios" (que solo usa el "Gardar" de "Datos básicos" en INSCRIPCION_ABIERTA). Se deshace el cambio de RF13 de la 003 que hacía la v1. "Seguinte" sigue guardando y pasando al paso 2 (RF7, RF8).
- **V3. Sin barra inferior fija.** Se quita la barra inferior (se pisaba con el contenido); sustituye a las decisiones M3 y D5 del plan:
  - los botones de cambio de estado ("Abrir inscricións", "Empezar competición", "Finalizar") van arriba a la derecha, en la misma línea que "← Volver", y se ven desde cualquier pestaña de su estado. "Abrir inscricións" solo aparece en el paso 2 del asistente: es el último paso y envía los datos ya guardados con "Seguinte"; en el paso 1 podría haber cambios sin guardar en el formulario (RF12);
  - los botones de guardar y del asistente ("Gardar borrador", "Seguinte: vías e monitores", "Anterior" y el "Gardar" de "Datos básicos" en INSCRIPCION_ABIERTA) van al final del formulario o del contenido, sin estar fijos (RF7, RF9, RF13);
  - los códigos de error al rechazar "Abrir inscricións", "Empezar" o "Finalizar" (RF20 de la 001 y SIN_CATEGORIAS) se muestran debajo de la cabecera, encima de las pestañas, y siguen visibles en cualquier pestaña hasta la siguiente acción del organizador (RF12);
  - el aviso "Engade polo menos unha categoría para poder abrir as inscricións" va junto a "Abrir inscricións" desactivado, arriba (RF9);
  - en un móvil de 375 px, "← Volver" y el botón de estado siguen en la misma línea si caben; si no, el botón de estado pasa a la línea siguiente, a todo el ancho, debajo de "← Volver", y el aviso de categorías debajo de él (RF17).
  Se mantienen las preguntas de cambios sin guardar ("Saír igualmente?" y "Descartalos e continuar?"), los 44 px y el uso en el móvil.
- **V4. Filtros de "Parellas" fuera de esta spec.** Los filtros de la lista (por categoría con su número, completas, con plazas libres o sin nadie apuntado, sin talla) y el resumen de camisetas por talla irán en una spec nueva, la 007 ("Xestión de parellas"). Las antiguas 007 (pantallas del participante) y 008 (clasificación) pasan a ser la 008 y la 009 (Fuera de alcance).

### Requisitos de specs anteriores que cambian

Las specs anteriores no se editan; esta spec deja anotado qué sustituye:

**Spec 003**
- **RF10** (BORRADOR: un único formulario con "← Volver", "Gardar borrador" y "Abrir inscricións"): sustituido por el asistente de dos pasos (RF7 a RF9). Las categorías siguen dentro del formulario, en el paso 1; "Gardar borrador" va al final del formulario del paso 1 y "Abrir inscricións", arriba a la derecha en el paso 2.
- **RF13**:
  - éxito de "Gardar borrador": **no cambia** (vuelve a la lista; V2). Éxito de "Abrir inscricións": sigue en la competición, ya en INSCRIPCION_ABIERTA, en la pestaña "Parellas" (RF5);
  - la lista de códigos de vista desactualizada (COMPETICION_NO_EN_BORRADOR, TRANSICION_NO_PERMITIDA, COMPETICION_MODIFICADA y CONFIGURACION_BLOQUEADA en los guardados y en las categorías) se amplía con INSCRIPCION_CERRADA (en "Parellas"), RESULTADOS_CERRADOS (en "Resultados") y CONFIGURACION_BLOQUEADA y PRUEBA_NO_ENCONTRADA en la asignación de vías (RF6);
  - las ramas de recarga "en INSCRIPCION_ABIERTA, como en RF15, con el resumen" y "con 'Editar competición'" quedan obsoletas: la recarga sigue RF6 (mismo paso o pestaña, o la de por defecto);
  - un rechazo de "Abrir inscricións" por los datos vuelve al paso 1, con los códigos de campo junto al formulario y SIN_CATEGORIAS debajo de la cabecera (RF9, RF12). La reacción a COMPETICION_NO_ENCONTRADA no cambia y se aplica desde cualquier paso o pestaña.
- **RF14** ("← Volver" con cambios sin guardar): se mantiene y se amplía al cambio de pestaña (RF10).
- **RF15** (INSCRIPCION_ABIERTA: resumen, "Editar competición", "Empezar competición" y la lista de parejas debajo): sustituido por las pestañas (RF2) y el botón de estado de arriba (RF12). Desaparecen el resumen en este estado, "Editar competición" y "Cancelar": "Datos básicos" es el formulario editable, con "Gardar" al final, que tras guardar sigue en el formulario con "Gardáronse os cambios"; los cambios se descartan saliendo, con la pregunta de cambios sin guardar; y "Empezar competición" ya no se oculta mientras se edita: pregunta antes si hay cambios sin guardar (D1, M8b; RF12, RF13).
- **RF16** (EN_CURSO y FINALIZADA: aviso de bloqueo, resumen, "Finalizar" y la lista de parejas debajo): el aviso y el resumen pasan a la pestaña "Datos básicos" (RF13), la lista a "Parellas" (RF15) y "Finalizar" arriba a la derecha (RF12).
- **RF18** (lista de parejas integrada en la pantalla; la dirección `competiciones/:id/parellas` lleva a `competiciones/:id`): la lista pasa a la pestaña "Parellas" (RF15), y esa dirección pasa a ser la de la pestaña; en BORRADOR lleva al paso 1 (RF4).

**Spec 004**
- **RF3** (categorías y aviso "Engade polo menos unha categoría para poder abrir as inscricións" junto a "Gardar borrador" y "Abrir inscricións" en un mismo formulario): las categorías quedan en el paso 1, con "Gardar borrador" y "Seguinte" al final; "Abrir inscricións" está arriba a la derecha en el paso 2, y el aviso va junto a él, desactivado (RF9). En el paso 1, sin categorías, "Gardar borrador" y "Seguinte" siguen activos. Un SIN_CATEGORIAS del servidor (otro organizador borró la última categoría) devuelve al paso 1 con el código debajo de la cabecera, en lugar de mostrarse junto al formulario abierto (RF9).
- **RF4**, segundo punto (categorías en "Editar competición", antes de "Gardar" y "Cancelar"; "Cancelar" no deshace las categorías): las categorías van en el formulario de "Datos básicos" de INSCRIPCION_ABIERTA, antes de "Gardar" y sin "Cancelar"; salir descartando los cambios tampoco deshace las categorías ya guardadas (RF13). El primer punto (ULTIMA_CATEGORIA) no cambia.
- **RF14** (el "Gardar" de "Editar competición" y el selector de modalidad con inscripciones): se aplica al "Gardar" de "Datos básicos" en INSCRIPCION_ABIERTA; el selector se decide con la lectura de la competición que hace el cliente al abrir la pestaña (RF13). La regla del servidor no cambia.
- **RF17** (selectores de niveles "mientras el formulario esté abierto (BORRADOR o 'Editar competición')"): se aplica al formulario del paso 1 y al de "Datos básicos" en INSCRIPCION_ABIERTA. Los puntos recordados que RF17 borraba con "Cancelar" se borran al descartar los cambios saliendo de "Datos básicos" (RF10).

**Spec 005**
- **RF8** (apartado "Monitores" en la pantalla de la competición, en todos los estados): pasa al paso 2 y a la pestaña "Vías e monitores" (RF14). Lo que se puede hacer en cada estado no cambia (en FINALIZADA, asignación en solo lectura y gestión de monitores disponible, D2). Cambia la reacción de la asignación: CONFIGURACION_BLOQUEADA (otro organizador finalizó) y PRUEBA_NO_ENCONTRADA (otro organizador redujo las vías) ya no se muestran solo como error, sino como vista desactualizada, con recarga (RF6, RF14).
- **RF30**, reacción del organizador a RESULTADOS_CERRADOS ("a la pantalla de la competición"): recarga en FINALIZADA y, como allí no hay pestaña "Resultados", abre la de por defecto, "Datos básicos" (RF6).
- **RF32** (apartado "Resultados" en la pantalla de la competición, en EN_CURSO): pasa a la pestaña "Resultados" (RF16). Su contenido no cambia.

**Spec 002**
- Lista de parejas del organizador (RF5, RF8, RF22, RF23, RF31, RF35, RF40 y RF41 en el cliente): su contenido y sus acciones no cambian, pero ahora está en la pestaña "Parellas" (RF15), y un INSCRIPCION_CERRADA recibido en ella (otro organizador finalizó) ya no se muestra solo como error: se trata como vista desactualizada y la pestaña se recarga en solo lectura (RF6). Las reglas del servidor de la 002 no cambian.

**No cambian:** la barra de secuencia de estados sin botones (RF17 de la 001 y RF15 de la 003; aquí solo se precisa su forma, RF1); el resumen (RF17 de la 003); el éxito de "Gardar borrador" (RF13 de la 003, V2); "Eliminar" solo en la lista (RF6 de la 003); el guardado único, la versión y los códigos del servidor (RF11, RF12, RF20 y RF21 de la 003); todas las reglas del servidor de la 002 (equipos, códigos, PIN, sesiones, estados en que se inscribe); de la 004, RF1 (SIN_CATEGORIAS en el servidor), el primer punto de RF4 (ULTIMA_CATEGORIA), RF5 a RF13 (modalidad individual y sus textos), la regla del servidor de RF14, RF15 y RF16, y la regla de puntos de RF17 (niveles); y de la 005, todos los requisitos salvo RF8, RF30 y RF32 en lo indicado.

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que revisar (`memoria2.md`):
- **6.4, punto 1** ("Preparación (borrador)"): la configuración se hace en un asistente de dos pasos ("Datos básicos" y "Vías e monitores"); al pasar al segundo con "Seguinte" se guarda y las vías ya existen para asignarles monitor; "Gardar borrador" guarda y vuelve a la lista; "Abrir inscricións" está en el segundo paso, arriba a la derecha.
- **6.4, punto 2** ("Inscrición", hacia la línea 115): quitar "co botón «Editar competición»"; los datos se editan directamente en la pestaña "Datos básicos".
- **6.4, puntos 2 a 4**: desde que se abre la inscripción, la competición se organiza en pestañas ("Datos básicos", "Vías e monitores", "Parellas" y, en curso, "Resultados"), con el botón de cambio de estado siempre a mano arriba a la derecha, desde cualquier pestaña, y los botones de guardar al final del formulario.
- **6.5** (hacia la línea 176, "formulario en borrador e, desde a apertura da inscrición, resumo da configuración e lista de parellas"): pasa a "un asistente de dous pasos en borrador e, desde a apertura da inscrición, pestanas". Añadir que el organizador trabaja sobre todo desde el ordenador, pero el día de la competición puede usar el móvil (por ejemplo, para cambiar el monitor de una vía desde la pared). Valorar sustituir o comentar las figuras 4 y 5 con los bocetos nuevos de Jorge.
- **6.6, casos de prueba:** valorar "Seguinte con datos incorrectos" (no se guarda nada y sigue en el paso 1) y "Cambiar de pestana con cambios sen gardar".

### Códigos de error

Esta spec no añade códigos. Usa los de la 001 ("Empezar", RF20), la 003 (guardado, "Abrir inscricións", vista desactualizada), la 004 (SIN_CATEGORIAS), la 002 (inscripción) y la 005 (monitores y resultados).

## Requisitos funcionales (EARS)

### Estructura común

- RF1: Mientras el organizador esté en una competición, el cliente deberá mostrar arriba:
  - una línea con "← Volver" (a la lista de competiciones) a la izquierda y, a la derecha, el botón de cambio de estado que corresponda (RF12), con el aviso de RF9 cuando toque;
  - la cabecera con el nombre, la fecha del evento en formato dd/mm/aaaa (RF17 de la 003) y una barra de estados de 4 pasos numerados ("1 Borrador", "2 Inscrición aberta", "3 En curso", "4 Finalizada") con el estado actual resaltado. La barra es solo un indicador: sus pasos no se pueden pulsar ni cambian el estado;
  - debajo de la cabecera, los códigos de error del botón de estado (RF12), si los hay.
- RF2: El cliente deberá mostrar, debajo de la cabecera, la navegación del estado actual:
  - BORRADOR: las pestañas "Datos básicos · Vías e monitores", con el mismo aspecto que en INSCRIPCION_ABIERTA y sin números, **solo como indicador del paso** (V1): la del paso actual, resaltada como una pestaña activa; la otra, atenuada, sin efecto al pasar el ratón y con el cursor normal. No se pueden pulsar ni son botones para la accesibilidad (la actual se marca con `aria-current="step"` o similar). Se avanza con "Seguinte" y se retrocede con "Anterior" (RF8, RF9). Se muestra el contenido de un solo paso;
  - INSCRIPCION_ABIERTA: pestañas "Datos básicos · Vías e monitores · Parellas";
  - EN_CURSO: pestañas "Datos básicos · Vías e monitores · Parellas · Resultados";
  - FINALIZADA: pestañas "Datos básicos · Vías e monitores · Parellas", con lo que se puede hacer en cada una según RF13 a RF15.
  Desde INSCRIPCION_ABIERTA, las pestañas se pueden pulsar en cualquier orden, se ve una sola a la vez y la activa está marcada. En individual, "Parellas" se llama "Participantes" (RF5 de la 004).
- RF3: Cuando el organizador entre en una competición (desde la lista o justo después de crearla), el cliente deberá abrir: en BORRADOR, el paso 1; en INSCRIPCION_ABIERTA, "Parellas" ("Participantes" en individual); en EN_CURSO, "Resultados"; en FINALIZADA, "Datos básicos".
- RF4: El cliente deberá dar a cada paso y a cada pestaña una dirección propia dentro de la competición (por ejemplo, `competiciones/7/parellas`), de modo que al recargar la página se siga en el mismo paso o pestaña. Las direcciones exactas las fija el plan, también si la pestaña "Participantes" de individual usa la misma dirección que "Parellas" u otra; en cualquier caso, la dirección antigua `competiciones/:id/parellas` deberá llevar a la pestaña de la lista en las dos modalidades. Si se abre la dirección de un paso o pestaña que no existe en el estado actual (por ejemplo, "Resultados" o "Parellas" en BORRADOR, o un paso del asistente fuera de BORRADOR), o la del paso 2 en una competición sin ninguna prueba guardada (recién creada, nunca guardada; I1), el cliente deberá llevar a la pestaña o paso por defecto del estado actual (RF3), sin mostrar ningún error. La dirección `competiciones/:id` sin más lleva también a la de por defecto. Que las pestañas del asistente no se puedan pulsar (RF2) no impide llegar a un paso por su dirección.
- RF5: Cuando la competición cambie de estado por una acción del propio organizador, el cliente deberá mostrar la navegación del estado nuevo y abrir: tras "Abrir inscricións", "Parellas" ("Participantes" en individual), con la lista vacía, lista para el alta; tras "Empezar competición", "Resultados"; tras "Finalizar", "Datos básicos".
- RF6: Cuando cualquier paso o pestaña reciba una respuesta que indique que la vista está desactualizada, el cliente deberá mostrar el aviso del código, descartar lo escrito sin preguntar, volver a leer la competición (y los datos del paso o pestaña) y mostrar la navegación del estado actual. Son de vista desactualizada:
  - en los guardados, "Abrir inscricións" y las categorías: COMPETICION_NO_EN_BORRADOR, TRANSICION_NO_PERMITIDA, COMPETICION_MODIFICADA y CONFIGURACION_BLOQUEADA (RF13 de la 003);
  - en "Parellas": INSCRIPCION_CERRADA (otro organizador finalizó la competición);
  - en "Resultados": RESULTADOS_CERRADOS (RF30 de la 005);
  - en la asignación de vías: CONFIGURACION_BLOQUEADA (otro organizador finalizó) y PRUEBA_NO_ENCONTRADA (otro organizador redujo el número de vías).
  Dónde queda tras la recarga:
  - desde una pestaña: en la misma pestaña si existe en el estado actual; si no, en la de por defecto (RF3);
  - desde un paso del asistente: si la competición sigue en BORRADOR, en el mismo paso con los datos nuevos (por ejemplo, COMPETICION_MODIFICADA al pulsar "Abrir inscricións" en el paso 2 deja al organizador en el paso 2); si ya no está en BORRADOR, en la pestaña por defecto del estado nuevo (RF3), porque un paso no equivale a ninguna pestaña (B3).
  Con COMPETICION_NO_ENCONTRADA, desde cualquier paso o pestaña, mostrará el aviso y volverá a la lista (RF13 de la 003). Los demás códigos (de los datos, o los de "Empezar" de RF20 de la 001) no son de vista desactualizada y se muestran sin recargar (RF8, RF9, RF12).

### Asistente en BORRADOR

- RF7: Mientras la competición esté en BORRADOR, el paso 1 "Datos básicos" deberá mostrar el formulario único de la configuración (nombre, fecha del evento, modalidad, número de bloques y de vías, niveles y puntos, y las categorías dentro, una a una y con efecto inmediato, como en RF10 de la 003 y RF3 y RF17 de la 004) y, al final del formulario, después de las categorías, "Gardar borrador" y el botón principal "Seguinte: vías e monitores", los dos activos aunque no haya categorías. En el paso 1 no hay botón de estado arriba (RF12). "Gardar borrador" usa el guardado único de RF11 de la 003; cuando tenga éxito, el cliente deberá volver a la lista de competiciones, como en RF13 de la 003 (V2). Si se rechaza, se aplica RF13 de la 003 con RF6.
- RF8: Cuando el organizador pulse "Seguinte: vías e monitores", el cliente deberá enviar el mismo guardado único que "Gardar borrador" (RF11 de la 003), que crea o actualiza las pruebas, y:
  - si tiene éxito, pasar al paso 2 con la competición que devuelve la respuesta (versión nueva, vías y categorías), de modo que las vías guardadas ya aparecen para asignarles monitor;
  - si se rechaza por los datos, quedarse en el paso 1 mostrando todos los códigos junto al formulario y conservando lo escrito (RF13 de la 003); no se pasa al paso 2;
  - si se rechaza por vista desactualizada o COMPETICION_NO_ENCONTRADA, aplicar RF6 (por ejemplo, con COMPETICION_NO_EN_BORRADOR porque otro organizador abrió la inscripción, se recarga en INSCRIPCION_ABIERTA, en "Parellas"; con COMPETICION_MODIFICADA, se queda en el paso 1 con los datos actuales).
  "Seguinte" guarda siempre, aunque no haya cambios, e incrementa la versión, como cualquier guardado con éxito (RF20 de la 003).
- RF9: Mientras la competición esté en BORRADOR, el paso 2 "Vías e monitores" deberá mostrar el contenido de RF14, "Anterior" al final del contenido (vuelve al paso 1 con los datos guardados, sin enviar nada) y, arriba a la derecha (RF12), el botón "Abrir inscricións". El paso 2 no tiene "Gardar borrador" (D3). Las categorías que usa el paso 2 son las de la competición que tiene el cliente: la que devolvió "Seguinte" o, si se llega por su dirección o al recargar, la que lee al cargar la pantalla. Mientras no haya ninguna, "Abrir inscricións" estará desactivado y el cliente mostrará, junto a él, "Engade polo menos unha categoría para poder abrir as inscricións" (RF3 de la 004; texto final en el catálogo). "Abrir inscricións" hace la operación atómica de RF12 de la 003 con los datos guardados del paso 1 y la versión actual. Si se rechaza por los datos, el cliente deberá volver al paso 1 y mostrar los códigos de campo junto al formulario y los generales (como SIN_CATEGORIAS) debajo de la cabecera (RF12): por ejemplo, si otro organizador eliminó la última categoría después de cargar el paso 2, el cliente vuelve al paso 1 y muestra SIN_CATEGORIAS debajo de la cabecera, con las categorías actuales releídas. Si se rechaza por vista desactualizada, se aplica RF6 (con COMPETICION_MODIFICADA, se queda en el paso 2 con los datos actuales).

### Navegación y botones

- RF10: Cuando el organizador cambie de pestaña o pulse "← Volver" con cambios sin guardar en el formulario de "Datos básicos" (algún valor distinto del guardado; las categorías no cuentan, porque se guardan al momento), el cliente deberá preguntar antes "Tes cambios sen gardar. Saír igualmente?" (texto final en el catálogo): si acepta, cambia descartando los cambios (y los puntos recordados de RF17 de la 004); si no, sigue donde estaba con lo escrito. En el asistente no puede haber cambios sin guardar al pasar de un paso a otro: "Seguinte" guarda (RF8) y el paso 2 no tiene formulario. Solo "Datos básicos" pregunta: lo que esté a medias en las demás pestañas (alta de pareja, alta de monitor, marcas sin confirmar en "Resultados") se pierde sin aviso al cambiar de pestaña, y al volver la pestaña empieza de cero (I8).
- RF11: El cliente deberá ofrecer como únicas formas de volver "← Volver" arriba (a la lista) y "Anterior" en el paso 2 del asistente. No habrá otros botones "Atrás" ni "Cancelar" que dupliquen esas funciones; en particular, desaparecen "Editar competición" y su "Cancelar" (D1, RF13). Los "Cancelar" de los diálogos de confirmación y de los formularios pequeños dentro de una pestaña (por ejemplo, "Cambiar contrasinal" de un monitor o la edición de una pareja) se mantienen.
- RF12: El cliente deberá mostrar el botón de cambio de estado arriba a la derecha, en la línea de "← Volver" (RF1), visible desde cualquier pestaña o paso en que exista (V3):
  - BORRADOR, paso 1: ninguno;
  - BORRADOR, paso 2: "Abrir inscricións" (RF9);
  - INSCRIPCION_ABIERTA: "Empezar competición", en todas las pestañas;
  - EN_CURSO: "Finalizar", en todas las pestañas;
  - FINALIZADA: ninguno.
  Los botones de guardar y del asistente no van arriba, sino al final del formulario o del contenido, sin estar fijos: "Gardar borrador" y "Seguinte" (RF7), "Anterior" (RF9) y "Gardar" (RF13). No hay barra inferior fija.
  "Empezar competición" y "Finalizar" piden confirmación (RF39 de la 001). Si el servidor rechaza "Abrir inscricións", "Empezar" o "Finalizar" con códigos que no son de campo ni de vista desactualizada (los de RF20 de la 001, como PUNTOS_A_CERO_VIA o SIN_PRUEBAS, y SIN_CATEGORIAS), el cliente deberá mostrarlos todos traducidos debajo de la cabecera, encima de las pestañas, sin recargar, y mantenerlos visibles en cualquier pestaña hasta la siguiente acción del organizador (otra pulsación del botón de estado, un cambio de pestaña o de paso, o un guardado); si el rechazo es de vista desactualizada, se aplica RF6. "Empezar competición" se ofrece también mientras se editan los "Datos básicos" (D1): si hay cambios sin guardar al pulsarlo, el cliente pregunta antes "Tes cambios sen gardar. Descartalos e continuar?" (M8b; texto final en el catálogo); si el organizador acepta, descarta los cambios (el formulario vuelve a los datos guardados) y pide la confirmación de "Empezar"; si después cancela esa confirmación, no se envía nada y el formulario se queda con los datos guardados, sin recuperar lo descartado; si no acepta la primera pregunta, sigue en el formulario con lo escrito y no se envía nada. Mientras se envía una acción de estado o un guardado, el botón de estado y los botones de guardar y del asistente están desactivados.

### Pestañas

- RF13: La pestaña "Datos básicos" deberá mostrar:
  - en INSCRIPCION_ABIERTA, directamente el formulario editable (los mismos campos y categorías que el paso 1, con las reglas de RF4, RF14 y RF17 de la 004), sin resumen, sin "Editar competición" y sin "Cancelar" (D1), con "Gardar" al final del formulario, después de las categorías. "Gardar" usa el guardado único de RF11 de la 003; cuando tenga éxito, el cliente seguirá en el formulario con los datos guardados, la versión nueva y el aviso "Gardáronse os cambios"; si se rechaza por los datos, muestra los códigos junto al formulario conservando lo escrito. Para descartar los cambios, el organizador sale de la pestaña o pulsa "← Volver", con la pregunta de RF10; las categorías ya cambiadas no se deshacen. Cada vez que se abre la pestaña, el cliente vuelve a leer la competición, para que el formulario y el selector de modalidad partan de los datos y las inscripciones actuales (como hacía "Editar competición"; RF14 de la 004);
  - en EN_CURSO y FINALIZADA, el aviso de configuración bloqueada y el resumen (RF16 y RF17 de la 003), sin formulario.
  Las reglas de guardado, versión y categorías no cambian (RF11 y RF20 de la 003; 004); la reacción a los rechazos es la de RF6.
- RF14: El paso 2 del asistente y la pestaña "Vías e monitores" deberán mostrar el contenido de RF8 de la 005 en dos columnas en pantallas anchas, que se apilan una debajo de otra en el móvil:
  - izquierda, "Monitores": el alta (Usuario, Nome completo, Contrasinal) y la lista de monitores de la organización con "Cambiar contrasinal" y "Eliminar";
  - derecha, "Asignación de vías": una fila por cada vía guardada con un desplegable con los monitores y "Sen monitor". Solo vías: los bloques no aparecen, porque los registra cada participante. Si la competición tiene 0 vías, un aviso como "Esta competición non ten vías" (texto final en el catálogo).
  Todo se guarda al momento, sin versión (RF5 de la 005). La asignación se puede cambiar en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO (RF6 de la 005) y se muestra en solo lectura en FINALIZADA. El alta, "Cambiar contrasinal" y "Eliminar" están disponibles en todos los estados, también en FINALIZADA (D2; RF8 de la 005 sin cambios). Si una asignación se rechaza con CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA, se aplica RF6: se avisa y se recargan la competición y la lista de vías.
- RF15: La pestaña "Parellas" ("Participantes" en individual) deberá mostrar la lista de la 002 y la 004 (total, buscador, alta, código con "Copiar código", "Enviar por WhatsApp" y "Cambiar código", edición, eliminación, "Restablecer PIN" y, en individual, "Entrou"/"Pendente"), con las mismas reglas por estado: alta y acciones en INSCRIPCION_ABIERTA y EN_CURSO; solo lectura con el aviso de inscripción cerrada en FINALIZADA (RF35 de la 002). Su contenido no cambia (los filtros nuevos y el resumen de camisetas son de la 007). Si una operación se rechaza con INSCRIPCION_CERRADA, se aplica RF6.
- RF16: Mientras la competición esté en EN_CURSO, la pestaña "Resultados" deberá mostrar el contenido de RF32 de la 005 (buscador, ficha del equipo o de la persona y edición de bloques y vías), con las mismas reglas, sin nada de clasificación: ni posiciones, ni totales por equipo, ni textos provisionales (la clasificación es de la spec 009). En FINALIZADA no hay pestaña "Resultados" hasta la 009.

### Interfaz

- RF17: La línea de "← Volver" y el botón de estado, la cabecera, las pestañas y los botones de guardar y del asistente deberán poder usarse en el ordenador y en el móvil (I4), con elementos táctiles de al menos 44 píxeles de alto (memoria 6.5) y sin que ningún elemento tape a otro. En un ancho de 375 píxeles, "← Volver" y el botón de estado siguen en la misma línea si caben; si no, el botón de estado pasa a la línea siguiente, a todo el ancho, debajo de "← Volver", y el aviso de categorías de RF9 debajo de él (V3). Cómo se muestran las pestañas en un móvil estrecho (desplazamiento horizontal, salto de línea u otra solución) lo decide el plan, con la condición de que todas sean visibles o accesibles.
- RF18: Todos los textos nuevos (nombres de los estados en la barra, nombres de las pestañas, "Seguinte: vías e monitores", "Anterior", "Asignación de vías", aviso de 0 vías, aviso de falta de categorías y las dos preguntas de cambios sin guardar) deberán estar en gallego en el catálogo (RF37 de la 001), con las mayúsculas de la norma ("Vías e monitores") y sin "equipo" ni "parella" en individual.

## Casos límite

- El organizador crea "San Granito 2027": llega directamente al paso 1, con la barra de estados en "1 Borrador" resaltado y las pestañas "Datos básicos · Vías e monitores" con "Datos básicos" resaltada; pulsar "Vías e monitores" o "3 En curso" no hace nada, el cursor no cambia y no hay efecto al pasar el ratón; arriba a la derecha no hay botón de estado (RF1, RF2, RF3, RF12).
- Con la competición recién creada (sin pruebas guardadas), escribe a mano la dirección del paso 2: llega al paso 1, sin error (RF4).
- Pone 10 vías y pulsa "Gardar borrador", al final del formulario: se guarda y vuelve a la lista de competiciones; al volver a entrar, llega al paso 1 con las 10 vías guardadas (RF3, RF7).
- Pulsa "Seguinte: vías e monitores" sin haber cambiado nada: se guarda igual, la versión sube y en el paso 2 aparecen las vías 1 a 10, sin bloques, con "Vías e monitores" resaltada y "Abrir inscricións" arriba a la derecha (RF8, RF12, RF14).
- En el paso 1 pone 51 vías y la fecha de ayer y pulsa "Seguinte": recibe a la vez NUMERO_PRUEBAS_EXCEDE_MAXIMO y FECHA_EVENTO_PASADA, sigue en el paso 1 con lo escrito y no se guarda nada (RF8).
- "Proba Bonobo" con 6 bloques y 0 vías: tras "Seguinte", el paso 2 muestra los monitores y el aviso "Esta competición non ten vías"; se puede abrir la inscripción igualmente (RF9, RF14).
- En el paso 2 da de alta a Uxía y le asigna las vías 3 y 4 (se guarda al momento); pulsa "Anterior", al final del paso, baja a 8 vías y pulsa "Seguinte": en el paso 2 ya no están las vías 9 y 10 ni su asignación (RF8, RF9, RF14; RF5 de la 005).
- Otro organizador baja a 8 vías mientras este tiene el paso 2 abierto con 10; al asignar la vía 10 recibe PRUEBA_NO_ENCONTRADA: ve el aviso y la lista se recarga con 8 vías, en el paso 2 (RF6, RF14).
- En el paso 1 cambia los puntos y, sin guardar, pulsa "← Volver": se pregunta "Tes cambios sen gardar. Saír igualmente?" (RF10).
- Recarga la página en el paso 2: sigue en el paso 2, con las categorías leídas al cargar (RF4, RF9).
- Pasa al paso 2 sin categorías: "Abrir inscricións" está desactivado arriba y, junto a él, se ve "Engade polo menos unha categoría para poder abrir as inscricións"; pulsa "Anterior", añade "Mixta", pulsa "Seguinte" y ya puede abrir (RF9).
- Con "Mixta" como única categoría, el organizador está en el paso 2; otro organizador elimina "Mixta"; al pulsar "Abrir inscricións" recibe SIN_CATEGORIAS: vuelve al paso 1, ve el código debajo de la cabecera y la lista de categorías vacía (RF9, RF12).
- En el paso 2, otro organizador ha pulsado "Gardar borrador" después de que este cargase; al pulsar "Abrir inscricións" recibe COMPETICION_MODIFICADA: ve el aviso y se queda en el paso 2 con los datos actuales (RF6, B3).
- Dos organizadores tienen "San Granito 2027" en el paso 1; uno abre la inscripción y el otro pulsa "Seguinte": recibe COMPETICION_NO_EN_BORRADOR, ve el aviso y la competición se recarga en INSCRIPCION_ABIERTA, en "Parellas" (RF6, RF8, B3). Si en lugar de "Seguinte" pulsa "Gardar borrador", el resultado es el mismo: no vuelve a la lista, porque no se guardó (RF7).
- Una fecha del evento guardada que ya es pasada (la competición se aplazó) no impide "Abrir inscricións" desde el paso 2 si no se cambia (RF8 de la 003).
- Tras "Abrir inscricións", el organizador está en "Parellas" con la lista vacía, "Empezar competición" arriba a la derecha, y da de alta "Rocainómanas" (RF5, RF12, RF15).
- "Bloque de iniciación" (individual): tras "Abrir inscricións", el organizador llega a "Participantes", con la lista vacía; al volver a entrar desde la lista, también se abre "Participantes" (RF3, RF5).
- Con un enlace guardado a `competiciones/7/resultados`, lo abre en INSCRIPCION_ABIERTA: llega a "Parellas", sin error. La dirección antigua `competiciones/7/parellas` en BORRADOR lleva al paso 1 (RF4).
- En INSCRIPCION_ABIERTA, en "Datos básicos", el organizador cambia los puntos del 1.º intento y pulsa "Gardar", al final del formulario: sigue en el formulario con "Gardáronse os cambios" (RF13).
- Cambia los puntos otra vez y, sin guardar, pasa a "Parellas": se pregunta "Tes cambios sen gardar. Saír igualmente?"; si acepta, los cambios se descartan; al volver a "Datos básicos" el formulario se vuelve a leer y muestra los puntos guardados (RF10, RF13).
- En "Parellas" escribe "Croq" en el alta y, sin pulsar "Engadir", pasa a "Vías e monitores": no se pregunta nada; al volver a "Parellas", el alta está vacía (RF10).
- Con cambios sin guardar en "Datos básicos", pulsa "Empezar competición": se pregunta "Tes cambios sen gardar. Descartalos e continuar?"; si acepta, el formulario vuelve a los datos guardados y aparece la confirmación de "Empezar"; si cancela esa confirmación, se queda en el formulario con los datos guardados y no se envía nada; si no acepta la primera pregunta, sigue con lo escrito (RF12).
- Desde "Parellas", con los puntos de las vías a 0, pulsa "Empezar competición" y confirma: recibe PUNTOS_A_CERO_VIA, que se muestra debajo de la cabecera, sin salir de "Parellas" ni recargar; pasa a "Vías e monitores" y el mensaje desaparece (RF12).
- Está editando "Datos básicos" mientras otro organizador pulsa "Empezar competición": al pulsar "Gardar" recibe CONFIGURACION_BLOQUEADA, ve el aviso, se descarta lo escrito sin preguntar y la competición se recarga en EN_CURSO, en "Datos básicos" con el resumen, y arriba a la derecha aparece "Finalizar" (RF6, RF12, RF13).
- En INSCRIPCION_ABIERTA, desde "Vías e monitores", pulsa "Empezar competición" arriba a la derecha; mientras se envía, el botón está desactivado; tras confirmar, ve las pestañas de EN_CURSO en "Resultados" (RF5, RF12).
- En EN_CURSO, Marta y Lucía llegan tarde: el organizador pasa a "Parellas", las da de alta y vuelve a "Resultados" (RF15, RF16).
- En EN_CURSO, Uxía se va a mediodía: desde el móvil, en "Vías e monitores" (con las dos columnas apiladas), el organizador pasa las vías 3 y 4 a Brais; los resultados de Uxía conservan su autora (RF14, RF17; RF6 de la 005).
- El organizador está en "Resultados" y otro pulsa "Finalizar": al registrar recibe RESULTADOS_CERRADOS, ve el aviso y la competición se recarga en FINALIZADA, en "Datos básicos" (RF6).
- El organizador está en "Parellas" y otro pulsa "Finalizar": al dar de alta un equipo recibe INSCRIPCION_CERRADA y la competición se recarga en FINALIZADA; sigue en "Parellas", ahora en solo lectura (RF6, RF15).
- El organizador está en "Vías e monitores" y otro pulsa "Finalizar": al asignar una vía recibe CONFIGURACION_BLOQUEADA, ve el aviso y la pestaña se recarga en FINALIZADA, con la asignación en solo lectura (RF6, RF14).
- En FINALIZADA no hay botón de estado arriba ni pestaña "Resultados"; "Vías e monitores" muestra la asignación en solo lectura, pero el organizador puede dar de alta a "anxo", cambiar la contraseña de Uxía y eliminar a Brais si no tiene resultados (RF2, RF12, RF14, RF16; RF4 de la 005).
- En un móvil de 375 px, en EN_CURSO: "← Volver" y "Finalizar" caben en la misma línea; en el paso 2 sin categorías, "Abrir inscricións" pasa a la línea siguiente a todo el ancho, con el aviso de categorías debajo; ningún botón tapa el contenido (RF17).
- En el móvil, en "Vías e monitores", la asignación de vías aparece debajo de los monitores y la última vía se ve y se puede cambiar (RF14, RF17).

## Fuera de alcance

- **Crear parejas antes de abrir la inscripción** (petición 2 de Jorge): descartado. Las parejas siguen creándose solo en INSCRIPCION_ABIERTA y EN_CURSO (RF1 y RF6 de la 002). Si el organizador quiere cargarlas con antelación, abre la inscripción antes.
- **Filtros de "Parellas" y resumen de camisetas** (V4): filtros por categoría (con su número), por equipos completos, con plazas libres o sin nadie apuntado y sin talla, y el resumen de camisetas por talla: spec 007 ("Xestión de parellas").
- Un menú general de la organización para gestionar monitores fuera de las competiciones (mejora futura).
- Pantallas del participante: botón "Editar", indicador de estado y textos de puntuación (spec 008).
- Clasificación en directo y final, posición, pantalla pública, difusión en directo (SSE o *polling*) y desempate (spec 009).
- Panel en directo del organizador (Figura 6), cola virtual, aviso de quenda y registro de cambios (fase 2).
- Cambiar qué se puede configurar en cada estado, la secuencia de estados, el guardado único con versión o cualquier operación del servidor.
- Cambiar el contenido de la lista de parejas, de la gestión de monitores o de "Resultados".
- Volver a un estado anterior o cambiar de estado pulsando la barra de estados; pasar de un paso del asistente a otro pulsando sus pestañas.
- Una barra inferior fija de acciones (descartada en la v2, V3).
- Avisar de lo que está a medias en las pestañas distintas de "Datos básicos" (I8).
- Avisar de cambios sin guardar al salir por vías distintas de "← Volver" y el cambio de pestaña (cerrar o recargar la pestaña del navegador, botón "atrás" del navegador), como en la 003.

## Criterios de aceptación

- Arriba se ven "← Volver" a la izquierda y el botón de estado a la derecha (en la misma línea), la cabecera con nombre, fecha en dd/mm/aaaa y la barra de 4 estados con el actual resaltado; la barra no se puede pulsar (RF1, RF12).
- En BORRADOR se ven las pestañas "Datos básicos · Vías e monitores" solo como indicador: la del paso actual resaltada, la otra atenuada, sin cursor de enlace ni efecto al pasar el ratón, no son botones y pulsarlas no hace nada; en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, las pestañas de RF2 se pueden pulsar, con "Participantes" en individual (RF2).
- Al entrar (también justo después de crear la competición) se abre el paso o pestaña por defecto de cada estado, con "Participantes" en individual; tras "Abrir inscricións", "Empezar competición" y "Finalizar" se abre la de RF5 (RF3, RF5).
- Cada paso y pestaña tiene su dirección; recargar conserva el sitio; una dirección que no existe en el estado actual, o la del paso 2 sin pruebas guardadas, lleva a la de por defecto sin error; la dirección antigua de "Parellas" lleva a la lista en las dos modalidades (RF4).
- Ante una vista desactualizada (incluidos INSCRIPCION_CERRADA en "Parellas", RESULTADOS_CERRADOS en "Resultados" y CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA en la asignación), se avisa, se descarta lo escrito y se recarga: desde una pestaña, en la misma si existe; desde un paso, en el mismo paso si sigue en BORRADOR y en la pestaña por defecto si no; ante COMPETICION_NO_ENCONTRADA se vuelve a la lista (RF6).
- En el paso 1, "Gardar borrador" y "Seguinte" están al final del formulario; "Gardar borrador" guarda y vuelve a la lista; "Seguinte" guarda siempre (también sin cambios, con la versión nueva) y pasa al paso 2 con las vías ya creadas, o se queda en el paso 1 con todos los códigos si hay datos inválidos; en el paso 1 no hay botón de estado (RF7, RF8, RF12).
- En el paso 2, "Anterior" está al final del contenido y vuelve al paso 1 sin enviar nada; "Abrir inscricións" está arriba a la derecha, desactivado sin categorías con el aviso junto a él; no hay "Gardar borrador"; "Abrir inscricións" abre la inscripción con los datos guardados; si se rechaza por los datos, vuelve al paso 1 con los códigos de campo junto al formulario y SIN_CATEGORIAS debajo de la cabecera (RF9).
- Cambiar de pestaña o "← Volver" con cambios sin guardar en "Datos básicos" pregunta "Saír igualmente?"; sin cambios (o con solo cambios de categorías) no pregunta; las demás pestañas no preguntan y empiezan de cero al volver (RF10).
- Solo hay "← Volver" y "Anterior" como botones de volver; no hay "Editar competición" ni su "Cancelar" (RF11).
- No hay barra inferior fija; el botón de estado de cada estado está arriba a la derecha en todas sus pestañas ("Abrir inscricións" solo en el paso 2; ninguno en el paso 1 ni en FINALIZADA); los botones de guardar y del asistente están al final del formulario o del contenido; mientras se envía, están desactivados (RF12).
- "Empezar competición" y "Finalizar" piden confirmación; los rechazos de "Abrir inscricións", "Empezar" y "Finalizar" que no son de campo ni de vista desactualizada se muestran debajo de la cabecera hasta la siguiente acción; con cambios sin guardar, "Empezar" pregunta "Descartalos e continuar?" y, si después se cancela la confirmación, el formulario queda con los datos guardados (RF12).
- En INSCRIPCION_ABIERTA, "Datos básicos" es directamente el formulario, con "Gardar" al final y sin resumen, "Editar competición" ni "Cancelar"; se vuelve a leer la competición al abrir la pestaña; "Gardar" sigue en el formulario con "Gardáronse os cambios"; en EN_CURSO y FINALIZADA, aviso y resumen (RF13).
- "Vías e monitores" va en dos columnas en pantallas anchas y apiladas en el móvil, solo con vías; en FINALIZADA, la asignación está en solo lectura y el alta, "Cambiar contrasinal" y "Eliminar" de monitores siguen disponibles (RF14).
- "Parellas" y "Resultados" muestran el contenido de la 002, la 004 y la 005 con sus reglas por estado; "Resultados" no muestra clasificación (RF15, RF16).
- En un móvil de 375 px, todos los elementos táctiles miden al menos 44 píxeles de alto, ninguno tapa a otro, todas las pestañas son accesibles y "← Volver" y el botón de estado se colocan como dice RF17 (RF17).
- Los textos nuevos están en gallego, con las mayúsculas de la norma, sin "equipo" ni "parella" en individual (RF18).
- El servidor no cambia: sus tests existentes siguen pasando.
- Los tests automáticos del cliente cubren al menos:
  - barra de estados no pulsable y fecha en dd/mm/aaaa;
  - navegación de cada estado: en BORRADOR, pestañas solo visuales (no son botones, la actual con `aria-current`, pulsarlas no navega); en los demás, pestañas pulsables, "Participantes" en individual;
  - paso o pestaña por defecto al entrar, justo después de crear y tras cada cambio de estado, también en individual;
  - dirección propia, recarga en un paso y en una pestaña, redirección de una dirección que no existe en el estado y del paso 2 sin pruebas guardadas;
  - "Gardar borrador" vuelve a la lista; "Seguinte" con éxito (paso 2 con las vías; también sin cambios, enviando el guardado y usando la versión nueva) y con errores de datos (sigue en el paso 1 con lo escrito);
  - paso 2: "Anterior" sin envío, sin "Gardar borrador", "Abrir inscricións" arriba, desactivado con el aviso junto a él sin categorías, con éxito y rechazado por los datos y por SIN_CATEGORIAS (vuelve al paso 1 con el código debajo de la cabecera);
  - RF6 desde el asistente: COMPETICION_MODIFICADA en el paso 2 (se queda en el paso 2) y COMPETICION_NO_EN_BORRADOR en el paso 1 (pestaña por defecto de INSCRIPCION_ABIERTA);
  - RF6 desde las pestañas: CONFIGURACION_BLOQUEADA en "Datos básicos", INSCRIPCION_CERRADA en "Parellas", RESULTADOS_CERRADOS en "Resultados", CONFIGURACION_BLOQUEADA y PRUEBA_NO_ENCONTRADA en la asignación, y COMPETICION_NO_ENCONTRADA;
  - pregunta de cambios sin guardar al cambiar de pestaña y con "← Volver"; las otras pestañas no preguntan y empiezan de cero;
  - "Datos básicos" en INSCRIPCION_ABIERTA: formulario con "Gardar" al final y sin "Cancelar", relectura al abrir la pestaña;
  - botón de estado arriba por estado y paso, y desde distintas pestañas; ninguna barra inferior; botones desactivados mientras se envía; "Empezar competición" con cambios sin guardar ("Descartalos e continuar?", y cancelar después la confirmación deja los datos guardados); códigos de RF20 de la 001 y SIN_CATEGORIAS debajo de la cabecera hasta la siguiente acción;
  - "Vías e monitores" sin bloques, con aviso de 0 vías y, en FINALIZADA, con la asignación en solo lectura y la gestión de monitores disponible;
  - en un ancho de móvil, tamaño mínimo de los elementos táctiles y colocación de "← Volver" y del botón de estado.
