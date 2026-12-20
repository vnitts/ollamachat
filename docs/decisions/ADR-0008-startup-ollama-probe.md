# ADR-0008: Probe Ollama Tags During Startup

- Status: Accepted
- Date: 2026-12-20
- Scope: Application startup and Ollama availability
- Supersedes: none
- Superseded by: none

## Context

The application depends on an Ollama server for chat generation. Operators and developers need visible confirmation of the configured Ollama URL and available models.

A startup log probe can expose configuration mistakes early.

## Decision

Register a Spring `CommandLineRunner` that resolves `/api/tags` from `app.ollama.url`, calls Ollama with `RestClient`, and logs the response.

The configured Ollama URL is `http://localhost:11434` by default.

## Alternatives considered

### 1. Do not probe at startup

- Summary: Leave Ollama availability entirely to chat requests.
- Advantages: Application starts independently of Ollama and works offline.
- Disadvantages: Configuration issues are discovered only after a chat request.
- Why not selected: Startup visibility is useful for this local-development application.

### 2. Fail startup with a clear Ollama health error

- Summary: Catch connection failures and throw an actionable startup exception.
- Advantages: Prevents a web server that cannot fulfill its primary chat API.
- Disadvantages: Stops the application when Ollama is intentionally started later.
- Why not selected: The original application convention is to keep the web UI available independently of Ollama. However, the current implementation does not catch the exception and therefore fails implicitly.

### 3. Use a periodic health check endpoint

- Summary: Probe Ollama on demand and expose status in `/api/health`.
- Advantages: Returns current availability and avoids startup coupling.
- Disadvantages: Requires retries and timeout configuration and changes health semantics.
- Why not selected: There is no health dashboard or orchestrator contract currently.

## Rationale

A startup runner provides immediate, low-cost diagnostic logging and uses the existing Ollama REST URL.

The probe should be non-fatal for Ollama outages by design, but it is not currently guarded by error handling or timeout configuration.

## Consequences

### Positive

- Available tags are visible in startup logs.
- The Ollama URL is exercised once at startup.

### Negative or risk

- `RestClient` exceptions are not caught, so the application fails before the web server starts when Ollama is unavailable.
- `URI.resolve("/api/tags")` replaces a configured URL path and does not preserve reverse-proxy prefixes.
- There is no connection timeout or read timeout in the probe.

### Follow-up

- Catch `RestClientException` and log Ollama as unavailable.
- Build the tags URI without replacing a configured Ollama path prefix.
- Add bounded HTTP timeouts.
- Update `/api/health` if Ollama readiness becomes a meaningful contract.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/ChatApplication.java` - Registers the startup Ollama tags probe.
  - `src/main/resources/application.yml` - Defines the Ollama URL.

## Decision evidence

- The startup runner calls `RestClient.get().uri(tagsUri).retrieve().body(String.class)`.
- The ruthless review identified no exception handling or timeout around this call.
