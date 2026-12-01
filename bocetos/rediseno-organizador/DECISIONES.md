# Rediseño de las vistas del organizador: boceto B17

Estado: **boceto en discusión**, todavía sin spec. Sirve de punto de partida para la futura spec 014 (rediseño del organizador). No cambia ningún requisito por sí mismo.

## Archivos

| Archivo | Para qué sirve |
| --- | --- |
| `B17-Activas-finalizadas.html` | **Versión elegida.** Lista de competiciones con el muro grafito deportivo y el formulario "Nova competición" desplegable. Se abre con doble clic. Botón « / » para plegar la barra; en la dirección, `?sinActivas` (estado vacío), `?largas` (25 filas más en Finalizadas), `?formulario` (bloque abierto) y `?erro` (bloque con el error de la fecha). |
| `B18-Datos-basicos.html` | Interior de la competición: San Granito 2027 en "Inscrición aberta", apartado Datos básicos. Datos de ejemplo. |
| `B19-Vias-monitores.html` | Interior de la competición: apartado Vías e monitores de San Granito 2027. Nombres de monitores ficticios. |
| `B20-Parellas.html` | Interior de la competición: apartado Parellas de San Granito 2027, con 24 equipos ficticios. `?novo` abre el formulario de nuevo equipo y `?creado` muestra el aviso de equipo creado. |
| `B21-Publico.html` | Interior de la competición: apartado Público de San Granito 2027. `?finalizada` muestra "Publicar clasificación" y `?caducada`, la ligazón caducada. |
| `B23-Resultados.html` | **Versión elegida** para Resultados (sustituye al B22, descartado y borrado; está en git, 94aca7c): el funcionamiento de la app actual (clasificación → ficha del equipo → edición de una prueba) con el estilo del B18. `#equipo=Top%20ou%20Nada` abre la ficha y `&proba=B3` o `&proba=V2`, la edición. `?finalizada` muestra la competición FINALIZADA con la clasificación sin publicar y `?finalizada&publicada`, ya publicada. Datos ficticios (los del B22). |
| `B24-Acceso.html` | **En discusión.** Las dos puertas de entrada con el estilo muro: Acceso (organización y monitores) y Código (participantes). Abre en la del código; `?acceso` abre la de usuario y contraseña y `?erro` muestra los errores. Por debajo de 600 px, versión móvil. |
| `B25-Participante-Bloques.html` | **En discusión.** Primera vista de móvil: Bloques del participante (Alba Bouzas, Top ou Nada), con la cabecera, la barra inferior y el estilo base del móvil. `?senConexion` muestra el aviso. En un PC se ve centrado a 430 px. |
| `B26-Participante.html` | **En discusión.** El resto del participante en el móvil, con la base del B25: Vías (por defecto), `?puntos`, `?clasificacion` (la barra inferior cambia de pantalla; Bloques lleva al B25), `?benvida` (inscripción abierta) y `?oculta` (clasificación oculta). |
| `B27-Monitor.html` | **En discusión.** El monitor en el móvil o la tablet, con el estilo unificado del B25 y B26: elegir la competición (por defecto), `?vias` (sus vías en ella), `?buscar` (buscar el equipo en una vía) y `?rexistro` (registrar la vía de un equipo). Se ve hasta 600 px de ancho. |
| `B28-Monitor-tablet.html` | **En discusión.** El monitor en la tablet (768-1180 px, vertical u horizontal): competiciones y vías en rejilla y, dentro de una vía, la búsqueda a la izquierda y el registro a la derecha. `?vias`, `?via` y `?rexistro`. |
| `B29-Entrada.html` | **En discusión.** Los pasos del participante después del código, con el estilo del B24: el equipo y sus opciones (por defecto), `?unirse`, `?xaestou`, `?pinnovo` y `?sesion` (ya hay sesión en este móvil). |
| `B30-Clasificacion-publica.html` | **En discusión.** La clasificación pública en el móvil (`/p/:codigo`), sin sesión, con el estilo unificado del móvil. En directo por defecto; `?final`, `?oculta`, `?nonempezou`, `?caducada` y `?senconexion`. |
| `B31-Borrador-paso1.html` | **En discusión.** La competición en BORRADOR, paso 1 (datos básicos, categorías, bloques y vías), hecho a partir del B18. |
| `B32-Borrador-paso2.html` | **En discusión.** La competición en BORRADOR, paso 2 (vías y monitores), hecho a partir del B19. |
| `B33-Dialogos.html` | **En discusión.** Los diálogos de confirmación del organizador en el PC, sobre el B18: "Empezar competición", ⋯ > "Eliminar competición" y, con `?finalizar`, "Finalizar". `?empezar` y `?eliminar` los abren al cargar. |
| `B34-Monitores.html` | **En discusión.** La página "Monitores" de la organización (barra lateral): añadir, cambiar la contraseña y eliminar. |
| `textura-muro.webp` | Baldosa de 128 px (18 KB) con la rugosidad, transparente: sombras negras y brillos blancos. La usa el B17. |
| `generar_textura.py` | Script que genera la baldosa (Playwright + filtros SVG). Los parámetros (grano, relieve, luz, intensidad) están arriba del todo. |
| `../../paleta/paleta.png` | Paleta de colores de paneles de muro (Walltopia). |
| `../../paleta/madera.PNG` | Paleta de madera de los paneles (descartada en el B12). |

**Bocetos descartados (B6-B16)**: se borraron de la carpeta, pero siguen en el historial de git. El B6 está en el commit `fcc69e4` y del B7 al B16 en `cd5361d`. Para recuperar uno, por ejemplo el B14:

```
git show cd5361d:bocetos/rediseno-organizador/B14-Activas-finalizadas.html > B14-Activas-finalizadas.html
```

Las referencias a "B9", "B12", etc. de este documento explican de dónde viene cada decisión.

Lienzo con todas las propuestas (A, B, C, B2…B6), privado en la cuenta de Jorge: https://claude.ai/artifact/HEr4eRUFYz4LJAp7VrrSoE

## Por qué se rediseña

Diagnóstico de las vistas actuales del organizador (25/11/2026):

- La barra lateral ocupa 221 px para un solo enlace ("Competicións").
- La cabecera de la competición se come el 41 % de la pantalla (unos 370 de 900 px) antes del contenido: volver, nombre, fecha, barra de estados no pulsable y pestañas.
- Todo son tarjetas blancas redondeadas sobre gris, con píldoras y 7 tamaños de letra: aspecto de "diseño IA" y de parches.
- Parellas: cinco acciones de texto por fila, en tres colores.
- Ficha de equipo: dos botones de "Volver" apilados.

## Decisiones tomadas

### Barra lateral
- Logo "Klasifika" y debajo **"Bonobo"** (`ORGANIZACION.nombre`), sin la etiqueta "Organización".
- Enlaces: **Competicións** y **Monitores**. Los monitores son de la organización, no de cada competición.
- Abajo: **icono de salir + "Pechar sesión"**. Plegada, solo el icono. Sin círculo de iniciales ni nombre de usuario.
- Sin el acceso directo "Agora mesmo".
- **Fija a toda la altura de la ventana**; el contenido se desplaza a su lado.
- **Plegable** con « / » (216 px ↔ 64 px, solo iconas con `title`). **Al plegarla, el contenido ocupa todo el ancho que queda**: es como tiene que funcionar en la app, aunque la maqueta no sea responsive.

### Identidad visual: el muro de escalada como fondo
- **El fondo de toda la web es un muro**: volúmenes facetados con colores de la paleta de paneles (Graphite `#424242`, Capri Blue `#1f4f63`, Silver `#737373` y un triángulo Turquoise `#2498a2`), rugosidad de la resina y la rejilla de agujeros de los T-nuts (`radial-gradient`). Las facetas y los T-nuts, con CSS y SVG.
- **Formas del muro (B10): franjas de color.** El B9 (paneles en cuadrícula + volúmenes) no convenció. El B10 sigue las fotos de muros Walltopia:
  - Base clara (Off-white ajustado a `#ecebe6`: la muestra de `paleta.png` sale más oscura por la luz de la foto) con facetas muy suaves: cambios de inclinación arriba y abajo, y juntas casi invisibles.
  - **Dos franjas en diagonal** que bajan, se quiebran y suben: Turquoise `#2498a2` (120 px) y Graphite `#424242` debajo (90 px, solapando para que no quede un hilo blanco en las quiebras). A la derecha se separan: la turquesa sigue baja y la gris sube. Van por la mitad de abajo, lejos de los títulos.
  - T-nuts pequeños cada 40 px en tresbolillo, en todo el muro. Rugosidad muy suave en la base clara (0,12), porque sobre blanco se nota mucho más.
  - **Sin volúmenes ni presas** por ahora.
  - **El muro ya no escala con la ventana**: es un lienzo fijo de 2560 × 1440 px anclado arriba a la izquierda. Con una pantalla más grande se ve más muro, no un muro más grande.
  - **Con base clara cambia el texto**: títulos oscuros sin sombra, botón "Nova competición" Black con texto blanco y sombra de tablas más ligera. El velo oscuro solo se usa en la base oscura.
  - **Base blanca descartada como única opción**: las tablas, también blancas, se funden con el muro. El B11 compara cuatro bases de la paleta (colores sacados de `paleta.png`, sin ajustar):

    | Base | Franjas | Títulos | Contraste títulos | Contador ("2", "3") | Tabla blanca frente a la base |
    | --- | --- | --- | --- | --- | --- |
    | Light Grey `#acacac` | Turquoise + Graphite | Oscuros `#17212b` | 7,2:1 | 5,3:1 | 2,3:1 |
    | Pebble `#a89d8c` | Turquoise + Graphite | Oscuros `#17212b` | 6,1:1 | 4,5:1 (justo) | 2,7:1 |
    | Capri Blue `#1f4f63` | Turquoise + Off-white | Blancos | 8,9:1 | 6,9:1 | 8,9:1 |
    | Graphite `#424242` | Turquoise + Black | Blancos | 10,0:1 | 7,8:1 | 10,0:1 |

    Contrastes calculados con la fórmula WCAG sobre la base lisa (sin rugosidad ni T-nuts). En las bases claras, el contador pasa a `#2d3742`: con el `#4a5561` anterior, sobre Light Grey se quedaba en 3,4:1.
  - **Juntas conectadas**: cada junta va de borde a borde del lienzo (dos pliegues casi horizontales y verticales cada 640 px), así que todas se cortan entre sí y ninguna acaba en mitad del muro. Van por encima de las franjas, como en un muro pintado.
  - **Sin velo**: ya no hay texto sobre Silver ni Turquoise, y en todas las bases los títulos pasan de 4,5:1 sin él. Es una capa menos que pintar.
  - **Bases de madera (B12)**, con colores sacados de `madera.PNG`: clara `#ebd6b0` y oscura `#9e754a`.
    - `madeira`: base clara con franjas Turquoise y Graphite. Títulos oscuros a 11,5:1. La tabla blanca contra la base da solo 1,4:1: se separan por el tono cálido y la sombra.
    - `madeira-mixta`: igual, pero con la franja inferior de madera oscura en lugar de Graphite.
    - `madeira-escura`: base oscura con franjas Turquoise y madera clara, títulos blancos. La madera oscura de la paleta es un tono medio que no llega a 4,5:1 ni con blanco (4,1) ni con oscuro (3,9), así que está **oscurecida un 10 %** (`#8e6943`, 4,9:1 con blanco). Es un ajuste, no el color de la paleta.
    - Con la rugosidad de resina, la madera parece corcho: los paneles de madera son lisos y con veta. Si se elige madera, habría que quitar la rugosidad y valorar una baldosa de veta (otra imagen pequeña).
  - **Madera descartada** (B12): no gustó.
  - **Títulos blancos**: lucen más que los oscuros, así que se buscan bases oscuras. Capri Blue es la que mejor queda del B11, sin llegar a convencer. El B13 prueba bases oscuras **aunque no sean de la paleta**, todas con las mismas franjas (Turquoise y Off-white) para comparar solo el fondo:

    | Base | Color | Títulos blancos | Contador `#dce3e8` | Turquoise frente a la base |
    | --- | --- | --- | --- | --- |
    | Petróleo | `#123d4c` | 11,7:1 | 9,0:1 | 3,4:1 |
    | Capri Blue (paleta) | `#1f4f63` | 8,9:1 | 6,9:1 | 2,6:1 |
    | Noche | `#1d2b4f` | 13,9:1 | 10,7:1 | 4,0:1 |
    | Bosque | `#1d4036` | 11,4:1 | 8,8:1 | 3,3:1 |
    | Berenjena | `#3b2643` | 13,6:1 | 10,5:1 | 3,9:1 |
    | Pizarra | `#2b3440` | 12,6:1 | 9,7:1 | 3,7:1 |
    | Terracota | `#6b3226` | 10,0:1 | 7,7:1 | 2,9:1 |

    La última columna mide cuánto resalta la franja turquesa: en las bases azules y verdes se funde más (mismo tono); en noche, berenjena y terracota destaca más.
  - **Combinaciones de fondo y franjas (B14)**: también cambian las franjas, para buscar parejas que combinen con el fondo. Ninguna lleva texto encima de las franjas, así que su contraste solo importa para que destaquen:

    | Combinación | Fondo | Franja gruesa | Franja fina | Títulos blancos | Franja gruesa / fondo | Entre franjas |
    | --- | --- | --- | --- | --- | --- | --- |
    | noite-coral | `#1d2b4f` | coral `#e8735a` | crema `#f2e6d0` | 13,9:1 | 4,7:1 | 2,4:1 |
    | noite-ceo | `#1d2b4f` | Sky Blue `#2d8ebc` | Off-white `#ecebe6` | 13,9:1 | 3,8:1 | 3,1:1 |
    | petroleo-coral | `#123d4c` | coral `#ef8a74` | arena `#e9dcc0` | 11,7:1 | 4,8:1 | 1,8:1 |
    | bosque-menta | `#1d4036` | menta `#7fcfae` | crema `#f2e6d0` | 11,4:1 | 6,2:1 | 1,5:1 |
    | berenxena-rosa | `#3b2643` | rosa `#e58fb0` | turquesa `#2ec4b6` | 13,6:1 | 5,8:1 | 1,1:1 |
    | lousa-lima | `#2b3440` | lima `#d9e36a` | gris claro `#c9d1d9` | 12,6:1 | 9,1:1 | 1,1:1 |
    | terracota-salvia | `#6b3226` | arena `#e9c99a` | salvia `#8fae8b` | 10,0:1 | 6,3:1 | 1,5:1 |
    | grafito-deportivo | `#2a2a2e` | Sky Blue `#2d8ebc` | lima `#b5d334` | 14,3:1 | 3,9:1 | 2,2:1 |
    | indigo-ceo | `#253a71` | Sky Blue `#2d8ebc` | Off-white `#ecebe6` | 10,9:1 | 3,0:1 | 3,1:1 |

    - En berenxena-rosa y lousa-lima, las dos franjas tienen casi la misma luminosidad (1,1:1) y solo se separan por el tono: quien no distinga bien los colores puede verlas como una sola. No es un problema de accesibilidad (son decoración), pero pierden fuerza.
    - Coral y Melon (enlace activo de la barra) son de la misma familia cálida. Hay que vigilar que la franja no compita con la barra.
  - **Elegida: grafito deportivo** (B15). Fondo grafito `#2a2a2e`, franja gruesa Sky Blue `#2d8ebc` y franja fina lima `#b5d334`, con títulos blancos (14,3:1). El grafito y el lima no son de la paleta de paneles, y Sky Blue sí. Hay que enseñárselo a Bonobo.
- **Formas del muro (B9, descartado): paneles + volúmenes.** Las facetas grandes del B6-B8 se descartan por demasiado aleatorias. En su lugar:
  - Cuadrícula de paneles de 1,2 × 2,4 m (180 × 360 px) con junta (línea oscura y un fino brillo al lado). Casi todos Graphite, con un bloque Capri Blue a la izquierda y Silver arriba a la derecha.
  - T-nuts cada 20 cm en tresbolillo, **dentro de cada panel** y sin tocar las juntas (un `<pattern>` del tamaño del panel).
  - Dos volúmenes (pirámides de base triangular): uno Turquoise grande abajo a la derecha y uno Capri Blue pequeño abajo, lejos de los títulos. Con luz desde arriba a la izquierda: cara de arriba clara, cara derecha en sombra y sombra proyectada sobre el panel.
- **Rugosidad suave** por defecto (opacidad 0,4 de la baldosa).
- **Rendimiento primero.** La rugosidad es una **imagen WebP pequeña que se repite** (`textura-muro.webp`, 128 px, 18 KB), no un filtro SVG. Se calcula una vez con `generar_textura.py` (ruido iluminado desde arriba a la izquierda) y el navegador solo la repite. Es la única imagen del fondo. El filtro `feTurbulence` a pantalla completa del B6/B7 se descarta: se recalcula por cada píxel de la pantalla (unos 8 millones en 4K).
  - Es transparente para ir encima de cualquier color sin modos de fusión. Con 256 px pesaba entre 69 y 97 KB; reducir la baldosa y los niveles de transparencia la dejó en 18 KB.
  - El muro sigue en `position: fixed` (nunca `background-attachment: fixed`, que repinta en cada scroll).
  - Medido con Playwright (Chromium sin ventana, CPU 6× más lenta, scroll de 28 filas): B7 y B8 a 60 fps (mediana 16,7 ms por fotograma). El scroll no notaba el filtro porque el muro fijo se pinta una vez; la ganancia está en la primera carga y al cambiar el tamaño de la ventana. Falta medirlo en Chrome real (F12 → Performance).
- La barra lateral es un panel Black semitransparente encima del muro.
- **Un solo formato de tabla en todas las vistas: el de Activas y Finalizadas** (`.taboa`, `.fila`, `.fila.cab`). Panel blanco con borde `#dfe4ea` y esquinas de 10 px, sin margen interior; cabecera gris de 40 px y 13 px; filas de 60 px con 20 px de margen lateral y líneas de borde a borde; **sin negrita en ninguna columna**; **todas las filas miden lo mismo (61 px) y la última se cierra con su propia línea**, como las demás. Si la tabla está en una tarjeta estirada (para igualar alturas) y queda espacio libre hasta el pie (botones, "Xestionar monitores"), ese espacio va en blanco y sin más líneas: el pie no lleva línea encima. Antes, el hueco parecía parte de la última fila (Diego Varela, "3.º intento ou máis") (se probó el primer dato en negrita, 17 px, y no convenció). Aplicado en B17 (Activas, Finalizadas), B18 (puntos de Bloques y de Vías; Categorías no, ver abajo) y B19 (Vías, Monitores); medido con Playwright y coincide en las tres.
- **Opciones de los menús desplegables (⋯ y ▾) sin negrita** (peso normal, 400) y con fondo gris claro (`#eef1f4`) al pasar el ratón o al llegar con el teclado; **"Eliminar…" se ilumina en rojo claro** (`#fdecea`), con el texto en rojo, en todos los menús (competición, equipo y persona).
- **Botones sin negrita y sin sombra** en todas las vistas (B17-B20): peso medio (500) en los botones, **salvo los de la cabecera** ("Nova competición", "Gardar", el cambio de estado), **que van a 400**: con 500 seguían pareciendo en negrita (hecho en B17-B21 y B23), y los botones blancos ("Nova competición", "+ Novo equipo"…) sin sombra, para que no parezcan flotar por encima de las tablas.
- **Títulos en Barlow Condensed**, la letra del logo, con dos tamaños para marcar la jerarquía (B17): título de página ("Competicións") a 36 px y títulos de sección ("Activas", "Finalizadas", "Nova competición") a 24 px. Antes, "Competicións" iba en Barlow a 28 px y las secciones en Condensed a 26 px: casi iguales y con letras distintas. El texto y las tablas siguen en Barlow.
- **Los datos van siempre en tablas blancas** con sombra sobre el muro: la identidad está en el marco, nunca en las filas.
- Ningún texto encima de Silver ni de Turquoise, porque con blanco no llegan a 4,5:1.
- **El enlace activo de la barra es blanco** con texto oscuro, como el botón "Nova competición" (B15). Se probó lima, el de la franja, y llamaba demasiado la atención. Antes era Melon `#f09e35`, que no pegaba con grafito deportivo.
- El botón "Nova competición" es blanco con texto oscuro.
- **"fika" del logo en lima** `#b5d334`, el mismo de la franja (B15). Se probó Sky Blue. Antes era verde agua `#7fc7c0`.

### Lista de competiciones
- Bonobo hace **1 o 2 competiciones al año** (San Granito e inter-roco). Por eso no hay bloques por estado ni filtros (se probaron en B2 y B5 y dejaban media página vacía).
- **Dos tablas una encima de otra: "Activas" y "Finalizadas"**, sin agrupar por año y sin límite de filas.
- Activas: **Nome | Estado | Modalidade | Inscritos | Data | ›**
- Finalizadas: **Nome | Modalidade | Inscritos | Data | ›**, con el nombre ocupando también la columna de Estado (`colspan="2"`).
- **Las columnas de las dos tablas van alineadas**: mismos anchos en las dos (`table-layout: fixed` y el mismo `<colgroup>`; en la maqueta, una sola `grid-template-columns`). Se descartó poner el estado como segunda línea bajo el nombre y moverlo al final.
- El estado va en **texto normal, sin negrita**, como el resto de celdas.
- **Estado solo con texto, sin puntos de color** (B15). Se descartan los puntos (antes: Silver, Capri Blue y Grass Green).
- Inscritos: total de equipos (por parejas) o de participantes (individual). En preparación todavía no hay, así que se muestra "—".
- Fecha siempre exacta (`dd/mm/aaaa`), nunca "hoxe" ni "en X días".
- Sin activas: solo el texto "Non hai ningunha competición activa". **Sin botón "Crear a próxima competición"**: ya está "Nova competición" arriba (B15).
- "Nova competición" en un botón arriba a la derecha, junto al título.
- **›** solo significa "entrar". Toda la fila es pulsable.

### Descartado
- **Cabecera fija en las tablas** (`position: sticky`): se probó en el B7 y no convenció.

### Crear una competición (B16 descartado, B17 elegido)
- (B16, descartado) **"Nova competición" abre un diálogo** encima de la lista; el formulario fijo de la lista actual desaparece. Se descartó una página propia (demasiado para dos campos) y crear sin preguntar (obligaría a cambiar el back, porque la fecha es obligatoria al crear).
- `<dialog>` nativo con `showModal()`, como `dialogo-eliminar-competicion`: Esc cierra y el foco queda dentro.
- Mismos campos, textos y errores que ahora (`lista.crear.*`, `erro.NOMBRE_COMPETICION_VACIO`, `erro.FECHA_EVENTO_INVALIDA`…): "Nome da competición" y "Data do evento" (con `min` = hoy). El foco empieza en el nombre.
- Botones abajo a la derecha: "Cancelar" (blanco con borde) y "Crear competición" (grafito con texto blanco).
- Los errores salen debajo de cada campo, en rojo `#b42318`, con el borde del campo en rojo y `aria-invalid`.
- Si va bien, igual que ahora: se pasa a configurar la nueva competición (RF13). Si va mal, el diálogo sigue abierto y conserva lo escrito (RF38).
- El formato de la fecha (dd/mm/aaaa o mm/dd/yyyy) lo pone el navegador según su idioma; en las capturas de prueba sale en inglés.
- Cambia el front, no el back. Va en la spec 014.
- **Elegido (B17): bloque desplegable** en lugar de diálogo. El diálogo del B16 se descarta: los diálogos quedan para confirmar acciones peligrosas (eliminar), y el formulario de crear ya estaba en la propia lista.
  - Al pulsar "Nova competición" se despliega bajo la cabecera, antes de "Activas", un panel blanco como las tablas con "Nova competición", los dos campos en una fila y "Cancelar" / "Crear competición" a la derecha, alineados con las cajas. Si no cabe (a 1024 px), los botones bajan a otra línea.
  - Se despliega animando `grid-template-rows` de `0fr` a `1fr` (0,22 s): no hace falta medir alturas con JavaScript y es barato de pintar.
  - **El título "Nova competición" va fuera del panel**, en blanco sobre el muro, con el mismo estilo que "Activas" y "Finalizadas". El panel solo lleva los campos y los botones.
  - **Con el bloque abierto, el botón "Nova competición" se esconde** (`visibility: hidden`: sigue ocupando su sitio y la cabecera no cambia de altura). Se probó atenuado, pero parecía desactivado y en realidad cerraba el bloque. Para cerrar están "Cancelar" y Esc.
  - Al abrir, el foco va al nombre. Esc, "Cancelar" o crear lo cierran, lo vacían, vuelven a mostrar el botón y le devuelven el foco. Cerrado, el bloque es `inert`: el tabulador no entra en él.
  - Mismos campos, textos y errores que el diálogo del B16.
  - **"Crear competición" en azul**: Sky Blue oscurecido un 15 % (`#2679a0`) con texto blanco (4,9:1), el mismo azul que el contorno del campo activo, así que el botón y el campo donde escribes se ven del mismo color al abrir el bloque. Se probó lima (9,6:1 con texto oscuro, pero apagado sobre el blanco). El Sky Blue de la paleta tal cual no llega a 4,5:1 ni con blanco (3,7) ni con oscuro (4,4).
  - El contorno de los campos activos pasa también a `#2679a0` (antes `#2d8ebc`), para que coincida exactamente con el botón.
  - **"Cancelar" con texto gris** `#5f6b78` (5,4:1 sobre blanco, el mismo gris de las cifras suaves de la tabla), en lugar de casi negro, para que pese menos que "Crear competición". Al pasar el ratón se oscurece. Se descartó ponerlo en rojo: el rojo ya marca errores y la acción de eliminar.
  - Diferencia con el diálogo: la lista sigue visible y sin oscurecer, pero las tablas bajan unos 170 px mientras está abierto.

### Eliminar una competición
- **No está en la lista.** Va al final de **Datos básicos**, dentro de la competición, con el diálogo de confirmación actual (`dialogo-eliminar-competicion`). Nunca en EN_CURSO, igual que ahora.

## Interior de la competición (B18, en discusión)

Primera pantalla: **Datos básicos** de San Granito 2027 en "Inscrición aberta". Los valores (15 bloques, 6 vías, puntos, categorías Iniciación, Absoluta y Veteranos) son de ejemplo. Los textos son los de `gl.ts`.

- **Navegación de apartados en la barra lateral**, bajo "Competicións": el nombre de la competición y sus apartados (Datos básicos, Vías e monitores, Parellas, Público; en EN_CURSO y FINALIZADA también Resultados, según `apartadosDe` de `apartados.ts`). El apartado actual va en blanco, como los demás enlaces activos. "Competicións" queda como enlace al padre, en blanco y sin fondo. Plegada, solo los iconos.
- **Cabecera compacta** (unos 90 px, antes unos 370): el nombre de la competición como título de página (36 px) y una línea con el estado en negrita, la fecha, la modalidad y el número de equipos. Desaparecen "← Volver" (ya está "Competicións" en la barra), la barra de estados no pulsable y las pestañas.
- **Acciones de la competición juntas en la cabecera**, a la derecha: Gardar, el cambio de estado y el menú ⋯.
- **El cambio de estado** ("Empezar competición" en "Inscrición aberta"; "Abrir inscricións" y "Finalizar" en sus estados) va arriba a la derecha, **en lima** con texto oscuro (9,6:1): es la acción más importante de la pantalla. Se probó en blanco, como "Nova competición", y no destacaba.
- **Datos básicos en cuatro tarjetas, en dos filas, todas con el título fuera y en blanco**: fila 1, "Datos" (2/3: Nome en una línea; Data y Modalidade debajo, con el aviso de modalidad bloqueada) y "Categorías" (1/3); fila 2, "Bloques" y "Vías" (mitad y mitad). Dentro de cada fila, las tarjetas tienen la misma altura. A 1024 px, todo pasa a una columna, con 36 px entre tarjetas. Desaparece el título "Probas e puntos": "Bloques" y "Vías" son títulos de sección, y ya no hay títulos negros dentro de las tarjetas.
- **Bloques y Vías en dos tarjetas**, lado a lado (una debajo de otra a 1024 px). La primera versión mezclaba en una fila Bloques, Vías, Intentos que puntúan y Zonas por vía, y no se veía que Intentos y Zonas deciden cuántas filas de puntos salen debajo. Ahora cada tarjeta tiene: Cada tarjeta es un panel blanco con, de arriba abajo: "Número de bloques/vías"; **la tabla de puntos como un bloque propio dentro de la tarjeta**, con borde y esquinas redondeadas (el formato de tabla de Activas, sin sombra), cabecera "Intento do top · Puntos" o "Zona alcanzada · Puntos" y sus filas; y **fuera de esa tabla**, abajo, los botones "Quitar / Engadir" y el ejemplo. Se probó la tabla ocupando toda la tarjeta, de borde a borde, con los botones en un pie.
  - "Número de bloques" o "Número de vías".
  - "Puntos polo top" (bloques) o "Puntos pola zona alcanzada" (vías), con una fila por intento o zona. Los dos subtítulos ocupan una línea; "Un só intento por vía" va en el ejemplo de Vías.
  - **Las dos tarjetas tienen siempre la misma altura**, con "Quitar / Engadir" y el ejemplo pegados abajo, así que quedan alineados aunque una tenga más filas. Si una tiene muchas menos filas, queda un hueco en blanco encima de los botones.
  - "− Quitar intento / + Engadir intento" (o zona): **las filas son el número de intentos o zonas**, de 1 a 5 (`MAX_NIVELES`). Desaparecen los selectores "Intentos que puntúan" y "Zonas por vía" y la ayuda "elixe 2 e pon 0 puntos ao segundo": para que solo puntúe el primer intento, se dejan dos filas ("1.º intento" y "2.º intento ou máis") y se pone 0 en la segunda.
  - Etiquetas como ahora: "1.º intento", …, "N.º intento ou máis"; con una sola fila, "Top (calquera intento)". Vías: "Zona 1", "Zona 2"…
  - **"Sen zona" es la primera fila de Vías** (`VIA_SIN_ZONA`, existe siempre en la app): Sen zona, Zona 1, Zona 2… El orden ya explica que es no llegar a ninguna zona y los puntos suben de arriba abajo. No se puede quitar y "+ Engadir zona" añade al final. Solo cambia el orden en esta pantalla; los botones de los monitores siguen igual. El ejemplo de Vías usa precisamente "Sen zona": "Un só intento por vía. Exemplo: se a intenta e non chega a ningunha zona = 0 pts.", con los puntos que tenga puestos "Sen zona" (por defecto, 0), y se actualiza al escribirlos. Se descartaron "Sen zona" al final con una línea más marcada (como hoy) y una ayuda en gris bajo el nombre ("Intentada, pero sen alcanzar ningunha zona.").
  - Un ejemplo calculado con lo escrito: "Exemplo: un top ao 2.º intento = 80 pts." / "Exemplo: chegar á zona 2 = 60 pts."
  - Textos nuevos: "Intento do top", "Zona alcanzada", "Puntos", "Exemplo: se a intenta e non chega a ningunha zona = X pts.", "+ Engadir categoría", "Gardado ✓", "Número de bloques", "Número de vías", "Puntos polo top", "Puntos pola zona alcanzada", "Un só intento por vía", "Quitar/Engadir intento", "Quitar/Engadir zona" y el ejemplo. Habrá que añadirlos a `gl.ts`.
  - No cambia el back: el número de filas es el mismo `numIntentos` / `numZonas` de hoy.
- **"Gardar" en la cabecera**, junto a "Empezar competición": azul, **desactivado hasta que cambias algo** en Datos o Probas e puntos, y vuelve a desactivarse al guardar. Las categorías no lo activan porque se guardan por separado. Se descartaron un "Gardar" suelto entre secciones (descuadraba las separaciones), una barra "Tes cambios sen gardar" que aparecía abajo con los cambios y el guardado automático (un cambio por error se guardaría solo).
- **Categorías en su propia tarjeta, a la derecha de Datos, como lista vertical con el mismo patrón que Bloques y Vías**: un campo de texto por categoría (como "Nome": 44 px, esquinas de 8 px), uno debajo de otro, con una × dentro a la derecha para eliminarla, y al final "+ Engadir categoría", igual que "+ Engadir intento". "Gardado ✓" sale en lima junto al título. **No usa el formato de tabla**: se probó (cabecera "Nome", una fila por categoría) y con campos de texto no quedaba bien. Es la única excepción a la regla de tablas.
  - Para renombrar, se escribe en el campo; no hay lápiz ✎. "+ Engadir categoría" añade un campo vacío con el cursor dentro. Un campo nuevo que se deja vacío desaparece; vaciar uno existente vuelve a su nombre. Esc deshace lo escrito.
  - Cada categoría se guarda por separado, como ahora, al salir del campo o con Enter (sin pasar por "Gardar"). Al guardar sale "Gardado ✓" junto al título durante un momento. Al eliminar, el foco pasa a la categoría siguiente.
  - **Sin categorías**, la tarjeta muestra el aviso actual de la app (`config.categorias.aviso`): "Engade polo menos unha categoría para poder abrir as inscricións.", en un recuadro gris (`#f4f6f7`), igual que el ejemplo de Bloques y Vías, para que no llame la atención. Se probó con borde y fondo lima suaves y destacaba demasiado. Desaparece al añadir la primera y vuelve si se quitan todas. Se ve con `?senCategorias`. Por decidir: en "Inscrición aberta" hace falta al menos una categoría, así que habría que ver si se puede quitar la última en ese estado; el aviso tiene sentido sobre todo en borrador.
  - Se descartaron: una sección propia con lista de filas y lápiz; etiquetas redondeadas tipo píldora (el único elemento redondeado de la página); y una rejilla de tres campos dentro de Datos (parecía un formulario con muchos campos sueltos).
- **"Eliminar competición" en un menú "⋯" (Máis accións)** en la cabecera, a la derecha de "Empezar competición". Se abre con clic; Esc o un clic fuera lo cierran y el foco vuelve al botón. La opción, en rojo con icono de papelera, abre el diálogo de confirmación actual. Nunca en EN_CURSO. Se descartaron una sección al final con título y panel, y el botón suelto al final.
- **Separación única**: 36 px entre bloques (incluida la cabecera) y 10 px entre cada título y su panel. Medido con Playwright. La página queda en tres bloques: cabecera, Datos y Probas e puntos.
- **A 1024 px**, las acciones de la cabecera (Gardar, Empezar, ⋯) bajan debajo del título.
- A 1024 px, los campos pasan a dos columnas y los puntos a una.

### Vías e monitores (B19)

- **Solo la asignación de monitores a vías.** La gestión de los monitores (crear, contraseña, eliminar), que hoy está a la izquierda de esta pantalla, pasa a la página "Monitores" de la barra lateral, porque son de la organización. Aquí queda un enlace "Xestionar monitores →".
- Dos tarjetas, como Datos y Categorías:
  - **"Vías"** (2/3), en formato de tabla: una fila por vía ("Vía 1"… en negrita) con un desplegable de monitor ("Sen monitor" o un nombre). Las vías sin monitor se ven en gris. Título "Vías 6" y, dentro, una fila de cabecera en gris como las tablas de "Competicións": "Proba · Monitor asignado" ("Proba" para no repetir "Vías" del título; "Monitor asignado" alineado con los desplegables), con una línea debajo como la cabecera de las tablas de Activas y Finalizadas. Se descartaron el subtítulo "Monitor de cada vía" / "Asignación de monitores", un título "Asignación de monitores" sin contador y repetir "Monitor asignado:" en cada fila. Sin resumen junto al título (se probó "2 sen monitor / Todas con monitor", en lima y en blanco, y sobraba).
  - **"Monitores"** (1/3), en formato de tabla: cabecera "Nome" y una fila por monitor (en negrita), con "Xestionar monitores →" en un pie al final. Las dos tablas tienen la misma altura y sus filas quedan alineadas. Se probó a mostrar las vías de cada uno ("Vías 1, 2", "Sen vías") con el subtítulo "Vías asignadas a cada un", y sobraba.
- **Los cambios se guardan con "Gardar"**, como en Datos básicos (mismo criterio en todas las pantallas). Hoy cada cambio de desplegable se guarda al momento.
- Textos nuevos: "Proba", "Monitor asignado", "Nome", "Xestionar monitores →".
- Sin mensaje debajo de las vías. Se quitó "Cada vía ten como máximo un monitor. Os bloques non levan monitor: rexístraos cada participante.": lo primero ya lo dice la pantalla (un desplegable por vía) y lo segundo no viene a cuento (aquí no hay bloques).

### Parellas (B20)

- **Una sola tabla con el formato de Activas**, título "Equipos 24" (pasa a "3 de 24" al buscar o filtrar). Columnas: **Equipo · Categoría · Persoa 1 · Persoa 2 · Código de equipo · ⋯** (cada columna con su mínimo: Equipo 140 px, Categoría 92 px, cada Persoa 198 px y Código de equipo 206 px; **el ancho que sobra se reparte entre todas**, no solo para Equipo, que antes llegaba a ocupar casi la mitad de la tabla en pantallas anchas; ahora, entre el 14 y el 19 %). **28 px entre columnas** (antes 16) para que se distingan de un vistazo; 24 px hasta 1420 px y 16 px hasta 1100 px (primero quién es el equipo; el código, con sus iconos, junto al ⋯, así que las acciones quedan a la derecha). "Código de equipo" para que no se confunda con el PIN de cada persona.
  - **Una columna por persona** (en parejas siempre son dos; en individual sería una sola columna "Persoa"): nombre, talla y ▾ en **tres posiciones fijas iguales en todas las filas y juntas**: el nombre en 104 px (lo que mide el más largo, "Manuel Piñeiro"), "Talla M" (o "Sen talla") en gris pequeño en 56 px y la ▾ justo al lado (no al borde de la columna), todo en la misma línea base que el resto de la fila. Lleva la palabra "Talla" porque solo "M" podía confundirse con una inicial. Se descartaron la talla pegada al nombre (con "·" o sin él), que saltaba de sitio en cada fila, y "Sen talla" en rojo. **Hasta 1420 px, la talla pasa debajo del nombre** (en una línea no caben nombre, talla y ▾ sin cortar nombres); la ▾ sigue a la derecha (con la palabra "Talla", porque solo "M" podía confundirse con una inicial), o **"Sen talla"** también en gris (en rojo llamaba demasiado la atención). Para encontrar las que faltan está el filtro "Falta algunha talla". Si falta alguien: "Praza libre" en gris. Todas las filas tienen una línea (60 px).
  - **Cada persona es un botón que ocupa toda la celda (nombre, talla y una ▾ siempre visible)** que abre su menú: "Editar nome e talla", "Restablecer PIN" y "Eliminar persoa". Al pasar el ratón o con el menú abierto lleva fondo gris, como los iconos del código, y la ▾ se gira. La ▾ es distinta del ⋯ del equipo, para no confundir acciones de persona y de equipo. Se descartó que solo el nombre fuese pulsable, subrayado al pasar el ratón: no se notaba que tenía menú, y en pantallas táctiles no hay "pasar el ratón". Si el nombre no cabe, se corta con "…" y se ve entero al pasar el ratón.
  - Se descartaron: una columna "Tallas" aparte, las personas en una tabla anidada que se desplegaba con una flecha ›, y las personas dentro de la celda Integrantes en dos líneas.
  - A menos de 1100 px, la categoría pasa debajo del nombre del equipo y la talla debajo del nombre de cada persona, en gris pequeño, para que los nombres no se corten.
- **Como Bloques y Vías**: un panel blanco con la búsqueda y los filtros arriba y, debajo, la tabla como bloque propio, con borde y esquinas redondeadas (sin sombra). La tabla no recorta su contenido, para que el menú ⋯ de las últimas filas se vea entero.
- **Busca y filtros encima de la tabla**: "Buscar equipo, persoa ou código", "Todas as categorías", "Todos os estados" (Completos, Con prazas libres, Falta algunha talla) y "Camisetas (38)" a la derecha (abre el resumen de tallas actual). Sin resultados: "Ningún equipo coincide coa busca nin cos filtros." y "Quitar filtros".
- **Iconos en la columna Código**, junto al código y en gris: copiar (cambia a ✓ "Copiado" un momento), **WhatsApp** (el glifo oficial en un solo color, de Simple Icons, CC0; se pone verde al pasar el ratón) y cambiar código (con la confirmación actual). Cada uno lleva su nombre en el `title` y en `aria-label` ("Copiar o código de Os do Castro"). **El código tiene ancho fijo (96 px, lo que mide el más largo posible, "WWW-WWW")**, así que los tres iconos quedan alineados en todas las filas. Se descartó un avión de papel para "enviar".
- **Menú ⋯ del equipo**: solo "Editar equipo" y "Eliminar equipo" (en rojo). Antes había cinco enlaces de tres colores por fila; las acciones del código pasaron a los iconos.
- **"+ Novo equipo"** a la derecha del título, en blanco, y se despliega un bloque como "Nova competición": "Nome do equipo", "Categoría" (Escolle unha categoría), "Cancelar" y "Crear equipo". El botón se esconde con el bloque abierto.
- **Al crear**, un aviso gris encima de la tabla: "Creado «Os Novos» · XK7-P3Q", con "Copiar código" y "Enviar por WhatsApp".
- **Sin "Gardar" en la cabecera**: en esta pantalla no hay nada que guardar, porque crear, editar y eliminar equipos son acciones inmediatas, como ahora. Quedan "Empezar competición" y ⋯.
- Por decidir:
  - "Editar": en la fila (como ahora) o en el bloque desplegable.
  - La versión individual ("Participantes"): misma tabla, con Persoa en lugar de Equipo e Integrantes.
- Textos nuevos: "Todas as categorías", "Todos os estados", "Editar equipo", "Eliminar equipo", "Editar nome e talla", "Eliminar persoa", "Tallas", "Ver as persoas de …".

### Público (B21)

- **Una sola sección, "Clasificación pública"** (el título que ya usa la app), porque la visibilidad y las ligazóns van juntas: las ligazóns sirven para ver la clasificación. Se descartaron dos tarjetas separadas ("Clasificación" y "Ligazóns públicas"): la de Clasificación quedaba casi vacía al estirarse y no se veía la relación. Sin "Gardar" en la cabecera: mostrar, ocultar y publicar son acciones inmediatas, como ahora.
- **Arriba, una fila de ajuste**, sin línea que la separe de la tabla: el título y su explicación a la izquierda, y el estado y el control juntos a la derecha.
  - Antes de FINALIZADA: "Mostrar a clasificación", con el texto acortado: "Se a ocultas, nin os participantes nin o público verán a clasificación ata que a volvas mostrar." (sin "Ti vela sempre"), y "Visible" / "Oculta" junto al interruptor (azul `#2679a0` encendido, gris apagado).
  - En FINALIZADA: "A clasificación final aínda non está publicada", su explicación y "Publicar clasificación" en lima, con la confirmación actual ("non se poderá volver ocultar"). Tras publicar: "Clasificación publicada". En FINALIZADA no hay botón de cambio de estado en la cabecera.
- **Debajo, la tabla de ligazóns** (tabla interior como la de Bloques y Vías), "Para · Ligazón": "Móbiles" y "Pantalla (televisor ou proxector)", la dirección y dos iconos como los del código de equipo: copiar (cambia a ✓) y abrir en una pestaña nueva. Caducada: "A ligazón pública caducou o 05/07/2027." en lugar de la tabla.
- **El recuadro gris de abajo cambia con el estado**, para que se vea la relación: "Quen abra a ligazón ve a clasificación sen iniciar sesión." / "Agora mesmo está oculta: quen abra a ligazón non verá a clasificación." / en FINALIZADA sin publicar, "Ata que a publiques, quen abra a ligazón non verá a clasificación final."
- Las direcciones usan un dominio de ejemplo (`klasifika.example`): el real no está decidido. Si no caben (a 1280 px, la de pantalla), se cortan con "…" y se ven enteras al pasar el ratón.
- Textos nuevos: "Mostrar a clasificación", "Para", "Ligazón", "Móbiles", "Pantalla (televisor ou proxector)", "Abrir" (como icono) y los tres textos del recuadro.

### Competición en borrador como un creador (B31 y B32, en discusión)

**La competición en BORRADOR es un asistente de creación** de dos pasos (como hoy en `apartados.ts`: el 1 con el formulario y las categorías, lo mismo que Datos básicos del B18; el 2 con las vías y los monitores, del B19). Parellas, Público y Resultados todavía no existen. **Cambio de requisitos** (va en la spec 014): desaparecen "Gardar borrador" y el botón aparte "Abrir inscricións"; **confirmar el creador abre las inscripciones**.

- **En la barra lateral, los dos pasos numerados** en lugar de los apartados: un círculo con el número ("1 Datos básicos", "2 Vías e monitores"), el actual en blanco y **el paso 1 con un visto lima cuando ya se pasó al 2**.
- **Cabecera**: solo "**Borrador** · **Paso 1 de 2**" (sin fecha ni modalidad, que ya están en el formulario del paso 1) y, arriba a la derecha, **solo las acciones del paso**:
  - Paso 1: **"Seguinte: vías e monitores →"** (azul; guarda y pasa, como hoy) y ⋯ ("Eliminar competición").
  - Paso 2: **"← Volver"** (translúcido, como el ⋯), **"Confirmar e abrir inscricións"** (lima: es el cambio de estado; **texto nuevo**) y ⋯.
- **Al confirmar**, la competición pasa a *Inscrición aberta* y **se vuelve a la lista**; al pincharla, ya se ven todos los apartados (Datos básicos, Vías e monitores, Parellas, Público). Se eligió que "Confirmar" abra las inscripciones (opción A) frente a solo crearla y abrirlas después, que necesitaba un estado nuevo.
- **Si se sale a medias**, la competición queda en la lista como *Borrador* y al pincharla se vuelve al creador. Los monitores se guardan al momento, como hoy.
- **En borrador, la modalidad se puede cambiar** (no hay inscripciones): sin el aviso "Non se pode cambiar a modalidade…" del B18.
- Se probó con "Gardar borrador" y "Abrir inscricións" arriba y los botones de paso al pie.

### Diálogos de confirmación en el PC (B33, en discusión)

Los de hoy (`dialogo-confirmacion`, `dialogo-eliminar-competicion`, `casilla-finalizar`), con el estilo de los bocetos. Un solo diseño: **centrado, con el fondo oscurecido**, tarjeta blanca de 500 px, **título en Barlow Condensed** (28 px), el texto y **los botones a la derecha**: "Cancelar" (borde gris, **con el foco al abrir**) y la acción. **La acción en lima si es un cambio de estado** (Empezar, Finalizar) y **en rojo relleno si borra** (Eliminar). Se cierra con Cancelar, Esc o tocando fuera, y el foco no sale del diálogo. En el móvil y la tablet, la hoja del B27-B28.

- **Empezar**: "Empezar a competición?" (título nuevo) y "Unha vez empezada, a configuración queda bloqueada e non se pode desfacer." (`config.confirmar.EN_CURSO` sin la pregunta, que pasa al título); "Empezar competición".
- **Finalizar**: "Finalizar a competición?" (título nuevo), "Unha vez finalizada, a competición non se pode reabrir e non se pode desfacer.", la casilla "Ocultar a clasificación ata publicala" (con la casilla propia del B29) y su ayuda, que cambia al marcarla o desmarcarla (`finalizar.ocultar.si` / `.non`); "Finalizar". **Por confirmar**: si la casilla empieza marcada (en el boceto, sí).
- **Eliminar competición**: "Eliminar «San Granito 2027»", el aviso, **las cifras en un recuadro rojo claro** ("Eliminaranse tamén 24 equipos e 48 participantes.") y el campo para escribir el nombre; **"Eliminar definitivamente" no se activa hasta escribirlo bien**, y el foco empieza en el campo.

### Monitores de la organización (B34, en discusión)

Como se decidió en el B19, **los monitores son de la organización** y se gestionan en la página "Monitores" de la barra lateral; en cada competición solo se asignan a las vías. **Cambio de navegación** (va en la spec 014). Con el estilo del B17:

- Título "Monitores" y **"Engadir monitor"** (blanco, como "Nova competición"), que **despliega el formulario bajo la cabecera** igual que "Nova competición": Nome completo, Usuario y Contrasinal, con "Cancelar" y "Engadir monitor".
- **Tabla "Monitores da organización"**: Nome · Usuario (gris) · acciones. Se probó una columna "Vías asignadas" y se quitó: la asignación se ve en cada competición (B19).
- Acciones de cada fila: **"Cambiar contrasinal"**, que abre **un formulario bajo la fila** (Contrasinal nova, Cancelar, Gardar; al guardar, "✓ Gardouse o contrasinal novo." en lima junto al título), y **una papelera** que abre el diálogo del B33: "Eliminar a Ana Souto?" / "As súas vías quedarán sen monitor (…)" / "Eliminar" en rojo.

### Resultados (B22, descartado)

**Descartado el 27/11/2026: se elige el B23.** El archivo está en git (94aca7c). Se deja la descripción porque el B23 parte de su primera vista.

Solo existe en EN_CURSO y FINALIZADA: en la barra aparece "Resultados" antes de "Público" (`apartadosDe`). En la cabecera, el estado "En curso" y "Finalizar" en lima; sin "Gardar" (registrar resultados es inmediato, como ahora). Tres niveles, como en la app: clasificación, ficha del equipo y edición de una prueba.

- **Clasificación a todo el ancho, con una columna por persona como en Parellas**: título "Clasificación en directo" con un punto lima "En directo"; categorías como botones (la elegida en azul `#2679a0`), "Buscar equipo ou persoa" y la tabla **Pos. · Equipos (8) · Persoa 1 · Persoa 2 · Puntos**. Cada columna tiene su mínimo (Pos. 52, Equipos 140, cada Persoa 236, Puntos 110 px) y **el ancho que sobra se reparte entre todas**, con 28 px entre columnas: a 1440 px quedan, más o menos, 7 · 19 · 24 · 24 · 13 % de la tabla. Cada persona es un botón con su nombre, **sus puntos** en gris (donde Parellas pone la talla) y una ▾, en posiciones fijas iguales en todas las filas (hasta 1420 px, los puntos bajan bajo el nombre). El empate se ve porque se repite la posición, sin la palabra "Empate" (el lector de pantalla sí lo dice). Sin nadie dentro: "Sen ninguén dentro"; plaza vacía: "Praza libre".
- **La ▾ de cada persona abre un menú con dos opciones, sin números: "Bloques" y "Vías".** Mismo gesto que en Parellas; Esc o un clic fuera lo cierran. Se probó con resumen ("Bloques · 12/15 · 940 pts") y era demasiada información.
- **Cada opción despliega un bloque justo debajo de la fila del equipo**, dentro de la tabla (el mismo patrón que "Nova competición" y "+ Novo equipo"): fondo gris muy claro, borde y esquinas redondeadas, con sangría. Arriba, "Alba Bouzas · Bloques · 940 pts" y ✕. Debajo, **una cuadrícula de 3 columnas** (2 a 1024 px) con cada prueba ("B1"…), **los botones de los monitores ya visibles** ("1.º · 2.º · 3.º+"; en vías "SZ · Z1 · Z2 · Z3"), el actual en azul, y una × para borrar (con confirmación) si hay resultado.
  - **Un toque corrige**: los puntos del bloque, de la persona, del equipo y la clasificación se actualizan al momento; la prueba se ilumina un instante y el bloque sigue abierto, debajo de la fila del equipo aunque cambie de posición.
  - Se cierra con ✕, con Esc o abriendo otra persona (solo uno abierto a la vez); al cerrar, el foco vuelve a la persona. Mientras está abierto, la clasificación de debajo baja, como con "Nova competición".
- Se descartaron, en orden: otra pantalla con "← Volver á clasificación" (horrible y daba un salto raro); una miga "Clasificación en directo / equipo" con fundido; lista y detalle lado a lado; panel lateral del equipo con una hoja de puntuación persona × prueba (abreviaturas y casillas pequeñas) y un recuadro de edición sobre cada casilla; y un panel lateral estrecho por persona (no gustó nada). Desaparecen la ficha del equipo y la pantalla de editar una prueba.
- **Pendiente**: el estado FINALIZADA (título "Clasificación final", aviso de publicar si está oculta) y la versión individual.
- Textos nuevos: "En directo", "Persoa 1", "Persoa 2", las abreviaturas de vías (SZ, Z1…). El resto ya existe en `gl.ts` (`clasificacion.*`, `ficha.*`, `nivel.corto.*`).

### Resultados con el funcionamiento actual (B23, elegido)

La primera vista del B22 gusta, pero lo que viene después no convence. **Elegido el 27/11/2026** frente al B22. **Pendiente**: la versión individual. El B23 vuelve a los tres niveles de la app (spec 009), cada uno con su dirección: así no hay que rehacer rutas, historial ni errores, y la edición es la misma pantalla que la del monitor.

- **Clasificación**: título **"Clasificación" con el punto lima "En directo" al lado** (antes "Clasificación en directo" y otra vez "En directo"; igual que en el móvil, B26). En FINALIZADA sigue siendo "Clasificación final". La del B22, pero cada persona es texto (nombre y, debajo, sus puntos en gris), sin ▾ ni menú. La fila entera lleva a la ficha, con la flecha al final, como en Activas.
  - **Herramientas más pequeñas** (los botones de categoría y el buscador a todo el ancho parecían demasiado grandes): las categorías, en un **control segmentado** (un solo borde para el grupo, 36 px de alto, letra de 15 px; la elegida en azul `#2679a0`) y el buscador, de **ancho fijo (260 px) a la derecha, con lupa**. Por debajo de 700 px, el buscador ocupa toda la línea.
- **Ficha del equipo**: el título es solo el nombre del equipo. "Absoluta · 2.º · 2330 pts" quedaba suelto junto al título, así que **la posición, la categoría y los puntos van en una franja dentro de la tabla**, encima de las personas: "1.º en Absoluta" a la izquierda y "2560 pts" a la derecha (como `.arriba-taboa` en el B18). Se descartó una fila final de "Total do equipo", porque la posición y la categoría no encajan en esas columnas. Debajo, la tabla de personas (Bloques, Vías, Puntos); debajo, Bloques y Vías lado a lado (uno debajo de otro a 1100 px), una fila por prueba. Cada fila lleva a la edición.
  - **Título "Equipo" y el nombre dentro de la franja**: el título de la sección pasa a ser "Equipo" (como "Bloques" y "Vías"), y el nombre del equipo va en la franja, cuyo orden queda Posición · Equipo · Categoría · Puntos totais. Los valores de la franja bajan a 22 px, porque a 30 eran más grandes que el propio título de la sección (24 px).
  - **Franja de resumen como marcador**: tres datos con una etiqueta pequeña encima ("Posición", "Categoría", "Puntos totais", textos de `gl.ts`) y el valor grande en Barlow Condensed (30 px, la letra de los títulos), separados por líneas finas. "Puntos totais" va a la derecha, alineado con la columna Total. Sustituye a la línea "2.º en Absoluta · 2330 pts", que quedaba sosa.
  - **La columna de puntos de la tabla de personas se llama "Puntos da persoa"** (suma de bloques y vías de cada persona). Se probó "Total", pero no quedaba claro de quién era. "Puntos totais" se queda para el equipo.
  - **Nivel y puntos de cada persona, como una unidad, sin líneas verticales**: con los puntos pegados al borde derecho de la columna, "100 pts" quedaba junto al nivel de la otra persona y no se sabía de quién era. Se probaron líneas verticales entre personas, pero no gustaron. Ahora lo separa el espacio: el nivel (ancho fijo: 3 em en bloques y 6,6 em en vías, para que quepa "Non intentada") y, justo al lado, sus puntos en gris y alineados a la derecha. El espacio libre queda después del par, así que hasta la persona siguiente hay bastante más aire que dentro del par.
  - **Los puntos de cada prueba se muestran como "+100"**, sin "pts", para que el par sea más corto y en vías quede aire suficiente. **Texto nuevo**: hoy `puntos.mais` es "+{puntos} pts"; habría que añadir una variante corta o cambiarla. En la tabla de personas y en la franja se mantiene "pts".
  - **"—" en gris en vez de "Sen rexistrar"**: salía decenas de veces y tapaba los resultados. El texto sigue en el *tooltip* y en el lector de pantalla. En la edición se mantiene "Sen rexistrar".
  - **Puntos por tipo en la tabla de personas, a la derecha del contador** y en la misma línea: "12 / 15   900 pts", con el mismo formato que nivel y puntos. Así se ve de dónde sale el total.
  - **Bloques y Vías acaban a la misma altura**, la de la tabla más larga (vale también si hay más vías que bloques), y la última fila se cierra con su línea. Se mantienen las filas de 52 px.
- **Edición**: el título de la sección es "← Proba". Dentro del panel, arriba, solo la prueba en grande, "Bloque 1" o "Vía 6" (**texto nuevo**: hoy `prueba.bloque` es "B{n}"). Equipo y categoría no aportan aquí y se quitaron. A la derecha, **"‹ B3" y "B5 ›" para pasar a la prueba anterior o siguiente** sin volver a la ficha (al principio y al final, solo "‹" o "›" desactivada). Llevan el nombre de la prueba para no confundirlas con la flecha de volver.
  - **Una tarjeta por persona, lado a lado** (Alba a la izquierda y Bieito a la derecha, como en la ficha; una debajo de otra por debajo de 900 px), **tomando como base la pantalla Bloques del participante en el móvil** (`bloques.component.ts` + `botones-nivel` en modo `intentos`): arriba el nombre, los puntos de la persona en esa prueba como **texto gris**, "60 pts", igual que en las tablas, o "Sen rexistrar" en un gris más claro, como el "—" de la ficha. Sin "+", porque son los puntos que tiene, no una suma. Se descartó la etiqueta verde redondeada del participante (ningún otro boceto usa etiquetas de color), una etiqueta rectangular azul claro y llevar los puntos a la línea del nombre y la papelera; debajo "Número de intentos:" (`bloques.intentos`) y los botones **"1 · 2 · 3+"** (hasta *n*+, según `numIntentos`), sin puntos. **Del participante se toma el funcionamiento, no el aspecto**: los botones son como el resto de los bocetos (blancos, borde gris `#c4ccd4`, esquinas de 8 px, 44 px de alto, letra de 16 px sin negrita; el marcado, relleno azul `#2679a0`, como las categorías). Las píldoras grises con letra de 18 px en negrita del móvil desentonaban, con `aria-label` "1 intento", "3 ou máis intentos". En vías, el mismo formato con "Zona:" (**texto nuevo**) y "Sen zona · Zona 1 · Zona 2 · Zona 3", y debajo "Non intentada". Sustituye a los botones cuadrados con nivel y puntos.
  - **Borrar, discreto**: una papelera pequeña en la esquina de la tarjeta (solo si hay resultado), gris y roja al pasar el ratón; sigue pidiendo confirmación. Sustituye al botón rojo grande "Borrar resultado", que era lo que más llamaba la atención siendo lo que menos se usa.
  - **Guardado unificado: bloques y vías, marcar y "Confirmar"** (en el organizador). Evita que un toque por error llegue al momento a la clasificación en directo, a la pantalla pública y a los móviles. El participante sigue guardando sus bloques al tocar y el monitor ya confirma sus vías. **Cambio de requisitos** (hoy el bloque se registra al tocar, RF13 de la spec 005): va en la spec 014.
    1. **Al confirmar te quedas en la prueba**, con "✓ Gardado" en lima junto al título (como en el B18) durante unos segundos, y el foco pasa a "B5 ›" para seguir con la siguiente. Ya no se vuelve a la ficha.
    2. **Cambios sin guardar**: las flechas, volver y "Resultados" abren la hoja "Tes cambios sen gardar" antes de salir. (El botón Atrás del navegador no se puede parar en el boceto; en Angular, con un *guard* de la ruta.)
    3. **Marcado sin guardar**: el botón lleva un borde azul de 2 px y un fondo azul muy claro (); guardado, azul lleno. Los puntos de la persona no cambian hasta confirmar.
    4. **"Confirmar" siempre con el mismo texto y activo solo si hay cambios**; con cambios aparece "Cancelar", que vuelve a lo guardado. Desaparece el texto largo "Marca un nivel ou «Non intentada» para cada persoa": el organizador puede corregir a una sola persona.
    - La papelera sigue borrando al momento, con su confirmación, y muestra "✓ Gardado"; no toca lo marcado de la otra persona.
- **Volver: una flecha a la izquierda del título** (ficha → clasificación, edición → ficha; la ✕ de la edición desaparece). Es un cuadrado translúcido de 40 px, como el botón ⋯, con **una flecha con trazo (←), no el « de plegar la barra**, para que no se confundan: tiene otra forma, otro sitio y otro fondo. El texto ("Volver á clasificación", "Volver á ficha do equipo") va en la etiqueta y en el *tooltip*. Al volver, el foco queda en el equipo o la prueba de la que venías. "Resultados" en la barra y "Atrás" del navegador también funcionan. Sin barra con "← Volver" ni miga, que ya estaban descartadas.

**FINALIZADA (`?finalizada`)**, como hoy (specs 009 y 010), con el estilo del B23:

- **Cabecera**: "Finalizada" en negrita y sin botón de cambio de estado (como en el B21: una competición finalizada no se reabre). El menú ⋯ con "Eliminar competición" se mantiene.
- **Clasificación**: título "Clasificación final" (`clasificacion.final`), sin el punto lima "En directo", porque ya no cambia. El resto, igual.
- **Aviso de clasificación sin publicar, con enlace**: una franja gris arriba del panel (en la clasificación y en la ficha), con el gris de los recuadros de ayuda (`.aviso-baleiro`): "A clasificación final aínda non está publicada" (`publicacion.pendente`) y, a la derecha, el botón secundario "Ir a «Público»" (`publicacion.ir_publico`). Desaparece cuando ya está publicada. Se descartó poner "Publicar clasificación" también aquí, para que la misma acción no esté en dos pantallas: se publica solo en Público (B21).
- **Ficha de solo lectura**: las filas de Bloques y Vías no se pueden pulsar (sin flecha ni cambio al pasar el ratón). La flecha de volver se mantiene.
- **La edición no existe**: una dirección con una prueba lleva a la ficha (como hoy, D37).
- Se dejó para más adelante destacar el podio (1.º, 2.º y 3.º).

### Acceso y código (B24, en discusión)

Hoy hay dos puertas: `/entrar` (código de inscripción del participante; es adonde lleva `/` sin sesión) y `/acceso` (usuario y contraseña, **para la organización y para los monitores**; al entrar, cada uno va a su pantalla según el rol). Se mantienen las dos y el funcionamiento; solo cambia el aspecto. **De entrada sale la del código** (como hoy): los participantes son muchos más y conocen menos la web; organización y monitores ya saben ir a "Acceso da organización". El organizador entra desde el PC, los monitores desde tablet o móvil y los participantes desde el móvil.

- **El mismo estilo en las dos**: el muro grafito con las franjas, el logo "Klasi**fika**" (Barlow Condensed, "fika" en lima) y debajo una tarjeta blanca de 400 px como los paneles (esquinas de 10 px, misma sombra), con el título en Barlow Condensed.
- **Campos de 48 px con letra de 16 px** (con menos, el iPhone hace zoom al escribir) y **botón principal azul a todo el ancho** ("Entrar" / "Continuar", como "Crear competición"; el lima queda para los cambios de estado). Mientras envía: "Entrando…" / "Comprobando…".
- **Contraseña con un ojo** dentro del campo, a la derecha, para mostrarla u ocultarla (sobre todo para los monitores en el móvil). **Textos nuevos**: "Mostrar o contrasinal" / "Ocultar o contrasinal".
- **Título "Acceso de participantes"** (**cambio de texto** de `entrada.titulo`, antes "Entra na competición"): hace pareja con "Acceso da organización", y así cada uno reconoce su puerta. Se descartaron "Dámosche a benvida", "Únete á competición" y "Participa".
- **Botón "Continuar"** en vez de "Buscar" (**cambio de texto** de `entrada.buscar` y `entrada.buscando`, que pasa a "Comprobando…"): "Buscar" describía lo que hace el servidor, no lo que quiere la persona. Todavía no entra (después viene la pantalla del equipo), por eso no se usó "Entrar". También se descartó "Seguinte".
- **Explicación del código**: "Escribe o código que recibiches ao inscribirte." (**cambio de texto** de `entrada.explicacion`). Lo de "Non fai falta crear conta nin instalar nada" no es algo que preocupe al participante. Se descartó "…para rexistrarte no teu equipo", porque en esta pantalla aún no se sabe si la competición es individual (donde no se ven equipos).
- **Código grande**: 24 px, en mayúsculas, con las letras separadas y centrado; el guion se pone solo después de la tercera letra (K7M-4XQ).
- **Errores** en un recuadro rojo claro encima del botón (`erro.CREDENCIALES_INVALIDAS`, `erro.CODIGO_NO_VALIDO`), con los campos en rojo.
- **El enlace a la otra puerta va dentro de la tarjeta**, bajo una línea y en azul: fuera, en blanco, quedaba sobre la franja azul y no se leía (el mismo problema que los títulos sobre las franjas). En Código, "Acceso da organización" (ya existe); en Acceso, "Tes un código de inscrición?" (**texto nuevo**: hoy `/acceso` no lleva a la pantalla del código).
- **Móvil (menos de 600 px)**: **las franjas pasan justo por donde acaba la tarjeta**, y el logo queda arriba sobre grafito liso. El dibujo del muro se mueve según la altura de la tarjeta (la de Acceso es más alta y con error crece). Se probó primero con el muro solo en una banda arriba, pero las franjas quedaban justo detrás del logo.
- **Por decidir**: el enlace dice "Acceso da organización", pero también entran los monitores. Se propuso "Acceso de organización e monitores" o "Entrar con usuario". Los demás pasos del participante (su equipo, unirse, PIN) quedan para cuando se rediseñe su área.

### Vistas de móvil: estilo base (B25, en discusión)

Orden acordado: B25 Bloques del participante (fija la base), B26 el resto del participante (Vías, Puntos, Clasificación, Benvida), B27 monitor en el móvil, B28 monitor en la tablet, B29 pasos de entrada (equipo, unirse, PIN) y B30 clasificación pública en el móvil.

- **Fondo grafito liso con los T-nuts dibujados por CSS**, sin el SVG del muro ni la textura: en el rocódromo la cobertura suele ser mala y tiene que cargar rápido.
- **Cabecera (revisada)**: a la izquierda, la competición en pequeño, en mayúsculas y en lima ("SAN GRANITO 2027"), encima del nombre (26 px); a la derecha, "EQUIPO" en pequeño y gris encima del nombre del equipo, alineado a la derecha. Es el mismo esquema que la tarjeta de la posición (etiqueta pequeña encima del dato). Sustituye a la caja translúcida del equipo, que quedaba pobre.
- **Cabecera fija oscura** (`#131715`, la de la barra lateral del organizador) con **la misma colocación que hoy**: el nombre a la izquierda, grande (Barlow Condensed, 26 px), y el equipo a la derecha en una caja translúcida, en la misma línea (en individual, la competición). La caja tiene esquinas de 8 px en vez de la píldora de hoy. Se probó el equipo debajo del nombre y gustaba menos. Debajo, **las dos franjas del muro en fino** (4 px azul y 3 px lima), como guiño al muro sin su peso.
- **Título de sección en blanco sobre el grafito** ("Progresión en bloques") y el contenido en **tarjetas blancas** con esquinas de 10 px.
- **Resumen**: "12 de 15 bloques feitos" y los puntos en grande (Barlow Condensed, como la franja de la ficha), con la barra de progreso en azul `#2679a0`.
- **Tarjeta de cada bloque**: "B1" en Barlow Condensed, sus puntos en texto gris a la derecha ("80 pts", o "Sen facer" en gris claro; **sin la etiqueta verde**, como se decidió en la edición del B23), "Número de intentos:" y los botones **1 · 2 · 3+** con el estilo de los bocetos (48 px, borde gris, el marcado en azul).
- **Funcionamiento, como hoy**: tocar un intento lo registra o lo cambia; tocar el marcado lo deshace (el participante no usa "Confirmar"). La tarjeta se ilumina un instante con un borde lima.
- **Barra inferior fija oscura** con las 4 pestañas (Bloques · Vías · Puntos · Clasificación) y los iconos de hoy; **la activa en blanco con el texto oscuro**, como "Resultados" en la barra lateral.
- **Cambia la paleta del participante** (hoy `#0E5A61` y naranja, validada con Bonobo): hay que enseñárselo.

### Unificación de las vistas de móvil (B25 y B26)

Las pestañas estaban bien una a una, pero cada una tenía su propio título, su propio resumen y sus propios tamaños: parecían de apps distintas. Una sola regla para cada cosa:

- **Cabecera**: **el logo "Klasifika"** (como en la barra lateral, "fika" en lima, 26 px) a la izquierda; se probó el corto "Kf" y **el nombre de la persona** a la derecha. Sin equipo ni competición (el equipo sale en Puntos y en Clasificación). Se probaron el nombre grande con el equipo en una caja translúcida (como hoy) y la competición y "EQUIPO" en mayúsculas encima de cada dato; no convencían.
- **Título = el nombre de la pestaña**, como en la barra inferior: "Bloques", "Vías", "Puntos", "Clasificación" (con "En directo"). Antes: "Progresión en bloques", "Progresión en vías", "A vosa posición".
- **Un único formato de resumen arriba**, el de la tarjeta de posición: etiqueta pequeña en mayúsculas encima de cada dato y el número grande. Bloques: FEITOS 12/15 · PUNTOS 940 (y la barra); Vías: FEITAS 5/6 · PUNTOS 250 (y la barra); Puntos: TOTAL DO EQUIPO 2330; Clasificación: POSICIÓN 2.º · ABSOLUTA Top ou Nada · PUNTOS 2330 (y debajo, el de delante y el de detrás).
- **Etiquetas siempre en mayúsculas pequeñas** (12 px, gris): "NÚMERO DE INTENTOS", "ZONA ALCANZADA", las cabeceras de las tablas de Puntos y los datos de Benvida. Sin los dos puntos.
- **Tres tamaños**: títulos 26 px, números grandes 32 px, prueba y posición 22 px (también el podio, que se distingue por la raya).

### Clasificación pública en el móvil (B30, en discusión)

Mismo contenido y textos que hoy (`clasificacion-publica.component.ts`), con el estilo del móvil y la tabla de la Clasificación del participante (B26):

- **Cabecera**: "Klasifika" a la izquierda y **el nombre de la competición a la derecha**, donde el participante tiene su nombre (aquí no hay sesión). Se probó la organización ("Bonobo") y sobraba. Hoy el logo va al pie.
- **Título**: **"Clasificación" y al lado "● En directo", igual que en el B26** (inline, centrado con el título), **sin la hora** de la última actualización (hoy sí la lleva: `publica.directo` es "Clasificación en directo · {hora}"; cambio de texto). Se probaron "En directo" alineado por la línea base y en la línea pequeña de encima. Sin conexión, el punto pasa a gris y debajo sale "Sen conexión. A clasificación pode non estar ao día." (`directo.sen_conexion`). En FINALIZADA, "Clasificación final" sin punto.
- **Categorías a todo el ancho** y la tabla Pos. · Equipo · Puntos con **el podio destacado** (raya lima en el 1.º, gris en el 2.º y el 3.º), igual que en el B26. Sin fila propia ni bloque de posición: quien mira no es de ningún equipo.
- **Avisos** en una tarjeta blanca, con los textos de hoy: clasificación oculta, "A competición aínda non empezou" (con el título) y enlace caducado o no encontrado (sin título).
- Sin barra inferior.

### Pasos de entrada del participante (B29, en discusión)

Mismo funcionamiento y textos que hoy (código → equipo → unirse / xa estou / PIN nuevo). Siguen el **estilo del B24** (muro, logo y tarjeta blanca, con las franjas donde acaba la tarjeta en el móvil), porque son la continuación de la pantalla del código y todavía no hay sesión; la cabecera y la barra inferior del B25 llegan después de entrar.

- **El equipo**: la competición y la organización en mayúsculas pequeñas ("SAN GRANITO 2027 · BONOBO") encima del **nombre del equipo en grande** (34 px), y debajo **CATEGORÍA Absoluta · PRAZAS Queda 1** con el formato de los resúmenes; "Xa entrou: Alba Bouzas". Las opciones a todo el ancho: la primera en azul ("Unirme ao equipo") y las demás con borde ("Xa estou no equipo"); si ya hay sesión en el móvil, un recuadro azul claro "Neste móbil estás como…" y "Continuar como…" primero. "Escribir outro código" como enlace al pie, igual que en el B24.
- **Unirme, Quen es? y PIN nuevo**: el título con **la flecha de volver dentro de la tarjeta** (cuadrado gris, sustituye al botón "Volver") y el nombre del equipo en mayúsculas pequeñas encima.
- **Explicar que el PIN lo elige uno mismo** (en una prueba real preguntaron "¿y este PIN qué es? ¿de dónde lo saco?"): encima de los dos campos, el título **"PIN"** y **"Escolle 4 números que recordes, terás que introducilos se cambias de dispositivo."** (textos de Jorge); las etiquetas, "O teu PIN" y "Repíteo"; en "Quen es?", "Introduce o teu PIN". **Sin el recuadro lima "Lembra este PIN"** al unirse: repetía la explicación (en "Elixe un PIN novo" se mantiene). **Textos nuevos.**
- **Los textos de privacidad y de la clasificación pública, en "termos e condicións"**: en vez de los dos párrafos grises, **"Lin e acepto os termos e condicións"** con el enlace dentro, en una fila sobre una línea fina y **con una casilla propia** (cuadrado de 26 px con borde gris; al marcarla, azul con el visto en blanco), sin recuadro alrededor; el enlace abre una hoja (la del B27) con los textos bajo "OS TEUS DATOS" y "A CLASIFICACIÓN É PÚBLICA", y "Entendido". **Textos cambiados** (de `entrada.privacidade` y `entrada.clasificacion_publica`): se quita "; os resultados do equipo consérvanse sen eles" y la clasificación pública queda "O nome do teu equipo e os seus puntos aparecerán na clasificación. Poderana ver o resto de participantes e o público: proxectarase nunha pantalla no rocódromo e tamén se poderá consultar cunha ligazón." El título "PIN" va con el mismo tamaño y peso que las demás etiquetas (14 px). **"Entrar" no se activa hasta marcar la casilla.** Tocar el enlace no marca la casilla. **Por confirmar con Bonobo** (está en el LEEME la pregunta sobre los textos de privacidad): si basta con informar o si hace falta aceptar; la casilla deja constancia de que se informó.
- **PIN**: campos grandes y centrados (28 px, con las cifras separadas) con el teclado numérico; **los dos PIN lado a lado**, y "Os dous PIN non coinciden." en rojo en cuanto los dos tienen 4 cifras. Solo admite cifras.
- **"Lembra este PIN"** en un recuadro **lima claro con una raya lima** a la izquierda: es la nota que más importa. Los textos de privacidad, en gris pequeño (13 px).
- **Quen es?**: cada persona en una fila grande para tocar (56 px) con el círculo de selección; la elegida con borde azul y fondo azul claro. "Entrar" se activa al elegir a alguien.

### Monitor (B27, en discusión)

Como hoy (spec 005), con un paso nuevo al principio: elegir la competición → sus vías → buscar el equipo o la persona → registrar la vía → "Confirmar" vuelve a la búsqueda con "Gardouse o resultado.". Con el estilo unificado del móvil:

- **Mismo formato que las vistas del participante** (B25 y B26): todo en tarjetas blancas separadas; en cada tarjeta pulsable, **una etiqueta pequeña en mayúsculas encima del dato principal** (Barlow Condensed, 22 px) y la flecha: competición ("19/06/2027 · 2 VÍAS" / San Granito 2027), vía ("A TÚA VÍA" / Vía 3; no repite la competición, que ya está en el título) y equipo en la búsqueda ("ABSOLUTA" / Top ou Nada / integrantes). En el registro, la tarjeta de cada persona es como la de un bloque: nombre, **sus puntos a la derecha** ("30 pts"; la zona se ve en el botón marcado), "ZONA ALCANZADA" y **las cuatro zonas en una fila** de 48 px (como 1 · 2 · 3+). Se probaron las zonas en 2 × 2 y la búsqueda como tabla.
- **Cabecera**: "Klasifika" a la izquierda, el nombre del monitor a la derecha y **"Pechar sesión" como icono** (hoy es un botón con texto; el texto va en la etiqueta y el *tooltip*). Sin barra inferior (el monitor no tiene pestañas). Hasta 600 px de ancho, para la tablet.
- **Primero, elegir la competición**: el monitor arbitra una competición cada vez, así que la primera pantalla es "As túas competicións" con **un bloque por competición** (tarjeta blanca separada, como las de Bloques y Vías; nombre en Barlow Condensed y, debajo, "19/06/2027 · 2 vías"). Hoy salen todas las competiciones con sus vías en una sola pantalla.
- **Sus vías en esa competición**: el nombre de la competición como título, con la flecha de volver; **un bloque pulsable por vía** ("Vía 3 ›"). Se probaron primero como filas de una tabla. **Por decidir**: si solo tiene una competición, entrar directamente en sus vías.
- **Buscar**: título "Vía 3" con **la flecha de volver** (como en el B23; sustituye al botón "Volver ás miñas vías"), el campo de 48 px con lupa y los resultados en una tabla: **la categoría en mayúsculas pequeñas encima del equipo** y los integrantes en gris (mismo esquema que los resúmenes). Tras confirmar, "✓ Gardouse o resultado." en lima bajo el título.
- **Registrar**: título "Vía 3" con la flecha; un resumen EQUIPO · CATEGORÍA con el formato de siempre; **una tarjeta por persona** (nombre en Barlow Condensed, estado "Zona 1 · 30 pts" o "Sen rexistrar", papelera si hay resultado), "ZONA ALCANZADA" y **las cuatro zonas en 2 × 2** (en una fila desde 560 px, en la tablet), como reparte hoy la app 4 botones en el móvil; debajo, "Non intentada" a todo el ancho si no hay resultado.
- **Competiciones y vías en bloques grandes** (96 px de alto; nombre de la competición a 28 px y "Vía 3" a 32 px): cada monitor tiene pocas, así que se aciertan mejor con el dedo. La vía sin etiqueta encima (se quitó "A TÚA VÍA").
- **Sin papelera al registrar**: **tocar otra vez la zona marcada la desmarca** (lo mismo con "Non intentada"), pero **no se guarda nada hasta "Confirmar"**. Si se desmarca a alguien que ya tenía resultado, su estado pasa a "Borrarase ao confirmar" (rojo, **texto nuevo**) y al confirmar se pide la confirmación de siempre ("Borrar o resultado de…?").
- **Sin "Cancelar" ni "Buscar outro equipo ou persoa"**: los dos hacían lo mismo que la flecha de volver (el monitor va en línea recta: buscar, registrar, volver). Para deshacer un toque se vuelve a tocar; para descartarlo todo, la flecha ← abre la hoja "Tes cambios sen gardar". Se probó "Cancelar" (volver a lo guardado sin salir), como en el organizador, donde sí tiene sentido porque se queda en la prueba y pasa a la siguiente.
- **Confirmaciones en una hoja que sube desde abajo** (y no con el aviso del navegador, que en el móvil sale con el aspecto del sistema, "klasifika.example dice…" y los botones en otro idioma). En la app sería `app-dialogo-confirmacion`, que ya existe. Fondo oscurecido, título en Barlow Condensed, explicación y dos botones a todo el ancho: **el seguro primero, en azul y con el foco** ("Seguir editando" / "Non, volver") y **el que pierde datos debajo, en rojo con borde** ("Descartar e saír" / "Borrar"), para que un toque rápido no borre nada. Se cierra tocando fuera, con Esc o con el botón seguro. En la tablet o el PC (desde 700 px), centrada. Dos casos: salir con cambios ("Tes cambios sen gardar") y confirmar un borrado ("Borrar o resultado?"). **Textos nuevos.**
- **Lo marcado sin guardar** va con borde azul y fondo azul claro, como en el organizador (B23); al confirmar, azul relleno.
- **"Confirmar"** a todo el ancho, siempre con el mismo texto y activo **solo cuando hay algún cambio y nadie queda sin marcar** (la regla de hoy para el monitor; quien tenía resultado y se desmarcó no cuenta como sin marcar, porque eso es borrarlo); si falta alguien, debajo la nota "Marca un nivel ou «Non intentada» para cada persoa". "Confirmar" ocupa todo el ancho.

### Monitor en la tablet (B28, en discusión)

Mismo estilo, mismos textos y mismas reglas que el B27 (zonas que se desmarcan al volver a tocarlas, "Confirmar" solo si nadie queda sin marcar, hoja de confirmación al salir con cambios o al borrar). Lo que cambia es que **aprovecha el ancho**:

- **Competiciones en 2 columnas y vías en 3** (2 en vertical), bloques grandes (120 px; "Vía 3" a 40 px).
- **Dentro de una vía, todo en una pantalla**: a la izquierda (unos 360 px) la búsqueda y **la lista de equipos** en una tarjeta con su propio *scroll*; a la derecha, el registro del equipo elegido. **No hay que ir y volver entre buscar y registrar.**
  - El equipo elegido se marca en la lista **como la fila propia de la clasificación** (azul muy claro y raya azul a la izquierda).
  - **En la lista se ve qué equipos ya hicieron la vía**: "✓ Feita" en azul (**texto nuevo**). En el móvil no se ve, porque la lista y el registro van en pantallas distintas.
  - Sin equipo elegido, a la derecha: "Escolle un equipo ou unha persoa" y "Busca á esquerda e toca o equipo para rexistrar a vía." (**textos nuevos**).
  - **Al confirmar se queda en la vía**: la derecha vuelve al estado vacío, sale "✓ Gardouse o resultado." junto al título, el equipo pasa a "Feita" y el cursor vuelve a la búsqueda para el siguiente. Cambiar de equipo con cambios sin guardar abre la hoja "Tes cambios sen gardar".
- **Horizontal**: las dos personas lado a lado, con las zonas en 2 × 2 y botones de 56 px. **Vertical** (hasta 1000 px): una persona debajo de otra, con las zonas en una fila.
- **La hoja de confirmación, centrada** (en la tablet no hace falta que suba desde abajo).
- Cabecera un poco más alta (64 px) y títulos a 32 px; el resto de tamaños, como en el móvil.

### Resto del participante (B26, en discusión)

Misma base que el B25 (cabecera, fondo grafito, tarjetas blancas, barra inferior) y los textos de hoy.

- **Vías** (solo lectura: las registra el monitor): el resumen como en Bloques ("5 de 6 vías feitas", puntos y barra) y **una tarjeta por vía igual que la de Bloques**: "V1" y sus puntos en gris ("Sen rexistrar" en gris claro), **"Zona alcanzada:"** (**texto nuevo**) y **un bloque a todo el ancho solo con la zona alcanzada** ("Zona 3", en azul oscuro sobre azul muy claro, Barlow Condensed 24 px; sin resultado, "Aínda sen rexistrar" en gris, **texto nuevo**, y sin puntos arriba). Se probaron las cuatro zonas 0 · 1 · 2 · 3 con la alcanzada marcada (en azul relleno se confundía con un botón; con borde seguía pareciendo que había que elegir); el lector de pantalla lee "V1: Zona 3, 100 puntos". Se probaron antes una tabla con una fila por vía y una tarjeta con "V1 · Zona 3 · 100 pts" en una línea.
- **Puntos, en tres bloques**: 1) **"Total do equipo"** con los puntos en grande (hoy va al final); 2 y 3) **cada persona**: su nombre como título **con su total al lado** (a la derecha, en grande y en blanco) y debajo **una tabla de Bloques y otra de Vías** (una fila por prueba con sus puntos, "—" si no hay resultado, y al final "Subtotal de bloques" / "Subtotal de vías" en una fila gris). Se probó el total en una tarjeta debajo de las tablas. Se descartó poner bloques y vías en dos columnas dentro de una sola tabla.
- **Clasificación**: título **"Clasificación" y al lado el punto lima "En directo"** (antes ponía "Clasificación en directo" y otra vez "En directo"), las categorías en **control segmentado** (como en el B23) y una tabla Pos. · Equipo · Puntos. **La fila propia en azul muy claro con una raya azul a la izquierda, sin "Vós" ni "Ti"** (el lector de pantalla sí dice "o voso equipo"). Si la organización la oculta, solo el aviso en una tarjeta blanca.
  - **La pantalla tiene dos partes: primero "A vosa posición" y después "Clasificación · En directo"** con la tabla completa ("A túa posición" en individual; **textos nuevos**). El primer bloque es una tarjeta con:
    - **Arriba, en una línea** (modelo que trajo Jorge): la posición en grande a la izquierda (Barlow Condensed, 44 px); en medio, la categoría pequeña, en mayúsculas y gris ("ABSOLUTA"), encima del nombre del equipo; a la derecha, los puntos (28 px).
    - **Debajo, el equipo de delante y el de detrás**, una fila cada uno: flecha ▲/▼, nombre y su posición en gris, y la distancia ("230 pts por diante", "140 pts por detrás"). Si van primeros, en lugar del de delante, "Ides en cabeza" con la flecha en lima; si hay empate, una fila "=" con el equipo empatado y "Empate"; si van últimos, sin fila de detrás.
    - Siempre la de su categoría, aunque se mire otra. Los puntos se calculan, no se guardan.
    - Se probaron antes una tarjeta en tres líneas con "A 230 pts do 1.º" (costaba leerla) y la línea sola sin distancias (quedaba rara).
  - **El podio destacado**: en 1.º, 2.º y 3.º la posición va más grande (26 px) y la fila lleva una raya a la izquierda, **en oro, plata y bronce**, y **el número en ese color**: raya en el tono claro (oro `#d4a72c`, plata `#a9b4be`, bronce `#b0703c`) y número en un tono algo más oscuro (`#a77c0c`, `#7d8894`, `#b0703c`) para que tenga contraste suficiente (3:1 o más como texto grande, también sobre el azul claro de la fila propia). **Colores nuevos, fuera de la paleta**: hay que enseñárselos a Bonobo. **La tarjeta "A vosa posición" también**: si el equipo está en el podio, raya a la izquierda **solo en la fila de su posición** (en toda la tarjeta quedaba también al lado del equipo de delante y del de detrás) y número de la posición en su color. Se probó lima en el 1.º y gris en el 2.º y el 3.º, y se descartaron una presa de color, la raya como cinta de vía y un podio en miniatura. También en el B30. Si el equipo propio está en el podio, lleva la raya del podio y el fondo azul claro.
  - **Categorías a todo el ancho**, con los tres botones iguales y de 44 px.
  - Se dejaron para más adelante los nombres de la pareja bajo el equipo y fijar la fila propia abajo al desplazarse.
- **Benvida** (inscripción abierta, sin barra inferior como hoy): una tarjeta con el estado **"Inscrición aberta" en lima** (el color de los cambios de estado), la explicación y "Comprobar de novo"; debajo, "Xa estás dentro" con la competición, y los datos (equipo, categoría, integrantes; nombre y talla con "Editar") en **tablas de dos columnas**.

**Contraste del gris claro.** El gris de "sen resultado" ("Sen facer", "Sen rexistrar", "—", las zonas no alcanzadas, la papelera, el ejemplo del código) era `#9aa5b1`: 2,5:1 sobre blanco, por debajo del 4,5:1 de WCAG AA, y en el móvil, con la luz del rocódromo, se perdía. Pasa a **`#6b7785` (4,6:1)**, que sigue siendo más suave que el gris de los puntos (`#5f6b78`, 5,4:1). Cambiado en B23, B24, B25 y B26. Se mantienen el botón desactivado (los desactivados no cuentan) y el interruptor del B21 (no es texto).

**Problema encontrado: títulos sobre las franjas.** En páginas largas, al bajar, los títulos de sección pasan por encima de las franjas (el muro es fijo). "Eliminar competición" quedaba en blanco sobre lima (1,7:1) y "Categorías" queda en blanco sobre el azul (unos 3,7:1). En el B19, a 1024 px, "Monitores" queda sobre la franja lima. En la lista no pasaba porque el contenido era corto. Por decidir cómo resolverlo.

## Pendiente

- **Fila en preparación dentro de Activas**: en B5 se decidió que la modalidad ocupara el sitio de los inscritos, pero en una tabla mixta eso la deja debajo de la cabecera "Inscritos". En B6 está en su columna, con "—" en inscritos. Falta confirmarlo.
- **Aviso `sinFinalizar`** de la spec 012: hay que mantenerlo en la lista nueva; falta decidir dónde se ve.
- **Nombres de estado**: la tabla usa "En preparación", pero en el resto de la app el estado se llama "Borrador" (`estado.BORRADOR` en `gl.ts`). Hay que unificarlos: es una clave de i18n y los tests que comprueban ese texto. Va en la spec 014.
- **Monitores en la barra lateral**: hoy se gestionan dentro de cada competición (`monitores.component.ts`). Pasarlos a una pantalla de la organización es un cambio de navegación, no solo de estilo. Va en la spec 014. **Boceto: B34.**
- **Tablas largas**: con muchas filas, el muro (`position: fixed`) y la barra (`sticky`) se quedan quietos y la tabla pasa por encima (probado con 28 filas). Lo que se pierde es la fila de cabecera. En la lista apenas pasa (unas 2 competiciones al año), pero en Parellas (24-26 equipos) sí. Se decide al diseñar Parellas: no hacer nada, una tabla por categoría o un buscador.
- **Texto sobre el muro**: los títulos van a la izquierda y caen sobre Capri Blue o Graphite (visto a 1440 px; calculado para 1024 y 1920 px). Hay que revisarlo en cada pantalla nueva que ponga texto más a la derecha, donde están Silver y Turquoise.
- **Tablas accesibles**: la maqueta usa `div` con CSS grid. En Angular, `<table>` de verdad (o roles ARIA) para que los lectores de pantalla las lean como tablas.

- **(Resuelto en el B10) El muro escala con la ventana**: el SVG usa `preserveAspectRatio="xMidYMid slice"`, así que a 1920 px los paneles y los T-nuts se ven un 33 % más grandes que a 1440. Para que tengan siempre el mismo tamaño, paneles y T-nuts tendrían que repetirse a tamaño fijo y los volúmenes, colocarse aparte. Por decidir.
- **A 1024 px**, "Inscrición aberta" y "40 participantes" pasan a dos líneas en las tablas.

## Comprobado

- **Back**: la lista ya recibe lo que necesita. `CompeticionResumenDto` trae `personasPorEquipo` (modalidad: 1 individual, 2 por parejas), `totalEquipos` y `totalParticipantes`. No hay que ampliar el DTO.
- **Colores y estilo nuevos**: no están en la paleta validada con Bonobo (`styles.css`: "no cambian"). Hay que enseñárselos.
- **Coherencia**: si el organizador pasa al estilo "muro", el participante y la pantalla pública tendrían que seguirlo más adelante.
- **Por diseñar**: el interior de la competición (cabecera, navegación de apartados en la barra lateral, Datos básicos con "Eliminar", Parellas, Resultados), con este mismo estilo.
