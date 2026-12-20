# ADR-0001: Use Spring Boot with a Static Browser UI

- Status: Accepted
- Date: 2026-12-20
- Scope: Application entry point, REST API, static resources
- Supersedes: none
- Superseded by: none

## Context

The application provides a browser chat experience and calls local AI services. It needs a small deployment surface, Java 21 compatibility, HTTP routing, multipart uploads, configuration binding, and static asset serving without introducing a separate frontend build system.

## Decision

Use Spring Boot 4.0.8 as the application host and serve the browser UI directly from `src/main/resources/static`.

Keep the Java entry point in `ChatApplication`, expose API endpoints through `ChatController`, and use Spring MVC records and services for HTTP and application logic.

## Alternatives considered

### 1. Separate React or another SPA build

- Summary: Build a separate frontend and deploy it through a Node-based development server or as bundled static output.
- Advantages: More established component architecture for complex UI state, richer tooling, and independent frontend deployment.
- Disadvantages: Adds Node.js dependencies and build tooling, increases deployment complexity, and requires CORS or proxy coordination.
- Why not selected: The current UI is a single chat-and-image screen; the existing plain HTML, CSS, and JavaScript implementation provides the required behavior with less infrastructure.

### 2. Use a standalone Java server or servlet application

- Summary: Implement HTTP handling without Spring Boot.
- Advantages: Fewer framework conventions and dependencies.
- Disadvantages: Would require custom dependency injection, multipart handling, configuration, static-resource serving, and packaging.
- Why not selected: Spring Boot provides these capabilities directly and already integrates with Spring AI and Maven.

## Rationale

Spring Boot matches the application's small-service architecture and provides the web server, static resources, dependency injection, configuration binding, and JSON/multipart support needed by the API.

Keeping the UI in static resources avoids a second build pipeline while preserving a deployable single JAR.

## Consequences

### Positive

- One Maven build produces a single runnable application.
- The frontend and backend share the same origin, avoiding CORS configuration.
- Spring MVC provides a clear HTTP boundary around Ollama and ComfyUI integrations.

### Negative or risk

- Static JavaScript state is not protected or encapsulated as strongly as a component framework.
- The UI has no independent frontend build, asset compilation, or frontend test framework.

### Follow-up

- Add frontend test tooling only if interaction complexity grows beyond the current chat and image workflows.

## Implementation

- Changed files:
  - `pom.xml` - Configures Spring Boot 4.0.8 and Java 21.
  - `src/main/java/com/example/ollma/ChatApplication.java` - Hosts the application.
  - `src/main/java/com/example/ollma/controller/ChatController.java` - Defines REST endpoints.
  - `src/main/resources/static/index.html` - Provides the browser shell.
  - `src/main/resources/static/styles.css` - Provides application styling.
  - `src/main/resources/static/chat.js` - Provides browser interaction.

## Decision evidence

- `pom.xml` declares `spring-boot-starter-web`.
- The application listens on port `8081` in `src/main/resources/application.yml`.
- Spring MVC serves static resources beneath `src/main/resources/static`.
