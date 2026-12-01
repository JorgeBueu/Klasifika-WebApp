# Plan - 007-xestion-parellas

Spec: `specs/007-xestion-parellas/spec.md` (aprobada, v3). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/007-xestion-parellas`, desde `develop` (con la 006 ya fusionada).

**v2:** los apartados 0 a 6 describen la v1, ya implementada (T1 a T3). El apartado 7 dice qué cambia con la v2 de la spec y qué decisiones de la v1 quedan sustituidas; donde se contradigan, manda el apartado 7.

**v3:** el apartado 8 recoge los ajustes W1 a W4 (T6) y manda sobre los apartados 0 a 7 donde se contradigan.

**Solo cambia el front.** El back no se toca (D1 de la spec): la lista ya llega completa con `GET /api/competiciones/{id}/equipos` (`InscripcionService.listar` → `ListaEquiposDto`: `personasPorEquipo`, `categorias` ordenadas por id, que es el orden de creación y el de la configuración, y `equipos` con `categoriaId` y `participantes[].tallaCamiseta`). No hay migraciones, endpoints ni códigos nuevos, y no se ejecuta `./mvnw test`.

Sigue los patrones de la 002 a la 006: componentes *standalone* con signals; `ParejasComponent` es el **contenedor** de la pestaña (guarda `lista` y hace todas las llamadas), y los hijos nuevos son **de presentación** (inputs y outputs, sin servicios HTTP); la lógica se saca a **funciones puras** probadas sin pantalla (como `parejas.util.ts`); todos los textos en `gl.ts`; tests con Vitest y `HttpTestingController`. Sin Testcontainers, k6 ni GitHub Actions.

## 0. Pregunta para Jorge (antes de T2)

- **P1 — respondida:** Jorge aceptó la propuesta: **sin aviso** (V12 de la spec).
- **P1 ("Cambiar código" buscando por el código antiguo).** Si el organizador busca "K7M-4XQ" y pulsa "Cambiar código" en ese equipo, el equipo deja de coincidir con la búsqueda y desaparece de la lista. La spec solo pide el aviso "Gardouse…" al **editar** un equipo o una persona (D13). Propuesta: no hacer nada especial. Es un caso raro, el código nuevo se ve en cuanto se busca por el nombre y no se ha perdido nada. Alternativa: mostrar también el aviso "Gardouse. O equipo xa non se ve cos filtros actuais.", pero eso sería un cambio de la spec.

## 1. Decisiones técnicas

- **T-1. Funciones puras en un archivo nuevo `filtros-parejas.ts`** (junto a `parejas.util.ts`, que ya mezcla columnas, textos y WhatsApp). Concentran RF2 a RF7, RF9 y RF10, y se prueban sin pantalla. Alternativa descartada: meterlas en `parejas.util.ts`, que pasaría de 80 a unas 200 líneas con dos temas distintos.
- **T-2. Un solo concepto de "estado de inscripción" para las dos modalidades.** `estadoInscripcion(equipo, personas)` devuelve `'COMPLETA' | 'CON_PRAZAS' | 'BALEIRO'`. Con `personas = 1`, `'CON_PRAZAS'` no puede salir, así que "Entrou" = `'COMPLETA'` y "Pendente" = `'BALEIRO'`. Solo cambian las opciones que se pintan y sus textos (D3). Alternativa descartada: un tipo aparte para individual, que duplicaría filtros y tests.
- **T-3. El orden por categoría se calcula en el cliente** (`ordenarPorCategoria`): primero la posición de `categoriaId` en `lista.categorias` y después `id` ascendente (es el orden de alta: el back ordena por `e.id` y un equipo nuevo tiene un id mayor). Se aplica sobre `lista().equipos` en un `computed`, así que también se recoloca al instante cuando `reemplazarEquipo` cambia la categoría de un equipo (RF7). Una categoría desconocida (no debería ocurrir) va al final. Alternativa descartada: ordenar en el back, que cambiaría el servidor sin necesidad (D1).
- **T-4. Los filtros y la búsqueda viven en `ParejasComponent`** (signals `filtros` y `filtro`, que ya existe). **Se conservan en las relecturas sin hacer nada especial**, porque el componente no se destruye. Lo he comprobado en `CompeticionComponent`:
  - `recargar()` (vista desactualizada) no pone `detalle` a `null`, solo lo sustituye, así que `@if (detalle(); as d)` sigue siendo cierto;
  - `vista()` sigue siendo `'lista'` mientras la pestaña exista en el estado nuevo (de EN_CURSO a FINALIZADA, sí);
  - por eso Angular **reutiliza** `<app-parejas>`: solo cambian sus inputs `estado` y `refresco`, y su `effect` llama a `cargar(id)`, que no toca `filtro` ni `filtros` (y no vacía `lista` porque el id no cambia).
  Al cambiar de pestaña, el `@switch` destruye el componente y los filtros empiezan de cero, que es lo que pide RF6 (D4). Un test del contenedor fija este comportamiento (T2) para que un cambio futuro no lo rompa sin avisar. Alternativa descartada: un servicio o la dirección para guardar los filtros; no hace falta (D4).
- **T-5. La categoría filtrada que desaparece**: tras cada lectura de la lista (`cargar`, `recargar`), `ajustarFiltros(filtros, lista)` devuelve los mismos filtros o, si `categoriaId` ya no está en `lista.categorias`, los mismos con `categoriaId: null` (RF6).
- **T-6. Editar y cambiar filtros**: `cambiarFiltros(f)` en `ParejasComponent` hace `filtros.set(f)`, `editandoEquipoId.set(null)`, `editandoPersonaId.set(null)` y `ocultoPorFiltros.set(false)`. Así se cierra la edición abierta sin guardar (D13). Teclear en el buscador también borra `ocultoPorFiltros` (la "siguiente acción" de RF6), pero no cierra la edición: la spec solo lo pide para los filtros.
- **T-7. Aviso "Gardouse…"** (RF6, D13): signal `ocultoPorFiltros = signal(false)`. En `guardarEquipo` y `guardarPersona`, después de `reemplazarEquipo(nuevo)`, se comprueba `!this.equiposVisibles().some(x => x.id === e.id)`. Si el equipo ya no se ve, se pone `ocultoPorFiltros` a true y `recienCreado` a null (comparten el sitio). Se borra al empezar cualquier operación (`ejecutar` y `pedirConRecuento`), al cambiar un filtro y al escribir en el buscador. Se pinta con `role="status"` en el mismo bloque que `.creado`, con la clave `clave('oculto_filtros')`.
- **T-8. Componentes nuevos, de presentación:**
  - `FiltrosParejasComponent`: dos grupos (`role="group"` con `aria-label`) de `<button type="button">` con `aria-pressed`. El activo lleva la clase `.activo` (fondo y **borde más grueso y texto en negrita**, para no depender solo del color, RF11). Emite el objeto de filtros completo.
  - `ResumenCamisetasComponent`: un `<button>` de toda la línea con `aria-expanded` y `aria-controls`; las flechas ▸ y ▾ van en un `<span aria-hidden="true">`; signal interna `abierto = signal(false)`. Como el componente se crea al abrir la pestaña, empieza plegado; y como el resumen le llega por input, al cambiar no se pliega (RF10).
  Alternativa descartada: `<details>/<summary>` para la tarjeta. Daría la accesibilidad gratis, pero el estado abierto lo guarda el DOM y es más difícil de probar y de controlar con `aria-expanded`.
- **T-9. Tabla horizontal o vertical (D10)**: el componente pinta **las dos** tablas (`.tabla-horizontal` y `.tabla-vertical`) y el CSS enseña una sola: `@media (max-width: 599px)` oculta la horizontal y muestra la vertical. Con `display: none`, la oculta tampoco existe para los lectores de pantalla. **Punto de corte: 600 px.** La horizontal necesita 9 celdas (cabecera de fila + 8) de unos 56 px más los márgenes, unos 540 px, que no caben a 480 px (el corte que usan `boton-estado` y `competicion.component.css`). Así un móvil grande en horizontal o una tableta pequeña la ven en vertical. Alternativa descartada: una sola tabla que se transforma con CSS (`display: grid` sobre `tr`), que es frágil y menos accesible.
- **T-10. Filas de filtros en el móvil (D9)**: cada grupo es `display: flex; flex-wrap: nowrap; overflow-x: auto;` con botones `white-space: nowrap; min-height: 44px; flex: 0 0 auto`. `:host` lleva `min-width: 0` para que la fila no ensanche la página.
- **T-11. Textos sin resultados (D12)**: se **cambia el valor** de las claves `parellas.sen_resultados` e `individual.sen_resultados` (el código ya las usa a través de `clave('sen_resultados')`) en lugar de crear claves nuevas.

## 2. Back

No cambia. No se ejecutan sus tests en esta spec.

## 3. Front

### 3.1 Estructura (`front/src/app`)

```
features/competiciones/parejas/
  filtros-parejas.ts                     NUEVO: tipos y funciones puras (T-1 a T-3, T-5)
  filtros-parejas.spec.ts                NUEVO
  filtros-parejas.component.ts           NUEVO: filas de filtros (T-8, T-10)
  filtros-parejas.component.spec.ts      NUEVO
  resumen-camisetas.component.ts         NUEVO: tarjeta plegable (T-8, T-9)
  resumen-camisetas.component.spec.ts    NUEVO
  parejas.component.ts                   orden, filtros, "X de Y", "Quitar filtros", aviso oculto, tarjeta (T-4, T-6, T-7)
  parejas.component.css                  .quitar, .oculto (reutiliza .creado)
  parejas.component.spec.ts              adaptado y ampliado
features/competiciones/competicion/
  competicion.component.spec.ts          un test nuevo: filtros conservados tras INSCRIPCION_CERRADA (T-4)
testing/datos-prueba.ts                  NUEVO listaFiltrosPrueba() y listaIndividualFiltrosPrueba()
core/i18n/gl.ts                          textos de 3.4
```
`parejas.util.ts`, `alta-equipo.component.ts`, `pin-temporal-dialogo.component.ts`, los servicios y `modelos.ts` no cambian (`TALLAS` ya existe en `modelos.ts`).

### 3.2 `filtros-parejas.ts`

```ts
import { CategoriaDto, EquipoDto, ListaEquiposDto, TALLAS } from '../../../core/api/modelos';

export type EstadoInscripcion = 'COMPLETA' | 'CON_PRAZAS' | 'BALEIRO';
export type Talla = (typeof TALLAS)[number];

export interface FiltrosParejas {
  categoriaId: number | null;          // null = "Todas" (siempre hay una opción activa)
  estado: EstadoInscripcion | null;    // null = ninguno
  senTalla: boolean;
}
export const SIN_FILTROS: FiltrosParejas = { categoriaId: null, estado: null, senTalla: false };

export interface OpcionCategoria { id: number | null; nombre: string; total: number } // id null = "Todas"

export interface ResumenCamisetas {
  porTalla: Record<Talla, number>;     // las 6 tallas siempre presentes, 0 si no hay nadie
  senTalla: number;
  total: number;                       // suma de todo; = número de participantes
  prazasLibres: number;                // en individual = inscripciones pendientes
}

/** RF3, T-2: 0 personas → BALEIRO; todas las plazas → COMPLETA; si no, CON_PRAZAS. */
export function estadoInscripcion(e: EquipoDto, personas: number): EstadoInscripcion;
/** RF4: alguna persona con tallaCamiseta null. Las plazas libres no cuentan. */
export function tenSenTalla(e: EquipoDto): boolean;
/** RF7, T-3: por posición de la categoría en `categorias` y, dentro, por id. Devuelve un array nuevo. */
export function ordenarPorCategoria(equipos: EquipoDto[], categorias: CategoriaDto[]): EquipoDto[];
/** RF2: [{ id: null, nombre: '', total: equipos.length }, ...una por categoría en su orden, con 0 si no tiene]. */
export function opcionesCategoria(equipos: EquipoDto[], categorias: CategoriaDto[]): OpcionCategoria[];
/** RF1 a RF4: aplica categoría, estado y "Sen talla" (no el texto: eso sigue en filtrarEquipos). */
export function aplicarFiltros(equipos: EquipoDto[], f: FiltrosParejas, personas: number): EquipoDto[];
/** RF5: algún filtro distinto de SIN_FILTROS. */
export function hayFiltros(f: FiltrosParejas): boolean;
/** RF6, T-5: si la categoría filtrada no está en lista.categorias, vuelve a "Todas". Si no cambia, devuelve el mismo objeto. */
export function ajustarFiltros(f: FiltrosParejas, lista: ListaEquiposDto): FiltrosParejas;
/** RF9, RF10: sobre TODOS los equipos (nunca la lista filtrada). */
export function resumenCamisetas(equipos: EquipoDto[], personas: number): ResumenCamisetas;
```
Una talla que llegara fuera de `TALLAS` (no puede pasar por el CHECK) se cuenta como "Sen talla", para que Total siga cuadrando.

### 3.3 Componentes

**`FiltrosParejasComponent`** (`app-filtros-parejas`)
- Inputs: `categorias = input.required<OpcionCategoria[]>()`, `filtros = input.required<FiltrosParejas>()`, `individual = input(false)`.
- Output: `cambiado = output<FiltrosParejas>()`.
- Plantilla:
  - si `categorias().length > 2` (es decir, "Todas" y más de una categoría; RF2): `<div class="fila" role="group" [attr.aria-label]="'filtros.categoria' | t">`, con un botón por opción: "Todas (35)" (`'filtros.todas' | t` + ` (n)`) y "Mixta (15)". `aria-pressed` es true cuando `filtros().categoriaId === op.id`. Al pulsar emite `{ ...filtros(), categoriaId: op.id }`; pulsar el activo vuelve a emitir lo mismo (siempre hay uno activo);
  - `<div class="fila" role="group" [attr.aria-label]="'filtros.estado' | t">`, con las opciones de estado (en parejas `COMPLETA`, `CON_PRAZAS` y `BALEIRO` con `parellas.filtro.completas`, `parellas.filtro.con_prazas` y `parellas.filtro.baleiros`; en individual `COMPLETA` y `BALEIRO` con `individual.estado.entrou` e `individual.estado.pendente`). Al pulsar emite `estado: activo ? null : opcion`. Detrás, el botón "Sen talla" (`filtros.sen_talla`), que alterna `senTalla`.
- CSS (T-10): `.fila { display:flex; flex-wrap:nowrap; overflow-x:auto; gap:8px; }` y `button { min-height:44px; white-space:nowrap; flex:0 0 auto; border-radius:999px; border:1px solid var(--borde); background:#fff; }` `button.activo { background: var(--principal-claro); color: var(--principal); border: 2px solid var(--principal); font-weight:700; }`.

**`ResumenCamisetasComponent`** (`app-resumen-camisetas`)
- Inputs: `resumen = input.required<ResumenCamisetas>()`, `individual = input(false)`. Estado: `abierto = signal(false)`.
- Plantilla:
  - `<button type="button" class="linea" [attr.aria-expanded]="abierto()" aria-controls="tabla-camisetas" (click)="abierto.update(v => !v)">`, con el título (`camisetas.titulo_un` si total = 1, si no `camisetas.titulo` con `{n}`) y, a la derecha, `<span aria-hidden="true">▸</span> Ver por talla` o `<span aria-hidden="true">▾</span> Ocultar`;
  - `@if (abierto())` `<div id="tabla-camisetas">`:
    - `table.tabla-horizontal`: la fila 1 es `<th scope="row">Talla</th>` + `<th scope="col">` XS…XXL, "Sen talla", "Total"; la fila 2 es `<th scope="row">Camisetas</th>` + los números;
    - `table.tabla-vertical`: `<thead>` Talla | Camisetas y una fila por talla, "Sen talla" y "Total" (`<tr class="total">`, en negrita);
    - si `prazasLibres > 0`: `<p class="suave">`, con `camisetas.prazas_un` o `camisetas.prazas` en parejas y `camisetas.pendentes_un` o `camisetas.pendentes` en individual.
- CSS: tarjeta con el borde y el radio de `.tabla-contenedor`; `.linea { width:100%; min-height:44px; display:flex; justify-content:space-between; text-align:left; }`; `.tabla-vertical { display:none }`; `@media (max-width: 599px) { .tabla-horizontal { display:none } .tabla-vertical { display:table } }`; `.total` en negrita.

### 3.4 `ParejasComponent`

- Nuevos imports: `FiltrosParejasComponent`, `ResumenCamisetasComponent` y las funciones de `filtros-parejas.ts`.
- Signals y computed nuevos:
  ```ts
  protected readonly filtros = signal<FiltrosParejas>(SIN_FILTROS);
  protected readonly ocultoPorFiltros = signal(false);
  private readonly ordenados = computed(() => { const l = this.lista(); return l ? ordenarPorCategoria(l.equipos, l.categorias) : []; });
  protected readonly opciones = computed(() => { const l = this.lista(); return l ? opcionesCategoria(l.equipos, l.categorias) : []; });
  protected readonly equiposVisibles = computed(() =>            // sustituye a equiposFiltrados
    aplicarFiltros(filtrarEquipos(this.ordenados(), this.filtro()), this.filtros(), this.lista()?.personasPorEquipo ?? 2));
  protected readonly conFiltros = computed(() =>                 // RF5: algún filtro o búsqueda, y al menos un equipo
    (this.lista()?.equipos.length ?? 0) > 0 && (hayFiltros(this.filtros()) || this.filtro().trim() !== ''));
  protected readonly resumen = computed(() => { const l = this.lista(); return l ? resumenCamisetas(l.equipos, l.personasPorEquipo) : null; });
  ```
- `total` (cabecera): con `conFiltros()`, en parejas `parellas.total_filtrado` (`{n}` = visibles, `{total}` = `equipos.length`); en individual `individual.total_filtrado` o `individual.total_filtrado_un` si `equipos.length === 1`. Sin filtros, como ahora.
- Orden de la plantilla (RF1): `.cabecera` (total, `@if (conFiltros())` botón `.enlace.quitar` "Quitar filtros", buscador) → `@if (lista(); as l)`: `@if (l.equipos.length > 0) <app-filtros-parejas>` → `<app-resumen-camisetas>` (siempre que haya lista) → alta o aviso de cerrada → `.creado` o `.oculto` → errores de acción → tabla.
- `quitarFiltros()`: llama a `cambiarFiltros(SIN_FILTROS)` (que también cierra la edición abierta y borra el aviso, porque es un cambio de filtros, T-6) y además hace `filtro.set('')`.
- `cambiarFiltros(f)` (T-6) y `alFiltrar` (además de lo de ahora, `ocultoPorFiltros.set(false)`).
- En `cargar` y `recargar`, en `next`: `this.lista.set(l); this.filtros.update(f => ajustarFiltros(f, l));` (T-5).
- `ejecutar` y `pedirConRecuento`: `ocultoPorFiltros.set(false)` al empezar.
- `guardarEquipo` y `guardarPersona`: tras `reemplazarEquipo(...)`, `this.avisarSiOculto(e.id)`. Ese método hace `if (!this.equiposVisibles().some(x => x.id === id)) { this.recienCreado.set(null); this.ocultoPorFiltros.set(true); }` (T-7).
- `alCrear`: además de lo de ahora, `ocultoPorFiltros.set(false)`.
- Plantilla de la tabla: `@for (e of equiposVisibles(); ...)` en las dos tablas; el mensaje vacío usa `equiposVisibles().length === 0` y `clave('sen_resultados')` (texto nuevo, T-11).

### 3.5 Textos nuevos en `gl.ts`

```
'filtros.categoria': 'Filtrar por categoría',
'filtros.estado': 'Filtrar por estado',
'filtros.todas': 'Todas',
'filtros.sen_talla': 'Sen talla',
'filtros.quitar': 'Quitar filtros',
'parellas.filtro.completas': 'Completas',
'parellas.filtro.con_prazas': 'Con prazas libres',
'parellas.filtro.baleiros': 'Sen ninguén apuntado',
'parellas.total_filtrado': 'Equipos: {n} de {total}',
'individual.total_filtrado': '{n} de {total} participantes',
'individual.total_filtrado_un': '{n} de 1 participante',
'parellas.oculto_filtros': 'Gardouse. O equipo xa non se ve cos filtros actuais.',
'individual.oculto_filtros': 'Gardouse. A persoa xa non se ve cos filtros actuais.',
'camisetas.titulo': 'Camisetas: {n} participantes',
'camisetas.titulo_un': 'Camisetas: 1 participante',
'camisetas.ver': 'Ver por talla',
'camisetas.ocultar': 'Ocultar',
'camisetas.col.talla': 'Talla',
'camisetas.col.camisetas': 'Camisetas',
'camisetas.sen_talla': 'Sen talla',
'camisetas.total': 'Total',
'camisetas.prazas': 'Ademais, quedan {n} prazas sen ocupar.',
'camisetas.prazas_un': 'Ademais, queda 1 praza sen ocupar.',
'camisetas.pendentes': 'Ademais, hai {n} inscricións pendentes.',
'camisetas.pendentes_un': 'Ademais, hai 1 inscrición pendente.',
```
Cambian de valor (T-11): `'parellas.sen_resultados': 'Ningún equipo coincide coa busca nin cos filtros.'` y `'individual.sen_resultados': 'Ningunha persoa coincide coa busca nin cos filtros.'`. En individual "Entrou" y "Pendente" reutilizan `individual.estado.*`. Ningún texto de individual lleva "equipo", "parella", "integrantes" ni "praza(s)" (RF12).

### 3.6 Datos de prueba (`testing/datos-prueba.ts`)

No se tocan `listaEquiposPrueba` ni `listaIndividualPrueba`, para no romper los tests de la 002 a la 006. Se añaden:
- `listaFiltrosPrueba(estado)`: parejas, categorías `Mixta (id 1)`, `Feminina (2)`, `Masculina (3)`, `Veteranos (4, sin equipos)`, y 6 equipos con ids **desordenados respecto a la categoría**:
  - 201 "Rocainómanas", Mixta, Marta (M) y Lucía (null): completa y sin talla;
  - 202 "Croquis", Masculina, sin personas;
  - 203 "As Lagartixas", Feminina, Uxía (S) y Sara (XL): completa;
  - 204 "Os Rapeis", Mixta, Brais (L): con plazas;
  - 205 "Pé de Gato", Feminina, Iria (null): con plazas y sin talla;
  - 206 "Bloque Norte", Masculina, Antón (XXL) y Xoán (M): completa.
  Orden esperado: 201, 204, 203, 205, 202, 206. Resumen: XS 0, S 1, M 2, L 1, XL 1, XXL 1, Sen talla 2, Total 8, prazas libres 4.
- `listaIndividualFiltrosPrueba(estado)`: individual, `Feminina (1)` y `Masculina (2)`; 3 inscripciones: Lucía (Feminina, M), Antón (Masculina, pendiente) y Iria (Feminina, sin talla). Resumen: M 1, Sen talla 1, Total 2, pendientes 1.

## 4. Estrategia de tests

Solo front (Vitest). **El back no cambia:** no se ejecuta `./mvnw test`. Durante cada tarea, el implementer ejecuta solo los tests de la tarea (`cd front && npx ng test --include=...`) y, al final, la suite completa una vez (`cd front && npm test`), en primer plano.

- **`filtros-parejas.spec.ts`** (T1): `estadoInscripcion` con 0, 1 y 2 personas (y con `personas = 1`: 0 → BALEIRO, 1 → COMPLETA); `tenSenTalla` (null cuenta, plaza libre no, equipo vacío no); `ordenarPorCategoria` con el orden esperado de 3.6 y una categoría desconocida al final; `opcionesCategoria` con "Todas" primero, el orden de la configuración, "Veteranos (0)" y los números sin filtros; `aplicarFiltros` con cada filtro y combinados (BALEIRO + senTalla vacío); `hayFiltros`; `ajustarFiltros` (categoría que desaparece → null; el mismo objeto si no cambia); `resumenCamisetas` (las 6 tallas presentes con 0, Sen talla, Total = suma y prazasLibres, en parejas e individual).
- **`parejas.component.spec.ts`** (T1, T2 y T3, adaptado): orden por categoría en la tabla; mensaje único con búsqueda sin resultados (sustituye a las expectativas del texto antiguo); filtros visibles en los tres estados y ocultos con 0 equipos; categoría con una sola opción → sin fila; combinación con el buscador; "X de Y" y singulares ("Equipos: 1 de 1", "1 de 1 participante"); "Quitar filtros" vacía todo; los filtros no hacen peticiones (`httpMock.verify()` sin peticiones extra después de pulsarlos); conservación tras crear, editar y releer (sube `refresco`); vuelta a "Todas" si la relectura no trae la categoría; cerrar la edición al pulsar un filtro; aviso "Gardouse…" al editar la categoría de un equipo y la talla de una persona con filtros, y que desaparece al pulsar un filtro; un equipo creado que no cumple los filtros sale en `.creado` pero no en la tabla; recolocación al cambiar la categoría sin filtros; "Entrou · Pendente" en individual y "Pendente" + "Sen talla" vacío; resumen con todos los participantes aunque haya filtros.
- **`filtros-parejas.component.spec.ts`** (T2): opciones y textos por modalidad; `aria-pressed`; la categoría activa no se desactiva; el estado se desactiva al pulsarlo otra vez; "Sen talla" alterna; `.activo` con borde de 2 px (no solo color); filas con `overflow-x: auto` y botones de `min-height: 44px` (leyendo el CSS del componente, como en `boton-estado.component.spec.ts`).
- **`resumen-camisetas.component.spec.ts`** (T3): plegado al crear, con `aria-expanded="false"`; el título en singular y en plural; al pulsar, `aria-expanded="true"` y las tallas en orden XS…XXL, "Sen talla" y "Total" con sus números (también 0); la línea de plazas y pendientes con singular y plural, y ninguna con 0; un input nuevo no pliega la tarjeta; el CSS tiene `@media (max-width: 599px)` que oculta `.tabla-horizontal`; la línea mide al menos 44 px.
- **`competicion.component.spec.ts`** (T2, un test nuevo): en `parellas`, con un filtro activo y texto en el buscador, un INSCRIPCION_CERRADA al dar de alta → recarga en FINALIZADA, y el mismo `ParejasComponent` (misma instancia) mantiene filtro y búsqueda; al pasar a otra pestaña y volver, empiezan de cero.

## 5. Riesgos

- **Orden de los tests antiguos.** Con `listaEquiposPrueba`, el orden por categoría pone "Croquis" (Masculina, id 10) antes que "Rocainómanas" (Mixta, id 12). Los tests que tomen "la primera fila" pueden fallar; hay que adaptarlos para buscar la fila por nombre (la función `fila(nombre)` ya existe).
- **Que la pestaña se destruya en una relectura.** T-4 depende de que `recargar()` no ponga `detalle` a null ni cambie `vista()`. Si un cambio futuro lo hace, los filtros se perderían sin error. El test del contenedor de T2 lo vigila.
- **Rendimiento.** Ordenar, filtrar y resumir en cada cambio de signal es O(n log n) con n ≈ 100 equipos: despreciable. No hace falta memorizar más allá de los `computed`.
- **Texto de búsqueda sin resultados.** El cambio de valor de `*.sen_resultados` afecta a los tests de la 002 y la 004 que comprueban el texto antiguo; se adaptan en T1.
- **Doble tabla en el DOM** (T-9). Los tests que busquen "la tabla" dentro de la tarjeta deben elegir `.tabla-horizontal` o `.tabla-vertical`. Los estilos de jsdom no aplican las media queries, así que la comprobación del corte se hace leyendo el CSS.

## 6. Cobertura de la spec

| Parte | RF |
| --- | --- |
| `filtros-parejas.ts` | RF2, RF3, RF4, RF6 (ajuste), RF7, RF9, RF10 |
| `FiltrosParejasComponent` | RF1, RF2, RF3, RF4, RF11 |
| `ParejasComponent` (filtros, cabecera, aviso, orden) | RF1, RF5, RF6, RF7, RF12 |
| `ResumenCamisetasComponent` | RF8, RF9, RF10, RF11 |
| `gl.ts` | RF5 (D12), RF12 |
| test del contenedor | RF6 (D11, conservación tras vista desactualizada) |

## 7. v2: cambios tras probar la implementación

La v2 de la spec (V1 a V12) cambia la forma de la pestaña y no los datos. Siguen igual el back (nada), el orden por categoría (T-3), la conservación de filtros y búsqueda sin destruir `ParejasComponent` (T-4), `ajustarFiltros` (T-5), el cierre de la edición al cambiar un filtro (T-6), el aviso `ocultoPorFiltros` (T-7), el mensaje único (T-11), `resumenCamisetas` y el corte de 600 px (T-9). V12 ("Cambiar código" sin aviso) no pide código: `avisarSiOculto` solo se llama desde `guardarEquipo` y `guardarPersona`, y así se queda.

### 7.1 Decisiones técnicas v2

- **V-1. `FALTA_TALLA` como un estado más del filtro** (`filtros-parejas.ts`):
  ```ts
  export type EstadoFiltro = EstadoInscripcion | 'FALTA_TALLA';
  export interface FiltrosParejas { categoriaId: number | null; estado: EstadoFiltro | null } // sin senTalla
  export const SIN_FILTROS: FiltrosParejas = { categoriaId: null, estado: null };
  /** RF4 (V4): alguna persona sin talla o alguna plaza libre (también el equipo vacío). En individual: pendiente o sin talla. */
  export function faltaTalla(e: EquipoDto, personas: number): boolean; // participantes.length < personas || some(talla null)
  ```
  `aplicarFiltros` pasa a ser `estado === null || (estado === 'FALTA_TALLA' ? faltaTalla(e, personas) : estadoInscripcion(e, personas) === estado)`, y `hayFiltros`, `categoriaId !== null || estado !== null`. Se borra `tenSenTalla`. `estadoInscripcion` no cambia. Alternativa descartada: mantener `senTalla` como booleano oculto, que permitiría combinaciones que la v2 prohíbe.
- **V-2. Un componente nuevo para la fila de herramientas: `HerramientasParejasComponent`** (`herramientas-parejas.component.ts`), que **sustituye** a `FiltrosParejasComponent` (se borran `filtros-parejas.component.ts` y su spec). Pinta la fila entera de RF1:
  - el contador `<p class="contador">`;
  - `<div class="selectores">` con los dos `<label>` "Categoría:" y "Estado:", cada uno envolviendo su `<select>`;
  - "Quitar filtros";
  - `<app-resumen-camisetas>` (el botón y su ventana);
  - el buscador `<input class="filtro">`.
  Es de presentación y su estado sigue en `ParejasComponent`:
  - inputs: `contador: string`, `conFiltros: boolean`, `hayEquipos: boolean`, `categorias: OpcionCategoria[]`, `filtros: FiltrosParejas`, `busqueda: string`, `individual: boolean`, `resumen: ResumenCamisetas`;
  - outputs: `filtrosCambiados: FiltrosParejas`, `busquedaCambiada: string`, `quitar: void`.
  Así el CSS de las tres líneas del móvil (V-4) vive en un solo sitio, con todos los elementos como hijos directos del mismo contenedor *flex*. Alternativa descartada: dejar `FiltrosParejasComponent` con solo los dos `<select>` y montar la fila en `ParejasComponent`. Para colocar sus piezas en el móvil haría falta `display: contents` y `order` atravesando componentes (frágil), y `ParejasComponent` ya pasa de 600 líneas.
- **V-3. Desplegables nativos sin formularios reactivos**: `<select (change)="...">` con `<option [value]="..." [selected]="...">`. Valores:
  - categoría: `''` = Todas y si no `String(id)`;
  - estado: `''` = Todos, `COMPLETA`, `CON_PRAZAS` (solo en parejas), `BALEIRO` y `FALTA_TALLA`.
  En individual, `COMPLETA` se rotula "Entrou" y `BALEIRO`, "Pendente" (como en T-2). La etiqueta visible envuelve al `<select>` (`<label>{{ 'filtros.categoria' | t }} <select>…</select></label>`), así no hacen falta ids. Si solo hay una categoría (`categorias().length <= 2`), no se pinta su `<label>`; si `!hayEquipos`, no se pinta `.selectores` (V11). Alternativa descartada: `FormControl`, que obligaría a sincronizarlo con el signal `filtros` en las dos direcciones.
- **V-4. Tres líneas en el móvil con `flex-wrap` y `order`** (V6, V10). `:host { display:flex; flex-wrap:wrap; align-items:center; gap:8px 12px; min-width:0 }`.
  - En el ordenador, orden natural: contador, selectores, quitar, camisetas (`margin-left:auto`) y buscador (`width: 280px`). Si no cabe, el buscador baja de línea.
  - `@media (max-width: 599px)` (el mismo corte que la tabla): `.contador` order 1; `.quitar` order 2; `app-resumen-camisetas` order 3 con `margin-left:auto`; `.selectores` order 4 con `flex-basis:100%` (cada `<label>` `flex:1 1 0; min-width:0`, y el `<select>` `width:100%`); `.filtro` order 5 con `flex-basis:100%`.
  Como los selectores ocupan toda su línea, si en la primera no caben contador, "Quitar filtros" y "Camisetas", "Camisetas" baja sola a la línea siguiente, antes de los desplegables, que es lo que pide V10. Todo con `min-height:44px`.
- **V-5. `ResumenCamisetasComponent` pasa a ser botón + `<dialog>`** (V5), con el mismo patrón que `DialogoConfirmacionComponent`:
  - `abierto = signal(false)`; un `effect` hace `showModal()` o `close()`;
  - el botón `.camisetas` "Camisetas ({n})" (`camisetas.boton`, `n = resumen().total`) pone `abierto` a true;
  - el `<dialog aria-labelledby="titulo-camisetas">` tiene una cabecera con `<h2 id="titulo-camisetas">` "Resumo de camisetas" y el botón X (`aria-label` "Pechar"), las dos tablas de antes y la línea de plazas o pendientes, y un pie con "Pechar" a la derecha;
  - `(cancel)` (Escape) hace `preventDefault()` y llama a `pechar()`;
  - `pechar()` pone `abierto` a false y devuelve el foco al botón con un `viewChild`. El polyfill de los tests no lanza `close` ni mueve el foco, así que el foco se devuelve explícitamente.
  Cambios en las tablas: la fila de números y la cabecera vertical pasan a "Participantes" (`camisetas.col.participantes`); el Total va en `<strong>` o con la clase `.total`. El diálogo mide `width: min(560px, calc(100vw - 32px))`, con `max-height: 90vh; overflow:auto`. Se quitan `aria-expanded`, `aria-controls` y la tarjeta. Alternativa descartada: reutilizar `DialogoConfirmacionComponent`, que solo tiene un mensaje de texto y los botones Confirmar y Cancelar.
- **V-6. Nuevo orden de `ParejasComponent`** (V1): `app-mensajes-error` de carga → `@if (lista(); as l)` → alta (o `.aviso` de cerrada) → `.creado` u `.oculto` → `<app-herramientas-parejas>` → errores de acción → tabla y mensaje vacío. Desaparecen `<header class="cabecera">`, `.resumen` y el `<input class="filtro">` propio (pasan a la fila). `alFiltrar(evento)` pasa a ser `cambiarBusqueda(texto: string)`, con la misma lógica (pone `filtro` y borra `ocultoPorFiltros`). `quitarFiltros()` no cambia. El input `contador` es el `total()` que ya existe.

### 7.2 Decisiones de la v1 sustituidas

- **T-8**:
  - `FiltrosParejasComponent` con botones y `aria-pressed` → V-2 y V-3;
  - `ResumenCamisetasComponent` como tarjeta con `aria-expanded` → V-5.
- **T-10** (filas con desplazamiento horizontal) → V-4.
- **3.2**: `senTalla`, `tenSenTalla` y `SIN_FILTROS` con `senTalla` → V-1.
- **3.3**, entera → V-2, V-3 y V-5.
- **3.4**: el orden de la plantilla y la cabecera con el buscador → V-6.
- **3.5**: los textos de la tabla de 7.3.
- **5**, riesgo de la doble tabla: se mantiene, ahora dentro de la ventana.

### 7.3 Textos de `gl.ts`

| Acción | Clave | Valor |
| --- | --- | --- |
| Sale | `filtros.sen_talla` | (el filtro desaparece) |
| Sale | `camisetas.titulo_un`, `camisetas.ver`, `camisetas.ocultar`, `camisetas.col.camisetas` | (tarjeta plegable) |
| Cambia | `filtros.categoria` | `Categoría:` |
| Cambia | `filtros.estado` | `Estado:` |
| Cambia | `parellas.filtro.completas` | `Completos` |
| Cambia | `camisetas.titulo` | `Resumo de camisetas` |
| Entra | `filtros.todos` | `Todos` |
| Entra | `filtros.falta_talla` | `Falta algunha talla` |
| Entra | `camisetas.boton` | `Camisetas ({n})` |
| Entra | `camisetas.col.participantes` | `Participantes` |
| Entra | `camisetas.pechar` | `Pechar` |

Se mantienen: `filtros.todas`, `filtros.quitar`, `parellas.filtro.con_prazas`, `parellas.filtro.baleiros`, `individual.estado.entrou/pendente`, `*.total_filtrado*`, `*.oculto_filtros`, `*.sen_resultados`, `camisetas.col.talla`, `camisetas.sen_talla`, `camisetas.total` y `camisetas.prazas*/pendentes*`. En individual no aparece "equipo", "parella", "integrantes" ni "praza(s)" (RF12).

### 7.4 Datos de prueba y tests

- `listaFiltrosPrueba` y `listaIndividualFiltrosPrueba` no cambian. Con "Falta algunha talla", en parejas salen **201, 204, 205 y 202** (en el orden de la lista: 201, 204, 205, 202); en individual, **Antón** (pendiente) e **Iria** (sin talla).
- **`filtros-parejas.spec.ts`** (adaptado): `faltaTalla` (con plazas libres, con alguien sin talla, vacío, completo con tallas; individual pendiente y sin talla); `aplicarFiltros` con `FALTA_TALLA` y con categoría + `FALTA_TALLA`; `hayFiltros` sin `senTalla`. Se borran los casos de `tenSenTalla` y `senTalla`.
- **`herramientas-parejas.component.spec.ts`** (nuevo; sustituye a `filtros-parejas.component.spec.ts`), con un ayudante `elegir(select, valor)` que pone `value` y lanza `change`:
  - orden de los elementos (contador, selectores, quitar, camisetas y buscador);
  - etiquetas "Categoría:" y "Estado:" que envuelven su `<select>`;
  - opciones y textos en parejas e individual (sin "Con prazas libres" en individual);
  - sin selector de categoría con una sola categoría, y sin selectores con `hayEquipos` false;
  - cada `change` emite el objeto completo; "Quitar filtros" solo con `conFiltros`; el buscador emite `busquedaCambiada`;
  - CSS: `@media (max-width: 599px)` con `flex-basis: 100%` en `.selectores` y `.filtro`, y `min-height: 44px`.
- **`resumen-camisetas.component.spec.ts`** (reescrito):
  - botón "Camisetas (8)", y "Camisetas (0)" con resumen a 0;
  - el `<dialog>` cerrado al crear;
  - al pulsar se abre (`open`) con el título "Resumo de camisetas", la cabecera Talla…Total, la fila "Participantes" con los números y el Total en negrita;
  - la línea de plazas o pendientes con su singular, y ninguna con 0;
  - X, "Pechar" y `cancel` lo cierran y el foco vuelve al botón;
  - un input nuevo con la ventana abierta actualiza los números sin cerrarla;
  - el corte de 600 px en el CSS.
- **`parejas.component.spec.ts`** (adaptado):
  - orden alta → herramientas → tabla, y en FINALIZADA, aviso → herramientas;
  - los tests de filtros eligen con `<select>` en lugar de pulsar botones;
  - "Falta algunha talla" en parejas e individual;
  - el aviso "Gardouse…" al poner la talla a Lucía (201) con "Falta algunha talla", y que no sale al poner la talla a Iria (205 sigue, le queda una plaza);
  - cambiar un `<select>` cierra la edición;
  - "Camisetas (8)" con filtros sigue en 8;
  - con 0 equipos: contador, "Camisetas (0)" y buscador sin selectores;
  - buscar por código y "Cambiar código" → el equipo desaparece sin `.oculto` (V12);
  - se borran los tests de la tarjeta plegable y de `aria-pressed`.
- **`competicion.component.spec.ts`**: el test de conservación de T2 elige el filtro con el `<select>`; no cambia nada más.

### 7.5 Riesgos v2

- **`[selected]` y las relecturas.** Si la lista se vuelve a leer con una categoría elegida, el `<select>` se repinta: hay que comprobar que la opción sigue marcada (test con `refresco`), y que cuando `ajustarFiltros` vuelve a "Todas" el `<select>` lo muestra.
- **Foco y Escape en jsdom.** El polyfill solo pone y quita `open`: los tests de Escape lanzan `new Event('cancel', { cancelable: true })` y comprueban `document.activeElement`. Abrir y cerrar con el teclado de verdad se comprueba en el navegador, en el "Hecho cuando".
- **Primera línea del móvil.** En individual, el contador ("12 participantes · 9 entraron" o "3 de 12 participantes") es más largo, así que "Camisetas" bajará de línea más a menudo. Es lo previsto (V10), pero conviene mirarlo a 375 px.
- **Tests de la v1 que desaparecen.** Los de botones, `aria-pressed`, "Sen talla" y la tarjeta plegable se borran o se reescriben; no deben quedar tests en verde que prueben piezas borradas (por ejemplo, un import roto de `FiltrosParejasComponent`).
- **Texto "Completos".** Si algún test de T2 compara "Completas", hay que cambiarlo.

### 7.6 Cobertura v2

| Parte | RF |
| --- | --- |
| `filtros-parejas.ts` (`FALTA_TALLA`) | RF3, RF4 |
| `HerramientasParejasComponent` | RF1, RF2, RF3, RF5, RF11 |
| `ResumenCamisetasComponent` (botón + diálogo) | RF8, RF9, RF10, RF11 |
| `ParejasComponent` (orden, búsqueda en la fila) | RF1, RF5, RF6 |
| `gl.ts` | RF12 |

## 8. v3: ajustes tras probar la v2 (W1 a W4)

No cambian el back, el orden por categoría, la conservación de filtros, el aviso "Gardouse…", `FALTA_TALLA`, `resumenCamisetas` ni el corte de 600 px. Todo cabe en una tarea (T6).

### 8.1 Cambios en el código

- **W2, `filtros-parejas.ts`:**
  - `EstadoInscripcion = 'COMPLETA' | 'CON_PRAZAS'`, sin `BALEIRO`;
  - `estadoInscripcion(e, personas)` devuelve `COMPLETA` si `participantes.length >= personas` y si no `CON_PRAZAS`, también con 0 personas;
  - en individual, "Pendente" pasa a ser `CON_PRAZAS` (con `personas = 1`, incompleta = pendiente), y "Entrou" sigue siendo `COMPLETA`;
  - `aplicarFiltros`, `faltaTalla` y `EstadoFiltro` no cambian de forma (`EstadoFiltro` pierde `BALEIRO` al perderlo `EstadoInscripcion`).
  Alternativa descartada: renombrar `CON_PRAZAS` a `INCOMPLETA`, que tocaría más tests sin ganar nada.
- **W4, `filtros-parejas.ts`:** `OpcionCategoria` pierde `total`, y `opcionesCategoria(categorias)` ya no necesita los equipos (`{ id: null, nombre: '' }` + una por categoría). Así no queda código muerto que cuente equipos.
- **`HerramientasParejasComponent`** (W1, W2, W4):
  - se quita el input `contador` y su `<p class="contador">`;
  - las opciones de categoría sin `(n)`;
  - opciones de estado: en parejas `COMPLETA` (`parellas.filtro.completas`), `CON_PRAZAS` (`parellas.filtro.con_prazas`) y `FALTA_TALLA`; en individual `COMPLETA` (Entrou), `CON_PRAZAS` (Pendente) y `FALTA_TALLA`.
- **CSS de la fila en el móvil** (W1, `@media (max-width: 599px)`): pasa de tres líneas a dos.
  - `.selectores` va con order 1 y `flex: 1 1 0; min-width: 0`. Cada `<label>` es `display:flex; flex-direction:column` (etiqueta encima, `font-size: 13px`) con `flex:1 1 0; min-width:0`, y el `<select>` lleva `width:100%`.
  - `app-resumen-camisetas` va con order 2 y `flex: 0 0 auto`.
  - `.filtro` va con order 3 y `flex: 1 1 0; min-width: 0`, después de un salto forzado (un `::after` de ancho 100% en el host, o `.selectores` + camisetas en un contenedor `.linea-1`; lo elige el implementer). "Quitar filtros" va con order 4 y `flex: 0 0 auto`, en la misma línea que el buscador.
  - Con una sola categoría, el único `<label>` ocupa el ancho de los dos.
  - En el ordenador, la fila sigue en una línea: selectores, quitar, camisetas (`margin-left:auto`) y buscador.
- **`ParejasComponent`** (W1):
  - el contador `total()` se pinta en un `<p class="contador">` (texto, alineado a la izquierda) justo antes de `.tabla-contenedor`, también con 0 equipos (antes del mensaje de lista vacía);
  - deja de pasar `contador` a la fila;
  - `opciones` usa `opcionesCategoria(l.categorias)`.
  - El orden completo queda: alta o aviso, `.creado` o `.oculto`, fila, errores de acción, contador, tabla y mensaje.
- **`ResumenCamisetasComponent`** (W3):
  - el botón pasa de `class="camisetas"` a `class="boton camisetas"`. La clase global `.boton` es la de "Crear equipo" en `alta-equipo.component.ts`; `.camisetas` se queda solo para el `min-height: 44px` y el `white-space: nowrap`, sin colores propios;
  - se quitan el botón X (`.cerrar`) y su CSS; la cabecera del diálogo solo lleva el `<h2>`;
  - "Pechar" (`boton secundario`) y el cierre con Escape (`cancel`) y la devolución del foco no cambian.

### 8.2 Textos de `gl.ts`

| Acción | Clave | Valor |
| --- | --- | --- |
| Sale | `parellas.filtro.baleiros` | ("Sen ninguén apuntado" desaparece, W2) |

No entra ningún texto. `parellas.filtro.con_prazas` ("Con prazas libres"), `parellas.filtro.completas` ("Completos"), `filtros.todas`, `camisetas.boton` y `camisetas.pechar` se mantienen. `camisetas.pechar` sigue usándose en el botón "Pechar".

### 8.3 Tests (T6)

- **`filtros-parejas.spec.ts`:**
  - `estadoInscripcion` con 0 personas devuelve `CON_PRAZAS`;
  - `aplicarFiltros` con `CON_PRAZAS` incluye 202 (vacío): con `listaFiltrosPrueba` salen 204, 205 y 202, y con `COMPLETA`, 201, 203 y 206;
  - en individual, `CON_PRAZAS` es Antón (pendiente);
  - `opcionesCategoria` sin `total`;
  - se borran los casos de `BALEIRO`.
- **`herramientas-parejas.component.spec.ts`:**
  - sin contador;
  - opciones de categoría sin paréntesis ("Todas", "Mixta"…);
  - estado en parejas exactamente "Todos · Completos · Con prazas libres · Falta algunha talla" y en individual "Todos · Entrou · Pendente · Falta algunha talla";
  - "Camisetas" con la clase `boton`;
  - CSS del móvil: `.filtro` sin `flex-basis: 100%` junto a la regla de dos líneas, y los `<label>` en columna.
- **`resumen-camisetas.component.spec.ts`:**
  - no hay `button.cerrar` ni ningún botón con `aria-label` "Pechar" además del de texto;
  - el botón tiene `boton` y `camisetas`;
  - Escape y "Pechar" cierran y devuelven el foco (se mantiene).
- **`parejas.component.spec.ts`:**
  - `p.contador` está después de `app-herramientas-parejas` y antes de `.tabla-contenedor`, con "Equipos: 6", "Equipos: 2 de 6" y, con 0 equipos, "Equipos: 0" antes del mensaje de lista vacía;
  - en individual, "1 de 1 participante";
  - "Con prazas libres" muestra 204, 205 y 202;
  - no existe la opción "Sen ninguén apuntado";
  - se adaptan los tests que buscaban el contador dentro de la fila o elegían `BALEIRO`.
- **`competicion.component.spec.ts`:** solo si su test de conservación elegía `BALEIRO` o leía el contador de la fila.

### 8.4 Riesgos v3

- **`BALEIRO` en más sitios de los esperados.** Hay que buscarlo en todo el front (también en specs y en `competicion.component.spec.ts`) antes de cerrar la tarea; TypeScript avisará en el código, pero no en las cadenas de los tests.
- **Desplegables estrechos a 375 px.** Con "Camisetas (66)" a la derecha, cada `<select>` queda en unos 100-110 px y el texto elegido ("Falta algunha talla") puede salir cortado con "…" mientras está cerrado; al abrirlo, el sistema muestra la lista entera. Es aceptable, pero conviene mirarlo en el navegador; si molesta, se puede bajar el `padding` del `<select>`.
- **Salto de línea forzado.** El buscador y "Quitar filtros" deben ir siempre en la segunda línea, aunque quepan en la primera en un móvil grande (hasta 599 px). Si el implementer usa `::after` en el host *flex*, hay que comprobar que no añade un hueco de `gap` visible.
- **El contador fuera de la fila** deja de estar dentro de `app-herramientas-parejas`: los tests que lo buscan con `querySelector` dentro de la fila fallarán y hay que moverlos.
