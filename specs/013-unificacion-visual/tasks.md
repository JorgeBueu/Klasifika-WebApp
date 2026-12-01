# Tareas - 013-unificacion-visual

Tareas de la spec aprobada el 24/11/2026 (v6). **El orden es obligatorio** (D9): tokens y piezas → escritorio del organizador → móvil del monitor y del participante → pantalla pública → tabla de verificación. Cada tarea:
- incluye sus tests (los que cambian según `plan.md`, apartado 2);
- deja la aplicación funcionando y la suite del front en verde;
- se revisa y se commitea por separado en la rama `feature/013-unificacion-visual` (desde `develop`).

El detalle de cada pieza está en `plan.md`; las referencias F1…, R1… remiten a sus apartados. **Decisión de Jorge (24/11/2026): PB1, opción A** (botones y textos de 16 px escritos a mano en el móvil a 18 px, `plan.md` apartado 0), aplicada en T1 y T6. No quedan preguntas abiertas.

**Solo front.** Para el "Hecho cuando":
- `http://localhost:4200` en marcha (y el back y la base de Docker, para las pantallas con datos);
- Jorge inicia sesión él mismo; para las pantallas del organizador, del monitor y del participante se usa una competición de prueba;
- en cada tarea, el implementer:
  - ejecuta `npm run estilos -- <archivos de la tarea>` y deja la salida limpia;
  - ejecuta `npx ng build` sin errores;
  - en su informe, lista los cambios de más de 2 px con su D (D10, D11, D18, D20, D21, D22 o PB1). Si aparece otro, o algo "se nota" según D16 en el televisor o en la vía del monitor, **para y consulta** (RF19).

**Componentes en dos filas del inventario.** Cada componente se migra en una sola tarea y se comprueba en todas sus filas (R3):
- botones de nivel, registro de la vía y buscador: T5, también en la edición de "Resultados";
- camisetas y PIN temporal: T3;
- QR: T4, también en el televisor;
- selector de categorías y lista de clasificación del móvil: T6, también en la clasificación pública.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests que toca (`cd front && npx ng test --include=...`). Al final de la tarea ejecuta una vez la suite completa, en primer plano: `cd front && npm test`. El coordinador no la repite.

- [x] T1 - Tokens, piezas comunes y ayudas de comprobación:
  - **lo primero**, comprobar cómo se carga `styles.css` en los tests (R2) y dejarlo en `textoEstilosGlobales()`. Si ninguna de las dos vías funciona, parar y consultar;
  - `front/src/styles.css` reescrito:
    - comentario de puntos de corte;
    - tokens de F1: colores, letra (con `--letra-texto` y `--letra-boton-movil`), cifra, marca, televisor, radios, espaciado y altos;
    - piezas de F3: botón con `secundario`, `peligro`, `secundario.peligro`, `aria-pressed`, `grande`, `ancho`, `compacto` y `a.boton`; tarjeta; campo (`input`, `select`, `label`, `.campo`, `.ayuda`, `.error-campo` y el `@media (max-width: 599px)`); tabla (`.tabla`, `table.tabla-datos`); avisos `info`, `atencion`, `error` y `exito`; `dialog.dialogo`; etiqueta;
    - las secciones actuales (`.area-participante`, `.vista-resultados`, `.fila-propia`) pasadas a tokens;
  - `front/scripts/comprobar-estilos.mjs` (nuevo) y `"estilos"` en `package.json` (F5);
  - `front/src/app/testing/estilos.ts` (nuevo, F5);
  - `front/src/app/estilos-globales.spec.ts` (nuevo, F5).

  En esta tarea no se migra ningún componente. Si un test de componente se rompe por el cambio global (por ejemplo, por `min-height` en `.boton`), se adapta según el apartado 2 del plan.

  (RF1 a RF9, RF14, RF16; D1 a D3, D6, D7, D10 a D14, D18 a D22; PB1)

  Hecho cuando:
  - `cd front && npm test` pasa en verde, con `estilos-globales.spec.ts` incluido;
  - `npm run estilos -- src/styles.css` no da avisos;
  - en `http://localhost:4200`, las herramientas del navegador muestran los tokens en `:root`, y la regla `.boton` de `styles.css` usa `var(--alto-tactil)` y `var(--radio-medio)`. Algún componente puede seguir sobrescribiéndola hasta su tarea (R4);
  - en "Entrar" del participante, a 375 px de ancho, el texto sin estilo propio mide 18 px y los botones siguen a 48 px de alto y todo el ancho;
  - "Acceso", la lista de competiciones y "Entrar" se siguen viendo sin roturas: nada cortado, solapado ni descolocado.

  Commit: `Front: tokens de deseño e pezas comúns en styles.css`

- [x] T2 - Organizador (1): marco, acceso, lista, cabecera de la competición y diálogos (filas del inventario: marco del organizador; "Acceso"; lista de competiciones; cabecera, barra de estados, navegación, botón de estado, acciones finales, casilla de finalizar y aviso del borrado; diálogos y mensajes de error):
  - componentes: `core/layout/marco`, `acceso`, `lista-competiciones`, `competicion`, `cabecera-competicion`, `barra-estados`, `navegacion-competicion`, `boton-estado`, `acciones-final`, `casilla-finalizar`, `aviso-borrado-datos`, `shared/dialogo-confirmacion`, `dialogo-eliminar-competicion`, `shared/mensajes-error` (F4);
  - el logotipo del marco y de "Acceso" con la escala marca (D14); en el marco, `padding: 28px 32px` → `var(--esp-8)`;
  - los diálogos con `class="dialogo"`; "Eliminar" con `boton peligro`;
  - tests: `boton-estado`, `acciones-final` y `navegacion-competicion` con `px()` (plan, apartado 2).

  (RF7 a RF14, RF16; D5, D12 a D14, D18, D20)

  Hecho cuando:
  - `cd front && npm test` en verde; `npm run estilos` sin avisos en los archivos de la tarea; ninguno de estos componentes tiene `styles:`;
  - Jorge, en 1366 × 768 y en 375 × 812, ve el marco, "Acceso", la lista y la cabecera de una competición de prueba en BORRADOR y en EN_CURSO, y abre el diálogo de eliminar: misma estructura que antes, sin cortes ni solapes.

  Commit: `Front: organizador con tokens (marco, acceso, lista, cabeceira da competición e diálogos)`

- [x] T3 - Organizador (2): "Datos básicos", "Vías e monitores" y "Parellas" (filas del inventario: "Datos básicos"; "Vías e monitores"; "Parellas"/"Participantes"):
  - componentes: `formulario-configuracion`, `categorias`, `resumen-configuracion`, `monitores`, `parejas`, `alta-equipo`, `herramientas-parejas`, `resumen-camisetas`, `pin-temporal-dialogo` (F4);
  - `#fdeedd`, `#a4561a`, `#f0cfa8` y `#6b6b6b` pasan a tokens; los `.aviso` locales pasan a `aviso-atencion`; `.peligro` de monitores → `boton secundario peligro`; `camisetas` → `boton` (más `.sin-salto` local, si hace falta); PIN temporal con `--cifra-pin`;
  - fichas de categoría y "Engadir" → píldora; `.mini` → `--alto-mini` y `--radio-medio`; campos de 36 px → `--alto-campo-compacto`;
  - tests: `herramientas-parejas`, `resumen-camisetas` y `monitores` según el apartado 2 del plan; en `parejas.component.spec.ts`, los selectores de `button.camisetas` y `a.volver` pasan a buscar por texto.

  (RF7 a RF14, RF16; D3, D11, D12, D13, D18, D20)

  Hecho cuando:
  - `cd front && npm test` en verde; `npm run estilos` sin avisos en los archivos de la tarea;
  - Jorge, en 1366 × 768 y en 375 × 812, revisa:
    - "Datos básicos" en BORRADOR (formulario editable, aviso naranja de "Abrir inscricións" sin categorías) y en EN_CURSO (campos bloqueados en gris);
    - "Vías e monitores";
    - "Parellas" con el diálogo de camisetas y el del PIN temporal ("4821" grande);
    - a 375 px, los filtros y "Quitar" siguen a 44 px.

  Commit: `Front: organizador con tokens («Datos básicos», «Vías e monitores» e «Parellas»)`

- [x] T4 - Organizador (3): "Resultados" y "Público" (filas del inventario: "Resultados"; "Público"):
  - componentes: `resultados`, `clasificacion`, `ficha-equipo`, `edicion-bloque`, `publicacion-clasificacion`, `interruptor-clasificacion`, `ligazon-publica`, `shared/qr` (F4). `publico` no tiene estilos;
  - `table.clasificacion` con `tabla-datos`; ficha con `boton compacto` o `--alto-compacto` (30 px, D13) y `--sombra-flotante`; `.tarjeta` y `.peligro` locales de `edicion-bloque` borrados; botones redondos del interruptor con `--radio-circulo`; "Ligazón copiada" con `aviso-exito`;
  - QR: clases `qr-fondo` y `qr-modulo` con `--qr-claro` y `--qr-oscuro` (F4); `qr.component.spec.ts` según el apartado 2 del plan;
  - los botones de nivel y el registro de la edición **no** se migran aquí (T5).

  (RF1, RF7 a RF14, RF16; D6, D7, D12, D13, D15, D18, D20)

  Hecho cuando:
  - `cd front && npm test` en verde; `npm run estilos` sin avisos en los archivos de la tarea;
  - Jorge, en 1366 × 768 y en 375 × 812, con una competición de prueba en EN_CURSO y en FINALIZADA, revisa la clasificación (selector, buscador, "Empate", etiquetas de puntos), la ficha de un equipo (controles de 30 px), la edición de un bloque, "Publicar clasificación" y "Público" (las dos ligazóns, "Copiar ligazón" y "Ligazón copiada" en verde, QR legible con el móvil).

  Commit: `Front: organizador con tokens («Resultados» e «Público», QR)`

- [x] T5 - Móvil del monitor y componentes compartidos de la vía (fila del inventario: marco del monitor, competiciones del monitor y vía del monitor):
  - componentes: `marco-monitor`, `competiciones-monitor`, `via-monitor`, `shared/resultados/botones-nivel`, `shared/resultados/registro-via`, `shared/resultados/buscador-equipos` (F4);
  - "Confirmar" → `boton grande` (48 px, todo el ancho dentro del área); "Non intentada" con `aria-pressed`; "Borrar" → `boton secundario peligro`; "← Volver" → `a.boton secundario`; buscador y resultados con `--alto-tactil-grande` y `--alto-barra`;
  - **altos sin cambios** (D13): botones de nivel 44, "Borrar" 44, "Confirmar" 48, barras 56; los textos de 15 px siguen a 15 (D22); el título de 19 px pasa a 18;
  - tests: en `registro-via.component.spec.ts`, el selector `button.confirmar` pasa a buscar por texto y se comprueba `aria-pressed` en "Non intentada".

  (RF7 a RF14, RF16, RF19; D13, D16, D18, D20, D22; PB1)

  Hecho cuando:
  - `cd front && npm test` en verde; `npm run estilos` sin avisos en los archivos de la tarea;
  - Jorge, con el móvil (o 375 × 812) como monitor de una vía de una competición de prueba en EN_CURSO, busca un equipo, marca un nivel, confirma, marca "Non intentada" y borra un resultado. Lo compara con antes y no nota cambios fuera de los de su lista (D16);
  - la edición de un bloque en "Resultados" (escritorio) muestra los mismos botones de nivel y el mismo registro que el móvil.

  Commit: `Front: monitor e compoñentes da vía con tokens`

- [x] T6 - Móvil del participante y clasificación pública del móvil (filas del inventario: marco y cabecera del participante, marca de estado y barra inferior; "Entrar", "Unirme ao equipo", PIN novo, PIN dobre, "Xa estou", "Benvida" y resumen de progreso; "Bloques", "Vías", "Puntos" y "Clasificación"; "Competición rematada" y "Sesión non válida"; clasificación pública):
  - componentes: `area-competicion`, `cabecera-participante`, `marca-estado`, `barra-inferior`, `entrada`, `unirse`, `pin-novo`, `pin-dobre`, `xa-estou`, `bienvenida`, `resumen-progreso`, `bloques`, `vias-participante`, `puntos`, `clasificacion-participante`, `competicion-rematada`, `sesion-non-valida`, `shared/clasificacion/selector-categorias`, `shared/clasificacion/lista-clasificacion-movil`, `publica/clasificacion-publica` (F4). `marco-participante` no tiene estilos;
  - texto base a 18 (D18); textos de 15 a 15 (D22); textos y botones de 16 escritos a mano a 18 (PB1); títulos de 24 a 22 y de 26 a 28 (D18); total de "Puntos" de 19 a 18; código de "Entrar" con `--cifra-codigo` (34 → 40, D11);
  - `comprobar` y `editar` → `boton secundario` o `boton`, según su color de hoy; `enlace-boton` → `a.boton`; marca de estado con `--info*` y `--neutro*`; cabecera con `--sombra-barra` y `--translucido-claro`; contenedor del selector con `--radio-grande` (18 → 14, D21);
  - tests: los de estos componentes que busquen clases que desaparecen pasan a buscar por texto.

  (RF2, RF3, RF7 a RF14, RF16; D11, D13, D18, D20 a D22; PB1)

  Hecho cuando:
  - `cd front && npm test` en verde; `npm run estilos` sin avisos en los archivos de la tarea;
  - Jorge, a 375 × 812, entra como participante en una competición de prueba (código, PIN, "Benvida") y recorre "Bloques", "Vías", "Puntos" y "Clasificación" en EN_CURSO y en FINALIZADA ("Competición rematada"); abre "Sesión non válida" y la clasificación pública (`/p/:codigo`), también caducada. El código de "Entrar" se ve a 40 px y el selector de categorías tiene las esquinas de 14 px.

  Commit: `Front: participante e clasificación pública do móbil con tokens`

- [x] T7 - Pantalla pública del televisor (fila del inventario: modo pantalla):
  - componente: `features/publica/pantalla-publica` (F4): `--pp-*` → `--tv-*`, escala del televisor (D19), espaciados con `--esp-*` y `--tv-esp-*`, altos de disposición sin cambios (`.fila` 64 = `ALTO_FILA`), botón `.control` en el componente con tokens (padding 20 → 24, letra 20 → 22), logotipo con `--marca-media` y `--marca-grande` (D14);
  - test: `pantalla-publica.component.spec.ts` sin cambios en lo que comprueba; todos los de filas por página, cortinilla y animaciones en verde (R1).

  (RF1, RF3, RF5, RF12, RF13, RF15, RF16, RF19; D6, D14, D16, D19, D20)

  Hecho cuando:
  - `cd front && npm test` en verde; `npm run estilos` sin avisos en el componente;
  - Jorge abre la ligazón de pantalla de una competición de prueba en EN_CURSO, con la ventana a 1920 × 1080 y a 1280 × 720 (herramientas del navegador), y comprueba que caben las mismas filas por página que antes (10-14 y 6-9), y que la cortinilla, el podio, el QR, la pantalla del logotipo y los textos en grande ("aínda non empezou", oculta, caducada) se ven como antes. Solo cambian "Síguea no teu móbil" (+2 px) y el botón "Pantalla completa" (+4 px de relleno lateral). Cualquier otra diferencia es RF19.

  Commit: `Front: pantalla pública do televisor con tokens`

- [x] T8 - Tabla de verificación y comprobación final:
  - `specs/013-unificacion-visual/verificacion.md` (nuevo) con el formato de D17: columnas Pantalla o componente · Tamaño · Estados comprobados · Resultado · Nota · Comprobado por. Lleva una fila por cada fila del inventario de la spec y por cada tamaño de su contexto:
    - organizador: 1366 × 768 y 375 × 812;
    - monitor, participante y clasificación pública: 375 × 812;
    - televisor: 1920 × 1080 y 1280 × 720.

    "Estados comprobados" va con los estados que hay que probar en esa fila; "Nota", con las diferencias esperadas y su D (por ejemplo, "relleno de la tarjeta 20 → 24, D10/D20"); "Resultado" y "Comprobado por", vacíos para Jorge;
  - comprobación final sobre todo el front: `npm run estilos` sin rutas, sin avisos; ningún `styles:` en `src/app`; `npx ng build` sin errores; `cd front && npm test` en verde.

  (RF11, RF12, RF17 a RF19; D8, D16, D17)

  Hecho cuando:
  - `verificacion.md` existe, con todas las filas del inventario y sus tamaños, y la columna "Nota" rellena;
  - `npm run estilos` no da ningún aviso y la suite pasa en verde;
  - Jorge rellena "Resultado" (igual / diferencia aceptada / a revisar) pantalla a pantalla; no queda ninguna "a revisar" sin su respuesta.

  Commit: `Specs: táboa de verificación da 013`

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 013, Jorge valora la frase sobre el sistema de diseño de "Impacto en la memoria" de `spec.md`. Después: `cd memoria && python merge_completa.py && python build_completa.py`.
