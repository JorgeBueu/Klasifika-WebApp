# Klasifika

Aplicación web para gestionar competiciones de escalada en rocódromo: inscripción de parejas, registro de resultados desde el móvil, colas virtuales en las vías y clasificación en directo. Es el TFC de DAW de Jorge (IES Chan do Monte). El piloto es el San Granito del Espazo de Escalada Bonobo (Bueu), en junio de 2027.

## Estructura

| Carpeta | Contenido |
| --- | --- |
| `back/` | API REST: Java 21, Spring Boot 3, Spring Security + JWT, Spring Data JPA, PostgreSQL, Flyway, Maven |
| `front/` | Angular 22, SSE con *polling* como plan B |
| `specs/NNN-nombre/` | Specs del flujo SDD: `spec.md`, `plan.md`, `tasks.md` |
| `modelo/` | Modelo entidad-relación (`er_final.dot` es la fuente) |
| `bocetos/` | Bocetos HTML del rediseño y logotipo |

## Reglas del dominio

- Modelo de datos: 11 tablas con nombres en castellano. Fase 1: ORGANIZACION, USUARIO, COMPETICION, CATEGORIA, PRUEBA, PUNTUACION, EQUIPO, PARTICIPANTE, RESULTADO. Fase 2: TURNO, HISTORIAL.
- Las fechas se llaman `fecha_*`.
- Los puntos **no se guardan**: se calculan a partir de PUNTUACION.
- La configuración de una competición se bloquea al pasar a EN_CURSO.
- Cada vía tiene como máximo un monitor (`PRUEBA.monitor_id`).
- Prioridades: fase 1 = configurar la competición, registrar resultados y clasificación en directo; fase 2 = cola virtual, aviso de quenda y registro de cambios.
- Herramientas **no usadas** (no proponerlas): Testcontainers, k6, GitHub Actions.

## Metodología de trabajo: SDD

- Las funcionalidades nuevas y los cambios de requisitos siguen el flujo SDD de la skill `sdd` (`/sdd`), con los subagentes `planner`, `implementer` y `reviewer`.
- Las specs viven en `specs/NNN-nombre/` (`spec.md`, `plan.md`, `tasks.md`).
- Los cambios pequeños (bugs de una línea, estilos, renombrados) se pueden hacer sin spec, pero siempre en modo plan y con mi aprobación.
- Implementación: Claude hace todas las tareas de la spec seguidas, con un commit por tarea en la rama `feature/NNN-nombre`, y me avisa cuando `reviewer` termine la validación final para que lo revise todo junto.
- Si durante la implementación surge una duda de requisitos o una decisión que no esté en la spec ni en el plan, Claude para y me pregunta; no la resuelve por su cuenta.
- El push y el merge a `develop`/`main` los hago yo.
- Git con GitFlow: `main` para versiones estables y `develop` para integrar; una rama `feature/NNN-nombre` por spec.
- Estoy aprendiendo: si pregunto por algo del código, explícalo antes de seguir.

## Cómo trabajar conmigo

- Decido yo: tú propones y haces el trabajo pesado.
- Explicaciones concisas, con ejemplos concretos del San Granito.
- En lo técnico, paso a paso, para que entienda y pueda defender cada parte.
- No presentar como definitivo lo que no está confirmado.

## Comandos

- Tests back: `cd back && ./mvnw test`
- Tests front: `cd front && npm test`
