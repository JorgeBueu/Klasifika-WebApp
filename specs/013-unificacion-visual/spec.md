# 013 - Unificación visual da aplicación

Estado: aprobada

## Versiones

- **v1** (24/11/2026): borrador. Parte de la petición de Jorge ("mi idea es unificar el diseño de la webapp ya que ahora mismo parece una web creada a partir de parches de la IA") y de la propuesta que aceptó: (1) tokens en `styles.css` a partir de los bocetos (escala tipográfica de 5-6 tamaños, 3 radios, escala de espaciado, ningún color fuera de las variables); (2) piezas comunes (botón principal, secundario y de peligro; tarjeta; campo de formulario; tabla; aviso); (3) migrar componente a componente quitando el CSS duplicado; (4) verificar pantalla a pantalla contra los bocetos en escritorio, móvil y televisor. Sin cambios funcionales. Las decisiones no cerradas quedaron como preguntas abiertas (P1 a P9), con la propuesta del planner.
- **v2** (24/11/2026): Jorge responde P1 a P9, que pasan a D1 a D9 (DN = respuesta a PN): acepta todas las propuestas del planner y, en P5 y P8, la opción A. Se añaden los requisitos de dónde viven los estilos y de parar y consultar. Quedan dos preguntas nuevas (P10 y P11).
- **v3** (24/11/2026): Jorge responde P10 (propuesta aceptada) y P11 (opción A), que pasan a D10 y D11. No quedan preguntas abiertas.
- **v4** (24/11/2026): revisión QA de la v3 (reviewer, veredicto "necesita correcciones", QA1 a QA21), comprobada punto por punto contra `front/src`. Se corrigen datos del inventario (componentes con `.css`, tests que leen estilos, QR, televisor, puntos del participante), se completa la tabla de pantallas y componentes, se aclara qué propiedades deben ser tokens (RF6), se conservan los altos táctiles actuales y la densidad de "Resultados" de la 009, se dan los criterios del planner D12 a D17 y se renumeran los RF en orden (RF1 a RF19; correspondencia con la v3 en "Revisión QA"). Lo que pide una decisión nueva queda como preguntas abiertas P12 a P15.
- **v5** (24/11/2026): Jorge confirma los criterios D12 a D17 y responde P12 a P15 con la opción A en las cuatro, que pasan a D18 a D21 (DN = respuesta a P(N−6)). Cambian RF2 a RF5, RF7 y RF18, los casos límite, los criterios de aceptación y la lista de diferencias aceptadas. Queda una pregunta nueva (P16).
- **v6** (24/11/2026): Jorge responde P16 con la opción B, que pasa a D22. Cambian D18, RF2 y RF18. No quedan preguntas abiertas.
- **Aprobada** (24/11/2026): Jorge aprueba la v6.
- **v7** (24/11/2026): correcciones tras la validación final (reviewer). Jorge decide D23 a D25, que resuelven choques entre decisiones. Cambian D7, D13, D20, RF5, RF7, RF18, los casos límite y los criterios de aceptación. Nota v7 en D23 (relleno asimétrico en los empates de 6, 10 y 14 px). Sigue aprobada.

## Contexto

La aplicación se ha construido spec a spec (001 a 012) y cada pantalla trae sus propios estilos. El resultado funciona, pero no parece una sola aplicación: el mismo botón secundario mide y se redondea distinto en "Parellas", en la vía del monitor y en la bienvenida del participante; el aviso naranja está copiado en cinco sitios con colores escritos a mano; y los títulos de tarjeta van a 18, 20 o 24 px según quién los hizo.

Ejemplo del San Granito: Uxía, monitora del B5, pulsa "Confirmar" en su móvil y ve un botón de 48 px con un radio; Bonobo, en el ordenador, pulsa "Gardar" en "Datos básicos" y ve otro de 44 px con otro radio y otro peso de letra; Marta, en "Benvida", ve "Comprobar" con un tercer aspecto. Esta spec hace que los tres sean **la misma pieza** (con el tamaño que pida cada contexto) y que cualquier pantalla nueva salga coherente sin copiar CSS.

**Qué hay hoy (medido en el código, 24/11/2026):**
- 60 componentes: 50 llevan los estilos dentro del `.ts` (`styles:`), unas 1300 líneas en total, frente a unas 400 en `front/src/styles.css`; 8 usan un archivo `.css` aparte (`styleUrl`: marco, acceso, entrada, categorías, competición, formulario de configuración, "Parellas" y lista de competiciones); 2 no tienen estilos propios (`publico` y `marco-participante`).
- El texto base no tiene tamaño propio: `body` no fija `font-size`, así que el texto sin estilo va a **16 px** (el valor del navegador), un tamaño que no está en la escala de D1 (D18).
- 20 tamaños de letra distintos, de 12 a 200 px. Fuera del televisor, 12, 13, 14, 15, 16, 17, 18, 19, 20, 22, 24, 26, 28, 34, 40 y 48 px, y un `0.85rem` (13,6 px) en el formulario de configuración. El 40 px de "Acceso" es el logotipo "Klasifika".
- 8 radios distintos: 8, 9, 10, 12, 14, 18, 20 y 999 px, más `50 %` (botones redondos de categorías y del interruptor de la clasificación) y radios compuestos (`8px 0 0 8px` del selector de "Resultados"). Los 20 px de las fichas de categoría y de la etiqueta de estado de la lista son, por su alto (unos 24-32 px), píldoras; los 18 px del selector de categorías del móvil, no (es un contenedor de 52 px o más, que puede ocupar varias filas) (D21).
- Colores escritos a mano fuera de las variables: `#fff` unas 30 veces; el aviso naranja (`#fdeedd`, `#a4561a`, `#f0cfa8`) repetido en `styles.css`, el formulario de configuración y "Parellas"; grises sueltos (`#6b6b6b`, `#eef1f3`, `#b8c3cc`, `#dce3e8`, `#3b4a58`, `#26323e`, `#7fc7c0`) en el marco y el formulario; el rojo oscuro `#831e14` del diálogo de eliminar; los azules y grises de la marca de estado del participante (`#e3eefb`, `#1d4f8c`, `#eceff2`, `#4a5561`); la paleta oscura del televisor (`--pp-*`: `#0f1a22`, `#17262f`, `#ffffff`, `#dce3e8`, `#f2b680`, `#7fc7c0`, `#ffd23f`, `#c3d0dc`, `#e0803e`, más `#6b7a85` y `#243a48` sueltos), definida solo dentro de la pantalla pública; **unos 13 `rgba(23, 33, 43, …)`** en sombras y en el fondo oscurecido de los diálogos, y `rgba(255, 255, 255, 0.15)` en la cabecera del participante; y el QR, cuyos colores son **atributos `fill="#ffffff"` y `fill="#000000"` de los `rect` del SVG** en la plantilla de `qr.component.ts`.
- La clase global `boton` (+ `secundario`) tiene unos 12 modificadores sueltos por componente: `confirmar`, `camisetas`, `comprobar`, `editar`, `non-intentada`, `volver`, `borrar`, `enlace-boton`, `peligro` (definido tres veces, en monitores, edición de bloque y registro de la vía, y otra vez como `.boton.peligro` en el diálogo de eliminar)… La mayoría solo cambia el alto mínimo, el ancho o el color de peligro.
- `.tarjeta` existe en `styles.css` pero se redefine en la edición de bloque y en "Competición rematada". `.aviso-atencion` existe en `styles.css` y se redefine en el botón de estado, la lista de competiciones, "Bloques" y la clasificación del participante.
- Hay 4 diálogos nativos (`<dialog>`) con estilos propios cada uno: confirmación, eliminar competición, PIN temporal y resumen de camisetas.
- Altos de lo pulsable hoy: 44 px en la mayoría (botones del organizador, botones de nivel, "Borrar" del registro de la vía, selector de categorías, campos de "Entrar"); 48 px en `.boton`, campos y desplegables dentro de `.area-participante` (`styles.css`), en "Confirmar" del registro de la vía, en el buscador de equipos y en "Xa estou"; 56 px en las barras de cabecera del monitor y del participante, en la barra inferior y en los resultados del buscador; y **30 px** en los controles de la ficha del equipo de "Resultados", más densos por la 009 (D12 y D38 de la 009). Ninguna spec fija 48 px: el mínimo acordado es 44 px (RF26 de la 002, RF17 de la 006).
- Componentes compartidos entre contextos: los botones de nivel y el registro de la vía se usan en la edición de "Resultados" del organizador y en la vía del monitor, y por D18 de la 009 **siguen igual, también en tamaño**, en todos sus usos; el selector de categorías y la lista de clasificación del móvil, en el participante y en la clasificación pública; el QR, en la tarjeta "Público" y en el televisor.
- Variables de `:root` que se mantienen como base: `--principal` `#0e5a61`, `--principal-oscuro`, `--principal-claro`, `--barra` `#17212b`, `--fondo` `#f4f6f7`, `--borde`, `--gris-boton`, `--hecho`, `--hecho-fondo`, `--borde-campo`, `--texto`, `--texto-suave`, `--acento` `#d97a2b`, `--acento-claro`, `--error`, `--error-fondo`. Tipografía Barlow (Barlow Condensed para la marca).
- **8 archivos de tests** del cliente comprueban estilos o colores, con tres mecanismos distintos:
  - leyendo el **texto del CSS** con expresiones regulares: `herramientas-parejas` (`min-height: 44px`, el bloque `@media` de móvil), `resumen-camisetas` (`min-height: 44px` en `.camisetas`, `calc(100vw - 32px)`, `max-height: 90vh`, `@media (max-width: 599px)`, `font-weight` de `.total`) y `boton-estado` (bloque `@media (max-width: 480px)` con `width: 100%`);
  - con **`getComputedStyle`** en jsdom: `acciones-final`, `boton-estado`, `monitores`, `navegacion-competicion` y `pantalla-publica` (alto mínimo ≥ 44 px, `position`, `display`, `cursor`, `white-space`…). jsdom **no resuelve `var()`**: si una propiedad pasa a escribirse con una variable, `getComputedStyle` devuelve el texto `var(--…)` y la comprobación numérica falla; tampoco está comprobado que el constructor de tests (`@angular/build:unit-test`) cargue `styles.css`;
  - leyendo el **atributo `fill`** del SVG: `qr.component.spec.ts` (`#ffffff` y `#000000`).

**Qué dicen los bocetos (`bocetos/fuentes/*.dc.html`, validados por Bonobo):** tampoco son una escala cerrada. Fuera del televisor usan 12, 13, 14, 15, 16, 17, 18, 20, 22, 24, 28, 34, 36 y 40 px, y radios de 4, 8, 9, 10, 12, 13, 14, 16, 20 y 22 px; pero se repiten unos pocos: 13 (etiquetas y textos secundarios), 15-16 (texto y botones), 18 (títulos de tarjeta), 22-24 (títulos de pantalla en el móvil), 28 (título de pantalla en escritorio), 34-40 (cifras grandes: puntos, PIN, código); 8 (campos y pestañas), 10 (botones), 12-14 (tarjetas), 20 (píldoras). El televisor (`PantallaPublica.dc.html`) va aparte: 22, 24, 28, 30-32, 38-44 y 84 px, con fondo oscuro. Por eso la escala de D1 redondea los tamaños de los bocetos y D4 fija cuánto se acepta.

**Tamaños actuales del televisor** (`pantalla-publica.component.ts`): organización 22; "Síguea no teu móbil" 20; estado de la cabecera 28; "pts" 24; logotipo de la cabecera 40; filas (posición, nombre, puntos) 40; páxina ("1/3") 36; nombre de la categoría encima de la tabla 48; cortinilla: nombre de la competición **56** y de la categoría **160**; nombre de la competición y textos de estado en grande 64; logotipo de la pantalla del logotipo **200**; botón "Pantalla completa" 20 (44 px de alto, radio 8). El cálculo de filas por página depende de alturas fijas (cabecera 176, título 72, fila 64) y del relleno del cuerpo (`4px 64px 44px`, los 44 de abajo para los controles). La escala de D2 (22/28/40/64/160) no contiene 20, 24, 36, 48 ni 56, y bajar la cortinilla de la competición de 56 a 64 o el título de categoría de 48 a 40 o 64 supera los 2 px de D4 (resuelto en D19: la escala del televisor se amplía a los tamaños actuales).

Inventario de pantallas y componentes (rutas de `app.routes.ts`) y su boceto de referencia. La tabla de verificación (RF17) tiene una fila por cada fila de esta tabla y tamaño de su contexto:

| Contexto | Pantalla o componente | Boceto |
| --- | --- | --- |
| Escritorio (y móvil del organizador) | Marco del organizador (barra lateral, `marco`) | `OrgConfig` |
| Escritorio (y móvil del organizador) | "Acceso" (inicio de sesión) | Sin boceto (estilo de `OrgConfig`) |
| Escritorio (y móvil del organizador) | Lista de competiciones | Sin boceto (estilo de `OrgConfig`) |
| Escritorio (y móvil del organizador) | Cabecera de la competición, barra de estados, navegación, botón de estado, acciones finales, casilla de finalizar, aviso del borrado de datos (012) | `OrgConfig` |
| Escritorio (y móvil del organizador) | "Datos básicos" (formulario, categorías, resumen) | `OrgConfig` |
| Escritorio (y móvil del organizador) | "Vías e monitores" | `OrgConfig` |
| Escritorio (y móvil del organizador) | "Parellas"/"Participantes" (alta, herramientas, camisetas, PIN temporal) | `OrgParejas` |
| Escritorio (y móvil del organizador) | "Resultados" (clasificación, ficha, edición de bloque con botones de nivel y registro, publicación, interruptor de la clasificación) | `OrgDirecto` |
| Escritorio (y móvil del organizador) | "Público" (ligazóns pública y de pantalla, QR) | Sin boceto |
| Escritorio (y móvil del organizador) | Diálogos: confirmación, eliminar competición, PIN temporal, camisetas; mensajes de error | Sin boceto |
| Móvil (monitor) | Marco del monitor; competiciones del monitor; vía del monitor (buscador, botones de nivel, registro) | `MonitorRegistro` |
| Móvil (participante) | Marco y cabecera del participante, marca de estado, barra inferior | `Main`, `Bloques` |
| Móvil (participante) | "Entrar", "Unirme ao equipo", PIN novo, PIN dobre, "Xa estou", "Benvida", resumen de progreso | `Main` |
| Móvil (participante) | "Bloques", "Vías", "Puntos", "Clasificación" (selector de categorías, lista de clasificación) | `Bloques`, `Vias`, `ClasificacionMovil` |
| Móvil (participante) | "Competición rematada", "Sesión non válida" | Sin boceto |
| Móvil (público) | Clasificación pública (`/p/:codigo`), también caducada | `ClasificacionMovil` |
| Televisor | Modo pantalla (`/p/:codigo/pantalla`): carrusel con filas y podio, cortinilla, pantalla del logotipo, textos en grande ("aínda non empezou", clasificación oculta, sin inscritos, caducada), QR y botón "Pantalla completa" | `PantallaPublica` (con los cambios de la 011: D6, D11, D21, D52) |

`MonitorCola` y `Aviso` son de la fase 2 (cola virtual y aviso de quenda) y no tienen pantalla todavía.

Reglas ya cerradas que esta spec respeta (`CLAUDE.md`, `LEEME_traspaso.md`, specs 001 a 012):
- Stack cerrado: Angular 22 en el cliente; no se añade ninguna biblioteca de componentes ni de estilos.
- Herramientas no usadas: Testcontainers, k6, GitHub Actions. Tampoco se usa la skill `design-taste-frontend` (descartada por Jorge: es para páginas de presentación y sortea paletas).
- Colores del boceto validado: `#0E5A61` principal, `#17212B` barra, `#F4F6F7` fondo, `#D97A2B` acento.
- Elementos táctiles de al menos 44 px (RF26 de la 002, RF17 de la 006, RF11 de la 007), también en la maquetación móvil del organizador (por debajo de 600 px de ancho).
- "Resultados" del organizador, más denso que el móvil, con controles más pequeños (D12, D38 y RF20 de la 009); los botones de nivel, "Borrar resultado" y el registro de la vía son compartidos y no cambian, tampoco en tamaño (D18 de la 009).
- Medidas del televisor de D52 de la 011 (letra de filas ≥ 40 px en 1920 × 1080 y ≥ 28 px en 1280 × 720; competición y textos de estado ≥ 64 px; cortinilla: categoría ≥ 160 px y competición ≥ 56 px; "pts" ≤ 60 % del número en gris claro; QR ≥ 160 × 160 px y ≥ 120 × 120 px; filas por página).
- Textos en gallego desde el catálogo (RF37 de la 001); esta spec no cambia ninguno.
- Flujo de trabajo de `CLAUDE.md`: una rama `feature/NNN-nombre` por spec y un commit por tarea; el push y el merge los hace Jorge.
- La memoria se actualiza al final, no en esta spec.

Tablas afectadas: **ninguna**. El servidor no cambia.

### Decisiones tomadas

Respuestas de Jorge a las preguntas de la v1 (24/11/2026), ya cerradas (DN = respuesta a PN):
- D1 (P1, escala tipográfica): seis tamaños para escritorio y móvil: **13** (etiquetas, cabeceras de tabla, textos secundarios), **15** (texto y botones de escritorio), **18** (texto y campos del móvil, títulos de tarjeta), **22** (títulos de sección y de pantalla en el móvil), **28** (título de pantalla en escritorio) y **36** (cifras destacadas en pantallas normales). Los campos del móvil van a 18 px y **nunca por debajo de 16 px** (para que el iPhone no amplíe la página al tocarlos). Alternativa descartada: conservar todos los tamaños de los bocetos. (v5: texto base, reparto del móvil y campos del organizador en móvil, D18.)
- D2 (P2, escalas aparte): dos escalas con nombre, **fuera del límite de seis** de D1:
  - **televisor**: 22, 28, 40, 64 y 160 px, solo en el modo pantalla, para cumplir D52 de la 011 (v5: ampliada a 22, 24, 28, 36, 40, 48, 56, 64 y 160 px, D19);
  - **cifra**: para las cifras grandes del móvil y de los diálogos (PIN temporal, código de equipo); valores en D11.
  Alternativa descartada: forzar el televisor y las cifras a la escala de D1 (incumpliría D52 de la 011).
- D3 (P3, radios): **8 px** (campos, selector de categorías, elementos pequeños), **10 px** (botones y avisos) y **14 px** (tarjetas, tablas y diálogos). Aparte, la **píldora** (999 px) para las etiquetas ("+10 pts", "Sen facer", "Empate") y la barra de estados, que no cuenta como radio. Desaparecen 9, 12, 18 y 20 px. Alternativa descartada: los radios de los bocetos tal cual (diez distintos). (v5: el contenedor del selector de categorías del móvil pasa a 14 px, D21.)
- D4 (P4, fidelidad): se aceptan diferencias de **hasta 2 px** en tamaños, radios y espaciados respecto al aspecto actual y a los bocetos, y la unificación de piezas. Los bocetos **mandan en paleta, estructura y jerarquía**, no en el píxel. **No se vuelve a validar con Bonobo**: solo se le enseña en la próxima reunión. Si una diferencia se nota en el **televisor** o en la **vía del monitor** (lo que más miró Bonobo al validar), se para y se consulta a Jorge (RF19; v4: qué cuenta como "se nota", D16). Alternativa descartada: conservar píxel a píxel el aspecto actual.
- D5 (P5, dónde viven los estilos; opción A): cada componente con estilos propios los lleva en **un archivo `.css` aparte**; los componentes que se queden sin estilos propios **no llevan archivo**. Ningún componente mantiene `styles:` en el `.ts`. Los tests que leen estilos cambian **dónde** buscan, no **qué** comprueban (v4: los 8 archivos y cómo, D15). Alternativa descartada: dejar los estilos en el `.ts` usando tokens.
- D6 (P6, colores fuera del tema): la paleta oscura del televisor (las `--pp-*` actuales, más `#6b7a85` y `#243a48`) y el negro y blanco del QR pasan a **variables globales con su propio prefijo** (uno para el televisor, otro para el QR). **Ningún color en hexadecimal en `front/src/app`**, tampoco en el QR. Alternativa descartada: dejar los colores del QR escritos en el componente como excepción.
- D7 (P7, piezas adicionales): además de botón, tarjeta, campo, tabla y aviso, son piezas comunes el **diálogo**, la **etiqueta** (píldora) y el **aviso de éxito** verde (`--hecho`, `--hecho-fondo`), que ya usan "Ligazón copiada" y los guardados. El **selector de categorías** se queda en su componente compartido, usando solo tokens. Alternativa descartada: solo las cinco piezas de la propuesta inicial. (v7: dentro de una celda de tabla, el aviso va como texto de color sin caja, D24.)
- D8 (P8, constancia de la verificación; opción A): una **tabla de verificación** en `specs/013-unificacion-visual/` con, por cada pantalla y tamaño, el resultado (**igual / diferencia aceptada / a revisar**) y una nota; **sin capturas** en el repositorio. Las pantallas con sesión las comprueba **Jorge** (inicia sesión él), en una competición de prueba en cada estado (BORRADOR, INSCRIPCION_ABIERTA, EN_CURSO, FINALIZADA). Alternativa descartada: capturas de antes y después. (v4: nombre y formato, D17.)
- D9 (P9, orden): **una sola spec y una sola rama**, `feature/013-unificacion-visual`, con un commit por tarea, en este orden: (1) tokens y piezas comunes; (2) escritorio del organizador; (3) móvil del monitor y del participante (y clasificación pública del móvil); (4) pantalla pública del televisor, al final. Si una tarea queda demasiado grande, el plan la parte. Alternativa descartada: una spec por contexto.

Respuestas de Jorge a las preguntas de la v2 (24/11/2026), ya cerradas (DN = respuesta a PN):
- D10 (P10, espaciado): escala con base de 4 px: **4, 8, 12, 16, 24 y 32 px**, más **64 px solo en el televisor** (margen de su cabecera). Los valores de hoy que no encajan (6, 10, 14, 18, 20 px) se redondean al más cercano, dentro de los 2 px de D4. El relleno de 20 px de la tarjeta pasa a ~~16 o~~ 24 px (v5: por la regla de D20) y se anota como **diferencia aceptada** en la tabla de verificación. Alternativa descartada: conservar los espaciados actuales. (v5: empates y 20/28 px, D20; 44 px del televisor, D19.)
- D11 (P11, escala "cifra"; opción A): **40 px** para el código de equipo y **48 px** para el PIN temporal. Jorge confirma expresamente el salto del código de 34 a 40 px aunque supere los 2 px de D4; se anota como diferencia aceptada. Alternativa descartada: un solo tamaño de 48 px para los dos.

Criterios del planner tras la revisión QA de la v3 (24/11/2026), que concretan lo decidido sin cambiar el aspecto más de 2 px; confirmados por Jorge (24/11/2026):
- D12 (alcance de los tokens, QA10 y QA11): deben ser tokens el **color** (también `rgba()` de sombras y fondos de diálogo), el **tamaño de letra**, el **radio** y el **espaciado** (`margin`, `padding`, `gap`, `inset` y desplazamientos de posición). Los **altos de lo pulsable** también pasan a tokens con nombre, con los valores de hoy: 44 (mínimo táctil), 48 (táctil grande), 56 (barras y filas del buscador) y 30 (compacto, solo en "Resultados" del organizador, por la 009). **No** tienen que ser tokens: anchos y altos de disposición (`width`, `max-width`, `height` de bloques concretos, como la fila de 64 px del televisor o el QR de 160 px), grosores de borde y de foco (1, 1,5, 2, 3 px), márgenes negativos de 1-1,5 px de los botones unidos, `line-height`, sombras salvo su color, y los **puntos de corte** de `@media` (599, 480, 959 px de ancho y 800 px de alto), que CSS no deja escribir con `var()` y se documentan como constantes en un comentario de `styles.css`. `transparent`, `currentColor` e `inherit` no son colores de la paleta y se pueden usar. El círculo (`50 %`) es una forma, como la píldora, y no cuenta como radio. Los radios compuestos (`8px 0 0 8px`) usan el token de 8 px.
- D13 (altos y densidad, QA1 a QA3): cada elemento pulsable **conserva su alto actual** (44, 48, 56 o 30 px) con el token de D12; nada sube de 44 a 48 px ni baja. Los controles compactos de 30 px de la ficha de "Resultados" siguen así por D12 y D38 de la 009. Los componentes compartidos (botones de nivel, registro de la vía, buscador, selector de categorías, lista de clasificación del móvil, QR) **se ven igual en todos sus usos**, también en tamaño (D18 de la 009), y se comprueban en cada contexto donde aparecen. (v7: el alto de cualquier elemento, pulsable o no, manda sobre el redondeo de D20, D23.)
- D14 (logotipo, QA14 y QA4): el logotipo "Klasifika" está fuera de alcance; sus tamaños actuales (24 px en la barra lateral del marco del organizador y en el pie del participante; 40 px en "Acceso" y en la cabecera del televisor; 200 px en la pantalla del logotipo del televisor) pasan a una escala con nombre, **marca**, sin cambiar ningún valor y fuera del límite de D1.
- D15 (tests, QA8 y QA9): los 8 archivos de tests que comprueban estilos o colores siguen comprobando **la misma garantía** (por ejemplo, alto mínimo ≥ 44 px sin alto fijo; botón al 100 % en móvil; diálogo que cabe en pantalla; filas del televisor sin partir línea; QR blanco con módulos negros). El plan decide cómo leerla en su nuevo sitio (el `.css` del componente, la pieza común de `styles.css` o el valor del token), sabiendo que jsdom no resuelve `var()` y que hay que comprobar si `ng test` carga `styles.css`. En el QR, los colores pasan de los atributos `fill` a CSS con las variables del QR (D6), y su test comprueba que se usan esas variables y que sus valores son blanco y negro.
- D16 (qué es "se nota", QA19): en el televisor y en la vía del monitor, "se nota" (RF19) es cualquiera de estas: un tamaño de letra, radio o espaciado que cambia más de 2 px sin estar aceptado en una D; un cambio en las filas por página del televisor; un elemento que cambia de línea, se corta o se mueve de sitio; o un color distinto. Se para, se anota "a revisar" y se consulta a Jorge.
- D17 (tabla de verificación, QA16 y QA19): archivo `specs/013-unificacion-visual/verificacion.md`, una tabla Markdown con las columnas **Pantalla o componente · Tamaño · Estados comprobados · Resultado (igual / diferencia aceptada / a revisar) · Nota (qué cambió y qué D lo acepta) · Comprobado por**. Una fila por cada fila del inventario y cada tamaño de su contexto: el organizador en 1366 × 768 y en 375 × 812 (su maquetación móvil, RF17 de la 006 y RF11 de la 007); el monitor, el participante y la clasificación pública en 375 × 812; el televisor en 1920 × 1080 y 1280 × 720. Los estados van en una columna (por ejemplo, "BORRADOR, EN_CURSO, FINALIZADA"), no en filas aparte.

Respuestas de Jorge a las preguntas de la v4 (24/11/2026), ya cerradas, todas con la opción A (DN = respuesta a P(N−6)):
- D18 (P12, texto base y reparto del móvil): el texto base (`body`) va a **15 px en escritorio** y a **18 px en el móvil** (participante, monitor y clasificación pública). En el móvil, los textos secundarios de 13-14 px van a 13; los títulos de **24 px pasan a 22** y los de **26 px a 28**. Los campos de formulario van a 15 px en escritorio y a **18 px por debajo de 600 px de ancho para todos**, también el organizador (para que el iPhone no amplíe la página). Diferencia aceptada: ~~los textos del móvil que pasan de 15-16 a 18 px (+2 a +3)~~ (v6: el texto base del móvil, de 16 a 18 px; los textos de 15 px se quedan a 15, D22). Alternativas descartadas: texto a 15 en todas partes (B) y 16 como séptimo tamaño (C, choca con D1).
- D19 (P13, televisor): la escala **televisor** es **22, 24, 28, 36, 40, 48, 56, 64 y 160 px** (sustituye a la de D2); "Síguea no teu móbil" pasa de 20 a 22 px (+2) y el resto conserva su tamaño. La escala de espaciado del televisor añade **44 px** (relleno inferior del cuerpo, que interviene en las filas por página) a los 64 de D10. El botón "Pantalla completa" **se queda en su componente**, escrito solo con tokens del televisor, y no es una variante del botón común. **Sin cambios visibles** en el televisor. Alternativa descartada: mantener los 5 valores de D2 y redondear (cambios de 4 a 16 px en la cortinilla y en la cabecera de cada categoría) con el botón como variante del común (B).
- D20 (P14, redondeo de espaciados): los espaciados que no están en la escala se redondean al valor más cercano y, **en empate, hacia arriba**: 10 → 12, 14 → 16, 20 → 24 (también la tarjeta de D10) y 28 → 32. Se **aceptan los +4 px** de 20 → 24 y 28 → 32 en toda la aplicación, anotados como diferencia aceptada. Otros ejemplos con la misma regla: 2 y 3 → 4; 5 → 4; 6 → 8 (empate); 18 → 16. Los grosores de borde y los márgenes negativos de 1-1,5 px no son espaciado (D12). Alternativas descartadas: en empate hacia abajo (B) y hacia abajo en escritorio y hacia arriba en el móvil (C). (v7: excepción cuando el redondeo hacia arriba haría crecer el alto de un elemento, D23.)
- D21 (P15, contenedor del selector de categorías del móvil): pasa de 18 a **14 px** (el radio de las tarjetas), anotado como diferencia aceptada (−4 px). Alternativas descartadas: píldora (B, con dos filas los extremos quedan muy redondeados) y mantener 18 como excepción (C, choca con D3).

Respuesta de Jorge a la pregunta de la v5 (24/11/2026), ya cerrada:
- D22 (P16, textos de 15 px en el móvil; opción B): solo el **texto base** del móvil pasa de 16 a 18 px. Los textos que hoy van a **15 px** en el móvil (etiquetas de puntos "+10 pts" y "Sen facer", subtítulos de "Puntos", textos del registro de la vía y de los resultados del buscador del monitor, textos de "Vías") **se quedan a 15**. Ninguna diferencia de texto del móvil supera los 2 px. Alternativa descartada: pasar todos los textos de 15-16 px del móvil a 18 (A, +3 px en las etiquetas y en la vía del monitor).

Decisiones de Jorge tras la validación final (reviewer), 24/11/2026, ya cerradas:
- D23 (D13 manda sobre D20): cuando redondear hacia arriba un espaciado en empate (D20) haría crecer el **alto** de un elemento (porque el relleno o el margen se aplica arriba y abajo), en ese elemento se usa **relleno asimétrico** para conservar su alto: arriba se redondea hacia arriba y abajo hacia abajo (10 → 12/8, 6 → 8/4, 14 → 16/12). El alto queda exacto y el texto queda unos 2 px por debajo del centro, lo que se acepta. Vale para elementos pulsables y no pulsables. Casos: cabecera del participante (no crece de ~59 a ~70 px), "+ Engadir" y la × de categorías, enlaces y "Pechar sesión" de la barra lateral, fichas (chips) de categoría, filas de la lista de competiciones, pasos de la barra de estados y cabecera de la tabla de "Parellas". El redondeo hacia arriba de D20 sigue valiendo para los espaciados que no cambian el alto (por ejemplo, el relleno lateral de `.boton`); esto se deduce de D20 y Jorge lo confirmó el 25/11/2026. Alternativa descartada: aplicar D20 sin excepción y aceptar que esos elementos crezcan. Nota v7 (24/11/2026, decisión de Jorge): el relleno asimétrico es la regla para los empates de 6, 10 y 14 px, en los que redondear igual arriba y abajo cambiaría el alto 4 px; la cabecera del participante es un caso de la misma idea (un relleno redondeado hacia arriba compensado con otro redondeado hacia abajo). "+ Engadir" de categorías sigue usando el token de alto de 34 px (`--alto-mini`, +1).
- D24 (avisos dentro de tablas): el aviso de la 012 "competición sin finalizar" de la lista de competiciones (texto naranja dentro de una celda) **se queda como texto de color**, sin la caja del aviso de atención, con el color de atención de los tokens. Regla general: dentro de una celda de tabla, un aviso va como texto de color sin caja. Alternativa descartada: meter la caja del aviso de atención en la celda.
- D25 (campo "Nivel" de "Datos básicos"): el campo "Nivel" (hoy a 18 px en escritorio) baja a **15 px en escritorio**, como el resto de campos (−3 px), y en el móvil sigue a 18 px. Se añade a la lista cerrada de diferencias aceptadas de RF18. Alternativa descartada: mantenerlo a 18 px en escritorio como excepción a RF2.

## Requisitos funcionales (EARS)

### Tokens de diseño

- RF1: El cliente deberá definir en los estilos globales, como variables CSS, todos los **colores** que usa la aplicación: la paleta actual de `:root` (con los mismos valores), los colores del aviso de atención, los grises que hoy están sueltos, el rojo oscuro de peligro, los de la marca de estado del participante, los de las sombras y del fondo oscurecido de los diálogos (hoy `rgba(23, 33, 43, …)`) y de la cabecera del participante (`rgba(255, 255, 255, 0.15)`), la paleta del televisor y los del QR, estos dos últimos con su propio prefijo (D6). Ningún archivo de código de `front/src/app` (los `.spec.ts` pueden contener valores esperados) deberá escribir un color en hexadecimal, `rgb()`, `rgba()` ni nombre de color; se permiten `transparent`, `currentColor` e `inherit` (D6, D12).
- RF2: El cliente deberá definir una **escala tipográfica** de 6 tamaños para escritorio y móvil, **13, 15, 18, 22, 28 y 36 px** (D1), y todos los textos de esos contextos, también el texto base de `body`, deberán usar un tamaño de la escala según su papel. El texto base deberá ir a 15 px en escritorio y a 18 px en el móvil; los textos del móvil que hoy van a 15 px deberán quedarse a 15 (D22); en el móvil, los títulos de 24 px pasan a 22 y los de 26 a 28 (D18). Los campos de formulario deberán ir a 15 px en escritorio y a 18 px por debajo de 600 px de ancho, para todos los usuarios, también el organizador, y nunca por debajo de 16 px en el móvil (D1, D18).
- RF3: El cliente deberá definir, también como variables y con nombre, tres escalas aparte, fuera del límite de RF2:
  - **televisor**: 22, 24, 28, 36, 40, 48, 56, 64 y 160 px, solo para el modo pantalla, cumpliendo las medidas de D52 de la 011 y sin cambios visibles (D2, D19);
  - **cifra**: 40 px para el código de equipo y 48 px para el PIN temporal (D11);
  - **marca**: 24, 40 y 200 px, solo para el logotipo "Klasifika", con sus tamaños actuales (D14).
  Ningún otro texto deberá usar estas escalas.
- RF4: El cliente deberá usar solo **3 radios**: 8 px (campos, selector de categorías, elementos pequeños), 10 px (botones y avisos) y 14 px (tarjetas, tablas y diálogos), más la **píldora** (999 px) para etiquetas, la barra de estados y las fichas de categoría y de estado que hoy tienen 20 px, y el **círculo** (`50 %`) para los botones redondos (D3, D12). El contenedor del selector de categorías del móvil deberá usar 14 px (D21).
- RF5: El cliente deberá definir una **escala de espaciado** con base de 4 px, **4, 8, 12, 16, 24 y 32 px**, más **44 y 64 px solo en el modo pantalla del televisor**, y los componentes deberán usar solo esos valores (D10, D19). Los valores actuales que no estén en la escala deberán redondearse al más cercano y, en empate, hacia arriba (10 → 12, 14 → 16, 20 → 24, 28 → 32) (D20), salvo cuando eso haría crecer el alto de un elemento: entonces el relleno deberá ser asimétrico, redondeado hacia arriba arriba y hacia abajo abajo (10 → 12/8, 6 → 8/4, 14 → 16/12), para conservar su alto (D23).
- RF6: El cliente deberá definir como variables con nombre los **altos de lo pulsable**: 44 px (mínimo táctil), 48 px (táctil grande), 56 px (barras y filas del buscador) y 30 px (compacto, solo en "Resultados" del organizador) (D12, D13). Las demás medidas de disposición, los grosores de borde, `line-height` y los puntos de corte de `@media` no tienen que ser variables (D12).

### Piezas comunes

- RF7: El cliente deberá ofrecer en los estilos globales, una sola vez, estas piezas, construidas solo con los tokens de RF1 a RF6 (D7):
  - **botón**: principal, secundario y de peligro; con estado desactivado, foco visible y "pulsado" (`aria-pressed`) comunes;
  - **tarjeta**;
  - **campo de formulario**: etiqueta, campo de texto, desplegable, casilla y mensaje de ayuda o de error;
  - **tabla** (cabecera, filas, fila pulsable);
  - **aviso**: informativo, de atención (el naranja actual), de error y de **éxito** (verde, `--hecho`); dentro de una celda de tabla, el aviso va como texto de color sin caja (D24);
  - **diálogo** (los 4 `<dialog>` actuales: confirmación, eliminar competición, PIN temporal y camisetas, con su fondo oscurecido);
  - **etiqueta** (píldora: "+10 pts", "Sen facer", total, "Empate").
  El **selector de categorías** se queda en su componente compartido, usando solo tokens (D7). El botón "Pantalla completa" del televisor se queda en su componente, escrito solo con tokens del televisor (D19).
- RF8: Cuando un contexto necesite otro tamaño de una pieza (táctil grande de 48 px, botón a todo el ancho, compacto de "Resultados", enlace con aspecto de botón), el cliente deberá resolverlo con **variantes comunes y nombradas** de la pieza, no con modificadores propios de cada componente, y cada elemento deberá quedar con el alto que tiene hoy (D13). Los modificadores actuales (`confirmar`, `camisetas`, `comprobar`, `editar`, `non-intentada`, `volver`, `borrar`, `enlace-boton`, `peligro` repetido…) deberán desaparecer o convertirse en una de esas variantes.
- RF9: Un mismo tipo de pieza deberá verse igual en todas las pantallas del mismo contexto: por ejemplo, el botón secundario de "Parellas" y el de "Datos básicos" son idénticos; el de la vía del monitor y el de "Benvida" son idénticos entre sí (con el tamaño de móvil). Un componente compartido deberá verse igual en todos sus usos (D13).

### Migración

- RF10: Cada componente deberá dejar de redefinir las piezas comunes (por ejemplo, otra `.tarjeta`, otro `.aviso-atencion`, otro `.peligro` u otro estilo de `dialog`) y quedarse solo con los estilos de su propia disposición (rejillas, posiciones, anchos concretos), escritos con los tokens.
- RF11: Los estilos propios de cada componente deberán ir en **un archivo `.css` aparte** del componente; ningún componente deberá conservar `styles:` en su `.ts`, y un componente sin estilos propios no deberá tener archivo `.css` (D5).
- RF12: Al terminar, el CSS de los componentes no deberá contener colores, tamaños de letra, radios, espaciados ni altos de lo pulsable escritos a mano: solo variables de RF1 a RF6, con el alcance de D12.

### Sin cambios funcionales

- RF13: El cliente **no** deberá cambiar ningún texto, ruta, orden de elementos, comportamiento, dato mostrado ni llamada al servidor. Los cambios son solo de aspecto.
- RF14: El cliente deberá conservar las garantías de accesibilidad y uso ya acordadas: elementos táctiles de al menos 44 px en el móvil del participante y del monitor y en el organizador (también en su maquetación móvil), salvo los controles compactos de "Resultados" que la 009 permite más pequeños (D12, D38 de la 009); el alto actual de cada elemento (D13); foco visible con teclado; `aria-pressed` y `aria-current` donde ya están; y el contraste actual o mejor entre texto y fondo.
- RF15: En el televisor, el cliente deberá seguir cumpliendo todas las medidas de D52 de la 011 y las filas por página (10 a 14 en 1920 × 1080; 6 a 9 en 1280 × 720).
- RF16: Todos los tests automáticos del cliente deberán seguir pasando. Los 8 archivos de tests que hoy comprueban estilos o colores deberán seguir comprobando la misma garantía, leída en su nuevo sitio (D5, D15).

### Verificación

- RF17: Cada fila del inventario del Contexto deberá comprobarse contra su boceto (o, si no tiene, contra las pantallas de su mismo contexto) en los tamaños de su contexto (D17), y el resultado deberá anotarse en `specs/013-unificacion-visual/verificacion.md` con el formato de D17, sin capturas (D8). Las pantallas con sesión las comprueba Jorge en una competición de prueba en cada estado (D8).
- RF18: Las diferencias con el aspecto actual o con los bocetos deberán ser de **2 px como mucho** en tamaños, radios y espaciados, además de la unificación de piezas. Solo podrán superar los 2 px las diferencias **confirmadas por Jorge en una D**: relleno de la tarjeta de 20 a 24 px (D10, D20); código de equipo de 34 a 40 px (D11); texto base del móvil de 16 a 18 px (D18, D22); títulos del móvil de 24 a 22 y de 26 a 28 px (D18); espaciados de 20 a 24 y de 28 a 32 px (D20); contenedor del selector de categorías del móvil de 18 a 14 px (D21); campo "Nivel" de "Datos básicos" en escritorio de 18 a 15 px (D25); texto hasta 2 px por debajo del centro en los elementos con relleno asimétrico (D23). Se anotan como "diferencia aceptada" con su D. No deberán cambiar la paleta, la estructura de las pantallas ni la jerarquía visual, en las que mandan los bocetos (D4).
- RF19: Si durante la migración o la verificación una diferencia **se nota** (D16) en el **televisor** o en la **vía del monitor**, entonces el trabajo deberá pararse, anotarse como "a revisar" en la tabla de verificación y consultarse a Jorge antes de seguir (D4).

## Casos límite

- "Datos básicos" con la configuración bloqueada (EN_CURSO): los campos desactivados se ven igual que hoy (fondo gris, texto suave), ahora con un token en vez de `#eef1f3` (RF1, RF13).
- El diálogo "Eliminar competición" del San Granito: el botón "Eliminar" es el botón de peligro común y el diálogo es el diálogo común, con el fondo oscurecido de un token en vez de `rgba(23, 33, 43, 0.55)`; deja de usar `#831e14` propio y el rojo oscuro del estado *hover* pasa a ser un token (RF1, RF7).
- Vía del monitor del B5: "Confirmar" sigue a 48 px y todo el ancho (variante común); "Borrar" y los botones de nivel siguen a 44 px; "Non intentada" marcada se ve "pulsada" como cualquier botón con `aria-pressed` (RF8, RF14, D13).
- Edición del bloque B5 de Rocainómanas en "Resultados" (escritorio): los botones de nivel y el registro son los mismos que en el móvil de Uxía, con el mismo tamaño (D18 de la 009, D13); "Borrar" es el mismo botón de peligro (RF9).
- Ficha de Rocainómanas en "Resultados": los controles de 30 px siguen a 30 px con el token compacto; no suben a 44 (RF6, RF14, D13).
- "Benvida" de Marta: "Comprobar" sigue a 48 px como todo `.boton` dentro del área del participante; no cambia de alto (RF8, D13).
- "Sesión non válida": el enlace "Entrar de novo" con aspecto de botón usa la variante común, no `enlace-boton`; si el componente se queda sin estilos propios, no lleva `.css` (RF8, RF11).
- Aviso naranja de "Abrir inscricións" sin categorías y de "Bloques": los dos son el mismo aviso de atención (RF7, RF10). El de la lista de competiciones (012, competición sin finalizar) está dentro de una celda y se queda como texto naranja sin caja, con el color de atención de los tokens (RF7, D24).
- Cabecera del participante de Marta (~59 px de alto): los espaciados verticales en empate van con relleno asimétrico (arriba hacia arriba y abajo hacia abajo, por ejemplo 10 → 12/8), no los dos hacia arriba, para que no crezca a ~70 px; el texto queda unos 2 px por debajo del centro; igual en "+ Engadir" y la × de categorías, la barra lateral, las fichas de categoría, las filas de la lista, los pasos de la barra de estados y la cabecera de la tabla de "Parellas" (RF5, D13, D23).
- Campo "Nivel" de "Datos básicos": pasa de 18 a 15 px en escritorio, como los demás campos; en el móvil sigue a 18 px. Anotado como diferencia aceptada (RF2, RF18, D25).
- "Ligazón copiada" en la pestaña "Público": usa el aviso de éxito común (RF7, D7).
- Fichas de categoría ("Mixta", "Feminina") y etiqueta de estado de la lista ("En curso"), hoy con radio de 20 px y unos 24-32 px de alto: pasan a píldora, sin cambio visible (RF4, D12).
- Botones redondos de quitar categoría y del interruptor de la clasificación (`50 %`): siguen redondos (RF4, D12).
- Títulos de tarjeta a 20 px ("Vías e monitores", diálogos, ficha del equipo): pasan a 18 px, el tamaño de los títulos de tarjeta en D1 (2 px, dentro de D4) (RF2, RF18).
- Total del equipo en "Puntos" del participante (hoy 19 px) y textos del registro de la vía a 19 px: pasan a 18 px (1 px, dentro de D4) (RF2, RF18).
- `0.85rem` (13,6 px) del formulario de configuración: pasa a 13 px (RF2).
- Logotipo "Klasifika" en "Acceso" (40 px), en el marco y en el pie del participante (24 px): sin cambios, con la escala marca (RF3, D14).
- Nombres largos ("Club de Montaña Morrazo Verticais") en la clasificación del móvil, en la tabla de "Resultados" y en el televisor: se comportan como hoy (dos líneas en el móvil, "…" en el televisor, D23 de la 011) (RF13).
- Televisor en 1920 × 1080: filas a 40 px, nombre de la competición a 64 px, cortinilla del "Bloque de iniciación" con la categoría a 160 px y la competición a 56 px o más (D52 de la 011), "pts" a 24 px o menos junto a puntos de 40 px (60 % como máximo), y la pantalla del logotipo con "Klasifika" a 200 px (escala marca, sin cambios). El título de categoría sigue a 48 px, la páxina a 36 px y el relleno inferior del cuerpo a 44 px; "Síguea no teu móbil" pasa de 20 a 22 px (+2). El relleno lateral de 20 px del botón "Pantalla completa" pasa a 24 px por D20 (solo se ve al mover el ratón) (RF3, RF5, RF15, D19, D20).
- Selector de categorías en "Clasificación" de Marta y en la clasificación pública: el fondo gris que agrupa las categorías pasa de 18 a 14 px de radio; su `margin-bottom` y el relleno de sus botones, de 14 a 16 px (RF4, RF5, D20, D21).
- Texto de "Benvida" y de "Bloques" (hoy 16 px, el del navegador): pasa a 18 px; títulos del móvil de 24 px (nombre en la cabecera del participante, título de las competiciones del monitor) a 22 y de 26 px (bienvenida, clasificación pública) a 28 (RF2, D18).
- Etiquetas "+10 pts" y "Sen facer" de "Bloques" y textos del registro de la vía del B5 en el móvil de Uxía (hoy 15 px): siguen a 15 px, sin cambio (RF2, D22).
- Organizador en "Parellas" a 375 px: el buscador y los desplegables pasan de 16 a 18 px; en escritorio, a 15 px (RF2, D18).
- Relleno lateral de 20 px de `.boton`: pasa a 24 px; los botones son 4 px más anchos, sin cambiar su alto (RF5, D20).
- Televisor en 1280 × 720: las filas siguen a ≥ 28 px y caben entre 6 y 9 por página; el QR, a 120 px (RF15).
- Al abrir el televisor tras la migración, caben 9 filas por página en 1920 × 1080 en vez de 10: "se nota" (D16); se para, se anota "a revisar" y se consulta a Jorge (RF19).
- PIN temporal "4821" del diálogo de "Restablecer PIN": sigue a 48 px; código de equipo `K7M4XQ` en "Entrar": pasa de 34 a 40 px, anotado como diferencia aceptada (RF3, RF18, D11).
- Tarjeta de "Datos básicos" con relleno de 18 × 20 px: pasa a valores de la escala (16 o 24 px), anotado como diferencia aceptada (RF5, D10).
- Cabecera del televisor con margen lateral de 64 px: se mantiene con el valor de 64 px de la escala, que solo usa el televisor (RF5, D10).
- QR en la tarjeta "Público" y en el televisor: sigue blanco con módulos negros para que lo lean los móviles, con los colores de las variables del QR aplicados por CSS, sin `fill="#…"` en la plantilla (RF1, D6, D15).
- Organizador con "Parellas" en el móvil (375 px): los filtros y "Quitar" siguen a 44 px y se comprueban en la fila de 375 × 812 de la tabla de verificación (RF14, RF17, D17).
- `resumen-camisetas.component.spec.ts` comprueba `min-height: 44px` en `.camisetas` leyendo el texto del CSS: si el botón pasa a una variante común con un token, el test sigue comprobando que mide al menos 44 px, leyendo el valor donde quede (RF16, D15).
- `acciones-final.component.spec.ts` comprueba con `getComputedStyle` que el alto mínimo es ≥ 44: si pasa a `var(--…)`, jsdom no lo resuelve y el test debe leer la garantía de otra forma, sin dejar de comprobarla (RF16, D15).
- Pantalla sin boceto ("Público", "Acceso", diálogos): se compara con las pantallas del mismo contexto que sí lo tienen (RF17).

## Fuera de alcance

- Cualquier cambio funcional, de textos o del catálogo (RF13).
- Rediseñar pantallas, cambiar su estructura o su orden, o añadir pantallas nuevas.
- Cambiar la paleta del boceto, la tipografía (Barlow) o el logotipo "Klasifika", también sus tamaños (D14).
- Cambiar los altos de lo pulsable o la densidad de "Resultados" (D13).
- Volver a validar el diseño con Bonobo: solo se le enseña en la próxima reunión (D4).
- Modo oscuro general o temas configurables por organización.
- Bibliotecas externas de componentes o de estilos (Angular Material, Tailwind…) y la skill `design-taste-frontend`.
- Convertir el selector de categorías en pieza común (D7).
- Pantallas de la fase 2 (`MonitorCola`, `Aviso`).
- Rehacer los bocetos o las figuras de la memoria (`bocetos/`).
- Cambios en el servidor.
- Capturas guardadas en el repositorio y tests visuales automáticos por captura (comparación de imágenes); la comprobación de RF17 es manual (D8).

## Criterios de aceptación

- Los estilos globales definen como variables los colores (incluidos los `rgba()`, el televisor y el QR, con su prefijo), la escala tipográfica 13 / 15 / 18 / 22 / 28 / 36, las escalas "televisor" (22 / 24 / 28 / 36 / 40 / 48 / 56 / 64 / 160), "cifra" (40 / 48) y "marca" (24 / 40 / 200), los radios 8 / 10 / 14 más la píldora y el círculo, la escala de espaciado 4 / 8 / 12 / 16 / 24 / 32 (más 44 y 64 solo en el televisor) y los altos de lo pulsable 30 / 44 / 48 / 56 (RF1 a RF6).
- Una búsqueda en los archivos de código de `front/src/app` (sin los `.spec.ts`) no encuentra colores en hexadecimal, `rgb()`, `rgba()` ni nombres de color, ni `font-size`, `border-radius`, espaciados o altos de lo pulsable con píxeles escritos a mano, con el alcance de D12 (RF1, RF12).
- Ningún componente tiene `styles:` en su `.ts`; cada uno con estilos propios tiene su `.css`, y los que no los tienen, ningún archivo (RF11).
- Botón (principal, secundario, peligro), tarjeta, campo, tabla, aviso (informativo, atención, error, éxito), diálogo y etiqueta existen una sola vez en los estilos globales; ningún componente los redefine; los modificadores ad hoc de RF8 ya no existen (RF7 a RF10).
- Cada elemento pulsable mide lo mismo que antes; ninguno baja de 44 px salvo los compactos de "Resultados" (30 px); los componentes compartidos miden lo mismo en todos sus usos (RF6, RF14, D13).
- Los campos del móvil van a 18 px y ninguno baja de 16 px (RF2).
- `npm test` pasa entero; los 8 archivos de tests que comprueban estilos o colores siguen comprobando la misma garantía (RF16, D15).
- `specs/013-unificacion-visual/verificacion.md` tiene una fila por cada fila del inventario y cada tamaño de su contexto, con el formato de D17; no queda ninguna "a revisar" sin respuesta de Jorge; las pantallas con sesión las ha comprobado Jorge en cada estado (RF17, RF19, D8).
- El texto base va a 15 px en escritorio y a 18 px en el móvil; los textos del móvil que iban a 15 px siguen a 15 (D22); los campos, a 18 px por debajo de 600 px para todos (RF2, D18).
- En el televisor no hay cambios visibles de tamaño salvo "Síguea no teu móbil" (20 → 22) (RF3, D19).
- Ninguna diferencia supera 2 px salvo las confirmadas por Jorge en una D y listadas en RF18 (D10, D11, D18, D20, D21, D22, D25), anotadas como "diferencia aceptada" con su D; la paleta, la estructura y la jerarquía coinciden con los bocetos (RF18).
- En el televisor, las medidas de D52 de la 011 y las filas por página se cumplen en 1920 × 1080 y 1280 × 720 (RF15).
- El foco con teclado se ve en todo lo pulsable (RF14).
- Ningún texto, ruta ni comportamiento ha cambiado: los recorridos del San Granito (configurar, inscribir a Rocainómanas, registrar el B5 desde el móvil de Uxía, ver la clasificación en "Resultados", en el móvil de Marta y en el televisor) funcionan igual que antes (RF13).
- El trabajo está en la rama `feature/013-unificacion-visual`, con un commit por tarea en el orden de D9; cada fila del inventario (marcos y componentes compartidos incluidos) está asignada a una tarea del plan.

### Cambios sobre specs anteriores

Las specs anteriores no se editan. Esta spec no cambia ningún requisito funcional; solo sustituye cómo se pintan las pantallas de las specs 001 a 012. Se mantienen expresamente: RF26 de la 002, RF17 de la 006 y RF11 de la 007 (44 px); D12, D18, D38 y RF20 de la 009 (densidad de "Resultados" y componentes compartidos sin cambios de tamaño); D52 y D23 de la 011 (televisor), y los colores del boceto.

### Impacto en la memoria

Esta spec no modifica la memoria; al cerrarla habrá que valorar (`memoria2.md`, apartado de deseño ou implementación do cliente): unha frase sobre o sistema de deseño (variables de cor, escala tipográfica, escalas do televisor, das cifras e da marca, radios, espazado e altos táctiles; pezas comúns) e por que se fixo (coherencia entre pantallas e menos CSS duplicado), coas cifras de antes e despois.

### Códigos de error

Ninguno.

## Revisión QA

Revisión QA de la v3 (reviewer, 24/11/2026), comprobada contra `front/src`:
- **QA1** (44 px frente a la densidad de "Resultados"): corregido; RF14, D13 (30 px compactos).
- **QA2** (48 px del participante sin spec): corregido; se conserva el alto actual de cada elemento, D13; RF6, RF8.
- **QA3** (compartidos entre edición y móvil): corregido; D13, RF9.
- **QA4** (cortinilla): dato corregido; la categoría ya está a 160 px y los 200 px son el logotipo (escala marca, D14). Se quita la frase de "Cambios sobre specs anteriores".
- **QA5** (escala televisor frente a D52): pregunta P13; v5: D19.
- **QA6** (puntos totales a 36 px): dato corregido; el total del equipo está a 19 px y pasa a 18.
- **QA7** (aviso de quenda): corregido; los 19 px reales están en el registro de la vía y en "Puntos".
- **QA8** (tests): inventario corregido (8 archivos, tres mecanismos); D15, RF16.
- **QA9** (QR): corregido; atributos `fill` del SVG y su test; D6, D15.
- **QA10** (alcance de "sin px a mano"): D12, RF6, RF12.
- **QA11** (`rgba`, `transparent`, `currentColor`): D12, RF1.
- **QA12** (radios): círculo, compuestos y 20 px como píldora, D12, RF4; contenedor del selector, P15; v5: D21.
- **QA13** (espaciado): valores de 1-3 px fuera de alcance (D12); empates y 20/28 px, P14; televisor, P13; v5: D20 y D19.
- **QA14** (tipografía): logotipo, D14; `0.85rem` a 13 px; reparto del móvil y texto base de 16 px, P12; v5: D18.
- **QA15** (campos del organizador en móvil): P12; v5: D18.
- **QA16** (tamaños de la verificación): D17.
- **QA17** (botón del televisor): P13; v5: D19.
- **QA18** (criterio de los 2 px): corregido; RF18 y criterios de aceptación.
- **QA19** (nombre de la tabla y "a simple vista"): D16, D17.
- **QA20** (cifras del Contexto): corregido (8 con `.css`, 2 sin estilos, 8 archivos de tests).
- **QA21** (inventario incompleto): tabla completada con marcos, componentes del organizador y del participante, compartidos y estados del televisor; asignación a tareas en el plan (criterios de aceptación).

Correspondencia de los RF de la v3 con los de la v4: RF1→RF1, RF2→RF2, RF3→RF3, RF4→RF4, RF5→RF5, nuevo RF6 (altos), RF6→RF7, RF7→RF8, RF8→RF9, RF9→RF10, RF17→RF11, RF10→RF12, RF11→RF13, RF12→RF14, RF13→RF15, RF14→RF16, RF15→RF17, RF16→RF18, RF18→RF19.

## Preguntas abiertas

Ninguna.

Registro de la pregunta de la v5, respondida por Jorge (24/11/2026), con la propuesta del planner (opción B):
- **P16 (textos de 15 px en el móvil):** ver D22, RF2 y RF18.

Registro de las preguntas de la v4, respondidas por Jorge (24/11/2026), todas con la opción A (propuesta del planner):
- **P12 (texto base y reparto del móvil):** ver D18 y RF2 (alcance de los textos de 15 px: D22).
- **P13 (televisor: escala, relleno y botón):** ver D19, RF3, RF5 y RF7.
- **P14 (redondeo de espaciados intermedios):** ver D20 y RF5.
- **P15 (contenedor del selector de categorías del móvil):** ver D21 y RF4.

Registro de las preguntas de la v2, respondidas por Jorge (24/11/2026):
- **P10 (escala de espaciado):** propuesta aceptada; ver D10 y RF5.
- **P11 (valores de la escala "cifra"):** opción A, con el salto del código de 34 a 40 px confirmado; ver D11, RF3 y RF18.

Registro de las preguntas de la v1, respondidas por Jorge (24/11/2026), todas con la propuesta del planner aceptada (P5 y P8, opción A):
- **P1 (escala tipográfica):** ver D1 y RF2.
- **P2 (excepciones de tamaño):** ver D2 y RF3.
- **P3 (radios):** ver D3 y RF4.
- **P4 (fidelidad):** ver D4, RF18 y RF19.
- **P5 (dónde viven los estilos):** ver D5, RF11 y RF16.
- **P6 (colores que no son tema):** ver D6 y RF1.
- **P7 (piezas adicionales):** ver D7 y RF7.
- **P8 (constancia de la verificación):** ver D8 y RF17.
- **P9 (orden y tamaño de la migración):** ver D9.
