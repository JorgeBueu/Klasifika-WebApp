# Plan - 006-navegacion-organizador

Spec: `specs/006-navegacion-organizador/spec.md` (aprobada, v2). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/006-navegacion-organizador`.

**v2:** los apartados 0 a 6 describen la v1, ya implementada (T1 a T5). El apartado 7 dice qué cambia con la v2 de la spec y qué decisiones de los apartados 0 y 1 quedan sustituidas; donde se contradigan, manda el apartado 7.

**Solo cambia el front.** El back no se toca: "Seguinte" usa el `PUT .../borrador` que ya existe, "Abrir inscricións" el `POST .../abrir-inscripcion`, y la asignación, la lista de parejas y los resultados usan los endpoints de la 002 y la 005. No hay migraciones ni códigos nuevos.

Parte del código de la 003 a la 005 y sigue sus patrones: componentes *standalone* con signals; `CompeticionComponent` como **único contenedor** que guarda `detalle` y hace las peticiones de la competición (guardados, abrir, empezar, finalizar), y los hijos (`FormularioConfiguracionComponent`, `ParejasComponent`, `MonitoresComponent`, `ResultadosComponent`…) avisan al contenedor con `output`; todos los textos en `gl.ts`; tests con Vitest (`HttpTestingController`, polyfill de `<dialog>`). Sin Testcontainers, k6 ni GitHub Actions.

## 0. Decisiones que Jorge debería conocer

Estas decisiones de plan se pueden cambiar antes de empezar T1:

- **D1 (una sola ruta con el apartado como parámetro)**: la competición sigue siendo **un solo componente** (`CompeticionComponent`) en una sola ruta que acepta `competiciones/:id` y `competiciones/:id/:apartado` (un `UrlMatcher`). El apartado llega como `input` y el contenedor pinta su contenido con `@switch`. Como es la misma ruta, Angular reutiliza el componente al cambiar de pestaña: no vuelve a leer la competición en cada clic y las reacciones a errores siguen en un solo sitio. Alternativa descartada: rutas hijas (`children`) con un componente por pestaña y un servicio compartido para `detalle`; obliga a repartir las peticiones y los rechazos (RF13 de la 003) entre varios componentes y a usar `canDeactivate` para los cambios sin guardar.
- **D2 (direcciones)**: `competiciones/:id/paso-1` y `.../paso-2` (asistente, solo en BORRADOR); `.../datos-basicos`, `.../vias-monitores`, `.../parellas` (parejas) o `.../participantes` (individual) y `.../resultados`. Los pasos tienen dirección propia, distinta de las pestañas, porque un paso no equivale a una pestaña (B3): así la dirección de un paso fuera de BORRADOR siempre lleva a la de por defecto. En individual, `parellas` lleva a `participantes` y al revés en parejas (se corrige sin error), así que la dirección antigua `competiciones/:id/parellas` de la 003 funciona en las dos modalidades (RF4).
- **D3 (paso 2 sin pruebas, solo al entrar por dirección)**: la regla de I1 (paso 2 de una competición sin bloques ni vías guardados → paso 1) se aplica solo al **cargar** la pantalla (dirección escrita, enlace o recarga), no al llegar con "Seguinte". Si no, una competición guardada con 0 bloques y 0 vías no podría llegar nunca al paso 2 y, por tanto, a "Abrir inscricións".
- **D4 (pestañas como botones)**: las pestañas y el indicador del asistente son `<button>` (no `routerLink`), para poder preguntar por los cambios sin guardar antes de navegar (RF10). El botón "atrás" del navegador no pregunta (fuera de alcance en la spec).
- ~~**D5**~~ (sustituida en la v2 por V-2 y V-3, apartado 7). **D5 (barra inferior "pegada", no flotante)**: la barra inferior usa `position: sticky; bottom: 0` al final del contenido. Siempre está visible al desplazarse, pero ocupa su sitio en la página, así que nunca tapa el último elemento (RF17), sin calcular márgenes.
- **D6 (pestañas en un móvil estrecho)**: una sola fila con desplazamiento horizontal (`overflow-x: auto`, `white-space: nowrap`), y la pestaña activa se lleva a la vista con `scrollIntoView`. Alternativa descartada: saltar de línea, que en el móvil deja dos filas de pestañas de distinto ancho.

**Pregunta abierta para Jorge (antes de T5):**
- **P1 (barra lateral del organizador en el móvil)**: la spec (RF17) pide que la cabecera, el indicador, las pestañas y la barra inferior se puedan usar en el móvil, pero no dice nada del marco del organizador (`MarcoComponent`). Hoy, en un ancho de móvil, su barra lateral (logo, usuario, "Competicións", "Pechar sesión") se apila encima del contenido y ocupa media pantalla antes de llegar a la competición. Opciones: (a) dejarlo como está en esta spec y tratarlo después como un cambio pequeño; (b) compactarlo en esta spec (por ejemplo, una franja superior de una línea por debajo de 768 px), que sería un cambio de la spec. Propuesta del planner: (a), porque está fuera de lo que dice la spec; se puede hacer después sin spec, como cambio de estilos en modo plan.

## 1. Decisiones técnicas

- **T-1. Apartados en funciones puras** (`apartados.ts`, nuevo): `apartadosDe(estado, individual)`, `apartadoPorDefecto(estado, individual)` y `resolverApartado(pedido, detalle, { alCargar })`. Concentran RF2 a RF4 y B3/I1 y se prueban sin pantalla.
- **T-2. Resolución en el contenedor**: un `effect` sobre `detalle()` y `apartado()` calcula el apartado efectivo con `resolverApartado`; si no coincide con la dirección, hace `router.navigate([...], { replaceUrl: true })` (sin dejar rastro en el historial). Recargar tras una vista desactualizada solo cambia `detalle`: el mismo `effect` deja la pestaña si existe en el estado nuevo o lleva a la de por defecto, y un paso se mantiene en BORRADOR y lleva a la pestaña por defecto fuera de él (RF6, B3).
- **T-3. Botones fuera del formulario**: `FormularioConfiguracionComponent` deja de tener botones y de emitir `gardarBorrador/abrirInscricions/gardar/cancelar`; su método `valores()` pasa a ser público y el contenedor lo llama (con `viewChild`) cuando se pulsa un botón de la barra inferior. Así la barra es una sola, común a todas las pestañas (RF12).
- **T-4. Barra inferior** (`BarraAccionesComponent`, nuevo, de presentación): inputs `estado`, `apartado`, `enviando`, `sinCategorias`; outputs `gardarBorrador`, `seguinte`, `anterior`, `abrirInscricions`, `gardar`, `empezar`, `finalizar`. Decide qué botones pinta según RF12; el principal, a la derecha.
- **T-5. "Abrir inscricións" desde el paso 2**: envía los datos **guardados** con la versión actual: `configuracionGardada(detalle)` (nueva en `competicion.util.ts`) convierte `valoresGardados` en `ValoresConfiguracion` con solo los niveles visibles. Un rechazo de datos (también SIN_CATEGORIAS) pone `errores`, navega a `paso-1` y vuelve a leer la competición (para ver las categorías actuales) sin borrar `errores`.
- **T-6. Relectura al abrir "Datos básicos" en INSCRIPCION_ABIERTA** (RF13): `irA('datos-basicos')` primero hace `obtener` y navega con la respuesta (como el antiguo `editar()`); al cargar la pantalla en esa pestaña no se lee dos veces.
- **T-7. Vista desactualizada ampliada** (RF6): `DESACTUALIZADOS` de `competicion.util.ts` pasa de 4 a 7 códigos (+ INSCRIPCION_CERRADA, RESULTADOS_CERRADOS, PRUEBA_NO_ENCONTRADA). Los hijos que hoy los muestran como error avisan al contenedor con un `output vistaDesactualizada(codigo)`: `ParejasComponent` (y `AltaEquipoComponent`) con INSCRIPCION_CERRADA y `MonitoresComponent` en `asignar` con CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA. `ResultadosComponent` ya emite `resultadosCerrados`. El contenedor llama a `recargar('aviso.' + codigo)`. `ResultadosComponent` sigue usando su propia `reaccionResultados` (la 005) para sus errores: lo de `DESACTUALIZADOS` solo afecta a quien llama a `clasificarRechazo`.
- **T-8. Preguntas de cambios sin guardar** (RF10, RF12): `confirmacion` del contenedor pasa a ser `{ tipo: 'SAIR', destino: Apartado | 'lista' } | { tipo: 'DESCARTAR_EMPEZAR' } | { tipo: 'EN_CURSO' | 'FINALIZADA' } | null`. Solo se pregunta si el apartado es `paso-1` o `datos-basicos` (en INSCRIPCION_ABIERTA) y `formulario()?.haiCambios()`. "Descartalos e continuar?" aceptado → `reinicio++` (el formulario vuelve a lo guardado) y se abre la confirmación de "Empezar".
- **T-9. Códigos de "Empezar"/"Finalizar" sobre la barra** (RF12): signal `codigosBarra`, pintada justo encima de `<app-barra-acciones>`; se vacía en `irA`, en cada acción de la barra y en cada guardado.

## 2. Back

No cambia. Las suites del back no se tocan ni hace falta ejecutarlas en esta spec.

## 3. Front

### 3.1 Estructura (`front/src/app`)

```
app.routes.ts                                   { matcher: coincidirCompeticion, component: CompeticionComponent };
                                                  se quita la ruta 'competiciones/:id/parellas' (la cubre el matcher)
features/competiciones/competicion/
  competicion.routes.ts                         coincidirCompeticion (UrlMatcher, sustituye a redirigirParellas)
  apartados.ts                                  NUEVO: tipo Apartado y funciones puras (T-1)
  competicion.component.ts                      contenedor: input `apartado`, navegación, @switch por apartado,
                                                  barra inferior, preguntas, recargas (T-2, T-5 a T-9)
  navegacion-competicion.component.ts           NUEVO: indicador de paso (BORRADOR) o pestañas (resto)
  barra-acciones.component.ts                   NUEVO: barra inferior (T-4)
  formulario-configuracion.component.ts         sin botones ni aviso de categorías; valores() público (T-3)
  competicion.util.ts                           DESACTUALIZADOS (7 códigos), configuracionGardada(d) (T-5, T-7)
  monitores.component.ts                        dos columnas; "Asignación de vías"; output vistaDesactualizada (T-7)
features/competiciones/parejas/parejas.component.ts       output vistaDesactualizada con INSCRIPCION_CERRADA (T-7)
features/competiciones/parejas/alta-equipo.component.ts   output vistaDesactualizada con INSCRIPCION_CERRADA (T-7)
core/i18n/gl.ts                                 textos de 3.3; se quitan 'competicion.editar' y 'competicion.cancelar'
```
`CabeceraCompeticionComponent` y `BarraEstadosComponent` ya cumplen RF1 (nombre, fecha con `formatearData` en dd/mm/aaaa, 4 pasos sin botones): no cambian. "← Volver" sigue en el contenedor, encima de la cabecera. `ResumenConfiguracionComponent`, `CategoriasComponent` y `ResultadosComponent` no cambian.

### 3.2 Comportamiento clave

**`competicion.routes.ts`**
```ts
/** competiciones/:id y competiciones/:id/:apartado en UNA ruta: el componente se reutiliza al cambiar de pestaña. */
export const coincidirCompeticion: UrlMatcher = (segmentos) => {
  if (segmentos[0]?.path !== 'competiciones' || segmentos.length < 2 || segmentos.length > 3) return null;
  const posParams: Record<string, UrlSegment> = { id: segmentos[1] };
  if (segmentos[2]) posParams['apartado'] = segmentos[2];
  return { consumed: segmentos, posParams };
};
```
Con `withComponentInputBinding()`, `id` y `apartado` llegan como `input`. `competiciones` (la lista) tiene un solo segmento, así que no choca.

**`apartados.ts`**
```ts
export type Apartado = 'paso-1' | 'paso-2' | 'datos-basicos' | 'vias-monitores' | 'parellas' | 'participantes' | 'resultados';

/** Orden fijo de RF2. */
export function apartadosDe(estado: EstadoCompeticion, individual: boolean): Apartado[]
//  BORRADOR -> ['paso-1', 'paso-2']
//  INSCRIPCION_ABIERTA, FINALIZADA -> ['datos-basicos', 'vias-monitores', lista]
//  EN_CURSO -> ['datos-basicos', 'vias-monitores', lista, 'resultados']
//  lista = individual ? 'participantes' : 'parellas'

/** RF3. */
export function apartadoPorDefecto(estado: EstadoCompeticion, individual: boolean): Apartado
//  BORRADOR -> 'paso-1'; INSCRIPCION_ABIERTA -> lista; EN_CURSO -> 'resultados'; FINALIZADA -> 'datos-basicos'

/** RF4, B3, I1 (D3). `pedido` es el segmento de la dirección (o null). */
export function resolverApartado(pedido: string | null, d: CompeticionDetalle, opciones: { alCargar: boolean }): Apartado
//  1. 'parellas' <-> 'participantes' según la modalidad;
//  2. si no está en apartadosDe(...) -> apartadoPorDefecto(...);
//  3. si es 'paso-2', opciones.alCargar y d.numBloques === 0 && d.numVias === 0 -> 'paso-1';
//  4. si no, el pedido.

/** Para RF5: a dónde ir tras cada cambio de estado propio. */
export function apartadoTrasCambio(estadoNuevo: EstadoCompeticion, individual: boolean): Apartado
//  INSCRIPCION_ABIERTA -> lista; EN_CURSO -> 'resultados'; FINALIZADA -> 'datos-basicos'
```

**`CompeticionComponent`** (contenedor)
- Inputs: `id` (como hoy) y `apartado = input<string | undefined>()`.
- `cargar(id)` como hoy, y marca `alCargar = true` hasta la primera resolución. El `effect` de T-2 navega con `replaceUrl` si `resolverApartado(...) !== apartado()`.
- `irA(destino: Apartado)`: vacía `codigosBarra`, `aviso` y `errores`; si hay cambios sin guardar en el formulario visible → `confirmacion = { tipo: 'SAIR', destino }`; si no, navega (en INSCRIPCION_ABIERTA y destino `datos-basicos`, primero relee, T-6).
- Plantilla:
  ```
  ← Volver
  <app-mensajes-error [codigos]="codigosCarga()" />
  @if (detalle(); as d) {
    <app-cabecera-competicion [detalle]="d" />
    <app-navegacion-competicion [estado]="d.estado" [individual]="individual()" [activo]="actual()" (elegido)="irA($event)" />
    aviso + <app-mensajes-error [codigos]="codigos()" />
    @switch (actual()) {
      paso-1 / datos-basicos(INSCRIPCION_ABIERTA): <app-formulario-configuracion [modo]> con <app-categorias categorias>
      datos-basicos(EN_CURSO, FINALIZADA): aviso bloqueado + <app-resumen-configuracion>
      paso-2 / vias-monitores: <app-monitores ... (vistaDesactualizada)="recargar('aviso.' + $event)">
      parellas / participantes: <app-parejas ... (vistaDesactualizada)=...>
      resultados: <app-resultados ... (resultadosCerrados)="recargar('aviso.RESULTADOS_CERRADOS')">
    }
    @if (paso-2 && sin categorías) <p class="aviso-atencion">config.categorias.aviso</p>
    <app-mensajes-error [codigos]="codigosBarra()" />
    @if (d.estado !== 'FINALIZADA') <app-barra-acciones ... />
  }
  <app-dialogo-confirmacion ... />
  ```
  Cada pestaña es un `@case`: al cambiar de pestaña se destruye la anterior, así que lo que estaba a medias se pierde y al volver empieza de cero (RF10, I8) sin código extra.
- Acciones de la barra:
  - `gardarBorrador()`: `PUT .../borrador` con `formulario.valores()`; éxito → `detalle.set(nuevo)`, `aviso = 'competicion.gardado'`, se queda en `paso-1` (RF7).
  - `seguinte()`: el mismo `PUT`; éxito → `detalle.set(nuevo)` y navega a `paso-2` (sin `replaceUrl`); datos → `errores` y se queda; desactualizada → `recargar` (RF8).
  - `anterior()`: navega a `paso-1`, sin enviar nada (RF9).
  - `abrirInscricions()`: `POST .../abrir-inscripcion` con `configuracionGardada(detalle)`; éxito → `detalle.set(nuevo)` y navega a la lista (`parellas`/`participantes`) (RF5); datos → `errores`, navega a `paso-1` y relee sin borrar `errores` (RF9, T-5); desactualizada → `recargar` (con COMPETICION_MODIFICADA, el `effect` deja `paso-2`, B3).
  - `gardar()` (INSCRIPCION_ABIERTA): `PUT .../configuracion`; éxito → `detalle.set(nuevo)`, `aviso = 'competicion.gardado'`, sigue en `datos-basicos` (RF13).
  - `empezar()`: si hay cambios sin guardar en `datos-basicos` → `DESCARTAR_EMPEZAR`; si no → confirmación `EN_CURSO`. `finalizar()` → confirmación `FINALIZADA`. Éxito → `detalle.set(nuevo)` y navega a `apartadoTrasCambio` (RF5); códigos de datos → `codigosBarra` (T-9).
- "← Volver" como hoy (RF14 de la 003), con el nuevo tipo `{ tipo: 'SAIR', destino: 'lista' }`.
- Se quitan `editando`, `editar()` y `cancelarEdicion()` (D1 de la spec).

**`NavegacionCompeticionComponent`** (presentación): inputs `estado`, `individual`, `activo`; output `elegido(Apartado)`. En BORRADOR pinta el indicador "1 Datos básicos · 2 Vías e monitores" como texto, sin botones, con el paso actual resaltado (`aria-current="step"`). En el resto, `<nav>` con un `<button>` por `apartadosDe(...)`, la activa con `aria-current="page"`, altura mínima de 44 px y desplazamiento horizontal (D6).

**`BarraAccionesComponent`**: `position: sticky; bottom: 0`, fondo blanco y borde superior; `display: flex; justify-content: space-between`; botones de 44 px. Según RF12:
| Estado / apartado | Izquierda | Derecha (principal) |
| --- | --- | --- |
| BORRADOR, paso-1 | "Gardar borrador" | "Seguinte: vías e monitores" |
| BORRADOR, paso-2 | "Anterior" | "Abrir inscricións" (desactivado si `sinCategorias`) |
| INSCRIPCION_ABIERTA, datos-basicos | "Gardar" | "Empezar competición" |
| INSCRIPCION_ABIERTA, resto | (nada) | "Empezar competición" |
| EN_CURSO | (nada) | "Finalizar" |
Con `enviando` todos desactivados. En FINALIZADA el contenedor no la pinta.

**`FormularioConfiguracionComponent`**: se quitan el bloque `.botones`, los `output` y el aviso `sen-categorias`. Lo demás (campos, errores por campo, `<ng-content select="[categorias]">`, `modalidadeBloqueada` en modo `edicion`, recordar puntos, `reinicio`) no cambia. `haiCambios()` y `valores()` públicos.

**`MonitoresComponent`**: plantilla en `.columnas` (`display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 24px`): izquierda, título "Monitores", alta y lista; derecha, título "Asignación de vías" (`monitores.asignacion`, sustituye a `monitores.vias`) y la tabla. En un ancho de móvil se apilan solas. Se quita el `margin-top: 28px`. En `asignar`, CONFIGURACION_BLOQUEADA o PRUEBA_NO_ENCONTRADA → `vistaDesactualizada.emit(codigo)` y no se pinta en `codigosAccion`.

**`ParejasComponent`**: `fallarCarga` emite `vistaDesactualizada('INSCRIPCION_CERRADA')` si llega ese código (todas las acciones pasan por ahí); `AltaEquipoComponent` lo emite también y `ParejasComponent` lo reenvía. El título "Parellas"/"Participantes" del contenedor (`<h2>`) se quita: ya lo dice la pestaña.

### 3.3 Textos (`gl.ts`)

Propuestas (Jorge las revisa en cada tarea). Ningún literal en las plantillas.
- Navegación: `competicion.apartados` (aria: "Apartados da competición"), `competicion.pasos` (aria: "Pasos do borrador"), `apartado.datos_basicos` ("Datos básicos"), `apartado.vias_monitores` ("Vías e monitores"), `apartado.paso` ("{n} {nome}"). "Parellas", "Participantes" y "Resultados" reutilizan `competicion.parellas`, `competicion.participantes` y `resultados.titulo`.
- Barra: `competicion.seguinte` ("Seguinte: vías e monitores"), `competicion.anterior` ("Anterior"). Ya existen `competicion.gardar_borrador`, `competicion.abrir_inscricions`, `competicion.gardar`, `competicion.empezar`, `competicion.finalizar`, `competicion.gardado` ("Gardáronse os cambios.") y `config.categorias.aviso`.
- Preguntas: `competicion.descartar_continuar` ("Tes cambios sen gardar. Descartalos e continuar?"); `competicion.sair_sen_gardar` ya existe.
- Monitores: `monitores.asignacion` ("Asignación de vías"); `monitores.vias` se quita si queda sin uso; `monitores.sen_vias_competicion` ("Esta competición non ten vías.") ya existe.
- Avisos de recarga: `aviso.INSCRIPCION_CERRADA` ("A competición xa rematou: a inscrición está pechada. Cargouse de novo co seu estado actual."), `aviso.RESULTADOS_CERRADOS` ("A competición xa non está en curso. Cargouse de novo co seu estado actual."), `aviso.PRUEBA_NO_ENCONTRADA` ("Alguén cambiou as vías da competición. Cargáronse as actuais.").
- Se quitan `competicion.editar` y `competicion.cancelar` (sin uso tras T3).

## 4. Estrategia de tests

**Back**: no cambia; no se escriben ni se ejecutan tests del back en esta spec.

**Front** (Vitest, `cd front && npm test`). Primero el test, después el código. Durante cada tarea, solo los tests de la tarea (`npx ng test --include=...`); al final, la suite completa una vez, en primer plano.
- Unitarios puros: `apartados.spec.ts` (nuevo: tabla de RF2, por defecto de RF3, `resolverApartado` con cada caso de RF4, B3 e I1, y `apartadoTrasCambio`), `competicion.routes.spec.ts` (reescrito: el matcher acepta 2 y 3 segmentos, rechaza `competiciones` sola y 4 segmentos), `competicion.util.spec.ts` (+ 7 códigos de vista desactualizada, `configuracionGardada` solo con niveles visibles).
- Componentes: `navegacion-competicion.component.spec.ts` y `barra-acciones.component.spec.ts` (nuevos), `formulario-configuracion.component.spec.ts` (sin botones; `valores()`), `monitores.component.spec.ts` (+ columnas, título, `vistaDesactualizada`), `parejas.component.spec.ts` (+ INSCRIPCION_CERRADA emite), `competicion.component.spec.ts` (reescrito por apartados: se fija `apartado` con `fixture.componentRef.setInput` y se espía `Router.navigate`).
- RF17 (móvil): en `barra-acciones` y `navegacion-competicion`, se comprueba la clase o el estilo calculado de altura mínima (44 px) y que la barra es `sticky`; el comportamiento real en un móvil se comprueba a mano en el "Hecho cuando" (las herramientas de desarrollo del navegador con un ancho de 375 px).

## 5. Riesgos

- **Bucle de redirecciones**: si `resolverApartado` y la dirección no convergen, el `effect` navegaría sin parar. Se evita porque `resolverApartado` es idempotente (`resolver(resolver(x)) === resolver(x)`), con un test que lo comprueba para todos los apartados y estados.
- **`effect` que navega**: navegar dentro de un `effect` debe ir en `untracked` y solo cuando haya `detalle`; un test comprueba que no se llama a `navigate` mientras se carga.
- **`competicion.component.spec.ts` es grande** (unos 40 tests): se reescribe por partes en cada tarea; ningún test se borra sin otro que cubra el mismo requisito con la navegación nueva.
- **El marco del organizador en el móvil**: la barra lateral de `MarcoComponent` se apila encima del contenido en un ancho de móvil y ocupa media pantalla. RF17 solo habla de la pantalla de la competición; ver la pregunta para Jorge.
- **Botón "atrás" del navegador** con cambios sin guardar en "Datos básicos": no pregunta (fuera de alcance de la spec y de la 003).
- **Dos lecturas al abrir "Datos básicos"**: la relectura de T-6 solo se hace al pulsar la pestaña, no al cargar la pantalla en ella, para no leer dos veces.

## 6. Qué RF cubre cada parte

| Parte | RF |
| --- | --- |
| `coincidirCompeticion`, `apartados.ts`, resolución en el contenedor | RF2 a RF6 (navegación y recarga), B3, I1 |
| `CabeceraCompeticionComponent` (sin cambios) | RF1 |
| `NavegacionCompeticionComponent` | RF2, RF17 |
| Asistente (paso 1, paso 2), `configuracionGardada` | RF7 a RF9 |
| Preguntas de cambios sin guardar, "← Volver", "Anterior" | RF10, RF11 |
| `BarraAccionesComponent`, `codigosBarra` | RF12, RF17 |
| "Datos básicos" (formulario directo, relectura, resumen) | RF13 |
| `MonitoresComponent` (columnas, solo vías, reacción) | RF14, RF6 |
| `ParejasComponent` y `ResultadosComponent` en pestañas | RF15, RF16, RF6 |
| `DESACTUALIZADOS` ampliado y `vistaDesactualizada` | RF6 |
| `gl.ts` | RF18 |

## 7. v2: cambios tras probar la implementación

La spec v2 (V1 a V4) cambia solo la presentación de la pantalla de la competición. Siguen igual `apartados.ts`, el matcher, las direcciones (D1 a D3), las pestañas como botones fuera de BORRADOR (D4), el desplazamiento horizontal (D6), la vista desactualizada (T-7), la relectura de "Datos básicos" (T-6), las preguntas (T-8), `configuracionGardada` (T-5), `MonitoresComponent`, `ParejasComponent` y `ResultadosComponent`. El back sigue sin cambiar.

### 7.1 Decisiones sustituidas

| Antes (v1) | Ahora (v2) |
| --- | --- |
| D5: barra inferior `sticky` | Sin barra inferior: V-2 (botón de estado arriba) y V-3 (botones al final) |
| T-4: `BarraAccionesComponent` | Se elimina (con su test); la sustituyen `BotonEstadoComponent` y `AccionesFinalComponent` (V-2, V-3) |
| T-9: `codigosBarra` encima de la barra | `codigosEstado` debajo de la cabecera, encima de las pestañas (V-4) |
| `gardarBorrador()` se queda en `paso-1` con "Gardáronse os cambios" | Vuelve a la lista (V-5) |
| Indicador numerado en BORRADOR ("1 Datos básicos", `apartado.paso`) | Pestañas solo visuales (V-1) |
| Aviso de categorías encima de la barra, y en `paso-1` con SIN_CATEGORIAS | Solo junto a "Abrir inscricións" desactivado, en `paso-2` (V-2) |

### 7.2 Decisiones técnicas nuevas

- **V-1. Pestañas solo visuales en BORRADOR** (`NavegacionCompeticionComponent`): en BORRADOR pinta la misma fila `.pestanas` que en los demás estados, pero cada elemento es un `<li>` de una `<ol class="pestanas pasos" [attr.aria-label]="'competicion.pasos' | t">`, no un `<button>`: no recibe el foco con el tabulador, no emite `elegido` y no tiene `(click)`. El del paso actual lleva `.actual` y `aria-current="step"` (mismo resaltado que la pestaña activa); el otro lleva `.inactiva` (`opacity: 0.55; cursor: default`), sin regla `:hover`. Mismo `min-height: 44px` y mismo texto (`apartado.datos_basicos`, `apartado.vias_monitores`), sin números. Se quitan `nombre()`, `TraduccionService` y la clave `apartado.paso`.
- **V-2. Botón de estado arriba** (`BotonEstadoComponent`, nuevo, de presentación): inputs `estado`, `apartado`, `enviando`, `sinCategorias`; outputs `abrirInscricions`, `empezar`, `finalizar`. Pinta:
  | Estado / apartado | Botón | Junto a él |
  | --- | --- | --- |
  | BORRADOR, `paso-1` | ninguno (el componente no pinta nada) | |
  | BORRADOR, `paso-2` | "Abrir inscricións" (desactivado con `enviando` o `sinCategorias`) | si `sinCategorias`: `config.categorias.aviso` debajo del botón, alineado a la derecha |
  | INSCRIPCION_ABIERTA | "Empezar competición" | |
  | EN_CURSO | "Finalizar" | |
  | FINALIZADA | ninguno | |
  Con el aviso visible, el host lleva la clase `con-aviso` (la usa el diseño móvil de V-6).
- **V-3. Botones al final, en el contenedor** (`AccionesFinalComponent`, nuevo, de presentación). Se ponen **en el contenedor**, justo después de `<app-formulario-configuracion>` (o de `<app-monitores>` en el paso 2), y **no dentro de `FormularioConfiguracionComponent`**. Motivo: el formulario sigue sin `output` y el contenedor sigue llamando a `formulario().valores()` (T-3), como ya hace; las categorías están dentro del formulario (`ng-content`), así que los botones quedan después de ellas, como pide RF7 y RF13. Alternativa descartada: devolver los botones y los `output` al formulario; habría que volver a cablear `gardarBorrador/seguinte/gardar` y el paso 2 ("Anterior") seguiría necesitando otro sitio. Inputs `estado`, `apartado`, `enviando`; outputs `gardarBorrador`, `seguinte`, `anterior`, `gardar`. Pinta:
  | Estado / apartado | Izquierda | Derecha |
  | --- | --- | --- |
  | BORRADOR, `paso-1` | "Gardar borrador" | "Seguinte: vías e monitores" (principal) |
  | BORRADOR, `paso-2` | "Anterior" | |
  | INSCRIPCION_ABIERTA, `datos-basicos` | | "Gardar" (principal) |
  | resto | (no se pinta) | |
  Es un bloque normal (`display: flex; flex-wrap: wrap; justify-content: space-between; gap: 12px; margin-top: 16px`), sin `position`, con botones de `min-height: 44px`.
- **V-4. Errores del botón de estado debajo de la cabecera**: `codigosBarra` pasa a llamarse `codigosEstado` y se pinta con `<app-mensajes-error>` justo después de `<app-cabecera-competicion>` y antes de `<app-navegacion-competicion>`. Se vacía igual que antes (`limpiarMensajes`, `empezar`, `pedirEstado`, cambio de pestaña o de paso, guardados). "Abrir inscricións" rechazado por los datos reparte los códigos: los que tienen campo (`extraerCampos`) van a `errores` (junto al formulario del paso 1) y los demás (SIN_CATEGORIAS y cualquier otro general) a `codigosEstado`; después navega a `paso-1` y relee (como en T-5). Se quita la condición que pintaba el aviso de categorías en `paso-1`.
- **V-5. "Gardar borrador" vuelve a la lista**: con éxito, `router.navigate(['/competiciones'])`, sin `aviso` (RF7; RF13 de la 003). Con un rechazo, todo como antes (datos junto al formulario; vista desactualizada → `recargar`, sin volver a la lista). `competicion.gardado` solo lo usa `gardarEdicion()`.
- **V-6. Línea superior y diseño a 375 px**: el contenedor pinta, antes de todo, `<div class="linea-superior">` con "← Volver" y `<app-boton-estado>`. CSS en `competicion.component.css`:
  ```css
  .linea-superior { display: flex; flex-wrap: wrap; align-items: flex-start; gap: 8px 12px; }
  .linea-superior app-boton-estado { margin-left: auto; display: flex; flex-direction: column; align-items: flex-end; gap: 6px; max-width: 100%; }
  .linea-superior .boton { min-height: 44px; height: auto; max-width: 100%; }
  @media (max-width: 480px) {
    .linea-superior app-boton-estado.con-aviso { flex: 1 1 100%; align-items: stretch; }
    .linea-superior app-boton-estado.con-aviso .boton { width: 100%; }
  }
  ```
  Con 375 px (unos 311 px útiles con el relleno del marco), "← Volver" con "Empezar competición" o "Finalizar" caben en una línea; si no cupieran, `flex-wrap` baja el botón a la línea siguiente, alineado a la derecha. En el paso 2 sin categorías (botón desactivado más aviso), el botón pasa a la línea siguiente, a todo el ancho, con el aviso debajo (RF17). Así no hace falta detectar en JavaScript si caben.
- **Textos**: se quita `apartado.paso`; se mantienen `competicion.pasos` (aria de la `<ol>`), `competicion.seguinte`, `competicion.anterior`, `competicion.gardado` y `config.categorias.aviso`. No hay textos nuevos.

### 7.3 Archivos

```
features/competiciones/competicion/
  barra-acciones.component.ts / .spec.ts      SE ELIMINAN
  boton-estado.component.ts / .spec.ts        NUEVOS (V-2)
  acciones-final.component.ts / .spec.ts      NUEVOS (V-3)
  navegacion-competicion.component.ts / .spec pestañas solo visuales en BORRADOR (V-1)
  competicion.component.ts / .css / .spec     línea superior, acciones al final, codigosEstado, gardarBorrador -> lista (V-2 a V-6)
  formulario-configuracion.component.ts       solo el comentario (los botones ya no están en una barra, sino después del formulario)
core/i18n/gl.ts                               - apartado.paso
```

### 7.4 Tests (v2)

- `navegacion-competicion.component.spec.ts`: en BORRADOR hay una `<ol>` con dos `<li>` ("Datos básicos", "Vías e monitores") sin números, ningún `button`; la actual con `aria-current="step"` y `.actual`; la otra con `.inactiva` y `cursor: default`; pulsar cualquiera no emite `elegido`; en los demás estados, igual que antes.
- `boton-estado.component.spec.ts`: la tabla de V-2 (incluido "nada" en `paso-1` y en FINALIZADA); "Abrir inscricións" desactivado con `sinCategorias` y aviso visible, clase `con-aviso`; todos desactivados con `enviando`; cada botón emite su evento; `min-height` de 44 px.
- `acciones-final.component.spec.ts`: la tabla de V-3; nada en el resto; desactivados con `enviando`; cada botón emite su evento; el bloque no es `sticky` ni `fixed`.
- `competicion.component.spec.ts` (adaptado): el ayudante `botonBarra` se sustituye por `botonArriba` (en `.linea-superior`) y `botonFinal` (en `app-acciones-final`); ningún `app-barra-acciones`; "Gardar borrador" con éxito navega a `/competiciones` sin aviso, y con COMPETICION_NO_EN_BORRADOR recarga sin navegar a la lista; los botones del paso 1 están después de las categorías; "Anterior" después de `app-monitores`; "Abrir inscricións" y su aviso en `.linea-superior` solo en `paso-2`; SIN_CATEGORIAS al abrir → `paso-1`, el código debajo de la cabecera (antes de `app-navegacion-competicion`) y no junto al formulario; un código con campo al abrir → junto al formulario; PUNTOS_A_CERO_VIA de "Empezar" debajo de la cabecera y desaparece al cambiar de pestaña; "Gardar" de "Datos básicos" al final del formulario; botones desactivados mientras se envía (arriba y al final).
- `formulario-configuracion.component.spec.ts`: sin cambios de comportamiento (solo textos de los `it` que hablan de "barra inferior").

### 7.5 Riesgos (v2)

- **El selector `app-boton-estado.con-aviso` en el CSS del contenedor**: la clase la pone el hijo en su host (`host: { '[class.con-aviso]': ... }`); el estilo del contenedor llega al host del hijo porque el host forma parte de la plantilla del contenedor. Si no se aplicara, mover esas reglas a `:host(.con-aviso)` dentro del componente.
- **jsdom no calcula el diseño**: el reparto en una o dos líneas a 375 px no se puede probar con Vitest; se comprueba a mano en el "Hecho cuando" (herramientas del navegador a 375 px). Los tests solo comprueban clases y estilos declarados.
- **Tests de la v1 que hablan de la barra**: unos 15 tests de `competicion.component.spec.ts` buscan `app-barra-acciones`; se adaptan, no se borran, salvo los que solo comprobaban la barra (`sticky`, "Gardar" en la barra), que se sustituyen por los de V-3.

### 7.6 Qué RF cubre cada parte (v2)

| Parte | RF |
| --- | --- |
| `NavegacionCompeticionComponent` (pestañas visuales en BORRADOR) | RF2, RF17 |
| `BotonEstadoComponent` y línea superior | RF1, RF9 (aviso), RF12, RF17 |
| `AccionesFinalComponent` | RF7, RF9 ("Anterior"), RF12, RF13 |
| `codigosEstado` debajo de la cabecera | RF1, RF9, RF12 |
| `gardarBorrador` vuelve a la lista | RF7 |
