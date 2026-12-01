# Plan - 013-unificacion-visual

Spec: `specs/013-unificacion-visual/spec.md` (v6, aprobada por Jorge el 24/11/2026; v7 con D23 a D25, que afectan a F2 y F3). Plan y tareas aprobados por Jorge el 24/11/2026. Este plan dice CÓMO se implementa y no cambia ningún requisito. Rama: `feature/013-unificacion-visual`, creada desde `develop`.

**Solo cambia el front.** El back, la base de datos, el catálogo (`gl.ts`) y las rutas no se tocan.
- `front/src/styles.css` se reescribe: **tokens** (colores, letra, radios, espaciado y altos) en `:root` y las **piezas comunes** (botón, tarjeta, campo, tabla, aviso, diálogo, etiqueta).
- Los 58 componentes con estilos propios pasan a un `.css` aparte, escrito solo con tokens. Los 50 que hoy tienen `styles:` en el `.ts` cambian a `styleUrl`; los 8 que ya tienen `styleUrl` se reescriben con tokens. `publico` y `marco-participante` siguen sin estilos.
- Hay un **script de comprobación** sin dependencias (`front/scripts/comprobar-estilos.mjs`) y una **ayuda de tests** para leer estilos con tokens (`front/src/app/testing/estilos.ts`).
- Ninguna dependencia nueva. Sin Testcontainers, k6 ni GitHub Actions, y sin la skill `design-taste-frontend`. La memoria del TFC no se toca.

Sigue los patrones del front actual: componentes *standalone*, encapsulación emulada por defecto (`:host` sigue valiendo con `styleUrl`) y tests con Vitest + jsdom (`@angular/build:unit-test`).

## 0. Preguntas para Jorge sobre el plan

La spec no fijaba lo siguiente, y cambia lo que se ve. **Jorge eligió la opción A el 24/11/2026** y aprobó este plan y `tasks.md`; se aplica en T1 y T6. **No quedan preguntas abiertas en el plan.**

- **PB1 - decisión de Jorge (24/11/2026): opción A (letra de los botones y de los textos de 16 px escritos a mano en el móvil).** D22 dice que solo el **texto base** del móvil pasa de 16 a 18 px y que los textos de 15 px se quedan a 15. Pero en el móvil hay textos de 16 px que **no son el texto base**, porque llevan el tamaño escrito:
  - los botones: `.boton` está a 16 px y es el mismo en todas partes, por ejemplo "Comprobar" en "Benvida" o "Confirmar" en la vía de Uxía;
  - la etiqueta del equipo en la cabecera del participante;
  - algunos textos de "Entrar".

  Ni la spec ni las D dicen si van a 15 o a 18. Las dos opciones quedan dentro de los 2 px de D4, pero se ve en todas las pantallas del móvil.
  - **Propuesta (A):** en el móvil (`.area-participante`, que usan el participante, el monitor y la clasificación pública), los botones y los textos de 16 px pasan a **18 px**, como el texto base. Es el tamaño de los botones en el boceto `Main` (18 px).
  - **Alternativa (B):** pasan a **15 px**, como los textos de 15 px de D22.

  El plan está escrito con la propuesta A, que se aplica en T1 (botones) y en T6 (textos). Si Jorge elige la B, solo cambia el valor de `--letra-boton-movil` y de esos textos.

## 1. Decisiones técnicas

### F1. Tokens en `:root` (`front/src/styles.css`)

Nombres en castellano, como las variables actuales. **Ningún valor de color cambia**: cada hexadecimal suelto pasa a una variable con el mismo valor (RF1, D6).

**Colores** (se mantienen los 16 actuales, de `--principal` a `--error-fondo`) y se añaden:

| Variable | Valor | Sustituye a |
| --- | --- | --- |
| `--superficie` | `#ffffff` | los ~30 `#fff` (tarjetas, campos, botón secundario) |
| `--campo-desactivado` | `#eef1f3` | campos desactivados |
| `--atencion`, `--atencion-fondo`, `--atencion-borde` | `#a4561a`, `#fdeedd`, `#f0cfa8` | aviso naranja (styles, formulario, "Parellas", lista) |
| `--error-oscuro` | `#831e14` | *hover* del botón de peligro |
| `--texto-apagado` | `#6b6b6b` | formulario de configuración |
| `--info`, `--info-fondo`, `--neutro`, `--neutro-fondo` | `#1d4f8c`, `#e3eefb`, `#4a5561`, `#eceff2` | marca de estado del participante |
| `--barra-texto`, `--barra-texto-suave`, `--barra-borde`, `--barra-hover`, `--barra-acento` | `#dce3e8`, `#b8c3cc`, `#3b4a58`, `#26323e`, `#7fc7c0` | marco del organizador y del monitor |
| `--fondo-dialogo` | `rgba(23, 33, 43, 0.55)` | `::backdrop` de los 4 diálogos |
| `--sombra-dialogo` | `0 10px 40px rgba(23, 33, 43, 0.35)` | diálogos |
| `--sombra-barra` | `0 2px 6px rgba(23, 33, 43, 0.25)` | cabeceras del monitor y del participante |
| `--sombra-flotante` | `0 2px 8px rgba(23, 33, 43, 0.12)` | ficha del equipo |
| `--sombra-elegida` | `0 1px 4px rgba(23, 33, 43, 0.18)` | selector de categorías |
| `--translucido-claro` | `rgba(255, 255, 255, 0.15)` | etiqueta del equipo en la cabecera del participante |
| `--tv-fondo`, `--tv-tarjeta`, `--tv-texto`, `--tv-suave`, `--tv-naranja`, `--tv-verde`, `--tv-ouro`, `--tv-prata`, `--tv-bronce` | los `--pp-*` actuales | paleta del televisor (D6) |
| `--tv-apagado`, `--tv-fondo-podio` | `#6b7a85`, `#243a48` | sueltos del televisor |
| `--qr-claro`, `--qr-oscuro` | `#ffffff`, `#000000` | `fill` del QR (D6) |

Las sombras se guardan enteras en el token: así su color queda en `styles.css` y la geometría no se repite (D12).

**Letra:**
- escala (D1): `--letra-pequena` 13px, `--letra-base` 15px, `--letra-media` 18px, `--letra-titulo` 22px, `--letra-pantalla` 28px, `--letra-destacada` 36px;
- texto base (D18): `--letra-texto: var(--letra-base)` en `:root`; `.area-participante { --letra-texto: var(--letra-media) }`. `body` y `.area-participante` usan `font-size: var(--letra-texto)`;
- botones del móvil (PB1): `--letra-boton-movil: var(--letra-media)`;
- cifra (D11): `--cifra-codigo` 40px, `--cifra-pin` 48px;
- marca (D14): `--marca-pequena` 24px, `--marca-media` 40px, `--marca-grande` 200px;
- televisor (D19): `--tv-letra-22`, `--tv-letra-24`, `--tv-letra-28`, `--tv-letra-36`, `--tv-letra-40`, `--tv-letra-48`, `--tv-letra-56`, `--tv-letra-64` y `--tv-letra-160`. Llevan el número en el nombre porque cada uno se usa en un solo sitio y así se comprueba de un vistazo contra D52 de la 011.

**Radios (D3, D12, D21):** `--radio-pequeno` 8px, `--radio-medio` 10px, `--radio-grande` 14px, `--radio-pildora` 999px y `--radio-circulo` 50%. Los compuestos se escriben con el token: `var(--radio-pequeno) 0 0 var(--radio-pequeno)`.

**Espaciado (D10, D19, D20):** `--esp-1` 4px, `--esp-2` 8px, `--esp-3` 12px, `--esp-4` 16px, `--esp-6` 24px y `--esp-8` 32px. El número es el múltiplo de 4. Solo para el televisor: `--tv-esp-inferior` 44px y `--tv-esp-lateral` 64px.

**Altos de lo pulsable (D12, D13):** `--alto-compacto` 30px, `--alto-tactil` 44px, `--alto-tactil-grande` 48px y `--alto-barra` 56px. D12 cita estos cuatro, pero hay más altos de controles. Para cumplir D13 (cada elemento conserva su alto) y RF12 (nada escrito a mano), el plan **añade con sus valores de hoy**:
- `--alto-campo` 42px: `input` y `select` globales;
- `--alto-campo-compacto` 36px: campos de categorías, del formulario y el buscador de "Resultados";
- `--alto-mini` 34px: botón `.mini` de categorías y selector de "Resultados".

Ninguno cambia de valor.

**Puntos de corte:** CSS no deja escribirlos con `var()`, así que se quedan escritos y se documentan en un comentario al principio de `styles.css`: 480, 599 y 959 px de ancho y 800 px de alto (D12).

### F2. Redondeo de los valores actuales (reglas para el implementer)

Lo que no esté en la escala se lleva al token según estas reglas. Todo cambio de más de 2 px que no esté en esta lista es un caso de RF19: se para y se consulta.

- **Letra (D1, D18, D22, por su papel):**
  - 12 → 13;
  - 14 → 13 si es secundario (ayudas, cabeceras de tabla, etiquetas pequeñas) y → 15 si es texto o botón;
  - escritorio: 16 → 15, 17 → 18, 19 → 18, 20 → 18 si es título de tarjeta o de diálogo y → 22 si es título de sección, 24 → 22, 26 → 28;
  - móvil: el texto base (16 px sin estilo) → 18; los textos de 15 → 15 (D22); 16 escrito a mano → 18 (PB1); 17 y 19 → 18; 20 → 18 en títulos de tarjeta y → 22 en títulos de pantalla; 24 → 22; 26 → 28;
  - `0.85rem` → 13;
  - casos especiales: PIN temporal 48 → `--cifra-pin`; código de "Entrar" 34 → `--cifra-codigo` (D11); logotipo → escala marca (D14);
  - campos: `--letra-base` y, `@media (max-width: 599px)`, `--letra-media`, para todos (D18); también el campo "Nivel" de "Datos básicos" (`.nivel input`), que pasa de 18 a 15 px en escritorio (D25, spec v7).
- **Radios (D3, D21):** 9 → 10 si es botón y → 8 si es campo o elemento pequeño; 12 → 10 si es botón o aviso y → 14 si es tarjeta; 18 (contenedor del selector del móvil) → 14; 20 → píldora (fichas de categoría, estado de la lista, "Engadir"); 50 % → círculo.
- **Espaciado (D20):** al más cercano y, en empate, hacia arriba: 2, 3 y 5 → 4; 6 → 8; 10 → 12; 14 → 16; 18 → 16; 20 → 24; 28 → 32. **Excepción (D23, spec v7):** si el redondeo hacia arriba en empate haría crecer el alto de un elemento (pulsable o no), en ese elemento se redondea hacia abajo (6 → 4, 10 → 8, 14 → 12…) para conservar su alto: cabecera del participante, "+ Engadir" y × de categorías, enlaces y "Pechar sesión" de la barra lateral, fichas de categoría, filas de la lista de competiciones, pasos de la barra de estados y cabecera de la tabla de "Parellas". No son espaciado (se quedan como están): `0`, los grosores de borde y de foco y los márgenes negativos de 1-1,5 px de los botones unidos (D12).

### F3. Piezas comunes en `styles.css` (RF7 a RF9)

Se mantienen los nombres de clase que ya usan las plantillas y los tests (`boton`, `secundario`, `tarjeta`, `aviso-atencion`, `etiqueta`, `hecha`, `pendente`, `total`, `fila-propia`). Así se tocan pocas plantillas.

- **Botón:**
  - `.boton` (principal): `display: inline-flex; align-items: center; justify-content: center; gap: var(--esp-2); min-height: var(--alto-tactil); height: auto; padding: 0 var(--esp-6); border: 0; border-radius: var(--radio-medio); font-size: var(--letra-base); font-weight: 700; text-decoration: none`.
    - Hoy tiene `height: 44px` fijo. Pasa a `min-height` porque varios botones ya lo sobrescriben así (`acciones-final`, `boton-estado`, cuyos tests exigen `height` distinto de `44px`). Con una sola línea de texto se ve igual.
    - `text-decoration: none` deja usar `<a class="boton">` sin modificador (sustituye a `enlace-boton` y `volver`).
  - `.boton.secundario`: como hoy, con `--superficie`.
  - `.boton.peligro` (relleno rojo, como "Eliminar" del diálogo): fondo `--error`; *hover* con `--error-oscuro`.
  - `.boton.secundario.peligro` (contorno rojo: "Quitar" de monitores, "Borrar resultado"): texto y borde `--error`; *hover* con `--error-fondo`.
  - `.boton[aria-pressed='true']`: fondo `--principal` y texto `--superficie`. Sustituye a `non-intentada.marcada`; la plantilla de `registro-via` añade `[attr.aria-pressed]`, si no lo tiene ya.
  - Variantes:
    - `.boton.grande`: `min-height: var(--alto-tactil-grande); padding: var(--esp-2) var(--esp-4); white-space: normal`. Sustituye a `confirmar`.
    - `.boton.ancho`: `width: 100%`.
    - `.boton.compacto`: `min-height: var(--alto-compacto); padding: 0 var(--esp-3); font-size: var(--letra-pequena)`. Para los controles de 30 px de la ficha de "Resultados".
  - `:disabled`: como hoy.
  - En el móvil: `.area-participante .boton { width: 100%; min-height: var(--alto-tactil-grande); font-size: var(--letra-boton-movil) }`. Hoy ya mide 48 px y ocupa todo el ancho.
  - Desaparecen `confirmar`, `camisetas`, `comprobar`, `editar`, `non-intentada`, `volver`, `borrar`, `enlace-boton` y los `.peligro` locales (RF8). Si una de esas clases solo daba disposición (`align-self`, `white-space: nowrap`), esa regla se queda en el `.css` del componente con un nombre de disposición; por ejemplo, `.camisetas` pasa a `.sin-salto`.
- **Tarjeta:** `.tarjeta` con `--superficie`, `--borde`, `--radio-grande`, `padding: var(--esp-4) var(--esp-6)` (18 → 16 y 20 → 24, D10 y D20) y `gap: var(--esp-3)`. Se borran las redefiniciones de `edicion-bloque` y `competicion-rematada`.
- **Campo:**
  - `input` y `select` globales con `--alto-campo`, `--radio-pequeno`, `--borde-campo`, `--superficie`, `--letra-base` y, por debajo de 600 px, `--letra-media`. Desactivados con `--campo-desactivado`.
  - `label` global con `--letra-pequena` (hoy 13).
  - Nuevas clases `.campo` (`display: flex; flex-direction: column; gap: var(--esp-1)`), `.campo .ayuda` (`--letra-pequena`, `--texto-suave`) y `.campo .error-campo` (`--error`).
  - Se usan donde hoy hay ese mismo patrón con estilos propios: formulario de configuración, alta del equipo, "Entrar" y "Unirme ao equipo". Las plantillas solo cambian clases, no textos ni orden.
  - En `.area-participante`, los campos siguen con `min-height: var(--alto-tactil-grande)` y `--letra-media`.
- **Tabla:**
  - `.tabla` (contenedor: `--superficie`, `--borde`, `--radio-grande`, `overflow: hidden`) y `table.tabla-datos` (cabecera, celdas, `tbody tr:last-child`, `tr.pulsable`), sacados de lo que hoy es `.vista-resultados table.clasificacion`.
  - `table.clasificacion` se queda solo para los anchos de sus columnas (`.pos`, `.puntos`, `.accion`).
  - Se añade `tabla-datos` a la clasificación de "Resultados", a las tablas de "Parellas" y a las de camisetas, si hoy tienen el mismo estilo de cabecera y filas.
- **Aviso:**
  - base común con `:is(.aviso-info, .aviso-atencion, .aviso-error, .aviso-exito)`: `margin: 0; padding: var(--esp-3) var(--esp-4); border: 1px solid; border-radius: var(--radio-medio); font-weight: 600`;
  - `.aviso-atencion`: los tokens de atención;
  - `.aviso-error`: `--error` y `--error-fondo`;
  - `.aviso-exito`: `--hecho` y `--hecho-fondo`;
  - `.aviso-info`: `--principal` y `--principal-claro`;
  - los `.aviso` locales de "Parellas", "Entrar" y el PIN temporal pasan a la clase global que corresponda por su color de hoy, y se borran las redefiniciones de `.aviso-atencion` en `boton-estado`, `bloques`, `clasificacion-participante` y la lista. Los tests que buscan `.aviso-atencion` siguen valiendo.
  - **Excepción (D24, spec v7):** el aviso "competición sin finalizar" de la lista de competiciones está dentro de una celda de tabla y se queda como texto de color sin caja (solo `color: var(--atencion)`, sin fondo, borde, radio ni relleno de la pieza aviso). Regla general: un aviso dentro de una celda de tabla va como texto de color.
- **Diálogo:**
  - `dialog.dialogo`: `border: 0; border-radius: var(--radio-grande); padding: var(--esp-6); box-shadow: var(--sombra-dialogo); max-width: calc(100vw - 32px); max-height: 90vh; overflow: auto`;
  - `dialog.dialogo::backdrop { background: var(--fondo-dialogo) }`;
  - `.dialogo .botones`: `display: flex; justify-content: flex-end; gap: var(--esp-3); flex-wrap: wrap`;
  - los 4 `<dialog>` llevan `class="dialogo"` y se quedan en su `.css` solo con su `width` (por ejemplo, `width: min(560px, calc(100vw - 32px))` en camisetas);
  - `calc(100vw - 32px)` y `90vh` son medidas de disposición, no tokens (D12).
- **Etiqueta:** la de hoy, `:is(.area-participante, .vista-resultados) .etiqueta`, con `--radio-pildora`, `--letra-base` (hoy 15, D22) y padding `var(--esp-1) var(--esp-3)`. **No se hace global sin el contexto**, porque el marco del organizador tiene su propia `.etiqueta` (el rótulo "Organización" de la barra lateral) y la cambiaría. La versión de "Resultados" (hoy 14 px y padding `2px 10px`) queda con `--letra-base` (+1, F2) y padding `var(--esp-1) var(--esp-3)` (2 → 4, 10 → 12): pasa a medir igual que la del móvil, así que se borra la regla propia `.vista-resultados .etiqueta`.
- **Selector de categorías:** se queda en `selector-categorias.component.css` (D7), con tokens y radio `--radio-grande` (D21).

### F4. Estilos de cada componente (RF10 a RF12, D5)

Para cada componente:
1. crear `<nombre>.component.css` junto al `.ts`;
2. pasar el CSS de `styles:` a ese archivo y cambiar `styles:` por `styleUrl: './<nombre>.component.css'`;
3. borrar lo que ya da la pieza común y cambiar en la plantilla las clases de RF8;
4. llevar cada valor a su token según F2;
5. si el archivo queda vacío, borrarlo y no poner `styleUrl` (por ejemplo, posiblemente `sesion-non-valida` y `qr`, que se queda con `:host` y `svg`).

Los 8 componentes con `styleUrl` (marco, acceso, entrada, categorías, competición, formulario, "Parellas" y lista) solo hacen los pasos 3 y 4.

**QR (D6, D15):** en la plantilla, `fill="#ffffff"` → `class="qr-fondo"` y `fill="#000000"` → `class="qr-modulo"`. En `qr.component.css`: `.qr-fondo { fill: var(--qr-claro) } .qr-modulo { fill: var(--qr-oscuro) }`. La propiedad CSS `fill` sí admite `var()`, el atributo no.

**Televisor:** los `--pp-*` de `:host` se borran y el componente usa `--tv-*`. Las variables calculadas `--pp-fondo-fila` y `--pp-podio` pasan a llamarse `--tv-fondo-fila` y `--tv-podio` y se quedan locales: no son colores, apuntan a tokens. Los altos de disposición (cabecera 176, `.titulo` 72, `.fila` 64, QR 160/120) se quedan como están; `.fila` tiene que seguir midiendo lo mismo que `ALTO_FILA = 64` del `.ts`. Rellenos:
- `.cabecera` y `.texto-grande`: `0 var(--tv-esp-lateral)`;
- `.cuerpo`: `var(--esp-1) var(--tv-esp-lateral) var(--tv-esp-inferior)`;
- `.fila`: `0 var(--esp-6)`.

El botón `.control` se queda en el componente con tokens del televisor: `--tv-letra-22` (antes 20, "Síguea" y botón: +2), `--radio-pequeno`, `--alto-tactil` y padding `0 var(--esp-6)` (20 → 24, D20).

### F5. Ayudas de comprobación

- **`front/scripts/comprobar-estilos.mjs`** (Node, sin dependencias; `npm run estilos -- [rutas…]`, sin rutas revisa `src/app` y `src/styles.css`). Escribe `archivo:línea: regla` y termina con código 1 si encuentra algo:
  - `styles:` en un `.component.ts`;
  - en `.ts` que no son `.spec.ts` y en `.css` (en `styles.css`, fuera del bloque `:root`): `#[0-9a-f]{3,8}`, `rgb(`, `rgba(` y los nombres de color (`white`, `black`, `red`…);
  - en `.css`: `font-size`, `border-radius`, `margin*`, `padding*`, `gap`, `row-gap`, `column-gap`, `inset`, `top`, `right`, `bottom`, `left`, `min-height` y `height` de controles con un número en `px`, `rem` o `em`, salvo `0`, los márgenes negativos de 1-1,5 px y las líneas marcadas con `/* medida */` (medidas de disposición de D12, como la fila de 64 px del televisor). `width`, `max-*`, `line-height`, bordes, `outline*`, sombras y `@media` no se revisan (D12).

  En `package.json`: `"estilos": "node scripts/comprobar-estilos.mjs"`.
- **`front/src/app/testing/estilos.ts`:**
  - `textoEstilosGlobales(): string`: el texto de `src/styles.css` (cómo se carga: riesgo R2);
  - `token(nombre: string): string`: el valor de `--nombre` en el `:root` de ese texto;
  - `px(el: Element, propiedad: string): number`: `getComputedStyle(el).getPropertyValue(propiedad)`; si es `var(--x)` o `var(--x, y)`, lo resuelve con `token` (de forma recursiva) y devuelve el número;
  - `textoEstilosComponente(): string`: lo que hoy hacen los tests a mano (unir los `<style>` del documento).
- **`front/src/app/estilos-globales.spec.ts` (nuevo):** comprueba los valores de los tokens de F1 (escala 13/15/18/22/28/36, televisor, cifra, marca, radios, espaciado y altos, `--qr-claro` blanco y `--qr-oscuro` negro), que cada pieza de F3 aparece **una sola vez** en `styles.css`, que `.boton` tiene `min-height: var(--alto-tactil)` y que `--alto-tactil` vale 44px (RF1 a RF7, RF14).

## 2. Tests (D15, RF16)

Cada test sigue comprobando **la misma garantía**:

| Archivo | Hoy | Después |
| --- | --- | --- |
| `herramientas-parejas.component.spec.ts` | expresión regular `min-height:\s*44px` en `select`, `.filtro` y `.quitar`; bloque `@media (max-width: 599px)` | la misma expresión con `min-height:\s*var\(--alto-tactil\)`, más `token('alto-tactil') === '44px'`; el bloque `@media` no cambia (los puntos de corte se quedan escritos) |
| `resumen-camisetas.component.spec.ts` | `.camisetas` con `min-height: 44px` y sin fondo ni radio; `dialog` con `calc(100vw - 32px)`, `90vh` y `overflow: auto`; `@media (max-width: 599px)`; `.total` en negrita; selector `button.camisetas` | el botón tiene `boton` y no `secundario`, y `px(boton, 'min-height') >= 44`; el `dialog` tiene la clase `dialogo` y en `textoEstilosGlobales()` la regla `dialog.dialogo` lleva `calc(100vw - 32px)`, `90vh` y `overflow: auto`; `@media` y `.total` como hoy; el selector pasa a buscar el botón por su texto |
| `boton-estado.component.spec.ts` | texto del `@media (max-width: 480px)` con `.boton{width:100%}`; `getComputedStyle` alto mínimo ≥ 44 y `height` distinto de `44px` | el `@media` no cambia; `px(boton, 'min-height') >= 44` y `height` distinto de `44px` |
| `acciones-final.component.spec.ts` | `position`; alto mínimo ≥ 44 y `height` distinto de `44px` | `position` igual; alto con `px` |
| `monitores.component.spec.ts` | `display: grid`; `marginTop` distinto de `28px` | `display` igual; `px(columnas, 'margin-top')` distinto de 28 (pasa a 32, D20) |
| `navegacion-competicion.component.spec.ts` | `cursor`, `white-space`, `flex-shrink`; alto mínimo ≥ 44 | los demás igual; alto con `px` |
| `pantalla-publica.component.spec.ts` | `max-width` distinto de `150px`; `white-space: nowrap` | sin cambios |
| `qr.component.spec.ts` | atributos `fill` `#ffffff` y `#000000` | el primer `rect` tiene la clase `qr-fondo` y los demás `qr-modulo`; `textoEstilosComponente()` contiene `fill: var(--qr-claro)` y `fill: var(--qr-oscuro)`; `token('qr-claro')` es `#ffffff` y `token('qr-oscuro')` es `#000000` |

Además:
- los tests que buscan por las clases que desaparecen (`button.camisetas` en `herramientas-parejas` y `parejas`, `button.confirmar` en `registro-via`, `a.volver` en `parejas`) pasan a buscar por el texto del catálogo (`GL[...]`), como ya hacen los demás. Solo cambia el selector;
- `registro-via.component.spec.ts`: "Non intentada" marcada tiene `aria-pressed="true"`;
- no se añaden tests visuales (fuera de alcance).

## 3. Riesgos

- **R1. Filas por página del televisor (RF15).** El cálculo depende de `ALTO_FILA = 64` y de la altura que queda para `.zona` (cabecera 176, título 72, relleno 4 + 44). Todos esos valores se quedan igual (F4). El único cambio de tamaño es "Síguea" (20 → 22), que está en la cabecera, cuya altura es fija. Comprobación: los tests actuales de filas por página de `pantalla-publica.component.spec.ts` siguen en verde y, a mano, en 1920 × 1080 (10 a 14 filas) y en 1280 × 720 (6 a 9). Si cambia el número de filas, es RF19: se para.
- **R2. Estilos globales en los tests.** No está comprobado que `@angular/build:unit-test` cargue `src/styles.css`, y jsdom no resuelve `var()` en `getComputedStyle`. **Lo primero que hace T1** es comprobar cuál de estas dos funciona, en este orden, para `textoEstilosGlobales()`:
  1. que `document.styleSheets` ya contenga `styles.css`, porque el constructor usa las opciones de `build`;
  2. leer el archivo con `readFileSync` de `node:fs` (los tests de Vitest corren en Node).

  Si ninguna funciona, se para y se consulta. `px()` no depende de que jsdom resuelva variables: las resuelve con el texto.
- **R3. Componentes compartidos (D13).** Botones de nivel, registro de la vía y buscador (T5) se usan también en la edición de "Resultados" (T4); selector de categorías y lista de clasificación del móvil (T6), en la clasificación pública; QR (T4), en el televisor (T7). Se migran **una sola vez** y se comprueban en todos sus usos. Hasta T5, la edición de "Resultados" mezcla piezas nuevas con los componentes compartidos aún sin migrar; se ve igual que hoy.
- **R4. T1 cambia todas las pantallas a la vez.** Cambiar `.boton`, `.tarjeta`, el texto base y los campos en `styles.css` se nota en todo, antes de que cada componente se migre. Es lo esperado (D18, D20, PB1), pero los componentes que sobrescriben esas piezas siguen con su valor local hasta su tarea. Por eso la verificación final (T8) se hace al terminar todo, no tarea a tarea.
- **R5. `.boton` pasa de `height` fijo a `min-height` + `inline-flex`.** Un botón con texto largo en un sitio estrecho podría ocupar dos líneas donde hoy se corta, y un `<a class="boton">` cambia de `inline` a `inline-flex`. Se revisa en la verificación y, si se nota en la vía del monitor, es RF19.
- **R6. Presupuesto de estilos por componente** (`anyComponentStyle`: aviso a 4 kB, error a 8 kB en producción). Pasar a `.css` no cambia el tamaño y los tokens lo reducen. `npx ng build` tiene que seguir sin errores.
- **R7. Clases con dos significados.** `.etiqueta` (pieza y rótulo del marco) y `.aviso` local en tres componentes: ver F3. No se crea ninguna clase global con un nombre que ya use un componente con otro significado.

## 4. Verificación (RF17 a RF19, D8, D16, D17)

- **Cada tarea**, en su informe:
  - `npm run estilos -- <archivos de la tarea>` sin avisos;
  - `cd front && npm test` en verde;
  - `npx ng build` sin errores;
  - una lista de los cambios de más de 2 px que haya hecho, cada uno con su D (D10, D11, D18, D20, D21, D22 o PB1). Si aparece otro, o algo "se nota" según D16 en el televisor o en la vía del monitor, para y lo consulta (RF19).
- **T8** crea `specs/013-unificacion-visual/verificacion.md` con el formato de D17:
  - una fila por cada fila del inventario de la spec y por cada tamaño de su contexto: organizador en 1366 × 768 y 375 × 812, móvil en 375 × 812 y televisor en 1920 × 1080 y 1280 × 720;
  - la columna "Nota" ya rellena con las diferencias esperadas de esa pantalla y su D;
  - "Resultado" y "Comprobado por" vacíos, para Jorge, que inicia sesión él mismo y lo prueba en una competición de prueba en cada estado (D8);
  - al final, `npm run estilos` sin rutas, sobre todo el front.

## 5. Qué RF cubre cada parte

| Parte | RF |
| --- | --- |
| F1 tokens | RF1 a RF6 |
| F2 redondeo | RF2, RF4, RF5, RF18 |
| F3 piezas | RF7 a RF9, RF14 |
| F4 componentes | RF10 a RF13, RF15 |
| F5 y apartado 2 (tests) | RF12, RF16 |
| Apartado 4 y T8 | RF17 a RF19 |
