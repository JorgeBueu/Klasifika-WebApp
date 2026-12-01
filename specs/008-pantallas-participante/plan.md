# Plan - 008-pantallas-participante

Spec: `specs/008-pantallas-participante/spec.md` (v2, aprobada el 19/11/2026, con las precisiones del mismo día: logotipo como está y pestañas en control segmentado). **Plan v2 (19/11/2026)**, con sus dos preguntas decididas, listo para implementar: sustituye al plan v1 (18/11/2026), del que no se había implementado nada (el último commit de la rama es el de la spec, el plan y las tareas). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/008-pantallas-participante`, desde `develop`.

**Qué sale del plan v1:** `MarcaEstadoService` y la marca "En curso" en la cabecera (T-5 v1), la regla de dos líneas y su medición con `ResizeObserver` + `canvas` (`medirFila`, T-3 v1), la P1 v1 (toda la fila a dos líneas), los tres `<span>` con separador (T-2 v1), "pts" en los botones (`nivel.boton` en los botones) y "Feita, Zona 1 · 5 pts" en "Vías". **Qué se mantiene:** `repartirEnFilas`, la bienvenida (estado, "Comprobar de novo", "Editar"/"Gardar"/"Cancelar", relectura con EDICION_PARTICIPANTE_CERRADA), el aviso de otra pantalla en "Bloques", la pantalla rematada con "Finalizada" y su clave nueva.

**Solo cambia el front.** El back no se toca: `GET/PUT /api/participante/yo` devuelven `BienvenidaDto` (`estadoCompeticion`, `edicionPermitida`, `nombre`, `tallaCamiseta`, `personasPorEquipo`); `GET/PUT/DELETE /api/participante/resultados` devuelven `ResultadosParticipanteDto` (`numIntentos`, `niveles`, `bloques`, `vias`, `integrantes[]` con `propio`, `resultados[{pruebaId, etiqueta, puntos}]`, `puntosBloques`, `puntosVias`, `total`; y `totalEquipo`). Con eso se calcula todo lo nuevo. No hay migraciones, endpoints ni códigos nuevos, y no se ejecuta `./mvnw test`.

Sigue los patrones de la 002 a la 007: componentes *standalone* con signals; los componentes compartidos son **de presentación** (inputs y outputs, sin HTTP); la lógica que se puede probar sin pantalla va en **funciones puras**; todos los textos en `gl.ts`; colores con variables de `styles.css`; tests con Vitest + jsdom y `HttpTestingController`. Sin Testcontainers, k6 ni GitHub Actions.

## 0. Preguntas para Jorge: decididas (19/11/2026)

- **P1 — decidida:** el logotipo se queda **como está**, al pie de todas las pantallas del participante (marco). No hay código que tocar; la spec ya está precisada (D45, D46, RF22).
- **P2 — decidida:** las pestañas pasan a **control segmentado** como en los bocetos (spec D47, RF23). Entra en T3 (T-13, 3.4).

Registro de las preguntas:
- **P1 (logotipo, D45/D46): el logotipo ya existe.** Al revisar el código para este plan he visto que me equivoqué al responder a P5/P6 de la spec: `MarcoParticipanteComponent` ya pinta al pie de **todas** las pantallas del participante (código, bienvenida, Bloques, Vías, Puntos, rematada…) `<footer class="marca pie">Klasi<span>fika</span></footer>`, con "Klasi" en `var(--principal)` y "fika" en `var(--acento)` (`#d97a2b`, el naranja, ya definido como variable en `styles.css`); el monitor y el login tienen lo mismo. Es decir, D46 ya se cumple tal cual (texto, verde principal, naranja como variable) y el naranja no es nuevo. Lo que choca es D45, "solo al pie de Bloques, Vías y Puntos": hoy también sale en el resto de pantallas del participante. **Propuesta:** dejarlo como está (en todas las pantallas del participante, igual que en el monitor): RF22 ya se cumple sin código y no hay que tocar nada. Alternativa: quitarlo del marco y ponerlo solo en las tres pestañas (se movería a `PestanasParticipanteComponent` o a las tres pantallas), con lo que la bienvenida y la pantalla del código se quedarían sin logotipo. Con cualquiera de las dos, conviene corregir en la spec el hecho de D45/D46 ("no hay logotipo", "color nuevo").
- **P2 (pestañas "Bloques · Vías · Puntos").** En los bocetos nuevos las pestañas son un control segmentado (fondo gris, pestaña activa en blanco con sombra); hoy son tres botones con borde verde y la activa rellena. La spec v2 no dice nada de las pestañas. **Propuesta:** no tocarlas en la 008 (fuera de lo aprobado); si Jorge las quiere como en el boceto, es un cambio de estilo pequeño que se puede añadir a T3 sin spec.

## 1. Decisiones técnicas

- **T-1. Reparto en filas con una función pura** `repartirEnFilas<T>(items, max = 3): T[][]` en `shared/resultados/botones-nivel.util.ts`. Filas `ceil(n / max)`; las primeras `n % filas` filas llevan un botón más: 1-3 → [n], 4 → [2, 2], 5 → [3, 2], 6 → [3, 3] (RF13, D16). La plantilla pinta un `<div class="fila">` por fila, en flex, con `flex: 1 1 0` en cada botón. Alternativa descartada: un `grid` de 6 columnas con `span`, que obliga a calcular el `span` de cada botón.
- **T-2. Un solo componente de botones con dos modos.** `BotonesNivelComponent` gana dos inputs opcionales: `modo = input<'nivel' | 'intentos'>('nivel')` y `etiquetaGrupo = input<string | null>(null)`. En modo `nivel` (organizador y monitor, valor por defecto: `registro-via` y `edicion-bloque` no cambian) el texto es `nombreCortoNivel` ("1.º", "3.º+", "Top", "Zona 2", "Sen zona"), sin `aria-label` (el lector lee el texto visible). En modo `intentos` ("Bloques" del participante) el texto es `textoIntentos` ("1", "2", "3+", "Top") y cada botón lleva `aria-label` con `ariaIntentos` ("1 intento", "2 intentos", "3 ou máis intentos", "Top") (RF11, RF14, D44). Las dos funciones son puras, en `niveles.ts`, junto a `nombreCortoNivel`. El grupo lleva `role="group"` y `aria-label` = `etiquetaGrupo` si viene. Siempre una línea (`white-space: nowrap`), sin medir nada (D30). Alternativa descartada: un componente de botones propio del participante, que duplicaría filas, marcado, `aria-pressed` y desactivado.
- **T-3. Píldoras con variables.** `.nivel { border-radius: 999px; border: 0; background: var(--gris-boton); color: var(--principal) }`, `.nivel.marcado { background: var(--principal); color: #fff }` (D30). Entra la variable `--gris-boton: #e3e8ec` en `:root` de `styles.css` (contraste del texto principal sobre ella > 4,5:1).
- **T-4. Etiquetas de puntos con clases globales.** En `styles.css`, dentro de `.area-participante`: `.etiqueta` (píldora, `padding: 4px 12px`, `border-radius: 999px`, 15 px, `white-space: nowrap`), `.etiqueta.hecha` (`background: var(--hecho-fondo); color: var(--hecho)`), `.etiqueta.pendente` (`background: var(--gris-boton); color: var(--texto)`) y `.etiqueta.total` (`background: var(--principal); color: #fff`; negrita). Variables nuevas: `--hecho: #1d6b34`, `--hecho-fondo: #dcf3e4` (AA). Los textos salen de `puntos.mais` ("+{puntos} pts") y `puntos.pts` ("{puntos} pts") (RF21, D37, D38). Alternativa descartada: un componente `<app-etiqueta>`: es solo un `<span>` con clase y texto.
- **T-5. Cálculos con funciones puras** en `features/participante/resultados-participante.util.ts` (junto a `rutaPorError` y `navegarConAviso`):
  ```ts
  /** Resultado de una persona en una prueba, o undefined. */
  export function resultadoDe(i: PuntosIntegranteDto, pruebaId: number): ResultadoPruebaDto | undefined;
  /** Pruebas de la lista con resultado de la persona ("Sen zona" cuenta). */
  export function contarFeitas(i: PuntosIntegranteDto | undefined, pruebas: PruebaCortaDto[]): number;
  /** Porcentaje entero 0-100 para la barra; con total 0, 0. */
  export function porcentaje(feitas: number, total: number): number;
  /** Integrantes con el propio primero; el resto en el orden del servidor (D43). */
  export function propioPrimero(integrantes: PuntosIntegranteDto[]): PuntosIntegranteDto[];
  ```
  Los puntos del resumen son `propio.puntosBloques` en "Bloques" y `propio.puntosVias` en "Vías" (D41): los manda el servidor, no se suman en el cliente.
- **T-6. Resumen con barra como componente de presentación** `ResumenProgresoComponent` (`features/participante/resumen-progreso.component.ts`, `app-resumen-progreso`): inputs `titulo`, `texto` (ya traducidos), `puntos: number`, `feitas: number`, `total: number`. Pinta `<section class="tarjeta resumen">` con `<h2>` título, una fila flex con `<p class="feitas">` texto y `<span class="etiqueta total">` "N pts", y la barra: `<div class="barra" role="progressbar" aria-valuemin="0" [attr.aria-valuemax]="total" [attr.aria-valuenow]="feitas" [attr.aria-valuetext]="texto"><div class="relleno" [style.width.%]="porcentaje(feitas,total)"></div></div>` (D39). Lo usan "Bloques" y "Vías". Alternativa descartada: `<progress>`, cuyo estilo cambia mucho entre navegadores.
- **T-7. Cabecera nueva sin servicio de marca.** `CabeceraParticipanteComponent` sigue leyendo solo `SesionParticipanteService`: `<header class="cabecera" [attr.aria-label]="'cabeceira.aria' | t">` con `<p class="nome">` (24 px, negrita, izquierda) y `<span class="equipo">` (equipo o competición en individual; píldora `rgba(255,255,255,.15)`, texto blanco). Sin sesión no pinta nada, así que en código, sesión no válida y rematada no hay cabecera, y en el resto sí (D42). Ambos con `min-width: 0; overflow-wrap: anywhere`; la etiqueta con `max-width: 50%` y `flex: none`: si no caben, pasan a dos líneas sin "…" (RF8, D21). Ya no hace falta `MarcaEstadoService` (D34).
- **T-8. `MarcaEstadoComponent` solo con dos estados** (`features/participante/marca-estado.component.ts`, `app-marca-estado`): input `estado: EstadoCompeticion`; con INSCRIPCION_ABIERTA pinta `<span class="estado-competicion inscricion">` (fondo `#e3eefb`, texto `#1d4f8c`) y con FINALIZADA `… finalizada` (fondo `#eceff2`, texto `#4a5561`); con otro estado, nada (RF10, D22). Texto `'estado.' + estado | t`. Píldora (`border-radius: 999px`, `padding: 4px 12px`, 14 px, negrita). La clase no es `.marca`, que ya usa el logotipo (`styles.css`).
- **T-9. Bienvenida: un solo componente con dos modos** (como en v1). `editando = signal(false)`; vista `<dl>` o formulario; foco con `afterNextRender` (con el `Injector`) en `#nome` (parejas) o `#talla` (individual) (D12); "Cancelar" restaura desde `datos()` (RF5).
- **T-10. Una sola relectura para "Comprobar de novo" y EDICION_PARTICIPANTE_CERRADA** (como en v1). `releer()` privado que llama a `entrada.yo()`: EN_CURSO → `router.navigate(['/participante/bloques'], { replaceUrl: true })`; INSCRIPCION_ABIERTA → `aplicar(b)`; SESION_FINALIZADA / SESION_NO_VALIDA → sus pantallas; resto (también `SEN_CONEXION`) → `comprobacion.set('benvida.comprobar_erro')`. EDICION_PARTICIPANTE_CERRADA pone antes `avisos.poner('erro.EDICION_PARTICIPANTE_CERRADA')` y lo retira (`avisos.tomar()`) si no hay navegación (RF4, D19).
- **T-11. "Bloques" muestra el aviso de otra pantalla**: `aviso = signal<string | null>(null)`, `aviso.set(avisos.tomar())` en `ngOnInit`, `<p class="aviso-atencion" role="alert">` debajo de las pestañas (D19).
- **T-12. Rematada con clave nueva** `rematada.texto`; `sesion.rematada` se queda para el aviso de la pantalla del código, que no cambia (D17).
- **T-13. Pestañas como control segmentado solo con CSS** (RF23, D47). `PestanasParticipanteComponent` conserva su plantilla (tres `routerLink` con `routerLinkActive="activa"`) y añade `ariaCurrentWhenActive="page"` en cada enlace, para que la activa se anuncie como página actual. Cambian solo los estilos: `.pestanas { display:flex; padding:4px; gap:4px; border-radius:999px; background:var(--gris-boton) }`; `a { flex:1; min-height:44px; border:0; border-radius:999px; color:var(--principal); font-weight:600; background:transparent }`; `a.activa { background:#fff; font-weight:700; box-shadow:0 1px 4px rgba(23,33,43,.18) }`. Alternativa descartada: `role="tablist"`/`tab`, que exige gestionar el teclado con flechas y no encaja con tres rutas.

## 2. Back

No cambia. No se ejecutan sus tests en esta spec.

## 3. Front

### 3.1 Estructura (`front/src/app` y `front/src/styles.css`)

```
styles.css                                variables --gris-boton, --hecho, --hecho-fondo; clases .etiqueta* (T-3, T-4)
shared/resultados/
  botones-nivel.util.ts                   NUEVO: repartirEnFilas (T-1)
  botones-nivel.util.spec.ts              NUEVO
  botones-nivel.component.ts              filas, píldoras, modo, etiquetaGrupo (T-2, T-3)
  botones-nivel.component.spec.ts         adaptado y ampliado
  registro-via.component.spec.ts          textos sin puntos
features/competiciones/competicion/
  niveles.ts                              textoIntentos, ariaIntentos (T-2)
  niveles.spec.ts                         ampliado
features/competiciones/resultados/
  resultados.component.spec.ts            textos sin puntos
  ficha-equipo.component.spec.ts          "Marta: 1.º intento · 10 pts"
features/monitor/via-monitor.component.spec.ts   textos sin puntos
features/participante/
  resultados-participante.util.ts         resultadoDe, contarFeitas, porcentaje, propioPrimero (T-5)
  resultados-participante.util.spec.ts    NUEVO (o ampliado si existe)
  resumen-progreso.component.ts           NUEVO (T-6)
  resumen-progreso.component.spec.ts      NUEVO
  marca-estado.component.ts               NUEVO (T-8)
  marca-estado.component.spec.ts          NUEVO
  cabecera-participante.component.ts      nombre + etiqueta (T-7)
  cabecera-participante.component.spec.ts adaptado
  competicion-rematada.component.ts       marca "Finalizada" + rematada.texto (T-12)
  competicion-rematada.component.spec.ts  NUEVO
  bloques.component.ts                    resumen, ayuda, tarjetas, modo intentos, aviso (RF17, RF18, T-11)
  vias-participante.component.ts         resumen, tarjetas, solo propio (RF19)
  puntos.component.ts                     tarjetas por persona, etiquetas (RF20)
  bienvenida.component.ts                 estado, "Comprobar de novo", vista y edición (T-9, T-10)
  *.spec.ts de bloques, vias-participante, puntos y bienvenida   reescritos en buena parte
core/i18n/gl.ts                           apartado 3.6
```
Además, en `features/participante/`: `pestanas-participante.component.ts` (estilos de control segmentado y `ariaCurrentWhenActive`, T-13) y `pestanas-participante.component.spec.ts` (NUEVO).

No cambian: `registro-via.component.ts`, `edicion-bloque.component.ts` (usan `<app-botones-nivel>` en modo `nivel` por defecto), `ficha-equipo.component.ts` (sigue con `nivel.boton`, que pasa a llevar "pts"), `marco-participante.component.ts` (el logotipo se queda como está, P1), `entrada.component.ts`, servicios HTTP y `modelos.ts`.

### 3.2 Botones de nivel (T1)

`botones-nivel.util.ts`:
```ts
/** RF13, T-1: filas de como máximo `max`, equilibradas: 4 → [2,2], 5 → [3,2], 6 → [3,3]. Sin items, []. */
export function repartirEnFilas<T>(items: T[], max = 3): T[][];
```

`niveles.ts` (puras, con `t` del mismo tipo que en `nombreCortoNivel`: `(clave: string, params?: ParamsTexto) => string`, aquí abreviado `Traductor`):
```ts
/** Texto del botón en "Bloques" del participante (D30): "1", "2", "3+" (último, "N+"); con 1 intento, "Top". */
export function textoIntentos(etiqueta: string, numIntentos: number, t: Traductor): string;
/** Etiqueta accesible (D44): "1 intento", "2 intentos", "3 ou máis intentos"; con 1 intento, "Top". */
export function ariaIntentos(etiqueta: string, numIntentos: number, t: Traductor): string;
```
Con 2 intentos el último es "2+" / "2 ou máis intentos"; con `numIntentos > 1` el primero es "1" / "1 intento".

`BotonesNivelComponent` (mismos inputs y output que hoy, más `modo` y `etiquetaGrupo`):
```html
<div class="niveles" role="group" [attr.aria-label]="etiquetaGrupo()">
  @for (fila of filas(); track $index) {
    <div class="fila">
      @for (n of fila; track n.etiqueta) {
        <button type="button" class="nivel" [attr.aria-label]="aria(n)"
                [class.marcado]="n.etiqueta === marcado()" [attr.aria-pressed]="n.etiqueta === marcado()"
                [disabled]="desactivado()" (click)="elegido.emit(n.etiqueta)">{{ texto(n) }}</button>
      }
    </div>
  }
</div>
```
- `filas = computed(() => repartirEnFilas(this.niveles()))`; `texto(n)`: modo `intentos` → `textoIntentos`, si no `nombreCortoNivel`; `aria(n)`: modo `intentos` → `ariaIntentos`, si no `null`.
- CSS: `.niveles { display:flex; flex-direction:column; gap:8px }`; `.fila { display:flex; gap:8px }`; `.nivel { flex:1 1 0; min-width:0; min-height:44px; padding:0 8px; border:0; border-radius:999px; background:var(--gris-boton); color:var(--principal); font-size:18px; font-weight:700; white-space:nowrap }`; `.nivel.marcado { background:var(--principal); color:#fff }`; `.nivel:disabled` como hoy.
- El método `texto()` actual (con `nivel.boton`) desaparece de los botones; `nivel.boton` solo lo usa la ficha.

### 3.3 Cabecera, marca de estado y pantalla rematada (T2)

- `CabeceraParticipanteComponent` (T-7):
  ```html
  @if (sesion.sesion(); as s) {
    <header class="cabecera" [attr.aria-label]="'cabeceira.aria' | t">
      <p class="nome">{{ s.nombre }}</p>
      <span class="equipo">{{ s.individual ? s.competicionNombre : s.equipoNombre }}</span>
    </header>
  }
  ```
  CSS: `.cabecera { display:flex; align-items:center; justify-content:space-between; gap:12px; padding:14px 16px; min-height:56px; background:var(--principal); color:#fff; box-shadow:… }`; `.nome { margin:0; flex:1; min-width:0; font-size:24px; font-weight:700; overflow-wrap:anywhere }`; `.equipo { flex:none; max-width:50%; padding:6px 14px; border-radius:999px; background:rgba(255,255,255,.15); font-size:16px; text-align:center; overflow-wrap:anywhere }`. El `:host` sigue `sticky`.
- `MarcaEstadoComponent` (T-8).
- `CompeticionRematadaComponent`: `<div class="tarjeta"><app-marca-estado estado="FINALIZADA" /><p class="texto">{{ 'rematada.texto' | t }}</p></div>`, marca con `align-self: flex-start` (D28).
- Logotipo: nada que hacer (P1 decidida; RF22 ya se cumple).

### 3.4 "Bloques", "Vías" y "Puntos" (T3)

`ResumenProgresoComponent` (T-6). Utilidades (T-5). Pestañas en control segmentado (T-13, RF23).

**`BloquesComponent`** (RF17, RF18, T-11). Mantiene `datos`, `errores`, `enviando`, `individual`, `nivelesBloque`, `propio`, `marcado()`, `tocar()` y `cargar()` de hoy. Cambia:
- `feitos = computed(() => contarFeitas(this.propio(), this.datos()?.bloques ?? []))`;
- `aviso` (T-11);
- `etiquetaBloque(pruebaId)` → `{ hecha: boolean; texto: string }` con `resultadoDe` (`puntos.mais` o `bloques.sen_facer`).
Plantilla, con `d.bloques.length > 0`:
```html
<app-resumen-progreso [titulo]="'bloques.titulo' | t" [texto]="'bloques.feitos' | t: { n: feitos(), m: d.bloques.length }"
                      [puntos]="propio()?.puntosBloques ?? 0" [feitas]="feitos()" [total]="d.bloques.length" />
<p class="axuda">{{ 'bloques.axuda' | t }}</p>
@for (b of d.bloques; track b.pruebaId) {
  <section class="tarjeta bloque" [attr.data-prueba]="b.pruebaId">
    <div class="cabeza"><h2>{{ 'prueba.bloque' | t: { n: b.numero } }}</h2>
      <span class="etiqueta" [class.hecha]="..." [class.pendente]="...">{{ ... }}</span></div>
    <p class="intentos" aria-hidden="true">{{ 'bloques.intentos' | t }}</p>
    <app-botones-nivel modo="intentos" [etiquetaGrupo]="'bloques.intentos_aria' | t: { n: b.numero }"
      [niveles]="nivelesBloque()" [numIntentos]="d.numIntentos" [marcado]="marcado(b.pruebaId)"
      [desactivado]="enviando() !== null" (elegido)="tocar(b.pruebaId, $event)" />
  </section>
}
```
Salen "Os teus puntos" y "Equipo" (D32). `.axuda`: 14 px, `var(--texto-suave)`, fuera de tarjeta. Con 0 bloques, solo `participante.sen_bloques` (como hoy). Las etiquetas y el resumen se recalculan solos al hacer `datos.set(d)` con la respuesta del servidor (RF18).

**`ViasParticipanteComponent`** (RF19). `propio`, `feitas = computed(() => contarFeitas(propio, vias))` y `estadoVia(pruebaId)` → `{ nivel: string | null; etiqueta: string; hecha: boolean }` (con `nombreNivel` y `puntos.mais`, o `vias.sen_rexistrar`). Plantilla: `<app-resumen-progreso>` con `vias.titulo`, `vias.feitas` y `propio()?.puntosVias ?? 0`; por vía, `<section class="tarjeta via">` con `<h2>V1</h2>` a la izquierda y, a la derecha, `<span class="nivel-via">` gris (si hay) + `<span class="etiqueta hecha|pendente">`. Sin bucle por integrantes ni nombres (D33). Con 0 vías, solo `participante.sen_vias`.

**`PuntosComponent`** (RF20, D43). `personas = computed(() => propioPrimero(datos()?.integrantes ?? []))`. Por persona, `<section class="tarjeta integrante">` con `<h2>{{ i.nombre }}</h2>`; si hay bloques, `<h3>Bloques</h3>` y una fila por bloque (`B1` + etiqueta `+N pts` hecha o `Sen facer` pendente) y la fila "Subtotal de bloques" con `etiqueta total` `puntos.pts`; igual con vías ("Sen rexistrar"); fila "Total" con `etiqueta total`. Al final, solo si `!individual()`, `<section class="tarjeta total-equipo">` con `puntos.total_equipo` y `etiqueta total`. Filas en flex `space-between`, al menos 32 px de alto (no son táctiles).

### 3.5 Bienvenida (T4 y T5; igual que el plan v1)

Signals: los de hoy (`datos`, `nombre`, `talla`, `errores`, `aviso`, `enviando`, `gardado`) más `editando = signal(false)`, `comprobando = signal(false)` y `comprobacion = signal<string | null>(null)`. Orden de la plantilla (D28):
1. si `datos()?.estadoCompeticion === 'INSCRIPCION_ABIERTA'`: `<section class="tarjeta estado">` con `<app-marca-estado estado="INSCRIPCION_ABIERTA" />`, el texto `benvida.estado.parellas` o `benvida.estado.individual`, el botón `boton secundario comprobar` (solo con `!editando()`; desactivado y con `benvida.comprobando` mientras `comprobando()`) y, si `comprobacion()`, `<p role="status" class="comprobacion">`;
2. el aviso de otra pantalla (como hoy);
3. la tarjeta de hoy (competición, equipo, categoría, integrantes);
4. `<section class="tarjeta datos">` con `benvida.datos` y:
   - sin `editando()`: `<dl>` con `benvida.nome` / nombre y `benvida.talla` / talla o `entrada.sen_talla`; `benvida.gardado` si `gardado()`; botón `boton editar` (`benvida.editar`) solo si `d.edicionPermitida`; sin texto de solo lectura (D26);
   - con `editando()`: `<form>` con `#nome` (solo parejas; en individual `<p class="nome-fixo">` + `benvida.nome_organizacion`, D20), `#talla`, `<app-mensajes-error>`, "Gardar" (`boton`, submit) y "Cancelar" (`boton secundario`), los dos desactivados con `enviando()` (D25).

Métodos: `editar()` (valores desde `datos()`, limpia `errores`, `gardado`, `comprobacion`, `editando(true)`, foco), `cancelar()`, `guardar()` (al ir bien: `aplicar`, `editando(false)`, `gardado(true)`; SESION_* → sus pantallas; EDICION_PARTICIPANTE_CERRADA → `editando(false)`, `avisos.poner(...)`, `releer()`; resto → `errores` con el formulario abierto), `comprobar()` (sale si `comprobando()`; limpia `gardado`, `aviso`, `comprobacion`; `releer()`; al terminar `comprobando(false)` y, si sigue abierta, `comprobacion('benvida.non_empezou')`), `releer()` (T-10).

### 3.6 Textos (`gl.ts`)

| Clave | Valor | Cambio | Tarea |
| --- | --- | --- | --- |
| `nivel.boton` | `{nivel} · {puntos} pts` | cambia (solo la ficha del organizador) | T1 |
| `nivel.intentos.n` | `{n}` | nueva | T1 |
| `nivel.intentos.ultimo` | `{n}+` | nueva | T1 |
| `nivel.intentos.aria_un` | `1 intento` | nueva | T1 |
| `nivel.intentos.aria` | `{n} intentos` | nueva | T1 |
| `nivel.intentos.aria_ultimo` | `{n} ou máis intentos` | nueva | T1 |
| `bloques.intentos` | `Número de intentos:` | nueva | T1 |
| `bloques.intentos_aria` | `Número de intentos, B{n}` | nueva | T1 |
| `rematada.texto` | `A competición rematou. Xa non se poden rexistrar resultados nin entrar con este código. Grazas por participar!` | nueva | T2 |
| `puntos.pts` | `{puntos} pts` | nueva | T3 |
| `puntos.mais` | `+{puntos} pts` | nueva | T3 |
| `bloques.titulo` | `Progresión en bloques` | nueva | T3 |
| `bloques.feitos` | `{n} de {m} bloques feitos` | cambia | T3 |
| `bloques.sen_facer` | `Sen facer` | nueva | T3 |
| `vias.titulo` | `Progresión en vías` | nueva | T3 |
| `vias.feitas` | `{n} de {m} vías feitas` | nueva | T3 |
| `puntos.total_equipo` | `Total do equipo` | nueva | T3 |
| `vias.feita`, `puntos.teus`, `puntos.equipo` | — | salen (grep antes: solo las usan bloques, vías y puntos) | T3 |
| `benvida.estado.parellas` / `benvida.estado.individual` | textos de RF6 | nuevas | T4 |
| `benvida.comprobar` / `benvida.comprobando` | `Comprobar de novo` / `Comprobando…` | nuevas | T4 |
| `benvida.non_empezou` / `benvida.comprobar_erro` | `A competición aínda non empezou.` / `Non se puido comprobar. Revisa a conexión.` | nuevas | T4 |
| `benvida.editar` | `Editar` | nueva | T5 |
| `benvida.so_lectura` | — | sale (D26; grep antes) | T5 |

Se reutilizan `nivel.corto.*`, `nivel.corto.unico` ("Top"), `nivel.via.*`, `prueba.bloque`, `prueba.via`, `bloques.axuda`, `vias.sen_rexistrar`, `puntos.bloques`, `puntos.vias`, `puntos.subtotal_bloques`, `puntos.subtotal_vias`, `puntos.total`, `participante.sen_bloques`, `participante.sen_vias`, `cabeceira.aria`, `estado.*`, `comun.gardar`, `comun.cancelar`, `entrada.sen_talla`, `benvida.nome_organizacion`, `benvida.gardado`, `erro.EDICION_PARTICIPANTE_CERRADA`. `sesion.rematada` no cambia.

## 4. Tests (Vitest + jsdom; estructura, no aspecto, D29)

- **T1.** `botones-nivel.util.spec.ts`: `repartirEnFilas` con 0 a 6 elementos ([], [1], [2], [3], [2,2], [3,2], [3,3]) y orden conservado. `niveles.spec.ts`: `textoIntentos` y `ariaIntentos` con 1, 2, 3 y 5 intentos ("Top", "2+", "3+", "5+"; "1 intento", "2 intentos", "3 ou máis intentos", "2 ou máis intentos"). `botones-nivel.component.spec.ts`: modo `nivel` → "1.º", "2.º", "3.º+", "Top", "Zona 1", "Sen zona", sin "pts" ni "·" y sin `aria-label`; modo `intentos` → "1", "2", "3+" con `aria-label` "1 intento"… y el grupo con `etiquetaGrupo`; número de `.fila` y botones por fila con 1 a 6 niveles; clase `marcado` y `aria-pressed`; `elegido` emite la etiqueta. Adaptados a textos sin puntos: `registro-via`, `via-monitor`, `resultados`, `bloques` (busca "1", "2", "3+"); `ficha-equipo`: "Marta: 1.º intento · 10 pts", "Sen rexistrar" igual.
- **T2.** `cabecera-participante.component.spec.ts`: `.nome` con el nombre y `.equipo` con el equipo; en individual, `.equipo` con la competición; sin sesión, nada; tras `actualizarDatos` cambia; sin "En curso" en ningún caso. `marca-estado.component.spec.ts`: texto y clase con INSCRIPCION_ABIERTA y FINALIZADA; con EN_CURSO y BORRADOR, nada. `competicion-rematada.component.spec.ts`: marca "Finalizada" antes de `rematada.texto`; sin botones. `entrada.component.spec.ts`: el aviso de SESION_FINALIZADA sigue siendo `sesion.rematada`, sin marca.
- **T3.** `resultados-participante.util.spec.ts`: `resultadoDe`, `contarFeitas` (con "Sen zona" y con resultados de pruebas de otro tipo que no cuentan), `porcentaje` (0/10, 2/10, 10/10, 0/0), `propioPrimero` (propio segundo en el servidor → primero). `resumen-progreso.component.spec.ts`: título, texto, "18 pts" en `.etiqueta.total`, `role="progressbar"` con `aria-valuenow`, `aria-valuemax`, `aria-valuetext` y el ancho del relleno. `bloques.component.spec.ts`: resumen con "2 de 10 bloques feitos" y `puntosBloques` (no `total` ni `totalEquipo`; sin "Equipo" ni "Os teus puntos"); `.axuda` fuera de toda `.tarjeta` y entre el resumen y el primer bloque; por bloque, "+10 pts" (`.hecha`), "+0 pts" con un nivel de 0, "Sen facer" (`.pendente`); "Número de intentos:" y el grupo "Número de intentos, B1"; tras el PUT, etiqueta y resumen cambian; tras un error, no; tras el DELETE, vuelve a "Sen facer"; 0 bloques → solo el aviso, sin resumen; aviso de `AvisoService` mostrado una vez (T-11). `vias-participante.component.spec.ts`: resumen con `puntosVias` y "Sen zona" contando; V1 "Zona 2" + "+10 pts"; V2 "Sen zona" + "+0 pts" `.hecha`; resto "Sen rexistrar" `.pendente`; el nombre de la compañera no aparece; 0 vías → solo aviso. `puntos.component.spec.ts`: la tarjeta propia primero aunque el servidor la mande segunda, titulada con el nombre; "+N pts" / "Sen facer" / "Sen rexistrar" por fila; subtotales y total con "pts" sin "+"; "Total do equipo" solo en parejas; individual sin "equipo"; sin vías, sin apartado de vías. `pestanas-participante.component.spec.ts` (nuevo, con `provideRouter` y una ruta de prueba): tres enlaces a `/participante/bloques`, `/vias` y `/puntos`; en `/participante/vias`, solo ese enlace tiene la clase `activa` y `aria-current="page"`.
- **T4 y T5.** `bienvenida.component.spec.ts`: lo de sus apartados en `tasks.md` (igual que en v1).

## 5. Comprobación manual (no es tarea de código)

Al terminar T5, Jorge (con su sesión iniciada y competiciones de prueba en INSCRIPCION_ABIERTA y EN_CURSO, parejas e individual) comprueba en http://localhost:4200, con las herramientas del navegador a 375 px y en el ordenador, comparando con `bocetos/Bloques.jpg` y `bocetos/Vias.jpg`:
- pestañas en control segmentado (fondo gris, activa en blanco), de al menos 44 px;
- "Bloques": cabecera (nombre grande y etiqueta del equipo; en individual, la competición), resumen con barra, ayuda gris entre el resumen y el primer bloque, tarjetas con "B1" y "+10 pts" / "Sen facer", botones píldora "1", "2", "3+" a todo el ancho (5 intentos: 3 + 2), marcar y desmarcar;
- "Vías": solo lo propio, "Zona 2" + "+10 pts", "Sen zona" + "+0 pts", "Sen rexistrar";
- "Puntos": tarjetas por persona (propia primero), etiquetas y "Total do equipo" (solo parejas);
- organizador ("Resultados", bloque y vía con 4 y 6 niveles) y monitor: píldoras sin puntos en 2 + 2 y 3 + 3, también en el ordenador; "Non intentada" y "Borrar resultado" como hoy; la ficha con "1.º intento · 10 pts";
- un nombre y un equipo largos en 375 px: dos líneas sin "…";
- bienvenida (estado azul, "Comprobar de novo", "Editar"/"Gardar"/"Cancelar") y pantalla rematada (marca gris);
- con un lector de pantalla (o el árbol de accesibilidad del navegador), los botones de "Bloques" se anuncian como "1 intento", "3 ou máis intentos";
- ningún desplazamiento horizontal y elementos táctiles de al menos 44 px.
