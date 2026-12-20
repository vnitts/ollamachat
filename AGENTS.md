# AGENTS.md

## Project overview

This repository is a Java 21 + Spring Boot 4.0.8 chat application that serves a static web UI and calls a local Ollama server.

- Entry point: `src/main/java/com/example/ollma/ChatApplication.java`
- REST API: `src/main/java/com/example/ollma/controller/ChatController.java`
- Ollama and conversation logic: `src/main/java/com/example/ollma/service/OllamaChatService.java`
- Configuration: `src/main/resources/application.yml`
- Browser UI: `src/main/resources/static/index.html`, `chat.js`, and `styles.css`

The application listens on port `8081`. Ollama is expected at `http://localhost:11434` unless overridden through configuration.

## Build and run

Use Maven from the project root:

- Build package: `mvn clean package`
- Run locally: `mvn spring-boot:run`
- Run the packaged app: `java -jar target/ollama-chat-0.0.1-SNAPSHOT.jar`
- Compile only: `mvn test-compile`

The repository has no `src/test` directory, so `mvn test` currently builds test sources but does not execute a project test suite. Add tests under `src/test/java` if introducing test coverage.

Start Ollama and ensure the configured text and vision models are available before exercising chat behavior:

- Text model: `llama3.2:1b`
- Vision model: `llava:7b`

The startup bean in `ChatApplication` calls Ollama's `/api/tags` endpoint and logs the result; it does not currently fail startup when Ollama is unavailable.

## Architecture and request flow

- `ChatController` exposes `GET /api/health` and two `POST /api/chat` variants under `/api`.
- JSON requests use `ChatRequest` and `ChatResponse` records in `src/main/java/com/example/ollma/dto/`.
- Multipart requests use `message` and optional `file` form fields.
- `OllamaChatService` owns the in-memory conversation history and delegates generation to Spring AI's `ChatModel`.
- Use `app.ollama.model` for text conversations and `app.ollama.vision-model` when an image is attached or an image remains in the active context.
- `clear context` is recognized by both the UI and `OllamaChatService`; it resets conversation state and restores the system message.

The service is currently instance-stateful: conversation history is held in `OllamaChatService.messages` and is not persisted or isolated per user.

## Ollama integration conventions

Keep Ollama-specific configuration under `app.ollama.*` in `application.yml` or matching `@Value` properties.

- Preserve the Ollama URL, model, and vision-model defaults in `OllamaChatService` and `ChatApplication` when changing configuration contracts.
- Select the vision model for any request containing an image or while `hasImageContext` remains true.
- Reject attachments larger than 10 MB with `413 PAYLOAD_TOO_LARGE`.
- Accept only PNG, JPEG, and WebP attachments, and validate both the declared MIME type and file signature in `isSupportedImage`.

The frontend sends normal chat messages as `multipart/form-data` in `chat.js`, even when no file is attached, so preserve the multipart controller contract unless both upload paths are updated together.

## Frontend conventions

- `index.html` contains the complete chat shell and form controls.
- `chat.js` owns theme cycling, chat rendering, attachment preview, clear-context behavior, and `/api/chat` requests.
- Keep API response handling aligned with `ChatResponse.reply`; display `data.reply`, not a different field name.
- Use `/styles.css` and `chat.js` cache-busting query strings only if browser asset caching causes stale content during UI changes.
- Theme preference is stored in `localStorage` under `ollama-theme` and supports `system`, `light`, and `dark`.

The UI uses `chatGeneration` to ignore responses from submissions invalidated by a clear-chat action.

## Validation expectations

- Verify Java changes compile with `mvn test-compile`.
- Verify the packaged application can start with `mvn spring-boot:run` or the generated JAR.
- With Ollama running, check `GET /api/health`, JSON `POST /api/chat`, clear-context behavior, and image upload behavior.
- When changing attachment handling, test declared MIME type and file signature validation for PNG, JPEG, and WebP.

