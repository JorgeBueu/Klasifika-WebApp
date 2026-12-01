# Tareas - 012-borrado-datos-personales

Tareas de la spec aprobada el 24/11/2026 (v3). **El orden es obligatorio.** Cada tarea:
- incluye sus tests (TDD: primero el test, después el código);
- deja la aplicación funcionando y la suite afectada en verde;
- se revisa y se commitea por separado en la rama `feature/012-borrado-datos-personales` (desde `develop`).

El detalle de cada pieza está en `plan.md`; las referencias B1…, F1… remiten a sus apartados. **Decisión de Jorge (24/11/2026):** PB1 (línea propia al principio de "Datos básicos", `plan.md` apartado 0), aplicada en T4. No quedan preguntas abiertas.

**Back y front.** T1 a T3 son de back y T4 es de front. Para el "Hecho cuando":
- tienen que estar en marcha la base de datos de Docker (`docker compose up -d`), el back como siempre y http://localhost:4200;
- Jorge inicia sesión él mismo;
- **se usa una competición nueva** de prueba (D40). Por parejas: "Proba borrado", con dos parejas, una con dos participantes que hayan entrado con su código y su PIN y algún resultado. Individual: con alguien "Pendente". Las dos se finalizan desde la aplicación;
- para "pasar los 15 días" sin esperar, se adelanta la `fecha_fin` con SQL (`docker compose exec db psql -U klasifika klasifika`, o el cliente que use Jorge), por ejemplo: `UPDATE competicion SET fecha_fin = now() - interval '17 days' WHERE nombre = 'Proba borrado';`.

**Aviso antes de T2:** al arrancar el back con T2, el primer arranque anonimiza **todas** las competiciones de la base de desarrollo que estén finalizadas hace más de 15 días, también las de prueba antiguas (D40). Si Jorge quiere conservar alguna con nombres, que haga antes una copia de la base (`pg_dump`).

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta:
- back: `cd back && ./mvnw test -Dtest=...`;
- front: `cd front && npx ng test --include=...`.

Al final de la tarea, ejecuta una vez la suite completa de su lado, en primer plano: `cd back && ./mvnw test` (T1 a T3) o `cd front && npm test` (T4). El coordinador no la repite.

- [x] T1 - Back: migración V8, plazos del borrado y borrado de una competición:
  - `db/migration/V8__borrado_datos.sql` (nueva, B2): `fecha_borrado_datos`, `ck_competicion_borrado_finalizada` y `hash_pin` sin NOT NULL;
  - `PlazoBorrado` (nueva, B1); `DetalleCompeticion.ligazonPublica` usa `PlazoBorrado.ultimoDia`;
  - `Competicion.fechaBorradoDatos` y `registrarBorradoDatos`; `Participante.hashPin` sin `nullable = false` y `anonimizar(String)`; guarda de `hashPin == null` en `EntradaService` (B3);
  - `BorradoCompeticion.borrar(Long)` (nueva, B4): bloqueo, nueva comprobación, nombres provisionales, nombres neutros, vaciado y fecha;
  - `CandidataBorrado`, `CompeticionRepository.candidatasBorrado()` y `BorradoDatosService.ejecutarPendientes()` (nuevas, B5), por ahora sin registro de errores (lo añade T2);
  - `application-test.yml`: `klasifika.borrado-datos.programado: false` (la propiedad ya queda puesta para T2).

  Tests (primero):
  - `PlazoBorradoTest`, `ParticipanteTest`, `MigracionBorradoDatosIT` y `BorradoDatosIT` (nuevos, plan apartado 2);
  - `MigracionesIT` y `PlazoLecturaTest` siguen en verde.

  (RF1 a RF5, RF7, RF9, RF10, RF15 a RF17, RF20; D3, D10, D11, D12, D15, D17, D18, D20, D22, D23, D28, D30, D34, D36, D37, D42)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - al arrancar el back sobre la base de desarrollo, Flyway aplica V8. `\d participante` muestra `hash_pin` sin `not null` y `\d competicion` muestra `fecha_borrado_datos`;
  - el arranque **no** borra nada todavía (en T1 aún no hay tarea programada): `SELECT count(*) FROM competicion WHERE fecha_borrado_datos IS NOT NULL` da 0.

  Commit: `Back: migración V8, prazos do borrado e anonimización dos datos persoais dunha competición`

- [x] T2 - Back: tarea programada, registro sin datos personales y concurrencia:
  - `TareaBorradoDatos` (nueva, B6): `@Scheduled(cron = "0 0 * * * *", zone = "Europe/Madrid")`, `@EventListener(ApplicationReadyEvent.class)` y `@ConditionalOnProperty("klasifika.borrado-datos.programado", matchIfMissing = true)`;
  - `BorradoDatosService` (B5): línea de info por competición borrada y, si una falla, línea de error con `tipoError` (clase y SQLState, sin mensaje ni traza) y continúa con la siguiente.

  Tests (primero): `TareaBorradoDatosTest`, `BorradoDatosRegistroIT` (con el *trigger* que lanza `'Lucía'`) y `BorradoDatosConcurrenciaIT` (nuevos, plan apartado 2).

  (RF6, RF7, RF8; D12, D13, D16, D26, D27, D40)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - con "Proba borrado" finalizada y su `fecha_fin` adelantada 17 días por SQL, al **reiniciar** el back:
    - el registro de la consola muestra `Borrado de datos persoais: competición <id>, 3 participantes, 2 inscricións` (o las cifras que toquen), sin ningún nombre;
    - `SELECT nombre, talla_camiseta, hash_pin, hash_token_sesion FROM participante p JOIN equipo e ON e.id = p.equipo_id WHERE e.competicion_id = <id>` da "Integrante 1"/"Integrante 2", y lo demás vacío;
    - `fecha_borrado_datos` está puesta;
  - reiniciar otra vez no cambia nada ni escribe otra línea de borrado para esa competición;
  - el móvil (o la ventana privada) que tenía la sesión de un participante de "Proba borrado" muestra al recargar la pantalla de sesión no válida.

  Commit: `Back: tarefa programada do borrado (cada hora e ao arrancar), rexistro sen datos persoais e concorrencia`

- [x] T3 - Back: datos del borrado para el organizador:
  - `BorradoDatosDto` (nuevo) y `borradoDatos` al final de `CompeticionDetalleDto`, rellenado en `DetalleCompeticion` con `PlazoBorrado` (B7);
  - `sinFinalizar` al final de `CompeticionResumenDto`, en `CompeticionService.listar` (B7);
  - adaptar todos los `new CompeticionDetalleDto(` y `new CompeticionResumenDto(` de `main` y `test`.

  Tests (primero): `DetalleBorradoIT` (nuevo); los IT que leen la lista o el detalle siguen en verde.

  (RF11, RF13 y RF19 en el servidor; D31, D33, D35, D43, D44)

  Hecho cuando:
  - `cd back && ./mvnw test` pasa en verde;
  - en Swagger, con el token de Jorge:
    - `GET /api/competiciones/<id de Proba borrado>` trae `borradoDatos.diaBorrado` con el día de hoy;
    - una competición recién finalizada trae `ultimoDia` = hoy + 15 días y `diaBorrado: null`;
    - `GET /api/competiciones` trae `sinFinalizar: true` en una competición en EN_CURSO cuya `fecha_evento` se ha puesto por SQL 17 días atrás, y `false` en las demás.

  Commit: `Back: datos do borrado para o organizador (último día, data do borrado, atraso e sen finalizar)`

- [x] T4 - Front (organizador): textos del borrado en "Datos básicos" y "Parellas" y aviso en la lista:
  - `modelos.ts`: `BorradoDatos`, `borradoDatos` en `CompeticionDetalle` y `sinFinalizar` en `CompeticionResumen`; fixtures de `testing/datos-prueba.ts` y de los specs al día (riesgo 3) (F1);
  - `AvisoBorradoDatosComponent` (nuevo, F2);
  - `CompeticionComponent`: el aviso en "Datos básicos" y encima de `<app-parejas>`, según PB1 (F3);
  - `lista-competiciones.component.html` y `.css`: aviso de `sinFinalizar` en la celda del estado (F4);
  - `gl.ts`: claves `borrado.*` de F5.

  Tests (primero):
  - `aviso-borrado-datos.component.spec` (nuevo);
  - `competicion.component.spec`, `lista-competiciones.component.spec`, `parejas.component.spec` o `ficha-equipo.component.spec` ampliados;
  - comprobación del caso SESION_NO_VALIDA en `participante.interceptor.spec` o `sesion-non-valida.component.spec` (se añade si falta) (plan apartado 2).

  (RF12, RF13, RF14, RF16 en el cliente, RF18, RF19; D19, D29, D31, D35, D38, D41, D44; PB1)

  Hecho cuando:
  - `cd front && npm test` pasa en verde;
  - en http://localhost:4200, una competición recién finalizada muestra en "Datos básicos" (debajo de «configuración bloqueada», encima del resumen) y encima de la lista de "Parellas" «Os datos persoais eliminaranse ao rematar o DD/MM/AAAA.», con el día 15 después de hoy;
  - en "Proba borrado" (ya borrada en T2): «Datos persoais eliminados o DD/MM/AAAA.»; "Parellas" muestra "Integrante 1 · Integrante 2" sin talla y la ficha de "Resultados" los mismos nombres y los mismos puntos; en la individual, "Participante 1", "Participante 2"…;
  - el texto «A eliminación dos datos persoais está atrasada.» se comprueba solo con el test del componente: en el navegador exigiría que la tarea fallase de verdad;
  - una competición en EN_CURSO con la `fecha_evento` 17 días atrás (SQL) muestra en la lista y en "Datos básicos" «Esta competición non está finalizada: os datos persoais non se eliminarán ata que a finalices.», y no lo muestra en "Parellas"; en INSCRIPCION_ABIERTA, el texto «…ata que a comeces e a finalices, ou a elimines.» encima del formulario.

  Commit: `Front: textos do borrado dos datos persoais en «Datos básicos» e «Parellas» e aviso de competición sen finalizar`

## Nota final: memoria (no es tarea del implementer)

Al cerrar la 012, Jorge actualiza la memoria siguiendo "Impacto en la memoria" de `spec.md`: 6.7 (punto 5 y compromisos de despliegue), 6.8 ("Conservación limitada" y "Dereitos"), 6.6 y el modelo de datos (`fecha_borrado_datos`, `hash_pin` opcional). Después: `cd memoria && python merge_completa.py && python build_completa.py`.
