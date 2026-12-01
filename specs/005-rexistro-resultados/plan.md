# Plan - 005-rexistro-resultados

Spec: `specs/005-rexistro-resultados/spec.md` (aprobada). Este plan dice CÓMO se implementa; no cambia ningún requisito. Rama: `feature/005-rexistro-resultados`.

Parte del código de la 001 a la 004 y sigue sus patrones: capas por paquete (`entity`, `repository`, `service`, `controller`, `dto`), DTO como `record`, sin Lombok ni `@OneToMany`, `AccesoCompeticion` como punto único de carga y bloqueo (`SELECT ... FOR UPDATE`), `NegocioException` con códigos estables de `CodigoError`, `ManejadorErrores` para las restricciones de la base de datos, `saveAndFlush`; en el front, componentes *standalone* con signals, contenedor + hijos de presentación, todos los textos en `gl.ts`. Sin Testcontainers, k6 ni GitHub Actions.

## 0. Decisiones que Jorge debería conocer

No hay preguntas abiertas de requisitos. Estas decisiones de plan se pueden cambiar antes de empezar T1:

- **D1 (rutas por perfil)**: tres prefijos nuevos, cada uno con su rol en `SecurityConfig`: `/api/monitores/**` (gestión de monitores, ORGANIZADOR), `/api/monitor/**` (lo que hace el monitor, MONITOR) y los resultados del organizador colgando de `/api/competiciones/{id}/...` (ORGANIZADOR). El participante usa `/api/participante/resultados/**`. Alternativa descartada: una sola ruta de resultados con comprobación de rol en el servicio; mezcla tres reglas de permisos en un mismo controlador.
- **D2 (orden de bloqueos sin interbloqueos)**: toda operación que afecta a un monitor (asignarle una vía, eliminarlo, que registre) bloquea **primero la fila del monitor** y **después** las de COMPETICION. Así no se pueden cruzar dos transacciones (RF7). Las operaciones sin monitor solo bloquean la competición, como hasta ahora.
- **D3 (un bloqueo de la competición por registro)**: cada registro o borrado toma el `FOR UPDATE` de la fila de COMPETICION (como el resto de operaciones). Garantiza RF10 ("Finalizar" a la vez) y RF13 (dos registros a la vez) sin trucos. Con transacciones de milisegundos basta para 150 personas. Alternativa descartada: `INSERT ... ON CONFLICT` sin bloqueo (más rápido, pero no resuelve la carrera con "Finalizar").
- **D4 (puntos calculados en Java por equipo)**: los puntos del participante y del equipo (RF12, RF22) se calculan en el servicio sumando los puntos actuales de la PUNTUACION de cada resultado del equipo (como mucho 2 × 100 filas). La consulta agregada de la memoria (6.2) queda para la spec de clasificación, que suma toda la competición. No se guarda ningún punto.
- **D5 (rol en el cliente leído del JWT)**: el cliente no guarda el rol aparte: lo lee del claim `rol` del token (como ya lee `exp`). Las sesiones ya guardadas siguen valiendo.
- **D6 (número de resultados al eliminar)**: al pulsar "Eliminar" de un equipo o una persona, el cliente pide al servidor el recuento en ese momento (`GET .../recuento-resultados`) antes de mostrar la confirmación, para que la cifra no sea la de hace un rato (RF35).
- **D7 (identificar el nivel por su clave)**: las peticiones de registro mandan la `etiqueta` del nivel (`BLOQUE_INTENTO_2`, `VIA_SIN_ZONA`), no el id de PUNTUACION; el servidor la busca entre los niveles de la competición y del tipo de la prueba (RF11).

## 1. Decisiones técnicas

- **T-1. Migración V6** (`V6__resultados_y_monitores.sql`; existen V1 a V5): crea RESULTADO y cambia la unicidad de `usuario.nombre_usuario` a un índice sobre `lower(trim(nombre_usuario))` con el **mismo nombre** `uk_usuario_nombre_usuario` (RF1, RF2). Contenido en 2.1.
- **T-2. Inicio de sesión** (RF39): `UsuarioRepository.buscarPorNombreNormalizado(String)` con `where lower(trim(u.nombreUsuario)) = lower(trim(:nombre))`; `AuthService.login` lo usa. Lo demás (hash ficticio, misma respuesta) no cambia. `InicializadorOrganizador` no cambia.
- **T-3. Monitores (RF2 a RF9)**: servicio nuevo `MonitorService` (gestión, organizador) y `AsignacionService` (vías). Validación del alta con `ErroresDatos`-like propio: todos los códigos de datos a la vez (RF33) con un `List<String>`; la contraseña se mide con `getBytes(StandardCharsets.UTF_8).length` (RF2). Unicidad: comprobación previa con `existsNormalizado` y red de seguridad en `ManejadorErrores` (`uk_usuario_nombre_usuario` → 409 USUARIO_DUPLICADO), que cubre las altas simultáneas.
- **T-4. Eliminar monitor (RF4, RF7)**: bloquea la fila del monitor (`findParaModificar(id, orgId)`), después las competiciones en las que tiene vías (`pruebas.competicionesConMonitor(monitorId)` ordenadas por id, una a una con `AccesoCompeticion.bloquear`), comprueba `resultados.existsByRegistradoPorId(id)` → 409 MONITOR_CON_RESULTADOS, quita sus vías (`update Prueba p set p.monitor = null where p.monitor.id = :id`) y borra el usuario. `ManejadorErrores`: `fk_resultado_usuario` → 409 MONITOR_CON_RESULTADOS (red de seguridad).
- **T-5. Token de un monitor eliminado (RF9)**: no se toca la seguridad. Todas las consultas del monitor parten de `sub` (id) y de la vía: si el usuario ya no existe, `monitores.findParaModificar` / las consultas de vías devuelven vacío → lista vacía o 403 VIA_NO_ASIGNADA. Las rutas del organizador ya dan 403 NO_AUTORIZADO por el rol del token. Ningún camino llega a escribir `registrado_por_usuario_id` con un id inexistente.
- **T-6. Registro y borrado (RF10 a RF15)**: servicio único `RegistroResultados` (sin controlador) con `registrar(Competicion, Prueba, Participante, NivelPuntuacion, Long autorId)` y `borrar(Prueba, Participante)`; lo llaman los tres servicios de perfil (`ResultadosParticipanteService`, `ResultadosMonitorService`, `ResultadosOrganizadorService`), que hacen las comprobaciones de su orden de errores (RF33) y después le pasan entidades ya validadas. Registro: busca `resultados.findByParticipanteIdAndPruebaId`; si no hay → crea; si el nivel es otro → `setPuntuacion`, `setFechaRegistro(Instant.now(reloj))`, `setRegistradoPor(autor)`; si es el mismo → no hace nada (RF13). Borrado: si no hay → 404 RESULTADO_NO_ENCONTRADO.
- **T-7. Solo participantes que existen (RF15)**: los buscadores parten de PARTICIPANTE (`join equipo`), así que los equipos sin nadie y las inscripciones "Pendente" no salen nunca.
- **T-8. Envío del monitor todo o nada (RF26, RF27)**: un único `PUT` con la lista `resultados: [{participanteId, etiqueta}]`; se valida todo antes de escribir nada (si un participante no existe → 404 PARTICIPANTE_NO_ENCONTRADO sin guardar ninguno); lista vacía → 400 PETICION_INVALIDA (el cliente nunca la envía).
- **T-9. Eliminar participante, equipo o competición (RF34, RF35)**: borran primero sus resultados con `@Modifying` JPQL (`borrarDeParticipante`, `borrarDeEquipo`, `borrarDeCompeticion`) en la misma transacción y con el bloqueo que ya tienen.
- **T-10. Nombres cortos en el cliente (RF37)**: `nombreCortoNivel(etiqueta, numIntentos, t)` en `niveles.ts`, con plantillas del catálogo.
- **T-11. Pantallas compartidas**: `RegistroViaComponent` (presentación) sirve al monitor y al organizador (RF25, RF26, RF32); `BuscadorEquiposComponent` también (RF25, RF32); `BotonesNivelComponent` pinta una fila de botones "<nombre corto> · <puntos>" y lo usan "Bloques", la ficha del organizador y el registro de vía.

## 2. Back

### 2.1 Migración `V6__resultados_y_monitores.sql`

```sql
-- Spec 005: registro de resultados (RF1) y monitores (RF2, RF39).

-- El nombre de usuario es único sin distinguir mayúsculas ni espacios de los extremos:
-- "uxia" y "Uxia " son el mismo. Mismo nombre de restricción para ManejadorErrores.
ALTER TABLE usuario DROP CONSTRAINT uk_usuario_nombre_usuario;
CREATE UNIQUE INDEX uk_usuario_nombre_usuario ON usuario (lower(trim(nombre_usuario)));

-- Un resultado guarda el NIVEL alcanzado (puntuacion_id), nunca los puntos (se calculan).
CREATE TABLE resultado (
    id                        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    participante_id           BIGINT      NOT NULL CONSTRAINT fk_resultado_participante REFERENCES participante (id),
    prueba_id                 BIGINT      NOT NULL CONSTRAINT fk_resultado_prueba REFERENCES prueba (id),
    puntuacion_id             BIGINT      NOT NULL CONSTRAINT fk_resultado_puntuacion REFERENCES puntuacion (id),
    registrado_por_usuario_id BIGINT      NULL     CONSTRAINT fk_resultado_usuario REFERENCES usuario (id), -- vacío = el propio participante
    fecha_registro            TIMESTAMPTZ NOT NULL,   -- último cambio
    -- un único resultado por participante y prueba
    CONSTRAINT uk_resultado_participante_prueba UNIQUE (participante_id, prueba_id)
);
CREATE INDEX ix_resultado_prueba ON resultado (prueba_id);
CREATE INDEX ix_resultado_registrado_por ON resultado (registrado_por_usuario_id);
```
Que el nivel sea de la misma competición y del tipo de la prueba lo comprueba el servicio (una CHECK no puede mirar otras tablas); se anota en el anexo I.

### 2.2 Entidades y repositorios

- **`Usuario`**: `setHashContrasena(String)`.
- **`Prueba`**: quitar el comentario "No se usa en esta spec".
- **`Resultado`** (nueva): `id`, `@ManyToOne(LAZY) participante`, `prueba`, `puntuacion`, `registradoPor` (Usuario, opcional), `Instant fechaRegistro`; constructor `(Participante, Prueba, Puntuacion, Usuario registradoPor, Instant fecha)`; getters; `cambiar(Puntuacion, Usuario, Instant)`.
- **`UsuarioRepository`**: `Optional<Usuario> buscarPorNombreNormalizado(String)`, `boolean existeNombreNormalizado(String)` (ambos `@Query` con `lower(trim(...))`); `List<Usuario> findByOrganizacionIdAndRolOrderByNombreCompletoAsc(Long, Rol)`; `@Lock(PESSIMISTIC_WRITE) @Query Optional<Usuario> findParaModificar(Long id, Long orgId)` (rol MONITOR).
- **`PruebaRepository`**: `Optional<Prueba> findByIdAndCompeticionId(Long, Long)`; `List<Prueba> findByCompeticionIdAndTipoOrderByNumeroAsc(Long, TipoPrueba)`; `List<Long> competicionesConMonitor(Long monitorId)` (`select distinct p.competicion.id ... order by 1`); `@Modifying quitarMonitor(Long monitorId)`; `List<Prueba> viasDeMonitorEnCurso(Long monitorId, Long orgId)` (join competición, estado EN_CURSO, `order by competicion.id, numero`).
- **`PuntuacionRepository`**: `Optional<Puntuacion> findByCompeticionIdAndEtiqueta(Long, String)` (si no existe ya).
- **`ResultadoRepository`** (nuevo): `Optional<Resultado> findByParticipanteIdAndPruebaId`; `List<Resultado> deEquipo(Long equipoId)` (`join fetch` puntuación y prueba); `List<Resultado> dePruebaYEquipo(Long pruebaId, Long equipoId)`; `boolean existsByRegistradoPorId(Long)`; `long countByParticipanteId(Long)`; `long contarDeEquipo(Long equipoId)`; `@Modifying` `borrarDeParticipante`, `borrarDeEquipo`, `borrarDeCompeticion` (por `prueba.competicion.id`).
- **`ParticipanteRepository`**: `List<Participante> buscarEnCompeticion(Long compId, String texto)` (participantes cuyo nombre **o** el de su equipo contiene el texto sin distinguir mayúsculas, `order by equipo.nombre, fechaAlta`); `Optional<Participante> findByIdAndEquipoCompeticionId(Long, Long)`.

### 2.3 DTO

| DTO | Campos |
| --- | --- |
| `MonitorRequest` | `(String nombreUsuario, String nombreCompleto, String contrasena)` |
| `ContrasenaRequest` | `(String contrasena)` |
| `MonitorDto` | `(Long id, String nombreUsuario, String nombreCompleto)` |
| `AsignacionRequest` | `(Long monitorId)` (null = sin monitor) |
| `ViaMonitorDto` | `(Long pruebaId, int numero, Long monitorId, String monitorNombre)` |
| `CompeticionMonitorDto` | `(Long id, String nombre, List<ViaDto> vias)`; `ViaDto(Long pruebaId, int numero)` |
| `EquipoBuscadoDto` | `(Long equipoId, String equipoNombre, String categoriaNombre, List<IntegranteDto> integrantes)` (solo integrantes que han entrado) |
| `RegistroPruebaDto` | `(Long pruebaId, String tipo, int numero, int numIntentos, List<PuntuacionDto> niveles, List<IntegranteResultadoDto> integrantes)`; `IntegranteResultadoDto(Long participanteId, String nombre, String etiqueta, Integer puntos)` (null = "Sen rexistrar") |
| `ResultadosRequest` | `(List<ResultadoItem> resultados)`; `ResultadoItem(Long participanteId, String etiqueta)` |
| `NivelRequest` | `(String etiqueta)` |
| `FichaEquipoDto` | `(Long equipoId, String equipoNombre, int numIntentos, List<PuntuacionDto> niveles, List<IntegranteDto> integrantes, List<PruebaResultadosDto> pruebas)`; `PruebaResultadosDto(Long pruebaId, String tipo, int numero, List<IntegranteResultadoDto> integrantes)` |
| `ResultadosParticipanteDto` | `(int numIntentos, List<PuntuacionDto> niveles, List<PruebaCortaDto> bloques, List<PruebaCortaDto> vias, List<PuntosIntegranteDto> integrantes, int totalEquipo)`; `PruebaCortaDto(Long pruebaId, int numero)`; `PuntosIntegranteDto(Long participanteId, String nombre, boolean propio, List<ResultadoPruebaDto> resultados, int puntosBloques, int puntosVias, int total)`; `ResultadoPruebaDto(Long pruebaId, String etiqueta, int puntos)` (solo pruebas con resultado) |
| `RecuentoResultadosDto` | `(long total)` |

`CodigoError` (bloque "Spec 005"): RESULTADOS_CERRADOS, PRUEBA_NO_ENCONTRADA, NIVEL_NO_VALIDO, RESULTADO_NO_ENCONTRADO, VIA_NO_ASIGNADA, MONITOR_NO_ENCONTRADO, MONITOR_CON_RESULTADOS, PRUEBA_NO_ES_VIA, USUARIO_VACIO, USUARIO_DEMASIADO_LARGO, USUARIO_DUPLICADO, NOMBRE_MONITOR_VACIO, NOMBRE_MONITOR_DEMASIADO_LARGO, CONTRASENA_DEMASIADO_CORTA, CONTRASENA_DEMASIADO_LARGA.

Estados HTTP: RESULTADOS_CERRADOS 409; PRUEBA_NO_ENCONTRADA, RESULTADO_NO_ENCONTRADO, MONITOR_NO_ENCONTRADO, PARTICIPANTE_NO_ENCONTRADO, EQUIPO_NO_ENCONTRADO 404; NIVEL_NO_VALIDO, PRUEBA_NO_ES_VIA y validaciones del alta 400; VIA_NO_ASIGNADA y NO_AUTORIZADO 403; MONITOR_CON_RESULTADOS, USUARIO_DUPLICADO 409. `ManejadorErrores.integridad`: `uk_usuario_nombre_usuario` → 409 USUARIO_DUPLICADO; `fk_resultado_usuario` → 409 MONITOR_CON_RESULTADOS; `uk_resultado_participante_prueba` → 409 PETICION_INVALIDA (no debería ocurrir con el bloqueo de D3). En `idConTipoIncorrecto`: `pruebaId` → PRUEBA_NO_ENCONTRADA, `monitorId` → MONITOR_NO_ENCONTRADO.

### 2.4 Endpoints

| Método y ruta | Quién | Respuesta | Orden de errores (RF33) | RF |
| --- | --- | --- | --- | --- |
| POST `/api/auth/login` | público | igual | usuario sin distinguir mayúsculas | RF39 |
| GET `/api/monitores` | ORG | `List<MonitorDto>` | 401 → 403 | RF8 |
| POST `/api/monitores` | ORG | 201 `MonitorDto` | 401 → 403 → datos todos juntos (400) → USUARIO_DUPLICADO (409) | RF2 |
| PUT `/api/monitores/{monitorId}/contrasena` | ORG | 204 | 401 → 403 → MONITOR_NO_ENCONTRADO → CONTRASENA_* | RF3 |
| DELETE `/api/monitores/{monitorId}` | ORG | 204 | 401 → 403 → MONITOR_NO_ENCONTRADO → MONITOR_CON_RESULTADOS | RF4 |
| GET `/api/competiciones/{id}/vias` | ORG | `List<ViaMonitorDto>` | 401 → 403 → 404 competición | RF8 |
| PUT `/api/competiciones/{id}/vias/{pruebaId}/monitor` | ORG | `List<ViaMonitorDto>` | 401 → 403 → COMPETICION_NO_ENCONTRADA → PRUEBA_NO_ENCONTRADA → CONFIGURACION_BLOQUEADA (FINALIZADA) → PRUEBA_NO_ES_VIA → MONITOR_NO_ENCONTRADO | RF5, RF6 |
| GET `/api/competiciones/{id}/resultados/busqueda?texto=` | ORG | `List<EquipoBuscadoDto>` | 401 → 403 → 404 → RESULTADOS_CERRADOS | RF32 |
| GET `/api/competiciones/{id}/resultados/equipos/{equipoId}` | ORG | `FichaEquipoDto` | … → RESULTADOS_CERRADOS → EQUIPO_NO_ENCONTRADO | RF32 |
| GET `/api/competiciones/{id}/resultados/pruebas/{pruebaId}/equipos/{equipoId}` | ORG | `RegistroPruebaDto` | … → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → EQUIPO_NO_ENCONTRADO | RF32 |
| PUT `/api/competiciones/{id}/resultados/pruebas/{pruebaId}` | ORG | 204 | 401 → 403 → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → PARTICIPANTE_NO_ENCONTRADO → NIVEL_NO_VALIDO | RF31 |
| DELETE `/api/competiciones/{id}/resultados/pruebas/{pruebaId}/participantes/{participanteId}` | ORG | 204 | … → PARTICIPANTE_NO_ENCONTRADO → RESULTADO_NO_ENCONTRADO | RF31 |
| GET `/api/competiciones/{id}/equipos/{equipoId}/recuento-resultados` y `.../participantes/{pid}/recuento-resultados` | ORG | `RecuentoResultadosDto` | como las de inscripción de la 002 | RF35 |
| GET `/api/monitor/competiciones` | MONITOR | `List<CompeticionMonitorDto>` (vacía si no tiene vías o ya no existe) | 401 → 403 | RF24 |
| GET `/api/monitor/competiciones/{id}/vias/{pruebaId}/busqueda?texto=` | MONITOR | `List<EquipoBuscadoDto>` | 401 → 403 → COMPETICION_NO_ENCONTRADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → NO_AUTORIZADO (bloque) → VIA_NO_ASIGNADA | RF25, RF29 |
| GET `/api/monitor/competiciones/{id}/vias/{pruebaId}/equipos/{equipoId}` | MONITOR | `RegistroPruebaDto` | igual + EQUIPO_NO_ENCONTRADO | RF25, RF29 |
| PUT `/api/monitor/competiciones/{id}/vias/{pruebaId}/resultados` | MONITOR | 204 | igual → PARTICIPANTE_NO_ENCONTRADO → NIVEL_NO_VALIDO | RF27, RF29 |
| DELETE `/api/monitor/competiciones/{id}/vias/{pruebaId}/participantes/{participanteId}` | MONITOR | 204 | igual → PARTICIPANTE_NO_ENCONTRADO → RESULTADO_NO_ENCONTRADO | RF28, RF29 |
| GET `/api/participante/resultados` | PARTICIPANTE | `ResultadosParticipanteDto` | SESION_NO_VALIDA → SESION_FINALIZADA → RESULTADOS_CERRADOS | RF19, RF21, RF22 |
| PUT `/api/participante/resultados/{pruebaId}` (`NivelRequest`) | PARTICIPANTE | `ResultadosParticipanteDto` | SESION_NO_VALIDA → SESION_FINALIZADA → RESULTADOS_CERRADOS → PRUEBA_NO_ENCONTRADA → NO_AUTORIZADO (vía) → NIVEL_NO_VALIDO | RF16, RF18 |
| DELETE `/api/participante/resultados/{pruebaId}` | PARTICIPANTE | `ResultadosParticipanteDto` | … → NO_AUTORIZADO (vía) → RESULTADO_NO_ENCONTRADO | RF17, RF18 |

`SecurityConfig`: `/api/monitores/**` → `hasRole("ORGANIZADOR")`; `/api/monitor/**` → `hasRole("MONITOR")` (antes de `anyRequest`). La sesión de participante en rutas de usuario da 403 NO_AUTORIZADO y un JWT en `/api/participante/**` da 401 SESION_NO_VALIDA (ya lo hace `RespuestaNoAutorizado`). Las operaciones del participante no tienen ningún id de participante (RF16).

### 2.5 Lógica de negocio

**`MonitorService`** (`@Transactional`):
- `listar(orgId)`.
- `crear(orgId, MonitorRequest)`: recorta usuario y nombre; `List<String> codigos`: usuario vacío / > 50; nombre vacío / > 100; contraseña null o `length() < 8` → CONTRASENA_DEMASIADO_CORTA, bytes UTF-8 > 72 → CONTRASENA_DEMASIADO_LARGA; si hay alguno → 400 con todos. Después `existeNombreNormalizado` → 409 USUARIO_DUPLICADO. `saveAndFlush(new Usuario(org, usuario, encoder.encode(contrasena), nombre, MONITOR))`.
- `cambiarContrasena(orgId, monitorId, req)`: `findParaModificar` → 404 MONITOR_NO_ENCONTRADO; valida (sin recortar); `setHashContrasena`.
- `eliminar(orgId, monitorId)`: T-4.

**`AsignacionService`**:
- `listarVias(orgId, compId)`: `cargarParaLeer` + vías con su monitor.
- `asignar(orgId, compId, pruebaId, monitorId)`: si `monitorId != null`, primero `usuarios.findParaModificar(monitorId, orgId)` (D2; si vacío, se recuerda para devolver MONITOR_NO_ENCONTRADO en su turno); después `acceso.cargarParaModificar` (404) → prueba de la competición (404 PRUEBA_NO_ENCONTRADA) → `FINALIZADA` → 409 CONFIGURACION_BLOQUEADA → tipo BLOQUE → 400 PRUEBA_NO_ES_VIA → monitor no encontrado → 404 → `setMonitor`, `flush`. No toca la versión (D: "una a una").

**`RegistroResultados`** (T-6): además `nivel(Competicion, Prueba, String etiqueta)` → `NivelPuntuacion.desde(etiqueta)` + tipo = tipo de la prueba + `puntuaciones.findByCompeticionIdAndEtiqueta` → si no → 400 NIVEL_NO_VALIDO; `comprobarEnCurso(Competicion)` → 409 RESULTADOS_CERRADOS.

**`ResultadosParticipanteService`** (patrón de `ParticipanteService.corregirDatos`): `acceso.bloquear(sesion.competicionId())` → participante con el mismo resumen de sesión (si no, 401 SESION_NO_VALIDA) → FINALIZADA → 401 SESION_FINALIZADA → `comprobarEnCurso` → prueba (404) → VIA → 403 NO_AUTORIZADO → nivel / borrado. Lectura (`GET`) con las tres primeras comprobaciones (sin bloquear: `findById`). Respuesta con `CalculoPuntos.deEquipo(...)` (D4).

**`CalculoPuntos`** (`@Component`): `ResultadosParticipanteDto de(Competicion, Participante propio)`: niveles de la competición, bloques y vías, participantes del equipo (`findByEquipoIdOrderByFechaAltaAscIdAsc`), `resultados.deEquipo(equipoId)`; por participante suma `puntuacion.puntos` por tipo; `totalEquipo` = suma de totales. El propio va primero.

**`ResultadosMonitorService`**: `competiciones(orgId, monitorId)` = `pruebas.viasDeMonitorEnCurso` agrupadas. Operaciones sobre una vía: `usuarios.findParaModificar(monitorId, orgId)` (solo en escrituras; vacío → se trata como sin vías) → `acceso.cargarParaModificar(orgId, compId)` (lectura: `cargarParaLeer`) → `comprobarEnCurso` → prueba (404) → BLOQUE → 403 NO_AUTORIZADO → `prueba.monitor == null || !id.equals(monitorId)` → 403 VIA_NO_ASIGNADA → resto. `registrar`: valida **todos** los ítems (participante de la competición, nivel) antes de llamar a `RegistroResultados.registrar` para cada uno (T-8).

**`ResultadosOrganizadorService`**: igual sin monitor ni comprobación de tipo; `ficha(orgId, compId, equipoId)` arma `FichaEquipoDto` con todas las pruebas (bloques y vías) y el resultado de cada integrante que ha entrado.

**`CompeticionService.eliminar`**: `resultados.borrarDeCompeticion(id)` antes de `participantes.borrarDeCompeticion(id)`; se actualiza el comentario.

**`InscripcionService`**: `eliminarEquipo` → `resultados.borrarDeEquipo(e.getId())` antes de borrar participantes; `eliminarParticipante` → `resultados.borrarDeParticipante(p.getId())` antes de `delete(p)`; nuevos `recuentoEquipo` / `recuentoParticipante` (mismas comprobaciones que eliminar salvo INSCRIPCION_CERRADA).

### 2.6 Controladores

- `MonitorController` (`/api/monitores`), `AsignacionController` (`/api/competiciones/{id}/vias`), `ResultadosOrganizadorController` (`/api/competiciones/{id}/resultados`), `MonitorAreaController` (`/api/monitor`, `monitorId = Long.valueOf(jwt.getSubject())`), `ResultadosParticipanteController` (`/api/participante/resultados`). `UsuarioToken.usuarioId(Jwt)` nuevo. Los recuentos van en `InscripcionController`.

## 3. Front

### 3.1 Estructura (`front/src/app`)

```
core/api/modelos.ts                    + Monitor*, ViaMonitor, CompeticionMonitor, EquipoBuscado, RegistroPrueba,
                                         IntegranteResultado, FichaEquipo, ResultadosParticipante, PuntosIntegrante...
core/api/monitores.service.ts          NUEVO: listar, crear, cambiarContrasena, eliminar, vias, asignar
core/api/resultados.service.ts         NUEVO (organizador): buscar, ficha, prueba, registrar, borrar, recuentos
core/api/monitor.service.ts            NUEVO (monitor): competiciones, buscar, prueba, registrar, borrar
core/api/entrada.service.ts            + resultados(), registrarBloque(pruebaId, etiqueta), borrarBloque(pruebaId)
core/auth/auth.service.ts              + rol(): 'ORGANIZADOR' | 'MONITOR' | null (claim del JWT, D5)
core/auth/auth.guard.ts                organizadorGuard (rol ORGANIZADOR) y monitorGuard (rol MONITOR)
core/inicio/inicio.ts                  MONITOR -> /monitor
features/acceso/acceso.component.ts    tras login: MONITOR -> /monitor, si no -> /competiciones
features/competiciones/competicion/niveles.ts               + nombreCortoNivel (RF37)
features/competiciones/competicion/monitores.component.ts   NUEVO: apartado "Monitores" (RF8)
features/competiciones/competicion/competicion.component.ts + <app-monitores>, + <app-resultados> en EN_CURSO
features/competiciones/resultados/resultados.component.ts   NUEVO: buscador + ficha + edición (RF32)
features/competiciones/resultados/ficha-equipo.component.ts NUEVO
features/competiciones/parejas/parejas.component.ts         recuento antes de confirmar (RF35, D6)
shared/resultados/buscador-equipos.component.ts             NUEVO (RF25, RF32)
shared/resultados/registro-via.component.ts                 NUEVO (RF25, RF26, RF28)
shared/resultados/botones-nivel.component.ts                NUEVO (RF19, RF25, RF37)
features/monitor/marco-monitor.component.ts                 NUEVO: cabecera con nombre y "Pechar sesión" (RF9)
features/monitor/competiciones-monitor.component.ts         NUEVO (RF24)
features/monitor/via-monitor.component.ts                   NUEVO: buscador + registro (RF25 a RF30)
features/participante/pestanas-participante.component.ts    NUEVO: Bloques · Vías · Puntos
features/participante/bloques.component.ts                  NUEVO (RF19, RF20, RF23)
features/participante/vias-participante.component.ts        NUEVO (RF21, RF23)
features/participante/puntos.component.ts                   NUEVO (RF22, RF23)
features/participante/bienvenida.component.ts               en EN_CURSO navega a /participante/bloques
app.routes.ts                          /monitor/** (MarcoMonitor + monitorGuard), /participante/bloques|vias|puntos,
                                         las de organizador con organizadorGuard
testing/datos-prueba.ts                datos de monitores, vías, ficha, resultados del participante
```

### 3.2 Comportamiento clave

- **`nombreCortoNivel`**: `BLOQUE_INTENTO_k` → `nivel.corto.unico` ("Top") si N = 1; `nivel.corto.ultimo` ("{n}.º+") si k = N; si no `nivel.corto.intento` ("{n}.º"); vías con `nivel.via.zona` y `nivel.via.sen_zona`. `BotonesNivelComponent` (inputs `niveles`, `numIntentos`, `marcado`, `desactivado`; output `elegido(etiqueta)`) pinta "{corto} · {puntos}", botones de 44 px mínimo, `aria-pressed` en el marcado.
- **Bloques (RF17, RF19, RF20)**: al tocar, si `etiqueta === marcado` → `borrarBloque`; si no → `registrarBloque`. Mientras va la petición, la fila queda desactivada; con la respuesta (`ResultadosParticipanteDto`) se sustituye todo el estado (marcas y totales). Error: aviso traducido (sin conexión → `erro.SEN_CONEXION`) y la fila como estaba; RESULTADO_NO_ENCONTRADO → recarga; RESULTADOS_CERRADOS → `/participante`; SESION_* como en la 002.
- **Vías y Puntos (RF21 a RF23)**: leen `GET /api/participante/resultados`; con 0 bloques / 0 vías, avisos `participante.sen_bloques` / `participante.sen_vias`.
- **`RegistroViaComponent` (RF25, RF26)**: inputs `registro: RegistroPrueba`, `enviando`; estado local `marcas: Map<participanteId, etiqueta | 'NON_INTENTADA'>` inicializado con lo registrado; "Non intentada" solo si `etiqueta === null`; "Borrar resultado" solo si `etiqueta !== null`; `todasMarcadas` y `cambiadas` (etiqueta marcada ≠ registrada y ≠ NON_INTENTADA); botón activo si `todasMarcadas && cambiadas.length > 0`; texto `via.falta_marcar` si falta alguno; outputs `confirmar(items)`, `borrar(participanteId)` (tras `DialogoConfirmacionComponent`).
- **Reacción a errores (RF30)**: en `ViaMonitorComponent` y `ResultadosComponent` con una función común `reaccionResultados(codigos)` → `'listaVias' | 'listaCompeticiones' | 'recargar' | 'mostrar'`.
- **Monitores (RF8)**: alta (tres campos, errores por campo), lista con "Cambiar contrasinal" (diálogo con un campo) y "Eliminar" (confirmación que avisa de las vías), tabla Vía · Monitor con un `<select>` por vía (desactivado en FINALIZADA). Se muestra en todos los estados.
- **Rol**: `organizadorGuard` en el marco del organizador; un MONITOR que abre `/competiciones` va a `/monitor` y al revés.

### 3.3 Textos (`gl.ts`)

Propuestas (Jorge las revisa en cada tarea de front). Ningún literal en las plantillas.
- Niveles cortos: `nivel.corto.intento` ("{n}.º"), `nivel.corto.ultimo` ("{n}.º+"), `nivel.corto.unico` ("Top"); `nivel.boton` ("{nivel} · {puntos}").
- Monitores: `monitores.titulo` ("Monitores"), `monitores.usuario` ("Usuario"), `monitores.nome` ("Nome completo"), `monitores.contrasinal` ("Contrasinal"), `monitores.engadir` ("Engadir monitor"), `monitores.cambiar_contrasinal`, `monitores.eliminar`, `monitores.confirmar_eliminar` ("Vas eliminar a {nome}. As súas vías quedarán sen monitor. Seguro?"), `monitores.vias` ("Vías e monitores"), `monitores.sen_monitor` ("Sen monitor"), `monitores.baleiro`.
- Monitor: `monitor.competicions`, `monitor.sen_vias` ("Non tes vías asignadas"), `monitor.via` ("Vía {n}"), `monitor.buscar` ("Busca o equipo ou a persoa"), `monitor.pechar_sesion` ("Pechar sesión").
- Registro: `via.non_intentada` ("Non intentada"), `via.sen_rexistrar` ("Sen rexistrar"), `via.falta_marcar` ("Marca un nivel ou «Non intentada» para cada persoa"), `via.confirmar` ("Confirmar"), `resultado.borrar` ("Borrar resultado"), `resultado.confirmar_borrar` ("Vas borrar o resultado de {nome} na {proba}. Seguro?").
- Participante: `participante.pestana.bloques` ("Bloques"), `.vias` ("Vías"), `.puntos` ("Puntos"); `bloques.feitos` ("{n} de {m} feitos"), `bloques.axuda` ("Toca outra vez un botón marcado para desfacelo"), `puntos.teus` ("Os teus puntos"), `puntos.equipo` ("Equipo"), `puntos.subtotal_bloques`, `puntos.subtotal_vias`, `puntos.total`, `vias.feita` ("Feita"), `participante.sen_bloques` ("Esta competición non ten bloques"), `participante.sen_vias` ("Esta competición non ten vías"), `erro.SEN_CONEXION` ("Non se puido gardar. Comproba a conexión e téntao de novo.").
- Organizador: `resultados.titulo` ("Resultados"), `resultados.buscar`, `eliminar.resultados` ("Borraranse tamén {n} resultados."), `eliminar.resultados_un` ("Borrarase tamén 1 resultado.").
- Errores nuevos: un `erro.<CODIGO>` por cada código de 2.3 (CONTRASENA_DEMASIADO_LARGA: "O contrasinal é demasiado longo (máximo 72 caracteres sen acentos nin símbolos especiais).").

## 4. Estrategia de tests

**Back** (`docker compose up -d` y `cd back && ./mvnw test`, contra `klasifika_test`; nada de Testcontainers). Primero el test, después el código.
- Apoyo: `DatosPrueba.crearMonitor(org, usuario)`, `asignarVia(prueba, monitor)`, `crearResultado(participante, prueba, etiqueta, autor)`; `ClienteApi` con los métodos de los endpoints nuevos; `ClienteParticipante` con `resultados()`, `registrarBloque`, `borrarBloque`; `CoordinadorBloqueo` (ya existe) para las carreras.
- Unitarios: `MonitorValidacionTest` (8 caracteres, 72 bytes con "ñ", recortes); `CalculoPuntosTest` (subtotales y totales con 1 y 5 niveles, individual).
- Integración (nuevas): `MigracionResultadosIT`, `LoginMayusculasIT`, `MonitoresIT`, `AsignacionViasIT`, `MonitorConcurrenciaIT`, `ResultadosParticipanteIT`, `ResultadosMonitorIT`, `ResultadosOrganizadorIT`, `OrdenErroresResultadosIT`, `EliminarConResultadosIT`. Ampliadas: `EliminarCompeticionIT`, `EliminacionConcurrenciaIT`, `SeguridadIT`.
- Tests existentes afectados: `AuthIT` (el usuario inexistente sigue dando CREDENCIALES_INVALIDAS; nuevo caso con mayúsculas), `MigracionesIT` (+ tabla `resultado`). Ningún otro requisito anterior cambia.

**Front** (Vitest, `cd front && npm test`, con `HttpTestingController`, `provideRouter([])` y el polyfill de `<dialog>`): `niveles.spec`, `auth.service.spec` (nuevo, rol), `auth.guard.spec`, `inicio.spec`, `monitores.component.spec`, `botones-nivel.component.spec`, `registro-via.component.spec`, `buscador-equipos.component.spec`, `competiciones-monitor.component.spec`, `via-monitor.component.spec`, `bloques.component.spec`, `vias-participante.component.spec`, `puntos.component.spec`, `bienvenida.component.spec`, `resultados.component.spec`, `ficha-equipo.component.spec`, `parejas.component.spec`, `competicion.component.spec`.

## 5. Qué RF cubre cada parte

| Parte | RF |
| --- | --- |
| V6, `Resultado`, login | RF1, RF39 |
| `MonitorService`, `AsignacionService`, bloqueos D2 | RF2 a RF7, RF9 (servidor) |
| `RegistroResultados`, servicios de resultados | RF10 a RF18, RF24, RF27 a RF29, RF31, RF33 |
| `CalculoPuntos` | RF12, RF19, RF22 (servidor) |
| Borrados de resultados y recuentos | RF34 a RF36 |
| Front monitores y área del monitor | RF8, RF9, RF24 (cliente) |
| Front participante | RF17, RF19 a RF23, RF37, RF38 |
| Front registro de vía y "Resultados" | RF25, RF26, RF28, RF30, RF32, RF35 (cliente), RF37, RF38 |
