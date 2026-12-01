# Tareas - 005-rexistro-resultados

Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código), deja en verde las suites que indica y se revisa y se commitea por separado en la rama `feature/005-rexistro-resultados`. El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados). Antes de T1, Jorge revisa las decisiones del apartado 0 del plan.

**Tareas de back (T1 a T3):** antes de `./mvnw test` hay que ejecutar `docker compose up -d` desde la raíz. Los tests de integración usan la base de datos `klasifika_test` de ese contenedor.
**Tareas de front (T4 a T6):** `cd front && npm test`; para el "Hecho cuando", el back en marcha y http://localhost:4200.

**Regla de ejecución de tests:** durante la tarea, implementer ejecuta **solo** los tests de esa tarea y los que adapta (`cd back && ./mvnw test -Dtest=...` o `cd front && npx ng test --include=...`) y, al final, la suite completa una vez, en primer plano. El coordinador no la repite.

- [x] T1 - Back: migración V6, inicio de sesión sin mayúsculas y monitores:
  - `V6__resultados_y_monitores.sql` (2.1); entidad `Resultado` y `ResultadoRepository` (solo lo que usa esta tarea: `existsByRegistradoPorId`); `Usuario.setHashContrasena`;
  - `UsuarioRepository` (búsqueda normalizada, lista de monitores, `findParaModificar`); `AuthService.login` con la búsqueda normalizada (T-2);
  - `PruebaRepository` (`findByIdAndCompeticionId`, vías por número, `competicionesConMonitor`, `quitarMonitor`);
  - DTO `MonitorRequest`, `ContrasenaRequest`, `MonitorDto`, `AsignacionRequest`, `ViaMonitorDto`; códigos nuevos de monitores en `CodigoError`; `ManejadorErrores` (`uk_usuario_nombre_usuario`, `fk_resultado_usuario`, `monitorId`, `pruebaId`) (2.3);
  - `MonitorService`, `AsignacionService` con el orden de bloqueos de D2 (2.5); `MonitorController`, `AsignacionController`; `SecurityConfig` con `/api/monitores/**` y `/api/monitor/**` (2.4, 2.6);
  - apoyo de test: `DatosPrueba.crearMonitor`, `asignarVia`, `crearResultado` (inserción directa), métodos de `ClienteApi`.
  Tests:
  - `MigracionResultadosIT`: tras migrar existe `resultado` con `uk_resultado_participante_prueba`; una competición con datos creada antes conserva todo; dos usuarios "uxia" y "Uxia " por SQL chocan con `uk_usuario_nombre_usuario`.
  - `LoginMayusculasIT`: "Uxia " entra como "uxia"; contraseña mala → CREDENCIALES_INVALIDAS; usuario inexistente → la misma respuesta (`AuthIT` sigue en verde).
  - `MonitorValidacionTest`: 7 caracteres → CORTA; 72 ASCII → válida; 70 caracteres con "ñ" y tildes que pasan de 72 bytes → LARGA; recortes de usuario y nombre.
  - `MonitoresIT`: alta en BORRADOR, INSCRIPCION_ABIERTA, EN_CURSO y FINALIZADA → 201 y hash BCrypt; usuario, nombre y contraseña vacíos a la vez → los tres códigos juntos; "Uxia" con "uxia" existente (también si es un organizador) → USUARIO_DUPLICADO; dos altas simultáneas con `CoordinadorBloqueo` → una 201 y otra 409; cambiar contraseña → el login nuevo vale y el viejo no, y un token emitido antes sigue valiendo; eliminar sin resultados → 204 y sus vías (también de una competición FINALIZADA) quedan sin monitor; con un resultado suyo → 409 MONITOR_CON_RESULTADOS y nada cambia; monitor de otra organización o un ORGANIZADOR → MONITOR_NO_ENCONTRADO; MONITOR o sesión de participante → 403; sin token → 401.
  - `AsignacionViasIT`: asignar y quitar en BORRADOR, INSCRIPCION_ABIERTA y EN_CURSO sin cambiar la versión; en EN_CURSO cambiar los puntos sigue dando CONFIGURACION_BLOQUEADA; FINALIZADA → CONFIGURACION_BLOQUEADA; bloque → PRUEBA_NO_ES_VIA; orden de errores de 2.4.
  - `MonitorConcurrenciaIT`: eliminar un monitor y asignarle una vía a la vez → o la vía queda sin monitor o MONITOR_NO_ENCONTRADO; nunca 500.
  (RF1 a RF8, RF33 en las operaciones de monitores, RF39)
  Hecho cuando: la suite completa del back pasa en verde y, desde Swagger: `POST /api/monitores` crea a "uxia"; otro con "Uxia" da 409 USUARIO_DUPLICADO; `POST /api/auth/login` con "UXIA" y su contraseña devuelve un token con `rol` MONITOR; `PUT /api/competiciones/{id}/vias/{pruebaId}/monitor` en una competición EN_CURSO asigna la vía.
  Commit: `Back: monitores (alta, contrasinal, eliminación e asignación de vías), login sen maiúsculas e migración V6`

- [x] T2 - Back: registro de resultados del participante, consultas y cálculo de puntos:
  - `Resultado` completo y `ResultadoRepository` (búsqueda por participante y prueba, `deEquipo`, `borrarDeCompeticion`); `PuntuacionRepository.findByCompeticionIdAndEtiqueta` (2.2);
  - DTO `NivelRequest`, `ResultadosParticipanteDto` y anexos; códigos RESULTADOS_CERRADOS, PRUEBA_NO_ENCONTRADA, NIVEL_NO_VALIDO y RESULTADO_NO_ENCONTRADO en `CodigoError` (2.3);
  - `RegistroResultados` (común: registro idempotente, borrado, nivel, `comprobarEnCurso`, bloqueo de la competición de D3), `CalculoPuntos`, `ResultadosParticipanteService` (2.5, T-6, D3, D4);
  - `ResultadosParticipanteController` (`GET /api/participante/resultados`, `PUT` y `DELETE /{pruebaId}`) (2.4, 2.6);
  - borrado de resultados en `CompeticionService.eliminar` (T-9);
  - apoyo de test: `ClienteParticipante.resultados/registrarBloque/borrarBloque`; los resultados de vía y del organizador se crean con `DatosPrueba.crearResultado`.
  Tests:
  - `CalculoPuntosTest`: subtotales de bloques y vías y total de cada integrante y del equipo; "Sen zona" = 0 cuenta como resultado; individual sin compañero; 1 y 5 niveles.
  - `ResultadosParticipanteIT`: registrar, cambiar, reenviar el mismo nivel (no cambia fecha ni autor), borrar (y borrar uno inexistente → RESULTADO_NO_ENCONTRADO); un bloque registrado por el organizador (creado con `crearResultado`) se puede deshacer; el cuerpo con otro `participanteId` se ignora; vía → 403 NO_AUTORIZADO; "Zona 2" en un bloque, nivel de otra competición o `BLOQUE_INTENTO_4` con 3 intentos → NIVEL_NO_VALIDO; B17 → PRUEBA_NO_ENCONTRADA; INSCRIPCION_ABIERTA → RESULTADOS_CERRADOS (también el GET); FINALIZADA → SESION_FINALIZADA; un bloque al 1.º intento (10) y la vía 4 en zona 2 (10, creada con `crearResultado`) → total 20 y `totalEquipo` 20 (memoria 6.6); dos registros simultáneos del mismo bloque (`CoordinadorBloqueo`) → una fila; registro a la vez que "Finalizar" → o se guarda o la respuesta es SESION_FINALIZADA.
  - `OrdenErroresResultadosIT` (parte del participante): SESION_NO_VALIDA → SESION_FINALIZADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → NO_AUTORIZADO → NIVEL_NO_VALIDO / RESULTADO_NO_ENCONTRADO; JWT de usuario en `/api/participante/resultados` → 401 SESION_NO_VALIDA.
  - `EliminarCompeticionIT` (ampliado): eliminar una competición FINALIZADA con resultados los borra todos, sin filas huérfanas.
  (RF1 en lo que toca a RESULTADO, RF10 a RF14, RF16 a RF18, RF19, RF21 y RF22 en el servidor, RF33 en las operaciones del participante, RF34)
  Hecho cuando: la suite completa del back pasa en verde y, desde Swagger, con la sesión de un participante de una competición de prueba EN_CURSO: `PUT /api/participante/resultados/{id}` del B1 con `BLOQUE_INTENTO_1` devuelve sus puntos y el total del equipo; repetirlo no cambia nada; `DELETE` del mismo bloque lo deja a 0; con una vía devuelve 403 NO_AUTORIZADO.
  Commit: `Back: rexistro de bloques do participante e puntos calculados`

- [x] T3 - Back: registro de vías del monitor, resultados del organizador y borrado al eliminar:
  - `ResultadoRepository` (resto: `dePruebaYEquipo`, `countByParticipanteId`, `contarDeEquipo`, `borrarDeParticipante`, `borrarDeEquipo`); `ParticipanteRepository` (búsqueda, `findByIdAndEquipoCompeticionId`); `PruebaRepository.viasDeMonitorEnCurso` (2.2);
  - DTO `CompeticionMonitorDto`, `EquipoBuscadoDto`, `RegistroPruebaDto`, `ResultadosRequest`, `FichaEquipoDto`, `RecuentoResultadosDto`; código VIA_NO_ASIGNADA en `CodigoError` (2.3);
  - `ResultadosMonitorService` (con el bloqueo del monitor primero, D2, y el envío todo o nada, T-8) y `ResultadosOrganizadorService` (2.5, T-5, T-7);
  - borrado de resultados en `InscripcionService.eliminarEquipo` y `eliminarParticipante`; recuentos (T-9, D6);
  - controladores `MonitorAreaController`, `ResultadosOrganizadorController`, recuentos en `InscripcionController`; `UsuarioToken.usuarioId` (2.6).
  Tests:
  - `ResultadosMonitorIT`: lista de competiciones solo EN_CURSO con sus vías, vacía para un monitor eliminado con token vigente; buscador por nombre de persona y de equipo sin equipos vacíos ni inscripciones "Pendente"; registro de dos integrantes todo o nada (uno inexistente → 404 y no se guarda ninguno); corrección y borrado en su vía; vía de otro monitor o sin monitor → VIA_NO_ASIGNADA (también para lectura y para un monitor eliminado); bloque → NO_AUTORIZADO; otra organización → COMPETICION_NO_ENCONTRADA; cambio de monitor a la vez que un registro (`CoordinadorBloqueo`) → o se guarda o VIA_NO_ASIGNADA; registro a la vez que "Finalizar" → o se guarda o RESULTADOS_CERRADOS.
  - `ResultadosOrganizadorIT`: ficha con todas las pruebas y "Sen rexistrar"; registra y corrige bloques y vías (con y sin monitor) con su usuario como autor; borra cualquiera; fuera de EN_CURSO → RESULTADOS_CERRADOS; MONITOR → 403; cambiar la categoría del equipo conserva los resultados (RF36).
  - `OrdenErroresResultadosIT` (ampliado): un caso por cada salto del orden de 2.4 en las operaciones del monitor y del organizador, incluidas las credenciales (sin token → 401; sesión de participante en rutas de usuario → 403).
  - `EliminarConResultadosIT`: recuentos (10 de Marta, 17 del equipo); eliminar participante y equipo en EN_CURSO borra sus resultados; después se puede eliminar al monitor autor si no figura en otros. `EliminacionConcurrenciaIT` (ampliado): eliminar a Marta a la vez que el monitor registra su vía → o se borra con ella o PARTICIPANTE_NO_ENCONTRADO, sin filas huérfanas.
  (RF9 en el servidor, RF13 a RF15 en estas operaciones, RF24, RF27 a RF29, RF31, RF32 en el servidor, RF33 en las operaciones del monitor y del organizador, RF35, RF36)
  Hecho cuando: la suite completa del back pasa en verde y, desde Swagger, en una competición de prueba EN_CURSO: el monitor ve su competición y su vía, registra la vía con dos integrantes y otra vía da 403 VIA_NO_ASIGNADA; el organizador ve la ficha de un equipo, registra una vía sin monitor y borra un resultado; `GET .../recuento-resultados` devuelve el número correcto y eliminar ese participante borra sus resultados.
  Commit: `Back: rexistro de vías do monitor, resultados da organización e borrado de resultados ao eliminar`

- [x] T4 - Front: rol, apartado "Monitores" y área del monitor (lista de competiciones y vías):
  - `AuthService.rol()`, `organizadorGuard`, `monitorGuard`, `inicio.ts`, redirección tras el login (D5, 3.2);
  - `monitores.service.ts`, `monitor.service.ts` (lecturas), modelos (3.1);
  - `MonitoresComponent` dentro de `CompeticionComponent` en todos los estados (asignación en solo lectura en FINALIZADA) (RF8);
  - `MarcoMonitorComponent` (cabecera con nombre y "Pechar sesión"), `CompeticionesMonitorComponent` con "Non tes vías asignadas" y rutas `/monitor/**` (RF9, RF24);
  - `nombreCortoNivel` y `BotonesNivelComponent` (RF37; los usan T5 y T6);
  - textos de 3.3 de monitores, monitor y niveles cortos, y `erro.*` de monitores.
  Tests: `auth.service.spec` (rol desde el token, sin token null), `auth.guard.spec` (MONITOR en `/competiciones` → `/monitor` y al revés), `inicio.spec`, `niveles.spec` ("1.º", "3.º+", "Top", "Zona 2", "Sen zona"), `botones-nivel.component.spec` (texto "{corto} · {puntos}", marcado con `aria-pressed`, emite la etiqueta), `monitores.component.spec` (alta con errores por campo y USUARIO_DUPLICADO, cambiar contraseña, eliminar con confirmación y MONITOR_CON_RESULTADOS, selector por vía que envía `PUT .../monitor`, desactivado en FINALIZADA y activo en EN_CURSO), `competiciones-monitor.component.spec` (competiciones y vías, aviso sin vías, "Pechar sesión" vuelve a `/acceso`).
  (RF8, RF9, RF24 en el cliente, RF37, RF38 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200 (Jorge con su sesión de organizador): en una competición de prueba aparece "Monitores"; da de alta a un monitor y le asigna una vía, también con la competición EN_CURSO; en otro navegador, ese monitor entra con su usuario en mayúsculas, ve la competición y su vía, y "Pechar sesión" lo devuelve al acceso; ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: apartado Monitores, rol no cliente e área do monitor`

- [x] T5 - Front: pantallas "Bloques", "Vías" y "Puntos" del participante:
  - `entrada.service.ts` (resultados, registrar, borrar), modelos;
  - `PestanasParticipanteComponent`, `BloquesComponent`, `ViasParticipanteComponent`, `PuntosComponent`, rutas `/participante/bloques|vias|puntos` con `participanteGuard`; `BienvenidaComponent` en EN_CURSO navega a `/participante/bloques` (3.2);
  - textos de 3.3 del participante y `erro.*` de resultados que ve el participante.
  Tests: `bloques.component.spec` (un botón por nivel con "1.º · 10"; marcar envía `PUT`, tocar el marcado envía `DELETE`; el cambio se ve solo tras la respuesta; error y sin conexión dejan la fila como estaba con el aviso; RESULTADO_NO_ENCONTRADO recarga; "N de M feitos"; totales propio y de equipo, solo propio en individual; 0 bloques → aviso), `vias-participante.component.spec` ("Feita" también con "Sen zona", estado por integrante, 0 vías → aviso), `puntos.component.spec` (puntos por prueba, subtotales, totales, total del equipo; individual sin "Equipo"), `bienvenida.component.spec` (en EN_CURSO va a bloques; en INSCRIPCION_ABIERTA no).
  (RF16 a RF23 en el cliente, RF37, RF38 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con una competición de prueba EN_CURSO y un participante dentro (en otro navegador): marca, cambia y deshace bloques y los totales cambian; "Vías" y "Puntos" muestran sus datos; en una competición individual no aparece "Equipo"; ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: bloques, vías e puntos do participante`

- [x] T6 - Front: registro de vías del monitor, apartado "Resultados" del organizador y recuento al eliminar:
  - `BuscadorEquiposComponent`, `RegistroViaComponent` (3.2), `ViaMonitorComponent` con las reacciones de RF30;
  - `resultados.service.ts`, `ResultadosComponent` y `FichaEquipoComponent` en `CompeticionComponent` (solo EN_CURSO), con edición de vía (reutiliza `RegistroViaComponent`) y de bloque (`BotonesNivelComponent` + "Borrar resultado") (RF32);
  - `ParejasComponent`: recuento antes de la confirmación de eliminar (D6, RF35);
  - textos de 3.3 de registro y organizador.
  Tests: `buscador-equipos.component.spec`, `registro-via.component.spec` ("Non intentada" solo sin resultado, "Borrar resultado" solo con resultado, botón desactivado con el texto si falta alguno y desactivado si no hay cambios o todo es "Non intentada", envía solo los cambiados, individual con una persona), `via-monitor.component.spec` (busca, elige, confirma con `PUT`; VIA_NO_ASIGNADA → lista de vías; RESULTADOS_CERRADOS → lista de competiciones; PARTICIPANTE_NO_ENCONTRADO → recarga), `resultados.component.spec` y `ficha-equipo.component.spec` (todas las pruebas, edición de vía y de bloque, tocar el nivel marcado no borra, "Borrar resultado" con confirmación), `parejas.component.spec` (confirmación con "Borraranse tamén 17 resultados" y sin cifra con 0), `competicion.component.spec` ("Resultados" solo en EN_CURSO).
  (RF25, RF26, RF28, RF30, RF32, RF35 en el cliente, RF38 de esta parte)
  Hecho cuando: `npm test` pasa en verde y, en http://localhost:4200, con una competición de prueba EN_CURSO: el monitor busca una pareja, marca un nivel y "Non intentada", confirma y corrige; borra un resultado; si el organizador le quita la vía mientras tanto, vuelve a su lista con el aviso; el organizador registra una vía sin monitor y corrige un bloque desde "Resultados"; eliminar una persona con resultados muestra cuántos se borrarán; ningún texto nuevo está fuera de `gl.ts`.
  Commit: `Front: rexistro de vías do monitor, apartado Resultados e reconto ao eliminar`

## Nota final: memoria y modelo (no es tarea del implementer)

Al cerrar la 005, y antes de fusionar en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria y en el modelo" de `spec.md`: anexo I (RESULTADO con sus claves e índices, comprobación del nivel en el servidor, borrados de resultados, monitor con resultados no eliminable, `uk_usuario_nombre_usuario` sin distinguir mayúsculas), 4.2 (O2), 6.4, 6.5, 6.6 y 7 (alta manual de participantes). Después: `cd memoria && python merge_completa.py && python build_completa.py`.
