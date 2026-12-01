# Tareas - 002-inscripcion

Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código) y se revisa y se commitea por separado en la rama `feature/002-inscripcion`. El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados). Antes de T1, Jorge responde PQ1 y PQ2 (plan, apartado 0); el plan está escrito con la opción recomendada.

**Tareas de back (T1 a T3):** antes de `./mvnw test` hay que ejecutar `docker compose up -d` desde la raíz. Los tests de integración usan la base de datos `klasifika_test` de ese contenedor.

- [x] T1 - Back: modelo de datos, equipos del organizador y código de equipo:
  - migración `V3__inscripcion.sql` (2.1);
  - entidades `Equipo` y `Participante` (con sus métodos de PIN y sesión), enums `EstadoPin` y `TallaCamiseta`, métodos nuevos de `EstadoCompeticion` (2.2);
  - `EquipoRepository`, `ParticipanteRepository`, `IdsEquipo`, `SesionEncontrada` y `CompeticionRepository.findParaModificarPorId` (2.3);
  - `CodigoEquipo`, `GeneradorCodigoEquipo`, `ReintentoCodigoEquipo`, `Restricciones` y `RelojConfig` (2.4);
  - DTO del organizador (`EquipoRequest`, `EquipoDto`, `ListaEquiposDto`, `ParticipanteOrgDto`) (2.5);
  - `AccesoCompeticion.bloquear` y `comprobarInscripcion` (2.7);
  - `InscripcionService`: `listar`, `crearEquipo`, `editarEquipo`, `eliminarEquipo` y `cambiarCodigo`, y esos cinco endpoints en `InscripcionController` (2.6, 2.7, 2.10);
  - efecto sobre la configuración: CATEGORIA_CON_EQUIPOS en `CategoriaService.eliminar` y MODALIDAD_CON_EQUIPOS en `CompeticionService.actualizar` (2.7);
  - los 26 códigos en `CodigoError`; `ErrorRespuesta` y `NegocioException` con `reintentarDesde`; cambios de `ManejadorErrores` (2.5, 2.9);
  - `DatosPrueba` y `ClienteApi` ampliados (4).
  Tests:
  - `CodigoEquipoTest`, `GeneradorCodigoEquipoTest`, `ReintentoCodigoEquipoTest`, `ParticipantePinTest`, `TallaCamisetaTest` y `EstadoCompeticionTest` ampliado.
  - `MigracionInscripcionIT`: existen `equipo` y `participante` con `uk_equipo_codigo`, `uk_equipo_competicion_nombre`, `uk_participante_equipo_nombre` y `uk_participante_hash_token_sesion`; un INSERT directo con un `codigo` repetido falla, y con `codigo` 'K7M4X0' o 'k7m4xq' falla por `ck_equipo_codigo`; talla 'XXXL' o 'm' falla por `ck_participante_talla` y NULL o 'M' funciona; `bloqueos_pin_seguidos` = 4 o `intentos_pin_fallidos` = -1 fallan; dos participantes con `hash_token_sesion` NULL no chocan; volver a migrar ejecuta 0 migraciones.
  - `EquiposIT`: alta de "Rocainómanas", "Croquis" y "Fisura Fina" con `pagado` falso, `fecha_pago` vacía y códigos distintos de 6 símbolos del alfabeto en la respuesta y en la lista; " rocainómanas" → EQUIPO_DUPLICADO y "Rocainomanas" no; vacío y 51 caracteres; categoría de otra competición, inexistente o `"abc"` → CATEGORIA_NO_ENCONTRADA; nombre vacío + categoría mala → solo NOMBRE_EQUIPO_VACIO; renombrar "Croquis" → "CROQUIS" permitido, a "Croquis Bueu" + Mixta sin cambiar el código, y a "rocainómanas" → EQUIPO_DUPLICADO; una inserción directa que choca con el índice de nombre se traduce a EQUIPO_DUPLICADO; la lista trae equipos con categoría, código y participantes en orden de entrada, sin `hash_pin`, `pin_temporal`, contadores ni sesión; eliminar un equipo borra sus participantes; en BORRADOR y FINALIZADA las escrituras dan INSCRIPCION_CERRADA y en EN_CURSO funcionan; la lista se lee en los 4 estados; otra organización → COMPETICION_NO_ENCONTRADA; MONITOR → 403 NO_AUTORIZADO; sin token → 401 NO_AUTENTICADO; equipo inexistente en una competición FINALIZADA → EQUIPO_NO_ENCONTRADO (RF34).
  - `CodigoEquipoIT` (con `@MockitoBean GeneradorCodigoEquipo`): si el generador devuelve primero un código que ya tiene un equipo de otra competición, el alta se completa con el siguiente y sin error; "Cambiar código" deja un código nuevo y el anterior ya no está en la base de datos; en BORRADOR y FINALIZADA, INSCRIPCION_CERRADA; equipo de otra competición → EQUIPO_NO_ENCONTRADO.
  - `EfectoInscripcionIT`: borrar Mixta con equipos → CATEGORIA_CON_EQUIPOS; renombrarla → permitido; en EN_CURSO → CONFIGURACION_BLOQUEADA (no CATEGORIA_CON_EQUIPOS); pasar a individual con un equipo de 2 (preparado con `crearParticipanteDirecto`) → MODALIDAD_CON_EQUIPOS; con equipos de 0 o 1 → permitido; volver a parejas → permitido.
  (RF1, RF2, RF3, RF4, RF5 y RF6 en el servidor, RF7, RF17 en la base de datos, RF22 para equipos, RF24, RF25, RF32 para MONITOR y sin token, RF34 en estas operaciones, RF41 en el servidor)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde (incluidos los tests de la 001) y, desde Swagger, en "San Granito 2027" en INSCRIPCION_ABIERTA se da de alta "Rocainómanas" (Mixta) y la respuesta trae un código como `K7M4XQ`; POST `/equipos/{id}/codigo` lo cambia; GET `/equipos` lo lista con el código nuevo; y borrar Mixta devuelve 409 CATEGORIA_CON_EQUIPOS.

- [x] T2 - Back: consulta del código, "Unirme ao equipo", límite de códigos y sesión del participante:
  - `ReglasPin`, `TokenSesion`, `LimiteIntentosCodigo`, `OrigenPeticion` y la configuración de `application.yml` (2.4, 2.11);
  - `ParticipanteSesion`, `SesionParticipanteAuthentication`, `SesionFinalizadaException`, `SesionParticipanteProvider` y cambios de `SecurityConfig`, `RespuestaNoAutenticado` y `RespuestaNoAutorizado` (2.8);
  - DTO de entrada y del participante (`CodigoRequest`, `UnirseRequest`, `IntegranteDto`, `EquipoPublicoDto`, `BienvenidaDto`, `EntradaDto`, `ParticipanteRequest`), con `toString()` enmascarado donde hay PIN (2.5);
  - `DatosParticipante` (2.7);
  - `EntradaService.consultar` y `unirse` con `localizar`, `cargarBloqueado` y `abrirSesion`, y `EntradaController` con POST `/consulta` y `/unirse` (2.6, 2.7);
  - `ParticipanteService` y `ParticipanteController` (GET y PUT `/yo`) (2.6, 2.7);
  - `ClienteParticipante` y `RelojPrueba` de test (4).
  Tests:
  - `ReglasPinTest`, `TokenSesionTest`, `LimiteIntentosCodigoTest` y `OrigenPeticionTest`.
  - `UnirseIT`: la consulta de "k7m 4xq" (código real en minúsculas y con espacio) devuelve competición, organización, equipo, categoría, integrantes y plazas libres; Lucía se une con talla M y PIN 4827 (201, token de sesión; en la BD `hash_pin` empieza por `$2a$`, `pin_temporal` falso y contadores a 0) y Marta sin talla; con el equipo completo, "Noa" y "Marta" → EQUIPO_COMPLETO; con plaza libre, " lucía" → NOMBRE_PARTICIPANTE_DUPLICADO; talla "XXXL" y "m" → TALLA_INVALIDA; nombre vacío y de 51 caracteres; PIN "123", "12345", "12a4" y vacío → PIN_INVALIDO; 0000, 7777, 3456, 6543 y 6969 → PIN_DEMASIADO_FACIL; 8901, 1122, 2580 y 1990 aceptados; un código inventado, uno mal formado ("K7M-4X0"), el de un equipo eliminado y uno sustituido por "Cambiar código" → exactamente la misma respuesta 404 CODIGO_NO_VALIDO; en FINALIZADA → ENTRADA_CERRADA sin datos del equipo; orden de RF34 (equipo completo + nombre vacío → EQUIPO_COMPLETO; talla mala + PIN trivial → TALLA_INVALIDA; PIN trivial + nombre duplicado → PIN_DEMASIADO_FACIL); tras pasar de individual a parejas, la plaza nueva se ocupa con el código vigente.
  - `LimiteCodigosIT` (con `RelojPrueba`): desde un mismo origen, 29 códigos fallidos siguen dando CODIGO_NO_VALIDO; el 30.º también, y el 31.º (aunque sea un código válido) da 429 DEMASIADOS_INTENTOS_CODIGO con `reintentarDesde` y `Retry-After`; las peticiones durante el bloqueo devuelven la misma hora; tras adelantar 15 minutos, el código válido funciona; 200 consultas con código válido y las altas con "Unirme ao equipo" desde el mismo origen no cuentan (tras ellas, 29 fallos siguen sin bloquear); otro origen no se ve afectado.
  - `SesionParticipanteIT`: GET `/yo` con la sesión → datos de su equipo y `edicionPermitida`; tras "Cambiar código" la sesión sigue valiendo; tras eliminar el equipo → 401 SESION_NO_VALIDA; al pasar a FINALIZADA → 401 SESION_FINALIZADA; sin token, con un token inventado o con el JWT del organizador → 401 SESION_NO_VALIDA; la sesión del participante en `/api/competiciones/{id}/equipos` → 403 NO_AUTORIZADO y una sesión ya no válida → 401 NO_AUTENTICADO; `/yo?equipoId=<otro>` sigue devolviendo solo su equipo (RF21); una sesión sin actividad sigue valiendo tras adelantar el reloj 30 días; en `participante` la sesión es un resumen de 64 hex distinto del token.
  - `EdicionParticipanteIT`: en INSCRIPCION_ABIERTA, Lucía cambia su talla de M a S y su nombre a "Lucía R."; "marta" → NOMBRE_PARTICIPANTE_DUPLICADO; dejar la talla vacía → permitido; en EN_CURSO → EDICION_PARTICIPANTE_CERRADA; en FINALIZADA → SESION_FINALIZADA; orden de RF34 de las operaciones del participante.
  (RF10 y RF11 en el servidor, RF12 al unirse, RF13, RF14, RF15, RF16, RF17, RF19, RF20 en el servidor, RF21, RF27 en el servidor, RF29 y RF30 en el servidor, RF32 para la sesión de participante, RF34 en la consulta, al unirse y en el participante, RF39)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde y, desde Swagger, con el código de "Rocainómanas" de T1: la consulta devuelve 2 plazas libres, Lucía se une con un PIN, GET `/api/participante/yo` con su token de sesión devuelve su bienvenida, y ese mismo token en GET `/api/competiciones` devuelve 403 NO_AUTORIZADO.

- [x] T3 - Back: "Xa estou no equipo", bloqueos de PIN, "Restablecer PIN", participantes desde el organizador y concurrencia:
  - `GeneradorPin` (2.4); `XaEstouRequest`, `PinNovoRequest` y `PinTemporalDto` (2.5);
  - `EntradaService.xaEstou` y `elegirPinNovo` con `comprobarPin`, con `noRollbackFor`, y POST `/xa-estou` y `/pin-novo` (2.6, 2.7, D5);
  - `InscripcionService.editarParticipante`, `eliminarParticipante` y `restablecerPin`, y sus tres endpoints (2.6, 2.7);
  - clase de test `CoordinadorBloqueo` extraída de `ConcurrenciaIT`, que pasa a usarla sin cambiar sus casos (4).
  Tests:
  - `GeneradorPinTest`.
  - `XaEstouIT` (con `RelojPrueba`): Marta entra en otro "móvil" con su nombre y su PIN: mismos datos, `hash_token_sesion` cambia y el token anterior da SESION_NO_VALIDA; entrar después en un tercero deja solo ese válido; 4 fallos y acierto → contador a 0; fallos 1-4 → PIN_INCORRECTO; el 5.º → 423 PIN_BLOQUEADO con `reintentarDesde`; durante 15 minutos el PIN correcto da PIN_BLOQUEADO con la misma hora y no cuenta; tras adelantar 15 minutos, otros 5 intentos; tres bloqueos seguidos → PIN_BLOQUEADO_DEFINITIVO sin hora, también con el PIN correcto días después; un acierto entre bloqueos pone a 0 los dos contadores; un PIN mal formado cuenta como fallo; los fallos no cierran la sesión vigente de Marta ni afectan a Lucía; participante de otro equipo, inexistente o eliminado → PARTICIPANTE_NO_ENCONTRADO (misma respuesta); el organizador renombra a Marta y ella entra igual y recibe el nombre nuevo; en FINALIZADA → ENTRADA_CERRADA.
  - `RestablecerPinIT`: "Restablecer PIN" a Marta devuelve un PIN de 4 cifras no trivial; su sesión da SESION_NO_VALIDA; `hash_pin` cambia, `pin_temporal` verdadero, contadores a 0 y el bloqueo definitivo quitado; "Xa estou no equipo" con el temporal → 200 `debeElegirPin` sin token; la consulta del código es idéntica antes y después del restablecimiento; elegir el PIN nuevo igual al temporal → PIN_IGUAL_AL_TEMPORAL; trivial → PIN_DEMASIADO_FACIL con los contadores a 0; temporal erróneo + PIN nuevo trivial → PIN_INCORRECTO (cuenta como fallo); con uno válido entra, `pin_temporal` falso y el temporal ya no vale; el temporal sigue valiendo tras adelantar el reloj días; un segundo restablecimiento invalida el primero; elegir PIN nuevo sin restablecimiento pendiente con el PIN correcto → CAMBIO_PIN_NO_PERMITIDO y el PIN no cambia; con el PIN erróneo → PIN_INCORRECTO; participante eliminado entre el paso 1 y el 2 → PARTICIPANTE_NO_ENCONTRADO; corregir la talla tras restablecer no quita el temporal; en BORRADOR y FINALIZADA → INSCRIPCION_CERRADA; participante de otra competición con el id de un equipo de "San Granito 2027" → PARTICIPANTE_NO_ENCONTRADO.
  - `ParticipantesOrganizadorIT`: el organizador corrige nombre y talla de Marta en INSCRIPCION_ABIERTA y EN_CURSO sin cerrar su sesión ni cambiar su PIN; en FINALIZADA → INSCRIPCION_CERRADA; validaciones de nombre, talla y duplicado; eliminar a Marta libera la plaza, su sesión da SESION_NO_VALIDA y otra "Marta" puede unirse.
  - `OrdenErroresInscripcionIT`: una petición por cada par de condiciones consecutivas del orden de RF34 del organizador, de "Xa estou no equipo" y de la elección del PIN nuevo.
  - `InscripcionConcurrenciaIT` (4): última plaza (coordinada y "a lo bruto": 2 participantes exactos); entrada y paso a FINALIZADA en los dos órdenes; alta de equipo y paso a FINALIZADA (INSCRIPCION_CERRADA); paso a individual y segunda entrada en los dos órdenes; eliminación de Mixta y alta de "Pés de Gato" en los dos órdenes; "Cambiar código" y entrada con el código anterior en los dos órdenes (CODIGO_NO_VALIDO, o entra y su sesión sigue valiendo); "Restablecer PIN" y entrada con el PIN propio en los dos órdenes (nunca queda sesión abierta); dos restablecimientos (solo vale el último); dos elecciones de PIN nuevo (la segunda, PIN_INCORRECTO); 20 PIN erróneos a la vez (4 PIN_INCORRECTO y 16 PIN_BLOQUEADO); dos altas simultáneas en competiciones distintas a las que el generador da el mismo código: las dos se crean, con códigos distintos y sin error (reintento de D2).
  - `RegistroSinSecretosIT` (4).
  (RF12, RF20 al cerrar sesiones, RF22 para participantes, RF27, RF31, RF33, RF34, RF36, RF37, RF38, RF40)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde (todos los tests de la 001 y la 002) y, desde Swagger: "Restablecer PIN" a Lucía devuelve un PIN temporal y su sesión anterior da 401 SESION_NO_VALIDA; POST `/api/entrada/xa-estou` con ese PIN responde `debeElegirPin`; POST `/api/entrada/pin-novo` con un PIN nuevo válido devuelve un token de sesión; 5 PIN erróneos seguidos dan 423 PIN_BLOQUEADO con la hora de reintento.

- [ ] T4 - Front: pantalla "Parellas" del organizador:
  - modelos e `InscripcionService` del front; `extraerReintento` en `errores.ts` (3.1, 3.2);
  - `t(clave, params?)` en `TraduccionService` y en el pipe; `reintentarDesde` en `MensajesErrorComponent` (3.2);
  - `codigo-equipo.ts` (3.2);
  - `ParejasComponent`, `AltaEquipoComponent`, `PinTemporalDialogoComponent` y `parejas.util.ts` (3.3);
  - ruta `competiciones/:id/parellas` y enlace desde la configuración, oculto en BORRADOR (3.3);
  - textos y los 26 códigos de error nuevos en `gl.ts` (3.5).
  Tests: `traduccion.service.spec` ampliado, `codigo-equipo.spec`, `parejas.util.spec` y `parejas.component.spec` (4).
  (RF1 en el cliente, RF5, RF8, RF22, RF23, RF26 para el organizador, RF31 y RF40 en el cliente, RF35, RF41 en el cliente)
  Hecho cuando: `npm test` pasa en verde y, con el back en marcha, en http://localhost:4200:
  - en "San Granito 2027" en INSCRIPCION_ABIERTA se dan de alta "Rocainómanas" (Mixta), "Croquis" (Masculina) y "Fisura Fina" (Feminina); cada alta muestra su código con "Copiar" y "Enviar por WhatsApp", y en la lista salen con su código `XXX-XXX` y "(pendente) · (pendente)";
  - "Copiar" deja en el portapapeles el código y el enlace `http://localhost:4200/c/...`; "Enviar por WhatsApp" abre WhatsApp Web con el texto en gallego, sin destinatario;
  - "Cambiar código" pide confirmación; al cancelar no cambia nada; al confirmar aparece un código nuevo;
  - con un participante creado desde Swagger (T2), "Restablecer PIN" pide confirmación y muestra el PIN temporal una sola vez;
  - el filtro (por equipo, persona y código) y la cabecera (estado y total) funcionan; en FINALIZADA la pantalla queda en solo lectura con los códigos visibles y el aviso; en BORRADOR no hay enlace a "Parellas" y su dirección lleva a la configuración;
  - ningún texto nuevo está fuera de `gl.ts`.

- [ ] T5 - Front: área del participante (código, equipo, PIN, sesión, cabecera y bienvenida):
  - `SesionParticipanteService`, `participanteInterceptor`, `participanteGuard` y el cambio de `authInterceptor` (3.2);
  - `EntradaService` del front (3.1);
  - `redirigirInicio` y las rutas nuevas, incluida `/c/:codigo` (3.4);
  - `MarcoParticipanteComponent`, `CabeceraParticipanteComponent`, `EntradaComponent` (con `opcionesEquipo`), `UnirseComponent`, `XaEstouComponent`, `PinNovoComponent`, `PinDobreComponent`, `BienvenidaComponent`, `SesionNonValidaComponent` y `CompeticionRematadaComponent`, pensados para el móvil (3.4);
  - textos nuevos en `gl.ts` (3.5).
  Tests: `sesion-participante.service.spec`, `auth.interceptor.spec` ampliado, `participante.interceptor.spec`, `inicio.spec`, `pin-dobre.component.spec`, `entrada.component.spec`, `cabecera-participante.component.spec` y `bienvenida.component.spec` (4).
  (RF9, RF10 y RF11 en el cliente, RF13 a RF18 en el cliente, RF20 en el cliente, RF26 para el participante, RF27 en el cliente, RF28, RF29, RF30 en el cliente, RF36 a RF38 en el cliente, RF42)
  Hecho cuando: `npm test` pasa en verde y, con `ng serve --host 0.0.0.0` y un móvil en la misma red:
  - Lucía abre `/c/<código de Rocainómanas>`: ve el equipo; en "Unirme ao equipo" ve el aviso del PIN y el texto de protección de datos antes de "Entrar"; con dos PIN distintos no se envía nada; con talla M y un PIN válido llega a la bienvenida con la cabecera "Lucía · Rocainómanas", que sigue visible al desplazarse;
  - Marta escribe "k7m 4xq" (su código, en minúsculas) en otro navegador, ve "Lucía xa entrou · queda 1 praza" y se une; con el equipo completo no aparece "Unirme ao equipo"; en "Parellas" sale "Lucía · Marta" y "M · —";
  - Lucía cierra y vuelve a abrir `/`: llega a su bienvenida sin escribir nada; corrige su talla y su nombre y la cabecera cambia al momento;
  - Marta entra en un tercer navegador con "Xa estou no equipo", su nombre y su PIN; el segundo navegador, al recargar, muestra la pantalla de sesión no válida con el botón al código;
  - en el móvil de Lucía, al escribir el código de su equipo aparece "Neste móbil estás como Lucía", "Continuar como Lucía" y "Entrar como outra persoa do equipo"; elegir esta última pide confirmación y cancelar la conserva;
  - el organizador restablece el PIN de Marta; ella entra con el temporal, se le pide un PIN nuevo dos veces y llega a la bienvenida;
  - 5 PIN erróneos muestran el bloqueo con la hora de reintento en gallego;
  - con la competición en FINALIZADA, Lucía ve la pantalla de competición rematada, sin invitación a volver a entrar;
  - con la sesión de organizador iniciada y una de participante guardada, `/` va a la lista de competiciones y `/participante` sigue mostrando la bienvenida;
  - en las herramientas del navegador (pestaña Red), los PIN y el token solo aparecen en cuerpos de POST de `/api/entrada/**` y en la cabecera `Authorization`, nunca en una URL; en la consola del back no aparece ningún PIN ni token.

## Nota final: memoria y modelo (no es tarea del implementer)

Al cerrar la 002, y antes de fusionar `feature/002-inscripcion` en `develop`, Jorge revisa la memoria siguiendo "Impacto en la memoria" de `spec.md`. Resumen:
- **`modelo/er_final.dot`**: en EQUIPO, sustituir `hash_token_acceso` (UK) y `fecha_token` por `codigo` (UK); en PARTICIPANTE, añadir `hash_pin`, `pin_temporal`, `intentos_pin_fallidos`, `bloqueos_pin_seguidos` y `fecha_bloqueo_pin`. Regenerar la figura del modelo que usa la memoria.
- **Anexo I** ("Restricións de integridade"): EQUIPO con el índice único sobre `(competicion_id, lower(trim(nombre)))`, único sobre `codigo` en todo el sistema y su CHECK de formato; fila nueva de PARTICIPANTE (índice único de nombre por equipo, único de `hash_token_sesion`, CHECK de `talla_camiseta`, `hash_pin` obligatorio, `intentos_pin_fallidos >= 0`, `bloqueos_pin_seguidos` entre 0 y 3); límite de 50 caracteres en los nombres.
- **Apartados que enumeren las columnas de EQUIPO o PARTICIPANTE**: los cambios anteriores.
- **3.4, 4.3 y 5.2**: de "ligazón" a código de equipo y PIN.
- **6.2**: "Seguridade" (el JWT es para organizadores y monitores; el participante usa un token aleatorio con resumen SHA-256 comprobado en la base de datos en cada petición, y por qué) e "Integridade baixo concorrencia" (código único, nombre de participante único en el equipo, cupo y contador de PIN con bloqueo de filas).
- **6.4 y Figuras 1 y 5**: código, "Unirme ao equipo" con PIN, "Xa estou no equipo", "Cambiar código", "Restablecer PIN" con PIN temporal y la cabecera "<nome> · <equipo>"; valorar si hay que actualizar las capturas de los bocetos.
- **6.6**: sustituir "Ligazón rexenerada" por "Código cambiado", "PIN bloqueado tras 5 fallos", "Bloqueo definitivo tras 3 bloqueos" y "Restablecer PIN con PIN temporal".
- **6.8**: riesgo "Código de equipo filtrado ou PIN adiviñado" (BCrypt, PIN triviales rechazados, 15 minutos tras 5 fallos, definitivo tras 3 bloqueos, límite de códigos fallidos por origen, PIN temporal que el organizador nunca convierte en definitivo); "Acceso non autorizado" (JWT solo para organizadores y monitores); "Información" (en el formulario "Unirme ao equipo"); "Minimización" (talla siempre opcional y elegida por el participante; quien conoce el código ve los nombres del equipo; no se guarda el género); "Conservación limitada" ("15 días despois de finalizar a competición", solo datos personales).
- Opcional, para la defensa: explicar en 6.8 por qué el PIN va con BCrypt y la sesión con SHA-256 (D3 y D4 del plan) y por qué el límite de códigos va en memoria (D9).
- Después: `cd memoria && python merge_completa.py && python build_completa.py`.
