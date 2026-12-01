# Plan - 012-borrado-datos-personales

Spec: `specs/012-borrado-datos-personales/spec.md` (v3, aprobada por Jorge el 24/11/2026). Este plan dice CÓMO se implementa y no cambia ningún requisito. Rama: `feature/012-borrado-datos-personales`, creada desde `develop`.

**Cambian el back y el front.**
- **Back:**
  - una tarea programada (cada hora en punto, hora de Madrid, y al arrancar) que anonimiza las competiciones vencidas, cada una en su transacción y con el bloqueo de la fila;
  - una clase pura con los plazos del borrado;
  - los datos del borrado para el organizador, en el detalle y en la lista.
- **Front:** un componente con los textos de RF12, RF13 y RF19 en "Datos básicos" y "Parellas"/"Participantes", y el aviso en la lista de competiciones.
- **Una migración:** `V8__borrado_datos.sql` (SQL; la siguiente libre tras `V7__codigo_publico.java`).
- **Ningún código de error nuevo**, ningún endpoint nuevo y ninguna dependencia nueva.

Sigue los patrones de las specs 009 a 011:
- **back:** servicio con `@Transactional` y bloqueo `findParaModificarPorId` (SELECT … FOR UPDATE); lógica de fechas en clases estáticas puras con el reloj como parámetro (como `PlazoLectura` y `CalendarioMadrid`); `@Scheduled` ya activo (`DirectoConfig`); IT con `@SpringBootTest` + MockMvc contra `klasifika_test`, con `DatosPrueba`, `ClienteApi`, `ClienteParticipante`, `RelojPrueba` y `CoordinadorBloqueo`; registros comprobados con `OutputCaptureExtension` (como `RegistroSinSecretosIT`);
- **front:** componentes *standalone* con signals; textos en `gl.ts`; fechas con `formatearData` de `core/fecha/fecha-madrid.ts`; fixtures en `testing/datos-prueba.ts`; tests con Vitest + jsdom.

Sin Testcontainers, k6 ni GitHub Actions. La memoria del TFC no se toca.

## 0. Preguntas para Jorge sobre el plan

La spec no fija lo siguiente, y cambia lo que se ve. **Jorge aceptó la propuesta el 24/11/2026**; se aplica en T4. **No quedan preguntas abiertas en el plan.**

- **PB1 - decisión de Jorge (24/11/2026) (sitio exacto del texto en "Datos básicos").** D41 y D44 dicen "en el resumen de «Datos básicos»". En EN_CURSO y FINALIZADA, "Datos básicos" es el aviso de configuración bloqueada más el resumen (`ResumenConfiguracionComponent`). Pero en INSCRIPCION_ABIERTA **no hay resumen**: es el formulario editable, y ahí también tiene que salir el aviso de RF13 (D29).
  - **Propuesta:** el texto va como una línea propia al principio de "Datos básicos", fuera de la tarjeta del resumen y del formulario:
    - en EN_CURSO y FINALIZADA, debajo del aviso «configuración bloqueada» y encima del resumen;
    - en INSCRIPCION_ABIERTA, encima del formulario.
  - **Alternativa:** dentro de la tarjeta del resumen, como una fila más ("Datos persoais: …"). En INSCRIPCION_ABIERTA seguiría encima del formulario, porque no hay resumen.

## 1. Decisiones técnicas

### Back

- **B1. Plazos del borrado en una clase pura** `PlazoBorrado` (`service/PlazoBorrado.java`), sin Spring y sin base de datos, como `PlazoLectura`:
  ```java
  public final class PlazoBorrado {
      /** D27: pasado este margen desde el cierre sin borrado, está atrasado. */
      public static final Duration MARGEN_ATRASO = Duration.ofHours(1);

      /** RF1, RF2, D15, D20: FINALIZADA, sin borrado registrado, y con fecha_fin vacía o con el cierre ya alcanzado (ahora >= cierre). */
      public static boolean toca(EstadoCompeticion estado, Instant fechaFin, Instant fechaBorrado, Instant ahora);

      /** D31: último día del plazo en Madrid (el día anterior al cierre); null si fechaFin es null. */
      public static LocalDate ultimoDia(Instant fechaFin);

      /** RF19, D27, D43: FINALIZADA, con fecha_fin, sin borrado y ahora > cierre + 1 h. Sin fecha_fin, siempre false. */
      public static boolean atrasado(EstadoCompeticion estado, Instant fechaFin, Instant fechaBorrado, Instant ahora);

      /** RF13, D33: INSCRIPCION_ABIERTA o EN_CURSO y ahora >= 00:00 (Madrid) de fechaEvento + 16 días. */
      public static boolean sinFinalizar(EstadoCompeticion estado, LocalDate fechaEvento, Instant ahora);

      /** Día de Madrid de un instante (para el «Datos persoais eliminados o …», D31). */
      public static LocalDate diaEnMadrid(Instant instante);
  }
  ```
  - El cierre siempre sale de `PlazoLectura.cierre(fechaFin)`, para que el borrado, la sesión de solo lectura y la dirección pública usen **el mismo instante** (D3, D15).
  - `DetalleCompeticion.ligazonPublica` pasa a usar `PlazoBorrado.ultimoDia`, que da el mismo valor y así no se duplica el cálculo.
  - Alternativa descartada: meter estos métodos en `PlazoLectura`. Esa clase es del acceso del participante y lanza SESION_FINALIZADA; el borrado es otra regla, aunque use su cierre.

- **B2. Migración `V8__borrado_datos.sql`** (`back/src/main/resources/db/migration/`):
  ```sql
  -- Spec 012: borrado de los datos personales a los 15 días (RF8, RF20; D23, D34).
  ALTER TABLE competicion ADD COLUMN fecha_borrado_datos TIMESTAMPTZ NULL;   -- vacío = sin borrar
  -- solo una competición finalizada puede tener los datos borrados
  ALTER TABLE competicion ADD CONSTRAINT ck_competicion_borrado_finalizada
      CHECK (fecha_borrado_datos IS NULL OR estado = 'FINALIZADA');
  -- tras el borrado no queda resumen del PIN (D34): sin valor de relleno
  ALTER TABLE participante ALTER COLUMN hash_pin DROP NOT NULL;
  ```
  Es SQL y no Java porque no hay que generar nada para las filas que ya existen.

- **B3. Entidades.**
  - `Competicion`: campo `fechaBorradoDatos` (`@Column(name = "fecha_borrado_datos")`), getter y `registrarBorradoDatos(Instant cuando)`. **No** llama a `incrementarVersion()`: el borrado no es configuración, y en FINALIZADA la versión ya no se usa.
  - `Participante`:
    - `hashPin` pasa a `@Column(name = "hash_pin", length = 100)`, sin `nullable = false`;
    - método nuevo:
      ```java
      /** Spec 012, RF3, D1, D10, D34: deja la fila anónima. Los resultados siguen apuntando a ella. */
      public void anonimizar(String nombreNeutro) {
          this.nombre = nombreNeutro;
          this.tallaCamiseta = null;
          this.hashTokenSesion = null;
          this.hashPin = null;
          this.pinTemporal = false;
          this.intentosPinFallidos = 0;
          this.bloqueosPinSeguidos = 0;
          this.fechaBloqueoPin = null;
      }
      ```
    - `fechaAlta` no se toca (D10).
  - `Equipo`: sin cambios; se usa `setNombre`.
  - `EntradaService` (línea de `encoder.matches(pin, p.getHashPin())`): antes de `matches`, si `p.getHashPin() == null` se trata como PIN incorrecto. Es defensivo: tras el borrado, el estado da antes ENTRADA_CERRADA y esa línea no se alcanza. Así BCrypt nunca recibe `null` (registraría un aviso).

- **B4. Borrado de una competición** en `BorradoCompeticion` (`service/BorradoCompeticion.java`, `@Component`). Tiene un único método público con `@Transactional`, para que cada competición tenga su propia transacción (D11) al llamarlo desde otro bean (B5):
  ```java
  /** Resultado de un borrado hecho; vacío si ya no tocaba (otra ejecución se adelantó, se eliminó, D7). */
  public record ResumenBorrado(long competicionId, int participantes, int inscripciones) {}

  @Transactional
  public Optional<ResumenBorrado> borrar(Long competicionId);
  ```
  Pasos, en este orden (D26: primero los nombres, después vaciar el resto):
  1. `competiciones.findParaModificarPorId(id)`: el mismo bloqueo que "Finalizar", "Publicar clasificación" y "Eliminar" (D12). Si no existe (se eliminó), `Optional.empty()`.
  2. Comprueba otra vez, ya con la fila bloqueada, `PlazoBorrado.toca(estado, fechaFin, fechaBorradoDatos, reloj.instant())`. Si no toca, `Optional.empty()`. Esta comprobación hace que dos ejecuciones a la vez sean idempotentes (RF7): la segunda espera al bloqueo y ve `fecha_borrado_datos` ya puesta.
  3. Carga `equipos.listarConCategoria(id)` (orden por id) y `participantes.findByEquipoCompeticionIdOrderByFechaAltaAscIdAsc(id)`.
  4. **Fase 1, nombres provisionales**:
     - cada participante pasa a `"~" + id`;
     - en individual (`personasPorEquipo == 1`), cada equipo también pasa a `"~" + id`;
     - `flush()`.

     Como ningún nombre real empieza por "~" seguido del id de esa fila, y los ids son únicos, en ese momento no hay choques. Así la fase 2 nunca choca con un nombre real, aunque coincida con uno neutro en orden cruzado (RF4, D37).
  5. **Fase 2, nombres neutros y vaciado**:
     - **individual:** a cada equipo, en orden de id, `"Participante " + n` (n desde 1, D30). Su participante (si lo hay; las "Pendente" no tienen) recibe `anonimizar` con el mismo nombre;
     - **parejas:** se agrupan los participantes por equipo, manteniendo el orden `fechaAlta, id` de la consulta. A cada uno, `anonimizar("Integrante " + n)`, con n desde 1 dentro de su equipo (D30). El nombre del equipo no cambia (D18).

     Después, `c.registrarBorradoDatos(reloj.instant())` y `flush()`.
  6. Devuelve `ResumenBorrado(id, participantes.size(), equipos.size())`.

  Los textos "Participante " e "Integrante " son constantes de `BorradoCompeticion` y se guardan en la base de datos (D36). No pasan por `gl.ts`.

  No se publica ningún `CambioCompeticion` (D14).

  Alternativas descartadas:
  - `UPDATE` masivos en JPQL: se saltan el contexto de persistencia y obligan a limpiarlo; con las entidades, el código se lee mejor y el número de filas es pequeño (decenas);
  - restricciones `DEFERRABLE`: tocaría índices de la 002 por un caso raro.

- **B5. Recorrido de las pendientes** en `BorradoDatosService` (`service/BorradoDatosService.java`, `@Service`, **sin** `@Transactional`):
  ```java
  /** RF6: trata todas las pendientes; cada una en su transacción (BorradoCompeticion). Devuelve cuántas borró. */
  public int ejecutarPendientes();
  ```
  - Consulta nueva en `CompeticionRepository`:
    ```java
    /** Spec 012: candidatas al borrado (FINALIZADA y sin borrado). El plazo lo decide PlazoBorrado. */
    @Query("select new com.klasifika.repository.CandidataBorrado(c.id, c.fechaFin) from Competicion c "
         + "where c.estado = com.klasifika.entity.EstadoCompeticion.FINALIZADA and c.fechaBorradoDatos is null")
    List<CandidataBorrado> candidatasBorrado();
    ```
    `CandidataBorrado` es un `record (Long id, Instant fechaFin)` nuevo en `repository/`, como `IdsEquipo`. El filtro del plazo se hace en Java con `PlazoBorrado.toca`: hay pocas competiciones y así la regla vive en un solo sitio.
  - Por cada candidata a la que le toca, `borradoCompeticion.borrar(id)`:
    - si devuelve un resumen, `log.info("Borrado de datos persoais: competición {}, {} participantes, {} inscricións", id, p, i)` (D13);
    - si lanza una excepción (`RuntimeException`), `log.error("Fallou o borrado de datos persoais da competición {}: {}", id, tipoError(e))` y sigue con la siguiente (RF6, RF8, D27).
  - `tipoError(Throwable e)` es privado y estático. Devuelve el nombre simple de la clase de la excepción más interna y, si en la cadena de causas hay una `SQLException`, su `SQLState`. Ejemplo: `"PSQLException SQLState=P0001"`. **Nunca** `getMessage()` ni la excepción como último argumento del logger, porque eso imprimiría la traza con el mensaje de PostgreSQL, que puede incluir valores de la fila (D26).

- **B6. Disparo programado** en `TareaBorradoDatos` (`config/TareaBorradoDatos.java`, `@Component`):
  ```java
  @ConditionalOnProperty(name = "klasifika.borrado-datos.programado", havingValue = "true", matchIfMissing = true)
  public class TareaBorradoDatos {
      @Scheduled(cron = "0 0 * * * *", zone = "Europe/Madrid")   // cada hora en punto (D16)
      public void cadaHora() { borrado.ejecutarPendientes(); }

      @EventListener(ApplicationReadyEvent.class)                  // al arrancar (D16, D40)
      public void alArrancar() { borrado.ejecutarPendientes(); }
  }
  ```
  - **En punto y en hora de Madrid:** el cierre siempre es a las 00:00 de Madrid, así que la ejecución de las 00:00 lo borra al momento. Si falla, la de la 01:00 lo reintenta, y el aviso de atrasado (más de 1 h, RF19) solo sale si también falla esa. Alternativa descartada: `fixedRate` de 1 h desde el arranque, que puede dejar casi una hora entre el cierre y el borrado y acercarse al umbral de atrasado.
  - Si la de las 00:00 y la del arranque coinciden, B4 (bloqueo y nueva comprobación) lo hace idempotente (RF7).
  - **En los tests, apagada:** `application-test.yml` lleva `klasifika.borrado-datos.programado: false`. Si no, una ejecución en punto durante la suite borraría competiciones de otros IT que mueven el reloj de prueba más allá del cierre (por ejemplo, `PeriodoLecturaIT` espera SESION_FINALIZADA y recibiría SESION_NO_VALIDA). Los IT de esta spec llaman a `BorradoDatosService.ejecutarPendientes()` directamente.
  - `application.yml` no cambia (`matchIfMissing = true`).

- **B7. Datos para el organizador** (RF11).
  - DTO nuevo `BorradoDatosDto` (`dto/`):
    ```java
    /**
     * Spec 012, RF11. ultimoDia: último día del plazo (FINALIZADA con fecha_fin; si no, null).
     * diaBorrado: día de Madrid del borrado (null si aún no). atrasado: RF19.
     * sinFinalizar: RF13 (solo INSCRIPCION_ABIERTA y EN_CURSO).
     */
    public record BorradoDatosDto(LocalDate ultimoDia, LocalDate diaBorrado, boolean atrasado, boolean sinFinalizar) {}
    ```
  - `CompeticionDetalleDto`: campo nuevo **al final**, `BorradoDatosDto borradoDatos`. Lo rellena `DetalleCompeticion.de` con `PlazoBorrado` y `reloj.instant()`:
    - `ultimoDia`: solo en FINALIZADA;
    - `diaBorrado`: `PlazoBorrado.diaEnMadrid(c.getFechaBorradoDatos())` si no es null.

    Este DTO solo lo recibe el organizador de la competición (ya es así: `GET /api/competiciones/{id}` y las respuestas de guardado y de estado).
  - `CompeticionResumenDto`: campo nuevo **al final**, `boolean sinFinalizar`, que `CompeticionService.listar` calcula con `PlazoBorrado.sinFinalizar(c.getEstado(), c.getFechaEvento(), reloj.instant())` (RF13, D33, D44).
  - Todos los constructores de los dos DTO en `main` y en `test` se adaptan (buscar `new CompeticionDetalleDto(` y `new CompeticionResumenDto(`).

### Front

- **F1. Modelos** (`core/api/modelos.ts`):
  ```ts
  /** Spec 012, RF11: datos del borrado de los datos personales (solo organizador). Fechas `AAAA-MM-DD` de Madrid. */
  export interface BorradoDatos {
    ultimoDia: string | null;
    diaBorrado: string | null;
    atrasado: boolean;
    sinFinalizar: boolean;
  }
  ```
  - `borradoDatos: BorradoDatos` al final de `CompeticionDetalle`, y `sinFinalizar: boolean` al final de `CompeticionResumen`.
  - En `testing/datos-prueba.ts`, `detallePrueba` lleva por defecto `{ ultimoDia: null, diaBorrado: null, atrasado: false, sinFinalizar: false }`. Los fixtures de la lista de competiciones de `lista-competiciones.component.spec.ts` llevan `sinFinalizar: false`.

- **F2. Componente de presentación** `AvisoBorradoDatosComponent` (`features/competiciones/competicion/aviso-borrado-datos.component.ts`, nuevo):
  - inputs: `detalle = input.required<CompeticionDetalle>()` y `lugar = input.required<'datos' | 'lista'>()`;
  - un `computed` `texto(): { clave: string; params?: ParamsTexto; aviso: boolean } | null`, en este orden de prioridad:

    | Estado | Condición | Clave | Estilo |
    | --- | --- | --- | --- |
    | FINALIZADA | `diaBorrado` | `borrado.feito` `{ dia }` | gris (`suave`) |
    | FINALIZADA | `atrasado` | `borrado.atrasado` | `aviso-atencion` |
    | FINALIZADA | `ultimoDia` | `borrado.previsto` `{ dia }` | gris |
    | FINALIZADA | ninguna de las anteriores (`fecha_fin` vacía) | `borrado.en_breve` | gris |
    | INSCRIPCION_ABIERTA o EN_CURSO | `sinFinalizar` y `lugar === 'datos'` | `borrado.sen_finalizar.<ESTADO>` | `aviso-atencion` |
    | resto | | `null` (nada) | |

    `{ dia }` = `formatearData(...)`.
  - Plantilla: `<p [class]="..." role="status">{{ clave | t: params }}</p>`. Con `lugar === 'lista'` ("Parellas") nunca sale el aviso de RF13 (D44); en "Parellas" sí salen los textos de RF12 y RF19 (D41).
  - Mismo texto en parejas e individual (RF12, RF18).

- **F3. Dónde va** (`CompeticionComponent`, PB1):
  - `@case ('datos')`, rama INSCRIPCION_ABIERTA: `<app-aviso-borrado-datos [detalle]="d" lugar="datos" />` encima de `<app-formulario-configuracion>`;
  - `@case ('datos')`, rama EN_CURSO y FINALIZADA: entre el `<p class="aviso-atencion">` de configuración bloqueada y `<app-resumen-configuracion>`;
  - `@case ('lista')`: `<app-aviso-borrado-datos [detalle]="d" lugar="lista" />` encima de `<app-parejas>`, que es la cabecera de la pestaña "Parellas"/"Participantes".

  `ParejasComponent` no cambia: no tiene el detalle, y así no hace falta una segunda lectura. El texto se actualiza cuando `CompeticionComponent` vuelve a leer el detalle, como el resto de la cabecera (D14).

- **F4. Lista de competiciones** (`lista-competiciones.component.html`): en la celda del estado, debajo de `<span class="estado">`, `@if (c.sinFinalizar) { <p class="aviso-lista" role="status">{{ 'borrado.sen_finalizar.' + c.estado | t }}</p> }`. Estilo: letra de 13 px, color de aviso; va en `lista-competiciones.component.css`.

- **F5. Textos** (`gl.ts`):

  | Clave | Texto |
  | --- | --- |
  | `borrado.previsto` | `Os datos persoais eliminaranse ao rematar o {dia}.` |
  | `borrado.en_breve` | `Os datos persoais eliminaranse en breve.` |
  | `borrado.feito` | `Datos persoais eliminados o {dia}.` |
  | `borrado.atrasado` | `A eliminación dos datos persoais está atrasada.` |
  | `borrado.sen_finalizar.EN_CURSO` | `Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.` |
  | `borrado.sen_finalizar.INSCRIPCION_ABIERTA` | `Esta competición non está finalizada: os datos persoais non se eliminarán ata que a comeces e a finalices, ou a elimines.` |

  "Integrante N" y "Participante N" **no** van al catálogo: llegan del servidor como cualquier nombre (D36, RF14).

- **F6. Participante: sin cambios.** `participante.interceptor.ts` ya borra la sesión guardada con SESION_NO_VALIDA y las pantallas llevan a `sesion-non-valida` (D38, RF16). Solo se añade un test si falta el caso (apartado 2).

## 2. Estrategia de tests

### Back (JUnit, `cd back && ./mvnw test`)

| Test | Tipo | Cubre |
| --- | --- | --- |
| `service/PlazoBorradoTest` (nuevo) | unitario, instantes fijos | `toca`: 27/06/2027 21:59:59Z (23:59:59 de Madrid) no, 22:00:00Z sí; `fechaFin` null sí; ya borrada no; EN_CURSO no. Finalizada el 13/06/2027 a las 00:30 de Madrid → último día 28/06. Finalizada el 20/10/2027 → cierre el 04/11 a las 23:00Z (UTC+1). `atrasado`: cierre + 1 h no, + 1 h 1 s sí, sin `fecha_fin` nunca. `sinFinalizar` con evento el 12/06/2027: 27/06 21:59:59Z no, 22:00:00Z sí; FINALIZADA y BORRADOR nunca. `ultimoDia` igual que el de la ligazón (RF1, RF2, RF11, RF13, RF19; D3, D15, D20, D27, D31, D33, D43) |
| `entity/ParticipanteTest` (nuevo o ampliado) | unitario | `anonimizar` vacía talla, sesión, PIN, temporal, contadores y bloqueo, y conserva `fechaAlta` (RF3, D10) |
| `MigracionBorradoDatosIT` (nuevo) | IT | V8: `fecha_borrado_datos` existe y es nula en las filas existentes; `hash_pin` admite NULL; `ck_competicion_borrado_finalizada` rechaza una fecha en EN_CURSO (B2) |
| `BorradoDatosIT` (nuevo) | IT, `RelojPrueba`, llama a `BorradoDatosService.ejecutarPendientes()` | San Granito por parejas (Rocainómanas con Marta y Lucía y resultados; Os do Morrazo sin nadie; un equipo "Marta e Lucía") e individual (Antón "Pendente", Brais, Lucía, Carla). Antes del cierre, nada cambia; en el cierre: <br>- campos de PARTICIPANTE vaciados por SQL (`hash_pin IS NULL`, talla, sesión, contadores); <br>- `fecha_borrado_datos` puesta; <br>- EQUIPO de parejas con el mismo nombre; <br>- RESULTADO sin cambios (mismas filas, niveles, autor y fecha); <br>- "Integrante 1/2" por `fecha_alta` (y por id con la misma `fecha_alta`); <br>- individual con "Participante N" por id del equipo, también la "Pendente"; <br>- nombres reales "Integrante 2" y "Participante 2"/"Participante 1" en orden cruzado, sin error; <br>- clasificación del organizador idéntica en parejas (comparar el JSON de `…/resultados/clasificacion` antes y después); en individual, mismos puntos y posiciones de los que puntúan; <br>- `fecha_fin` vacía se borra; <br>- INSCRIPCION_ABIERTA y EN_CURSO con la fecha pasada no se tocan; <br>- FINALIZADA sin equipos marcada; <br>- dos ejecuciones seguidas: la segunda devuelve 0 y la fecha no cambia; <br>- tras el borrado: sesión de Marta → 401 SESION_NO_VALIDA; código → ENTRADA_CERRADA; `/api/publica/{codigo}/clasificacion` → 410 CLASIFICACION_PUBLICA_CADUCADA; "Publicar clasificación" 200; eliminar 204; <br>- USUARIO (monitor que registró) intacto. <br>(RF1 a RF10, RF15 a RF17, RF20; D17, D18, D22, D28, D30, D36, D37) |
| `BorradoDatosRegistroIT` (nuevo) | IT, `OutputCaptureExtension` | La línea de info lleva el id y las cifras, y ningún nombre ("Marta", "Lucía", "Rocainómanas" no aparecen en la salida). **Fallo simulado:** en el test se crea un *trigger* `BEFORE UPDATE ON participante` de una competición que hace `RAISE EXCEPTION 'Lucía'` (y se borra en `@AfterEach`). Esa competición queda entera sin cambios (todo o nada), la otra competición de la misma ejecución sí se borra, y la salida tiene una línea de ERROR con el id y `SQLState=P0001` pero **sin** "Lucía" (RF6, RF8; D11, D13, D26, D27) |
| `BorradoDatosConcurrenciaIT` (nuevo) | IT, `CoordinadorBloqueo` | <br>- A tiene la fila y elimina la competición, B ejecuta el borrado: B termina sin error y sin borrar nada; <br>- A borra y B elimina: B elimina después, sin error; <br>- A tiene la fila y "Publica", B borra: los dos se aplican (oculta → visible y datos borrados); <br>- dos `ejecutarPendientes()` a la vez: una borra y la otra no hace nada, con la misma `fecha_borrado_datos` (RF6, RF7; D12) |
| `DetalleBorradoIT` (nuevo) | IT, `RelojPrueba`, `ClienteApi` | `GET /api/competiciones/{id}`: <br>- `borradoDatos.ultimoDia` = 2027-06-27 en FINALIZADA; <br>- `diaBorrado` = 2027-06-28 tras el borrado; <br>- `atrasado` falso a las 00:59:59 y verdadero a la 01:00:01 del 28/06 (Madrid) sin borrado; <br>- con `fecha_fin` vacía, `ultimoDia` null y `atrasado` siempre falso; <br>- `sinFinalizar` en EN_CURSO e INSCRIPCION_ABIERTA desde el día 16. <br>`GET /api/competiciones` trae `sinFinalizar`. Un monitor recibe NO_AUTORIZADO, como hoy (RF11, RF13, RF19) |
| `config/TareaBorradoDatosTest` (nuevo) | unitario, Mockito | `cadaHora()` y `alArrancar()` llaman a `ejecutarPendientes()` una vez; el cron es `0 0 * * * *` en `Europe/Madrid` (por reflexión de la anotación) (RF6, D16) |
| IT y tests existentes | adaptar | constructores de `CompeticionDetalleDto` y `CompeticionResumenDto`; `MigracionesIT` sigue en verde con V8 |

### Front (Vitest, `cd front && npm test`)

| Test | Cubre |
| --- | --- |
| `aviso-borrado-datos.component.spec.ts` (nuevo) | <br>- FINALIZADA con `ultimoDia` "2027-06-27" → «Os datos persoais eliminaranse ao rematar o 27/06/2027.»; <br>- sin `ultimoDia` → «…en breve.»; <br>- `atrasado` → «A eliminación…atrasada.» con estilo de aviso; <br>- `diaBorrado` → «Datos persoais eliminados o 28/06/2027.»; <br>- EN_CURSO e INSCRIPCION_ABIERTA con `sinFinalizar` y `lugar="datos"` → cada texto; con `lugar="lista"`, nada; <br>- sin nada que decir, el `<p>` no existe; <br>- individual igual (RF12, RF13, RF19; D29, D31, D35, D41, D43, D44) |
| `competicion.component.spec.ts` (ampliado) | El aviso en "Datos básicos": encima del formulario en INSCRIPCION_ABIERTA, entre el aviso de bloqueo y el resumen en FINALIZADA; en "Parellas", encima de la lista (PB1, D41) |
| `lista-competiciones.component.spec.ts` (ampliado) | Fila con `sinFinalizar` en EN_CURSO y en INSCRIPCION_ABIERTA, con su texto; sin la marca, nada (RF13, D44) |
| `participante.interceptor.spec.ts` / `sesion-non-valida.component.spec.ts` | Comprobar que ya existe el caso «SESION_NO_VALIDA borra la sesión guardada y lleva a la pantalla de sesión no válida»; si falta, añadirlo (RF16, D32, D38) |
| `parejas.component.spec.ts` / `ficha-equipo.component.spec.ts` | Un caso con "Integrante 1", "Integrante 2" y talla `null` que se pinta tal cual (como cualquier nombre, sin traducir) (RF14, D36) |

## 3. Qué RF cubre cada parte

| Parte | RF / D |
| --- | --- |
| `PlazoBorrado` (B1) | RF1, RF2, RF11, RF13, RF19; D3, D15, D20, D27, D31, D33, D43 |
| V8 y entidades (B2, B3) | RF3, RF8, RF20; D10, D23, D34 |
| `BorradoCompeticion` (B4) | RF3, RF4, RF5, RF7, RF10; D11, D12, D17, D18, D26, D30, D36, D37 |
| `BorradoDatosService` y `TareaBorradoDatos` (B5, B6) | RF1, RF2, RF6, RF7, RF8, RF9; D13, D16, D26, D27, D40 |
| DTO del organizador (B7) | RF11, RF13, RF19 |
| Sin cambios en participante y pública | RF16, RF17 (comprobado con tests); D24, D38 |
| Front (F1 a F5) | RF12, RF13, RF14, RF18, RF19; D19, D29, D31, D35, D41, D44; PB1 |

## 4. Riesgos

1. **Primer arranque en la base de desarrollo de Jorge (D40):** al arrancar el back con T2, se anonimizan todas sus competiciones finalizadas hace más de 15 días. Para probar se crea una competición nueva y se mueve su `fecha_fin` con SQL (en los "Hecho cuando" de `tasks.md`).
2. **Tarea apagada en tests (B6):** si `klasifika.borrado-datos.programado: false` faltara en `application-test.yml`, la suite fallaría de forma intermitente cerca de las horas en punto. `TareaBorradoDatosTest` no depende de la propiedad, porque crea la clase a mano.
3. **Fixtures del front:** `CompeticionDetalle` y `CompeticionResumen` ganan campos obligatorios. Hay que actualizar `detallePrueba` y los fixtures de la lista antes de nada, o fallarán los specs que los construyen a mano.
4. **Orden alfabético en individual (D28, D42):** los participantes a 0 se reordenan. Es lo aceptado; no se cambia `CalculoClasificacion`.
