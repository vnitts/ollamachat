# ADR-0002: Keep Conversation State in an In-Memory Service

- Status: Accepted
- Date: 2026-12-20
- Scope: `OllamaChatService` conversation history
- Supersedes: none
- Superseded by: none

## Context

Ollama chat responses should retain conversational context, and the application does not currently require durable conversations or multiple authenticated users.

The service needs to preserve system, user, and assistant messages between requests and reset them when the user clears chat.

## Decision

Store the complete active message list in `OllamaChatService.messages` and keep the image-context flag in the service instance.

Reset both when `clear context` is received.

## Alternatives considered

### 1. Persist conversations in a database

- Summary: Store sessions and messages in a relational or document database.
- Advantages: Survives restarts, supports histories, and enables per-user isolation.
- Disadvantages: Requires schema, migrations, identifiers, authentication, privacy controls, and lifecycle management.
- Why not selected: There is no account or session model, and the application is explicitly a local prototype.

### 2. Pass the full conversation from the browser

- Summary: Keep conversation state in JavaScript and send it with each request.
- Advantages: Avoids server memory and supports stateless application instances.
- Disadvantages: Exposes or trusts client state, duplicates message storage, and complicates image media transport.
- Why not selected: The server should own prompt state and control which model sees the history.

### 3. Add external session storage

- Summary: Store state in Redis or another session cache.
- Advantages: Provides cross-instance state and configurable expiration.
- Disadvantages: Adds an external runtime dependency with no current operational need.
- Why not selected: The local Ollama deployment does not require distributed chat state.

## Rationale

The in-memory implementation is the simplest solution for a single local process and directly satisfies short-lived conversation continuity.

The explicit clear operation makes the lifetime visible and lets the browser reset UI state through the same server action.

## Consequences

### Positive

- Chat implementation is small and easy to trace.
- No database or cache service is required.
- Clearing context immediately resets the prompt history.

### Negative or risk

- History disappears on application restart.
- All browser users share the singleton service state until context is cleared.
- Concurrent requests are not isolated or serialized.
- A failed model call can leave state changed before generation succeeds.

### Follow-up

- Introduce session IDs or authenticated users before supporting concurrent independent conversations.
- Add transactional state restoration around model calls if failures must not mutate history.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/service/OllamaChatService.java` - Stores `messages` and `hasImageContext`.

## Decision evidence

- The service is singleton-scoped by Spring's default `@Service` behavior.
- `clear context` clears `messages` and resets `hasImageContext`.
