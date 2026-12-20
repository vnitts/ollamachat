# ADR-0010: Use a JDK Bounded Cache for Exact Repeated Prompts

- Status: Accepted
- Date: 2026-12-20
- Scope: Ollama chat response reuse and model retention
- Supersedes: none
- Superseded by: none

## Context

Repeated complete chat prompts currently call Ollama again even when no conversation or model state changed. This can repeat both prompt processing and response generation.

The application is a local single-process service and should avoid adding external cache infrastructure or a cache library if JDK concurrency and collection APIs meet the requirements.

The implementation must also preserve clear-context semantics, image-aware model selection, and failed-request behavior.

## Decision

Add an exact-response cache implemented with JDK collections in `OllamaChatService`.

Use a bounded, access-ordered `LinkedHashMap` guarded by synchronization. Cache only successful non-empty chat responses. Key entries by:

- Selected text or vision model
- Current context generation
- Active image SHA-256 digest, when applicable
- Canonical text of the complete prompt message list

Evict expired entries during access and insertion, and enforce a configurable maximum entry count with least-recently-used eviction.

Configure model retention through Spring AI's Ollama `keepAlive` option.

## Alternatives considered

### 1. Caffeine cache

- Summary: Use Caffeine for TTL and access-ordered LRU behavior.
- Advantages: Mature eviction and metrics support with less application maintenance.
- Disadvantages: Adds another runtime dependency and configuration API.
- Why not selected: The repository explicitly requested no Caffeine, and JDK collections are sufficient for this prototype's bounded in-process cache.

### 2. Redis or distributed cache

- Summary: Store responses in Redis or another shared cache.
- Advantages: Persistence and sharing across application instances.
- Disadvantages: Adds infrastructure, serialization, network failure handling, and deployment requirements.
- Why not selected: The application is local and single-process, and no Redis service is currently configured.

### 3. Semantic or embedding cache

- Summary: Reuse responses for similar but not identical prompts.
- Advantages: Potentially higher hit rates.
- Disadvantages: Requires embeddings, similarity thresholds, and handling false-positive answers.
- Why not selected: A semantic cache cannot guarantee correctness for chat context and requires more infrastructure.

### 4. Ollama caching only

- Summary: Depend entirely on Ollama model retention and KV-prefix reuse.
- Advantages: No application cache code or duplicate response storage.
- Disadvantages: Ollama behavior is provider-managed and not a guaranteed Java-level response-cache contract.
- Why not selected: The application can safely reuse exact successful responses while also configuring model retention.

## Rationale

An exact cache is conservative: it only returns a previous result when model, complete prompt text, context generation, and active image identity match.

The JDK implementation adds no dependency and satisfies bounded memory and TTL requirements for the local application.

Ollama `keep_alive` improves model retention independently of exact-response caching.

## Consequences

### Positive

- Identical complete prompts avoid repeated Ollama calls.
- Cache size and TTL are configurable.
- Clear-context removes cache entries and increments the context generation.
- Failed model calls do not mutate history or cache state.
- No external cache service or Caffeine dependency is introduced.

### Negative or risk

- The cache is lost on restart and is not shared across application instances.
- Cache key text inspection excludes media details from existing history, relying on the stored active image hash.
- Conversation state remains process-global and exact cache entries can outlive their operational usefulness if TTL is too large.
- Ollama keep-alive consumes memory while models remain loaded.

### Follow-up

- Move to session or user-scoped cache keys if conversation isolation is implemented.
- Add cache metrics and hit/miss logging if usage grows.
- Replace the JDK cache with a distributed implementation only if multiple application instances are introduced.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/service/OllamaChatService.java` - Implements bounded exact-response caching, image hashing, and `keep_alive`.
  - `src/main/resources/application.yml` - Configures cache size, TTL, and model retention.
  - `src/test/java/com/example/ollma/service/OllamaChatServiceTests.java` - Covers cache hits, clear-context, and failed calls.

## Decision evidence

- The installed Spring AI Ollama 2.0.1 `OllamaChatOptions` exposes a `keepAlive(String)` builder method.
- The cache implementation is independent of Caffeine and all external cache services.
