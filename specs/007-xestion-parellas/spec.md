# 007 - Xestión de parellas: filtros da lista e resumo de camisetas

Estado: aprobada

Versión 2 (17/11/2026): cambios tras probar la implementación (T1 a T3) con un boceto de Jorge; ver "Cambios tras probar a implementación (v2)".
Versión 3 (17/11/2026): ajustes tras probar la v2 (T1 a T5); ver "Cambios tras probar a v2 (v3)".

## Contexto

Con la 006 (ya fusionada en `develop`), la lista de parejas está en la pestaña "Parellas" ("Participantes" en individual) de la pantalla de la competición, en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA. Su contenido es el de la 002 y la 004: total, buscador (equipo, persona o código), alta, código con sus acciones, columna de integrantes con las plazas libres ("Lucía · 1 praza libre", "2 prazas libres") y columna de tallas ("M · —").

Al probar la aplicación con los datos del San Granito, Jorge echa en falta dos cosas para gestionar la inscripción sin contar a mano:
1. **Filtrar la lista**: por categoría y por estado de la inscripción (equipos completos, con plazas libres o a los que les falta alguna talla). "Con prazas libres" sirve, por ejemplo, para ver los equipos a los que se mandó el código y no se apuntaron todos (o nadie), y recordárselo por WhatsApp; "Falta algunha talla", para saber a quién pedir la talla antes de encargar las camisetas. Jorge quiere **pocos filtros**, sin ruido en la pantalla.
2. **Saber cuántas camisetas encargar de cada talla**: un resumen con el recuento por talla, en una tabla clara (no un formato tipo "s:10").

Ejemplo del San Granito: 35 equipos (Mixta 15, Feminina 8, Masculina 12); 32 completos, 2 con una plaza libre y 1 sin nadie ("Croquis"); 66 participantes, de los que 5 no indicaron talla. El organizador elige "Estado: Con prazas libres", ve "Croquis" y los otros 2 equipos incompletos y les reenvía el código por WhatsApp; luego pulsa "Camisetas (66)" y ve XS 2, S 10, M 22, L 18, XL 8, XXL 1, Sen talla 5, Total 66; elige "Estado: Falta algunha talla", ve los equipos con alguien sin talla o con plazas sin ocupar y les pide la talla.

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 006):
- La talla es opcional, la elige el participante y solo puede ser XS, S, M, L, XL o XXL (`PARTICIPANTE.talla_camiseta`, VARCHAR(3) NULL con CHECK; spec 002 y memoria 6.8). El organizador puede corregirla al editar a la persona (RF31 de la 002; en individual, RF8 de la 004).
- La lista se puede consultar en cualquier estado; las operaciones solo en INSCRIPCION_ABIERTA y EN_CURSO; en FINALIZADA, solo lectura (RF6 y RF35 de la 002). La pestaña "Parellas" existe en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA (RF2 de la 006).
- La lista refleja la última lectura y no se actualiza en directo (RF7 de la 004).
- Lo que está a medias en una pestaña distinta de "Datos básicos" se pierde sin aviso al cambiar de pestaña, y la pestaña empieza de cero al volver (RF10 de la 006, I8).
- En individual no se habla de equipos, parejas, integrantes ni plazas (RF5 y RF9 de la 004); una inscripción individual "Pendente" no tiene participante y "Entrou" cuando ya lo tiene (RF7 y RF8 de la 004).
- Las categorías son obligatorias para abrir la inscripción (RF1 de la 004), así que en la pestaña siempre hay al menos una. Su orden en la configuración es el de creación.
- Los diálogos de la aplicación usan el elemento `<dialog>` nativo, en gallego (RF39 de la 001; `DialogoConfirmacionComponent`).
- Elementos táctiles de al menos 44 px y uso en el móvil del organizador (memoria 6.5; RF17 de la 006).
- Textos de la interfaz en gallego, desde el catálogo (RF37 y RF38 de la 001).

Tablas afectadas: **ninguna**.

**El servidor no cambia (comprobado en el código).** La respuesta de la lista que ya recibe la pestaña trae todo lo necesario: `personasPorEquipo` (plazas por equipo), las categorías de la competición (id y nombre, en orden de creación, el mismo que en la configuración) y, por cada equipo, su `categoriaId`, su `categoriaNombre` y sus participantes con `tallaCamiseta` (o vacía). Con eso el cliente puede saber si un equipo está completo, tiene plazas libres o le falta alguna talla, y contar camisetas por talla. Todo es un cálculo de presentación sobre la lista ya leída (D1).

### Decisiones tomadas

Jorge aceptó las diez propuestas del planner (17/11/2026). Las marcadas como ~~tachadas~~ quedan sustituidas, del todo o en parte, por la v2 (V1 a V12), la v3 (W1 a W4) o la v4 (X1, X2):
- D1 (servidor): **no cambia**. Todo llega ya en la lista y los filtros y el resumen se calculan en el cliente; con un centenar de participantes el cálculo es inmediato. Descartado: un endpoint de "resumen de camisetas", que solo tendría sentido si la lista se paginase, y no se pagina.
- D2 (orden): además del filtro, la lista se **ordena por categoría**, en el orden de la configuración (Mixta, Feminina, Masculina), y dentro de cada categoría por orden de alta, sin cabeceras de grupo (RF7). Descartado: dejar solo el orden de alta, en el que un equipo de Feminina dado de alta al final sale entre los de Masculina.
- D3 (individual): con una persona por inscripción, el estado ofrece **"Entrou · Pendente"**, con los textos de la columna Estado (RF7 de la 004), y el resumen cuenta solo a quien entró (RF3, RF9). Ejemplo: "Bloque de iniciación", 12 inscritas y 9 entraron: "Entrou" muestra 9 y "Pendente" 3. ~~Lo de que "Sen talla" solo afecta a quien entró~~ queda sustituido por V4: "Falta algunha talla" incluye también a las pendientes.
- D4 (conservación): los filtros **se conservan mientras se está en la pestaña** (operaciones y relecturas de la lista) y **empiezan de cero** al cambiar de pestaña, al salir de la competición y al recargar, como el resto de la pestaña (RF10 de la 006). No van en la dirección (RF6). Descartado: guardarlos en la dirección.
- D5 (alcance del resumen): el resumen **no respeta los filtros ni el buscador**: siempre cuenta a todos los participantes de la competición, porque sirve para encargar el total (RF10). Que respete el filtro de categoría queda como posible mejora (Fuera de alcance).
- ~~D6~~ (plazas libres; sustituida en parte por X2): la tabla cuenta solo participantes (se mantiene). ~~Debajo, "Ademais, quedan 4 prazas sen ocupar." (en individual, "Ademais, hai 3 inscricións pendentes.")~~: la línea desaparece (X2). Las plazas libres se ven con "Estado: Con prazas libres" o "Falta algunha talla".
- ~~D7~~ (estados del resumen; sustituida en parte por V5): el resumen se ve en **INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA** (se mantiene). Lo de una tarjeta plegable que empieza plegada queda sustituido por el botón "Camisetas" con ventana modal (V5).
- ~~D8~~ (recuentos; sustituida en parte por W4 y X1): ~~las categorías llevan número~~ (W4: sin números). Se mantiene que el estado no lleva número y que, con algún filtro o búsqueda activa, el contador dice cuántos se muestran; desde la v4 va en la cabecera de la primera columna: "Equipos (1 de 35)" (individual: "Participantes (3 de 12)") (RF5, X1).
- ~~D9~~ (forma de los filtros; sustituida por V2, V3 y V6): filas de botones de categoría y de estado, y "Sen talla" como botón aparte. Se mantiene que "Quitar filtros" aparece solo con algún filtro o búsqueda activa y que, con una sola categoría, no hay filtro de categoría.
- ~~D10~~ (tabla del resumen; sustituida en parte por V5): se mantiene la tabla horizontal en pantallas anchas y vertical por debajo de 600 px; la fila de números se llama "Participantes" (no "Camisetas") y la tabla va dentro de la ventana modal.

Decisiones de Jorge tras la revisión QA:
- D11 (buscador en las relecturas): el texto del buscador **también se conserva** en las relecturas por vista desactualizada que dejan al organizador en la pestaña, igual que los filtros (RF6). Matiza RF6 de la 006 ("descartar lo escrito sin preguntar"), ver "Requisitos de specs anteriores que cambian".
- D12 (mensaje sin resultados): **un único mensaje** para cualquier combinación de búsqueda y filtros sin coincidencias: "Ningún equipo coincide coa busca nin cos filtros." (individual: "Ningunha persoa coincide coa busca nin cos filtros."). Sustituye a los mensajes de sin resultados de la búsqueda de la 002 y la 004 (RF5).
- D13 (edición en línea y filtros): cambiar cualquier filtro **cierra sin guardar la edición en línea abierta** (de un equipo o de una persona), como al cambiar de pestaña. Si al guardar la edición de un equipo o de una persona el equipo deja de cumplir los filtros (por ejemplo, se le cambia la categoría con otra categoría filtrada, o se le pone la última talla que faltaba con "Falta algunha talla"), desaparece de la lista, como un equipo recién creado que no los cumple, y el cliente avisa con "Gardouse. O equipo xa non se ve cos filtros actuais." (individual: "Gardouse. A persoa xa non se ve cos filtros actuais.") para que no parezca que se ha perdido (RF6).
- D14 (nombre único): "**Sen talla**" en la columna de la tabla del resumen (no "Sen indicar"). ~~En el filtro~~: el filtro "Sen talla" desaparece (V4). La columna de tallas de la lista mantiene "—" (RF5 de la 002), porque allí marca tanto a la persona sin talla como la plaza libre y debe ser corta (confirmado por Jorge).

### Cambios tras probar a implementación (v2)

Jorge probó la implementación de la v1 (T1 a T3 en la rama `feature/007-xestion-parellas`, sin fusionar) y dibujó su propio boceto. Decisiones (17/11/2026):

- **V1. Orden vertical de la pestaña.** De arriba abajo: el alta ("Novo equipo"; en FINALIZADA, el aviso de inscripción cerrada) con su aviso de creado, la **fila de herramientas** y la lista. Sustituye al orden de la v1 (cabecera y buscador, filtros, tarjeta, alta, lista) (RF1). El contador va en la cabecera de la primera columna de la tabla (X1).
- ~~**V2. Fila de herramientas**~~ (sustituida en parte por W1): una sola fila con el contador, "Categoría:", "Estado:" y, a la derecha, "Camisetas" y el buscador. ~~El contador va en la fila~~ y ~~su formato "Equipos: 5", "12 participantes · 9 entraron"~~ (sustituidos por X1: cabecera de la primera columna, "Equipos (5)", "Participantes (12)"). Se mantiene que "Quitar filtros" aparece en la fila solo con algún filtro o búsqueda activa (RF1, RF5).
- ~~**V3. Desplegables**~~ (sustituida en parte por W2 y W4): se mantienen los `<select>` de selección única con su etiqueta visible y que "Categoría:" no se muestra si solo hay una categoría. ~~Los números de las categorías~~ (W4) y ~~"Sen ninguén apuntado"~~ (W2) desaparecen. Parejas: "Todos · Completos · Con prazas libres · Falta algunha talla"; individual: "Todos · Entrou · Pendente · Falta algunha talla" (RF2, RF3).
- **V4. "Falta algunha talla" sustituye al filtro "Sen talla".** Es una opción más de "Estado:", así que no se combina con las demás opciones de estado. Muestra los equipos a los que les falta alguna talla para encargar camisetas: los que tienen algún participante sin talla **o** alguna plaza libre (una plaza sin ocupar tampoco tiene talla), incluidos los equipos vacíos. En individual, las pendientes y las que entraron sin talla. Ejemplo del boceto: "iolas" (2 plazas libres) y "charlys" (Carlos sin talla y 1 plaza libre) (RF4).
- ~~**V5. "Camisetas" abre una ventana modal**~~ (sustituida en parte por W3): se mantiene el `<dialog>` modal con el título "Resumo de camisetas", la tabla horizontal (Talla | XS | S | M | L | XL | XXL | Sen talla | Total, fila "Participantes", Total en negrita), vertical por debajo de 600 px, "Pechar" abajo a la derecha y el cierre con Escape. ~~El botón X~~ desaparece (W3) y ~~la línea "Ademais, quedan N prazas sen ocupar."~~ también (X2). El resumen sigue sin aplicar filtros (D5) y refleja la última lectura (RF8 a RF10).
- ~~**V6. Móvil (375 px), tres líneas con el contador**~~ (sustituida por W1): reparto nuevo, sin el contador (RF11).
- **V7. Se mantiene** todo lo demás de D1 a D14: el orden por categoría, la conservación de filtros y búsqueda en las relecturas, el cierre de la edición al cambiar un filtro, el aviso "Gardouse…" (que también cubre "Falta algunha talla"), el mensaje único sin resultados y el "—" en la columna.
- **V8. Número del botón** (aceptada por Jorge, según su boceto): el botón lleva **el total de participantes**, el mismo número que el Total de la tabla: "Camisetas (66)". No depende de los filtros (D5). Descartados: sin número, o el número de tallas que faltan.
- **V9. Textos del estado en masculino**, como en el boceto: "Completos" (no "Completas"), porque se refiere a equipos; "Todos" como opción por defecto.
- ~~**V10. "Quitar filtros"**~~ (sustituida en parte por W1): en el ordenador, justo después de los desplegables (se mantiene). ~~En el móvil, junto al contador~~: el contador sale de la fila; su sitio en el móvil lo fija W1.
- ~~**V11. Fila con 0 equipos**~~ (sustituida en parte por W1): con 0 equipos la fila muestra "Camisetas (0)" (que abre la tabla a ceros) y el buscador, sin los desplegables; ~~el contador en la fila~~: con 0 equipos no hay tabla ni contador, solo el mensaje de lista vacía (X1; RF1, RF5, RF8).
- **V12. "Cambiar código" buscando por el código antiguo** (decidido por Jorge al revisar el plan de la v1): si el organizador busca por el código de un equipo y pulsa "Cambiar código", el equipo deja de coincidir con la búsqueda y desaparece de la lista **sin aviso**. El aviso "Gardouse…" es solo para la edición de un equipo o de una persona (D13, RF6).

### Cambios tras probar a v2 (v3)

Jorge probó la v2 (T1 a T5 y sus correcciones) y decidió y aprobó estos ajustes (17/11/2026):

- **W1. El contador sale de la fila de herramientas.** ~~Va justo encima de la tabla, a la izquierda, como título de la lista ("Equipos: 5" / "Equipos: 2 de 5"; con 0 equipos, "Equipos: 0" encima del mensaje de lista vacía)~~ (sustituido por X1: va en la cabecera de la primera columna). La fila queda, de izquierda a derecha: "Categoría:", "Estado:", "Quitar filtros" (si hay filtros o búsqueda), "Camisetas" y el buscador. En el móvil, **dos líneas, y una tercera solo con filtros** (reparto técnico; corregido tras la validación porque, con "Camisetas" en la primera línea, los desplegables quedaban de unos 67 px y no se leían):
  - primera línea: "Categoría:" y "Estado:", con la etiqueta encima de cada desplegable y los dos a partes iguales, a todo el ancho;
  - segunda línea: el buscador, que ocupa el resto del ancho, y "Camisetas" a su derecha;
  - tercera línea, solo si hay filtros o búsqueda: "Quitar filtros", a la derecha.
  Con una sola categoría, "Estado:" ocupa el sitio de los dos (RF1, RF5, RF11).
- **W2. "Con prazas libres" incluye los equipos vacíos** y "Sen ninguén apuntado" desaparece. "Con prazas libres" es cualquier equipo que no está completo. "Estado:" en parejas: "Todos · Completos · Con prazas libres · Falta algunha talla". En individual no cambia: "Todos · Entrou · Pendente · Falta algunha talla" (RF3).
- **W3. Botón "Camisetas" como botón principal y ventana sin X.** "Camisetas (N)" tiene el mismo formato que "Crear equipo" (botón principal relleno). En la ventana se quita la X: solo queda "Pechar" abajo. Escape sigue cerrando y el foco vuelve al botón (RF8).
- **W4. "Categoría:" sin números**: "Todas · Mixta · Feminina · Masculina" (RF2).

### Ajustes tras probar a v3 (v4)

Jorge decidió y aprobó estos dos cambios (17/11/2026). Mandan sobre W1, RF5 y RF9 donde choquen:

- **X1. El contador pasa a la cabecera de la primera columna de la tabla.** Sustituye a la línea "Equipos: N" de encima de la tabla (W1), que desaparece. En parejas, la cabecera "Equipo" pasa a "Equipos (5)" sin filtros ni búsqueda, y a "Equipos (2 de 5)" con filtros o búsqueda. En individual, "Participantes (12)" y "Participantes (3 de 12)"; se deja de mostrar "· N entraron" (para saberlo se elige "Entrou" en Estado). Con 0 equipos no hay tabla: solo sale el mensaje de lista vacía, sin contador. Sin coincidencias, la cabecera dice "(0 de 5)" encima del mensaje único (RF5).
- **X2. La ventana de camisetas no lleva la línea de plazas.** Se quitan "Ademais, quedan N prazas sen ocupar." y "Ademais, hai N inscricións pendentes." (RF9, D6): la ventana tiene solo el título, la tabla y "Pechar".

## Requisitos funcionales (EARS)

### Fila de herramientas y filtros

- RF1: Mientras el organizador esté en la pestaña "Parellas" ("Participantes" en individual), en INSCRIPCION_ABIERTA, EN_CURSO o FINALIZADA, el cliente deberá mostrar, de arriba abajo (V1, W1):
  - el alta ("Novo equipo") y su aviso de creado (en FINALIZADA, en su lugar, el aviso de inscripción cerrada);
  - la fila de herramientas, de izquierda a derecha: el desplegable "Categoría:" (RF2), el desplegable "Estado:" (RF3), "Quitar filtros" cuando corresponda (RF5), el botón "Camisetas" (RF8) y el buscador (RF5 de la 002). Con 0 equipos, la fila muestra solo "Camisetas" y el buscador, sin los desplegables (V11);
  - la lista, con el contador en la cabecera de su primera columna (RF5, X1); con 0 equipos, solo el mensaje de lista vacía, sin tabla ni contador.
  Los dos desplegables y el buscador se combinan: un equipo se muestra solo si cumple los tres. Los filtros no envían nada al servidor. Cuando la fila no cabe en el ancho disponible, se reparte en líneas sin desplazamiento horizontal de la página (RF11).
- RF2: El cliente deberá ofrecer el desplegable "Categoría:", de selección única y con una opción siempre elegida: "Todas" (por defecto) y una opción por cada categoría de la competición, en el orden de la configuración (el de creación), sin números: "Todas · Mixta · Feminina · Masculina" (W4). El filtro identifica la categoría por su id, no por su nombre: si se renombra, sigue filtrando la misma. Si la competición tiene una sola categoría, el desplegable no se muestra.
- RF3: El cliente deberá ofrecer el desplegable "Estado:", de selección única y sin números, con "Todos" por defecto (sin filtrar) y, en parejas, estas opciones (W2):
  - "Completos": equipos con tantos participantes como `personas_por_equipo`;
  - "Con prazas libres": cualquier equipo que no está completo, también los que no tienen a nadie;
  - "Falta algunha talla" (RF4).
  Cada equipo cumple exactamente una de las dos primeras. En individual, las opciones serán "Todos", "Entrou" (la inscripción tiene su persona), "Pendente" (aún no), con los textos de la columna Estado (RF7 de la 004), y "Falta algunha talla"; "Con prazas libres" nunca aparece en individual (D3, V9).
- RF4: Cuando el organizador elija "Estado: Falta algunha talla", el cliente deberá mostrar solo los equipos a los que les falta alguna talla para encargar camisetas: los que tienen algún participante sin talla o alguna plaza libre, incluidos los que no tienen a nadie. En individual, las inscripciones pendientes y las de quien entró sin talla (V4). Es una opción del mismo desplegable, así que no se combina con las demás opciones de estado; sí con la categoría y con el buscador.
- RF5: El cliente deberá mostrar el contador en la cabecera de la primera columna de la tabla (X1), en lugar de "Equipo" o "Nome": sin filtros ni búsqueda, "Equipos (35)" (en individual, "Participantes (12)", sin "· N entraron"); mientras haya una categoría distinta de "Todas", un estado distinto de "Todos" o texto en el buscador, cuántos se muestran de cuántos hay: "Equipos (2 de 35)", "Equipos (1 de 1)" (en individual, "Participantes (3 de 12)", "Participantes (1 de 1)"). En ese caso, el cliente mostrará también en la fila "Quitar filtros", que vuelve a "Todas" y "Todos" y vacía el buscador. Si hay equipos pero ninguno cumple la búsqueda y los filtros, el cliente deberá mostrar la cabecera con "(0 de N)" ("Equipos (0 de 35)") y, debajo, un único mensaje, también cuando solo hay búsqueda: "Ningún equipo coincide coa busca nin cos filtros." (en individual, "Ningunha persoa coincide coa busca nin cos filtros."; texto final en el catálogo) (D12). Si la competición no tiene ningún equipo, no hay tabla ni contador: solo el mensaje de lista vacía de siempre ("Aínda non hai ningún equipo.").
- RF6: El cliente deberá conservar los filtros elegidos y el texto del buscador mientras el organizador siga en la pestaña, también cuando la lista se actualice por una operación (alta, edición, eliminación, "Cambiar código", "Restablecer PIN") o se vuelva a leer (cambio de estado, cambio de categorías, vista desactualizada de RF6 de la 006 que deja al organizador en la misma pestaña) (D4, D11). Los filtros se aplican siempre sobre la lista actual: si una operación hace que un equipo deje de cumplirlos (por ejemplo, se le cambia la categoría con otra categoría elegida, o se le pone la última talla que le faltaba con "Falta algunha talla"), desaparece de la lista; si fue al guardar la edición de un equipo o de una persona, el cliente deberá mostrar, en el sitio del aviso de creado, "Gardouse. O equipo xa non se ve cos filtros actuais." (individual: "Gardouse. A persoa xa non se ve cos filtros actuais."; texto final en el catálogo), que desaparece con la siguiente acción del organizador en la pestaña (otra operación o un cambio de filtro o de búsqueda); un equipo recién creado que no cumpla los filtros no se muestra en la lista, pero sí el aviso de creado con su código y sus acciones (RF8 de la 002) (D13). "Cambiar código" no muestra ese aviso aunque el equipo deje de coincidir con la búsqueda (V12). Cuando el organizador cambie cualquiera de los dos desplegables o pulse "Quitar filtros", el cliente deberá cerrar sin guardar la edición en línea que esté abierta, de un equipo o de una persona (D13). Si la categoría elegida deja de existir, el desplegable vuelve a "Todas"; solo puede ocurrir en una relectura, cuando otro organizador elimina una categoría sin equipos (el propio organizador solo cambia categorías desde "Datos básicos", y al volver la pestaña empieza de cero). Al cambiar de pestaña, al salir de la competición o al recargar la página, los filtros y el buscador empiezan de cero, y no se guardan en la dirección (D4; RF10 de la 006).
- RF7: El cliente deberá mostrar la lista ordenada por categoría, en el orden de la configuración (el de creación), y dentro de cada categoría en el orden de alta, sin cabeceras de grupo (D2). El orden no depende de los filtros: con una categoría elegida, sus equipos salen en orden de alta. Cuando se guarde un cambio de categoría de un equipo, el cliente deberá recolocarlo en su nueva categoría en ese momento, sin esperar a una relectura.

### Resumen de camisetas

- RF8: Mientras el organizador esté en la pestaña "Parellas" ("Participantes"), en INSCRIPCION_ABIERTA, EN_CURSO o FINALIZADA (D7), el cliente deberá mostrar en la fila de herramientas el botón "Camisetas" con el total de participantes ("Camisetas (66)"; V8), también con 0 equipos ("Camisetas (0)"), con el mismo formato que "Crear equipo" (botón principal relleno; W3). Cuando el organizador lo pulse, el cliente deberá abrir una ventana modal (`<dialog>`, como las confirmaciones) con el título "Resumo de camisetas", la tabla de RF9 y, abajo a la derecha, el botón "Pechar", sin botón X (W3). La ventana se cierra con "Pechar" o con la tecla Escape, y al cerrarse el foco vuelve al botón "Camisetas". Mientras está abierta no se puede usar la lista de debajo. Abrirla y cerrarla no envía nada al servidor ni cambia los filtros.
- RF9: La ventana deberá mostrar una tabla con todas las tallas en este orden: XS, S, M, L, XL, XXL, "Sen talla" y "Total", con el número de participantes de cada una (0 si no hay ninguno; nunca se omite una talla). En pantallas de 600 px o más, en horizontal: una fila de cabecera "Talla | XS | S | M | L | XL | XXL | Sen talla | Total" y una fila "Participantes" con los números; por debajo de 600 px, en vertical: "Talla | Participantes", una fila por talla (D10, V5). El Total, en negrita. "Sen talla" cuenta a los participantes sin talla (D14); "Total" es la suma de todas las columnas y coincide con el número del botón. La ventana no muestra ninguna línea sobre plazas sin ocupar ni inscripciones pendientes: solo el título, la tabla y "Pechar" (X2). En individual, la tabla cuenta solo a quien entró (D3).
- RF10: El cliente deberá calcular el resumen con todos los participantes de la lista, sin tener en cuenta el buscador ni los filtros (D5). El resumen refleja la última lectura de la lista, como el resto de la pestaña, y no se actualiza en directo (RF7 de la 004): cambia cuando la lista cambia en el cliente (alta o eliminación de personas, cambio de talla hecho por el organizador, relectura). Una talla que un participante elige desde su móvil aparece en la siguiente lectura. Los participantes cuentan aunque estén en un equipo con plazas libres.

### Interfaz

- RF11: La fila de herramientas y la ventana de camisetas deberán poder usarse en el ordenador y en un móvil de 375 px, con elementos táctiles de al menos 44 px de alto (desplegables, botones, buscador y "Quitar filtros") y sin desplazamiento horizontal de la página. En 375 px la fila va en dos líneas, y una tercera solo con filtros o búsqueda (W1):
  - primera: "Categoría:" y "Estado:", con la etiqueta encima de cada desplegable y los dos a partes iguales, a todo el ancho (con una sola categoría, "Estado:" ocupa el sitio de los dos);
  - segunda: el buscador ocupando el resto del ancho y "Camisetas" a su derecha;
  - tercera, solo si hay filtros o búsqueda: "Quitar filtros", a la derecha.
  Los desplegables tienen su etiqueta visible asociada ("Categoría:", "Estado:"). La ventana cabe en la pantalla del móvil, con la tabla vertical, y su contenido se desplaza si no cabe en alto.
- RF12: Todos los textos nuevos (etiquetas y opciones de los desplegables, "Quitar filtros", el contador de la cabecera "Equipos (N)" / "Equipos (X de Y)" y "Participantes (N)" / "Participantes (X de Y)", el mensaje sin coincidencias, el aviso "Gardouse…" de RF6, el botón "Camisetas (N)", "Resumo de camisetas", "Talla", "Participantes", "Sen talla", "Total" y "Pechar") deberán estar en gallego en el catálogo (RF37 de la 001). En individual no aparecerán "equipo", "parella", "integrantes" ni "praza(s)" (RF9 de la 004): no hay "Con prazas libres".

## Casos límite

- San Granito, sin filtros: debajo del alta, la fila con "Categoría: Todas", "Estado: Todos", "Camisetas (66)" y el buscador; la primera columna de la tabla se titula "Equipos (35)"; la lista sale con los 15 de Mixta, luego los 8 de Feminina y los 12 de Masculina, cada grupo en orden de alta (RF1, RF5, RF7, RF8).
- El desplegable "Categoría:" ofrece "Todas · Mixta · Feminina · Masculina", sin números (RF2).
- Elige "Categoría: Feminina": se ven 8 equipos, la cabecera de la primera columna dice "Equipos (8 de 35)" y aparece "Quitar filtros" en la fila (RF2, RF5).
- Con "Feminina", elige "Estado: Con prazas libres": si todos los de Feminina están completos, no se ve ninguno y, debajo de la cabecera "Equipos (0 de 35)", aparece "Ningún equipo coincide coa busca nin cos filtros."; pulsa "Quitar filtros" y vuelven los 35, con "Todas" y "Todos" (RF1, RF5).
- Sin filtros, busca "zzz": "Equipos (0 de 35)" y el mismo mensaje (RF5).
- Elige "Estado: Con prazas libres": ve los 3 equipos incompletos, "Croquis" (con "2 prazas libres" en la columna de integrantes) y los 2 con una persona, y pulsa "Enviar por WhatsApp" desde la fila de "Croquis"; vuelve a "Todos" eligiéndolo en el desplegable (RF3, W2; RF8 de la 002).
- "Completos" muestra los 32; "Con prazas libres", los otros 3; entre las dos suman los 35 (RF3).
- El desplegable "Estado:" de parejas no ofrece "Sen ninguén apuntado" (W2).
- Boceto de Jorge, 5 equipos: "iolas" (sin nadie, 2 plazas libres), "charlys" (Carlos sin talla y 1 plaza libre) y tres completos con todas las tallas. "Estado: Falta algunha talla" muestra "iolas" y "charlys"; "Con prazas libres" muestra también los dos (RF3, RF4).
- Con "Falta algunha talla", edita a Carlos y le pone la talla L: "charlys" sigue en la lista, porque le queda una plaza libre, y no sale ningún aviso. En un equipo completo con una sola persona sin talla, ponerle la talla lo hace desaparecer con "Gardouse. O equipo xa non se ve cos filtros actuais." (RF4, RF6).
- San Granito: con "Falta algunha talla" salen "Croquis", los 2 equipos con una plaza libre y los completos con alguien sin talla. Edita a Lucía (equipo completo, su compañera con talla) y le pone la talla M: su equipo desaparece con el aviso "Gardouse…", y el resumen pasa a M 23 y Sen talla 4 (RF4, RF6, RF10).
- Con "Masculina", da de alta "Os Rapeis" en Mixta: no aparece en la lista, pero sí el aviso "Creado «Os Rapeis» · K7M-4XQ" (debajo del alta) con "Copiar código" y WhatsApp; la cabecera pasa a "Equipos (12 de 36)" (RF5, RF6).
- Con "Mixta", edita "Rocainómanas" y le cambia la categoría a Feminina: al guardar, desaparece de la lista con el aviso "Gardouse. O equipo xa non se ve cos filtros actuais."; la cabecera pasa de "Equipos (15 de 35)" a "Equipos (14 de 35)". Al elegir "Todas", el aviso desaparece y "Rocainómanas" está en Feminina (RF5, RF6).
- "Bloque de iniciación" (individual) con "Masculina": edita a Antón y lo pasa a Feminina; desaparece con "Gardouse. A persoa xa non se ve cos filtros actuais." (RF6).
- Sin filtros, cambia "Rocainómanas" de Mixta a Feminina: al guardar, pasa al instante al grupo de Feminina, en su posición por orden de alta (RF7).
- Tiene abierta la edición de "Rocainómanas" y cambia "Estado:" a "Falta algunha talla": la edición se cierra sin guardar (RF6).
- Con "Feminina", escribe "Marta" en el buscador: solo salen los equipos de Feminina con una "Marta"; la cabecera dice "Equipos (1 de 35)" (RF1, RF5).
- Con "Falta algunha talla", pasa a "Resultados" y vuelve: los desplegables y el buscador empiezan de cero (RF6).
- Con la competición en EN_CURSO, "Mixta" elegida y "Marta" en el buscador, otro organizador pulsa "Finalizar" y este da de alta un equipo: recibe INSCRIPCION_CERRADA, la pestaña se recarga en FINALIZADA, en solo lectura (el alta pasa a ser el aviso de inscripción cerrada), y "Mixta" y "Marta" siguen ahí (RF1, RF6; RF6 de la 006).
- Con "Feminina", otro organizador la renombra a "Feminina absoluta"; tras una relectura, el desplegable dice "Feminina absoluta" y sigue elegida (RF2).
- Con "Feminina" elegida, que tiene 0 equipos, otro organizador la elimina; tras una relectura, el desplegable vuelve a "Todas" (RF6).
- Recarga la página con filtros: la pestaña empieza sin filtros ni búsqueda (RF6).
- Pulsa "Camisetas (66)" (botón relleno, como "Crear equipo"): se abre "Resumo de camisetas", sin X, con la fila "Participantes": XS 2, S 10, M 22, L 18, XL 8, XXL 1, Sen talla 5, **Total 66**, sin ninguna línea sobre las 4 plazas sin ocupar, y "Pechar" abajo a la derecha; pulsa Escape y el foco vuelve a "Camisetas" (RF8, RF9).
- Con "Feminina", el botón sigue diciendo "Camisetas (66)" y la ventana cuenta los 66 (RF10).
- Edita la talla de una persona y vuelve a abrir "Camisetas": los números ya están actualizados (RF10).
- Un participante elige su talla desde el móvil mientras el organizador tiene la pestaña abierta: el resumen no cambia hasta la siguiente lectura de la lista (RF10).
- Recién abierta la inscripción, sin equipos: la fila muestra "Camisetas (0)" y el buscador, sin desplegables; debajo, sin tabla ni contador, solo "Aínda non hai ningún equipo."; la ventana muestra todas las tallas a 0 y Total 0 (RF1, RF5, RF8, RF9).
- Un solo equipo, buscado por su código: "Equipos (1 de 1)" (RF5).
- Busca "K7M-4XQ" y pulsa "Cambiar código" en "Rocainómanas": el equipo deja de coincidir con la búsqueda y desaparece de la lista, sin aviso "Gardouse…"; buscando "Rocainómanas" aparece con su código nuevo (RF6, V12).
- Nadie pidió XS: la columna XS aparece con 0 (RF9).
- Una competición con una sola categoría ("Única"): no hay desplegable de categoría; sí el de estado, que en el móvil ocupa el sitio de los dos (RF2, RF11).
- "Bloque de iniciación" (individual, 12 inscritas, 9 entraron, 2 de ellas sin talla): la primera columna se titula "Participantes (12)", sin "· 9 entraron"; "Estado:" ofrece "Todos · Entrou · Pendente · Falta algunha talla"; "Entrou" muestra 9 y la cabecera "Participantes (9 de 12)"; "Pendente" muestra las 3 pendientes y "Participantes (3 de 12)"; "Falta algunha talla" muestra 5 (las 3 pendientes y las 2 sin talla); "Camisetas (9)" y, en la ventana, solo la tabla, sin línea de pendientes (RF3, RF4, RF5, RF9).
- En FINALIZADA: arriba, el aviso de inscripción cerrada; los desplegables, el buscador, "Camisetas" y el contador de la cabecera funcionan igual, sobre la lista en solo lectura (RF1, RF8).
- En un móvil de 375 px: en la primera línea, "Categoría:" y "Estado:" (con la etiqueta encima) a todo el ancho; en la segunda, el buscador y "Camisetas" a su derecha; con un filtro elegido, "Quitar filtros" en una tercera línea, a la derecha; el contador, en la cabecera de la primera columna; la ventana de camisetas muestra la tabla en vertical; nada desborda la página (RF11).

## Fuera de alcance

- Cambios en el servidor, en el modelo de datos o en las reglas de la talla (sigue siendo opcional y la elige el participante).
- Actualizar la lista o el resumen en directo (siguen la última lectura, RF7 de la 004).
- Filtros por pago, por otros datos o guardados entre sesiones; filtros en la dirección (D4).
- Distinguir en el filtro los equipos sin nadie de los que tienen alguien (la opción "Sen ninguén apuntado" desaparece en la v3, W2; se ven en "Con prazas libres" con "2 prazas libres" en la columna de integrantes).
- Números por categoría en el desplegable (W4).
- Combinar varias opciones de estado a la vez (por ejemplo, "Completos" y "Falta algunha talla"): el estado es de selección única (V4).
- Resumen de camisetas por categoría o que respete los filtros (D5, posible mejora).
- Exportar o imprimir la lista o el resumen (CSV, PDF).
- Enviar recordatorios en bloque por WhatsApp a todos los equipos con plazas libres o a los que les falta alguna talla: se sigue enviando equipo a equipo con "Enviar por WhatsApp" (RF8 de la 002).
- Que el participante reciba avisos para completar su talla.
- Cambiar las columnas o las acciones de la lista (002, 004), incluido el "—" de la columna de tallas (D14), o la navegación (006).

## Criterios de aceptación

- En "Parellas", en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, el orden es: alta (o aviso de inscripción cerrada), fila de herramientas y lista, con el contador en la cabecera de su primera columna (RF1).
- La fila tiene, de izquierda a derecha, "Categoría:", "Estado:", "Quitar filtros" (solo con filtros o búsqueda), "Camisetas (N)" y el buscador, sin el contador; con 0 equipos, solo "Camisetas" y el buscador; los desplegables y el buscador se combinan y no hacen ninguna petición al servidor (RF1).
- "Categoría:" es un `<select>` con etiqueta, "Todas" por defecto y las categorías en orden de creación, sin números; filtra por id, también tras un renombrado; con una sola categoría no se muestra (RF2).
- "Estado:" es un `<select>` con etiqueta y "Todos" por defecto; en parejas, "Completos", "Con prazas libres" (todo equipo no completo, también vacío; cada equipo cumple exactamente una de las dos) y "Falta algunha talla", sin "Sen ninguén apuntado"; en individual, "Entrou", "Pendente" y "Falta algunha talla"; sin números (RF3).
- "Falta algunha talla" muestra los equipos con alguien sin talla o con alguna plaza libre (también los vacíos) y, en individual, las pendientes y las que entraron sin talla (RF4).
- El contador va en la cabecera de la primera columna: "Equipos (N)" o "Equipos (X de Y)" con filtros o búsqueda (en individual, "Participantes (N)" / "Participantes (X de Y)", sin "entraron"); "Quitar filtros" vuelve a "Todas", "Todos" y el buscador vacío; si no hay coincidencias, la cabecera "(0 de N)" y el mensaje único "Ningún equipo coincide coa busca nin cos filtros." (o el de individual); con 0 equipos, sin tabla ni contador, solo el mensaje de lista vacía (RF5).
- Los filtros y el buscador se mantienen tras operaciones y relecturas en la pestaña, también por vista desactualizada, y empiezan de cero al cambiar de pestaña o recargar; un equipo que deja de cumplir los filtros al editarlo (el equipo o una persona, también con "Falta algunha talla") desaparece con el aviso "Gardouse. O equipo xa non se ve cos filtros actuais." (o el de individual), que se va con la siguiente acción, y uno recién creado que no los cumple no sale en la lista pero sí en el aviso de creado; "Cambiar código" no muestra el aviso; cambiar un desplegable o pulsar "Quitar filtros" cierra la edición en línea abierta; si la categoría elegida desaparece, se vuelve a "Todas" (RF6).
- La lista sale ordenada por categoría (orden de creación) y, dentro, por orden de alta; un cambio de categoría recoloca al equipo al guardar (RF7).
- "Camisetas (N)" muestra el total de participantes, con el formato de botón principal de "Crear equipo", y abre un `<dialog>` modal "Resumo de camisetas" sin X y con "Pechar" abajo, que se cierra también con Escape y devuelve el foco al botón; no envía nada al servidor ni cambia los filtros (RF8).
- La ventana muestra XS, S, M, L, XL, XXL, "Sen talla" y "Total" en ese orden, con 0 donde no hay nadie y el Total en negrita: en horizontal con la fila "Participantes" desde 600 px y en vertical (Talla | Participantes) por debajo; sin línea de plazas sin ocupar ni de inscripciones pendientes (RF9).
- El resumen cuenta a todos los participantes de la lista, sin filtros ni búsqueda, y refleja la última lectura (RF10).
- En un móvil de 375 px, la fila va en dos líneas (desplegables con la etiqueta encima, a todo el ancho; buscador y "Camisetas") y una tercera con "Quitar filtros", a la derecha, solo con filtros o búsqueda; nada provoca desplazamiento horizontal de la página, los elementos táctiles miden al menos 44 px y la ventana cabe con la tabla en vertical (RF11).
- Los textos nuevos están en gallego en el catálogo; en individual no aparecen "equipo", "parella", "integrantes" ni "praza(s)" (RF12).
- El servidor no cambia: sus tests existentes siguen pasando.
- Los tests automáticos del cliente cubren al menos: las opciones de categoría sin números y el filtro por id; la clasificación de cada equipo en "Completos" y "Con prazas libres" (también el vacío) y "Falta algunha talla" (con plazas libres, con alguien sin talla, vacío y completo con tallas), en parejas e individual, y que no exista "Sen ninguén apuntado"; la combinación de desplegables y buscador; el contador en la cabecera de la primera columna ("Equipos (N)", "(X de Y)", "(0 de N)" y la versión individual sin "entraron"), "Quitar filtros", el mensaje único sin coincidencias y la pestaña sin equipos (sin tabla ni contador); que los filtros y la ventana no llaman al servidor; el orden de la pestaña (alta, fila, lista); la conservación de filtros y buscador tras una operación y una relectura, la vuelta a "Todas" si desaparece la categoría, el cierre de la edición en línea al cambiar un desplegable y el aviso "Gardouse…" (también con "Falta algunha talla", sin aviso si el equipo sigue cumpliéndolo y sin aviso con "Cambiar código"); el orden por categoría y la recolocación al cambiar la categoría; el número y la clase del botón; la ventana (apertura, sin X, "Pechar", Escape y foco, tabla con ceros, "Sen talla", Total y ninguna línea de plazas o pendientes) y que no cambie con los filtros; las etiquetas de los `<select>`, las líneas del móvil y el corte de 600 px de la tabla.

### Requisitos de specs anteriores que cambian

Las specs anteriores no se editan; esta spec deja anotado qué amplía o sustituye:

**Spec 002**
- **RF5** (lista de equipos): se amplía. El buscador pasa a la fila de herramientas, debajo del alta, y el total pasa a la cabecera de la primera columna de la tabla como contador, "Equipos (N)" (RF1, RF5; X1); además del buscador por texto, la lista tiene los desplegables de categoría y estado (RF1 a RF6); el contador muestra "X de Y" con filtros o búsqueda activos (RF5); la lista pasa a ordenarse por categoría y, dentro, por orden de alta (RF7), en lugar de solo por orden de alta; y el mensaje cuando la búsqueda no encuentra nada ("Ningún equipo coincide coa busca.") se sustituye por el mensaje único "Ningún equipo coincide coa busca nin cos filtros." (D12). El resto de RF5 (columnas, incluido el "—" de las tallas, código, acciones, datos que nunca se incluyen) no cambia.

**Spec 004**
- **RF5 y RF7** (lista individual): se amplían con los desplegables de categoría y estado ("Entrou", "Pendente", "Falta algunha talla") y con el resumen de camisetas, que cuenta solo a quien entró (RF3, RF4, RF9). El total "12 participantes · 9 entraron" se sustituye por el contador de la cabecera de la primera columna, "Participantes (12)", sin "entraron" (X1).
- **RF9** (textos de individual): el mensaje de búsqueda sin resultados ("Ningunha persoa coincide coa busca.") se sustituye por "Ningunha persoa coincide coa busca nin cos filtros." (D12). Los demás textos y columnas de la 004 no cambian.

**Spec 006**
- **RF6** (vista desactualizada: "descartar lo escrito sin preguntar"): en la pestaña "Parellas", si la recarga deja al organizador en la misma pestaña, se conservan el texto del buscador y los filtros, porque no son datos a medio guardar sino la forma de ver la lista (D11). Lo escrito en el alta y en la edición en línea se sigue descartando.
- **RF15** ("Parellas": "su contenido no cambia; los filtros nuevos y el resumen de camisetas son de la 007"): la pestaña cambia su orden (alta, fila de herramientas, contador, lista) y añade los desplegables y el botón "Camisetas" con su ventana. El resto de RF15 y RF10 (la pestaña empieza de cero al volver) no cambian; RF6 de esta spec precisa que los filtros siguen esa regla.

**Requisitos de la v1 de esta spec que cambian (v2):** RF1 (orden de la pestaña y forma de los filtros), RF2 y RF3 (desplegables en lugar de botones; "Todos", "Completos"), RF4 (de "Sen talla" a "Falta algunha talla", que también incluye las plazas libres y las pendientes), RF5 (contador en la fila de herramientas), RF6 (cierre de la edición al cambiar un desplegable; el aviso cubre "Falta algunha talla"), RF8 (de la tarjeta plegable al botón "Camisetas (N)" con ventana modal), RF9 (fila "Participantes", dentro de la ventana) y RF11 (tres líneas en el móvil, `<select>` con etiqueta en lugar de `aria-pressed`, sin `aria-expanded`). RF7, RF10 y RF12 solo cambian en los textos.

**Requisitos de la v2 de esta spec que cambian (v3):** RF1 (el contador sale de la fila y va encima de la tabla; W1), RF2 (sin números; W4), RF3 ("Con prazas libres" incluye los vacíos y desaparece "Sen ninguén apuntado"; W2), RF5 (posición del contador; W1), RF8 (botón principal relleno y ventana sin X; W3) y RF11 (dos líneas en el móvil; W1). RF4, RF6, RF7, RF9, RF10 y RF12 no cambian salvo en los ejemplos.

**Requisitos de la v3 de esta spec que cambian (v4):** RF1 y RF5 (el contador pasa de encima de la tabla a la cabecera de la primera columna, "Equipos (N)" / "Participantes (N)", sin "entraron"; con 0 equipos no hay tabla ni contador; X1), RF9 (sin la línea "Ademais…"; X2), RF11 (dos líneas y una tercera con "Quitar filtros" solo con filtros; W1 corregido) y RF12 (sin los textos de esa línea).

**No cambian:** ninguna regla del servidor; el comportamiento del buscador (qué busca, RF5 de la 002); las acciones de la lista y sus reglas por estado (002, 004, 006); la navegación y las pestañas (006).

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que revisar (`memoria2.md`):
- **6.4, punto 2** ("Inscrición"): añadir que o organizador filtra a lista por categoría e por estado (completos, con prazas libres, falta algunha talla), por exemplo para reenviar o código aos equipos que aínda teñen prazas libres ou pedir a talla que falta, e que un botón «Camisetas» abre o resumo por talla para encargalas sen contar a man. Enlaza con el problema de "Xestión dispersa" de `memoria.md` (línea 46: tallas de camiseta llevadas por separado).
- **Figura 5** (texto bajo la figura): mencionar los filtros y el resumen de camisetas en "Na aplicación final…"; valorar sustituirla o completarla con el boceto de Jorge.
- **6.6, casos de prueba**: valorar "Resumo de camisetas" (los recuentos por talla coinciden con los participantes, con 0 en las tallas sin nadie).
