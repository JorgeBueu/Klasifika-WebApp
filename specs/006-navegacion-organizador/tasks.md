# Tareas - 006-navegacion-organizador

Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código), deja la aplicación funcionando y la suite del front en verde, y se revisa y se commitea por separado en la rama `feature/006-navegacion-organizador`. El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados). Antes de T1, Jorge revisa las decisiones del apartado 0 del plan; antes de T5, responde P1; antes de T6, revisa el apartado 7 del plan (v2).

**Solo front.** El back no cambia: no se ejecuta `./mvnw test`. Para el "Hecho cuando": back en marcha (`docker compose up -d` y el back como siempre) y http://localhost:4200, con Jorge iniciando sesión él mismo y usando una competición de prueba.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta (`cd front && npx ng test --include=...`) y, al final, la suite completa una vez (`cd front && npm test`), en primer plano. El coordinador no la repite.

- [x] T1 - Front: direcciones por apartado y pestañas en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA:
  - `apartados.ts` con `Apartado`, `apartadosDe`, `apartadoPorDefecto`, `resolverApartado` y `apartadoTrasCambio` (3.2, T-1);
  - `coincidirCompeticion` en `competicion.routes.ts` (sustituye a `redirigirParellas`) y `app.routes.ts` con el matcher, sin la ruta `competiciones/:id/parellas` (3.2, D1, D2);
  - `NavegacionCompeticionComponent`: indicador de paso en BORRADOR (sin botones) y pestañas `<button>` en el resto (D4);
  - `CompeticionComponent`: input `apartado`, `effect` de resolución con `replaceUrl` (T-2), `irA` sin preguntas todavía, `@switch` por apartado: `datos-basicos` (en INSCRIPCION_ABIERTA, de momento el resumen con "Editar competición" como hoy; en EN_CURSO y FINALIZADA, aviso y resumen), `vias-monitores`, `parellas`/`participantes`, `resultados`; sin `<h2>` de la lista; tras "Abrir inscricións", "Empezar" y "Finalizar" navega con `apartadoTrasCambio` (RF5); `resultadosCerrados` → `recargar` (el `effect` lleva a `datos-basicos`);
  - en BORRADOR, `paso-1` muestra de momento lo de hoy (formulario con sus botones y, debajo, "Monitores"), para que la app siga funcionando hasta T2; `paso-2` (solo por dirección) muestra `MonitoresComponent`;
  - textos de navegación de 3.3.
  Tests (primero):
  - `apartados.spec.ts`: tabla de RF2 por estado y modalidad; por defecto de RF3; `resolverApartado`: `parellas` ↔ `participantes` según la modalidad, `resultados` en INSCRIPCION_ABIERTA → `parellas`, `paso-1` en EN_CURSO → `resultados`, `datos-basicos` en BORRADOR → `paso-1`, `paso-2` con 0 bloques y 0 vías al cargar → `paso-1` y sin `alCargar` → `paso-2`, null → por defecto; idempotencia para todos los apartados y estados; `apartadoTrasCambio`.
  - `competicion.routes.spec.ts`: el matcher acepta `competiciones/7` y `competiciones/7/parellas` y rechaza `competiciones` y `competiciones/7/a/b`.
  - `navegacion-competicion.component.spec.ts`: pestañas en orden por estado, "Participantes" en individual, activa con `aria-current`, el clic emite el apartado; en BORRADOR, indicador sin botones.
  - `competicion.component.spec.ts` (adaptado): por defecto al entrar en cada estado (navega con `replaceUrl`), también justo después de crear (sin apartado → `paso-1`); dirección inválida → por defecto; `parellas` en individual → `participantes`; contenido de cada pestaña; tras "Empezar" → `resultados`, tras "Finalizar" → `datos-basicos`, tras "Abrir inscricións" → `parellas`; RESULTADOS_CERRADOS en `resultados` → recarga en FINALIZADA y `datos-basicos`; COMPETICION_NO_ENCONTRADA desde cualquier pestaña → lista; el componente no vuelve a leer la competición al cambiar de pestaña.
  (RF1, RF2, RF3, RF4, RF5, RF6 en la recarga, RF13 en EN_CURSO y FINALIZADA, RF15, RF16, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200: al abrir una competición de prueba en INSCRIPCION_ABIERTA se abre "Parellas" con la dirección `.../parellas`; las pestañas cambian el contenido y la dirección; recargar conserva la pestaña; `.../resultados` en INSCRIPCION_ABIERTA lleva a "Parellas"; en una individual se ve "Participantes"; "Empezar competición" lleva a "Resultados"; en BORRADOR la pantalla funciona como antes.
  Commit: `Front: apartados da competición con dirección propia e pestanas por estado`

- [x] T2 - Front: asistente de dos pasos en BORRADOR y barra inferior:
  - `BarraAccionesComponent` (3.2, T-4, D5) en el contenedor, salvo en FINALIZADA, con `codigosBarra` encima (T-9);
  - `FormularioConfiguracionComponent` sin botones ni aviso de categorías; `valores()` y `haiCambios()` públicos (T-3). En INSCRIPCION_ABIERTA, "Editar competición" sigue abriendo el formulario y, de momento, "Gardar" y "Cancelar" pasan a la barra inferior mientras está abierto (se quitan en T3);
  - `configuracionGardada(d)` en `competicion.util.ts` (T-5);
  - contenedor: `paso-1` (formulario + categorías) y `paso-2` (`MonitoresComponent` y aviso de categorías encima de la barra); `gardarBorrador` se queda con "Gardáronse os cambios"; `seguinte` guarda y navega a `paso-2`; `anterior`; `abrirInscricions` desde `paso-2` con los datos guardados; rechazo de datos (también SIN_CATEGORIAS) → `paso-1` con los códigos y relectura (RF9); "Empezar competición" y "Finalizar" en la barra, con sus códigos encima;
  - textos de barra de 3.3.
  Tests (primero):
  - `barra-acciones.component.spec.ts`: botones por estado y apartado de la tabla de 3.2 (principal a la derecha), "Abrir inscricións" desactivado con `sinCategorias`, todos desactivados con `enviando`, cada botón emite su evento; clase `sticky` y altura mínima de 44 px.
  - `competicion.util.spec.ts`: `configuracionGardada` con 3 y 5 intentos solo envía los niveles visibles.
  - `formulario-configuracion.component.spec.ts` (adaptado): no hay botones; `valores()` devuelve lo escrito.
  - `competicion.component.spec.ts` (adaptado): "Gardar borrador" envía `PUT /borrador` con la versión y se queda en `paso-1` con el aviso (sin navegar a la lista); "Seguinte" sin cambios envía el `PUT`, usa la versión nueva y navega a `paso-2`; "Seguinte" con datos inválidos se queda en `paso-1` con los códigos y lo escrito; "Seguinte" con COMPETICION_NO_EN_BORRADOR recarga y lleva a `parellas`; `paso-2` sin "Gardar borrador", "Anterior" navega sin petición; sin categorías, aviso y "Abrir inscricións" desactivado; "Abrir inscricións" envía los datos guardados y lleva a `parellas`; con SIN_CATEGORIAS vuelve a `paso-1` con el error y relee; con COMPETICION_MODIFICADA se queda en `paso-2` con los datos nuevos (B3); "Empezar competición" desde `parellas` con PUNTOS_A_CERO_VIA muestra el código encima de la barra, sin recargar, y desaparece al cambiar de pestaña; "Finalizar" pide confirmación; los botones están desactivados mientras se envía.
  (RF7, RF8, RF9, RF11 ("Anterior"), RF12 salvo "Gardar" de INSCRIPCION_ABIERTA y la pregunta de "Empezar", RF17 en la barra, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200: Jorge crea una competición de prueba, llega al paso 1, guarda el borrador sin salir, pulsa "Seguinte" y ve sus vías en el paso 2 (sin bloques); asigna un monitor; sin categorías ve el aviso y "Abrir inscricións" desactivado; con categorías abre la inscripción y llega a "Parellas"; desde "Parellas", "Empezar competición" con los puntos de vías a 0 muestra el error encima de la barra.
  Commit: `Front: asistente de dous pasos no borrador e barra inferior de accións`

- [x] T3 - Front: "Datos básicos" editable en INSCRIPCION_ABIERTA y cambios sin guardar:
  - contenedor: en INSCRIPCION_ABIERTA, `datos-basicos` muestra directamente el formulario (modo `edicion`) con "Gardar" en la barra (solo en esa pestaña), sin resumen, "Editar competición" ni "Cancelar"; se quitan `editando`, `editar()` y `cancelarEdicion()`; relectura al pulsar la pestaña (T-6);
  - preguntas (T-8): cambiar de pestaña o "← Volver" con cambios sin guardar en `paso-1` o `datos-basicos` → "Saír igualmente?"; "Empezar competición" con cambios sin guardar → "Descartalos e continuar?" y, si se acepta, la confirmación de "Empezar";
  - se quitan `competicion.editar` y `competicion.cancelar` de `gl.ts`; se añade `competicion.descartar_continuar`.
  Tests (primero):
  - `competicion.component.spec.ts` (adaptado): en INSCRIPCION_ABIERTA, `datos-basicos` muestra el formulario con las categorías, sin "Editar competición" ni "Cancelar", y "Gardar" solo en esa pestaña; "Gardar" envía `PUT /configuracion` y sigue en el formulario con "Gardáronse os cambios"; error de datos conserva lo escrito; CONFIGURACION_BLOQUEADA al guardar recarga en EN_CURSO con el resumen y sin preguntar; pulsar la pestaña relee la competición antes de mostrar el formulario y el selector de modalidad usa `hayInscripciones` de esa lectura; cambiar de pestaña con cambios pregunta, cancelar deja lo escrito y aceptar navega descartando (al volver, datos guardados); sin cambios o solo con categorías no pregunta; "← Volver" igual; en "Parellas" no se pregunta nada; "Empezar" con cambios: "Descartalos e continuar?" → aceptar abre la confirmación con el formulario ya en los datos guardados; cancelar esa confirmación no envía nada y deja los datos guardados; no aceptar la primera conserva lo escrito.
  (RF10, RF11, RF12 ("Gardar" y pregunta de "Empezar"), RF13, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en una competición de prueba en INSCRIPCION_ABIERTA: "Datos básicos" es directamente el formulario; cambiar los puntos y pasar a "Parellas" pregunta; "Gardar" en la barra guarda sin salir; con cambios, "Empezar competición" pregunta "Descartalos e continuar?" antes de la confirmación.
  Commit: `Front: datos básicos editables coa inscrición aberta e aviso de cambios sen gardar`

- [x] T4 - Front: reacción ampliada a vista desactualizada desde las pestañas:
  - `competicion.util.ts`: `DESACTUALIZADOS` con 7 códigos (T-7);
  - `ParejasComponent` y `AltaEquipoComponent`: `output vistaDesactualizada` con INSCRIPCION_CERRADA; `MonitoresComponent.asignar`: con CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA, `vistaDesactualizada`; el contenedor llama a `recargar('aviso.' + codigo)`;
  - textos `aviso.INSCRIPCION_CERRADA`, `aviso.RESULTADOS_CERRADOS` y `aviso.PRUEBA_NO_ENCONTRADA` (3.3); `ResultadosComponent` usa `aviso.RESULTADOS_CERRADOS`.
  Tests (primero):
  - `competicion.util.spec.ts`: los 7 códigos son de vista desactualizada; SIN_CATEGORIAS y los de datos no.
  - `parejas.component.spec.ts`: INSCRIPCION_CERRADA al dar de alta, editar o eliminar emite `vistaDesactualizada` y no se pinta como error.
  - `monitores.component.spec.ts`: CONFIGURACION_BLOQUEADA y PRUEBA_NO_ENCONTRADA al asignar emiten `vistaDesactualizada`; MONITOR_NO_ENCONTRADO sigue como hasta ahora.
  - `competicion.component.spec.ts`: INSCRIPCION_CERRADA en `parellas` → aviso, recarga en FINALIZADA y sigue en `parellas` en solo lectura; CONFIGURACION_BLOQUEADA en la asignación → recarga en FINALIZADA en `vias-monitores` con la asignación en solo lectura; PRUEBA_NO_ENCONTRADA en `paso-2` → aviso y se queda en `paso-2` con las vías releídas.
  (RF6, RF14 y RF15 en la reacción, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con dos pestañas del navegador abiertas en la misma competición de prueba EN_CURSO: tras "Finalizar" en una, dar de alta una pareja en la otra muestra el aviso y la lista pasa a solo lectura; asignar una vía en la otra muestra el aviso y la asignación queda en solo lectura.
  Commit: `Front: recarga con aviso cando outra persoa cambia a competición desde calquera pestana`

- [x] T5 - Front: "Vías e monitores" en dos columnas y uso en el móvil:
  - `MonitoresComponent`: `.columnas` con monitores a la izquierda y "Asignación de vías" a la derecha, apiladas en el móvil; sin `margin-top`; `monitores.asignacion` (3.2, 3.3);
  - `NavegacionCompeticionComponent`: desplazamiento horizontal y pestaña activa a la vista (D6); 44 px en pestañas, barra y botones de la cabecera;
  - lo que decida Jorge en P1 sobre el marco (si es (a), nada).
  Tests (primero):
  - `monitores.component.spec.ts`: dos bloques con sus títulos ("Monitores" y "Asignación de vías"), sin bloques en la asignación, aviso de 0 vías; en FINALIZADA, selectores desactivados y alta, "Cambiar contrasinal" y "Eliminar" activos.
  - `navegacion-competicion.component.spec.ts`: contenedor con `overflow-x: auto`, pestañas con altura mínima de 44 px.
  (RF14, RF17, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200: en el ordenador "Vías e monitores" se ve en dos columnas; con las herramientas del navegador a 375 px de ancho, las columnas se apilan, todas las pestañas se pueden alcanzar, la barra inferior no tapa la última vía y los botones se pulsan con el dedo; ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: vías e monitores en dúas columnas e pantalla da competición no móbil`

## v2: cambios tras probar la implementación

T1 a T5 implementan la v1 y no se tocan. T6 y T7 aplican la v2 de la spec (V1 a V3) siguiendo el apartado 7 de `plan.md`, que manda sobre los apartados anteriores donde se contradigan. Mismas reglas: solo front, tests primero, la app funcionando y la suite en verde al final de cada tarea, un commit por tarea.

- [x] T6 - Front: pasos del borrador como pestañas solo visuales y "Gardar borrador" vuelve a la lista:
  - `NavegacionCompeticionComponent`: en BORRADOR, `<ol class="pestanas pasos">` con dos `<li>` sin números ni botones, el actual con `.actual` y `aria-current="step"`, el otro con `.inactiva` (atenuado, `cursor: default`, sin `:hover`); se quitan `nombre()` y `TraduccionService` (7.2, V-1);
  - `CompeticionComponent.gardarBorrador()`: con éxito navega a `/competiciones` sin aviso; los rechazos, como hasta ahora (V-5);
  - `gl.ts`: se quita `apartado.paso`.
  Tests (primero):
  - `navegacion-competicion.component.spec.ts`: en BORRADOR, `ol` con dos `li` ("Datos básicos", "Vías e monitores") sin números y sin ningún `button`; el del paso actual con `aria-current="step"` y `.actual` (en `paso-1` y en `paso-2`); el otro con `.inactiva` y `cursor: default`; pulsar los dos no emite `elegido`; en INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA, los tests de pestañas de antes siguen en verde.
  - `competicion.component.spec.ts` (adaptado): "Gardar borrador" con éxito envía `PUT /borrador` con la versión y navega a `/competiciones` sin "Gardáronse os cambios"; con datos inválidos se queda en `paso-1` con los códigos y lo escrito; con COMPETICION_NO_EN_BORRADOR recarga en INSCRIPCION_ABIERTA y no navega a la lista; en BORRADOR, pulsar la pestaña "Vías e monitores" no navega; "Gardar" de "Datos básicos" en INSCRIPCION_ABIERTA sigue mostrando "Gardáronse os cambios".
  (RF2, RF7, RF17 en las pestañas del borrador, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, en una competición de prueba en BORRADOR: se ven las pestañas "Datos básicos · Vías e monitores" con el aspecto de las de INSCRIPCION_ABIERTA, la del paso actual resaltada y la otra atenuada; al pasar el ratón no cambian y el cursor es el normal; pulsarlas no hace nada; "Gardar borrador" guarda y vuelve a la lista; "Seguinte" sigue llevando al paso 2.
  Commit: `Front: pasos do borrador como pestanas só visuais e «Gardar borrador» volve á lista`

- [x] T7 - Front: botón de estado arriba, botones al final y sin barra inferior:
  - `BotonEstadoComponent` (nuevo; 7.2, V-2) en la `.linea-superior` del contenedor, junto a "← Volver", con el aviso de categorías debajo del botón en `paso-2`; clase `con-aviso`;
  - `AccionesFinalComponent` (nuevo; 7.2, V-3), en el contenedor justo después de `<app-formulario-configuracion>` (paso 1 y "Datos básicos" de INSCRIPCION_ABIERTA) y de `<app-monitores>` (paso 2);
  - `CompeticionComponent`: `codigosBarra` → `codigosEstado`, pintado debajo de la cabecera y antes de las pestañas; "Abrir inscricións" rechazado por los datos reparte los códigos (con campo → `errores`; generales como SIN_CATEGORIAS → `codigosEstado`) y vuelve a `paso-1` releyendo; se quita el aviso de categorías de `paso-1` (V-4);
  - `competicion.component.css`: `.linea-superior` y reglas de 375 px (V-6);
  - se eliminan `barra-acciones.component.ts` y `barra-acciones.component.spec.ts`; comentario de `FormularioConfiguracionComponent` actualizado.
  Tests (primero):
  - `boton-estado.component.spec.ts`: la tabla de V-2 (nada en `paso-1` ni en FINALIZADA); "Abrir inscricións" desactivado con `sinCategorias`, con el aviso y la clase `con-aviso`; todos desactivados con `enviando`; cada botón emite su evento; altura mínima de 44 px.
  - `acciones-final.component.spec.ts`: la tabla de V-3 (nada fuera de esos apartados); desactivados con `enviando`; cada botón emite su evento; no es `sticky` ni `fixed`.
  - `competicion.component.spec.ts` (adaptado, ver 7.4): ningún `app-barra-acciones`; el botón de estado en `.linea-superior` en todas las pestañas de su estado ("Abrir inscricións" solo en `paso-2`); botones del paso 1 después de las categorías, "Anterior" después de los monitores y "Gardar" al final de "Datos básicos"; SIN_CATEGORIAS al abrir → `paso-1` con el código debajo de la cabecera y no junto al formulario; un código con campo al abrir → junto al formulario; PUNTOS_A_CERO_VIA de "Empezar" debajo de la cabecera, que desaparece al cambiar de pestaña o al pulsar otra vez; "Finalizar" pide confirmación; botones de arriba y del final desactivados mientras se envía; "Descartalos e continuar?" sigue funcionando desde el botón de arriba.
  (RF1, RF7, RF9, RF12, RF13 en la posición de "Gardar", RF17, RF18 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con competiciones de prueba: no hay barra inferior en ningún estado; en el paso 1, "Gardar borrador" y "Seguinte" están al final del formulario; en el paso 2, "Abrir inscricións" está arriba a la derecha (con el aviso debajo si no hay categorías) y "Anterior" al final; en INSCRIPCION_ABIERTA, "Empezar competición" arriba desde cualquier pestaña y "Gardar" al final de "Datos básicos"; un rechazo de "Empezar" se ve debajo de la cabecera; con las herramientas del navegador a 375 px, "← Volver" y "Finalizar" van en la misma línea, y en el paso 2 sin categorías "Abrir inscricións" baja a todo el ancho con el aviso debajo, sin que nada tape nada.
  Commit: `Front: botón de estado arriba, botóns ao final do formulario e sen barra inferior`

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 006, y antes de fusionar en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria" de `spec.md`: 6.4 (puntos 1 a 4), 6.5 (asistente y pestañas, uso del móvil el día de la competición, figuras 4 y 5) y 6.6. Después: `cd memoria && python merge_completa.py && python build_completa.py`.
