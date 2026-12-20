# ADR-0003: Select a Vision Model While Image Context Is Active

- Status: Accepted
- Date: 2026-12-20
- Scope: Ollama chat model selection
- Supersedes: none
- Superseded by: none

## Context

The chat supports text-only requests and image attachments. A vision-capable model is required to interpret an attached image, but text models may be preferable for later text-only turns.

Spring AI requires an explicit Ollama model option for each prompt.

## Decision

Use `app.ollama.vision-model` for a request containing an image or while `hasImageContext` remains true.

Use `app.ollama.model` after context is explicitly cleared.

## Alternatives considered

### 1. Always use the vision model

- Summary: Send every chat prompt to the vision model.
- Advantages: Handles images correctly even if the UI or state tracking misses an attachment.
- Disadvantages: Uses a larger model for all text requests and may add latency and resource consumption.
- Why not selected: It unnecessarily sacrifices the text model's likely lower cost for normal conversation turns.

### 2. Always use the text model

- Summary: Never switch models for image attachments.
- Advantages: Simple and consistent model selection.
- Disadvantages: Ollama cannot reliably interpret attachment media with a text-only model.
- Why not selected: It breaks the required image-chat behavior.

### 3. Infer model selection from only the current request

- Summary: Switch to the vision model only when an attachment exists.
- Advantages: Simple state and no cross-request image flag.
- Disadvantages: Later text-only turns lose image context because the image remains in the conversation history.
- Why not selected: It would leave the vision message in a prompt sent to the text model.

## Rationale

The selected approach preserves vision capability for subsequent text questions about an attached image, while returning to the text model after clear-context.

Configuration keeps model names deployable without code changes.

## Consequences

### Positive

- Attachments can remain available for follow-up questions.
- Model choice is explicit and configuration-driven.

### Negative or risk

- `hasImageContext` is process-global because conversation state is process-global.
- The flag is changed before `chatModel.call()` succeeds, which can keep vision mode after a failed generation.
- Image context is never removed after a later turn; it remains active until clear context.

### Follow-up

- Reset or mutate image context transactionally with the model call.
- Consider per-conversation context ownership if session isolation is later introduced.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/service/OllamaChatService.java` - Selects `visionModel` or `model`.
  - `src/main/resources/application.yml` - Configures `llama3.2:1b` and `llava:7b`.

## Decision evidence

- Spring AI `Prompt` and `OllamaChatOptions` receive the selected model explicitly.
- The active application defaults use `llama3.2:1b` as text and `llava:7b` as vision.
