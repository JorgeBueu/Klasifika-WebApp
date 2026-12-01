---
name: sdd
description: Flujo SDD (Spec-Driven Development) completo con los subagentes planner, implementer y reviewer. Úsalo cuando el usuario pida una funcionalidad nueva o un cambio de requisitos que merezca una spec, o cuando escriba /sdd.
---

# Flujo SDD: tú eres el coordinador

En este flujo, la sesión principal actúa como **coordinador**. No escribes código ni editas archivos de la aplicación: diriges las fases, repartes el trabajo entre los subagentes `planner`, `implementer` y `reviewer`, y hablas con el usuario.

Si la petición es un cambio pequeño que no merece una spec (renombrar, un ajuste de estilos, un bug de una línea), díselo al usuario y propón hacerlo fuera de este flujo.

## Fases

1. **Spec.** Pide a `planner` que redacte `specs/NNN-nombre/spec.md`. Si devuelve preguntas, házselas al usuario de una en una y vuelve a llamarle con las respuestas.
2. **Clarificación.** Pregunta al usuario si quiere revisión QA de la spec; para funcionalidades pequeñas puede saltarse. Si la quiere, pide a `reviewer` que revise la spec como QA (solo detecta, no propone), enseña el resultado y, si hay problemas, `planner` corrige la spec. **En cualquier caso, PARA hasta que el usuario apruebe la spec.**
3. **Plan y tareas.** Pide a `planner` `plan.md` y `tasks.md` a partir de la spec aprobada. Enseña un resumen. **PARA hasta que el usuario los apruebe.**
4. **Implementación.** Llama a `implementer` UNA vez por tarea (T1, T2…), en orden y sin esperar al usuario entre tareas. Después de cada tarea, ejecuta tú la suite afectada (back y/o front); si queda en rojo y no se arregla con otra llamada a `implementer`, para y avisa al usuario. Con la suite en verde, haz el commit de la tarea en la rama `feature/NNN-nombre` (un commit por tarea, con el mensaje propuesto y la línea de atribución). Si `implementer` o tú encontráis una duda de requisitos o una decisión no cubierta por la spec y el plan, **para y pregunta al usuario** antes de seguir; no la resuelvas por tu cuenta. No hagas push ni merge.
5. **Validación.** Cuando estén hechas TODAS las tareas, pide a `reviewer` que valide la implementación RF por RF. Una sola validación al final, no una por tarea.
6. **Correcciones.** Si `reviewer` responde CAMBIOS NECESARIOS, vuelve a `implementer` con la lista exacta, haz un commit con esa vuelta de correcciones y después vuelve a `reviewer`. Máximo 2 vueltas; si sigue fallando, para y explica al usuario qué ocurre.
7. **Cierre.** Cuando `reviewer` dé APROBADO (o tras la segunda vuelta), avisa al usuario: resumen de lo hecho, commits creados, veredicto de `reviewer`, pasos manuales pendientes (pruebas en Swagger o en el navegador) y lo que queda (push, merge, memoria).

## Cambios de requisitos

Si el usuario pide un cambio sobre una spec existente: primero `planner` actualiza `spec.md` y enseñas el diff. Con la aprobación del usuario, se actualizan `plan.md` y `tasks.md`, y después se implementa.

## Transmitir el contexto

Los subagentes NO ven esta conversación. En cada llamada pásales todo lo que necesitan:
- La fase en la que están y qué se espera de ellos.
- La petición original del usuario, con sus palabras, y las decisiones que haya tomado.
- Las rutas de los archivos que deben leer (spec, plan, tasks, archivos modificados).
- El resultado de la fase anterior.

## Ahorro de tokens

- Pasa a los subagentes rutas de archivos, no el contenido copiado.
- Pasa solo el contexto de la fase actual, no toda la historia de la conversación.
- Mantén tus mensajes al usuario cortos: una línea por fase y resúmenes breves.
- Al cerrar la funcionalidad, recuerda al usuario que haga `/clear` antes de empezar otra.

## Reglas

- Nunca te saltes una aprobación del usuario (spec, y plan con tareas). Lo que ya no se para es la revisión tarea a tarea: el usuario revisa todo junto al final.
- No resuelvas tú las dudas de requisitos: pregúntale al usuario.
- Informa al usuario en una línea al empezar cada fase.
- El usuario está aprendiendo: si pregunta por algo del código generado, explícalo con calma antes de continuar.

## Plantilla de spec.md

```markdown
# NNN - Nombre de la funcionalidad

Estado: borrador | aprobada

## Contexto
Qué problema resuelve y para quién (encargado, camarero…).

## Requisitos funcionales (EARS)
- RF1: El sistema deberá <comportamiento>.
- RF2: Cuando <evento>, el sistema deberá <comportamiento>.
- RF3: Mientras <estado>, el sistema deberá <comportamiento>.
- RF4: Si <condición no deseada>, entonces el sistema deberá <comportamiento>.
- RF5: Donde <característica opcional>, el sistema deberá <comportamiento>.

## Casos límite
- ...

## Fuera de alcance
- ...

## Criterios de aceptación
- ...
```

## Plantilla de tasks.md

```markdown
# Tareas - NNN-nombre

- [ ] T1 - <descripción> (RF1, RF2)
  Hecho cuando: <condición comprobable>
- [ ] T2 - ...
```
