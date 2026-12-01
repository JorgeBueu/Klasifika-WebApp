# Tareas - 008-pantallas-participante

**Tareas v2 (19/11/2026)**, de la spec v2 aprobada el 19/11/2026. Sustituyen a las tareas v1 (18/11/2026), de las que no se había implementado ninguna. Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código), deja la aplicación funcionando y la suite del front en verde, y se revisa y se commitea por separado en la rama `feature/008-pantallas-participante` (desde `develop`). El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados).

Las preguntas del plan están decididas (19/11/2026): el logotipo se queda como está (sin código) y las pestañas pasan a control segmentado (en T3). Listas para implementar.

**Solo front.** El back no cambia: no se ejecuta `./mvnw test`. Para el "Hecho cuando": back en marcha (`docker compose up -d` y el back como siempre) y http://localhost:4200, con Jorge iniciando sesión él mismo y usando competiciones de prueba (una en INSCRIPCION_ABIERTA y otra en EN_CURSO, con un participante que haya entrado con su código y su PIN; mejor una de parejas y otra individual).

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta (`cd front && npx ng test --include=...`) y, al final, la suite completa una vez (`cd front && npm test`), en primer plano. El coordinador no la repite.

- [x] T1 - Front: botones de nivel sin puntos, en píldoras y en filas de hasta 3, con etiquetas accesibles en "Bloques":
  - `shared/resultados/botones-nivel.util.ts` (nuevo, 3.2): `repartirEnFilas`;
  - `niveles.ts` (3.2, T-2): `textoIntentos` y `ariaIntentos`;
  - `BotonesNivelComponent` (3.2, T-1 a T-3): filas, píldoras gris / verde oscuro, inputs `modo` (`'nivel'` por defecto) y `etiquetaGrupo`, `aria-label` solo en modo `intentos`;
  - `BloquesComponent`: solo pasa a usar `modo="intentos"`, `etiquetaGrupo` y la línea "Número de intentos:" encima de los botones (el resto de la pantalla, en T3);
  - `styles.css`: variable `--gris-boton` (T-3);
  - `gl.ts` (3.6, filas T1): `nivel.boton` pasa a `{nivel} · {puntos} pts` (solo la ficha); entran `nivel.intentos.*`, `bloques.intentos` y `bloques.intentos_aria`.
  Tests (primero): los de T1 del apartado 4 (`botones-nivel.util.spec.ts` nuevo, `niveles.spec.ts` y `botones-nivel.component.spec.ts` ampliados, 1 a 6 botones) y adaptados a textos sin puntos `bloques`, `registro-via`, `via-monitor`, `resultados` y `ficha-equipo` (con "pts").
  (RF11, RF12, RF13, RF14, RF16 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200: en "Bloques" del participante los botones dicen "1", "2", "3+" bajo "Número de intentos:", en píldoras a todo el ancho, gris sin marcar y verde oscuro el marcado; en "Resultados" del organizador y en el registro de vía del monitor dicen "1.º", "Zona 2", "Sen zona" sin puntos, y una vía con 3 o 5 zonas sale en 2 + 2 o 3 + 3, también en el ordenador; la ficha del organizador sigue diciendo "Marta: 1.º intento · 10 pts".
  Commit: `Front: botóns de nivel sen puntos, en pílulas e en filas de ata tres`

- [x] T2 - Front: cabecera nueva del participante, marca de estado y pantalla de competición rematada:
  - `CabeceraParticipanteComponent` (3.3, T-7): nombre grande a la izquierda y etiqueta del equipo (o de la competición en individual) a la derecha, sin marca;
  - `MarcaEstadoComponent` (nuevo, T-8): solo "Inscrición aberta" (azul) y "Finalizada" (gris);
  - `CompeticionRematadaComponent` (3.3, T-12): marca "Finalizada" encima de `rematada.texto`;
  - `gl.ts`: entra `rematada.texto`; `sesion.rematada` no cambia.
  Tests (primero): los de T2 del apartado 4 (`cabecera-participante` adaptado, `marca-estado` y `competicion-rematada` nuevos, `entrada` sin cambios en el aviso).
  (RF8, RF9, RF10, RF16 de esta parte; RF22, el logotipo, ya se cumple sin cambios)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con un participante en una competición EN_CURSO: la cabecera muestra su nombre en grande y la etiqueta "Rocainómanas" (o el nombre de la competición en individual), sin "En curso", en "Bloques", "Vías", "Puntos" y también en la bienvenida; con las herramientas del navegador a 375 px y un nombre largo, pasa a dos líneas sin "…" ni desplazamiento horizontal; al finalizar la competición y volver a abrir la aplicación, la pantalla rematada muestra la marca gris "Finalizada" encima del texto nuevo, sin botones ni cabecera.
  Commit: `Front: cabeceira nova do participante e pantalla de competición rematada`

- [x] T3 - Front: "Bloques", "Vías" e "Puntos" con el estilo nuevo (resumen con barra, tarjetas y etiquetas de puntos):
  - `styles.css` (T-4): variables `--hecho` y `--hecho-fondo` y clases `.etiqueta`, `.hecha`, `.pendente`, `.total`;
  - `resultados-participante.util.ts` (T-5): `resultadoDe`, `contarFeitas`, `porcentaje`, `propioPrimero`;
  - `ResumenProgresoComponent` (nuevo, T-6);
  - `BloquesComponent` (3.4, T-11): resumen con `puntosBloques`, ayuda fuera de tarjeta, tarjeta por bloque con "+N pts" / "Sen facer", sin "Os teus puntos" ni "Equipo", y aviso de otra pantalla;
  - `ViasParticipanteComponent` (3.4): resumen con `puntosVias` y tarjeta por vía solo con el resultado propio;
  - `PuntosComponent` (3.4): tarjetas por persona (propia primero), etiquetas y "Total do equipo" solo en parejas;
  - `PestanasParticipanteComponent` (T-13): control segmentado (fondo gris, activa en blanco con sombra y negrita) y `ariaCurrentWhenActive="page"`;
  - `gl.ts` (3.6, filas T3): entran y cambian las claves de la tabla; salen `vias.feita`, `puntos.teus` y `puntos.equipo` (grep antes).
  Tests (primero): los de T3 del apartado 4 (`resultados-participante.util.spec.ts` y `resumen-progreso.component.spec.ts` y `pestanas-participante.component.spec.ts` nuevos; `bloques`, `vias-participante` y `puntos` reescritos).
  (RF17, RF18, RF19, RF20, RF21, RF23, RF16 de esta parte; RF4 en lo del aviso en "Bloques")
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con un participante de parejas en una competición EN_CURSO: las pestañas se ven como control segmentado (fondo gris, la activa en blanco) y cambian al tocarlas; "Bloques" muestra "Progresión en bloques", "0 de N bloques feitos", "0 pts" y la barra vacía, la ayuda gris debajo y cada bloque con "Sen facer"; al marcar "1" en el B1, la etiqueta pasa a "+10 pts" (o los puntos configurados) y el resumen a "1 de N" con la barra avanzada; al volver a tocarlo, todo vuelve atrás; "Vías" muestra solo los resultados propios ("Zona 2" + "+10 pts", "Sen rexistrar") tras registrarlos desde el monitor; "Puntos" muestra la tarjeta propia primero, la de la compañera y "Total do equipo"; en individual, sin "Total do equipo".
  Commit: `Front: Bloques, Vías e Puntos co estilo novo (pestanas segmentadas, resumo con barra e etiquetas de puntos)`

- [x] T4 - Front: estado de la inscripción y "Comprobar de novo" en la bienvenida:
  - `BienvenidaComponent` (3.5, T-10): bloque de estado arriba del todo (marca azul de T2 y texto de parejas o individual), "Comprobar de novo" con `comprobar()` y `releer()`, aviso `comprobacion` y borrado de "Datos gardados." y del aviso de otra pantalla al comprobar. El formulario de datos de hoy no se toca todavía (en esta tarea "Comprobar de novo" se ve siempre; T5 lo oculta con "Editar" abierto);
  - `gl.ts` (3.6, filas T4).
  Tests (primero), en `bienvenida.component.spec.ts`:
  - en INSCRIPCION_ABIERTA, la marca "Inscrición aberta" (clase `inscricion`) y el texto de parejas están antes de la tarjeta de la competición; en individual, el texto de individual, sin "equipo";
  - "Comprobar de novo": mientras `GET /api/participante/yo` está pendiente, desactivado y con "Comprobando…", y un segundo clic no hace otra petición; EN_CURSO → `navigate(['/participante/bloques'], { replaceUrl: true })`; INSCRIPCION_ABIERTA con otro nombre → datos y cabecera actualizados y "A competición aínda non empezou."; error de red (`status 0`) → "Non se puido comprobar. Revisa a conexión.", datos sin cambios y botón activo; SESION_FINALIZADA y SESION_NO_VALIDA → sus pantallas;
  - "Comprobar de novo" borra "Datos gardados." y el aviso que llegó de otra pantalla.
  (RF6, RF7, RF10, RF16 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con un participante en una competición en INSCRIPCION_ABIERTA: arriba del todo se ven la marca azul "Inscrición aberta", el texto y "Comprobar de novo"; al pulsarlo dice "Comprobando…" y luego "A competición aínda non empezou."; tras iniciar la competición desde la cuenta del organizador en otra pestaña, lleva a "Bloques"; con el navegador sin conexión (herramientas → Offline) sale "Non se puido comprobar. Revisa a conexión."; en individual el texto no habla de equipo.
  Commit: `Front: estado da inscrición e «Comprobar de novo» na benvida`

- [x] T5 - Front: "Os teus datos" en solo lectura con "Editar", "Gardar" y "Cancelar":
  - `BienvenidaComponent` (3.5, T-9, T-10): `editando`, vista `<dl>` / formulario, foco al abrir, "Cancelar", "Gardar" y "Cancelar" desactivados al enviar, "Comprobar de novo" oculto con el formulario abierto, nombre como texto y aviso de la organización solo dentro de "Editar" en individual, sin texto de solo lectura, y EDICION_PARTICIPANTE_CERRADA con `avisos.poner` + `releer()` (el aviso en "Bloques" ya está desde T3);
  - `gl.ts` (3.6, filas T5): entra `benvida.editar`; sale `benvida.so_lectura` (grep antes).
  Tests (primero), en `bienvenida.component.spec.ts` (los del formulario de hoy se reescriben con "Editar" previo): vista de solo lectura sin `input` ni `select`, con "Talla de camiseta: M" y "Sen talla"; "Editar" solo con `edicionPermitida` y sin `benvida.so_lectura` nunca; "Editar" abre con los valores actuales, oculta "Editar" y "Comprobar de novo" y deja el foco en `#nome` (en individual, `#talla`); individual sin `#nome`, con el nombre como texto y `benvida.nome_organizacion` solo dentro del formulario; "Gardar" envía el `PUT`, desactiva "Gardar" y "Cancelar" hasta la respuesta, cierra con los datos del servidor, "Datos gardados." y la cabecera nueva; "Gardar" sin cambios también envía; NOMBRE_PARTICIPANTE_DUPLICADO y error de red dejan el formulario abierto con lo escrito; EDICION_PARTICIPANTE_CERRADA cierra, relee y, con EN_CURSO, navega a "Bloques" con `erro.EDICION_PARTICIPANTE_CERRADA` en `AvisoService`; si la relectura falla por red, "Non se puido comprobar. Revisa a conexión." y sin aviso pendiente; SESION_NO_VALIDA al guardar → su pantalla; "Cancelar" sin petición, con los datos de antes y, al reabrir, los guardados; "Datos gardados." desaparece al pulsar "Editar".
  (RF1, RF2, RF3, RF4, RF5, RF16 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con un participante en una competición en INSCRIPCION_ABIERTA: "Os teus datos" se ve en solo lectura con "Editar"; "Editar" abre el formulario con el cursor en el primer campo y esconde "Comprobar de novo"; "Cancelar" deja todo como estaba; "Gardar" vuelve a la vista con los datos nuevos, "Datos gardados." y la cabecera actualizada; en individual solo se cambia la talla y el aviso del nombre sale solo al editar; con el formulario abierto, el organizador inicia la competición en otra pestaña y, al pulsar "Gardar", el participante llega a "Bloques" con el aviso "Os datos xa non se poden modificar porque a competición empezou.".
  Commit: `Front: datos do participante en só lectura con «Editar», «Gardar» e «Cancelar»`

## Comprobación final en el navegador (no es tarea de código)

Tras T5 y antes de la validación final de `reviewer`, Jorge repasa la lista del apartado 5 de `plan.md` en un móvil de 375 px (herramientas del navegador) y en el ordenador, comparando con `bocetos/Bloques.jpg` y `bocetos/Vias.jpg`: cabecera nueva, pestañas en control segmentado, logotipo al pie como siempre, resúmenes con barra, tarjetas y etiquetas, "Vías" solo con lo propio, "Puntos" por persona, botones en píldora sin puntos en las tres pantallas, bienvenida con el estado y "Editar", pantalla rematada, sin desplazamiento horizontal y con elementos táctiles de al menos 44 px. Lo que no cuadre se anota como corrección de la tarea que corresponda.

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 008, y antes de fusionar en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria" de `spec.md`: 6.5 (Figura 1, con los bocetos nuevos), 6.4 (punto 2) y 6.6. Después: `cd memoria && python merge_completa.py && python build_completa.py`.
