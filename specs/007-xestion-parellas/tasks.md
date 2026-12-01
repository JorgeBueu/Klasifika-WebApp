# Tareas - 007-xestion-parellas

Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código), deja la aplicación funcionando y la suite del front en verde, y se revisa y se commitea por separado en la rama `feature/007-xestion-parellas` (desde `develop`). El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados). Antes de T2, Jorge responde P1 del plan (apartado 0).

**Solo front.** El back no cambia: no se ejecuta `./mvnw test`. Para el "Hecho cuando": back en marcha (`docker compose up -d` y el back como siempre) y http://localhost:4200, con Jorge iniciando sesión él mismo y usando una competición de prueba con equipos de varias categorías, alguno sin nadie y alguna persona sin talla.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta (`cd front && npx ng test --include=...`) y, al final, la suite completa una vez (`cd front && npm test`), en primer plano. El coordinador no la repite.

- [x] T1 - Front: funciones de filtros y resumen, orden por categoría y mensaje único sin resultados:
  - `filtros-parejas.ts` (nuevo, 3.2) con todos sus tipos y funciones: `estadoInscripcion`, `tenSenTalla`, `ordenarPorCategoria`, `opcionesCategoria`, `aplicarFiltros`, `hayFiltros`, `ajustarFiltros` y `resumenCamisetas`;
  - `testing/datos-prueba.ts`: `listaFiltrosPrueba` y `listaIndividualFiltrosPrueba` (3.6), sin tocar las listas existentes;
  - `ParejasComponent`: `ordenados` y `equiposVisibles` (sustituye a `equiposFiltrados`; de momento solo aplica el buscador sobre la lista ordenada), de modo que la tabla sale ordenada por categoría y se recoloca al guardar un cambio de categoría (T-3);
  - `gl.ts`: nuevo valor de `parellas.sen_resultados` e `individual.sen_resultados` (T-11).
  Tests (primero):
  - `filtros-parejas.spec.ts`: todo lo de su punto en el apartado 4.
  - `parejas.component.spec.ts` (adaptado): las filas salen en el orden 201, 204, 203, 205, 202, 206 con `listaFiltrosPrueba`; al editar "Os Rapeis" de Mixta a Masculina, al guardar pasa al grupo de Masculina sin otra petición `GET`; búsqueda sin coincidencias → "Ningún equipo coincide coa busca nin cos filtros." (en individual, "Ningunha persoa…"); los tests que dependían del orden antiguo buscan la fila por nombre.
  (RF5 (mensaje único, D12), RF7, y las funciones de RF2 a RF4, RF6, RF9 y RF10)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en "Parellas" de una competición de prueba: los equipos salen agrupados por categoría en el orden de la configuración; al cambiar la categoría de un equipo, se mueve al momento a su grupo; una búsqueda sin resultados dice "Ningún equipo coincide coa busca nin cos filtros.".
  Commit: `Front: lista de parellas ordenada por categoría e mensaxe única sen resultados`

- [x] T2 - Front: filtros de categoría, estado y "Sen talla":
  - `FiltrosParejasComponent` (nuevo, 3.3, T-8, T-10);
  - `ParejasComponent` (3.4): `filtros`, `opciones`, `conFiltros`, `equiposVisibles` con `aplicarFiltros`, cabecera "X de Y" y singulares, "Quitar filtros", `cambiarFiltros` (cierra la edición, T-6), `ajustarFiltros` tras cada lectura (T-5), aviso `ocultoPorFiltros` al editar un equipo o una persona (T-7), orden de la plantilla de RF1 (sin la tarjeta todavía);
  - `gl.ts`: textos de filtros, `*.total_filtrado*` y `*.oculto_filtros` (3.5);
  - lo que decida Jorge en P1 (si es la propuesta, nada).
  Tests (primero):
  - `filtros-parejas.component.spec.ts`: todo lo de su punto en el apartado 4.
  - `parejas.component.spec.ts` (ampliado): filtros en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA; sin filtros con 0 equipos; sin fila de categoría con una sola; "Feminina (2)" deja 203 y 205 y la cabecera dice "Equipos: 2 de 6"; los números no cambian con otros filtros ni con la búsqueda; "Sen ninguén apuntado" deja 202 y, con "Sen talla", nada; pulsar el estado activo lo desactiva; "Sen talla" deja 201 y 205; combinación con la búsqueda; "Equipos: 1 de 1" y "1 de 1 participante"; "Quitar filtros" deja todo y vacía el buscador; ninguna petición al pulsar filtros; filtros conservados tras crear (un equipo creado que no los cumple está en `.creado` y no en la tabla), tras editar y tras subir `refresco`; una relectura sin la categoría filtrada vuelve a "Todas"; con la edición abierta, pulsar un filtro la cierra sin enviar nada; editar la categoría de 201 con "Mixta" activa → desaparece con "Gardouse. O equipo xa non se ve cos filtros actuais.", que se va al pulsar "Todas"; poner talla a Lucía con "Sen talla" → el mismo aviso; individual: "Entrou · Pendente", sin "Con prazas libres", "Pendente" + "Sen talla" vacío y el aviso "Gardouse. A persoa…".
  - `competicion.component.spec.ts` (un test nuevo): conservación tras INSCRIPCION_CERRADA en la misma instancia y vuelta a cero al cambiar de pestaña (apartado 4).
  (RF1, RF2, RF3, RF4, RF5, RF6, RF11 en los filtros, RF12 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en "Parellas" de una competición de prueba: las categorías muestran su número; "Sen ninguén apuntado" deja los equipos vacíos y se puede pulsar "Enviar por WhatsApp" desde la fila; "Sen talla" deja los equipos con alguien sin talla y, al ponerle la talla, el equipo desaparece con el aviso "Gardouse…"; la cabecera dice "Equipos: X de Y" y "Quitar filtros" lo deja todo como al principio; al ir a otra pestaña y volver, los filtros empiezan de cero; con las herramientas del navegador a 375 px, las filas de filtros se desplazan en horizontal sin que la página lo haga; en una competición individual, el estado es "Entrou · Pendente".
  Commit: `Front: filtros de parellas por categoría, estado e talla`

- [x] T3 - Front: tarjeta plegable del resumen de camisetas:
  - `ResumenCamisetasComponent` (nuevo, 3.3, T-8, T-9, corte en 600 px);
  - `ParejasComponent`: `resumen` (computed sobre todos los equipos) y `<app-resumen-camisetas>` entre los filtros y el alta, también sin equipos y en FINALIZADA (RF1, RF8);
  - `gl.ts`: textos `camisetas.*` (3.5).
  Tests (primero):
  - `resumen-camisetas.component.spec.ts`: todo lo de su punto en el apartado 4.
  - `parejas.component.spec.ts` (ampliado): la tarjeta está después de los filtros y antes del alta (y antes del aviso de cerrada en FINALIZADA); con `listaFiltrosPrueba`, "Camisetas: 8 participantes" y, desplegada, XS 0, S 1, M 2, L 1, XL 1, XXL 1, Sen talla 2, Total 8 y "Ademais, quedan 4 prazas sen ocupar."; con "Feminina" activa sigue diciendo 8; editar una talla con la tarjeta desplegada actualiza los números sin plegarla; sin equipos, "Camisetas: 0 participantes", todo a 0 y sin línea de plazas; individual: "Camisetas: 2 participantes" y "Ademais, hai 1 inscrición pendente.".
  (RF8, RF9, RF10, RF11 en la tabla, RF12 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en "Parellas" de una competición de prueba: encima del alta se ve "Camisetas: N participantes ▸ Ver por talla"; al pulsarla aparece la tabla con XS a XXL, "Sen talla" y "Total" (los ceros incluidos) y la línea de plazas sin ocupar si las hay; los filtros no cambian los números; con las herramientas del navegador a 375 px la tabla se ve en vertical y a más de 600 px en horizontal; con el teclado (Tab y Enter) se despliega y se pliega; ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: resumo de camisetas por talla na lista de parellas`

## v2: cambios tras probar la implementación

T1 a T3 implementan la v1 y no se tocan. T4 y T5 aplican la v2 de la spec (V1 a V12) siguiendo el apartado 7 de `plan.md`, que manda sobre los apartados anteriores donde se contradigan. Mismas reglas: solo front, tests primero, la app funcionando y la suite en verde al final de cada tarea, un commit por tarea. La P1 del plan está respondida (sin aviso al cambiar el código, V12): no requiere código.

- [x] T4 - Front: "Camisetas" como botón con ventana modal:
  - `ResumenCamisetasComponent` reescrito como botón "Camisetas (N)" + `<dialog>` (7.1, V-5): título "Resumo de camisetas", X, tabla con la fila "Participantes" (horizontal desde 600 px, vertical por debajo), línea de plazas o pendientes, "Pechar"; Escape, X y "Pechar" cierran y devuelven el foco al botón;
  - `ParejasComponent`: de momento, `<app-resumen-camisetas>` sigue en el sitio de la tarjeta (entre los filtros y el alta); se mueve a la fila en T5;
  - `gl.ts`: salen `camisetas.titulo_un`, `camisetas.ver`, `camisetas.ocultar` y `camisetas.col.camisetas`; cambia `camisetas.titulo`; entran `camisetas.boton`, `camisetas.col.participantes` y `camisetas.pechar` (7.3).
  Tests (primero):
  - `resumen-camisetas.component.spec.ts` (reescrito): todo lo de su punto en 7.4.
  - `parejas.component.spec.ts` (adaptado): se quitan los tests de la tarjeta plegable; "Camisetas (8)" con `listaFiltrosPrueba` y sigue en 8 con un filtro; al abrir, XS 0, S 1, M 2, L 1, XL 1, XXL 1, Sen talla 2, Total 8 y "Ademais, quedan 4 prazas sen ocupar."; editar una talla y volver a abrir muestra los números nuevos; sin equipos, "Camisetas (0)" con todo a 0 y sin línea; individual: "Camisetas (2)" y "Ademais, hai 1 inscrición pendente."; abrir y cerrar no hace peticiones.
  (RF8, RF9, RF10, RF11 en la ventana, RF12 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en "Parellas" de una competición de prueba: el botón "Camisetas (N)" muestra el total de participantes; al pulsarlo se abre la ventana "Resumo de camisetas" con la tabla (ceros incluidos, Total en negrita) y la línea de plazas sin ocupar; se cierra con X, con "Pechar" y con Escape, y el foco vuelve al botón (Tab y Enter para abrirla); con las herramientas del navegador a 375 px la tabla de la ventana se ve en vertical y la ventana cabe en la pantalla.
  Commit: `Front: resumo de camisetas nunha xanela modal`

- [x] T5 - Front: fila de herramientas con desplegables y "Falta algunha talla", y nuevo orden de la pestaña:
  - `filtros-parejas.ts`: `EstadoFiltro` con `FALTA_TALLA`, `faltaTalla`, `FiltrosParejas` sin `senTalla`, `SIN_FILTROS`, `aplicarFiltros` y `hayFiltros` adaptados; se borra `tenSenTalla` (7.1, V-1);
  - `HerramientasParejasComponent` (nuevo, V-2 a V-4): contador, `<select>` "Categoría:" y "Estado:" con etiqueta, "Quitar filtros", `<app-resumen-camisetas>` y buscador; tres líneas por debajo de 600 px; se borran `filtros-parejas.component.ts` y su spec;
  - `ParejasComponent` (V-6): orden alta (o aviso de cerrada) → aviso de creado u oculto → fila → errores → tabla; sin `<header class="cabecera">` ni buscador propio; `cambiarBusqueda(texto)`; con 0 equipos, la fila sin selectores (V11);
  - `parejas.component.css`: se quitan `.cabecera`, `.resumen` y `.filtro` si ya no se usan;
  - `gl.ts`: sale `filtros.sen_talla`; cambian `filtros.categoria`, `filtros.estado` y `parellas.filtro.completas`; entran `filtros.todos` y `filtros.falta_talla` (7.3).
  Tests (primero):
  - `filtros-parejas.spec.ts` (adaptado), `herramientas-parejas.component.spec.ts` (nuevo) y `parejas.component.spec.ts` (adaptado): todo lo de sus puntos en 7.4, incluido el aviso "Gardouse…" con "Falta algunha talla" (Lucía sí, Iria no), el cierre de la edición al cambiar un `<select>`, la opción marcada tras una relectura y "Cambiar código" sin aviso (V12).
  - `competicion.component.spec.ts` (adaptado): el test de conservación elige el filtro con el `<select>`.
  (RF1, RF2, RF3, RF4, RF5, RF6, RF7 sin cambios, RF11 en la fila, RF12 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en "Parellas" de una competición de prueba: arriba está el alta; debajo, la fila con "Equipos: N", "Categoría:", "Estado:", y a la derecha "Camisetas (N)" y el buscador; elegir una categoría y un estado cambia el contador a "X de Y" y aparece "Quitar filtros" después de los desplegables; "Falta algunha talla" muestra los equipos con alguien sin talla o con plazas libres, y poner la última talla que faltaba a un equipo completo lo quita de la lista con "Gardouse…"; en FINALIZADA, arriba está el aviso de inscripción cerrada; con las herramientas del navegador a 375 px, la fila va en tres líneas (contador, "Quitar filtros" y "Camisetas"; los dos desplegables; el buscador a todo el ancho), "Camisetas" baja si no cabe, todo se pulsa con el dedo y la página no se desplaza en horizontal; en una competición individual, "Estado:" ofrece "Todos · Entrou · Pendente · Falta algunha talla".
  Commit: `Front: fila de ferramentas con despregables e «Falta algunha talla»`

## v3: ajustes tras probar la v2

T1 a T5 no se tocan. T6 aplica W1 a W4 de la spec siguiendo el apartado 8 de `plan.md`, que manda sobre los anteriores. Mismas reglas: solo front, tests primero, la app funcionando y la suite en verde al final, un commit.

- [x] T6 - Front: contador encima de la tabla, "Con prazas libres" con los vacíos, categorías sin números y botón "Camisetas" principal sin X:
  - `filtros-parejas.ts` (8.1): `EstadoInscripcion` sin `BALEIRO` (vacío = `CON_PRAZAS`); `OpcionCategoria` sin `total` y `opcionesCategoria(categorias)`;
  - `HerramientasParejasComponent`: sin `contador`; categorías sin números; estado "Todos · Completos · Con prazas libres · Falta algunha talla" (individual "Todos · Entrou · Pendente · Falta algunha talla"); móvil en dos líneas (desplegables con etiqueta encima y "Camisetas"; buscador y "Quitar filtros");
  - `ParejasComponent`: `<p class="contador">` justo encima de la tabla (y del mensaje de lista vacía con 0 equipos);
  - `ResumenCamisetasComponent`: botón `boton camisetas`; sin X;
  - `gl.ts`: sale `parellas.filtro.baleiros`.
  Tests (primero):
  - los de 8.3 en `filtros-parejas.spec.ts`, `herramientas-parejas.component.spec.ts`, `resumen-camisetas.component.spec.ts` y `parejas.component.spec.ts` (y `competicion.component.spec.ts` si usa `BALEIRO` o el contador de la fila); ninguna referencia a `BALEIRO` ni a "Sen ninguén apuntado" en el front.
  (RF1, RF2, RF3, RF5, RF8, RF11, RF12 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en "Parellas" de una competición de prueba:
  - la fila tiene "Categoría:" (sin números), "Estado:" ("Todos · Completos · Con prazas libres · Falta algunha talla"), "Camisetas (N)" con el mismo aspecto que "Crear equipo" y el buscador;
  - "Equipos: N" (o "X de Y" con filtros) está a la izquierda, justo encima de la tabla;
  - "Con prazas libres" incluye los equipos sin nadie;
  - la ventana de camisetas no tiene X y se cierra con "Pechar" y con Escape;
  - con las herramientas del navegador a 375 px, la fila va en dos líneas (desplegables y "Camisetas"; buscador y, con un filtro, "Quitar filtros"), todo se pulsa con el dedo y la página no se desplaza en horizontal;
  - en una competición individual, "Estado:" sigue siendo "Todos · Entrou · Pendente · Falta algunha talla".
  Commit: `Front: contador enriba da táboa, «Con prazas libres» cos baleiros e botón de camisetas principal`

## v4: ajustes tras probar la v3

- [x] T7 - Front: contador en la cabecera de la tabla y ventana de camisetas sin la línea de plazas (X1, X2 de la spec):
  - **Tests primero**: la primera cabecera dice "Equipos (6)" sin filtros y "Equipos (2 de 6)" con un filtro o con búsqueda, y "(0 de 6)" sin coincidencias; en individual "Participantes (N)" / "Participantes (X de N)" y sin "entraron"; ya no existe `p.contador`; con 0 equipos no hay contador; la ventana de camisetas no contiene "Ademais" ni en parejas ni en individual.
  - **Código**: `parejas.component.ts` (cabecera de la primera columna en las dos tablas, parejas e individual; quitar `p.contador` y su CSS), `resumen-camisetas.component.ts` (quitar la línea de plazas y lo que solo sirva para ella), `gl.ts` (quitar las claves sin uso y añadir las de la cabecera si hacen falta; comprobar con grep).
  - **Hecho cuando**: suite y `ng build` en verde y sin claves ni CSS sin uso.
  Commit: `Front: contador na cabeceira da táboa e xanela de camisetas sen a liña de prazas`

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 007, y antes de fusionar en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria" de `spec.md`: 6.4 (punto 2), el texto de la Figura 5 y 6.6. Después: `cd memoria && python merge_completa.py && python build_completa.py`.
