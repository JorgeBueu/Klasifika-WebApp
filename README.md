# Klasifika

Aplicación web para gestionar competiciones de escalada: inscripción de equipos, registro de resultados desde el móvil por parte de los monitores y clasificación en directo para competidores y público.

Diseñada en colaboración pro-bono con el Espazo de Escalada Bonobo (Bueu, Pontevedra) para sustituir el registro en papel por puntuación en tiempo real. El rocódromo ha validado los diseños y está prevista para estrenarse en su competición San Granito en junio de 2027.

> La interfaz está en gallego, el idioma de la competición piloto.

## Capturas

Diseño de la nueva interfaz (bocetos del rediseño; la app actual todavía usa el estilo anterior).

**Organizador (PC)**

![Resultados en directo](docs/capturas/diseno-resultados.png)

<table>
<tr><th>Competiciones</th><th>Datos básicos</th></tr>
<tr><td><img src="docs/capturas/diseno-competiciones.png" alt="Lista de competiciones" width="420"></td><td><img src="docs/capturas/diseno-datos-basicos.png" alt="Datos básicos de la competición" width="420"></td></tr>
</table>

![Equipos inscritos](docs/capturas/diseno-parejas.png)

**Móvil: participante, monitor y público**

<table>
<tr><th>Vías</th><th>Clasificación</th><th>Monitor</th><th>Público</th></tr>
<tr><td><img src="docs/capturas/diseno-movil-vias.png" alt="Vías del participante" width="200"></td><td><img src="docs/capturas/diseno-movil-participante.png" alt="Clasificación del participante" width="200"></td><td><img src="docs/capturas/diseno-movil-monitor.png" alt="Registro del monitor" width="200"></td><td><img src="docs/capturas/diseno-movil-publico.png" alt="Clasificación pública" width="200"></td></tr>
</table>

## Funcionalidades

- **Organizador:** crea competiciones con categorías, bloques, vías y puntuaciones, gestiona equipos e inscripciones, asigna un monitor a cada vía y sigue los resultados en directo.
- **Monitor:** busca el equipo en su vía y registra el resultado desde el móvil o la tablet.
- **Participante:** entra con un código, ve sus bloques, sus vías, sus puntos y su posición en directo.
- **Público:** pantalla de clasificación accesible por enlace, sin cuenta.
- **Datos personales:** borrado de los datos de los participantes al terminar (RGPD).

## Estado

En pruebas locales y recogida de feedback con el organizador para implementar las mejoras de la Fase 2.

## Tecnologías

| Parte | Tecnologías |
| --- | --- |
| Back | Java 21, Spring Boot 3, Spring Security + JWT, Spring Data JPA, PostgreSQL, Flyway, OpenAPI/Swagger |
| Front | Angular 22, Server-Sent Events para la clasificación en directo (con *polling* como plan B) |
| Tests | JUnit 5 en el back y tests unitarios en el front |
| Infraestructura | Docker Compose |

## Arrancarlo en local

Requisitos: Java 21, Node.js, Docker.

1. Copia `.env.example` a `.env` y `back/.env.example` a `back/.env`, y rellena los valores.
2. Base de datos: `docker compose up -d`
3. Back: `cd back && ./mvnw spring-boot:run`
4. Front: `cd front && npm install && npm start` y abre http://localhost:4200

Tests: `cd back && ./mvnw test` y `cd front && npm test`.

## Cómo está hecho

El proyecto sigue un desarrollo guiado por especificaciones (*Spec-Driven Development*): cada funcionalidad tiene su `spec.md`, `plan.md` y `tasks.md` en [`specs/`](specs/), y se implementa en su propia rama con GitFlow.

He trabajado con IA (Claude Code) como asistente de desarrollo: yo defino los requisitos, tomo las decisiones y reviso cada cambio, y la IA me ayuda a redactar las especificaciones, el código y los tests. La configuración de ese flujo está en [`CLAUDE.md`](CLAUDE.md) y [`.claude/`](.claude/).

El modelo de datos está en [`modelo/`](modelo/).

## Autor

Jorge García Freire.

© 2026 Jorge García Freire. Todos los derechos reservados. El código se publica para consulta; no está permitido reutilizarlo sin permiso.
