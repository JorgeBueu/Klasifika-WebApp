# Tareas - 001-base-y-configuracion

Orden obligatorio. Cada tarea incluye sus tests (TDD: primero el test, después el código) y se revisa y se commitea por separado. El detalle de cada pieza está en `plan.md` (los números entre paréntesis remiten a sus apartados).

**Tareas de back (T1 a T5):** antes de `./mvnw test` hay que ejecutar `docker compose up -d` desde la raíz. Los tests de integración usan la base de datos `klasifika_test` de ese contenedor.

- [x] T1 - Esqueleto que compila y arranca:
  - `docker-compose.yml` con PostgreSQL y el script que crea `klasifika_test`;
  - `.env.example` (raíz y `back/`);
  - proyecto Spring Boot con Maven Wrapper, `application.yml` y `application-test.yml` (2.1, 2.2);
  - migraciones V1 y V2 (2.4);
  - entidades, enums y repositorios (2.5 y repositorios de 2.8);
  - `FlywayMigrationStrategy` de test (4);
  - proyecto Angular 22 vacío con proxy (3.1).
  Tests:
  - `MigracionesIT`: existen las 6 tablas; no existe `tiempo_llamada_segundos`; existen los índices únicos y el CHECK de rol; existe la organización Bonobo; tras insertar una competición con categorías y puntos, volver a ejecutar `flyway.migrate()` ejecuta 0 migraciones y conserva los datos.
  - `EstadoCompeticionTest` y `NivelPuntuacionTest`.
  - El test por defecto del front.
  (RF1, RF2, RF3)
  Hecho cuando: tras `docker compose up -d`, `cd back && ./mvnw test` pasa en verde; `./mvnw spring-boot:run` arranca sin errores contra una base de datos vacía (Hibernate valida el esquema); y `cd front && npm test` y `npm start` funcionan.

- [x] T2 - Organizador inicial y login con JWT:
  - `InicializadorOrganizador` (2.10);
  - `JwtConfig`, `TokenService`, `AuthService` y `AuthController` (2.8, 2.10);
  - `PasswordEncoder` BCrypt;
  - un `SecurityConfig` mínimo: login público, el resto `authenticated()`, *resource server* JWT;
  - del paquete `error`, la base: `CodigoError`, `NegocioException`, `ErrorRespuesta` y `ManejadorErrores`, que de momento solo trata `NegocioException`;
  - `DatosPrueba` de test, con organizaciones y usuarios activos e inactivos.
  Tests:
  - `InicializadorOrganizadorTest`: crea el organizador si Bonobo no tiene ningún ORGANIZADOR; no hace nada ni exige variables si ya existe; falla si falta una variable o si el usuario tiene más de 50 caracteres; guarda solo el hash.
  - `AuthIT`: login correcto, con un token de 12 h con `organizacion_id` y `rol`; usuario inexistente, contraseña mala y cuenta inactiva dan exactamente la misma respuesta, 401 `{"codigos":["CREDENCIALES_INVALIDAS"]}`; en la base de datos `hash_contrasena` no es la contraseña.
  (RF4, RF5, RF6, RF7, RF8, RF9)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde, y al arrancar con el `.env` relleno, el organizador de Bonobo obtiene un token desde Swagger (POST `/api/auth/login`).

- [x] T3 - Protección 401/403, formato de errores y listado de competiciones:
  - `SecurityConfig` completo, con `/api/competiciones/**` restringido a `hasRole("ORGANIZADOR")` y el convertidor del *claim* `rol` (2.10);
  - `RespuestaNoAutenticado` y `RespuestaNoAutorizado` (2.9);
  - `UsuarioToken.organizacionId`;
  - `AccesoCompeticion.cargarParaLeer`;
  - GET `/api/competiciones` en `CompeticionController`, con `CompeticionService.listar`;
  - `DatosPrueba` crea además usuarios MONITOR y competiciones.
  Tests (`SeguridadIT`, `ListadoCompeticionesIT`):
  - sin token, con token manipulado o con token caducado: 401 NO_AUTENTICADO;
  - un MONITOR autenticado: 403 NO_AUTORIZADO;
  - el listado solo contiene competiciones de la organización del token, ordenadas por fecha descendente;
  - cerrar sesión no requiere nada en el servidor (no hay endpoint de logout).
  (RF10, RF11, RF12 en el servidor, RF14 en el servidor, RF15 en el listado)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde y, desde Swagger, GET `/api/competiciones` sin token devuelve 401 `{"codigos":["NO_AUTENTICADO"]}` y con el token del organizador devuelve 200.

- [x] T4 - Crear y editar competiciones, y categorías:
  - `CompeticionService.crear`, `obtener` y `actualizar`, y `CategoriaService` (crear, renombrar, eliminar) (2.8);
  - `AccesoCompeticion.cargarParaModificar` (con bloqueo pesimista) y `comprobarEditable`;
  - endpoints POST, GET y PUT `/api/competiciones/{id}` y los tres de categorías (2.7);
  - en `ManejadorErrores`, la traducción de `HttpMessageNotReadableException`, `DataIntegrityViolationException` y `MethodArgumentTypeMismatchException` a códigos (2.9).
  Tests:
  - `CompeticionIT`: la creación da BORRADOR, modalidad 2, `clasificacion_oculta` falso y los 7 niveles a 0; nombre vacío, de 101 caracteres o duplicado ("san granito 2027 "); fecha ausente o "2027-06-31"; modalidad 3; otra organización recibe 404 en GET y PUT; editar en INSCRIPCION_ABIERTA está permitido (preparando el estado directamente con el repositorio).
  - `CategoriaIT`: alta, renombrado y baja; "mixta" y " Mixta " son duplicados y "Míxta" no; vacío y 51 caracteres; una inserción directa que choca con el índice se traduce a CATEGORIA_DUPLICADA; categoría de otra competición, CATEGORIA_NO_ENCONTRADA.
  - Con la competición puesta en EN_CURSO directamente con el repositorio, el PUT de la competición y las operaciones de categorías dan 409 CONFIGURACION_BLOQUEADA.
  (RF13, RF15, RF16, RF17, RF22, RF23, RF24, RF31, RF34 en estas operaciones)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde y, desde Swagger, se crea "San Granito 2027", se le añaden Masculina, Femenina y Mixta, y añadir "mixta" devuelve 409 CATEGORIA_DUPLICADA.

- [x] T5 - Pruebas, puntuaciones, estados, bloqueo y concurrencia:
  - `CompeticionService.fijarPruebas`, `actualizarPuntuaciones` y `cambiarEstado` (2.8);
  - endpoints PUT `/pruebas`, PUT `/puntuaciones` y POST `/estado` (2.7).
  Tests:
  - `PruebasIT`: 16/10; de 16 a 12 y otra vez a 16 sin huecos; -1, 51 y 2.5 rechazados; 50 aceptado.
  - `PuntuacionesIT`: 10/8/5 y 5/10/20/0 se guardan; valor negativo; etiqueta desconocida; ni la etiqueta ni el orden cambian.
  - `EstadosIT`: la secuencia completa; retroceso y salto rechazados con TRANSICION_NO_PERMITIDA; los 4 códigos de RF20, varios a la vez; 0 vías con bloques puntuados se permite; solo VIA_SIN_ZONA > 0 se permite; se registran `fecha_inicio` y `fecha_fin`; sin restricción de fecha.
  - `BloqueoIT`: en EN_CURSO y FINALIZADA, todas las operaciones de configuración dan 409 CONFIGURACION_BLOQUEADA; de EN_CURSO a FINALIZADA funciona.
  - `ConcurrenciaIT` (4).
  (RF18, RF19, RF20, RF21, RF25, RF26, RF27, RF28, RF29, RF30, RF32, RF33, RF34)
  Hecho cuando: tras `docker compose up -d`, `./mvnw test` pasa en verde y, desde Swagger, se configura "San Granito 2027" completo (3 categorías, 16 bloques, 10 vías, puntos 10/8/5 y 5/10/20/0), se lleva a EN_CURSO, y un cambio de puntos devuelve 409 CONFIGURACION_BLOQUEADA.

- [x] T6 - Front: acceso, sesión, i18n y lista de competiciones:
  - `AuthService`, `authInterceptor` y `authGuard`;
  - `errores.ts`;
  - catálogo `gl.ts` con `TraduccionService` y el pipe `t`;
  - `MensajesErrorComponent`;
  - `MarcoComponent` con "Pechar sesión";
  - `AccesoComponent` y `ListaCompeticionesComponent` (lista y creación);
  - `competiciones.service.ts` con sus modelos (3.2, 3.3).
  Tests: `auth.interceptor.spec`, `auth.guard.spec` y `traduccion.service.spec`.
  (RF12, RF13 en el front, RF14, RF36 en acceso y lista, RF37, RF38)
  Hecho cuando: `npm test` pasa en verde y, con el back en marcha, en http://localhost:4200:
  - el organizador entra, y con una contraseña mala ve el error en gallego;
  - crea "San Granito 2027" y la ve en la lista;
  - con "Pechar sesión", o borrando el token a mano y recargando, vuelve a la pantalla de acceso;
  - ningún texto de las pantallas está escrito fuera de `gl.ts`.

- [x] T7 - Front: pantalla de configuración con confirmación:
  - `ConfiguracionComponent` con sus hijos `DatosComponent`, `EstadoComponent`, `PruebasPuntosComponent` y `CategoriasComponent`;
  - `DialogoConfirmacionComponent` (`<dialog>` nativo);
  - modo de solo lectura;
  - todos los textos en `gl.ts` (3.3).
  Tests:
  - `configuracion.component.spec`: solo lectura en EN_CURSO, con "Finalizar" activo.
  - `estado.component.spec`: varios códigos de RF20; para RF39, "Empezar" y "Finalizar" abren el diálogo sin petición, cancelar no envía nada, confirmar envía POST `/estado`, y "Abrir inscrición" no muestra diálogo.
  - `pruebas-puntos.component.spec`: se conserva lo escrito tras un error.
  (RF16, RF17, RF18, RF20, RF22, RF25, RF30, RF32, RF35, RF36 en configuración, RF37, RF38, RF39)
  Hecho cuando: `npm test` pasa en verde y, en el navegador, se configura "San Granito 2027" completo como en el boceto. Además:
  - intentar empezar con los puntos a 0 muestra en gallego los dos mensajes de PUNTOS_A_CERO;
  - pulsar "Empezar" y cancelar no cambia nada;
  - tras rellenar los puntos, "Empezar" y confirmar deja la pantalla en solo lectura con el aviso;
  - "Finalizar" y confirmar la pasa a FINALIZADA.
