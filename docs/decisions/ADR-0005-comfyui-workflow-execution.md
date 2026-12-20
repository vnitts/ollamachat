# ADR-0005: Integrate ComfyUI Through Polling and Bundled Workflows

- Status: Accepted
- Date: 2026-12-20
- Scope: Image generation and image transformation
- Supersedes: none
- Superseded by: none

## Context

The application needs text-to-image generation and image transformation. ComfyUI exposes workflow queuing, history polling, uploaded-image, and output-view APIs.

Bundled workflows should keep node layout and API dependencies outside application HTML and JavaScript, while preserving an ability to configure the checkpoint.

## Decision

Implement image generation in `ComfyUiImageGenerationService`.

Load text-to-image or image-to-image workflow JSON from `src/main/resources/workflows`, mutate configured checkpoint, prompt, seed, and transform inputs, queue it through `/prompt`, poll `/history/{promptId}`, and download the output through `/view`.

## Alternatives considered

### 1. Call ComfyUI through a generic workflow API from the browser

- Summary: Submit workflow JSON directly from JavaScript.
- Advantages: Fewer Java service methods.
- Disadvantages: Exposes ComfyUI internals, leaks server URLs, and makes validation and polling harder.
- Why not selected: Server-side orchestration keeps workflow and service details out of the browser.

### 2. Store generated artifacts in application storage

- Summary: Save downloaded images to disk or object storage.
- Advantages: Supports persistent galleries and direct URLs.
- Disadvantages: Requires lifecycle, cleanup, storage authorization, and capacity management.
- Why not selected: The current UI only returns one generated image and does not require persistence.

### 3. Proxy ComfyUI WebSocket events

- Summary: Stream progress and completion to the browser through WebSocket or server-sent events.
- Advantages: Lower polling traffic and potentially richer progress reporting.
- Disadvantages: Adds concurrent connection management and browser/server protocol complexity.
- Why not selected: The workflow is single-job and a 500 ms history poll is sufficient for this local prototype.

## Rationale

Bundled workflow JSON gives a known node contract and lets Java configure a small set of inputs instead of defining ComfyUI graph construction in Java.

Polling through the history endpoint is a stable and simple fit for the synchronous REST endpoint; the timeout prevents indefinite waiting.

Base64 response transport lets the existing browser UI render and download one result immediately.

## Consequences

### Positive

- Prompt, transform, polling, and download behavior are centralized.
- Workflows can be replaced or adjusted without changing Java API contracts.
- Downstream errors are translated into HTTP 502/503/504 responses.

### Negative or risk

- Fixed workflow node IDs create tight coupling to bundled JSON.
- Polling can run for up to the configured timeout and holds a request thread.
- There is no queue cleanup or cancellation API.
- If a ComfyUI `/view` response is not PNG despite the workflow, the service still reports `image/png`.

### Follow-up

- Add an explicit ComfyUI health check and startup timeout.
- Validate the downloaded image signature before encoding it.
- Consider WebSocket or async image jobs if latency or concurrency increases.

## Implementation

- Changed files:
  - `src/main/java/com/example/ollma/service/ComfyUiImageGenerationService.java` - Implements generation, transform, polling, and download.
  - `src/main/java/com/example/ollma/controller/ChatController.java` - Exposes `POST /api/images`.
  - `src/main/resources/workflows/text-to-image.json` - Defines text generation nodes.
  - `src/main/resources/workflows/image-to-image.json` - Defines transform nodes.
  - `src/main/resources/application.yml` - Configures ComfyUI URL, checkpoint, and timeout.

## Decision evidence

- ComfyUI stub tests verify workflow mutation, upload, polling, and download behavior.
- `mvn test` passes all 6 tests.
